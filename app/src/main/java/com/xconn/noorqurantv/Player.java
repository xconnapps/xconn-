package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.PowerManager;
import java.util.List;

/**
 * App-wide audio player singleton so playback survives screen changes.
 *
 * v1.10.13 (Ali: audio stopped starting and the app closed when a
 * reciter was opened): playback returned to the simplest setup
 * that worked before v1.10.12. Removed/reverted from the audio
 * path: the mediaPlayback foreground service (deleted entirely —
 * on modified/old receiver firmware a foreground-service start
 * can get the whole process killed), AudioAttributes + custom
 * User-Agent headers on setDataSource (plain setDataSource(url)
 * again, exactly as the working versions did), the error-retry
 * budget/loop, audio-focus auto-resume, and freeing the city
 * database before playback. What remains: plain MediaPlayer,
 * partial wake lock, one audio-focus request, and every failure
 * recorded (CrashLog) and reported with a retry in the UI —
 * never an app close.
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
    private static final AudioManager.OnAudioFocusChangeListener FOCUS =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) {
                    try {
                        if (change == AudioManager.AUDIOFOCUS_LOSS
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            if (mp != null && mp.isPlaying()) mp.pause();
                            notifyState();
                        }
                        // No auto-resume (v1.10.13): the user presses
                        // play again, as in the versions that worked.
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
    public static String lastError() { return lastError; }
    public static boolean isPlaying() { try { return mp != null && mp.isPlaying(); } catch (Throwable e) { return false; } }
    public static int position() { try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Throwable e) { return 0; } }
    public static int duration() { try { return mp != null ? mp.getDuration() : 0; } catch (Throwable e) { return 0; } }

    /** Simplest possible player setup: wake lock + plain data source. */
    private static MediaPlayer newPlayer(Context a, String url) throws Exception {
        MediaPlayer p = new MediaPlayer();
        try {
            if (a != null) {
                try { p.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK); }
                catch (Throwable ignored) {}
            }
            p.setDataSource(url);
            return p;
        } catch (Throwable t) {
            try { p.release(); } catch (Throwable ignored) {}
            if (t instanceof Exception) throw (Exception) t;
            throw new Exception(String.valueOf(t));
        }
    }

    private static void fail(Context a, String what, Throwable t) {
        preparing = false;
        try { release(); } catch (Throwable ignored) {}
        try { abandonFocus(); } catch (Throwable ignored) {}
        lastError = Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى.");
        try { CrashLog.record(a, what, t); } catch (Throwable ignored) {}
        notifyError(lastError);
        notifyState();
    }

    public static void play(final Context ctx, Api.Recitation r, int surahNumber) {
        play(ctx, r, surahNumber, 0);
    }
    public static void play(final Context ctx, Api.Recitation r, int surahNumber, final int startMs) {
        try { playInternal(ctx, r, surahNumber, startMs); }
        catch (Throwable t) { fail(app(ctx), "بدء تشغيل التلاوة", t); }
    }
    private static void playInternal(final Context ctx, final Api.Recitation r,
                                     final int surahNumber, final int startMs) throws Exception {
        final Context a = app(ctx);
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = r; surah = surahNumber;
        lastError = "";
        release();
        requestFocus(a);
        mp = newPlayer(a, r.audioUrl(surahNumber));
        preparing = true;
        mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer p) {
                if (p != mp) return;
                preparing = false;
                try {
                    if (startMs > 0) { try { p.seekTo(startMs); } catch (Throwable ignored) {} }
                    p.start();
                    lastError = "";
                } catch (Throwable t) { fail(a, "تشغيل التلاوة بعد التحضير", t); return; }
                notifyState();
            }
        });
        mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer p) {
                try {
                    if (p == mp) {
                        if (recitation != null && a != null)
                            Prefs.clearResumePosition(a, recitation.code, surah);
                        step(a, 1, true);
                    }
                } catch (Throwable t) {
                    preparing = false;
                    try { CrashLog.record(a, "إكمال السورة", t); } catch (Throwable ignored) {}
                    notifyState();
                }
            }
        });
        mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer p, int what, int extra) {
                if (p != mp) return true;
                // No retry loop (v1.10.13): stop safely, record the
                // exact MediaPlayer error, UI offers retry.
                fail(a, "خطأ مشغّل الصوت what=" + what + " extra=" + extra
                        + " surah=" + surah, null);
                return true;
            }
        });
        mp.prepareAsync();
        try {
            if (a != null) {
                Prefs.setLastRecitation(a, r.serialize());
                Prefs.addRecent(a, r.code + "|" + surahNumber + "|" + r.reciterName);
            }
        } catch (Throwable ignored) {}
        notifyState();
    }

    /** Play a direct audio URL (adhkar item / radio stream). */
    public static void playUrl(final Context ctx, String title, String url, Runnable onComplete) {
        try { playUrlInternal(ctx, title, url, onComplete); }
        catch (Throwable t) { fail(app(ctx), "بدء تشغيل الصوت", t); }
    }
    private static void playUrlInternal(final Context ctx, String title,
                                        String url, Runnable onComplete) throws Exception {
        final Context a = app(ctx);
        recitation = null; surah = 0;
        genericTitle = title; genericUrl = url; genericOnComplete = onComplete;
        lastError = "";
        release();
        requestFocus(a);
        mp = newPlayer(a, url);
        preparing = true;
        mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer p) {
                if (p != mp) return;
                preparing = false;
                try { p.start(); lastError = ""; }
                catch (Throwable t) { fail(a, "تشغيل الصوت بعد التحضير", t); return; }
                notifyState();
            }
        });
        mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer p) {
                if (p != mp) return;
                preparing = false;
                Runnable cb = genericOnComplete;
                notifyState();
                if (cb != null) { try { cb.run(); } catch (Throwable ignored) {} }
                if (!isPlaying() && !preparing) {
                    release();
                    abandonFocus();
                    notifyState();
                }
            }
        });
        mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer p, int what, int extra) {
                if (p != mp) return true;
                fail(a, "خطأ مشغّل الصوت what=" + what + " extra=" + extra, null);
                return true;
            }
        });
        mp.prepareAsync();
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
            // Player was released after an error: pressing play
            // retries the same recitation/surah from the start.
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
        } catch (Throwable t) { fail(appCtx, "تبديل التشغيل/الإيقاف", t); return; }
        notifyState();
    }
    public static void seekTo(int ms) { try { if (mp != null) mp.seekTo(ms); } catch (Throwable ignored) {} }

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
        } catch (Throwable t) { fail(app(ctx), "الانتقال بين السور", t); }
    }

    public static void release() {
        if (mp != null) { try { mp.release(); } catch (Throwable ignored) {} mp = null; }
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
