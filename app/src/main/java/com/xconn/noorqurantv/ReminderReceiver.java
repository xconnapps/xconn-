package com.xconn.noorqurantv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(final Context ctx, Intent intent) {
        try { CrashLog.install(ctx); } catch (Throwable ignored) {}
        try { onReceiveInner(ctx, intent); } catch (Throwable t) {
            try { CrashLog.record(ctx, "منبّه تذكير", t); } catch (Throwable ignored) {}
        }
    }
    private void onReceiveInner(final Context ctx, Intent intent) {
        Lang.code(ctx);
        final String type = intent.getStringExtra("type");
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        final String action = intent.getStringExtra("action");
        final int openItem = intent.getIntExtra("open_item", 0);
        final String audioUrl = intent.getStringExtra("audio_url");
        final String ttsText = intent.getStringExtra("tts_text");
        final String soundKind = intent.getStringExtra("sound_kind");
        if (title == null) title = Lang.s("xconn نور القرآن");
        if (body == null) body = "";
        final String fTitle = title, fBody = body;

        // Reschedule future reminders first
        try { Scheduler.scheduleAll(ctx); } catch (Throwable ignored) {}

        // Hisn al-Muslim rotation: fetch the next item at fire time so each
        // appearance shows a different dua/dhikr. Snoozed popups carry
        // action "hisn:<chapter>" and keep their stored body (no advance).
        if ("hisn".equals(action) && (Prefs.hisnPopupOn(ctx) || intent.getBooleanExtra("force_hisn", false))
                && (Scheduler.TYPE_DUA.equals(type) || Scheduler.TYPE_DUA_INTERVAL.equals(type))) {
            final PendingResult pendingResult = goAsync();
            new Thread(new Runnable() {
                @Override public void run() {
                  try {
                    String t = fTitle, b = fBody, a = "quranic";
                    String au = null, tt = fBody.split("\n")[0];
                    int item = 0;
                    try {
                        Api.AdhkarItem it = Api.nextHisnPopupItem(ctx);
                        t = Lang.s("حصن المسلم") + " - " + Lang.hisnTitle(it.chapterId, it.chapterTitle);
                        b = it.text + Lang.s("\nالتكرار: ") + it.repeat + " - " + Lang.s(it.reference);
                        a = "hisn:" + it.chapterId;
                        item = it.number;
                        au = it.audioUrl;
                        tt = it.text;
                        // Pre-download the short MP3 so playback starts
                        // instantly and reliably on receiver firmware.
                        if (au != null && !au.isEmpty()) {
                            try { au = Api.downloadAudioToCache(ctx, au); }
                            catch (Exception ignored) { /* keep streaming URL */ }
                        }
                        Api.prefetchHisnNext(ctx);
                    } catch (Exception ignored) {
                        // Offline / source unavailable: built-in dua fallback.
                    }
                    try { show(ctx, type, t, b, a, item, au, tt, null); } catch (Throwable ignored) {}
                    finally { if (pendingResult != null) pendingResult.finish(); }
                  } catch (Throwable ignored) {
                    if (pendingResult != null) pendingResult.finish();
                  }
                }
            }).start();
            return;
        }
        show(ctx, type, fTitle, fBody, action, openItem, audioUrl, ttsText, soundKind);
    }

    private void show(Context ctx, String type, String title, String body, String action, int openItem,
                      String audioUrl, String ttsText, String soundKind) {
        // v1.10.27 (Ali): no popup strip/notification over the app
        // while it is open — it disturbs reading and tracking.
        // Popups appear only when the app is closed or in the
        // background over other apps; options and times unchanged.
        // The adhan / approaching-prayer voice still sounds.
        if (MainActivity.appForeground) {
            if (soundKind != null) {
                try { PopupAudio.playPrayer(ctx, soundKind, ttsText); }
                catch (Throwable ignored) {}
            }
            return;
        }
        boolean shown = false;
        boolean canOverlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx);
        // v1.10.13 root fix (Ali: duas never appeared in the popup):
        // startService() from a background alarm throws
        // IllegalStateException on Android 8+, so the overlay strip
        // silently never started whenever the app was not in the
        // foreground, leaving only a notification receivers don't
        // show. With the overlay permission the app may launch the
        // popup activity from the background, so do that first.
        if (canOverlay) {
            try {
                Intent popup = new Intent(ctx, PopupActivity.class);
                popup.putExtra("type", type); popup.putExtra("title", title);
                popup.putExtra("body", body); popup.putExtra("action", action);
                popup.putExtra("open_item", openItem);
                popup.putExtra("audio_url", audioUrl);
                popup.putExtra("tts_text", ttsText);
                popup.putExtra("sound_kind", soundKind);
                popup.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                ctx.startActivity(popup);
                shown = true;
            } catch (Throwable t) {
                try { CrashLog.record(ctx, "فتح النافذة المنبثقة", t); }
                catch (Throwable ignored) {}
            }
        }
        if (!shown && canOverlay) {
            try {
                Intent svc = new Intent(ctx, OverlayService.class);
                svc.putExtra("type", type); svc.putExtra("title", title); svc.putExtra("body", body);
                svc.putExtra("action", action); svc.putExtra("open_item", openItem);
                svc.putExtra("audio_url", audioUrl); svc.putExtra("tts_text", ttsText);
                svc.putExtra("sound_kind", soundKind);
                ctx.startService(svc);
                shown = true;
            } catch (Throwable ignored) {}
        }
        // Notification with full-screen intent as fallback / companion
        if (!shown && soundKind != null) {
            try { PopupAudio.playPrayer(ctx, soundKind, ttsText); } catch (Throwable ignored) {}
        }
        try { notify(ctx, type, title, body, action, openItem, audioUrl, ttsText, soundKind, !shown); } catch (Throwable ignored) {}
    }

    private void notify(Context ctx, String type, String title, String body, String action,
                        int openItem, String audioUrl, String ttsText, String soundKind,
                        boolean fullScreen) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channelId = "reminders";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(channelId, Lang.s("تنبيهات القرآن والصلاة"),
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription(Lang.s("آية اليوم والدعاء ومواقيت الصلاة"));
            nm.createNotificationChannel(ch);
        }
        Intent popup = new Intent(ctx, PopupActivity.class);
        popup.putExtra("type", type); popup.putExtra("title", title); popup.putExtra("body", body);
        popup.putExtra("action", action); popup.putExtra("open_item", openItem);
        popup.putExtra("audio_url", audioUrl); popup.putExtra("tts_text", ttsText);
        popup.putExtra("sound_kind", soundKind);
        popup.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(ctx, (int) (System.currentTimeMillis() % 100000), popup, flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channelId) : new Notification.Builder(ctx);
        b.setSmallIcon(R.drawable.ic_stat_logo)
         .setLargeIcon(android.graphics.BitmapFactory.decodeResource(ctx.getResources(), R.drawable.logo_mark))
         .setContentTitle(title)
         .setContentText(body)
         .setStyle(new Notification.BigTextStyle().bigText(body))
         .setContentIntent(pi)
         .setAutoCancel(true);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH);
        if (fullScreen) b.setFullScreenIntent(pi, true);
        nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
    }
}
