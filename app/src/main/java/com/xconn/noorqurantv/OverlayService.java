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
        // v1.10.27 (Ali): never over the open app.
        if (MainActivity.appForeground) { stopSelf(); return START_NOT_STICKY; }
        Lang.code(this);
        String title = intent != null ? intent.getStringExtra("title") : null;
        final String body = intent != null ? intent.getStringExtra("body") : null;
        final String type = intent != null ? intent.getStringExtra("type") : null;
        final String action = intent != null ? intent.getStringExtra("action") : null;
        final int openItem = intent != null ? intent.getIntExtra("open_item", 0) : 0;
        final String audioUrl = intent != null ? intent.getStringExtra("audio_url") : null;
        final String ttsText = intent != null ? intent.getStringExtra("tts_text") : null;
        final String soundKind = intent != null ? intent.getStringExtra("sound_kind") : null;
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
                    handler.postDelayed(new Runnable() {
                        @Override public void run() { stopSelf(); }
                    }, 600L);
                }
            });
            boolean sounding = soundKind != null
                    ? PopupAudio.playPrayer(this, soundKind, ttsText)
                    : PopupAudio.play(this, audioUrl, ttsText);
            handler.postDelayed(new Runnable() {
                @Override public void run() { stopSelf(); }
            }, sounding ? ("adhan".equals(soundKind) ? 200000L : 600000L)
                    : Prefs.popupDurationSec(this) * 1000L);
        } catch (Throwable e) {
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
    @Override public void onDestroy() { remove(true); super.onDestroy(); }
}
