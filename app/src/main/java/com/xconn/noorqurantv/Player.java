package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaDataSource;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.PowerManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * App-wide audio player singleton.
 *
 * v1.10.19 TEST (Ali: audio still does not arrive; do everything,
 * change sources if needed, and do NOT push mandatory until fixed):
 * every network path through the receiver's native MediaPlayer
 * (stagefright) has failed on Ali's receiver — direct MP3Quran
 * servers after their 301s, direct CDN, Assabile and SurahQuran
 * links that return healthy 206 audio on a computer, a local
 * proxy, and the restored simplest player. The counter starts
 * then returns to zero and what=-38 was seen. Yet the app's own
 * HttpURLConnection fetches the sources' pages/indexes fine on
 * the same receiver, and both hosts are Cloudflare requiring
 * TLS 1.2+ (1.0/1.1 refused, tested 2026-12-28). Strongest
 * hypothesis: the receiver firmware's native player network/TLS
 * stack cannot fetch these modern HTTPS hosts, while the app's
 * Java stack can.
 *
 * So this test build's PRIMARY path downloads the MP3 through the
 * app's own connection (browser UA, redirects followed in-app,
 * progress shown) into the cache and plays the LOCAL FILE with
 * MediaPlayer — the native player never touches the network.
 * Fallbacks, in order, each logged in detail to «آخر خطأ مسجل»:
 * the other source's link downloaded the same way, direct
 * MediaPlayer on the https link, direct MediaPlayer on the http
 * variant. Cached files replay instantly. Generic streams
 * (radio/HLS) still play directly; generic MP3 files download.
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
    private static int generation = 0;
    private static volatile String status = "";
    // v1.10.26: source URL of the audio actually playing, so
    // tracking can prefer timings made for that exact file
    // (Assabile full-surah set / MP3Quran fallback candidate)
    // over same-reciter timings of a different recording.
    private static volatile String currentSourceUrl = "";
    private static volatile String currentLocalPath = "";
    private static volatile int downloadPct = -1;

    // v1.10.45 (Ali: with voice tracking on, the recitation
    // closes every second): the speech-recognition service
    // grabs transient audio focus on every listening restart,
    // and this listener used to pause the recitation on every
    // such grab — with restarts about a second apart the
    // reading was cut every second. While voice tracking is
    // listening, a TRANSIENT loss (the recognizer) must never
    // pause the recitation; a permanent loss still does. A
    // transient pause from anything else now resumes itself
    // when focus returns instead of staying closed.
    private static volatile boolean voiceTrackingActive = false;
    private static volatile boolean pausedByFocus = false;
    public static void setVoiceTrackingActive(boolean on) {
        voiceTrackingActive = on;
    }
    private static final AudioManager.OnAudioFocusChangeListener FOCUS =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override public void onAudioFocusChange(int change) {
                    try {
                        if (change == AudioManager.AUDIOFOCUS_LOSS) {
                            focusHeld = false;
                            pausedByFocus = false;
                            if (mp != null && mp.isPlaying()) mp.pause();
                            notifyState();
                        } else if (change
                                == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            if (voiceTrackingActive) return;
                            if (mp != null && mp.isPlaying()) {
                                mp.pause();
                                pausedByFocus = true;
                                notifyState();
                            }
                        } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                            if (pausedByFocus) {
                                pausedByFocus = false;
                                if (mp != null && !mp.isPlaying()) {
                                    mp.start();
                                    notifyState();
                                }
                            }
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
        if (!preparing) return "";
        if (downloadPct >= 0)
            return Lang.s("جارٍ جلب الصوت...") + " " + downloadPct + "%";
        return status == null || status.isEmpty()
                ? Lang.s("جارٍ جلب الصوت...") : status;
    }
    public static String lastError() { return lastError; }
    public static String currentSourceUrl() { return currentSourceUrl; }
    /** Downloaded local file actually playing ("" when direct),
     *  so tracking can analyse its real pauses (v1.10.28). */
    public static String currentLocalPath() { return currentLocalPath; }
    public static boolean isPlaying() { try { return mp != null && mp.isPlaying(); } catch (Throwable e) { return false; } }
    public static int position() { try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Throwable e) { return 0; } }
    public static int duration() { try { return mp != null ? mp.getDuration() : 0; } catch (Throwable e) { return 0; } }

    private static String deviceInfo() {
        try {
            return "device=" + Build.MANUFACTURER + "/" + Build.MODEL
                    + " android=" + Build.VERSION.RELEASE
                    + " sdk=" + Build.VERSION.SDK_INT;
        } catch (Throwable e) { return "device=?"; }
    }
    private static void diag(Context a, String line) {
        try { CrashLog.appendMessage(a, "تشخيص الصوت", line); }
        catch (Throwable ignored) {}
    }
    private static String hostPath(String url) {
        try {
            URL u = new URL(url);
            String p = u.getPath();
            if (p != null && p.length() > 90) p = p.substring(p.length() - 90);
            return u.getProtocol() + "://" + u.getHost() + p;
        } catch (Throwable e) { return String.valueOf(url); }
    }

    public static void play(final Context ctx, Api.Recitation r, int surahNumber) {
        play(ctx, r, surahNumber, 0);
    }
    public static void play(final Context ctx, Api.Recitation r,
                            int surahNumber, int startMs) {
        try {
            // v1.10.38 (Ali): popup sound never competes with
            // the recitation; the adhan alone stays as it is.
            PopupAudio.stopNonPrayer();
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
            List<String> urls = new ArrayList<String>();
            if (r != null) {
                // v1.10.28 (Ali: tracking still bad, radical
                // fix): when this reading has forced-aligned
                // word timings for an exact file (139
                // recitations, quran-word-align CC BY 4.0), play
                // THAT file first so the displayed ayah/word is
                // the heard one by construction. Assabile and
                // SurahQuran remain the fallbacks, unchanged.
                try {
                    Api.ExactRecording ex = a == null ? null
                            : Api.exactRecording(a, r);
                    if (ex != null) {
                        urls.add(ex.audioUrl(surahNumber));
                        diag(a, "exact-timed audio first slug=" + ex.slug);
                    }
                } catch (Throwable ignored) {}
                String u1 = r.audioUrlAssabile(surahNumber);
                if (u1 != null && !u1.isEmpty()) urls.add(u1);
                String u2 = r.audioUrlSurahQuran(surahNumber);
                if (u2 != null && !u2.isEmpty() && !urls.contains(u2)) urls.add(u2);
                // de-duplicate keeping order (exact file may equal
                // an Assabile cdn.mp3quran link)
                List<String> dedup = new ArrayList<String>();
                for (String u : urls) if (u != null && !dedup.contains(u)) dedup.add(u);
                urls = dedup;
            }
            diag(a, "play surah=" + surahNumber + " reciter="
                    + (r == null ? "?" : r.reciterName) + " " + deviceInfo()
                    + " urls=" + urls.size());
            startChain(a, urls, true, r, surahNumber);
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
            List<String> urls = new ArrayList<String>();
            if (url != null && !url.isEmpty()) urls.add(url);
            boolean file = url != null
                    && (url.toLowerCase().contains(".mp3"));
            startChain(a, urls, file, null, 0);
        } catch (Throwable t) {
            fail(app(ctx), "بدء تشغيل الصوت", t, "");
        }
    }

    /**
     * Attempt chain: download-then-local for each candidate link,
     * then direct https, then direct http. Each attempt is logged.
     */
    private static void startChain(final Context a,
                                   final List<String> urls,
                                   final boolean downloadFirst,
                                   final Api.Recitation fallbackRecitation,
                                   final int fallbackSurah) {
        release();
        final int gen = ++generation;
        downloadPct = -1;
        status = "";
        if ((urls == null || urls.isEmpty()) && fallbackRecitation == null) {
            fail(a, "لا رابط صوت لهذه السورة", null, "no url");
            return;
        }
        requestFocus(a);
        preparing = true;
        notifyState();
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    // v1.10.33 (Ali approved: restore MP3Quran,
                    // its tracking primary): when this reading
                    // has timings at MP3Quran, play MP3Quran's
                    // own file first (right after the exact-file
                    // recording, which is an MP3Quran file too)
                    // so its ayah/word timings track the very
                    // file heard. Assabile/SurahQuran stay as
                    // fallbacks unchanged. Fetched here on the
                    // chain thread, never on the UI thread. A
                    // named sub-reading (second khatma,
                    // translation...) is a different recording:
                    // never swap its audio, same guard as the
                    // exact-file recording.
                    // v1.10.35 (Ali: audio start is heavy): when
                    // the exact-timed MP3Quran file is already
                    // first, do not fetch/parse the whole
                    // MP3Quran catalogue before downloading —
                    // that delayed every start for nothing.
                    boolean exactFirst = !urls.isEmpty() && urls.get(0)
                            .contains("cdn.mp3quran.net/audio/");
                    if (downloadFirst && !exactFirst
                            && fallbackRecitation != null
                            && !(fallbackRecitation.assabileMoshaf != null
                            && !fallbackRecitation.assabileMoshaf.isEmpty()
                            && fallbackRecitation.assabileNote != null
                            && !fallbackRecitation.assabileNote.trim().isEmpty())) {
                        try {
                            List<String> mp3 = Api.mp3AudioUrls(a,
                                    fallbackRecitation.reciterName,
                                    fallbackRecitation.riwayah,
                                    fallbackRecitation.style, fallbackSurah);
                            if (!mp3.isEmpty()) {
                                List<String> ordered = new ArrayList<String>();
                                if (!urls.isEmpty() && urls.get(0).contains(
                                        "cdn.mp3quran.net/audio/"))
                                    ordered.add(urls.get(0));
                                for (String u : mp3)
                                    if (!ordered.contains(u)) ordered.add(u);
                                for (String u : urls)
                                    if (!ordered.contains(u)) ordered.add(u);
                                urls.clear();
                                urls.addAll(ordered);
                                diag(a, "mp3quran primary audio urls="
                                        + mp3.size());
                            }
                        } catch (Throwable ignored) {}
                    }
                    if (downloadFirst) {
                        for (int i = 0; i < urls.size(); i++) {
                            if (gen != generation) return;
                            String url = urls.get(i);
                            try {
                                if (playDownloaded(a, url, gen)) return;
                                if (gen != generation) return;
                            } catch (Throwable e) {
                                diag(a, "attempt download#" + (i + 1)
                                        + " FAIL " + e.getClass().getSimpleName()
                                        + ": " + e.getMessage()
                                        + " " + hostPath(url));
                            }
                        }
                    }
                    // Safety net: MP3Quran candidates again if
                    // the primary fetch above failed transiently
                    // (already-tried URLs are skipped).
                    if (fallbackRecitation != null && downloadFirst) {
                        try {
                            List<String> mp3 = Api.mp3AudioUrls(a,
                                    fallbackRecitation.reciterName,
                                    fallbackRecitation.riwayah,
                                    fallbackRecitation.style, fallbackSurah);
                            diag(a, "mp3quran fallback urls=" + mp3.size());
                            for (int i = 0; i < mp3.size(); i++) {
                                if (gen != generation) return;
                                String url = mp3.get(i);
                                if (urls.contains(url)) continue;
                                try {
                                    if (playDownloaded(a, url, gen)) return;
                                    if (gen != generation) return;
                                } catch (Throwable e) {
                                    diag(a, "attempt mp3quran-download#"
                                            + (i + 1) + " FAIL "
                                            + e.getClass().getSimpleName()
                                            + ": " + e.getMessage()
                                            + " " + hostPath(url));
                                }
                                urls.add(url);
                            }
                        } catch (Throwable e) {
                            diag(a, "mp3quran fallback FAIL " + e);
                        }
                    }
                    for (int i = 0; i < urls.size(); i++) {
                        if (gen != generation) return;
                        if (playDirect(a, urls.get(i), gen,
                                "direct-https#" + (i + 1))) return;
                    }
                    for (int i = 0; i < urls.size(); i++) {
                        if (gen != generation) return;
                        String u = urls.get(i);
                        if (u.startsWith("https://")) {
                            if (playDirect(a, "http://" + u.substring(8),
                                    gen, "direct-http#" + (i + 1))) return;
                        }
                    }
                    if (gen == generation)
                        fail(a, "فشلت كل محاولات الصوت", null,
                                "all attempts failed, see diag");
                } catch (Throwable e) {
                    if (gen == generation)
                        fail(a, "تشغيل الصوت", e, "");
                }
            }
        }, "audio-chain");
        t.setDaemon(true);
        t.start();
    }

    private static String cacheName(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(String.format(java.util.Locale.US, "%02x", h[i]));
            return sb.toString() + ".mp3";
        } catch (Throwable e) {
            return Math.abs(url.hashCode()) + ".mp3";
        }
    }

    /** One in-flight download (v1.10.35 progressive start). */
    private static final class DownloadTask {
        final String url; final int gen;
        File part, out;
        volatile long got = 0, total = -1;
        volatile boolean done = false, failed = false;
        DownloadTask(String url, int gen) { this.url = url; this.gen = gen; }
    }

    /** Start downloading through the app's own connection on its
     *  own thread; a cached file is an already-done task. */
    private static DownloadTask startDownload(final Context a,
                                              final String url,
                                              final int gen) {
        final DownloadTask task = new DownloadTask(url, gen);
        File dir = new File(a.getCacheDir(), "audio");
        if (!dir.exists()) dir.mkdirs();
        task.out = new File(dir, cacheName(url));
        task.part = new File(dir, cacheName(url) + ".part");
        if (task.out.exists() && task.out.length() > 0) {
            task.got = task.total = task.out.length();
            task.done = true;
            diag(a, "cache hit bytes=" + task.out.length());
            return task;
        }
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try { runDownload(a, task); }
                catch (Throwable e) {
                    task.failed = true;
                    diag(a, "download FAIL " + e.getClass().getSimpleName()
                            + ": " + e.getMessage() + " " + hostPath(url));
                }
            }
        }, "audio-download");
        t.setDaemon(true);
        t.start();
        return task;
    }

    /** v1.10.35 (Ali: audio start is heavy — why?): the whole
     *  file used to download before a sound played, so a long
     *  surah (tens of MB) sat silent for its full download.
     *  Now playback starts after the first ~384KB (seconds of
     *  audio) through a MediaDataSource over the growing file
     *  while the download continues in the background; the
     *  native player still never touches the network. Older
     *  Android (<23, no MediaDataSource) and any progressive
     *  failure fall back to the old download-then-local path. */
    private static boolean playDownloaded(final Context a, String url,
                                          final int gen) throws Exception {
        DownloadTask task = startDownload(a, url, gen);
        long threshold = 384L * 1024L;
        while (gen == generation && !task.done && !task.failed
                && task.got < threshold) {
            try { Thread.sleep(40); } catch (InterruptedException e) { break; }
        }
        if (gen != generation) return false;
        if (task.done) {
            diag(a, "attempt download ok bytes=" + task.out.length()
                    + " " + hostPath(url));
            return playLocal(a, task.out, gen, url);
        }
        if (task.failed) throw new Exception("download failed");
        if (Build.VERSION.SDK_INT >= 23 && task.total > 0) {
            diag(a, "attempt progressive start got=" + task.got
                    + "/" + task.total + " " + hostPath(url));
            if (playSource(a, task.part.getAbsolutePath(), gen,
                    "progressive got=" + task.got + "/" + task.total
                            + " src=" + hostPath(url), url,
                    new GrowingDataSource(task), task.out.getAbsolutePath()))
                return true;
            if (gen != generation) return false;
            diag(a, "progressive failed; waiting for full download");
        }
        while (gen == generation && !task.done && !task.failed) {
            try { Thread.sleep(80); } catch (InterruptedException e) { break; }
        }
        if (gen != generation) return false;
        if (task.failed || !task.done) throw new Exception("download failed");
        return playLocal(a, task.out, gen, url);
    }

    /** MediaDataSource over a still-downloading file: reads wait
     *  for the download to reach them instead of hitting EOF. */
    private static final class GrowingDataSource extends MediaDataSource {
        private final DownloadTask task;
        private RandomAccessFile raf;
        GrowingDataSource(DownloadTask task) { this.task = task; }
        @Override public synchronized int readAt(long position,
                byte[] buffer, int offset, int size) throws IOException {
            if (task.total > 0 && position >= task.total) return -1;
            long deadline = System.currentTimeMillis() + 60000;
            while (position >= task.got && !task.done && !task.failed
                    && task.gen == generation
                    && System.currentTimeMillis() < deadline) {
                try { Thread.sleep(40); }
                catch (InterruptedException e) { break; }
            }
            if (position >= task.got) return -1;
            if (raf == null) raf = new RandomAccessFile(task.part, "r");
            raf.seek(position);
            int want = (int) Math.min(size, task.got - position);
            int n = raf.read(buffer, offset, want);
            return n <= 0 ? -1 : n;
        }
        @Override public long getSize() {
            return task.total > 0 ? task.total : task.got;
        }
        @Override public synchronized void close() {
            try { if (raf != null) raf.close(); } catch (Throwable ignored) {}
            raf = null;
        }
    }

    /** Download through the app's own connection into the cache. */
    private static void runDownload(Context a, DownloadTask task)
            throws Exception {
        String url = task.url;
        int gen = task.gen;
        File out = task.out;
        File part = task.part;
        String current = url;
        HttpURLConnection c = null;
        for (int hop = 0; hop < 6; hop++) {
            c = (HttpURLConnection) new URL(current).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 "
                            + "(KHTML, like Gecko) Chrome/120 Mobile Safari/537.36");
            c.setRequestProperty("Accept", "audio/mpeg,audio/*,*/*");
            int code = c.getResponseCode();
            diag(a, "download hop" + hop + " http=" + code
                    + " type=" + c.getContentType()
                    + " len=" + c.getContentLengthLong()
                    + " " + hostPath(current));
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null || loc.isEmpty())
                    throw new Exception("redirect without location");
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            if (code != 200 && code != 206)
                throw new Exception("http " + code);
            break;
        }
        if (c == null) throw new Exception("no connection");
        long total = c.getContentLengthLong();
        task.total = total;
        InputStream in = c.getInputStream();
        FileOutputStream fos = new FileOutputStream(part);
        byte[] buf = new byte[131072];
        long got = 0;
        int n;
        long lastNotify = 0;
        try {
            while ((n = in.read(buf)) > 0) {
                if (gen != generation) {
                    try { fos.close(); } catch (Throwable ignored) {}
                    try { in.close(); } catch (Throwable ignored) {}
                    c.disconnect();
                    task.failed = true;
                    return;
                }
                fos.write(buf, 0, n);
                got += n;
                task.got = got;
                if (total > 0) {
                    int pct = (int) (got * 100 / total);
                    long now = System.currentTimeMillis();
                    if (pct != downloadPct && now - lastNotify > 1000) {
                        downloadPct = pct;
                        lastNotify = now;
                        notifyState();
                    }
                }
            }
        } finally {
            try { fos.close(); } catch (Throwable ignored) {}
            try { in.close(); } catch (Throwable ignored) {}
            c.disconnect();
        }
        downloadPct = -1;
        if (got <= 0) throw new Exception("empty download");
        if (total > 0 && got < total)
            throw new Exception("short download " + got + "/" + total);
        if (out.exists()) out.delete();
        if (!part.renameTo(out)) {
            java.io.FileInputStream fis = new java.io.FileInputStream(part);
            FileOutputStream o2 = new FileOutputStream(out);
            while ((n = fis.read(buf)) > 0) o2.write(buf, 0, n);
            fis.close(); o2.close(); part.delete();
        }
        task.got = got;
        if (task.total <= 0) task.total = got;
        task.done = true;
    }

    private static boolean playLocal(final Context a, File f,
                                     final int gen, String srcUrl) {
        return playSource(a, f.getAbsolutePath(), gen,
                "local-file bytes=" + f.length() + " src=" + hostPath(srcUrl),
                srcUrl);
    }
    private static boolean playDirect(final Context a, String url,
                                      final int gen, String label) {
        return playSource(a, url, gen, label + " " + hostPath(url), url);
    }

    /**
     * One MediaPlayer attempt on a local path or URL. Returns true
     * only when playback actually started; waits up to 20s for
     * prepared/error so the chain can move on instead of hanging.
     */
    private static boolean playSource(final Context a, final String source,
                                      final int gen, final String label,
                                      final String srcUrl) {
        return playSource(a, source, gen, label, srcUrl, null, null);
    }
    private static boolean playSource(final Context a, final String source,
                                      final int gen, final String label,
                                      final String srcUrl,
                                      final MediaDataSource dataSource,
                                      final String localPath) {
        final Object lock = new Object();
        final boolean[] done = new boolean[1];
        final boolean[] ok = new boolean[1];
        final long t0 = System.currentTimeMillis();
        try {
            final MediaPlayer p = new MediaPlayer();
            synchronized (Player.class) {
                if (gen != generation) { p.release(); return false; }
                mp = p;
            }
            if (a != null) {
                try { p.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK); }
                catch (Throwable ignored) {}
            }
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer player) {
                    try {
                        if (gen != generation) return;
                        preparing = false;
                        downloadPct = -1;
                        status = "";
                        if (pendingStartMs > 0) {
                            try { player.seekTo(pendingStartMs); }
                            catch (Throwable ignored) {}
                            pendingStartMs = 0;
                        }
                        player.start();
                        currentSourceUrl = srcUrl == null ? "" : srcUrl;
                        currentLocalPath = localPath != null ? localPath
                                : (source != null
                                && !source.startsWith("http") ? source : "");
                        lastError = "";
                        diag(a, "attempt " + label + " PREPARED+STARTED"
                                + " dur=" + player.getDuration()
                                + " in " + (System.currentTimeMillis() - t0) + "ms");
                        synchronized (lock) { ok[0] = true; done[0] = true; lock.notifyAll(); }
                    } catch (Throwable t) {
                        diag(a, "attempt " + label + " start FAIL " + t);
                        synchronized (lock) { done[0] = true; lock.notifyAll(); }
                    }
                    notifyState();
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer player) {
                    try {
                        if (player != mp) return;
                        diag(a, "completion pos=" + safePos(player)
                                + " dur=" + safeDur(player));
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
                    diag(a, "attempt " + label + " ERROR what=" + what
                            + " extra=" + extra
                            + " pos=" + safePos(player)
                            + " dur=" + safeDur(player)
                            + " after " + (System.currentTimeMillis() - t0) + "ms");
                    synchronized (lock) { done[0] = true; lock.notifyAll(); }
                    return true;
                }
            });
            p.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override public boolean onInfo(MediaPlayer player,
                                                int what, int extra) {
                    diag(a, "info " + label + " what=" + what
                            + " extra=" + extra + " pos=" + safePos(player));
                    return false;
                }
            });
            if (dataSource != null && Build.VERSION.SDK_INT >= 23)
                p.setDataSource(dataSource);
            else p.setDataSource(source);
            p.prepareAsync();
            synchronized (lock) {
                long deadline = System.currentTimeMillis() + 20000;
                while (!done[0] && gen == generation) {
                    long wait = deadline - System.currentTimeMillis();
                    if (wait <= 0) break;
                    try { lock.wait(wait); }
                    catch (InterruptedException e) { break; }
                }
            }
            if (!done[0]) {
                diag(a, "attempt " + label + " TIMEOUT 20s pos="
                        + safePos(p) + " dur=" + safeDur(p));
            }
            if (ok[0] && gen == generation) return true;
            synchronized (Player.class) {
                if (mp == p) mp = null;
            }
            try { p.release(); } catch (Throwable ignored) {}
            return false;
        } catch (Throwable t) {
            diag(a, "attempt " + label + " EXCEPTION "
                    + t.getClass().getSimpleName() + ": " + t.getMessage());
            return false;
        }
    }
    private static int safePos(MediaPlayer p) {
        try { return p.getCurrentPosition(); } catch (Throwable e) { return -1; }
    }
    private static int safeDur(MediaPlayer p) {
        try { return p.getDuration(); } catch (Throwable e) { return -1; }
    }

    private static void fail(Context a, String what, Throwable t, String detail) {
        preparing = false;
        downloadPct = -1;
        status = "";
        release();
        abandonFocus();
        lastError = Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى.")
                + (detail == null || detail.isEmpty() ? "" : " (" + detail + ")");
        diag(a, "FAIL " + what + " " + detail + " " + deviceInfo());
        notifyError(lastError);
        notifyState();
    }

    public static void stopGeneric() {
        generation++;
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        release();
        abandonFocus();
        notifyState();
    }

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
            pausedByFocus = false;
            if (mp.isPlaying()) mp.pause();
            else {
                if (recitation != null) PopupAudio.stopNonPrayer();
                requestFocus(appCtx); mp.start();
            }
        } catch (Throwable t) { fail(appCtx, "تبديل التشغيل/الإيقاف", t, ""); return; }
        notifyState();
    }
    public static void seekTo(int ms) {
        try { if (mp != null) mp.seekTo(ms); } catch (Throwable ignored) {}
    }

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
                generation++;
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

    public static void stopAll() {
        pausedByFocus = false;
        generation++;
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = null; surah = 0;
        if (mp != null) {
            try { mp.stop(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
            mp = null;
        }
        preparing = false;
        downloadPct = -1;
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
