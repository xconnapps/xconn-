package com.xconn.noorqurantv;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Phone side of the local phone↔TV link (v1.10.4): talks to the TV's
 * RemoteServer on the same Wi-Fi. Pure Java (HttpURLConnection) so it is
 * testable on a PC against the same server logic.
 */
public final class LinkClient {
    private LinkClient() {}

    public static final class LinkException extends Exception {
        public final int status; // HTTP status, 0 = network failure
        public LinkException(int status, String message) {
            super(message); this.status = status;
        }
    }

    /** Exchange the PIN shown on the TV for the pairing token. */
    public static String pair(String ip, String pin) throws LinkException {
        return pair(ip, pin, "");
    }
    /** Pair with this phone's persistent client id (multi-phone
     *  link); the reply's first line is the token, later lines
     *  carry role/clients/position for the caller to read via
     *  {@link #pairRole}. */
    public static String pair(String ip, String pin, String clientId)
            throws LinkException {
        String body = post(ip, "/api/pair",
                "pin=" + SyncData.enc(RemoteServer.normalizeDigits(pin))
                        + "&c=" + SyncData.enc(clientId == null ? "" : clientId));
        String token = body.trim().split("\n")[0].trim();
        lastPairBody = body;
        if (token.isEmpty()) throw new LinkException(0, "empty token");
        return token;
    }
    private static volatile String lastPairBody = "";
    public static String pairRole() {
        for (String line : lastPairBody.split("\n"))
            if (line.startsWith("role=")) return line.substring(5).trim();
        return "";
    }

    /** Current playback state payload from the TV (key=value lines). */
    public static String state(String ip, String token) throws LinkException {
        return state(ip, token, "");
    }
    public static String state(String ip, String token, String clientId)
            throws LinkException {
        return get(ip, "/api/state?k=" + SyncData.enc(token)
                + "&c=" + SyncData.enc(clientId == null ? "" : clientId));
    }
    /** Explicit disconnect so control passes to the next phone. */
    public static void leave(String ip, String token, String clientId) {
        try {
            post(ip, "/api/leave", "k=" + SyncData.enc(token)
                    + "&c=" + SyncData.enc(clientId == null ? "" : clientId));
        } catch (Throwable ignored) {}
    }

    /** Send the phone sync payload, receive the merged payload. */
    public static String sync(String ip, String token, String payload) throws LinkException {
        return sync(ip, token, payload, "");
    }
    public static String sync(String ip, String token, String payload,
            String clientId) throws LinkException {
        return post(ip, "/api/sync",
                "k=" + SyncData.enc(token)
                        + "&c=" + SyncData.enc(clientId == null ? "" : clientId)
                        + "&data=" + SyncData.enc(payload));
    }

    public static void command(String ip, String token, String action) throws LinkException {
        command(ip, token, action, "", "");
    }
    public static void command(String ip, String token, String action,
            String arg, String clientId) throws LinkException {
        post(ip, "/cmd", "k=" + SyncData.enc(token)
                + "&c=" + SyncData.enc(clientId == null ? "" : clientId)
                + "&a=" + SyncData.enc(action)
                + "&q=" + SyncData.enc(arg == null ? "" : arg));
    }

    /** Command with an argument (e.g. play: recitation code|surah).
     *  Same token-protected /cmd endpoint as every other command. */
    public static void command(String ip, String token, String action, String arg)
            throws LinkException {
        post(ip, "/cmd", "k=" + SyncData.enc(token) + "&a=" + SyncData.enc(action)
                + "&q=" + SyncData.enc(arg == null ? "" : arg));
    }

    /** Tolerate what a user actually types/pastes: Arabic-Indic
     *  digits, spaces, an http:// prefix, a :port or a trailing
     *  path — only the bare receiver IP is used. */
    static String normalizeIp(String ip) {
        String v = RemoteServer.normalizeDigits(ip == null ? "" : ip)
                .replace(" ", "");
        int scheme = v.indexOf("://");
        if (scheme >= 0) v = v.substring(scheme + 3);
        int slash = v.indexOf('/');
        if (slash >= 0) v = v.substring(0, slash);
        int colon = v.indexOf(':');
        if (colon >= 0) v = v.substring(0, colon);
        return v;
    }

    private static String get(String ip, String path) throws LinkException {
        return request(ip, path, null);
    }
    private static String post(String ip, String path, String body) throws LinkException {
        return request(ip, path, body);
    }

    private static String request(String ip, String path, String body) throws LinkException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("http://" + normalizeIp(ip) + ":" + RemoteServer.PORT + path);
            // LAN link: never route through a system proxy.
            conn = (HttpURLConnection) url.openConnection(java.net.Proxy.NO_PROXY);
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(6000);
            conn.setUseCaches(false);
            if (body != null) {
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type",
                        "application/x-www-form-urlencoded; charset=utf-8");
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(bytes.length);
                OutputStream out = conn.getOutputStream();
                out.write(bytes);
                out.flush();
                out.close();
            }
            int status = conn.getResponseCode();
            InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            StringBuilder sb = new StringBuilder();
            if (in != null) {
                BufferedReader r = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                char[] buf = new char[4096];
                int n;
                while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
                r.close();
            }
            if (status >= 400) throw new LinkException(status, sb.toString().trim());
            return sb.toString();
        } catch (LinkException e) {
            throw e;
        } catch (Exception e) {
            throw new LinkException(0, String.valueOf(e.getMessage()));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
