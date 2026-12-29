package com.xconn.noorqurantv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.content.pm.ServiceInfo;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** Faint news-ticker bar at the very top above other apps (SYSTEM_ALERT_WINDOW). */
public class OverlayService extends Service {
    /** True while an adhan/prayer strip is showing: opening
     *  the app must not stop the adhan (v1.10.38). */
    public static volatile boolean prayerShowing = false;
    private WindowManager wm;
    private View root;
    private final Handler handler = new Handler(android.os.Looper.getMainLooper());

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        try { CrashLog.install(this); } catch (Throwable ignored) {}
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        try { return onStartCommandInner(intent, flags, startId); }
        catch (Throwable t) { try { stopSelf(); } catch (Throwable ignored) {} return START_NOT_STICKY; }
    }
    private int onStartCommandInner(Intent intent, int flags, int startId) {
        // Started as a foreground service from a background alarm:
        // go foreground immediately, before anything can fail.
        if (intent != null && intent.getBooleanExtra("foreground", false)) {
            startForegroundNow(intent);
        }
        // v1.10.38 (Ali, clarified): the strip appears on the
        // receiver home and its sections outside the app and
        // over channels; inside the app it stops while the
        // Qur'an plays and reading. Settings test (force_show)
        // always shows so he can verify it.
        if (MainActivity.popupSuppressed()
                && !(intent != null && intent.getBooleanExtra("force_show", false))) {
            stopSelf(); return START_NOT_STICKY;
        }
        Lang.code(this);
        String title = intent != null ? intent.getStringExtra("title") : null;
        final String body = intent != null ? intent.getStringExtra("body") : null;
        final String type = intent != null ? intent.getStringExtra("type") : null;
        final String action = intent != null ? intent.getStringExtra("action") : null;
        final int openItem = intent != null ? intent.getIntExtra("open_item", 0) : 0;
        final String audioUrl = intent != null ? intent.getStringExtra("audio_url") : null;
        final String ttsText = intent != null ? intent.getStringExtra("tts_text") : null;
        final String soundKind = intent != null ? intent.getStringExtra("sound_kind") : null;
        final int durationSec = intent != null ? intent.getIntExtra("duration_sec", 0) : 0;
        // v1.10.48 (Ali): an adhan strip already showing is never
        // replaced by another popup (or a duplicate adhan); it
        // stays until the adhan is complete, then hides itself.
        if (root != null && prayerShowing && PopupAudio.adhanActive()) {
            return START_NOT_STICKY;
        }
        prayerShowing = soundKind != null;
        final boolean adhan = "adhan".equals(soundKind);
        final long adhanDurationMs = adhan ? PopupAudio.noteAdhanPopup(this) : 0L;
        final long adhanStartMs = System.currentTimeMillis();
        final String fTitle = title == null ? Lang.s("xconn نور القرآن") : title;
        final String fBody = body == null ? "" : body;
        remove(false);
        try {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            String openLabel = PopupStrip.openLabelFor(this, action);
            FrameLayout strip = PopupStrip.build(this, fTitle, fBody, openLabel, new PopupStrip.Actions() {
                @Override public void onClose() { stopSelf(); }
                @Override public void onOpen() {
                    try {
                        Intent i = new Intent(OverlayService.this, MainActivity.class);
                        i.putExtra("open_screen", action != null && action.startsWith("live") ? "live"
                                : "ramadan".equals(action) ? "ramadan" : "adhkar");
                        i.putExtra("open_item", openItem);
                        i.putExtra("open_category", action);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(i);
                    } catch (Exception ignored) {}
                    stopSelf();
                }
            }, true);
            // v1.10.34 (Ali): over receiver channels the strip must
            // never take key focus from the channel app; taking
            // focus (and before, launching a whole Activity) made
            // the DVB picture go black until a channel change.
            // Buttons stay touch-clickable; the strip dismisses
            // itself when its time/sound ends.
            strip.setFocusable(false);
            strip.setFocusableInTouchMode(false);
            strip.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            int typeWin = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            // News-ticker bar (v1.8.1): thin, faint, full width, very top.
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, Ui.dp(this, PopupStrip.HEIGHT_DP),
                    typeWin, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            lp.dimAmount = 0f;
            lp.alpha = 1f;
            lp.windowAnimations = 0;
            lp.gravity = Gravity.TOP;
            lp.x = 0;
            lp.y = 0;
            root = strip;
            wm.addView(root, lp);
            // v1.10.24 (Ali): a popup with sound goes after its
            // sound ends, instead of a fixed duration cutting it.
            // No sound: the chosen duration (default 20s) as before.
            // A generous cap only guards a hung player.
            PopupAudio.setOnFinished(new Runnable() {
                @Override public void run() {
                    // Adhan: even an early audio finish/failure
                    // never hides the announcement before the
                    // adhan's full length has elapsed.
                    long delay = 600L;
                    if (adhan) {
                        long remaining = adhanStartMs + adhanDurationMs
                                - System.currentTimeMillis();
                        if (remaining > delay) delay = remaining + 600L;
                    }
                    handler.postDelayed(new Runnable() {
                        @Override public void run() { stopSelf(); }
                    }, delay);
                }
            });
            boolean sounding = soundKind != null
                    ? PopupAudio.playPrayer(this, soundKind, ttsText)
                    : PopupAudio.play(this, audioUrl, ttsText);
            handler.postDelayed(new Runnable() {
                @Override public void run() { stopSelf(); }
            }, adhan ? (sounding ? adhanDurationMs + 120000L
                            : adhanDurationMs + 600L)
                    : sounding ? 600000L
                    : (durationSec > 0 ? durationSec
                            : Prefs.popupDurationSec(this)) * 1000L);
        } catch (Throwable e) {
            // v1.10.38 (Ali: the popup no longer appears): if
            // adding the strip itself fails (permission revoked
            // or firmware refusal), never vanish silently —
            // play the sound and show the system heads-up
            // banner instead, still launching no activity, so
            // receiver channels never go black.
            try { CrashLog.record(this, "فتح النافذة المنبثقة", e); }
            catch (Throwable ignored) {}
            try {
                if (soundKind != null) PopupAudio.playPrayer(this, soundKind, ttsText);
                else PopupAudio.play(this, audioUrl, ttsText);
            } catch (Throwable ignored) {}
            try {
                ReminderReceiver.notifyHeadsUp(this, type, fTitle, fBody,
                        action, openItem, soundKind);
            } catch (Throwable ignored) {}
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void startForegroundNow(Intent intent) {
        try {
            String title = intent.getStringExtra("title");
            String body = intent.getStringExtra("body");
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = (NotificationManager)
                        getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) {
                    NotificationChannel ch = new NotificationChannel(
                            "popup_overlay", Lang.s("تنبيهات القرآن والصلاة"),
                            NotificationManager.IMPORTANCE_MIN);
                    ch.setShowBadge(false);
                    nm.createNotificationChannel(ch);
                }
                b = new Notification.Builder(this, "popup_overlay");
            } else {
                b = new Notification.Builder(this);
            }
            Notification n = b.setSmallIcon(R.drawable.ic_stat_logo)
                    .setContentTitle(title == null ? Lang.s("xconn نور القرآن") : title)
                    .setContentText(body == null ? "" : body)
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    startForeground(8898, n,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                } catch (Throwable t) {
                    startForeground(8898, n);
                }
            } else {
                startForeground(8898, n);
            }
        } catch (Throwable ignored) {}
    }

    private void remove(boolean stopForeground) {
        try { PopupAudio.setOnFinished(null); } catch (Throwable ignored) {}
        try { PopupAudio.stop(); } catch (Throwable ignored) {}
        try { handler.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        if (wm != null && root != null) {
            try { wm.removeView(root); } catch (Throwable ignored) {}
        }
        root = null;
        if (stopForeground) {
            try { stopForeground(true); } catch (Throwable ignored) {}
        }
    }
    @Override public void onDestroy() {
        prayerShowing = false;
        remove(true);
        super.onDestroy();
    }
}
