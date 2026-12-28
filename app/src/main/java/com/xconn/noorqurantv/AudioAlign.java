package com.xconn.noorqurantv;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * v1.10.28 (Ali: tracking is still bad, radical fix).
 *
 * For recitations without exact-file word timings, the prior
 * timings (same reciter, another session) or the letter-count
 * estimate are only a shape: their ayah boundaries can sit
 * seconds away from what is heard. The downloaded audio file
 * itself knows where the reciter actually paused. This class
 * decodes the local MP3 (MediaExtractor/MediaCodec, no extra
 * library), builds a 20 ms RMS envelope, finds real pauses
 * (>=180 ms of near-silence), and snaps each ayah boundary to
 * the voice resumption after the nearest strong pause within
 * a bounded window. Word timings inside an ayah shift with
 * their ayah, preserving their relative places. A boundary
 * with no convincing pause nearby is left exactly as the
 * prior put it — never moved on a guess.
 *
 * Computer check before shipping (real files, exact dataset
 * timings as ground truth): pause-snapping a close prior put
 * 77/82 Ya-Sin ayah starts within 1 s for al-Qatami (prior
 * 68/82) and 28-29/29 for as-Sudais al-Mulk; snapping a far
 * prior does not rescue it, hence the bounded window and the
 * honest approximate note in the UI. Exact-file timings
 * (139 recitations) are never snapped.
 */
public final class AudioAlign {
    private AudioAlign() {}

    private static String cachedKey = "";
    private static List<long[]> cachedPauses; // [resumeMs, pauseMs]

