package com.xconn.noorqurantv;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * App-wide audio player singleton so playback survives screen changes.
 *
 * v1.10.13: playback returned to the simplest setup that worked
 * (plain MediaPlayer, partial wake lock, one audio-focus request;
 * no foreground service, no AudioAttributes/custom headers on the
 * player, no focus auto-resume). That stays.
 *
 * v1.10.14 (Ali: audio never arrives, the app writes "تعذّر"):
 * the MP3Quran catalogue's serverN bases now 301-redirect every
 * file to cdn.mp3quran.net, and receiver MediaPlayer builds often
 * refuse redirects — so the direct CDN URL is played first (see
 * Api.Recitation.audioUrl).
 *
 * v1.10.16: every attempt now has a ~12s watchdog. A receiver
 * player can hang in prepareAsync without onPrepared/onError,
 * which previously meant no fallback ever ran. On timeout the
 * hung player/background fetch is abandoned and the next attempt
 * starts silently: direct CDN, resolve the redirect ourselves,
 * download via the app connection into cache and play locally
 * (size-capped so a very long surah is not pulled whole), then
 * the original server URL. "جارٍ جلب الصوت" is shown while
 * attempts run, and every attempt/result is written to the
 * last-error log (labels and codes only, no URLs/tokens).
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
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // Fallback attempt chain (v1.10.14). Entries are plain URLs,
    // "resolve:<url>" (follow redirects ourselves, then play the
    // final URL) or "download:<url>" (cache the file, play local).
    private static List<String> attempts = new ArrayList<>();
    private static List<String> attemptLabels = new ArrayList<>();
    private static int attemptIdx = 0;
    private static int generation = 0;
    private static int attemptSerial = 0;
    private static int pendingStartMs = 0;
    private static String attemptDetail = "";
    private static String attemptLog = "";
    private static Runnable attemptTimeout;
    private static Runnable stallWatchdog;
    private static int stallLastPos = -1;
    private static int stallChecks = 0;
    private static final long ATTEMPT_TIMEOUT_MS = 12000L;
    private static final long MAX_DOWNLOAD_BYTES = 96L * 1024L * 1024L;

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
    /** Visible fetching status while any attempt is running. */
    public static String statusText() {
        if (!preparing) return "";
        String base = Lang.s("جارٍ جلب الصوت...");
        if (!attempts.isEmpty())
            base += " (" + Math.min(attemptIdx + 1, attempts.size())
                    + "/" + attempts.size() + ")";
        return base;
    }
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
        generation++;
        attemptSerial++;
        cancelAttemptTimeout();
        try { release(); } catch (Throwable ignored) {}
        try { abandonFocus(); } catch (Throwable ignored) {}
        String detail = attemptDetail == null ? "" : attemptDetail.trim();
        lastError = Lang.s("تعذّر تشغيل الصوت. تحقق من اتصال الإنترنت وحاول مرة أخرى.")
                + (detail.isEmpty() ? "" : " (" + detail + ")");
        try {
            CrashLog.record(a, what + (detail.isEmpty() ? "" : " [" + detail + "]")
                    + (surah > 0 ? " surah=" + surah : ""), t);
        } catch (Throwable ignored) {}
        notifyError(lastError);
        notifyState();
    }

    private static void addAttempt(List<String> list, List<String> labels,
                                   String label, String u) {
        if (u != null && !u.isEmpty() && !list.contains(u)) {
            list.add(u);
            labels.add(label);
        }
    }
    private static String attemptLabel(int idx) {
        return idx >= 0 && idx < attemptLabels.size()
                ? attemptLabels.get(idx) : "attempt";
    }
    private static void cancelAttemptTimeout() {
        if (attemptTimeout != null) {
            MAIN.removeCallbacks(attemptTimeout);
            attemptTimeout = null;
        }
    }
    private static void logAttempt(Context a, String result) {
        String line = "attempt " + (attemptIdx + 1) + "/" + attempts.size()
                + " " + attemptLabel(attemptIdx) + ": " + result;
        attemptLog = (attemptLog + (attemptLog.isEmpty() ? "" : "\n") + line);
        if (attemptLog.length() > 1200)
            attemptLog = attemptLog.substring(attemptLog.length() - 1200);
        try {
            CrashLog.recordMessage(a, "محاولات تشغيل الصوت"
                    + (surah > 0 ? " surah=" + surah : ""), attemptLog);
        } catch (Throwable ignored) {}
    }
    private static void scheduleAttemptTimeout(final Context a, final int gen,
                                               final int serial, final int idx) {
        cancelAttemptTimeout();
        attemptTimeout = new Runnable() {
            @Override public void run() {
                if (gen != generation || serial != attemptSerial
                        || idx != attemptIdx || !preparing) return;
                // Hung prepare/fetch: abandon it and move on silently.
                noteDetail("timeout12s " + attemptLabel(idx));
                logAttempt(a, "timeout after 12s, trying next");
                release();
                attemptIdx++;
                startAttempt(a, gen);
            }
        };
        MAIN.postDelayed(attemptTimeout, ATTEMPT_TIMEOUT_MS);
    }
    private static void cancelStallWatchdog() {
        if (stallWatchdog != null) {
            MAIN.removeCallbacks(stallWatchdog);
            stallWatchdog = null;
        }
        stallLastPos = -1;
        stallChecks = 0;
    }
    /**
     * v1.10.17: after onPrepared the old code had no watchdog, so
     * a stream that started (counter counting) then stalled/died
     * silently reset to zero on the next attempt or hung. If the
     * position does not advance for ~15s while playing, abandon
     * this attempt and continue on the next source from the same
     * position, so sound continues and the counter does not
     * return to zero.
     */
    private static void startStallWatchdog(final Context a, final int gen) {
        cancelStallWatchdog();
        stallWatchdog = new Runnable() {
            @Override public void run() {
                if (gen != generation || mp == null) return;
                try {
                    if (mp.isPlaying()) {
                        int pos = mp.getCurrentPosition();
                        int dur = mp.getDuration();
                        if (pos == stallLastPos && dur > 0
                                && pos < dur - 2000) {
                            if (++stallChecks >= 3) {
                                noteDetail("stall at " + pos + "ms");
                                logAttempt(a, "stalled at " + pos
                                        + "ms, trying next source");
                                if (pos > 3000)
                                    pendingStartMs = Math.max(pendingStartMs, pos);
                                cancelStallWatchdog();
                                release();
                                attemptIdx++;
                                startAttempt(a, gen);
                                return;
                            }
                        } else {
                            stallChecks = 0;
                            stallLastPos = pos;
                        }
                    } else {
                        stallChecks = 0;
                        stallLastPos = -1;
                    }
                } catch (Throwable ignored) {}
                MAIN.postDelayed(this, 5000L);
            }
        };
        MAIN.postDelayed(stallWatchdog, 5000L);
    }

    private static String swapScheme(String u) {
        if (u == null) return null;
        if (u.startsWith("https://")) return "http://" + u.substring(8);
        if (u.startsWith("http://")) return "https://" + u.substring(7);
        return null;
    }

    public static void play(final Context ctx, Api.Recitation r, int surahNumber) {
        play(ctx, r, surahNumber, 0);
    }
    public static void play(final Context ctx, Api.Recitation r, int surahNumber, final int startMs) {
        try { playInternal(ctx, r, surahNumber, startMs); }
        catch (Throwable t) { fail(app(ctx), "بدء تشغيل التلاوة", t); }
    }
    private static void playInternal(final Context ctx, final Api.Recitation r,
                                     final int surahNumber, final int startMs) {
        final Context a = app(ctx);
        genericTitle = null; genericUrl = null; genericOnComplete = null;
        recitation = r; surah = surahNumber;
        lastError = "";
        release();
        requestFocus(a);
        List<String> list = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        // v1.10.16 (Ali): playback ONLY from his two sources,
        // failing over between them. No MP3Quran or Islamic
        // Network catalogue attempt remains.
        // v1.10.17 (Ali: the new sources work on the website but
        // not in the app; rewrite the player to fetch the links
        // and work): links tested healthy server-side (206 to
        // every User-Agent; SurahQuran 302+301 redirects to a
        // 206 CDN; both hosts Cloudflare, TLS 1.2+ only), so the
        // receiver's native player stack is what fails. The app
        // now fetches the audio itself like a browser and
        // re-serves it locally (AudioProxy) FIRST for both
        // sources; direct/resolve/download attempts stay after.
        String assabile = r.audioUrlAssabile(surahNumber);
        String surahQuran = r.audioUrlSurahQuran(surahNumber);
        addAttempt(list, labels, "assabile-proxy",
                AudioProxy.localUrl(assabile, "https://ar.assabile.com/quran"));
        addAttempt(list, labels, "surahquran-proxy",
                AudioProxy.localUrl(surahQuran, "https://surahquran.com/qura.html"));
        addAttempt(list, labels, "assabile", assabile);
        if (surahQuran != null) {
            addAttempt(list, labels, "surahquran-resolve", "resolve:" + surahQuran);
            addAttempt(list, labels, "surahquran", surahQuran);
        }
        if (assabile != null)
            addAttempt(list, labels, "assabile-download", "download:" + assabile);
        if (surahQuran != null)
            addAttempt(list, labels, "surahquran-download", "download:" + surahQuran);
        attempts = list;
        attemptLabels = labels;
        attemptIdx = 0;
        attemptDetail = "";
        attemptLog = "";
        pendingStartMs = startMs;
        preparing = true;
        try {
            if (a != null) {
                Prefs.setLastRecitation(a, r.serialize());
                Prefs.addRecent(a, r.code + "|" + surahNumber + "|" + r.reciterName);
            }
        } catch (Throwable ignored) {}
        startAttempt(a, ++generation);
        notifyState();
    }

    /** Play a direct audio URL (adhkar item / radio stream). */
    public static void playUrl(final Context ctx, String title, String url, Runnable onComplete) {
        try { playUrlInternal(ctx, title, url, onComplete); }
        catch (Throwable t) { fail(app(ctx), "بدء تشغيل الصوت", t); }
    }
    private static void playUrlInternal(final Context ctx, String title,
                                        String url, Runnable onComplete) {
        final Context a = app(ctx);
        recitation = null; surah = 0;
        genericTitle = title; genericUrl = url; genericOnComplete = onComplete;
        lastError = "";
        release();
        requestFocus(a);
        List<String> list = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        // v1.10.17: same in-app fetch + local re-serve first for
        // plain audio files (never for HLS/live streams, whose
        // relative segments a file proxy would break).
        if (url != null && url.toLowerCase().contains(".mp3"))
            addAttempt(list, labels, "proxy", AudioProxy.localUrl(url, ""));
        addAttempt(list, labels, "direct", url);
        addAttempt(list, labels, "resolve-redirect", "resolve:" + url);
        // Download fallback only for files, never for live streams.
        if (url != null && url.toLowerCase().contains(".mp3"))
            addAttempt(list, labels, "download-cache", "download:" + url);
        addAttempt(list, labels, "alternate-scheme", swapScheme(url));
        attempts = list;
        attemptLabels = labels;
        attemptIdx = 0;
        attemptDetail = "";
        attemptLog = "";
        pendingStartMs = 0;
        preparing = true;
        startAttempt(a, ++generation);
        notifyState();
    }

    private static void startAttempt(final Context a, final int gen) {
        if (gen != generation) return;
        if (attemptIdx >= attempts.size()) {
            fail(a, "فشلت كل بدائل تشغيل الصوت", null);
            return;
        }
        final String attempt = attempts.get(attemptIdx);
        final int serial = ++attemptSerial;
        preparing = true;
        logAttempt(a, "started");
        scheduleAttemptTimeout(a, gen, serial, attemptIdx);
        notifyState();
        if (attempt.startsWith("resolve:") || attempt.startsWith("download:")) {
            final boolean download = attempt.startsWith("download:");
            final String url = attempt.substring(attempt.indexOf(':') + 1);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    String result = null;
                    String detail = null;
                    try {
                        result = download ? downloadToCache(a, url, gen, serial)
                                          : resolveRedirect(url);
                    } catch (Throwable e) {
                        detail = String.valueOf(e.getMessage());
                    }
                    final String fResult = result;
                    final String fDetail = detail;
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (gen != generation || serial != attemptSerial) return;
                            if (fResult != null && !fResult.isEmpty()) {
                                logAttempt(a, download ? "downloaded, playing local"
                                        : "resolved, playing final URL");
                                playAttemptUrl(a, gen, fResult);
                            } else {
                                noteDetail((download ? "download " : "resolve ")
                                        + fDetail);
                                logAttempt(a, "failed: " + fDetail);
                                attemptIdx++;
                                startAttempt(a, gen);
                            }
                        }
                    });
                }
            }, "audio-fallback");
            t.setDaemon(true);
            t.start();
            return;
        }
        playAttemptUrl(a, gen, attempt);
    }

    private static void noteDetail(String d) {
        if (d == null || d.trim().isEmpty() || d.endsWith("null")) return;
        attemptDetail = (attemptDetail + " " + d.trim()).trim();
        if (attemptDetail.length() > 160)
            attemptDetail = attemptDetail.substring(attemptDetail.length() - 160);
    }

    private static void playAttemptUrl(final Context a, final int gen, String url) {
        if (gen != generation) return;
        release();
        preparing = true;
        final MediaPlayer p;
        try {
            p = newPlayer(a, url);
        } catch (Throwable t) {
            noteDetail("setDataSource " + t.getClass().getSimpleName());
            logAttempt(a, "setDataSource failed: " + t.getClass().getSimpleName());
            attemptIdx++;
            startAttempt(a, gen);
            return;
        }
        mp = p;
        p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer player) {
                if (player != mp || gen != generation) return;
                preparing = false;
                try {
                    if (pendingStartMs > 0) {
                        try { player.seekTo(pendingStartMs); } catch (Throwable ignored) {}
                        pendingStartMs = 0;
                    }
                    player.start();
                    cancelAttemptTimeout();
                    startStallWatchdog(a, gen);
                    lastError = "";
                    attemptDetail = "";
                    logAttempt(a, "playing");
                } catch (Throwable t) {
                    noteDetail("start " + t.getClass().getSimpleName());
                    logAttempt(a, "start failed: " + t.getClass().getSimpleName());
                    attemptIdx++;
                    startAttempt(a, gen);
                    return;
                }
                notifyState();
            }
        });
        p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer player) {
                try {
                    if (player != mp || gen != generation) return;
                    cancelAttemptTimeout();
                    if (recitation != null) {
                        if (a != null)
                            Prefs.clearResumePosition(a, recitation.code, surah);
                        step(a, 1, true);
                    } else {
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
                } catch (Throwable t) {
                    preparing = false;
                    try { CrashLog.record(a, "إكمال الصوت", t); } catch (Throwable ignored) {}
                    notifyState();
                }
            }
        });
        p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer player, int what, int extra) {
                if (player != mp || gen != generation) return true;
                // v1.10.14: try the next fallback before giving up;
                // keep the exact codes for the final message/log.
                noteDetail("player what=" + what + " extra=" + extra);
                logAttempt(a, "player error what=" + what + " extra=" + extra
                        + (AudioProxy.lastError().isEmpty() ? ""
                           : " [" + AudioProxy.lastError() + "]"));
                // v1.10.17 (Ali: the counter starts then returns
                // to zero with no sound): playback had begun and
                // then failed, resetting the counter each attempt.
                // Resume the next source from where this one died
                // instead of restarting at zero.
                try {
                    int pos = player.getCurrentPosition();
                    if (pos > 3000) pendingStartMs = Math.max(pendingStartMs, pos);
                } catch (Throwable ignored) {}
                cancelStallWatchdog();
                release();
                attemptIdx++;
                startAttempt(a, gen);
                return true;
            }
        });
        try {
            p.prepareAsync();
        } catch (Throwable t) {
            noteDetail("prepare " + t.getClass().getSimpleName());
            logAttempt(a, "prepare failed: " + t.getClass().getSimpleName());
            attemptIdx++;
            startAttempt(a, gen);
        }
    }

    /** Follow redirects ourselves; return the final URL (or throw
     *  with the HTTP status). Range request so no file downloads. */
    private static String resolveRedirect(String url) throws Exception {
        String current = url;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Android TV) XconnNoorQuranTV");
            conn.setRequestProperty("Range", "bytes=0-1023");
            try {
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty())
                        throw new Exception("HTTP " + code + " no Location");
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code >= 200 && code < 300) return current;
                throw new Exception("HTTP " + code);
            } finally { conn.disconnect(); }
        }
        throw new Exception("too many redirects");
    }

    /** Download via the app connection into cache (following
     *  redirects) and play locally. Capped: a very long surah is
     *  not pulled whole — the attempt fails fast and the original
     *  server attempt follows. Reuses a complete cached copy and
     *  abandons promptly when the watchdog has moved on. */
    private static String downloadToCache(Context a, String url,
                                          int gen, int serial) throws Exception {
        if (a == null) throw new Exception("no context");
        File dir = new File(a.getCacheDir(), "audio");
        if (!dir.exists()) dir.mkdirs();
        String name = "surah_" + Integer.toHexString(url.hashCode()) + ".mp3";
        File f = new File(dir, name);
        if (f.exists() && f.length() > 65536) return f.getAbsolutePath();
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Android TV) XconnNoorQuranTV");
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            long len = conn.getContentLength();
            if (len > MAX_DOWNLOAD_BYTES)
                throw new Exception("download skipped, file "
                        + (len / 1048576L) + "MB over cap");
            InputStream in = conn.getInputStream();
            File tmp = new File(dir, name + ".part");
            FileOutputStream fos = new FileOutputStream(tmp);
            byte[] buf = new byte[32768];
            int n; long total = 0;
            try {
                while ((n = in.read(buf)) > 0) {
                    if (gen != generation || serial != attemptSerial) {
                        try { fos.close(); } catch (Exception ignored) {}
                        tmp.delete();
                        throw new Exception("download abandoned (timeout)");
                    }
                    total += n;
                    if (total > MAX_DOWNLOAD_BYTES)
                        throw new Exception("download skipped, over cap");
                    fos.write(buf, 0, n);
                }
            } finally {
                try { fos.close(); } catch (Exception ignored) {}
                try { in.close(); } catch (Exception ignored) {}
            }
            if (tmp.length() <= 65536) {
                tmp.delete();
                throw new Exception("audio too small HTTP " + code);
            }
            if (f.exists()) f.delete();
            if (!tmp.renameTo(f)) throw new Exception("cache rename failed");
            return f.getAbsolutePath();
        } finally { conn.disconnect(); }
    }

    public static void stopGeneric() {
        generation++;
        attemptSerial++;
        cancelAttemptTimeout();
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
        } catch (Throwable t) { fail(appCtx, "تبديل التشغيل/الإيقاف", t); return; }
        notifyState();
    }
    public static void seekTo(int ms) { try { if (mp != null) mp.seekTo(ms); } catch (Throwable ignored) {} }

    // v1.10.16: adhan / prayer-approach voice pauses a recitation
    // and resumes it afterwards instead of cutting it off.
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
                attemptSerial++;
                cancelAttemptTimeout();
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
                    generation++;
                    attemptSerial++;
                    cancelAttemptTimeout();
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
        cancelStallWatchdog();
        if (mp != null) { try { mp.release(); } catch (Throwable ignored) {} mp = null; }
        preparing = false;
    }

    /** Stop every sound this player owns immediately (app exit). */
    public static void stopAll() {
        generation++;
        attemptSerial++;
        cancelAttemptTimeout();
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
