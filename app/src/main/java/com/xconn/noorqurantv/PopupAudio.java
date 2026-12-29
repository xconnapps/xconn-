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
    private static boolean adhanMode = false;
    private static boolean adhanPausedByFocus = false;
    private static long adhanPopupUntilMs = 0L;
    private static long cachedAdhanDurationMs = 0L;
    private static String cachedAdhanVoiceId = null;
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
                        if (adhanMode && change == AudioManager.AUDIOFOCUS_LOSS) {
                            // v1.10.48 (Ali): the adhan and its popup
                            // stay until the adhan is complete. A
                            // permanent focus loss pauses it and the
                            // gain below resumes it; transient loss
                            // only ducks, never cuts it off.
                            if (mp != null) {
                                try { mp.pause(); adhanPausedByFocus = true; }
                                catch (Throwable ignored) {}
                            }
                        } else if (change == AudioManager.AUDIOFOCUS_LOSS
                                || (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT && !adhanMode)) {
                            stopLocked();
                        } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                            if (mp != null) try { mp.setVolume(volume * 0.3f, volume * 0.3f); }
                            catch (Throwable ignored) {}
                        } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                            if (mp != null) {
                                try { mp.setVolume(volume, volume); }
                                catch (Throwable ignored) {}
                                if (adhanMode && adhanPausedByFocus) {
                                    adhanPausedByFocus = false;
                                    try { mp.start(); } catch (Throwable ignored) {}
                                }
                            }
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
        if (adhanMode) adhanPopupUntilMs = 0L;
        stopLocked();
        fireFinished();
    }

    /** v1.10.48 (Ali): duration of the bundled adhan itself, read
     *  from the file, so the prayer popup can stay exactly until
     *  the adhan is complete (and a longer adhan Ali sends later
     *  needs no new fixed cap). Falls back to the current Makkah
     *  recording's length if metadata cannot be read. */
    public static synchronized long adhanDurationMs(Context ctx) {
        // v1.10.49 (Ali): the popup stays for the chosen voice's
        // own length, so the duration follows the selection.
        String voiceId = Prefs.adhanVoiceId(ctx);
        if (cachedAdhanDurationMs > 0 && voiceId.equals(cachedAdhanVoiceId))
            return cachedAdhanDurationMs;
        AdhanVoices.Voice voice = AdhanVoices.selected(ctx);
        if (voice != null && voice.durationSec > 10) {
            cachedAdhanDurationMs = voice.durationSec * 1000L;
            cachedAdhanVoiceId = voiceId;
            return cachedAdhanDurationMs;
        }
        long duration = 190000L;
        android.media.MediaMetadataRetriever mmr = null;
        AssetFileDescriptor afd = null;
        try {
            afd = ctx.getAssets().openFd("audio/adhan.mp3");
            mmr = new android.media.MediaMetadataRetriever();
            mmr.setDataSource(afd.getFileDescriptor(),
                    afd.getStartOffset(), afd.getLength());
            String d = mmr.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (d != null) {
                long parsed = Long.parseLong(d);
                if (parsed > 10000L) duration = parsed;
            }
        } catch (Throwable ignored) {
        } finally {
            if (mmr != null) try { mmr.release(); } catch (Throwable ignored) {}
            if (afd != null) try { afd.close(); } catch (Throwable ignored) {}
        }
        cachedAdhanDurationMs = duration;
        cachedAdhanVoiceId = voiceId;
        return duration;
    }

    /** Mark that an adhan popup is showing for the whole adhan:
     *  no other popup may replace it or its banner meanwhile. */
    public static synchronized long noteAdhanPopup(Context ctx) {
        long duration = adhanDurationMs(ctx);
        adhanPopupUntilMs = System.currentTimeMillis() + duration + 1500L;
        return duration;
    }

    public static synchronized boolean adhanActive() {
        return System.currentTimeMillis() < adhanPopupUntilMs
                || (adhanMode && mp != null);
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
            adhanMode = adhan;
            adhanPausedByFocus = false;
            resumeRecitation = Player.pauseForInterruption();
            final int gen = ++generation;
            final Context app = ctx.getApplicationContext();
            if (adhan) { playAdhan(app, gen); return true; }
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
    /** v1.10.49 (Ali): play the chosen Assabile voice — its
     *  downloaded copy first, then its stream from the source,
     *  then the bundled Haram adhan if both fail, so the prayer
     *  adhan never goes silent. */
    private static void playAdhan(final Context ctx, final int gen) {
        AdhanVoices.Voice voice = AdhanVoices.selected(ctx);
        if (voice == null) { playAdhanAsset(ctx, gen); return; }
        AdhanVoices.ensureCached(ctx);
        java.io.File cached = AdhanVoices.cachedFile(ctx, voice);
        playAdhanSource(ctx, gen, cached != null ? cached.getAbsolutePath() : voice.url, true);
    }

    private static void playAdhanSource(final Context ctx, final int gen,
                                        final String source, final boolean fallback) {
        if (!requestFocus(ctx)) { stopLocked(); return; }
        try {
            mp = new MediaPlayer();
            mp.setVolume(volume, volume);
            mp.setDataSource(source);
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
                        if (gen != generation) return true;
                        try { CrashLog.recordMessage(ctx, "صوت الأذان",
                                "voice player what=" + what + " extra=" + extra); }
                        catch (Throwable ignored) {}
                        if (fallback) {
                            // Chosen voice unreachable: the bundled
                            // Haram adhan sounds instead.
                            if (mp != null) {
                                try { mp.release(); } catch (Throwable ignored) {}
                                mp = null;
                            }
                            playAdhanAsset(ctx, gen);
                        } else finishLocked();
                    }
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Throwable t) {
            try { CrashLog.record(ctx, "تشغيل الأذان", t); } catch (Throwable ignored) {}
            if (fallback) playAdhanAsset(ctx, gen);
            else stopLocked();
        }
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

    public static synchronized boolean adhanPlaying() {
        return adhanMode && mp != null;
    }

    public static synchronized void stop() {
        adhanPopupUntilMs = 0L;
        try { stopLocked(); } catch (Throwable ignored) {}
    }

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
            adhanMode = false;
            adhanPausedByFocus = false;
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
