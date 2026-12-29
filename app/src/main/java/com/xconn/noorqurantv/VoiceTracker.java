package com.xconn.noorqurantv;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.List;

/**
 * v1.10.25 test (Ali): voice-recognition tracking as an EXTRA option
 * beside the timing tracking, never a replacement. The app listens to
 * the recitation playing aloud (device microphone) and recognizes the
 * spoken Arabic words; MainActivity matches them against the surah
 * text near the current position and highlights the current word —
 * mainly for reciters with no exact timings.
 *
 * Continuous listening on top of the one-shot SpeechRecognizer: each
 * utterance/error restarts listening while wanted. All paths are
 * guarded against Throwable; a missing recognition service reports
 * onUnavailable once and stops, never touching playback.
 */
public final class VoiceTracker {
    public interface Listener {
        /** Recognized alternatives (best first), partial or final. */
        void onWords(List<String> alternatives);
        /** No recognition service on this device, or it keeps failing. */
        void onUnavailable();
        /** Listening actually started. */
        void onListening();
    }

    private final Context ctx;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean wanted = false;
    private boolean listening = false;
    private int hardFailures = 0;
    private boolean unavailableReported = false;
    // v1.10.45 (Ali: the recitation closes every second with
    // voice tracking on): many recognizers ignore the minimum
    // utterance extras and error out almost immediately
    // (NO_MATCH / timeout / busy), and every restart grabs
    // transient audio focus and beeps/ducks the recitation.
    // Restarting after ~1s therefore cut the reading every
    // second. Sessions are now spaced at least MIN_GAP apart,
    // empty/fast sessions back off progressively, and a
    // recognizer that keeps failing fast is given up quietly
    // for the session instead of spinning against playback.
    private static final long MIN_SESSION_GAP_MS = 8000;
    private long lastStartMs = 0;
    private long sessionStartMs = 0;
    private int emptyStreak = 0;
    private int restartSeq = 0;

    public VoiceTracker(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
    }

    public static boolean isAvailable(Context ctx) {
        try { return SpeechRecognizer.isRecognitionAvailable(ctx); }
        catch (Throwable t) { return false; }
    }

    public boolean isWanted() { return wanted; }

    public void start() {
        try {
            if (wanted) return;
            if (!isAvailable(ctx)) { reportUnavailable(); return; }
            wanted = true;
            hardFailures = 0;
            emptyStreak = 0;
            lastStartMs = 0;
            startOnce();
        } catch (Throwable t) { reportUnavailable(); }
    }

