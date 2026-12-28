package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.PowerManager;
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
    private static final AudioManager.OnAudioFocusChangeListener FOCUS =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) {
                    if (change == AudioManager.AUDIOFOCUS_LOSS
                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        try { if (mp != null && mp.isPlaying()) mp.pause(); }
                        catch (Throwable ignored) {}
                        notifyState();
                    }
                }
            };

    private static void requestFocus(Context ctx) {
        try {
            audioManager = (AudioManager) ctx.getApplicationContext()
                    .getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build();
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attrs)
                        .setOnAudioFocusChangeListener(FOCUS)
                        .build();
                audioManager.requestAudioFocus(focusRequest);
            } else {
                audioManager.requestAudioFocus(FOCUS, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN);
            }
        } catch (Throwable ignored) {}
    }
    private static void abandonFocus() {
        try {
            if (audioManager == null) return;
            if (Build.VERSION.SDK_INT >= 26 && focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest);
                focusRequest = null;
            } else {
                audioManager.abandonAudioFocus(FOCUS);
            }
        } catch (Throwable ignored) {}
    }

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
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = r; surah = surahNumber;
        release();
        requestFocus(ctx);
        mp = new MediaPlayer();
        preparing = true;
        try {
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setWakeMode(ctx.getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setDataSource(r.audioUrl(surahNumber));
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    if (p != mp) return; // stopped/replaced while preparing
                    preparing = false;
                    try {
                        if (startMs > 0) { try { p.seekTo(startMs); } catch (Throwable ignored) {} }
                        p.start();
                    } catch (Throwable ignored) {}
                    notifyState();
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    try {
                        if (p == mp) {
                            if (recitation != null) Prefs.clearResumePosition(ctx, recitation.code, surah);
                            next(ctx);
                        }
                    } catch (Throwable ignored) { preparing = false; notifyState(); }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    if (p != mp) return true;
                    preparing = false;
                    if (listener != null) listener.onError(Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى."));
                    notifyState();
                    return true;
                }
            });
            mp.prepareAsync();
            Prefs.setLastRecitation(ctx, r.serialize());
            Prefs.addRecent(ctx, r.code + "|" + surahNumber + "|" + r.reciterName);
        } catch (Exception e) {
            preparing = false;
            if (listener != null) listener.onError(Lang.s("تعذّر تشغيل الصوت: ") + e.getMessage());
        }
        notifyState();
    }

    /** Play a direct audio URL (adhkar item / radio stream). */
    public static void playUrl(final Context ctx, String title, String url, Runnable onComplete) {
        recitation = null; surah = 0;
        genericTitle = title; genericUrl = url; genericOnComplete = onComplete;
        release();
        requestFocus(ctx);
        mp = new MediaPlayer();
        preparing = true;
        try {
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setWakeMode(ctx.getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setDataSource(url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    if (p != mp) return; // stopped/replaced while preparing
                    preparing = false; try { p.start(); } catch (Throwable ignored) {} notifyState();
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    if (p != mp) return;
                    preparing = false;
                    Runnable cb = genericOnComplete;
                    notifyState();
                    if (cb != null) { try { cb.run(); } catch (Throwable ignored) {} }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    if (p != mp) return true;
                    preparing = false;
                    if (listener != null) listener.onError(Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى."));
                    notifyState();
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Exception e) {
            preparing = false;
            if (listener != null) listener.onError(Lang.s("تعذّر تشغيل الصوت: ") + e.getMessage());
        }
        notifyState();
    }
    public static void stopGeneric() {
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        release();
        notifyState();
    }

    /** Persist current recitation position for resume (v1.8). */
    public static void savePosition(Context ctx) {
        try {
            if (ctx != null && recitation != null && surah > 0 && mp != null) {
                int pos = mp.getCurrentPosition();
                int dur = mp.getDuration();
                if (pos > 15000 && (dur <= 0 || pos < dur - 15000))
                    Prefs.setResumePosition(ctx, recitation.code, surah, pos);
                else if (dur > 0 && pos >= dur - 15000)
                    Prefs.clearResumePosition(ctx, recitation.code, surah);
            }
        } catch (Throwable ignored) {}
    }
    public static void toggle() {
        if (mp == null) return;
        try {
            if (mp.isPlaying()) mp.pause(); else mp.start();
        } catch (Throwable ignored) {}
        notifyState();
    }
    public static void seekTo(int ms) { try { if (mp != null) mp.seekTo(ms); } catch (Throwable ignored) {} }

    public static void next(Context ctx) { step(ctx, 1); }
    public static void previous(Context ctx) { step(ctx, -1); }
    private static void step(Context ctx, int dir) {
        if (recitation == null) return;
        List<Integer> list = recitation.surahs;
        int idx = list.indexOf(surah);
        int nextIdx = idx + dir;
        if (nextIdx < 0 || nextIdx >= list.size()) { notifyState(); return; }
        play(ctx, recitation, list.get(nextIdx));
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
}
