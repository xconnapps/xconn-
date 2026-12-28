package com.xconn.noorqurantv;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v1.10.17 (Ali: the new sources work on the website but not in
 * the app; rewrite the player so it fetches the links and works).
 *
 * Diagnosis (tested 2026-12-28): Assabile media.assabile.com MP3s
 * answer 206 audio/mpeg with ranges to every User-Agent (none,
 * Dalvik, stagefright, Mozilla), no cookies/referer/session
 * needed; SurahQuran sq-au.php 302-redirects to a server host
 * which 301-redirects again to a CDN that answers 206. Both
 * hosts are behind Cloudflare and require TLS 1.2+ (1.0/1.1
 * refused). So the links are healthy; the receiver's native
 * MediaPlayer stack is what fails on them (TLS/SNI/redirect
 * handling differs per firmware), while the app's own
 * HttpURLConnection fetches the same hosts fine (reciter index
 * and pages load).
 *
 * Fix: the app fetches the audio itself, exactly like a browser
 * (browser User-Agent, source Referer, cookies kept across
 * redirects, redirects followed in-app, Range forwarded), and
 * re-serves it to MediaPlayer over plain HTTP on 127.0.0.1.
 * The native player then only ever opens a local cleartext
 * stream with correct Content-Type/Content-Range, whatever the
 * upstream TLS/redirect behaviour. Seeking works because Range
 * requests are forwarded upstream (and a 200 answer to a Range
 * request is converted to a proper 206 by skipping bytes).
 */
public final class AudioProxy {
    private AudioProxy() {}

    private static ServerSocket server;
    private static int port = 0;
    private static int counter = 0;
    private static volatile String lastError = "";
    // token -> {upstreamUrl, referer}; bounded, oldest dropped.
    private static final LinkedHashMap<String, String[]> ROUTES =
            new LinkedHashMap<String, String[]>() {
                @Override protected boolean removeEldestEntry(
                        Map.Entry<String, String[]> e) {
                    return size() > 16;
                }
            };

    public static String lastError() { return lastError; }

    /** Register an upstream URL and return its local proxy URL,
     *  or null if the local server cannot start. */
    public static synchronized String localUrl(String upstream, String referer) {
        try {
            if (upstream == null || !(upstream.startsWith("http://")
                    || upstream.startsWith("https://"))) return null;
            ensureServer();
            if (server == null || port <= 0) return null;
            String token = "a" + (++counter) + "x"
                    + Integer.toHexString(upstream.hashCode());
            ROUTES.put(token, new String[]{upstream,
                    referer == null ? "" : referer});
            return "http://127.0.0.1:" + port + "/" + token + ".mp3";
        } catch (Throwable t) {
            lastError = "proxy start " + t.getClass().getSimpleName();
            return null;
        }
    }

