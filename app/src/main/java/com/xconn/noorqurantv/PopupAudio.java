package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.content.res.AssetFileDescriptor;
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
    private static boolean prayerMode = false;
    // v1.10.24 (Ali): a popup with sound stays until its sound
    // ends, then goes — no fixed duration cutting it off. The
    // popup registers here and is dismissed on natural finish
    // (completion / TTS done / failure with nothing left to
    // play); an external stop() (close/open/auto) never fires it.
    private static Runnable onFinished;
    private static boolean resumeRecitation = false;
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

    public static synchronized void setOnFinished(Runnable r) {
        onFinished = r;
    }
    private static void fireFinished() {
        Runnable r = onFinished;
        onFinished = null;
        if (r != null) try { r.run(); } catch (Throwable ignored) {}
    }
    /** Natural end of the sound: clean up, then tell the popup. */
    private static void finishLocked() {
        stopLocked();
        fireFinished();
    }

    /** Play popup audio if enabled. audioUrl may be null/empty -> TTS text.
     *  Returns true when a sound is actually being attempted, so
     *  the popup waits for it to end instead of a fixed timer. */
    public static synchronized boolean play(Context ctx, String audioUrl, String ttsText) {
        try { return playInner(ctx, audioUrl, ttsText); }
        catch (Throwable ignored) { return false; }
    }
    private static boolean playInner(Context ctx, String audioUrl, String ttsText) {
        stopLocked();
        if (!Prefs.popupAudioOn(ctx)) return false;
        // v1.10.13: popup sound never interrupts a recitation.
        try {
            if (Player.isPlaying() || Player.isPreparing()) return false;
        } catch (Throwable ignored) {}
        int pct = Prefs.popupVolumePercent(ctx);
        if (pct <= 0) return false; // muted
        volume = pct / 100f;
        final int gen = ++generation;
        final Context app = ctx.getApplicationContext();
        if (audioUrl != null && !audioUrl.trim().isEmpty()) {
            playUrl(app, audioUrl.trim(), ttsText, gen);
            return true;
        } else if (ttsText != null && !ttsText.trim().isEmpty()) {
            speak(app, ttsText.trim(), gen);
            return true;
        }
        return false;
    }

    /**
     * v1.10.16: adhan (bundled Makkah recording) or spoken prayer-
     * approach announcement. Independent of the Hisn popup sound
     * option; pauses a recitation and resumes it afterwards.
     * kind: "adhan" or "prayer_pre_voice"; ttsText is the spoken
     * announcement for the latter (already localized).
     */
    public static synchronized boolean playPrayer(Context ctx, String kind, String ttsText) {
        try {
            stopLocked();
            boolean adhan = "adhan".equals(kind);
            if (adhan ? !Prefs.adhanAudioOn(ctx) : !Prefs.prayerPreVoiceOn(ctx)) return false;
            int pct = Prefs.prayerAudioVolumePercent(ctx);
            if (pct <= 0) return false;
            volume = pct / 100f;
            prayerMode = true;
            resumeRecitation = Player.pauseForInterruption();
            final int gen = ++generation;
            final Context app = ctx.getApplicationContext();
            if (adhan) { playAdhanAsset(app, gen); return true; }
            else if (ttsText != null && !ttsText.trim().isEmpty()) {
                speakLocalized(app, ttsText.trim(), gen);
                return true;
            } else stopLocked();
        } catch (Throwable t) {
            try { CrashLog.record(ctx, "صوت الأذان/تنبيه الصلاة", t); } catch (Throwable ignored) {}
            try { stopLocked(); } catch (Throwable ignored) {}
        }
        return false;
    }
    private static void playAdhanAsset(final Context ctx, final int gen) {
        if (!requestFocus(ctx)) { stopLocked(); return; }
        AssetFileDescriptor afd = null;
        try {
            afd = ctx.getAssets().openFd("audio/adhan.mp3");
            mp = new MediaPlayer();
            mp.setVolume(volume, volume);
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer p) {
                    synchronized (PopupAudio.class) {
                        if (gen != generation || p != mp) return;
                        lastStatus = Lang.s("يعمل الصوت الآن");
                        try { p.setVolume(volume, volume); p.start(); }
                        catch (Throwable ignored) { stopLocked(); }
                    }
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer p) {
                    synchronized (PopupAudio.class) { if (gen == generation) finishLocked(); }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer p, int what, int extra) {
                    synchronized (PopupAudio.class) {
                        if (gen == generation) {
                            try { CrashLog.recordMessage(ctx, "صوت الأذان",
                                    "player what=" + what + " extra=" + extra); }
                            catch (Throwable ignored) {}
                            finishLocked();
                        }
                    }
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Throwable t) {
            try { CrashLog.record(ctx, "تشغيل الأذان", t); } catch (Throwable ignored) {}
            stopLocked();
        } finally {
            if (afd != null) try { afd.close(); } catch (Throwable ignored) {}
        }
    }
    /** Re-apply the prayer volume setting to a playing adhan/voice. */
    public static synchronized void applyPrayerVolume(Context ctx) {
        if (!prayerMode) return;
        int pct = Prefs.prayerAudioVolumePercent(ctx);
        if (pct <= 0) { stopLocked(); return; }
        volume = pct / 100f;
        if (mp != null) try { mp.setVolume(volume, volume); } catch (Throwable ignored) {}
    }

    /** Re-apply the volume setting to a sound that is already playing. */
    public static synchronized void applyVolume(Context ctx) {
        if (prayerMode) { applyPrayerVolume(ctx); return; }
        int pct = Prefs.popupVolumePercent(ctx);
        if (!Prefs.popupAudioOn(ctx) || pct <= 0) { stopLocked(); return; }
        volume = pct / 100f;
        if (mp != null) try { mp.setVolume(volume, volume); } catch (Throwable ignored) {}
        // TTS volume is fixed per utterance; next popup uses the new level.
    }

    public static synchronized void stop() { try { stopLocked(); } catch (Throwable ignored) {} }

    /** v1.10.38 (Ali: popup sound stops while the Qur'an is
     *  playing in the app): starting/resuming a recitation
     *  silences any popup sound already sounding, so it never
     *  competes with the recitation. The adhan / prayer voice
     *  alone stays as it is (it pauses and resumes the
     *  recitation itself). play() above already refuses to
     *  start while a recitation plays or prepares. */
    public static synchronized void stopNonPrayer() {
        try { if (!prayerMode) stopLocked(); } catch (Throwable ignored) {}
    }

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
        if (prayerMode) {
            prayerMode = false;
            if (resumeRecitation) {
                resumeRecitation = false;
                Player.resumeAfterInterruption();
            }
        }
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
                    synchronized (PopupAudio.class) { if (gen == generation) finishLocked(); }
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
                                        finishLocked();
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

    private static void speakLocalized(final Context ctx, final String text, final int gen) {
        if (!requestFocus(ctx)) { stopLocked(); return; }
        try {
            tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener() {
                @Override public void onInit(int status) {
                    synchronized (PopupAudio.class) {
                        if (gen != generation || tts == null) return;
                        if (status != TextToSpeech.SUCCESS) { finishLocked(); return; }
                        String code = Lang.code(ctx);
                        Locale want = Lang.EN.equals(code) ? Locale.ENGLISH
                                : Lang.FR.equals(code) ? Locale.FRENCH : new Locale("ar");
                        int available = tts.isLanguageAvailable(want);
                        if (available < TextToSpeech.LANG_AVAILABLE) {
                            // Fall back to Arabic voice/text if present.
                            Locale arabic = new Locale("ar");
                            if (tts.isLanguageAvailable(arabic) < TextToSpeech.LANG_AVAILABLE) {
                                finishLocked(); return;
                            }
                            tts.setLanguage(arabic);
                        } else {
                            tts.setLanguage(want);
                        }
                        try {
                            tts.setOnUtteranceProgressListener(
                                    new android.speech.tts.UtteranceProgressListener() {
                                @Override public void onStart(String id) {}
                                @Override public void onDone(String id) {
                                    synchronized (PopupAudio.class) {
                                        if (gen == generation) finishLocked();
                                    }
                                }
                                @Override public void onError(String id) {
                                    synchronized (PopupAudio.class) {
                                        if (gen == generation) finishLocked();
                                    }
                                }
                            });
                        } catch (Throwable ignored) {}
                        Bundle params = new Bundle();
                        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume);
                        params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM,
                                AudioManager.STREAM_MUSIC);
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "xconn_prayer");
                    }
                }
            });
        } catch (Throwable t) { stopLocked(); }
    }
    private static void speak(final Context ctx, final String text, final int gen) {
        if (!requestFocus(ctx)) return;
        try {
            tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener() {
                @Override public void onInit(int status) {
                    synchronized (PopupAudio.class) {
                        if (gen != generation || tts == null) return;
                        if (status != TextToSpeech.SUCCESS) { finishLocked(); return; }
                        Locale arabic = new Locale("ar");
                        int available = tts.isLanguageAvailable(arabic);
                        if (available < TextToSpeech.LANG_AVAILABLE) {
                            finishLocked(); // no Arabic voice: text only
                            return;
                        }
                        tts.setLanguage(arabic);
                        try {
                            tts.setOnUtteranceProgressListener(
                                    new android.speech.tts.UtteranceProgressListener() {
                                @Override public void onStart(String id) {}
                                @Override public void onDone(String id) {
                                    synchronized (PopupAudio.class) {
                                        if (gen == generation) finishLocked();
                                    }
                                }
                                @Override public void onError(String id) {
                                    synchronized (PopupAudio.class) {
                                        if (gen == generation) finishLocked();
                                    }
                                }
                            });
                        } catch (Throwable ignored) {}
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
