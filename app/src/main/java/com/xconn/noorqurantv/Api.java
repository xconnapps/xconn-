package com.xconn.noorqurantv;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

public final class Api {
    private Api() {}

    /**
     * v1.10.16 (Ali): Quran reciters and playback come ONLY from
     * his two sources: SurahQuran (surahquran.com/qura.html, 240
     * reciters) and Assabile (ar.assabile.com/quran, 585 reciters).
     * The two lists are merged and de-duplicated by normalized
     * Arabic name; a merged reciter keeps both sources and the
     * player fails over between them. MP3Quran/Islamic Network
     * catalogues were removed from the reciter list and playback.
     * Verified live 2026-12-28: Assabile reciter pages embed
     * direct media.assabile.com MP3s (206 audio/mpeg, ranges);
     * SurahQuran pages carry data-base + data-have, but its own
     * sq-au.php endpoint redirects to the MP3Quran CDN and its
     * /mp3/<dir>/ pages point at mp3quran server hosts, i.e.
     * SurahQuran has no direct audio hosting of its own.
     */
    public static final class Recitation {
        public String code, reciterName, riwayah, style;
        public String assabileSlug;      // ar.assabile.com/<slug>
        public String surahQuranPage;    // surahquran.com reciter page
        public String surahQuranBase;    // data-base from that page
        public List<Integer> surahs = new ArrayList<>();
        public boolean complete;
        public boolean detailLoaded;
        public int knownSurahCount = -1;
        public final java.util.Map<Integer, String> assabileAudio =
                new java.util.HashMap<>();
        public String label() { return reciterName; }
        public String sourceLabel() {
            boolean a = assabileSlug != null && !assabileSlug.isEmpty();
            boolean q = surahQuranPage != null && !surahQuranPage.isEmpty();
            if (a && q) return Lang.s("السبيل + سورة قرآن");
            if (a) return Lang.s("السبيل");
            return Lang.s("سورة قرآن");
        }
        public String subLabel() {
            StringBuilder sb = new StringBuilder();
            if (riwayah != null && !riwayah.isEmpty()) sb.append(riwayah);
            if (style != null && !style.isEmpty()) {
                if (sb.length() > 0) sb.append(" - ");
                sb.append(styleArabic(style));
            }
            if (sb.length() > 0) sb.append(" - ");
            sb.append(sourceLabel());
            int n = detailLoaded ? surahs.size() : knownSurahCount;
            if (n >= 114) sb.append(Lang.s(" - مصحف كامل"));
            else if (n > 0) sb.append(" - ").append(n).append(Lang.s(" سورة"));
            return sb.toString();
        }
        public String audioUrlAssabile(int surah) {
            return assabileAudio.get(surah);
        }
        public String audioUrlSurahQuran(int surah) {
            if (surahQuranBase == null || surahQuranBase.isEmpty()) return null;
            return surahQuranBase + String.format("%03d.mp3", surah);
        }
        public String serialize() {
            StringBuilder sb = new StringBuilder();
            sb.append(code).append("|").append(reciterName).append("|")
              .append(riwayah == null ? "" : riwayah).append("|")
              .append(style == null ? "" : style).append("|")
              .append(assabileSlug == null ? "" : assabileSlug).append("|")
              .append(surahQuranPage == null ? "" : surahQuranPage).append("|")
              .append(surahQuranBase == null ? "" : surahQuranBase).append("|");
            for (int i = 0; i < surahs.size(); i++) { if (i > 0) sb.append(","); sb.append(surahs.get(i)); }
            sb.append("|");
            boolean first = true;
            for (java.util.Map.Entry<Integer, String> e : assabileAudio.entrySet()) {
                if (!first) sb.append(";");
                first = false;
                sb.append(e.getKey()).append("=").append(e.getValue());
            }
            return sb.toString();
        }
        public static Recitation parse(String s) {
            if (s == null) return null;
            String[] p = s.split("\\|", -1);
            // Pre-v1.10.16 entries came from the removed catalogue;
            // ignore them so no removed-source reciter can return.
            if (p.length < 9 || !(p[0].startsWith("assabile:")
                    || p[0].startsWith("surahquran:"))) return null;
            Recitation r = new Recitation();
            r.code = p[0]; r.reciterName = p[1]; r.riwayah = p[2]; r.style = p[3];
            r.assabileSlug = p[4]; r.surahQuranPage = p[5]; r.surahQuranBase = p[6];
            if (!p[7].isEmpty()) for (String n : p[7].split(",")) {
                try { r.surahs.add(Integer.parseInt(n)); } catch (Exception ignored) {}
            }
            if (!p[8].isEmpty()) for (String pair : p[8].split(";")) {
                int eq = pair.indexOf('=');
                if (eq > 0) try {
                    r.assabileAudio.put(Integer.parseInt(pair.substring(0, eq)),
                            pair.substring(eq + 1));
                } catch (Exception ignored) {}
            }
            r.complete = r.surahs.size() >= 114;
            r.detailLoaded = !r.surahs.isEmpty();
            r.knownSurahCount = r.surahs.size();
            return r;
        }
    }