    public void stop() {
        wanted = false;
        listening = false;
        restartSeq++;
        try { ui.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        try {
            if (recognizer != null) {
                try { recognizer.stopListening(); } catch (Throwable ignored) {}
                try { recognizer.cancel(); } catch (Throwable ignored) {}
                try { recognizer.destroy(); } catch (Throwable ignored) {}
                recognizer = null;
            }
        } catch (Throwable ignored) {}
    }

    private void reportUnavailable() {
        wanted = false;
        listening = false;
        if (unavailableReported) return;
        unavailableReported = true;
        try { listener.onUnavailable(); } catch (Throwable ignored) {}
    }

    private void restartLater(long delayMs) {
        if (!wanted) return;
        listening = false;
        // Never restart listening sooner than MIN_SESSION_GAP_MS
        // after the previous start, whatever the recognizer did.
        long sinceStart = System.currentTimeMillis() - lastStartMs;
        long wait = Math.max(delayMs, MIN_SESSION_GAP_MS - sinceStart);
        final int seq = ++restartSeq;
        try {
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        if (!wanted || seq != restartSeq) return;
                        // Clear any half-open session first so the
                        // next start cannot fail RECOGNIZER_BUSY
                        // and loop; its error callback is ignored
                        // because listening is already false and a
                        // newer restart owns the sequence.
                        if (recognizer != null) {
                            try { recognizer.cancel(); }
                            catch (Throwable ignored) {}
                        }
                        startOnce();
                    } catch (Throwable ignored) {}
                }
            }, wait);
        } catch (Throwable ignored) {}
    }

    /** A session that ended almost immediately with nothing
     *  heard: back off more each time, and after repeated fast
     *  failures stop quietly for this session (timing tracking
     *  carries on; playback is never disturbed). Returns true
     *  when it gave up. */
    private boolean noteEmptySession() {
        long lived = System.currentTimeMillis() - sessionStartMs;
        if (lived >= 4000) { emptyStreak = 0; return false; }
        emptyStreak++;
        if (emptyStreak >= 4) { reportUnavailable(); return true; }
        return false;
    }
    private long emptyBackoffMs() {
        // 8s gap floor applies on top of this in restartLater.
        return emptyStreak <= 1 ? 4000 : emptyStreak == 2 ? 10000 : 20000;
    }

    private void startOnce() {
        try {
            if (!wanted || listening) return;
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
                recognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle p) {
                        try { listener.onListening(); } catch (Throwable ignored) {}
                    }
                    @Override public void onBeginningOfSpeech() {}
                    @Override public void onRmsChanged(float rmsdB) {}
                    @Override public void onBufferReceived(byte[] buffer) {}
                    @Override public void onEndOfSpeech() {}
                    @Override public void onError(int error) {
                        try {
                            listening = false;
                            if (!wanted) return;
                            if (error == SpeechRecognizer.ERROR_NO_MATCH
                                    || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                                    || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                                // Silence / no match between ayahs:
                                // keep listening, but spaced out —
                                // never a restart every second
                                // against the recitation (v1.10.45).
                                if (!noteEmptySession())
                                    restartLater(emptyBackoffMs());
                            } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                                reportUnavailable();
                            } else {
                                // Network / audio / client errors:
                                // back off progressively, and give
                                // up quietly after repeats instead
                                // of spinning against playback.
                                hardFailures++;
                                if (hardFailures >= 4) reportUnavailable();
                                else restartLater(hardFailures * 8000L);
                            }
                        } catch (Throwable ignored) {}
                    }
                    @Override public void onResults(Bundle results) {
                        try {
                            listening = false;
                            hardFailures = 0;
                            boolean heard = results != null
                                    && results.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION)
                                        != null
                                    && !results.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION)
                                        .isEmpty();
                            deliver(results);
                            if (heard) {
                                emptyStreak = 0;
                                restartLater(2500);
                            } else if (!noteEmptySession()) {
                                restartLater(emptyBackoffMs());
                            }
                        } catch (Throwable ignored) {}
                    }
                    @Override public void onPartialResults(Bundle partial) {
                        try { deliver(partial); } catch (Throwable ignored) {}
                    }
                    @Override public void onEvent(int eventType, Bundle params) {}
                });
            }
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            // Recitation is Arabic whatever the UI language is.
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA");
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA");
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            // v1.10.29: longer minimum utterance = fewer
            // recognizer restarts; each restart can duck or
            // briefly pause playback on some devices (Ali:
            // audio stops every second while tracking).
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 6000);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800);
            listening = true;
            lastStartMs = System.currentTimeMillis();
            sessionStartMs = lastStartMs;
            recognizer.startListening(intent);
        } catch (Throwable t) {
            listening = false;
            hardFailures++;
            if (hardFailures >= 4) reportUnavailable();
            else restartLater(hardFailures * 8000L);
        }
    }

    private void deliver(Bundle results) {
        try {
            if (results == null || !wanted) return;
            ArrayList<String> matches =
                    results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (matches == null || matches.isEmpty()) return;
            listener.onWords(matches);
        } catch (Throwable ignored) {}
    }

    // ---------- Arabic normalization + matching ----------

    /** Strip diacritics/tatweel and unify letter forms so recognized
     *  speech can match Uthmani text. */
    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u064B' && c <= '\u0652') continue; // harakat
            if (c == '\u0670' || c == '\u0640' || c == '\u0654' || c == '\u0655') continue;
            if (c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ') c = 'ا';
            else if (c == 'ة') c = 'ه';
            else if (c == 'ى') c = 'ي';
            else if (c == 'ؤ') c = 'و';
            else if (c == 'ئ') c = 'ي';
            if (Character.isLetterOrDigit(c)) out.append(c);
            else if (Character.isWhitespace(c)) out.append(' ');
        }
        return out.toString().trim().replaceAll("\\s+", " ");
    }

    public static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        String n = normalize(s);
        if (n.isEmpty()) return out;
        for (String t : n.split(" ")) if (!t.isEmpty()) out.add(t);
        return out;
    }

    private static boolean wordMatch(String a, String b) {
        if (a.equals(b)) return true;
        if (a.length() >= 3 && b.length() >= 3
                && (a.startsWith(b) || b.startsWith(a))) return true;
        if (a.length() >= 4 && b.length() >= 4
                && Math.abs(a.length() - b.length()) <= 1) {
            // edit distance <= 1
            int i = 0, j = 0, edits = 0;
            while (i < a.length() && j < b.length()) {
                if (a.charAt(i) == b.charAt(j)) { i++; j++; }
                else {
                    edits++;
                    if (edits > 1) return false;
                    if (a.length() > b.length()) i++;
                    else if (b.length() > a.length()) j++;
                    else { i++; j++; }
                }
            }
            edits += (a.length() - i) + (b.length() - j);
            return edits <= 1;
        }
        return false;
    }

    /**
     * Match recognized tokens against the flat normalized surah words
     * near the anchor (current position). Returns the flat index of
     * the last matched word, or -1. Requires a 2-word sequence match,
     * or one long distinctive word occurring once in the window, so a
     * stray recognition never jumps the highlight confidently wrong.
     */
    public static int matchIndex(List<String> flatWords, List<String> heard,
                                 int anchor) {
        try {
            if (flatWords == null || flatWords.isEmpty()
                    || heard == null || heard.isEmpty()) return -1;
            int n = heard.size();
            List<String> tail = heard.subList(Math.max(0, n - 6), n);
            int lo = Math.max(0, anchor - 12);
            int hi = Math.min(flatWords.size() - 1, anchor + 140);
            int bestIdx = -1, bestScore = 0;
            for (int end = lo; end <= hi; end++) {
                int score = 0;
                for (int k = 0; k < tail.size(); k++) {
                    int wi = end - (tail.size() - 1 - k);
                    if (wi < 0) break;
                    if (wordMatch(tail.get(k), flatWords.get(wi))) score++;
                    else if (k == tail.size() - 1) { score = -1; break; }
                }
                if (score > bestScore) { bestScore = score; bestIdx = end; }
            }
            if (bestScore >= 2) return bestIdx;
            if (bestScore == 1 && bestIdx >= 0) {
                String w = flatWords.get(bestIdx);
                if (w.length() < 5) return -1;
                int count = 0;
                for (int i = lo; i <= hi; i++)
                    if (wordMatch(w, flatWords.get(i))) count++;
                if (count == 1) return bestIdx;
            }
            return -1;
        } catch (Throwable t) { return -1; }
    }
}
