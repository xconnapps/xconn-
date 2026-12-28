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
        // v1.10.34 (Ali): watching receiver channels, the popup
        // turned the picture black until he changed channel and
        // came back. Cause: the popup was launched as a whole
        // Activity (PopupActivity) over the channel app, so the
        // receiver's DVB/video surface lost the foreground and
        // went black, and did not recover when the activity
        // finished. Now the popup is ONLY the lightweight
        // non-focusable overlay strip above the video; no
        // activity is ever launched over other apps, and no
        // full-screen intent either. A foreground service is
        // used so a background alarm may start it on Android 8+
        // (the overlay permission exempts it on Android 12+).
        if (canOverlay) {
            try {
                Intent svc = new Intent(ctx, OverlayService.class);
                svc.putExtra("type", type); svc.putExtra("title", title); svc.putExtra("body", body);
                svc.putExtra("action", action); svc.putExtra("open_item", openItem);
                svc.putExtra("audio_url", audioUrl); svc.putExtra("tts_text", ttsText);
                svc.putExtra("sound_kind", soundKind);
                if (Build.VERSION.SDK_INT >= 26) {
                    svc.putExtra("foreground", true);
                    ctx.startForegroundService(svc);
                } else {
                    ctx.startService(svc);
                }
                shown = true;
            } catch (Throwable t) {
                try { CrashLog.record(ctx, "فتح النافذة المنبثقة", t); }
                catch (Throwable ignored) {}
            }
        }
        // No overlay permission / start failed: sound still plays
        // (adhan above all) and a quiet notification is left.
        // Deliberately no activity/full-screen fallback: that is
        // what blacked the channel picture.
        if (!shown) {
            if (soundKind != null) {
                try { PopupAudio.playPrayer(ctx, soundKind, ttsText); } catch (Throwable ignored) {}
            }
            try { notify(ctx, type, title, body, action, openItem, audioUrl, ttsText, soundKind); }
            catch (Throwable ignored) {}
        }
    }

    private void notify(Context ctx, String type, String title, String body, String action,
                        int openItem, String audioUrl, String ttsText, String soundKind) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channelId = "reminders_quiet";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(channelId, Lang.s("تنبيهات القرآن والصلاة"),
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription(Lang.s("آية اليوم والدعاء ومواقيت الصلاة"));
            nm.createNotificationChannel(ch);
        }
        Intent popup = new Intent(ctx, MainActivity.class);
        popup.putExtra("open_screen", action != null && action.startsWith("live") ? "live"
                : "ramadan".equals(action) ? "ramadan" : "adhkar");
        popup.putExtra("open_item", openItem);
        popup.putExtra("open_category", action);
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
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
        nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
    }
}
