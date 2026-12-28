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
 * Api.Recitation.audioUrl). If an attempt still fails, automatic
 * fallbacks run before any error is shown: the original server
 * URL, the http variant, resolving redirects ourselves to the
 * final URL, and finally downloading the file into the app cache
 * (following redirects, browser-like headers on OUR connection
 * only — never on the player) and playing it locally. The error
 * message and last-error log carry the MediaPlayer what/extra
 * codes and HTTP status of the attempts, no sensitive data.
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
    private static int attemptIdx = 0;
    private static int generation = 0;
    private static int pendingStartMs = 0;
    private static String attemptDetail = "";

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

    private static void addAttempt(List<String> list, String u) {
        if (u != null && !u.isEmpty() && !list.contains(u)) list.add(u);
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
        String direct = r.audioUrl(surahNumber);          // CDN, no redirect
        String original = r.audioUrlOriginal(surahNumber); // serverN, 301s
        addAttempt(list, direct);
        addAttempt(list, original);
        addAttempt(list, swapScheme(direct));
        addAttempt(list, "resolve:" + original);
        addAttempt(list, "download:" + direct);
        attempts = list;
        attemptIdx = 0;
        attemptDetail = "";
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
        addAttempt(list, url);
        addAttempt(list, swapScheme(url));
        addAttempt(list, "resolve:" + url);
        // Download fallback only for files, never for live streams.
        if (url != null && url.toLowerCase().contains(".mp3"))
            addAttempt(list, "download:" + url);
        attempts = list;
        attemptIdx = 0;
        attemptDetail = "";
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
        preparing = true;
        if (attempt.startsWith("resolve:") || attempt.startsWith("download:")) {
            final boolean download = attempt.startsWith("download:");
            final String url = attempt.substring(attempt.indexOf(':') + 1);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    String result = null;
                    String detail = null;
                    try {
                        result = download ? downloadToCache(a, url)
                                          : resolveRedirect(url);
                    } catch (Throwable e) {
                        detail = String.valueOf(e.getMessage());
                    }
                    final String fResult = result;
                    final String fDetail = detail;
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (gen != generation) return;
                            if (fResult != null && !fResult.isEmpty()) {
                                playAttemptUrl(a, gen, fResult);
                            } else {
                                noteDetail((download ? "download " : "resolve ")
                                        + fDetail);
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
                    lastError = "";
                    attemptDetail = "";
                } catch (Throwable t) {
                    noteDetail("start " + t.getClass().getSimpleName());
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
                attemptIdx++;
                startAttempt(a, gen);
                return true;
            }
        });
        try {
            p.prepareAsync();
        } catch (Throwable t) {
            noteDetail("prepare " + t.getClass().getSimpleName());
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
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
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

    /** Last resort: download the file into cache (following
     *  redirects) and play it locally. Surah files can be large;
     *  cap generously and reuse a complete cached copy. */
    private static String downloadToCache(Context a, String url) throws Exception {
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
            InputStream in = conn.getInputStream();
            File tmp = new File(dir, name + ".part");
            FileOutputStream fos = new FileOutputStream(tmp);
            byte[] buf = new byte[32768];
            int n; long total = 0;
            try {
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 268435456L) throw new Exception("audio too large");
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
        generation++;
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