    private static void ensureServer() throws Exception {
        if (server != null && !server.isClosed()) return;
        server = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        port = server.getLocalPort();
        final ServerSocket ss = server;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                while (!ss.isClosed()) {
                    try {
                        final Socket client = ss.accept();
                        Thread c = new Thread(new Runnable() {
                            @Override public void run() { serve(client); }
                        }, "audio-proxy-client");
                        c.setDaemon(true);
                        c.start();
                    } catch (Throwable e) {
                        if (ss.isClosed()) return;
                        try { Thread.sleep(50); } catch (Throwable ignored) {}
                    }
                }
            }
        }, "audio-proxy");
        t.setDaemon(true);
        t.start();
    }

    private static void serve(Socket client) {
        HttpURLConnection conn = null;
        try {
            client.setSoTimeout(30000);
            BufferedReader br = new BufferedReader(new InputStreamReader(
                    client.getInputStream(), "ISO-8859-1"));
            String line = br.readLine();
            if (line == null) return;
            String[] parts = line.split(" ");
            if (parts.length < 2) return;
            boolean head = "HEAD".equalsIgnoreCase(parts[0]);
            String path = parts[1];
            String range = null;
            String h;
            while ((h = br.readLine()) != null && !h.isEmpty()) {
                if (h.regionMatches(true, 0, "Range:", 0, 6))
                    range = h.substring(6).trim();
            }
            String token = path;
            int slash = token.lastIndexOf('/');
            if (slash >= 0) token = token.substring(slash + 1);
            int dot = token.indexOf('.');
            if (dot > 0) token = token.substring(0, dot);
            String[] route;
            synchronized (AudioProxy.class) { route = ROUTES.get(token); }
            OutputStream out = client.getOutputStream();
            if (route == null) {
                writeHead(out, 404, "Not Found", "text/plain", 0, null);
                return;
            }
            conn = openUpstream(route[0], route[1], range, head);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                lastError = "proxy upstream HTTP " + code;
                writeHead(out, 502, "Bad Gateway", "text/plain", 0, null);
                return;
            }
            String type = conn.getContentType();
            if (type == null || type.isEmpty()
                    || type.startsWith("text/")) type = "audio/mpeg";
            long len = conn.getContentLength();
            String contentRange = conn.getHeaderField("Content-Range");
            long rangeStart = parseRangeStart(range);
            InputStream in = head ? null : conn.getInputStream();
            if (code == 200 && rangeStart > 0 && in != null) {
                // Upstream ignored Range: skip to the offset and
                // answer a proper 206 so the player can seek.
                long skipped = skipFully(in, rangeStart);
                if (skipped < rangeStart) {
                    writeHead(out, 416, "Range Not Satisfiable",
                            "text/plain", 0, null);
                    return;
                }
                long total = len > 0 ? len : -1;
                long remaining = total > 0 ? total - rangeStart : -1;
                String cr = "bytes " + rangeStart + "-"
                        + (total > 0 ? String.valueOf(total - 1) : "")
                        + "/" + (total > 0 ? String.valueOf(total) : "*");
                writeHead(out, 206, "Partial Content", type,
                        remaining, cr);
                copy(in, out);
                return;
            }
            writeHead(out, code, code == 206 ? "Partial Content" : "OK",
                    type, len, contentRange);
            if (in != null) copy(in, out);
        } catch (Throwable t) {
            // Client (player) went away or upstream stalled; the
            // player's watchdog/fallback chain handles recovery.
            lastError = "proxy " + t.getClass().getSimpleName()
                    + (t.getMessage() != null ? " " + t.getMessage() : "");
        } finally {
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) {}
            try { client.close(); } catch (Throwable ignored) {}
        }
    }

    /** Fetch upstream like a browser: UA, Referer, cookies kept
     *  across redirects, redirects followed manually (so cookies
     *  and Range survive), identity encoding so ranges stay true. */
    private static HttpURLConnection openUpstream(String url, String referer,
            String range, boolean head) throws Exception {
        String current = url;
        String cookies = "";
        for (int hop = 0; hop < 8; hop++) {
            HttpURLConnection conn =
                    (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(false);
            if (head) conn.setRequestMethod("HEAD");
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android TV) AppleWebKit/537.36"
                    + " (KHTML, like Gecko) Chrome/120.0 Safari/537.36");
            conn.setRequestProperty("Accept", "audio/mpeg,audio/*;q=0.9,*/*;q=0.8");
            conn.setRequestProperty("Accept-Encoding", "identity");
            if (referer != null && !referer.isEmpty())
                conn.setRequestProperty("Referer", referer);
            if (!cookies.isEmpty())
                conn.setRequestProperty("Cookie", cookies);
            if (range != null && !range.isEmpty())
                conn.setRequestProperty("Range", range);
            int code = conn.getResponseCode();
            String setCookie = conn.getHeaderField("Set-Cookie");
            if (setCookie != null && !setCookie.isEmpty()) {
                String pair = setCookie.split(";", 2)[0].trim();
                if (!pair.isEmpty())
                    cookies = cookies.isEmpty() ? pair : cookies + "; " + pair;
            }
            if (code >= 300 && code < 400) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty())
                    throw new Exception("HTTP " + code + " no Location");
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            return conn;
        }
        throw new Exception("too many redirects");
    }

    private static long parseRangeStart(String range) {
        try {
            if (range == null) return -1;
            String r = range.trim().toLowerCase();
            if (!r.startsWith("bytes=")) return -1;
            String spec = r.substring(6).split(",", 2)[0].trim();
            int dash = spec.indexOf('-');
            if (dash <= 0) return -1;
            return Long.parseLong(spec.substring(0, dash).trim());
        } catch (Throwable t) { return -1; }
    }

    private static long skipFully(InputStream in, long n) throws Exception {
        long done = 0;
        byte[] buf = new byte[32768];
        while (done < n) {
            long s = in.skip(n - done);
            if (s <= 0) {
                int r = in.read(buf, 0, (int) Math.min(buf.length, n - done));
                if (r < 0) break;
                s = r;
            }
            done += s;
        }
        return done;
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[32768];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            out.flush();
        }
    }

    private static void writeHead(OutputStream out, int code, String reason,
            String type, long len, String contentRange) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n");
        sb.append("Content-Type: ").append(type).append("\r\n");
        if (len >= 0) sb.append("Content-Length: ").append(len).append("\r\n");
        if (contentRange != null && !contentRange.isEmpty())
            sb.append("Content-Range: ").append(contentRange).append("\r\n");
        sb.append("Accept-Ranges: bytes\r\n");
        sb.append("Connection: close\r\n\r\n");
        out.write(sb.toString().getBytes("ISO-8859-1"));
        out.flush();
    }
}
