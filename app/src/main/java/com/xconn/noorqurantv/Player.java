package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.PowerManager;
import android.net.Uri;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/** App-wide audio player singleton so playback survives screen changes. */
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
    private static AudioManager audioManager;
    private static AudioFocusRequest focusRequest;
    // v1.10.12 long-playback hardening: only the application
    // context is ever kept (never a dead Activity), audio focus is
    // requested once until abandoned (no accumulation across surah
    // changes), a mediaPlayback foreground service runs while
    // audio plays so the box does not kill the process after a
    // while, and a playback error resets the player and retries
    // once from the same position before stopping safely.
    private static Context appCtx;
    private static boolean focusHeld = false;
    private static boolean pausedByFocusLoss = false;
    private static int errorRetries = 0;
    private static final AudioManager.OnAudioFocusChangeListener FOCUS =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) {
                    try {
                        if (change == AudioManager.AUDIOFOCUS_LOSS
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            if (mp != null && mp.isPlaying()) {
                                mp.pause();
                                pausedByFocusLoss =
                                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT;
                            }
                            PlaybackService.stop(appCtx);
                            notifyState();
                        } else if (change == AudioManager.AUDIOFOCUS_GAIN
                                && pausedByFocusLoss) {
                            pausedByFocusLoss = false;
                            if (mp != null && !preparing) {
                                mp.start();
                                startService();
                            }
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
        if (focusHeld) return; // already held: do not stack requests
        try {
            Context a = app(ctx);
            if (a == null) return;
            audioManager = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            int res;
            if (Build.VERSION.SDK_INT >= 26) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build();
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attrs)
                        .setOnAudioFocusChangeListener(FOCUS)
                        .build();
                res = audioManager.requestAudioFocus(focusRequest);
            } else {
                res = audioManager.requestAudioFocus(FOCUS, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN);
            }
            focusHeld = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable ignored) {}
    }
    private static void abandonFocus() {
        try {
            if (audioManager != null && focusHeld) {
                if (Build.VERSION.SDK_INT >= 26 && focusRequest != null) {
                    audioManager.abandonAudioFocusRequest(focusRequest);
                } else {
                    audioManager.abandonAudioFocus(FOCUS);
                }
            }
        } catch (Throwable ignored) {}
        focusRequest = null;
        focusHeld = false;
    }
    private static String serviceTitle() {
        try {
            if (genericTitle != null && !genericTitle.isEmpty()) return genericTitle;
            if (recitation != null) {
                String t = recitation.reciterName;
                if (surah > 0) t += " - " + Lang.s("سورة ") + Lang.surahName(surah);
                return t;
            }
        } catch (Throwable ignored) {}
        return null;
    }
    private static void startService() { PlaybackService.start(appCtx, serviceTitle()); }

    /**
     * Seconds-after-play kill guard: if the user visited the city
     * picker, its ~21MB blob is still resident; starting a stream
     * plus tracking-data parsing on a low-RAM receiver then gets
     * the whole process low-memory-killed a few seconds in.
     * Shed it before playback (it reloads on demand).
     */
    private static void freeMemoryForPlayback() {
        try { Cities.release(); } catch (Throwable ignored) {}
    }

    private static void configure(MediaPlayer p, Context a, String url) throws Exception {
        if (Build.VERSION.SDK_INT >= 21) {
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
        } else {
            p.setAudioStreamType(AudioManager.STREAM_MUSIC);
        }
        if (a != null) {
            try { p.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK); }
            catch (Throwable ignored) {}
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "Mozilla/5.0 (Android TV) XconnNoorQuranTV");
            try { p.setDataSource(a, Uri.parse(url), headers); return; }
            catch (Throwable ignored) {}
        }
        p.setDataSource(url);
    }
    private static void stopService() { PlaybackService.stop(appCtx); }

    public static void setListener(Listener l) { listener = l; }
    public static Api.Recitation recitation() { return recitation; }
    public static String genericTitle() { return genericTitle; }
    public static boolean isGeneric() { return genericUrl != null; }
    public static int surah() { return surah; }
    public static boolean isPreparing() { return preparing; }
    public static boolean isPlaying() { try { return mp != null && mp.isPlaying(); } catch (Throwable e) { return false; } }
    public static int position() { try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Throwable e) { return 0; } }
    public static int duration() { try { return mp != null ? mp.getDuration() : 0; } catch (Throwable e) { return 0; } }

    public static void play(final Context ctx, Api.Recitation r, int surahNumber) {
        play(ctx, r, surahNumber, 0);
    }
    public static void play(final Context ctx, Api.Recitation r, int surahNumber, final int startMs) {
        errorRetries = 0;
        try { playInternal(ctx, r, surahNumber, startMs); }
        catch (Throwable t) {
            preparing = false;
            try { release(); abandonFocus(); stopService(); } catch (Throwable ignored) {}
            notifyError(Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى."));
            notifyState();
        }
    }
    private static void playInternal(final Context ctx, Api.Recitation r,
                                     int surahNumber, final int startMs) {
        final Context a = app(ctx);
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = r; surah = surahNumber;
        pausedByFocusLoss = false;
        freeMemoryForPlayback();
        release();
        requestFocus(a);
        startService();
        mp = new MediaPlayer();
        preparing = true;
        try {
            configure(mp, a, r.audioUrl(surahNumber));
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    if (p != mp) return; // stopped/replaced while preparing
                    preparing = false;
                    try {
                        if (startMs > 0) { try { p.seekTo(startMs); } catch (Throwable ignored) {} }
                        p.start();
                        errorRetries = 0;
                        startService();
                    } catch (Throwable t) { handleError(p); return; }
                    notifyState();
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    try {
                        if (p == mp) {
                            errorRetries = 0;
                            if (recitation != null && a != null)
                                Prefs.clearResumePosition(a, recitation.code, surah);
                            // Last surah: step() releases the player,
                            // focus and foreground service.
                            step(a, 1, true);
                        }
                    } catch (Throwable ignored) { preparing = false; notifyState(); }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    if (p != mp) return true;
                    handleError(p);
                    return true;
                }
            });
            mp.prepareAsync();
            if (a != null) {
                Prefs.setLastRecitation(a, r.serialize());
                Prefs.addRecent(a, r.code + "|" + surahNumber + "|" + r.reciterName);
            }
        } catch (Throwable e) {
            preparing = false;
            release();
            abandonFocus();
            stopService();
            notifyError(Lang.s("تعذّر تشغيل الصوت: ")
                    + (e.getMessage() != null ? e.getMessage() : ""));
        }
        notifyState();
    }

    /** Play a direct audio URL (adhkar item / radio stream). */
    public static void playUrl(final Context ctx, String title, String url, Runnable onComplete) {
        errorRetries = 0;
        try { playUrlInternal(ctx, title, url, onComplete); }
        catch (Throwable t) {
            preparing = false;
            try { release(); abandonFocus(); stopService(); } catch (Throwable ignored) {}
            notifyError(Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى."));
            notifyState();
        }
    }
    private static void playUrlInternal(final Context ctx, String title,
                                        String url, Runnable onComplete) {
        final Context a = app(ctx);
        recitation = null; surah = 0;
        genericTitle = title; genericUrl = url; genericOnComplete = onComplete;
        pausedByFocusLoss = false;
        freeMemoryForPlayback();
        release();
        requestFocus(a);
        startService();
        mp = new MediaPlayer();
        preparing = true;
        try {
            configure(mp, a, url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    if (p != mp) return; // stopped/replaced while preparing
                    preparing = false;
                    try { p.start(); errorRetries = 0; startService(); }
                    catch (Throwable t) { handleError(p); return; }
                    notifyState();
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    if (p != mp) return;
                    preparing = false;
                    errorRetries = 0;
                    Runnable cb = genericOnComplete;
                    notifyState();
                    if (cb != null) { try { cb.run(); } catch (Throwable ignored) {} }
                    // Play-all chain may have started the next item;
                    // only tear down if nothing is playing/preparing.
                    if (!isPlaying() && !preparing) {
                        release();
                        abandonFocus();
                        stopService();
                        notifyState();
                    }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    if (p != mp) return true;
                    handleError(p);
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Throwable e) {
            preparing = false;
            release();
            abandonFocus();
            stopService();
            notifyError(Lang.s("تعذّر تشغيل الصوت: ")
                    + (e.getMessage() != null ? e.getMessage() : ""));
        }
        notifyState();
    }

    /**
     * v1.10.12: a stream error after long playback (network drop,
     * decoder failure) used to leave a dead MediaPlayer behind.
     * Reset it and retry once from the same position; if that also
     * fails, stop safely with a clear message.
     */
    private static void handleError(MediaPlayer p) {
      try { handleErrorInner(p); }
      catch (Throwable t) {
        preparing = false;
        try { release(); abandonFocus(); stopService(); } catch (Throwable ignored) {}
        notifyState();
      }
    }
    private static void handleErrorInner(MediaPlayer p) {
        preparing = false;
        int pos = 0;
        try { pos = p.getCurrentPosition(); } catch (Throwable ignored) {}
        Api.Recitation r = recitation;
        int s = surah;
        String title = genericTitle, url = genericUrl;
        Runnable cb = genericOnComplete;
        release();
        if (errorRetries < 1 && appCtx != null && (r != null || url != null)) {
            errorRetries++;
            if (r != null) playInternal(appCtx, r, s, pos);
            else playUrlInternal(appCtx, title, url, cb);
            return;
        }
        errorRetries = 0;
        abandonFocus();
        stopService();
        notifyError(Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى."));
        notifyState();
    }

    public static void stopGeneric() {
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        release();
        abandonFocus();
        stopService();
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
        if (mp == null) return;
        try {
            if (mp.isPlaying()) {
                mp.pause();
                stopService();
            } else {
                requestFocus(appCtx);
                mp.start();
                startService();
            }
        } catch (Throwable ignored) {}
        notifyState();
    }
    public static void seekTo(int ms) { try { if (mp != null) mp.seekTo(ms); } catch (Throwable ignored) {} }

    public static void next(Context ctx) { step(ctx, 1, false); }
    public static void previous(Context ctx) { step(ctx, -1, false); }
    private static void step(Context ctx, int dir, boolean fromCompletion) {
        if (recitation == null) return;
        List<Integer> list = recitation.surahs;
        int idx = list.indexOf(surah);
        int nextIdx = idx + dir;
        if (nextIdx < 0 || nextIdx >= list.size()) {
            if (fromCompletion) {
                // Finished the last surah: free everything.
                preparing = false;
                release();
                abandonFocus();
                stopService();
            }
            notifyState();
            return;
        }
        errorRetries = 0;
        playInternal(ctx, recitation, list.get(nextIdx), 0);
    }

    public static void release() {
        if (mp != null) { try { mp.release(); } catch (Throwable ignored) {} mp = null; }
        preparing = false;
    }

    /**
     * Stop every sound this player owns immediately (Qur'an recitation,
     * adhkar/Hisn items, adhkar radio) and release audio focus. Used when
     * Ali confirms closing the app. Clears state and the play-all chain
     * callback so nothing restarts; scheduled popups and their future
     * audio are untouched (PopupAudio is separate and not disabled).
     */
    public static void stopAll() {
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = null; surah = 0;
        errorRetries = 0;
        if (mp != null) {
            try { mp.stop(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
            mp = null;
        }
        preparing = false;
        abandonFocus();
        stopService();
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
