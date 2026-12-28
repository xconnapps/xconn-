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

    public static final class Recitation {
        public String code, reciterName, riwayah, style, audioBase, audioPattern;
        public List<Integer> surahs = new ArrayList<>();
        public boolean complete;
        public String label() { return reciterName; }
        public String subLabel() {
            String s = riwayah;
            if (style != null && !style.isEmpty()) s += " - " + styleArabic(style);
            s += complete ? Lang.s(" - مصحف كامل") : " - " + surahs.size() + Lang.s(" سورة");
            return s;
        }
        private String audioFile(int surah) {
            return audioPattern == null ? String.format("%03d.mp3", surah)
                    : audioPattern.replace("{surah:03d}", String.format("%03d", surah))
                                  .replace("{surah}", String.valueOf(surah));
        }
        /**
         * v1.10.14 (Ali: audio never arrives, "تعذّر"): the catalogue's
         * serverN.mp3quran.net bases now answer every file with a
         * 301 redirect to cdn.mp3quran.net/audio/<code>/<file>
         * (verified 2026-12-28: all sampled server bases 301; the
         * CDN URL itself returns 206 audio/mpeg for 302 of 303
         * recitations). Receiver MediaPlayer builds often refuse
         * to follow redirects, so playback failed on the box while
         * the same URL worked in a browser. Play the final CDN
         * URL directly; the original base stays as a fallback.
         */
        public String audioUrl(int surah) {
            if (code != null && code.contains("/") && !code.contains(".."))
                return "https://cdn.mp3quran.net/audio/" + code + "/" + audioFile(surah);
            return audioUrlOriginal(surah);
        }
        public String audioUrlOriginal(int surah) {
            return audioBase + audioFile(surah);
        }
        public String serialize() {
            StringBuilder sb = new StringBuilder();
            sb.append(code).append("|").append(reciterName).append("|").append(riwayah).append("|")
              .append(style).append("|").append(audioBase).append("|").append(audioPattern).append("|");
            for (int i = 0; i < surahs.size(); i++) { if (i > 0) sb.append(","); sb.append(surahs.get(i)); }
            return sb.toString();
        }
        public static Recitation parse(String s) {
            if (s == null) return null;
            String[] p = s.split("\\|", -1);
            if (p.length < 7) return null;
            Recitation r = new Recitation();
            r.code=p[0]; r.reciterName=p[1]; r.riwayah=p[2]; r.style=p[3]; r.audioBase=p[4]; r.audioPattern=p[5];
            if (!p[6].isEmpty()) for (String n : p[6].split(",")) { try { r.surahs.add(Integer.parseInt(n)); } catch (Exception ignored) {} }
            r.complete = r.surahs.size() >= 114;
            return r;
        }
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
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV) XconnNoorQuranTV/1.4");
        conn.setRequestProperty("Accept", "application/json");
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

    /** MP3Quran API v4 recitations catalogue (cached 24h). */
    public static List<Recitation> recitations(Context ctx) throws Exception {
        String loc = Lang.code(ctx);
        String body = cachedGet(ctx, "recitations_" + loc + ".json",
                Guard.mp3Base() + "/recitations?locale=" + loc + "&all=true", 24L * 3600 * 1000);
        JSONObject root = new JSONObject(body);
        JSONArray data = root.getJSONArray("data");
        List<Recitation> out = new ArrayList<>();
        for (int i = 0; i < data.length(); i++) {
            JSONObject o = data.getJSONObject(i);
            Recitation r = new Recitation();
            r.code = o.optString("code");
            JSONObject reciter = o.optJSONObject("reciter");
            r.reciterName = reciter != null ? reciter.optString("name") : r.code;
            JSONArray riwayahs = o.optJSONArray("riwayahs");
            r.riwayah = (riwayahs != null && riwayahs.length() > 0)
                    ? riwayahs.getJSONObject(0).optString("name") : "";
            r.style = o.optString("style");
            JSONObject coverage = o.optJSONObject("coverage");
            if (coverage != null) {
                r.complete = coverage.optBoolean("complete", false);
                JSONArray surahs = coverage.optJSONArray("surahs");
                if (surahs != null) for (int j = 0; j < surahs.length(); j++) r.surahs.add(surahs.optInt(j));
            }
            JSONObject audio = o.optJSONObject("audio");
            if (audio != null) {
                r.audioBase = audio.optString("base");
                JSONObject files = audio.optJSONObject("files");
                if (files != null) r.audioPattern = files.optString("original", "{surah:03d}.mp3");
            }
            if (r.audioBase != null && !r.audioBase.isEmpty() && !r.surahs.isEmpty()) out.add(r);
        }
        return out;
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

    /** MP3Quran v4 word timings: [[ayah, word, startMs, endMs, occurrence], ...] */
    public static List<Timing> wordTimings(Context ctx, String recitationCode, int surah) throws Exception {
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

    /** MP3Quran v4 ayah timings: [[ayah, startMs, endMs], ...] (ayah 0 = intro/basmala) */
    public static List<Timing> ayahTimings(Context ctx, String recitationCode, int surah) throws Exception {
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
