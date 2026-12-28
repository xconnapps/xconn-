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
        // v1.10.26 (Ali): EVERY Assabile reading/riwayah of a
        // reciter is its own selectable recitation. A mushaf
        // subpage entry carries its page path and the site's
        // label note (e.g. ختمة كاليفورنيا / الإنجليزية); the
        // primary merged reciter has both empty and sortRank 0,
        // so it always lists first, then his other readings.
        public String assabileMoshaf;    // /<slug>/moshaf/<reading>
        public String assabileNote;
        public int sortRank;
        public String surahQuranPage;    // surahquran.com reciter page
        public String surahQuranBase;    // data-base from that page
        public List<Integer> surahs = new ArrayList<>();
        public boolean complete;
        public boolean detailLoaded;
        public int knownSurahCount = -1;
        public final java.util.Map<Integer, String> assabileAudio =
                new java.util.HashMap<>();
        // v1.10.24: a few Assabile reciters publish only ajza'
        // (30 files, hisb pairs) with no per-surah files at all
        // (Khalil Didi). Keep those files so their audio still
        // plays in the app as it does on the site.
        public final java.util.Map<Integer, String> assabileAjza =
                new java.util.HashMap<>();
        public String label() { return reciterName; }
        /** Searchable text: name + riwayah + style + reading note. */
        public String searchText() {
            return reciterName + " " + (riwayah == null ? "" : riwayah)
                    + " " + styleArabic(style)
                    + " " + (assabileNote == null ? "" : assabileNote);
        }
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
            if (assabileNote != null && !assabileNote.isEmpty()) {
                if (sb.length() > 0) sb.append(" - ");
                sb.append(assabileNote);
            }
            if (sb.length() > 0) sb.append(" - ");
            sb.append(sourceLabel());
            int n = detailLoaded ? surahs.size() : knownSurahCount;
            if (n >= 114) sb.append(Lang.s(" - مصحف كامل"));
            else if (n > 0) sb.append(" - ").append(n).append(Lang.s(" سورة"));
            return sb.toString();
        }
        public String audioUrlAssabile(int surah) {
            String u = assabileAudio.get(surah);
            if (u != null) return u;
            if (!assabileAjza.isEmpty()) {
                // Ajza'-only reciter: play the juz' file that
                // contains this surah's start (juz' start surahs).
                int[] juzStart = {1,2,2,3,4,4,5,6,7,8,9,11,12,15,17,18,
                        21,23,25,27,29,33,36,39,41,46,51,58,67,78};
                int juz = 1;
                for (int i = 0; i < juzStart.length; i++)
                    if (surah >= juzStart[i]) juz = i + 1;
                return assabileAjza.get(juz);
            }
            return null;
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
            // v1.10.26: appended fields (older saved entries parse
            // without them) so a mushaf reading survives as the
            // last recitation / favorite exactly as chosen.
            sb.append("|").append(assabileMoshaf == null ? "" : assabileMoshaf)
              .append("|").append(assabileNote == null ? "" : assabileNote)
              .append("|").append(sortRank);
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
            if (p.length > 9) r.assabileMoshaf = p[9];
            if (p.length > 10) r.assabileNote = p[10];
            if (p.length > 11) try { r.sortRank = Integer.parseInt(p[11].trim()); }
                catch (Exception ignored) {}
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
        // عبد الرحمن == عبدالرحمن, عبد الباسط == عبدالباسط
        return sb.toString().replace("عبدال", "عبد");
    }

    /** Normalized name tokens for subset matching (مشاري بن راشد
     *  العفاسي contains مشاري العفاسي). */
    public static java.util.Set<String> reciterNameTokens(String name) {
        java.util.Set<String> out = new java.util.HashSet<>();
        String n = normalize(name).replaceAll("[^\\u0621-\\u064Aa-z0-9 ]", " ");
        for (String w : n.split("\\s+")) {
            if (w.isEmpty() || w.equals("بن") || w.equals("ابن")
                    || w.equals("الشيخ") || w.equals("شيخ")) continue;
            if (w.startsWith("ال") && w.length() > 3) w = w.substring(2);
            out.add(w.replace("عبدال", "عبد"));
        }
        return out;
    }

    public static String styleArabic(String style) {
        if ("murattal".equals(style)) return Lang.s("مرتل");
        if ("mujawwad".equals(style)) return Lang.s("مجود");
        if ("muallim".equals(style)) return Lang.s("معلم");
        if ("tarawih".equals(style)) return Lang.s("تراويح");
        if ("other".equals(style)) return Lang.s("تلاوات أخرى");
        if ("translated".equals(style)) return Lang.s("مترجم");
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
            if (cached.size() > 100) return expandAssabileMoshafs(ctx, cached);
        }
        List<Recitation> out = new ArrayList<>();
        java.util.Map<String, Recitation> byKey = new java.util.HashMap<>();
        Exception failure = null;
        try { loadAssabileIndex(out, byKey); } catch (Exception e) { failure = e; }
        try { loadSurahQuranIndex(out, byKey); } catch (Exception e) { failure = e; }
        if (out.isEmpty()) {
            if (cache.exists() && cache.length() > 1000) {
                List<Recitation> cached = parseReciterCache(readFile(cache));
                if (!cached.isEmpty()) return expandAssabileMoshafs(ctx, cached);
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
        // Cache stores primary reciters only; mushaf readings are
        // expanded from the bundled catalog on every load, so the
        // cache can never accumulate duplicates.
        return expandAssabileMoshafs(ctx, out);
    }

    /**
     * v1.10.26 (Ali): add ALL of a reciter's Assabile readings /
     * riwayahs as separate selectable recitations. 110 of the 585
     * Assabile reciters publish mushaf subpages (249 on
     * 2026-12-28: other riwayahs, mujawwad, muallim, tarawih,
     * translated, second recordings...); until now the app only
     * followed a subpage when the main page had no surah files,
     * so e.g. Husary showed only his main Hafs murattal, not his
     * Warsh/Qalun/Duri/mujawwad/muallim/translated readings, and
     * Yusuf ibn Noah Ahmad only one of his 20 riwayahs.
     * The bundled catalog (assets/assabile_moshaf.tsv, generated
     * by tools/generate_assabile_moshaf.py) lists every subpage
     * with the site's own label; each becomes a Recitation with
     * its own code, riwayah, style, surah count and note, audio
     * fetched from that subpage on open. The merged primary
     * reciter (Assabile + SurahQuran) keeps sortRank 0 and lists
     * first; readings follow ordered murattal, mujawwad,
     * muallim, other, tarawih, translated last.
     */
    private static List<Recitation> expandAssabileMoshafs(Context ctx,
            List<Recitation> primaries) {
        java.util.Map<String, List<String[]>> bySlug =
                new java.util.HashMap<>();
        try {
            InputStream in = ctx.getAssets().open("assabile_moshaf.tsv");
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("#") || line.trim().isEmpty()) continue;
                String[] p = line.split("\t", -1);
                if (p.length < 3) continue;
                List<String[]> list = bySlug.get(p[0]);
                if (list == null) { list = new ArrayList<>(); bySlug.put(p[0], list); }
                list.add(p);
            }
            br.close();
        } catch (Throwable ignored) {
            return primaries; // catalog missing: primary list as before
        }
        List<Recitation> out = new ArrayList<>(primaries);
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (Recitation r : primaries) codes.add(r.code);
        for (Recitation primary : primaries) {
            if (primary.assabileSlug == null || primary.assabileSlug.isEmpty())
                continue;
            List<String[]> subs = bySlug.get(primary.assabileSlug);
            if (subs == null) continue;
            // Duplicate labels (e.g. two English translations)
            // get a number so the user can tell them apart.
            java.util.Map<String, Integer> labelCount =
                    new java.util.HashMap<>();
            for (String[] p : subs) {
                String key = p[2];
                Integer n = labelCount.get(key);
                labelCount.put(key, n == null ? 1 : n + 1);
            }
            java.util.Map<String, Integer> labelSeen =
                    new java.util.HashMap<>();
            for (String[] p : subs) {
                String path = p[1], label = p[2];
                String code = "assabile:" + path.substring(1);
                if (codes.contains(code)) continue;
                codes.add(code);
                Recitation r = new Recitation();
                r.code = code;
                r.reciterName = primary.reciterName;
                r.assabileSlug = primary.assabileSlug;
                r.assabileMoshaf = path;
                parseMoshafLabel(r, path, label);
                if (labelCount.get(label) > 1) {
                    Integer seen = labelSeen.get(label);
                    int nth = seen == null ? 1 : seen + 1;
                    labelSeen.put(label, nth);
                    if (nth > 1) r.assabileNote =
                            (r.assabileNote == null || r.assabileNote.isEmpty()
                                    ? "" : r.assabileNote + " ")
                            + "(" + nth + ")";
                }
                out.add(r);
            }
        }
        return out;
    }

    /** Riwayah/style/count/note from a mushaf subpage path+label. */
    private static void parseMoshafLabel(Recitation r, String path,
            String label) {
        String sub = path.substring(path.lastIndexOf('/') + 1)
                .replaceAll("-\\d+$", "");
        // Style from the path token (unambiguous).
        if (sub.contains("translated")) r.style = "translated";
        else if (sub.contains("tarawih")) r.style = "tarawih";
        else if (sub.contains("muallim")) r.style = "muallim";
        else if (sub.contains("mujawwad")) r.style = "mujawwad";
        else if (sub.contains("other")) r.style = "other";
        else r.style = "murattal";
        r.sortRank = "murattal".equals(r.style) ? 10
                : "mujawwad".equals(r.style) ? 20
                : "muallim".equals(r.style) ? 30
                : "other".equals(r.style) ? 40
                : "tarawih".equals(r.style) ? 50 : 60;
        r.riwayah = riwayahNameForPath(sub);
        // Label: "ورش، مرتل 114 سورة" / "حفص، تراويح 27 سورة,
        // قراءة من صلاة التراويح 1427 هـ" / "الإنجليزية" (translated)
        // / "المصحف المرتل 1433 ه" (note only).
        String head = label, note = "";
        int comma = label.indexOf(',');
        if (comma >= 0) {
            head = label.substring(0, comma).trim();
            note = label.substring(comma + 1).trim();
        }
        java.util.regex.Matcher cm = java.util.regex.Pattern
                .compile("(\\d+)\\s*(?:سورة|سور)").matcher(head);
        if (cm.find()) r.knownSurahCount = Integer.parseInt(cm.group(1));
        else if (head.contains("سورتان")) r.knownSurahCount = 2;
        else if (head.contains("سورة واحدة")) r.knownSurahCount = 1;
        else if (head.contains("جزء")) r.knownSurahCount = 114; // ajza'
        if ("translated".equals(r.style)) {
            r.assabileNote = head; // the translation language
        } else if (!head.contains("،")) {
            r.assabileNote = head; // e.g. المصحف المرتل 1433 ه
        } else {
            r.assabileNote = note;
        }
        if (r.knownSurahCount >= 114) r.complete = true;
    }

    private static String riwayahNameForPath(String sub) {
        if (sub.startsWith("shuba-hafs")) return "شعبة وحفص عن عاصم";
        if (sub.startsWith("bazzi-qunbul")) return "البزي وقنبل عن ابن كثير";
        if (sub.startsWith("duri-abu-amr")) return "الدوري عن أبي عمرو";
        if (sub.startsWith("duri-kisai")) return "الدوري عن الكسائي";
        if (sub.startsWith("khalaf-hamza")) return "خلف عن حمزة";
        if (sub.startsWith("abu-al-harith")) return "أبو الحارث عن الكسائي";
        if (sub.startsWith("ibn-dhakwan")) return "ابن ذكوان عن ابن عامر";
        if (sub.startsWith("ibn-wardan")) return "ابن وردان عن أبي جعفر";
        if (sub.startsWith("ibn-jammaz")) return "ابن جماز عن أبي جعفر";
        if (sub.startsWith("warsh")) return "ورش عن نافع";
        if (sub.startsWith("qalun")) return "قالون عن نافع";
        if (sub.startsWith("shuba")) return "شعبة عن عاصم";
        if (sub.startsWith("susi")) return "السوسي عن أبي عمرو";
        if (sub.startsWith("khallad")) return "خلاد عن حمزة";
        if (sub.startsWith("bazzi")) return "البزي عن ابن كثير";
        if (sub.startsWith("qunbul")) return "قنبل عن ابن كثير";
        if (sub.startsWith("hisham")) return "هشام عن ابن عامر";
        if (sub.startsWith("ruways")) return "رويس عن يعقوب";
        if (sub.startsWith("rawh")) return "روح عن يعقوب";
        if (sub.startsWith("ishaq")) return "إسحاق عن خلف";
        if (sub.startsWith("idris")) return "إدريس عن خلف";
        return "حفص عن عاصم";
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
     * Assabile page embeds direct MP3 per surah; SurahQuran page
     * carries data-base (+ data-have surah list). Union of both;
     * either source alone is enough.
     *
     * v1.10.24 (Ali: re-check Assabile completely, some reciters
     * work on the site but not in the app). Full crawl of all 585
     * reciter pages on 2026-12-28 found why:
     *  - 581 reciters embed media.assabile.com surah MP3s named
     *    ...-<surah:03d>-....mp3 (47,470 files), which the old
     *    regex caught.
     *  - Badr al-Turki (114) and Islam Sobhi (109) embed
     *    cdn.mp3quran.net/audio/<code>/r1/<surah:03d>.mp3 links,
     *    which the old media.assabile.com-only regex missed
     *    completely, so they had NO audio in the app.
     *  - Mouad el-Kholti's main page is ajza' only (30 hisb-pair
     *    files); his 114 surah files live on a mushaf subpage
     *    (/mouad-el-kholti/moshaf/warsh-murattal-2). 110 reciters
     *    have such mushaf subpages (256 total: other riwayahs,
     *    mujawwad, muallim, tarawih, translated...).
     *  - Khalil Didi publishes ajza' only, no surah files anywhere
     *    on the site; his 30 juz' files are kept so he plays.
     *  - The reciter page header states riwayah/style
     *    ("ورش عن نافع, مرتل, ...") but the app never read it,
     *    so Warsh/Qalun reciters were matched to Hafs timings.
     *  - A detail load that failed for Assabile once (network)
     *    but succeeded for SurahQuran was marked loaded forever,
     *    so Assabile audio never retried.
     * Now every MP3 link on the page is parsed (surah from
     * -NNN- or /NNN.mp3), mushaf subpages are followed when the
     * main page has no surah files, ajza' files are kept as a
     * last resort, riwayah/style are read from the page, and a
     * missing Assabile side is retried on the next open.
     */
    private static int parseAssabileAudio(String html, Recitation r,
            java.util.TreeSet<Integer> surahs) {
        int found = 0;
        String clean = html.replace("\\/", "/").replace("&amp;", "&");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "https?://[^\"'\\s<>]+?\\.mp3").matcher(clean);
        while (m.find()) {
            String url = m.group(0);
            int surah = -1;
            java.util.regex.Matcher sm = java.util.regex.Pattern
                    .compile("-(\\d{3})-[^/]+$").matcher(url);
            if (sm.find()) surah = Integer.parseInt(sm.group(1));
            else {
                java.util.regex.Matcher em = java.util.regex.Pattern
                        .compile("/(\\d{3})\\.mp3$").matcher(url);
                if (em.find()) surah = Integer.parseInt(em.group(1));
            }
            if (surah >= 1 && surah <= 114) {
                if (!r.assabileAudio.containsKey(surah)) {
                    r.assabileAudio.put(surah, url);
                    found++;
                }
                surahs.add(surah);
                continue;
            }
            java.util.regex.Matcher hm = java.util.regex.Pattern
                    .compile("hisb-(\\d+)-et-(\\d+)").matcher(url);
            if (hm.find()) {
                int juz = (Integer.parseInt(hm.group(1)) + 1) / 2;
                if (juz >= 1 && juz <= 30
                        && !r.assabileAjza.containsKey(juz))
                    r.assabileAjza.put(juz, url);
            }
        }
        return found;
    }

    public static void loadRecitationDetail(Recitation r) {
        if (r == null) return;
        // v1.10.26: a mushaf-subpage reading loads ONLY its own
        // subpage (its riwayah/style/count came from the bundled
        // catalog label); no main page, no SurahQuran merge, so
        // its audio is exactly that reading's recording.
        if (r.assabileMoshaf != null && !r.assabileMoshaf.isEmpty()) {
            if (r.detailLoaded) return;
            java.util.TreeSet<Integer> moshafSurahs =
                    new java.util.TreeSet<>(r.surahs);
            try {
                String html = httpGetHtml("https://ar.assabile.com"
                        + r.assabileMoshaf);
                parseAssabileAudio(html, r, moshafSurahs);
                if (moshafSurahs.isEmpty() && !r.assabileAjza.isEmpty())
                    for (int i = 1; i <= 114; i++) moshafSurahs.add(i);
            } catch (Exception ignored) {}
            if (!moshafSurahs.isEmpty()) {
                r.surahs = new ArrayList<>(moshafSurahs);
                r.complete = r.surahs.size() >= 114;
                r.knownSurahCount = r.surahs.size();
                r.detailLoaded = true;
            }
            return;
        }
        boolean assabileMissing = r.assabileSlug != null
                && !r.assabileSlug.isEmpty() && r.assabileAudio.isEmpty()
                && r.assabileAjza.isEmpty();
        if (r.detailLoaded && !assabileMissing) return;
        java.util.TreeSet<Integer> surahs = new java.util.TreeSet<>(r.surahs);
        if (assabileMissing || !r.detailLoaded) {
            if (r.assabileSlug != null && !r.assabileSlug.isEmpty()) {
                try {
                    String html = httpGetHtml("https://ar.assabile.com/" + r.assabileSlug);
                    // Riwayah/style from the page header sub-line.
                    java.util.regex.Matcher sub = java.util.regex.Pattern
                            .compile("<p class=\"sub\">([^<]+)</p>").matcher(html);
                    if (sub.find()) {
                        String[] parts = sub.group(1).split(",");
                        if (parts.length > 0 && (r.riwayah == null || r.riwayah.isEmpty()))
                            r.riwayah = parts[0].trim();
                        if (parts.length > 1 && (r.style == null || r.style.isEmpty())) {
                            String st = styleHint(parts[1], "");
                            if (!st.isEmpty()) r.style = st;
                        }
                    }
                    parseAssabileAudio(html, r, surahs);
                    if (r.assabileAudio.isEmpty() && r.assabileAjza.isEmpty()) {
                        // Main page has no audio at all: follow
                        // mushaf subpages until surah files appear,
                        // plain murattal first, translated/tarawih
                        // last (they are different recordings).
                        // v1.10.26: an ajza'-only main page (Mouad
                        // el-Kholti) no longer borrows its subpage,
                        // because that subpage is now its own
                        // selectable reading; the primary keeps
                        // playing through its juz' files.
                        java.util.List<String> subs = new ArrayList<>();
                        java.util.regex.Matcher lm = java.util.regex.Pattern
                                .compile("href=\"(/" + java.util.regex.Pattern.quote(r.assabileSlug)
                                        + "/moshaf/[^\"]+)\"").matcher(html);
                        while (lm.find()) if (!subs.contains(lm.group(1)))
                            subs.add(lm.group(1));
                        java.util.Collections.sort(subs,
                                new java.util.Comparator<String>() {
                            @Override public int compare(String a, String b) {
                                return mushafRank(a) - mushafRank(b);
                            }
                        });
                        for (String subPage : subs) {
                            try {
                                String sh = httpGetHtml("https://ar.assabile.com" + subPage);
                                parseAssabileAudio(sh, r, surahs);
                            } catch (Exception ignored) {}
                            if (!r.assabileAudio.isEmpty()) break;
                        }
                    }
                    if (r.assabileAudio.isEmpty() && !r.assabileAjza.isEmpty()) {
                        // Ajza'-only reciter: every surah is
                        // reachable through its juz' file.
                        for (int i = 1; i <= 114; i++) surahs.add(i);
                    }
                } catch (Exception ignored) {}
            }
        }
        if (!r.detailLoaded && r.surahQuranPage != null && !r.surahQuranPage.isEmpty()) {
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

    private static int mushafRank(String path) {
        if (path.contains("translated")) return 5;
        if (path.contains("tarawih")) return 4;
        if (path.contains("other")) return 3;
        if (path.contains("muallim")) return 2;
        if (path.contains("mujawwad")) return 1;
        return 0; // plain murattal mushaf first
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
     * v1.10.21: Ali confirmed audio works again but tracking had
     * stopped, because timings came from the removed catalogue and
     * neither of his two audio sources publishes a timing API.
     * Audio and the reciter list stay his two sources; only timing
     * DATA is looked up by matching the reciter's Arabic name in
     * the timings catalogue.
     *
     * v1.10.23 (Ali: tracking is wrong in some surahs, make it
     * accurate): the old matcher ignored riwayah and style, so a
     * reciter with several catalogue recordings (Husary Hafs /
     * Warsh / Qalun / mujawwad / muallim, AbdulBasit mujawwad vs
     * murattal, Afasy Hafs vs Duri) could get timings from a
     * DIFFERENT recording than the audio actually playing, and
     * subset name matching could pick a different person. Now:
     * exact-name matches win, subset matches are used only when
     * they identify one reciter, the played riwayah/style (or a
     * style hint in the name) must match when known, Hafs murattal
     * is preferred when unknown, and several candidates are
     * returned so the caller can validate each timing set against
     * the real audio duration and keep only the one that fits.
     * The same candidates provide MP3Quran audio URLs as a
     * fallback source for reciters whose audio does not work from
     * Assabile/SurahQuran (Ali, v1.10.23).
     */
    public static final class TimingCandidate {
        public String code;        // catalogue recitation code
        public String audioBase;   // catalogue audio base URL
        public String riwayah;     // catalogue riwayah name(s)
        public String style;       // murattal/mujawwad/...
        public int score;
    }

    /**
     * Riwayah key for exact matching. v1.10.26 (Ali: tracking
     * wrong even at ayah level for some reciters): composite and
     * same-name riwayahs must NOT collapse into one key — the old
     * hint returned "دوري" for both Duri-an-Abi-Amr and
     * Duri-an-al-Kisai, "بزي" for Bazzi alone and Bazzi+Qunbul,
     * and "شعبه" for Shuba alone and Shuba+Hafs, so timings of a
     * different riwayah than the one chosen could be accepted.
     */
    private static String riwayahHint(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (String f : fields) if (f != null) sb.append(' ').append(normalize(f));
        String t = sb.toString();
        boolean bazzi = t.contains("البزي") || t.contains("بزي");
        boolean qunbul = t.contains("قنبل");
        if (bazzi && qunbul) return "بزي-قنبل";
        boolean shuba = t.contains("شعبه");
        boolean hafs = t.contains("حفص");
        if (shuba && hafs) return "شعبه-حفص";
        if (t.contains("دوري") && t.contains("كسائي")) return "دوري-كسائي";
        if (t.contains("دوري")) return "دوري-ابوعمرو";
        if (t.contains("ورش")) return "ورش";
        if (t.contains("قالون")) return "قالون";
        if (t.contains("سوسي")) return "سوسي";
        if (shuba) return "شعبه";
        if (t.contains("خلاد")) return "خلاد";
        if (t.contains("خلف")) return "خلف";
        if (bazzi) return "بزي";
        if (qunbul) return "قنبل";
        if (t.contains("ابو الحارث") || t.contains("أبو الحارث")) return "ابوالحارث";
        if (t.contains("ابن وردان")) return "وردان";
        if (t.contains("ابن جماز")) return "جماز";
        if (t.contains("رويس")) return "رويس";
        if (t.contains("روح")) return "روح";
        if (t.contains("اسحاق")) return "اسحاق";
        if (t.contains("ادريس")) return "ادريس";
        if (t.contains("هشام")) return "هشام";
        if (t.contains("ذكوان")) return "ذكوان";
        if (hafs) return "حفص";
        return "";
    }

    private static String styleHint(String style, String name) {
        String t = normalize((style == null ? "" : style) + " "
                + (name == null ? "" : name));
        // v1.10.26: tarawih/other/translated readings exist now;
        // without these keys their style was unknown and plain
        // murattal timings of another recording were accepted.
        if (t.contains("translated") || t.contains("مترجم")) return "translated";
        if (t.contains("tarawih") || t.contains("تراويح")) return "tarawih";
        if (t.contains("mujawwad") || t.contains("مجود")) return "mujawwad";
        if (t.contains("muallim") || t.contains("معلم")) return "muallim";
        if (t.contains("other") || t.contains("تلاوات اخري")) return "other";
        if (t.contains("featured")) return "featured";
        if (t.contains("archival")) return "archival";
        if (t.contains("murattal") || t.contains("مرتل")) return "murattal";
        return "";
    }

    /** Ordered timing/audio candidates for this reciter+surah. */
    public static List<TimingCandidate> timingCandidates(Context ctx,
            String reciterName, String riwayah, String style, int surah)
            throws Exception {
        String want = reciterNameKey(reciterName);
        List<TimingCandidate> out = new ArrayList<>();
        if (want.isEmpty()) return out;
        String body = cachedGet(ctx, "timing_catalog.json",
                Guard.mp3Base() + "/recitations?all=true",
                7L * 24 * 3600 * 1000);
        JSONArray data = new JSONObject(body).getJSONArray("data");
        String wantRiwayah = riwayahHint(riwayah, reciterName);
        String wantStyle = styleHint(style, reciterName);
        // First pass: exact name. Subset matching only if no exact
        // reciter exists AND it identifies a single catalogue reciter.
        java.util.Set<String> subsetReciters = new java.util.HashSet<>();
        boolean hasExact = false;
        for (int i = 0; i < data.length(); i++) {
            JSONObject rec = data.getJSONObject(i).optJSONObject("reciter");
            if (rec == null) continue;
            String candName = rec.optString("name");
            if (want.equals(reciterNameKey(candName))) hasExact = true;
            else {
                java.util.Set<String> wantT = reciterNameTokens(reciterName);
                java.util.Set<String> candT = reciterNameTokens(candName);
                boolean subset = candT.size() >= 2 && wantT.containsAll(candT)
                        || wantT.size() >= 2 && candT.containsAll(wantT);
                if (subset) subsetReciters.add(reciterNameKey(candName));
            }
        }
        boolean useSubset = !hasExact && subsetReciters.size() == 1;
        for (int i = 0; i < data.length(); i++) {
            JSONObject o = data.getJSONObject(i);
            JSONObject rec = o.optJSONObject("reciter");
            if (rec == null) continue;
            String candName = rec.optString("name");
            boolean exact = want.equals(reciterNameKey(candName));
            if (!exact && !useSubset) continue;
            if (!exact) {
                java.util.Set<String> wantT = reciterNameTokens(reciterName);
                java.util.Set<String> candT = reciterNameTokens(candName);
                boolean subset = candT.size() >= 2 && wantT.containsAll(candT)
                        || wantT.size() >= 2 && candT.containsAll(wantT);
                if (!subset) continue;
            }
            // Coverage must include this surah when listed.
            JSONObject cov = o.optJSONObject("coverage");
            JSONArray surahs = cov != null ? cov.optJSONArray("surahs") : null;
            boolean covers = surahs == null;
            if (surahs != null) for (int j = 0; j < surahs.length(); j++)
                if (surahs.optInt(j) == surah) { covers = true; break; }
            if (!covers) continue;
            StringBuilder rw = new StringBuilder();
            JSONArray rws = o.optJSONArray("riwayahs");
            if (rws != null) for (int j = 0; j < rws.length(); j++) {
                JSONObject r = rws.optJSONObject(j);
                if (r != null) rw.append(' ').append(r.optString("name"));
            }
            String candRiwayah = riwayahHint(rw.toString());
            String candStyle = o.optString("style");
            int score = exact ? 100 : 60;
            if (!wantRiwayah.isEmpty()) {
                if (wantRiwayah.equals(candRiwayah)) score += 40;
                else if (!candRiwayah.isEmpty()) continue; // wrong riwayah
            } else if ("حفص".equals(candRiwayah)) score += 15;
            else if (!candRiwayah.isEmpty()) score -= 25;
            if (!wantStyle.isEmpty()) {
                if (wantStyle.equals(candStyle)) score += 30;
                else continue; // wrong style recording
            } else if ("murattal".equals(candStyle)) score += 10;
            else score -= 20;
            if (o.optBoolean("has_ayah_timings")) score += 5;
            TimingCandidate c = new TimingCandidate();
            c.code = o.optString("code");
            JSONObject audio = o.optJSONObject("audio");
            c.audioBase = audio != null ? audio.optString("base") : "";
            c.riwayah = rw.toString().trim();
            c.style = candStyle;
            c.score = score;
            if (!c.code.isEmpty()) out.add(c);
        }
        java.util.Collections.sort(out, new java.util.Comparator<TimingCandidate>() {
            @Override public int compare(TimingCandidate a, TimingCandidate b) {
                return b.score - a.score;
            }
        });
        if (out.size() > 6) out = new ArrayList<>(out.subList(0, 6));
        return out;
    }

    public static String timingCodeFor(Context ctx, String reciterName,
                                       int surah) throws Exception {
        List<TimingCandidate> c = timingCandidates(ctx, reciterName, "", "", surah);
        return c.isEmpty() ? null : c.get(0).code;
    }

    /**
     * MP3Quran audio URLs for this reciter+surah (fallback source,
     * v1.10.23), best riwayah/style match first. The player
     * downloads through the app connection, following redirects.
     */
    public static List<String> mp3AudioUrls(Context ctx, String reciterName,
            String riwayah, String style, int surah) {
        List<String> urls = new ArrayList<>();
        try {
            for (TimingCandidate c : timingCandidates(ctx, reciterName,
                    riwayah, style, surah)) {
                if (c.audioBase != null && c.audioBase.startsWith("http")) {
                    String u = c.audioBase + String.format("%03d.mp3", surah);
                    if (!urls.contains(u)) urls.add(u);
                }
            }
        } catch (Throwable ignored) {}
        return urls;
    }

    private static String resolveTimingCode(Context ctx, String recitationCode,
                                            String reciterName, int surah)
            throws Exception {
        if (recitationCode != null && (recitationCode.startsWith("assabile:")
                || recitationCode.startsWith("surahquran:"))) {
            String code = timingCodeFor(ctx, reciterName, surah);
            if (code == null) throw new Exception("no timing match for reciter");
            return code;
        }
        return recitationCode;
    }

    public static List<Timing> wordTimingsForCode(Context ctx,
            String code, int surah) throws Exception {
        String body = cachedGet(ctx, "wt_" + sanitize(code) + "_" + surah + ".json",
                Guard.mp3Base() + "/recitations/" + code + "/surahs/" + surah + "/word-timings",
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

    public static List<Timing> wordTimings(Context ctx, String recitationCode,
                                           String reciterName, int surah) throws Exception {
        return wordTimingsForCode(ctx,
                resolveTimingCode(ctx, recitationCode, reciterName, surah), surah);
    }

    public static List<Timing> ayahTimingsForCode(Context ctx,
            String code, int surah) throws Exception {
        String body = cachedGet(ctx, "at_" + sanitize(code) + "_" + surah + ".json",
                Guard.mp3Base() + "/recitations/" + code + "/surahs/" + surah + "/ayah-timings",
                30L * 24 * 3600 * 1000);
        JSONObject data = new JSONObject(body).getJSONObject("data");
        JSONArray ayahs = data.getJSONArray("ayahs");
        List<Timing> out = new ArrayList<>();
        for (int i = 0; i < ayahs.length(); i++) {
            JSONArray a = ayahs.getJSONArray(i);
            Timing t = new Timing();
            t.ayah = a.optInt(0); t.word = 0;
            t.startMs = a.optLong(1); t.endMs = a.optLong(2);
            // Keep ayah 0 (the basmala segment, when present):
            // validation needs it to tell whether the timings
            // include the basmala the played file may not.
            if (t.ayah >= 0 && out.size() < 20000) out.add(t);
        }
        return out;
    }

    public static List<Timing> ayahTimings(Context ctx, String recitationCode,
                                           String reciterName, int surah) throws Exception {
        return ayahTimingsForCode(ctx,
                resolveTimingCode(ctx, recitationCode, reciterName, surah), surah);
    }

    /**
     * v1.10.24 (Ali: fetch the ayahs and tracking from Assabile
     * itself too). Checked live 2026-12-28: Assabile's reader
     * (ar.assabile.com/read-quran) publishes, for 93 reciter sets,
     * per-surah ayah timings and, for the main sets, word timings
     * at /read-quran/timings/<set>/<surah> (JSON: url, words flag,
     * timings {ayah:[startMs,endMs,[[word,startMs,endMs],...]]}),
     * plus the Uthmani ayah text on every track page
     * (/<slug>/quran/<surah-slug>, spans class="v" data-ayah).
     * Sets named "(السورة كاملة)" time the exact
     * media.assabile.com file this app plays (ayah level only);
     * the main sets time an external file of the same reciter
     * (word level, different recording/duration), so every set
     * is still validated against the real audio duration by the
     * caller and only a fitting set is shown. Assabile timings
     * are tried FIRST, then the MP3Quran catalogue, then the
     * estimated ayah-only tracking.
     */
    public static final class AssabileTimingSet {
        public String set;      // numeric set id
        public String name;     // option label, may carry style note
        public boolean fullSurah; // "(السورة كاملة)": exact file
    }

    public static List<AssabileTimingSet> assabileTimingSets(Context ctx)
            throws Exception {
        String body = cachedGet(ctx, "assabile_reader_sets.html",
                "https://ar.assabile.com/read-quran/al-fatiha",
                7L * 24 * 3600 * 1000);
        List<AssabileTimingSet> out = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "<option[^>]*value=\"c(\\d+)\"[^>]*>([^<]+)</option>")
                .matcher(body);
        while (m.find()) {
            AssabileTimingSet t = new AssabileTimingSet();
            t.set = m.group(1);
            t.name = m.group(2).trim();
            t.fullSurah = t.name.contains("السورة كاملة");
            out.add(t);
        }
        if (out.isEmpty()) throw new Exception("assabile timing sets empty");
        return out;
    }

    /** Ordered Assabile timing sets for this reciter (exact name
     *  first, full-surah exact-file sets before word sets of a
     *  different recording when style matches; caller validates
     *  each against the real duration and keeps the best fit).
     *  v1.10.26: the reader sets carry no riwayah in their label
     *  and are Hafs murattal unless labelled mujawwad/muallim, so
     *  they are now REJECTED for any other chosen reading
     *  (Warsh/Qalun/Duri/tarawih/translated/...). Before, a Warsh
     *  Husary playing got Hafs Husary timings whenever the
     *  durations were within the wide scale, tracking the wrong
     *  ayah; likewise a mujawwad/tarawih reading got plain
     *  murattal timings because a plain label meant "unknown
     *  style" instead of murattal. */
    public static List<AssabileTimingSet> assabileTimingSetsFor(
            Context ctx, String reciterName, String riwayah, String style) {
        List<AssabileTimingSet> out = new ArrayList<>();
        try {
            String want = reciterNameKey(reciterName);
            String wantRiwayah = riwayahHint(riwayah, reciterName);
            if (!wantRiwayah.isEmpty() && !"حفص".equals(wantRiwayah))
                return out; // reader sets are Hafs only
            String wantStyle = styleHint(style, reciterName);
            List<AssabileTimingSet> exact = new ArrayList<>();
            java.util.Set<String> subsetKeys = new java.util.HashSet<>();
            List<AssabileTimingSet> subset = new ArrayList<>();
            for (AssabileTimingSet t : assabileTimingSets(ctx)) {
                String base = t.name.replaceAll("\\([^)]*\\)", "").trim();
                if (want.equals(reciterNameKey(base))) { exact.add(t); continue; }
                java.util.Set<String> wantT = reciterNameTokens(reciterName);
                java.util.Set<String> candT = reciterNameTokens(base);
                boolean sub = candT.size() >= 2 && wantT.containsAll(candT)
                        || wantT.size() >= 2 && candT.containsAll(wantT);
                if (sub) { subset.add(t); subsetKeys.add(reciterNameKey(base)); }
            }
            List<AssabileTimingSet> pool = !exact.isEmpty() ? exact
                    : (subsetKeys.size() == 1 ? subset : new ArrayList<AssabileTimingSet>());
            // Style must match the chosen reading exactly; a plain
            // label (or "(السورة كاملة)") is a murattal set.
            for (AssabileTimingSet t : pool) {
                String candStyle = styleHint("", t.name);
                if (candStyle.isEmpty()) candStyle = "murattal";
                if (!wantStyle.isEmpty() && !wantStyle.equals(candStyle))
                    continue;
                out.add(t);
            }
            // Exact-file (full surah) sets first within the pool:
            // their timings were made for the very file played.
            java.util.Collections.sort(out,
                    new java.util.Comparator<AssabileTimingSet>() {
                @Override public int compare(AssabileTimingSet a,
                        AssabileTimingSet b) {
                    return (b.fullSurah ? 1 : 0) - (a.fullSurah ? 1 : 0);
                }
            });
            if (out.size() > 4) out = new ArrayList<>(out.subList(0, 4));
        } catch (Throwable ignored) {}
        return out;
    }

    public static final class AssabileTimings {
        public List<Timing> wordTimings; // null when ayah-level only
        public List<Timing> ayahTimings;
        public String audioUrl;          // file the timings belong to
    }

    public static AssabileTimings assabileTimings(Context ctx,
            String set, int surah) throws Exception {
        String body = cachedGet(ctx, "assabile_timings_" + set + "_" + surah + ".json",
                "https://ar.assabile.com/read-quran/timings/" + set + "/" + surah,
                30L * 24 * 3600 * 1000);
        JSONObject root = new JSONObject(body);
        JSONObject timings = root.getJSONObject("timings");
        AssabileTimings out = new AssabileTimings();
        out.audioUrl = root.optString("url");
        out.ayahTimings = new ArrayList<>();
        List<Timing> words = new ArrayList<>();
        java.util.Iterator<String> keys = timings.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            int ayah;
            try { ayah = Integer.parseInt(k); } catch (Exception e) { continue; }
            JSONArray a = timings.optJSONArray(k);
            if (a == null || a.length() < 2) continue;
            Timing t = new Timing();
            t.ayah = ayah; t.word = 0;
            t.startMs = a.optLong(0); t.endMs = a.optLong(1);
            if (ayah >= 0) out.ayahTimings.add(t); // 0 = basmala
            JSONArray ws = a.length() > 2 ? a.optJSONArray(2) : null;
            if (ws != null) for (int i = 0; i < ws.length(); i++) {
                JSONArray w = ws.optJSONArray(i);
                if (w == null || w.length() < 3) continue;
                Timing wt = new Timing();
                wt.ayah = ayah; wt.word = w.optInt(0);
                wt.startMs = w.optLong(1); wt.endMs = w.optLong(2);
                wt.occurrence = 1;
                if (ayah > 0 && wt.word > 0 && words.size() < 20000)
                    words.add(wt);
            }
        }
        // Al-Fatiha: Assabile starts at ayah 2 (the basmala is
        // ayah 1, timed implicitly from 0).
        if (surah == 1 && !out.ayahTimings.isEmpty()) {
            boolean has1 = false;
            long firstStart = Long.MAX_VALUE;
            for (Timing t : out.ayahTimings) {
                if (t.ayah == 1) has1 = true;
                if (t.startMs < firstStart) firstStart = t.startMs;
            }
            if (!has1 && firstStart > 0 && firstStart < 20000) {
                Timing t = new Timing();
                t.ayah = 1; t.word = 0; t.startMs = 0; t.endMs = firstStart;
                out.ayahTimings.add(t);
            }
        }
        java.util.Comparator<Timing> byStart = new java.util.Comparator<Timing>() {
            @Override public int compare(Timing a, Timing b) {
                return Long.compare(a.startMs, b.startMs);
            }
        };
        java.util.Collections.sort(out.ayahTimings, byStart);
        java.util.Collections.sort(words, byStart);
        out.wordTimings = words.isEmpty() ? null : words;
        if (out.ayahTimings.isEmpty())
            throw new Exception("assabile timings empty");
        return out;
    }

    /**
     * Uthmani ayah text from Assabile itself (Ali, v1.10.24):
     * the reciter's track page for this surah carries the full
     * text as spans class="v" data-ayah="N". The track URL is
     * taken from the reciter page's data-track entries, matched
     * by the audio file's surah number. Returns ayah -> text,
     * or null when unavailable (caller falls back).
     */
    public static java.util.Map<Integer, String> assabileSurahText(
            Context ctx, Recitation r, int surah) {
        try {
            if (r == null || r.assabileSlug == null
                    || r.assabileSlug.isEmpty()) return null;
            File cache = new File(ctx.getCacheDir(),
                    "assabile_text_" + surah + ".txt");
            if (cache.exists() && System.currentTimeMillis()
                    - cache.lastModified() < 30L * 24 * 3600 * 1000
                    && cache.length() > 100) {
                java.util.Map<Integer, String> cached =
                        parseAssabileText(readFile(cache));
                if (!cached.isEmpty()) return cached;
            }
            // v1.10.26: a mushaf reading's own subpage carries its
            // track entries (the main page may not list that
            // surah for this reading at all).
            String page = httpGetHtml("https://ar.assabile.com"
                    + (r.assabileMoshaf != null && !r.assabileMoshaf.isEmpty()
                            ? r.assabileMoshaf : "/" + r.assabileSlug));
            String trackUrl = null;
            java.util.regex.Matcher tm = java.util.regex.Pattern.compile(
                    "data-track='\\{[^']*?\"src\":\"([^\"]+)\"[^']*?"
                    + "\"url\":\"([^\"]+)\"").matcher(page);
            while (tm.find()) {
                String src = tm.group(1).replace("\\/", "/");
                java.util.regex.Matcher sm = java.util.regex.Pattern
                        .compile("-(\\d{3})-[^/]+$|/(\\d{3})\\.mp3$")
                        .matcher(src);
                if (sm.find()) {
                    String g = sm.group(1) != null ? sm.group(1) : sm.group(2);
                    if (Integer.parseInt(g) == surah) {
                        trackUrl = tm.group(2).replace("\\/", "/");
                        break;
                    }
                }
            }
            if (trackUrl == null) return null;
            String html = httpGetHtml("https://ar.assabile.com" + trackUrl);
            java.util.Map<Integer, String> out = parseAssabileText(html);
            if (out.isEmpty()) return null;
            try {
                StringBuilder sb = new StringBuilder();
                for (java.util.Map.Entry<Integer, String> e
                        : new java.util.TreeMap<>(out).entrySet())
                    sb.append(e.getKey()).append('\t')
                      .append(e.getValue()).append('\n');
                FileOutputStream fos = new FileOutputStream(cache);
                fos.write(sb.toString().getBytes("UTF-8")); fos.close();
            } catch (Exception ignored) {}
            return out;
        } catch (Throwable e) {
            return null;
        }
    }

    private static java.util.Map<Integer, String> parseAssabileText(String body) {
        java.util.Map<Integer, String> out = new java.util.TreeMap<>();
        if (body == null) return out;
        // Cached TSV form.
        if (!body.contains("<span")) {
            for (String line : body.split("\n")) {
                int tab = line.indexOf('\t');
                if (tab > 0) try {
                    out.put(Integer.parseInt(line.substring(0, tab).trim()),
                            line.substring(tab + 1).trim());
                } catch (Exception ignored) {}
            }
            return out;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "<span class=\"v\"[^>]*data-ayah=\"(\\d+)\"[^>]*>(.*?)</span>",
                java.util.regex.Pattern.DOTALL).matcher(body);
        while (m.find()) {
            String text = m.group(2).replaceAll("<[^>]+>", "")
                    .replace("&amp;", "&").trim();
            if (!text.isEmpty())
                out.put(Integer.parseInt(m.group(1)), text);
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
