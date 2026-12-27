package com.xconn.noorqurantv;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Local phone↔TV sync payload + merge rules (v1.10.4). Pure Java so the
 * merge logic is unit-testable on a PC. Wire format is line based with
 * URL-encoded values (ASCII only), exchanged over the LAN remote server
 * after pairing; no account and no external server.
 *
 * Merge rules (documented in README):
 * - Favorites: union of both sides, nothing is deleted by sync.
 * - Resume positions: newest timestamp wins per recitation+surah.
 *   A cleared position is a tombstone (ms=-1) with its timestamp, so
 *   finishing a surah on one device is not resurrected by the other.
 *   Legacy positions without a timestamp (ts=0) lose to any timestamped
 *   entry; if both lack timestamps the further position wins.
 * - City / prayer method / Asr: the side whose prayer settings were
 *   edited most recently wins; on a tie (including both never edited
 *   since this feature) the TV/screen side wins.
 */
public final class SyncData {
    private SyncData() {}

    public static final class Resume {
        public String code;
        public int surah;
        public int ms;      // -1 = cleared (tombstone)
        public long ts;     // epoch ms of last save/clear, 0 = legacy
        public Resume(String code, int surah, int ms, long ts) {
            this.code = code; this.surah = surah; this.ms = ms; this.ts = ts;
        }
        public String key() { return code + "|" + surah; }
    }

    public static final class Payload {
        public final Set<String> favorites = new LinkedHashSet<>();
        public final Map<String, Resume> resume = new LinkedHashMap<>();
        public String city = "";        // Data.City.serialize() or empty
        public int method = 0;
        public boolean hanafi = false;
        public long settingsTs = 0;
        // Filled on the merged response only: "tv" or "phone".
        public String settingsSource = "";
    }

    public static String encode(Payload p) {
        StringBuilder sb = new StringBuilder();
        sb.append("v=1\n");
        for (String f : p.favorites) sb.append("fav=").append(enc(f)).append('\n');
        for (Resume r : p.resume.values()) {
            sb.append("resume=").append(enc(r.code)).append('|').append(r.surah)
              .append('|').append(r.ms).append('|').append(r.ts).append('\n');
        }
        sb.append("city=").append(enc(p.city == null ? "" : p.city)).append('\n');
        sb.append("method=").append(p.method).append('\n');
        sb.append("hanafi=").append(p.hanafi ? 1 : 0).append('\n');
        sb.append("settings_ts=").append(p.settingsTs).append('\n');
        if (p.settingsSource != null && !p.settingsSource.isEmpty())
            sb.append("settings_source=").append(p.settingsSource).append('\n');
        return sb.toString();
    }

    public static Payload decode(String s) {
        Payload p = new Payload();
        if (s == null) return p;
        for (String line : s.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq);
            String v = line.substring(eq + 1);
            try {
                if ("fav".equals(k)) {
                    String f = dec(v);
                    if (!f.isEmpty()) p.favorites.add(f);
                } else if ("resume".equals(k)) {
                    String[] parts = v.split("\\|", -1);
                    if (parts.length == 4) {
                        Resume r = new Resume(dec(parts[0]),
                                Integer.parseInt(parts[1]),
                                Integer.parseInt(parts[2]),
                                Long.parseLong(parts[3]));
                        if (!r.code.isEmpty() && r.surah >= 1 && r.surah <= 114)
                            p.resume.put(r.key(), r);
                    }
                } else if ("city".equals(k)) p.city = dec(v);
                else if ("method".equals(k)) p.method = Integer.parseInt(v);
                else if ("hanafi".equals(k)) p.hanafi = "1".equals(v);
                else if ("settings_ts".equals(k)) p.settingsTs = Long.parseLong(v);
                else if ("settings_source".equals(k)) p.settingsSource = v;
            } catch (Exception ignored) {}
        }
        return p;
    }

    /** Merge phone + TV payloads; the result is applied on both sides. */
    public static Payload merge(Payload phone, Payload tv) {
        Payload out = new Payload();
        out.favorites.addAll(tv.favorites);
        out.favorites.addAll(phone.favorites);
        Set<String> keys = new LinkedHashSet<>();
        keys.addAll(tv.resume.keySet());
        keys.addAll(phone.resume.keySet());
        for (String key : keys) {
            Resume a = phone.resume.get(key);
            Resume b = tv.resume.get(key);
            out.resume.put(key, pickResume(a, b));
        }
        if (phone.settingsTs > tv.settingsTs) {
            out.city = phone.city; out.method = phone.method;
            out.hanafi = phone.hanafi; out.settingsTs = phone.settingsTs;
            out.settingsSource = "phone";
        } else {
            out.city = tv.city; out.method = tv.method;
            out.hanafi = tv.hanafi; out.settingsTs = tv.settingsTs;
            out.settingsSource = "tv";
        }
        return out;
    }

    private static Resume pickResume(Resume phone, Resume tv) {
        if (phone == null) return tv;
        if (tv == null) return phone;
        if (phone.ts != tv.ts) return phone.ts > tv.ts ? phone : tv;
        // Same timestamp (incl. both legacy ts=0): further progress wins;
        // a tombstone only wins through a strictly newer timestamp.
        return phone.ms >= tv.ms ? phone : tv;
    }

    public static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (UnsupportedEncodingException e) { return ""; }
    }
    public static String dec(String s) {
        try { return URLDecoder.decode(s == null ? "" : s, "UTF-8"); }
        catch (Exception e) { return ""; }
    }
}