    /** Pause resumptions in the local file, cached per file. */
    public static synchronized List<long[]> pauses(String localPath) {
        try {
            if (localPath == null || localPath.isEmpty()) return null;
            File f = new File(localPath);
            if (!f.exists() || f.length() < 10000) return null;
            String key = localPath + "|" + f.length();
            if (key.equals(cachedKey) && cachedPauses != null)
                return cachedPauses;
            float[] rms = envelope(localPath);
            if (rms == null || rms.length < 100) return null;
            List<long[]> out = pausesFromEnvelope(rms);
            cachedKey = key;
            cachedPauses = out;
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    static List<long[]> pausesFromEnvelope(float[] rms) {
        int T = rms.length;
        float[] sorted = rms.clone();
        java.util.Arrays.sort(sorted);
        float noise = sorted[(int) (T * 0.1)];
        float med = sorted[T / 2];
        float thr = Math.max(noise * 2.2f, Math.max(med * 0.18f, 120f));
        boolean[] speech = new boolean[T];
        for (int i = 0; i < T; i++) speech[i] = rms[i] > thr;
        fill(speech, false, 6); // gaps <120 ms are not pauses
        fill(speech, true, 4);  // bursts <80 ms are not speech
        List<long[]> out = new ArrayList<>();
        int i = 0;
        while (i < T) {
            if (!speech[i]) {
                int j = i;
                while (j < T && !speech[j]) j++;
                if (j - i >= 9 && i > 15 && j < T - 5)
                    out.add(new long[]{j * 20L, (j - i) * 20L});
                i = j;
            } else i++;
        }
        return out;
    }

    private static void fill(boolean[] a, boolean val, int maxLen) {
        int T = a.length, i = 0;
        while (i < T) {
            if (a[i] == val) {
                int j = i;
                while (j < T && a[j] == val) j++;
                if (j - i <= maxLen)
                    for (int k = i; k < j; k++) a[k] = !val;
                i = j;
            } else i++;
        }
    }

    /**
     * Snap ayah boundaries in {@code timings} (sorted by start,
     * word=0 ayah-level or word-level) to pause resumptions.
     * Returns how many boundaries moved. Each ayah's timings
     * shift by its boundary delta; monotonicity is preserved
     * and a boundary never crosses its neighbours.
     */
    public static int snapAyahBoundaries(List<Api.Timing> timings,
            List<long[]> pauses, int audioDurMs) {
        try {
            if (timings == null || timings.isEmpty()
                    || pauses == null || pauses.isEmpty()) return 0;
            // Ayah starts in order of appearance.
            List<Integer> ayahs = new ArrayList<>();
            List<Long> starts = new ArrayList<>();
            for (Api.Timing t : timings) {
                if (!ayahs.contains(t.ayah)) {
                    ayahs.add(t.ayah);
                    starts.add(t.startMs);
                }
            }
            if (ayahs.size() < 2) return 0;
            long[] delta = new long[ayahs.size()];
            int moved = 0;
            long prevBoundary = 0;
            for (int k = 1; k < ayahs.size(); k++) {
                long prior = starts.get(k);
                long segBefore = prior - starts.get(k - 1);
                long segAfter = (k + 1 < ayahs.size()
                        ? starts.get(k + 1) : audioDurMs) - prior;
                long window = Math.min(4000,
                        Math.max(600, Math.min(segBefore, segAfter) / 3));
                long bestResume = -1, bestScore = Long.MAX_VALUE;
                for (long[] p : pauses) {
                    long resume = p[0], pauseMs = p[1];
                    if (resume < prior - window || resume > prior + window)
                        continue;
                    if (resume <= prevBoundary + 400) continue;
                    // Prefer close boundaries after long pauses.
                    long score = Math.abs(resume - prior)
                            - Math.min(pauseMs, 1500) / 2;
                    if (score < bestScore) {
                        bestScore = score;
                        bestResume = resume;
                    }
                }
                if (bestResume > 0 && Math.abs(bestResume - prior) >= 120) {
                    delta[k] = bestResume - prior;
                    moved++;
                    prevBoundary = bestResume;
                } else {
                    prevBoundary = prior;
                }
            }
            if (moved == 0) return 0;
            for (Api.Timing t : timings) {
                int k = ayahs.indexOf(t.ayah);
                if (k > 0 && delta[k] != 0) {
                    t.startMs = Math.max(0, t.startMs + delta[k]);
                    t.endMs = Math.max(t.startMs, t.endMs + delta[k]);
                }
            }
            java.util.Collections.sort(timings,
                    new java.util.Comparator<Api.Timing>() {
                @Override public int compare(Api.Timing a, Api.Timing b) {
                    return Long.compare(a.startMs, b.startMs);
                }
            });
            return moved;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Decode to 20 ms RMS frames (mono mixdown). Null on failure. */
    private static float[] envelope(String path) {
        MediaExtractor ex = null;
        MediaCodec codec = null;
        try {
            ex = new MediaExtractor();
            ex.setDataSource(path);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i; format = f; break;
                }
            }
            if (track < 0 || format == null) return null;
            ex.selectTrack(track);
            int sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 1;
            if (sampleRate <= 0) sampleRate = 44100;
            if (channels <= 0) channels = 1;
            String mime = format.getString(MediaFormat.KEY_MIME);
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();
            // v1.10.29 (Ali: audio stops every second while
            // tracking): decoding the whole file at full speed
            // starved playback on weak receivers. Run at
            // background priority and yield regularly so the
            // playing audio always wins; snapping a few seconds
            // later is fine, cutting the recitation is not.
            try { android.os.Process.setThreadPriority(
                    android.os.Process.THREAD_PRIORITY_BACKGROUND); }
            catch (Throwable ignored) {}
            int frameSamples = Math.max(1, sampleRate / 50); // 20 ms
            List<Float> frames = new ArrayList<>();
            double sumSq = 0;
            int count = 0;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            long deadline = System.currentTimeMillis() + 120000;
            while (!outputDone && System.currentTimeMillis() < deadline) {
                if (!inputDone) {
                    int inIdx = codec.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer in = codec.getInputBuffer(inIdx);
                        int size = ex.readSampleData(in, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, size,
                                    ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 10000);
                if (outIdx >= 0) {
                    ByteBuffer out = codec.getOutputBuffer(outIdx);
                    if (out != null && info.size > 0) {
                        out.position(info.offset);
                        out.limit(info.offset + info.size);
                        while (out.remaining() >= 2 * channels) {
                            double mono = 0;
                            for (int c = 0; c < channels; c++)
                                mono += out.getShort();
                            mono /= channels;
                            sumSq += mono * mono;
                            count++;
                            if (count >= frameSamples) {
                                frames.add((float) Math.sqrt(sumSq / count));
                                sumSq = 0; count = 0;
                                if (frames.size() % 250 == 0) {
                                    // ~5 s of audio decoded: yield
                                    // the CPU to playback briefly.
                                    try { Thread.sleep(30); }
                                    catch (Throwable ignored) {}
                                }
                                if (frames.size() > 200000) { // ~66 min cap
                                    codec.releaseOutputBuffer(outIdx, false);
                                    return toArray(frames);
                                }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0)
                        outputDone = true;
                }
            }
            if (count > 0) frames.add((float) Math.sqrt(sumSq / count));
            return frames.size() < 100 ? null : toArray(frames);
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (codec != null) { codec.stop(); codec.release(); } }
            catch (Throwable ignored) {}
            try { if (ex != null) ex.release(); } catch (Throwable ignored) {}
        }
    }

    private static float[] toArray(List<Float> frames) {
        float[] out = new float[frames.size()];
        for (int i = 0; i < frames.size(); i++) out[i] = frames.get(i);
        return out;
    }
}