    /** De-duplication key: normalized Arabic name, spacing/ال/بن ignored. */
    public static String reciterNameKey(String name) {
        String n = normalize(name).replaceAll("[^\\u0621-\\u064Aa-z0-9 ]", " ");
        StringBuilder sb = new StringBuilder();
        for (String w : n.split("\\s+")) {
            if (w.isEmpty() || w.equals("بن") || w.equals("ابن")
                    || w.equals("الشيخ") || w.equals("شيخ")) continue;
            if (w.startsWith("ال") && w.length() > 3) w = w.substring(2);
            sb.append(w);
        }
        return sb.toString();
    }

    public static String styleArabic(String style) {
        if ("murattal".equals(style)) return Lang.s("مرتل");
        if ("mujawwad".equals(style)) return Lang.s("مجود");
        if ("muallim".equals(style)) return Lang.s("معلم");
        return style;
    }

    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch >= '\u064B' && ch <= '\u0652') continue; // diacritics
            if (ch == '\u0640' || ch == '\u0670') continue;
            if (ch == 'إ' || ch == 'أ' || ch == 'آ' || ch == 'ٱ') ch = 'ا';
            else if (ch == 'ة') ch = 'ه';
            else if (ch == 'ى') ch = 'ي';
            else if (ch == 'ؤ') ch = 'و';
            else if (ch == 'ئ') ch = 'ي';
            sb.append(Character.toLowerCase(ch));
        }
        return sb.toString().trim();
    }

    private static String httpGet(String url) throws Exception {
        return httpGet(url, "application/json");
    }
    private static String httpGetHtml(String url) throws Exception {
        return httpGet(url, "text/html");
    }
    private static String httpGet(String url, String accept) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV) XconnNoorQuranTV/1.4");
        conn.setRequestProperty("Accept", accept);
        try {
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            if (in == null) throw new Exception("HTTP " + code);
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = br.read(buf)) > 0) {
                sb.append(buf, 0, n);
                // v1.10.11: a runaway response must not OOM the box.
                if (sb.length() > 8388608) throw new Exception("response too large");
            }
            br.close();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            return sb.toString().replace("\uFEFF", "");
        } finally { conn.disconnect(); }
    }

    /**
     * Official Aloula (Saudi Broadcasting Authority) live stream:
     * the player API returns a freshly signed HLS URL on every request
     * (the signature is short-lived), so fetch it at play time.
     * Returns "" on any failure; caller falls back.
     */
    public static String liveStreamUrl(boolean makkah) {
        try {
            String body = httpGet(makkah ? Guard.liveApiMakkah() : Guard.liveApiMadinah());
            String hls = new org.json.JSONObject(body)
                    .getJSONObject("streams").optString("hls", "");
            return hls != null && hls.startsWith("https://") ? hls : "";
        } catch (Throwable e) {
            return "";
        }
    }

    private static String cachedGet(Context ctx, String cacheName, String url, long maxAgeMs) throws Exception {
        File f = new File(ctx.getCacheDir(), cacheName);
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < maxAgeMs && f.length() > 100) {
            return readFile(f);
        }
        try {
            String body = httpGet(url);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(body.getBytes("UTF-8")); fos.close();
            return body;
        } catch (Exception e) {
            if (f.exists() && f.length() > 100) return readFile(f); // stale cache fallback
            throw e;
        }
    }
    private static String readFile(File f) throws Exception {
        // v1.10.12: a corrupt/oversized cache file must never OOM
        // the box during long playback (was: allocate f.length()).
        if (f.length() > 8388608L) throw new Exception("cache file too large");
        FileInputStream fis = new FileInputStream(f);
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 8388608) throw new Exception("cache file too large");
            }
            return new String(out.toByteArray(), "UTF-8");
        } finally { try { fis.close(); } catch (Exception ignored) {} }
    }

    /**
     * Reciter index from Ali's two sources only (cached 24h as a
     * parsed TSV): Assabile ar.assabile.com/quran pages 1..10
     * (585 reciters, 60 per page) merged with SurahQuran
     * surahquran.com/qura.html (240 reciters), de-duplicated by
     * normalized Arabic name. If one source is unreachable the
     * other still loads; a stale cache beats an empty list.
     */
    public static List<Recitation> recitations(Context ctx) throws Exception {
        File cache = new File(ctx.getCacheDir(), "reciters_two_sources_v1.tsv");
        if (cache.exists() && System.currentTimeMillis() - cache.lastModified()
                < 24L * 3600 * 1000 && cache.length() > 1000) {
            List<Recitation> cached = parseReciterCache(readFile(cache));
            if (cached.size() > 100) return cached;
        }
        List<Recitation> out = new ArrayList<>();
        java.util.Map<String, Recitation> byKey = new java.util.HashMap<>();
        Exception failure = null;
        try { loadAssabileIndex(out, byKey); } catch (Exception e) { failure = e; }
        try { loadSurahQuranIndex(out, byKey); } catch (Exception e) { failure = e; }
        if (out.isEmpty()) {
            if (cache.exists() && cache.length() > 1000) {
                List<Recitation> cached = parseReciterCache(readFile(cache));
                if (!cached.isEmpty()) return cached;
            }
            throw failure != null ? failure : new Exception("reciter index empty");
        }
        try {
            StringBuilder sb = new StringBuilder();
            for (Recitation r : out) {
                sb.append(r.code).append('\t').append(r.reciterName).append('\t')
                  .append(r.riwayah == null ? "" : r.riwayah).append('\t')
                  .append(r.assabileSlug == null ? "" : r.assabileSlug).append('\t')
                  .append(r.surahQuranPage == null ? "" : r.surahQuranPage).append('\t')
                  .append(r.knownSurahCount).append('\n');
            }
            FileOutputStream fos = new FileOutputStream(cache);
            fos.write(sb.toString().getBytes("UTF-8")); fos.close();
        } catch (Exception ignored) {}
        return out;
    }

    private static List<Recitation> parseReciterCache(String body) {
        List<Recitation> out = new ArrayList<>();
        for (String line : body.split("\n")) {
            String[] p = line.split("\t", -1);
            if (p.length < 6) continue;
            Recitation r = new Recitation();
            r.code = p[0]; r.reciterName = p[1]; r.riwayah = p[2];
            r.assabileSlug = p[3]; r.surahQuranPage = p[4];
            try { r.knownSurahCount = Integer.parseInt(p[5].trim()); }
            catch (Exception ignored) {}
            if (!r.reciterName.isEmpty()) out.add(r);
        }
        return out;
    }

    private static void loadAssabileIndex(List<Recitation> out,
            java.util.Map<String, Recitation> byKey) throws Exception {
        java.util.regex.Pattern anchor = java.util.regex.Pattern.compile(
                "<a href=\"/([a-z0-9-]+)\">\\s*<b>([^<]+)</b>");
        int found = 0;
        for (int page = 1; page <= 10; page++) {
            String html = httpGetHtml("https://ar.assabile.com/quran?page=" + page);
            java.util.regex.Matcher m = anchor.matcher(html);
            while (m.find()) {
                String slug = m.group(1);
                String name = m.group(2).trim();
                if (name.isEmpty()) continue;
                Recitation r = new Recitation();
                r.code = "assabile:" + slug;
                r.reciterName = name;
                r.riwayah = "";
                r.assabileSlug = slug;
                out.add(r);
                byKey.put(reciterNameKey(name), r);
                found++;
            }
        }
        if (found == 0) throw new Exception("assabile index empty");
    }

    private static void loadSurahQuranIndex(List<Recitation> out,
            java.util.Map<String, Recitation> byKey) throws Exception {
        String html = httpGetHtml("https://surahquran.com/qura.html");
        java.util.regex.Pattern li = java.util.regex.Pattern.compile(
                "<li([^>]*)>\\s*<a href=\""
                + "(https://surahquran\\.com/(?:quran-mp3-qari-\\d+\\.html|mp3/[^\\\"]+/))\""
                + "[^>]*>([^<]+)</a>(.*?)</li>", java.util.regex.Pattern.DOTALL);
        java.util.regex.Matcher m = li.matcher(html);
        int found = 0;
        while (m.find()) {
            String riwayah = "";
            java.util.regex.Matcher rm = java.util.regex.Pattern
                    .compile("data-r=\"([^\"]*)\"").matcher(m.group(1));
            if (rm.find()) riwayah = rm.group(1).trim();
            String page = m.group(2);
            String name = m.group(3).trim();
            String tail = m.group(4);
            if (name.isEmpty()) continue;
            found++;
            int count = -1;
            java.util.regex.Matcher em = java.util.regex.Pattern
                    .compile("(\\d+)\\s*سورة").matcher(tail);
            if (em.find()) count = Integer.parseInt(em.group(1));
            else if (page.contains("/mp3/")) count = 114; // complete mushaf
            Recitation r = byKey.get(reciterNameKey(name));
            if (r == null) {
                r = new Recitation();
                r.code = "surahquran:" + page.substring("https://surahquran.com/".length());
                r.reciterName = name;
                out.add(r);
                byKey.put(reciterNameKey(name), r);
            }
            r.surahQuranPage = page;
            if ((r.riwayah == null || r.riwayah.isEmpty()) && !riwayah.isEmpty())
                r.riwayah = riwayah;
            if (count > r.knownSurahCount) r.knownSurahCount = count;
        }
        if (found == 0) throw new Exception("surahquran index empty");
    }

    /**
     * Load one reciter's surahs/audio from his source page(s):
     * Assabile page embeds direct media.assabile.com MP3 per surah;
     * SurahQuran page carries data-base (+ data-have surah list).
     * Union of both; either source alone is enough.
     */
    public static void loadRecitationDetail(Recitation r) {
        if (r == null || r.detailLoaded) return;
        java.util.TreeSet<Integer> surahs = new java.util.TreeSet<>();
        if (r.assabileSlug != null && !r.assabileSlug.isEmpty()) {
            try {
                String html = httpGetHtml("https://ar.assabile.com/" + r.assabileSlug);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                        "https://media\\.assabile\\.com/[^\"'\\s<>]+?-(\\d{3})-[^\"'\\s<>]+?\\.mp3")
                        .matcher(html);
                while (m.find()) {
                    int surah = Integer.parseInt(m.group(1));
                    if (surah >= 1 && surah <= 114
                            && !r.assabileAudio.containsKey(surah)) {
                        r.assabileAudio.put(surah, m.group(0));
                        surahs.add(surah);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (r.surahQuranPage != null && !r.surahQuranPage.isEmpty()) {
            try {
                String html = httpGetHtml(r.surahQuranPage);
                java.util.regex.Matcher base = java.util.regex.Pattern
                        .compile("data-base=\"([^\"]+)\"").matcher(html);
                if (base.find()) {
                    r.surahQuranBase = base.group(1);
                    java.util.regex.Matcher have = java.util.regex.Pattern
                            .compile("data-have=\"([0-9,]+)\"").matcher(html);
                    if (have.find()) {
                        for (String n : have.group(1).split(",")) {
                            try {
                                int surah = Integer.parseInt(n.trim());
                                if (surah >= 1 && surah <= 114) surahs.add(surah);
                            } catch (Exception ignored) {}
                        }
                    } else {
                        for (int i = 1; i <= 114; i++) surahs.add(i);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (!surahs.isEmpty()) {
            r.surahs = new ArrayList<>(surahs);
            r.complete = r.surahs.size() >= 114;
            r.knownSurahCount = r.surahs.size();
            r.detailLoaded = true;
        }
    }

    /** Quran.com public API: Uthmani text of a surah. Returns list of verse texts. */
    public static List<String> surahText(Context ctx, int surah) throws Exception {
        String body = cachedGet(ctx, "surah_" + surah + ".json",
                Guard.quranBase() + "/quran/verses/uthmani?chapter_number=" + surah,
                30L * 24 * 3600 * 1000);
        JSONObject root = new JSONObject(body);
        JSONArray verses = root.getJSONArray("verses");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < verses.length(); i++) out.add(verses.getJSONObject(i).optString("text_uthmani").trim());
        return out;
    }

    public static final class VerseHit {
        public String verseKey, text;
        public int surah, ayah;
    }

    /** Quran.com search. Note: language=ar returns 204; language=en works with Arabic queries. */
    public static List<VerseHit> searchVerses(String query) throws Exception {
        String url = Guard.quranBase() + "/search?q=" + URLEncoder.encode(query, "UTF-8")
                + "&size=20&language=en";
        String body = httpGet(url);
        List<VerseHit> out = new ArrayList<>();
        if (body == null || body.trim().isEmpty()) return out;
        JSONObject search = new JSONObject(body).optJSONObject("search");
        if (search == null) return out;
        JSONArray results = search.optJSONArray("results");
        if (results == null) return out;
        for (int i = 0; i < results.length(); i++) {
            JSONObject o = results.getJSONObject(i);
            VerseHit h = new VerseHit();
            h.verseKey = o.optString("verse_key");
            h.text = o.optString("text");
            String[] p = h.verseKey.split(":");
            if (p.length == 2) { try { h.surah = Integer.parseInt(p[0]); h.ayah = Integer.parseInt(p[1]); } catch (Exception ignored) {} }
            out.add(h);
        }
        return out;
    }

    // ---------- word-by-word tracking ----------
    public static final class Word {
        public int ayah, position;
        public String text;
    }
    public static final class Timing {
        public int ayah, word; // word=0 for ayah-level
        public long startMs, endMs;
        public int occurrence;
    }

    /** Quran.com words for a surah (Uthmani), paginated, cached 30 days. */
    public static List<Word> surahWords(Context ctx, int surah) throws Exception {
        List<Word> out = new ArrayList<>();
        int page = 1;
        while (page > 0 && page <= 20) {
            String body = cachedGet(ctx, "words_" + surah + "_" + page + ".json",
                    Guard.quranBase() + "/verses/by_chapter/" + surah
                            + "?words=true&word_fields=text_uthmani&per_page=50&page=" + page,
                    30L * 24 * 3600 * 1000);
            JSONObject root = new JSONObject(body);
            JSONArray verses = root.getJSONArray("verses");
            for (int i = 0; i < verses.length(); i++) {
                JSONObject v = verses.getJSONObject(i);
                int ayah = v.optInt("verse_number", out.size() + 1);
                JSONArray words = v.optJSONArray("words");
                if (words == null) continue;
                for (int j = 0; j < words.length(); j++) {
                    JSONObject w = words.getJSONObject(j);
                    if (!"word".equals(w.optString("char_type_name"))) continue;
                    Word word = new Word();
                    word.ayah = ayah;
                    word.position = w.optInt("position", j + 1);
                    word.text = w.optString("text_uthmani", w.optString("text")).trim();
                    if (!word.text.isEmpty() && out.size() < 20000) out.add(word);
                }
            }
            JSONObject pg = root.optJSONObject("pagination");
            page = (pg != null && !pg.isNull("next_page")) ? pg.optInt("next_page", 0) : 0;
        }
        return out;
    }

    private static String sanitize(String s) { return s.replaceAll("[^A-Za-z0-9_-]", "_"); }

    /**
     * Word timings were served by the removed MP3Quran catalogue;
     * neither of Ali's two sources publishes a timing API, so
     * tracking falls back to ayah text without word sync.
     */
    public static List<Timing> wordTimings(Context ctx, String recitationCode, int surah) throws Exception {
        if (recitationCode != null && (recitationCode.startsWith("assabile:")
                || recitationCode.startsWith("surahquran:")))
            throw new Exception("no timings from the two sources");
        String body = cachedGet(ctx, "wt_" + sanitize(recitationCode) + "_" + surah + ".json",
                Guard.mp3Base() + "/recitations/" + recitationCode + "/surahs/" + surah + "/word-timings",
                30L * 24 * 3600 * 1000);
        JSONObject data = new JSONObject(body).getJSONObject("data");
        JSONArray words = data.getJSONArray("words");
        List<Timing> out = new ArrayList<>();
        for (int i = 0; i < words.length(); i++) {
            JSONArray a = words.getJSONArray(i);
            Timing t = new Timing();
            t.ayah = a.optInt(0); t.word = a.optInt(1);
            t.startMs = a.optLong(2); t.endMs = a.optLong(3); t.occurrence = a.optInt(4, 1);
            if (t.ayah > 0 && t.word > 0 && out.size() < 20000) out.add(t);
        }
        return out;
    }

    public static List<Timing> ayahTimings(Context ctx, String recitationCode, int surah) throws Exception {
        if (recitationCode != null && (recitationCode.startsWith("assabile:")
                || recitationCode.startsWith("surahquran:")))
            throw new Exception("no timings from the two sources");
        String body = cachedGet(ctx, "at_" + sanitize(recitationCode) + "_" + surah + ".json",
                Guard.mp3Base() + "/recitations/" + recitationCode + "/surahs/" + surah + "/ayah-timings",
                30L * 24 * 3600 * 1000);
        JSONObject data = new JSONObject(body).getJSONObject("data");
        JSONArray ayahs = data.getJSONArray("ayahs");
        List<Timing> out = new ArrayList<>();
        for (int i = 0; i < ayahs.length(); i++) {
            JSONArray a = ayahs.getJSONArray(i);
            Timing t = new Timing();
            t.ayah = a.optInt(0); t.word = 0;
            t.startMs = a.optLong(1); t.endMs = a.optLong(2);
            if (t.ayah > 0 && out.size() < 20000) out.add(t);
        }
        return out;
    }

    /** Index of timing active at posMs (last with start <= pos), or -1. Timings sorted by start. */
    public static int timingIndexAt(List<Timing> timings, long posMs) {
        int lo = 0, hi = timings.size() - 1, ans = -1;
        while (lo <= hi) {
            int mid = (lo + hi) / 2;
            if (timings.get(mid).startMs <= posMs) { ans = mid; lo = mid + 1; } else hi = mid - 1;
        }
        return ans;
    }

    // ---------- adhkar / duas ----------
    public static final class AdhkarItem {
        public int number, repeat = 1;
        public int chapterId;
        public String text, reference, audioUrl, chapterTitle, translation;
    }

    // ---------- Hisn al-Muslim (official hisnmuslim.com API) ----------
    // Verified live 2026-12-27: index husn_ar.json lists 132 chapters
    // (IDs 1..132); each /api/ar/{id}.json holds that chapter's items with
    // ARABIC_TEXT, REPEAT and per-item AUDIO (267 numbered items in total,
    // last item ID 267 in chapter 132). Audio is streamed, never rehosted.
    public static final class HisnChapter {
        public int id;
        public String title, audioUrl;
    }

    public static List<HisnChapter> hisnIndex(Context ctx) throws Exception {
        String body = cachedGet(ctx, "hisn_index.json",
                Guard.hisnBase() + "/husn_ar.json", 7L * 24 * 3600 * 1000);
        JSONObject root = new JSONObject(body);
        JSONArray arr = null;
        java.util.Iterator<String> keys = root.keys();
        while (keys.hasNext()) {
            Object v = root.opt(keys.next());
            if (v instanceof JSONArray) { arr = (JSONArray) v; break; }
        }
        if (arr == null) throw new Exception("hisn index empty");
        List<HisnChapter> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            HisnChapter ch = new HisnChapter();
            ch.id = o.optInt("ID", 0);
            ch.title = o.optString("TITLE").trim();
            ch.audioUrl = o.optString("AUDIO_URL").trim().replace("http://", "https://");
            if (ch.id > 0 && !ch.title.isEmpty()) out.add(ch);
        }
        java.util.Collections.sort(out, new java.util.Comparator<HisnChapter>() {
            @Override public int compare(HisnChapter a, HisnChapter b) { return a.id - b.id; }
        });
        return out;
    }

    /** One Hisn chapter's items from the official source (cached 7 days). */
    public static List<AdhkarItem> hisnChapterItems(Context ctx, int chapterId) throws Exception {
        String body = cachedGet(ctx, "adhkar_hisn_" + chapterId + ".json",
                Guard.hisnBase() + "/" + chapterId + ".json", 7L * 24 * 3600 * 1000);
        JSONObject root = new JSONObject(body);
        JSONArray arr = null; String title = "";
        java.util.Iterator<String> keys = root.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = root.opt(k);
            if (v instanceof JSONArray) { arr = (JSONArray) v; title = k; break; }
        }
        if (arr == null) throw new Exception("hisn chapter empty");
        List<AdhkarItem> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            AdhkarItem it = new AdhkarItem();
            it.number = o.optInt("ID", i + 1);
            it.chapterId = chapterId;
            it.chapterTitle = title;
            it.text = o.optString("ARABIC_TEXT").trim();
            it.repeat = Math.max(1, o.optInt("REPEAT", 1));
            if (it.number == 83) it.repeat = 7; // known data bug: text says seven times
            it.reference = Lang.s("حصن المسلم") + " - " + Lang.hisnTitle(chapterId, title);
            it.audioUrl = o.optString("AUDIO").trim().replace("http://", "https://");
            if (!it.text.isEmpty()) out.add(it);
        }
        return out;
    }

    /**
     * Next Hisn item in rotation (book order, chapter by chapter). Advances
     * the persisted position only after a successful fetch, so consecutive
     * popups never repeat the same item. Throws if unavailable (offline and
     * nothing cached) so callers can fall back to the built-in duas.
     */
    public static synchronized AdhkarItem nextHisnPopupItem(Context ctx) throws Exception {
        int chapter = Prefs.hisnChapter(ctx);
        int index = Prefs.hisnItemIndex(ctx);
        for (int guard = 0; guard < 140; guard++) {
            List<AdhkarItem> items = hisnChapterItems(ctx, chapter);
            if (index < items.size()) {
                AdhkarItem it = items.get(index);
                int nextChapter = chapter, nextIndex = index + 1;
                if (nextIndex >= items.size()) {
                    nextChapter = chapter >= 132 ? 1 : chapter + 1;
                    nextIndex = 0;
                }
                Prefs.setHisnPosition(ctx, nextChapter, nextIndex);
                return it;
            }
            chapter = chapter >= 132 ? 1 : chapter + 1;
            index = 0;
        }
        throw new Exception("hisn rotation exhausted");
    }

    /** Warm the cache for the next rotation chapter (best effort). */
    public static void prefetchHisnNext(Context ctx) {
        try { hisnChapterItems(ctx, Prefs.hisnChapter(ctx)); } catch (Exception ignored) {}
    }

    /**
     * Adhkar chapter text+audio. Primary: Mumin API (split morning/evening,
     * Arabic reference + repeat, per-item Hisn al-Muslim audio).
     * Fallback: official hisnmuslim.com chapter JSON.
     * Mumin chapters: 27 morning, 28 evening, 29 sleep, 25 after prayer, 16-24 prayer duas.
     */
    public static List<AdhkarItem> adhkarChapter(Context ctx, int chapter) throws Exception {
        try {
            String body = cachedGet(ctx, "adhkar_mumin_" + chapter + ".json",
                    Guard.muminBase() + "/" + chapter + ".json", 7L * 24 * 3600 * 1000);
            JSONObject root = new JSONObject(body);
            JSONArray duas = root.getJSONArray("duas");
            List<AdhkarItem> out = new ArrayList<>();
            for (int i = 0; i < duas.length(); i++) {
                JSONObject o = duas.getJSONObject(i);
                AdhkarItem it = new AdhkarItem();
                it.number = o.optInt("number", i + 1);
                it.text = o.optString("arabic").trim();
                it.repeat = Math.max(1, o.optInt("repeat", 1));
                it.reference = o.optString("reference").trim();
                it.audioUrl = o.optString("audioUrl").trim();
                if (!it.text.isEmpty()) out.add(it);
            }
            if (!out.isEmpty()) return out;
            throw new Exception("empty chapter");
        } catch (Exception e) {
            // Official Hisn al-Muslim fallback (combined morning/evening = 27, after prayer = 25, sleep = 28)
            int hisnChapter = chapter == 28 || chapter == 29 ? (chapter == 29 ? 28 : 27) : chapter;
            String body = cachedGet(ctx, "adhkar_hisn_" + hisnChapter + ".json",
                    Guard.hisnBase() + "/" + hisnChapter + ".json", 7L * 24 * 3600 * 1000);
            JSONObject root = new JSONObject(body);
            JSONArray arr = null;
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                Object v = root.opt(keys.next());
                if (v instanceof JSONArray) { arr = (JSONArray) v; break; }
            }
            if (arr == null) throw e;
            List<AdhkarItem> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                AdhkarItem it = new AdhkarItem();
                it.number = o.optInt("ID", i + 1);
                it.text = o.optString("ARABIC_TEXT").trim();
                it.repeat = Math.max(1, o.optInt("REPEAT", 1));
                if (it.number == 83) it.repeat = 7; // known data bug: text says seven times
                it.reference = Lang.s("حصن المسلم");
                it.audioUrl = o.optString("AUDIO").trim().replace("http://", "https://");
                if (!it.text.isEmpty()) out.add(it);
            }
            return out;
        }
    }

    // ---------- v1.8: IP city, translations, audio robustness ----------
    public static final class IpCity {
        public Data.City city;
        public String source;
    }

    /** Detect city from internet IP geolocation (multiple HTTPS fallbacks). */
    public static IpCity ipCity() throws Exception {
        String[][] endpoints = {
            {Guard.ipGeo1(), Lang.s("خدمة تحديد موقع 1")},
            {Guard.ipGeo2(), Lang.s("خدمة تحديد موقع 2")},
            {Guard.ipGeo3(), Lang.s("خدمة تحديد موقع 3")}
        };
        Exception last = null;
        for (String[] ep : endpoints) {
            try {
                JSONObject o = new JSONObject(httpGet(ep[0]));
                if (o.has("success") && !o.optBoolean("success", true)) continue;
                if (o.optBoolean("error", false)) continue;
                String city = o.optString("city").trim();
                String country = o.optString("country_name", o.optString("country")).trim();
                double lat = o.optDouble("latitude", Double.NaN);
                double lon = o.optDouble("longitude", Double.NaN);
                String tz = "";
                Object tzObj = o.opt("timezone");
                if (tzObj instanceof JSONObject) tz = ((JSONObject) tzObj).optString("id");
                else if (tzObj != null) tz = tzObj.toString();
                if (city.isEmpty() || Double.isNaN(lat) || Double.isNaN(lon)) continue;
                if (tz == null || tz.isEmpty()) tz = java.util.TimeZone.getDefault().getID();
                IpCity r = new IpCity();
                r.city = new Data.City(city, country.isEmpty() ? "-" : country, lat, lon, tz);
                r.source = ep[1];
                return r;
            } catch (Exception e) { last = e; }
        }
        throw last != null ? last : new Exception("ip geo failed");
    }

    /** Ayah translations for a surah (Quran.com; en=20 Saheeh, fr=31 Hamidullah). */
    public static List<String> surahTranslation(Context ctx, int surah, int resourceId) throws Exception {
        String body = cachedGet(ctx, "trans_" + resourceId + "_" + surah + ".json",
                Guard.quranBase() + "/quran/translations/" + resourceId + "?chapter_number=" + surah,
                30L * 24 * 3600 * 1000);
        JSONArray arr = new JSONObject(body).getJSONArray("translations");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            String t = arr.getJSONObject(i).optString("text");
            t = t.replaceAll("<[^>]+>", "").trim();
            out.add(t);
        }
        return out;
    }

    /**
     * English Hisn translations by item ID (official /api/en; French is not
     * published by hisnmuslim.com, so fr falls back to English text labelled
     * as such in the UI report). Returns id -> translated text.
     */
    public static java.util.Map<Integer, String> hisnTranslations(Context ctx, int chapterId) {
        java.util.Map<Integer, String> out = new java.util.HashMap<>();
        try {
            String base = Guard.hisnBase();
            String enBase = base.endsWith("/ar") ? base.substring(0, base.length() - 3) + "/en" : base;
            String body = cachedGet(ctx, "hisn_en_" + chapterId + ".json",
                    enBase + "/" + chapterId + ".json", 7L * 24 * 3600 * 1000);
            JSONObject root = new JSONObject(body.replace("\uFEFF", ""));
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                Object v = root.opt(keys.next());
                if (v instanceof JSONArray) {
                    JSONArray arr = (JSONArray) v;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        String tr = o.optString("TRANSLATED_TEXT").trim();
                        if (!tr.isEmpty()) out.put(o.optInt("ID", 0), tr);
                    }
                    break;
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** HTTP status check for an audio URL (Hisn test reporting). */
    public static String audioStatus(String url) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV) XconnNoorQuranTV");
            conn.setRequestProperty("Range", "bytes=0-1023");
            int code = conn.getResponseCode();
            String type = conn.getContentType();
            conn.disconnect();
            return "HTTP " + code + (type != null ? " - " + type : "");
        } catch (Exception e) {
            return Lang.s("خطأ: ") + e.getMessage();
        }
    }

    /**
     * Download a short adhkar MP3 into cache and return the local file path.
     * Playing a local file avoids MediaPlayer streaming failures on some
     * receiver firmwares (redirects / slow prepare / cleartext rules).
     */
    public static String downloadAudioToCache(Context ctx, String url) throws Exception {
        File dir = new File(ctx.getCacheDir(), "audio");
        if (!dir.exists()) dir.mkdirs();
        String name = Integer.toHexString(url.hashCode()) + ".mp3";
        File f = new File(dir, name);
        if (f.exists() && f.length() > 4096) return f.getAbsolutePath();
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV) XconnNoorQuranTV");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        InputStream in = conn.getInputStream();
        File tmp = new File(dir, name + ".part");
        FileOutputStream fos = new FileOutputStream(tmp);
        byte[] buf = new byte[16384];
        int n; long total = 0;
        try {
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > 33554432L) throw new Exception("audio too large");
                fos.write(buf, 0, n);
            }
        } finally {
            try { fos.close(); } catch (Exception ignored) {}
            try { in.close(); } catch (Exception ignored) {}
            conn.disconnect();
        }
        if (tmp.length() <= 4096) { tmp.delete(); throw new Exception("audio too small"); }
        if (f.exists()) f.delete();
        if (!tmp.renameTo(f)) throw new Exception("cache rename failed");
        return f.getAbsolutePath();
    }
}
