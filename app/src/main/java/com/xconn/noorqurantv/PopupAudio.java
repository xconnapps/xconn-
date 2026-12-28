package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import java.util.Locale;

/**
 * Audio for popup windows (Hisn al-Muslim dua / test verse): streams the
 * official source MP3 at the user's chosen relative volume (system volume
 * is never changed), or falls back to Arabic TTS when the item has no
 * source audio and the device has an Arabic voice. One popup sound at a
 * time: play() stops any previous sound, stop() is called when the popup
 * dismisses (auto, close, open, snooze). Failures are silent; the popup
 * text always shows.
 */
public final class PopupAudio {
    private PopupAudio() {}

    private static MediaPlayer mp;
    private static TextToSpeech tts;
    private static AudioManager audioManager;
    private static int generation = 0;
    private static float volume = 0.65f;
    public static volatile String lastStatus = "";

    private static final AudioManager.OnAudioFocusChangeListener FOCUS =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) {
                    synchronized (PopupAudio.class) {
                        if (change == AudioManager.AUDIOFOCUS_LOSS
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            stopLocked();
                        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                            if (mp != null) try { mp.setVolume(volume * 0.3f, volume * 0.3f); }
                            catch (Throwable ignored) {}
                        } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                            if (mp != null) try { mp.setVolume(volume, volume); }
                            catch (Throwable ignored) {}
                        }
                    }
                }
            };

    /** Play popup audio if enabled. audioUrl may be null/empty -> TTS text. */
    public static synchronized void play(Context ctx, String audioUrl, String ttsText) {
        try { playInner(ctx, audioUrl, ttsText); } catch (Throwable ignored) {}
    }
    private static void playInner(Context ctx, String audioUrl, String ttsText) {
        stopLocked();
        if (!Prefs.popupAudioOn(ctx)) return;
        // v1.10.13: popup sound never interrupts a recitation.
        try {
            if (Player.isPlaying() || Player.isPreparing()) return;
        } catch (Throwable ignored) {}
        int pct = Prefs.popupVolumePercent(ctx);
        if (pct <= 0) return; // muted
        volume = pct / 100f;
        final int gen = ++generation;
        final Context app = ctx.getApplicationContext();
        if (audioUrl != null && !audioUrl.trim().isEmpty()) {
            playUrl(app, audioUrl.trim(), ttsText, gen);
        } else if (ttsText != null && !ttsText.trim().isEmpty()) {
            speak(app, ttsText.trim(), gen);
        }
    }

    /** Re-apply the volume setting to a sound that is already playing. */
    public static synchronized void applyVolume(Context ctx) {
        int pct = Prefs.popupVolumePercent(ctx);
        if (!Prefs.popupAudioOn(ctx) || pct <= 0) { stopLocked(); return; }
        volume = pct / 100f;
        if (mp != null) try { mp.setVolume(volume, volume); } catch (Throwable ignored) {}
        // TTS volume is fixed per utterance; next popup uses the new level.
    }

    public static synchronized void stop() { try { stopLocked(); } catch (Throwable ignored) {} }

    private static void stopLocked() {
        generation++;
        if (mp != null) {
            try { mp.stop(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
            mp = null;
        }
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) {}
            try { tts.shutdown(); } catch (Throwable ignored) {}
            tts = null;
        }
        abandonFocus();
    }

    private static boolean requestFocus(Context ctx) {
        // v1.10.13: simplest focus request, as in Player.
        try {
            audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return true;
            int result = audioManager.requestAudioFocus(FOCUS,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable e) { return true; }
    }

    private static void abandonFocus() {
        try {
            if (audioManager != null) audioManager.abandonAudioFocus(FOCUS);
        } catch (Throwable ignored) {}
    }

    private static void playUrl(final Context ctx, final String url, final String ttsText, final int gen) {
        if (!requestFocus(ctx)) return;
        try {
            mp = new MediaPlayer();
            mp.setVolume(volume, volume);
            // v1.10.13: plain data source, no attributes/headers.
            mp.setDataSource(url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    synchronized (PopupAudio.class) {
                        if (gen != generation || p != mp) return;
                        lastStatus = Lang.s("يعمل الصوت الآن");
                        try { p.setVolume(volume, volume); p.start(); }
                        catch (Throwable ignored) {}
                    }
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    synchronized (PopupAudio.class) { if (gen == generation) stopLocked(); }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    synchronized (PopupAudio.class) {
                        if (gen != generation) return true;
                        // Streaming failed: download to cache and play the
                        // local file (robust on receiver firmwares), else TTS.
                        if (mp != null) { try { mp.release(); } catch (Throwable ignored) {} mp = null; }
                        final String fUrl = url;
                        new Thread(new Runnable() {
                            @Override public void run() {
                                String local = null;
                                try { local = Api.downloadAudioToCache(ctx, fUrl); }
                                catch (Throwable ignored) {}
                                synchronized (PopupAudio.class) {
                                    if (gen != generation) return;
                                    if (local != null) {
                                        playUrl(ctx, local, ttsText, gen);
                                    } else if (ttsText != null && !ttsText.trim().isEmpty()) {
                                        speak(ctx, ttsText.trim(), gen);
                                    } else {
                                        abandonFocus();
                                    }
                                }
                            }
                        }).start();
                    }
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Throwable e) {
            synchronized (PopupAudio.class) {
                if (gen == generation && ttsText != null && !ttsText.trim().isEmpty()) {
                    speak(ctx, ttsText.trim(), gen);
                }
            }
        }
    }

    private static void speak(final Context ctx, final String text, final int gen) {
        if (!requestFocus(ctx)) return;
        try {
            tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener() {
                @Override public void onInit(int status) {
                    synchronized (PopupAudio.class) {
                        if (gen != generation || tts == null) return;
                        if (status != TextToSpeech.SUCCESS) { stopLocked(); return; }
                        Locale arabic = new Locale("ar");
                        int available = tts.isLanguageAvailable(arabic);
                        if (available < TextToSpeech.LANG_AVAILABLE) {
                            stopLocked(); // no Arabic voice: text only, silently
                            return;
                        }
                        tts.setLanguage(arabic);
                        Bundle params = new Bundle();
                        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume);
                        params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM,
                                AudioManager.STREAM_MUSIC);
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "xconn_popup");
                    }
                }
            });
        } catch (Throwable ignored) {}
    }
}
