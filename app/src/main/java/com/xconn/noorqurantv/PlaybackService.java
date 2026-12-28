package com.xconn.noorqurantv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * v1.10.12: mediaPlayback foreground service while recitation /
 * adhkar audio plays. Without it the receiver may kill the whole
 * process during long playback (Ali: the app closes after a while
 * even while ayahs are playing). Starting it is best-effort: if the
 * system refuses (background-start limits, Android 14 rules), the
 * failure is swallowed and playback continues without it — the
 * service must never be the thing that closes the app.
 */
public class PlaybackService extends Service {
    private static final String CHANNEL = "playback";
    private static final int NOTIF_ID = 4711;
    public static final String EXTRA_TITLE = "title";

    public static void start(Context ctx, String title) {
        try {
            if (ctx == null) return;
            Context app = ctx.getApplicationContext();
            Intent i = new Intent(app, PlaybackService.class);
            if (title != null && !title.isEmpty()) i.putExtra(EXTRA_TITLE, title);
            if (running) {
                // Already foreground: plain start only refreshes the
                // title, no new 5-second foreground obligation.
                try { app.startService(i); return; }
                catch (Throwable ignored) { running = false; }
            }
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(i);
            else app.startService(i);
        } catch (Throwable ignored) {
            // Refused by the system: keep playing without the service.
        }
    }

    public static void stop(Context ctx) {
        running = false;
        try {
            if (ctx == null) return;
            ctx.getApplicationContext().stopService(
                    new Intent(ctx.getApplicationContext(), PlaybackService.class));
        } catch (Throwable ignored) {}
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // CRITICAL (seconds-after-play crash class): a service
        // started with startForegroundService() MUST call
        // startForeground() within ~5s or Android 12+ kills the
        // whole app with ForegroundServiceDidNotStartInTimeException.
        // Promote to foreground FIRST with a bare notification,
        // before any channel/title work that could throw, and
        // never stopSelf() before that call has been attempted.
        String title = null;
        try { title = intent != null ? intent.getStringExtra(EXTRA_TITLE) : null; }
        catch (Throwable ignored) {}
        try { ensureChannel(); } catch (Throwable ignored) {}
        boolean foreground = false;
        try {
            Notification bare = bareNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, bare,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_ID, bare);
            }
            foreground = true;
        } catch (Throwable ignored) {}
        if (!foreground) {
            try { startForeground(NOTIF_ID, bareNotification()); foreground = true; }
            catch (Throwable ignored) {}
        }
        if (foreground) {
            running = true;
            try {
                NotificationManager nm = (NotificationManager)
                        getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) nm.notify(NOTIF_ID, buildNotification(title));
            } catch (Throwable ignored) {}
        } else {
            try { stopSelf(); } catch (Throwable ignored) {}
        }
        return START_NOT_STICKY;
    }

    private static volatile boolean running = false;

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL,
                    Lang.s("تشغيل الصوت"), NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    private Notification bareNotification() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("xconn نور القرآن")
                .setOngoing(true)
                .build();
    }

    @Override public void onDestroy() {
        running = false;
        try { stopForeground(true); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private Notification buildNotification(String title) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                NotificationManager nm = (NotificationManager)
                        getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
                    NotificationChannel ch = new NotificationChannel(CHANNEL,
                            Lang.s("تشغيل الصوت"), NotificationManager.IMPORTANCE_LOW);
                    ch.setShowBadge(false);
                    nm.createNotificationChannel(ch);
                }
            } catch (Throwable ignored) {}
        }
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, piFlags);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("xconn نور القرآن")
                .setContentText(title != null && !title.isEmpty()
                        ? title : Lang.s("جارٍ تشغيل الصوت"))
                .setOngoing(true)
                .setContentIntent(pi);
        if (Build.VERSION.SDK_INT >= 21) {
            b.setVisibility(Notification.VISIBILITY_PUBLIC);
        }
        return b.build();
    }
}
