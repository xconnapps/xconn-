package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.PowerManager;
import java.util.List;

/**
 * App-wide audio player singleton so playback survives screen changes.
 *
 * v1.10.18 (Ali: audio still does not arrive; return the player to
 * the first version that worked, with the same current sources):
 * this is that simplest player again, literally — one plain
 * MediaPlayer, partial wake lock, one audio-focus request,
 * setDataSource(url) directly on the reciter/surah link from the
 * two current sources (Assabile first, otherwise SurahQuran), then
 * prepareAsync and start on prepared. Nothing else is in the
 * playback path: no local proxy/streaming, no fallback attempt
 * chain, no attempt timeouts, no stall watchdog, no download to
 * cache, no redirect resolution, no reset/retry machinery.
 */
public final class Player {
    private Player() {}
    public interface Listener {
        void onStateChanged();
        void onError(String message);
    }
    private static MediaPlayer mp;
    private static Api.Recitation recitation;
    private static int surah = 0;
    private static boolean preparing = false;
    private static Listener listener;
    private static String genericTitle, genericUrl;
    private static Runnable genericOnComplete;
    private static Context appCtx;
    private static String lastError = "";
    private static AudioManager audioManager;
    private static boolean focusHeld = false;
    private static int pendingStartMs = 0;

    private static final AudioManager.OnAudioFocusChangeListener FOCUS =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) {
                    try {
                        if (change == AudioManager.AUDIOFOCUS_LOSS
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            if (mp != null && mp.isPlaying()) mp.pause();
                            notifyState();
                        }
                    } catch (Throwable ignored) {}
                }
            };

    private static Context app(Context ctx) {
        try {
            if (ctx != null) appCtx = ctx.getApplicationContext();
        } catch (Throwable ignored) {}
        return appCtx;
    }
    private static void requestFocus(Context ctx) {
        if (focusHeld) return;
        try {
            Context a = app(ctx);
            if (a == null) return;
            audioManager = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            int res = audioManager.requestAudioFocus(FOCUS,
                    AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            focusHeld = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable ignored) {}
    }
    private static void abandonFocus() {
        try {
            if (audioManager != null && focusHeld)
                audioManager.abandonAudioFocus(FOCUS);
        } catch (Throwable ignored) {}
        focusHeld = false;
    }

    public static void setListener(Listener l) { listener = l; }
    public static Api.Recitation recitation() { return recitation; }
    public static String genericTitle() { return genericTitle; }
    public static boolean isGeneric() { return genericUrl != null; }
    public static int surah() { return surah; }
    public static boolean isPreparing() { return preparing; }
    public static String statusText() {
        return preparing ? Lang.s("جارٍ جلب الصوت...") : "";
    }
    public static String lastError() { return lastError; }
    public static boolean isPlaying() { try { return mp != null && mp.isPlaying(); } catch (Throwable e) { return false; } }
    public static int position() { try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Throwable e) { return 0; } }
    public static int duration() { try { return mp != null ? mp.getDuration() : 0; } catch (Throwable e) { return 0; } }

    public static void play(final Context ctx, Api.Recitation r, int surahNumber) {
        play(ctx, r, surahNumber, 0);
    }
    public static void play(final Context ctx, Api.Recitation r,
                            int surahNumber, int startMs) {
        try {
            final Context a = app(ctx);
            genericTitle = null; genericUrl = null; genericOnComplete = null;
            recitation = r; surah = surahNumber;
            lastError = "";
            pendingStartMs = startMs;
            try {
                if (a != null && r != null) {
                    Prefs.setLastRecitation(a, r.serialize());
                    Prefs.addRecent(a, r.code + "|" + surahNumber + "|" + r.reciterName);
                }
            } catch (Throwable ignored) {}
            // The reciter/surah link itself, from the two current
            // sources only: Assabile's direct link when this surah
            // has one, otherwise SurahQuran's link as published.
            String url = r == null ? null : r.audioUrlAssabile(surahNumber);
            if (url == null || url.isEmpty())
                url = r == null ? null : r.audioUrlSurahQuran(surahNumber);
            start(a, url);
        } catch (Throwable t) {
            fail(app(ctx), "بدء تشغيل التلاوة", t, "");
        }
    }

    /** Play a direct audio URL (adhkar item / radio stream). */
    public static void playUrl(final Context ctx, String title,
                               String url, Runnable onComplete) {
        try {
            final Context a = app(ctx);
            recitation = null; surah = 0;
            genericTitle = title; genericUrl = url; genericOnComplete = onComplete;
            lastError = "";
            pendingStartMs = 0;
            start(a, url);
        } catch (Throwable t) {
            fail(app(ctx), "بدء تشغيل الصوت", t, "");
        }
    }

    /** The whole player: plain MediaPlayer on the link itself. */
    private static void start(final Context a, String url) {
        release();
        if (url == null || url.isEmpty()) {
            fail(a, "لا رابط صوت لهذه السورة", null, "no url");
            return;
        }
        requestFocus(a);
        preparing = true;
        final MediaPlayer p = new MediaPlayer();
        mp = p;
        try {
            if (a != null) {
                try { p.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK); }
                catch (Throwable ignored) {}
            }
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer player) {
                    if (player != mp) return;
                    preparing = false;
                    try {
                        if (pendingStartMs > 0) {
                            try { player.seekTo(pendingStartMs); }
                            catch (Throwable ignored) {}
                            pendingStartMs = 0;
                        }
                        player.start();
                        lastError = "";
                    } catch (Throwable t) {
                        fail(a, "بدء الصوت", t, "");
                        return;
                    }
                    notifyState();
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer player) {
                    try {
                        if (player != mp) return;
                        preparing = false;
                        if (recitation != null) {
                            if (a != null)
                                Prefs.clearResumePosition(a, recitation.code, surah);
                            step(a, 1, true);
                        } else {
                            Runnable cb = genericOnComplete;
                            notifyState();
                            if (cb != null) {
                                try { cb.run(); } catch (Throwable ignored) {}
                            }
                            if (!isPlaying() && !preparing) {
                                release();
                                abandonFocus();
                                notifyState();
                            }
                        }
                    } catch (Throwable t) {
                        preparing = false;
                        try { CrashLog.record(a, "إكمال الصوت", t); }
                        catch (Throwable ignored) {}
                        notifyState();
                    }
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer player,
                                                 int what, int extra) {
                    if (player != mp) return true;
                    // Log only; no error text or retry in the UI
                    // (Ali's receiver photo, v1.10.16).
                    fail(a, "خطأ مشغّل الصوت", null,
                            "player what=" + what + " extra=" + extra);
                    return true;
                }
            });
            p.setDataSource(url);
            p.prepareAsync();
        } catch (Throwable t) {
            fail(a, "تشغيل الصوت", t, "");
            return;
        }
        notifyState();
    }

    private static void fail(Context a, String what, Throwable t, String detail) {
        preparing = false;
        release();
        abandonFocus();
        lastError = Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى.")
                + (detail == null || detail.isEmpty() ? "" : " (" + detail + ")");
        try {
            CrashLog.record(a, what
                    + (detail == null || detail.isEmpty() ? "" : " [" + detail + "]")
                    + (surah > 0 ? " surah=" + surah : ""), t);
        } catch (Throwable ignored) {}
        notifyError(lastError);
        notifyState();
    }

    public static void stopGeneric() {
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        release();
        abandonFocus();
        notifyState();
    }

    /** Persist current recitation position for resume (v1.8). */
    public static void savePosition(Context ctx) {
        try {
            Context a = app(ctx);
            if (a != null && recitation != null && surah > 0 && mp != null) {
                int pos = mp.getCurrentPosition();
                int dur = mp.getDuration();
                if (pos > 15000 && (dur <= 0 || pos < dur - 15000))
                    Prefs.setResumePosition(a, recitation.code, surah, pos);
                else if (dur > 0 && pos >= dur - 15000)
                    Prefs.clearResumePosition(a, recitation.code, surah);
            }
        } catch (Throwable ignored) {}
    }
    public static void toggle() {
        if (mp == null) {
            try {
                if (recitation != null && surah > 0 && appCtx != null)
                    play(appCtx, recitation, surah);
                else if (genericUrl != null && appCtx != null)
                    playUrl(appCtx, genericTitle, genericUrl, genericOnComplete);
            } catch (Throwable ignored) {}
            return;
        }
        try {
            if (mp.isPlaying()) mp.pause();
            else { requestFocus(appCtx); mp.start(); }
        } catch (Throwable t) { fail(appCtx, "تبديل التشغيل/الإيقاف", t, ""); return; }
        notifyState();
    }
    public static void seekTo(int ms) {
        try { if (mp != null) mp.seekTo(ms); } catch (Throwable ignored) {}
    }

    // Adhan / prayer-approach voice pauses a recitation and
    // resumes it afterwards instead of cutting it off.
    private static boolean resumeAfterInterruption = false;
    private static int interruptionResumeMs = 0;
    public static synchronized boolean pauseForInterruption() {
        try {
            if (isPlaying()) {
                interruptionResumeMs = position();
                mp.pause();
                resumeAfterInterruption = true;
                notifyState();
                return true;
            }
            if (preparing) {
                interruptionResumeMs = pendingStartMs;
                release();
                resumeAfterInterruption = recitation != null || genericUrl != null;
                notifyState();
                return resumeAfterInterruption;
            }
        } catch (Throwable ignored) {}
        return false;
    }
    public static synchronized void resumeAfterInterruption() {
        if (!resumeAfterInterruption) return;
        resumeAfterInterruption = false;
        try {
            if (mp != null) { requestFocus(appCtx); mp.start(); notifyState(); }
            else if (recitation != null && surah > 0 && appCtx != null)
                play(appCtx, recitation, surah, interruptionResumeMs);
            else if (genericUrl != null && appCtx != null)
                playUrl(appCtx, genericTitle, genericUrl, genericOnComplete);
        } catch (Throwable ignored) {}
    }

    public static void next(Context ctx) { step(ctx, 1, false); }
    public static void previous(Context ctx) { step(ctx, -1, false); }
    private static void step(Context ctx, int dir, boolean fromCompletion) {
        try {
            if (recitation == null) return;
            List<Integer> list = recitation.surahs;
            int idx = list.indexOf(surah);
            int nextIdx = idx + dir;
            if (nextIdx < 0 || nextIdx >= list.size()) {
                if (fromCompletion) {
                    preparing = false;
                    release();
                    abandonFocus();
                }
                notifyState();
                return;
            }
            play(ctx, recitation, list.get(nextIdx), 0);
        } catch (Throwable t) { fail(app(ctx), "الانتقال بين السور", t, ""); }
    }

    public static void release() {
        if (mp != null) {
            try { mp.release(); } catch (Throwable ignored) {}
            mp = null;
        }
        preparing = false;
    }

    /** Stop every sound this player owns immediately (app exit). */
    public static void stopAll() {
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = null; surah = 0;
        if (mp != null) {
            try { mp.stop(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
            mp = null;
        }
        preparing = false;
        abandonFocus();
        notifyState();
    }
    private static void notifyState() {
        try { if (listener != null) listener.onStateChanged(); }
        catch (Throwable ignored) {}
    }
    private static void notifyError(String m) {
        try { if (listener != null) listener.onError(m); }
        catch (Throwable ignored) {}
    }
}
