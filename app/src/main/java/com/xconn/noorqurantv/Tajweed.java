package com.xconn.noorqurantv;

import android.graphics.Color;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;

/**
 * Tajweed colouring (Ali, v1.10.27): the Qur'an text is coloured
 * by tajweed rule from Quran.com's uthmani_tajweed markup
 * (<tajweed class=...> / <rule class=...> tags around the exact
 * letters), a trusted published source — no home-grown rules
 * guessing at the Uthmani text.
 *
 * v1.10.35 (Ali: why does it add an alif and change the Qur'an
 * text? what did you rely on?): Quran.com's uthmani_tajweed
 * TEXT itself differs in spelling from its uthmani text in
 * 4210 of 6236 ayahs (checked over the bundled assets) — e.g.
 * silent waw/alif written out (كَفَرُوا۟ -> كَفَرُواْ), dagger
 * alif written as a full letter (صِرَٰطَ -> صِرَٲطَ),
 * ٱلْـَٔاخِرَةِ -> ٱلْأَخِرَةِ. Displaying that text changed
 * the Qur'an's spelling. So the displayed text is now ALWAYS
 * the King Fahd Complex (Madinah) Hafs v3.0 text and font —
 * the Saudi specialist centre Ali asked for, from its official
 * developer platform — letter for letter, and the tajweed
 * markup only supplies colour spans mapped onto it. The
 * Complex's platform offers no machine-readable tajweed
 * colour data (its tajweed item is a Word book), so the colour
 * marks alone remain Quran.com's, never its spelling.
 * ({@link #appendPlain}).
 *
 * v1.10.36 (Ali: adopt this site for tajweed and put the
 * colour guide under the ayah box, taken from the site):
 * the rule categories, their grouping and the guide below
 * follow SurahQuran's coloured tajweed mushaf
 * (https://surahquran.com/mushaf-tajweed-index.html) as it
 * displays them — 16 rules, hamzat wasl with the silent
 * letter in one colour and idgham with/without ghunnah in
 * one colour, madd 'arid its own rule. The site publishes
 * no machine-readable colour-span dataset or licence for
 * one, so the letter positions still come from Quran.com's
 * markup mapped onto the Complex text; only the palette
 * grouping and guide are the site's, brightened for the
 * black background and kept distinct from the gold word
 * highlight, which stays clearly visible over them.
 *
 * v1.10.42 (Ali: take the surahs' ayat with tajweed colours
 * from surahquran.com): re-examined its surah pages — each
 * shows one mushaf page's ayat with rule letters coloured
 * plus a per-ayah explanation, but the site publishes no
 * downloadable/machine-readable colour-span dataset and no
 * licence for one, its spelling differs in places from the
 * Complex text, and taking every span would mean bulk-
 * scraping all 604 mushaf pages. So colours, grouping,
 * guide, examples and meanings are SurahQuran's (named and
 * linked in Sources), letter positions remain Quran.com's
 * markup mapped onto the Complex text, letter for letter.
 *
 * v1.10.38 (Ali: make the colours for the letters, not
 * whole words): the source markup wraps two or three
 * letters for several rules (the noon AND the letter after
 * it for ikhafa/idgham/iqlab, the tanwin carrier and the
 * next word's first letter, ...), so whole words looked
 * coloured. Every colour span is now trimmed to the one
 * letter the rule belongs to — the noon/mim/tanwin for
 * ikhafa, idgham and iqlab, the madd letter for madd, the
 * qalqalah/ghunnah/hamzat-wasl/shamsi/silent letter itself
 * — with its own marks, and nothing else in the word is
 * coloured. See {@link #letterSpan}.
 */
public final class Tajweed {
    private Tajweed() {}

    /** Colour per tajweed class, grouped as SurahQuran's
     *  coloured tajweed mushaf displays its guide (v1.10.36);
     *  0 = default text colour. */
    public static int colorFor(String cls) {
        if (cls == null) return 0;
        switch (cls) {
            case "ham_wasl":
            case "slnt": return Color.parseColor("#CFD8DC");          // silent grey
            case "laam_shamsiyah": return Color.parseColor("#B0BEC5"); // darker grey
            case "madda_normal": return Color.parseColor("#90CAF9");   // light blue
            case "madda_arid": return Color.parseColor("#64B5F6");     // blue
            case "madda_permissible": return Color.parseColor("#9FA8DA"); // indigo
            case "madda_obligatory": return Color.parseColor("#B39DDB");  // violet
            case "madda_necessary": return Color.parseColor("#F06292");   // pink
            case "ghunnah": return Color.parseColor("#FFAB40");       // orange
            case "idgham_ghunnah":
            case "idgham_wo_ghunnah":
            case "idgham_mutajanisayn":
            case "idgham_mutaqaribayn": return Color.parseColor("#69F0AE"); // green
            case "idgham_shafawi": return Color.parseColor("#4DD0E1"); // teal
            case "ikhafa": return Color.parseColor("#EA80FC");         // purple
            case "ikhafa_shafawi": return Color.parseColor("#F48FB1"); // light purple
            case "iqlab": return Color.parseColor("#26C6DA");          // cyan
            case "qalaqah": return Color.parseColor("#FF5252");        // red
            default: return 0;
        }
    }

    /** SurahQuran's colour guide as displayed on its tajweed
     *  mushaf index (v1.10.36): class, Arabic rule name (kept
     *  Arabic in every UI language, Ali's instruction), and a
     *  short Arabic explanation of what the colour means,
     *  following the site's own guide. */
    // v1.10.39 (Ali: a detailed tajweed explanation in
    // Settings beside the on/off option — every colour,
    // its rule and what it does, taken from SurahQuran):
    // class, Arabic rule name, short meaning, the site's
    // own example, and a detailed explanation of when the
    // rule occurs and how it is pronounced.
    public static final String[][] LEGEND = {
        {"ham_wasl", "همزة وصل", "تُكتب ولا تُنطق عند وصل الكلام بما قبلها", "بِسْمِ ٱللَّهِ",
         "همزة تُثبت عند البدء بالكلمة وتسقط عند وصلها بما قبلها، فلا تُنطق في الوصل ويُنتقل من الحرف الذي قبلها إلى الحرف الذي بعدها مباشرة."},
        {"laam_shamsiyah", "لام شمسية", "لام «ال» لا تُنطق وتُدغم في الحرف الشمسي بعدها", "ٱلرَّحْمَٰنِ",
         "لام «ال» التعريف إذا جاء بعدها حرف شمسي لا تُنطق، ويُدغم صوتها فيه فيُنطق الحرف الشمسي مشدّدًا، كما في «الرحمن» تُقرأ اللام ساكنة في الرسم ويُشدّد الراء."},
        {"slnt", "حرف لا يُنطق", "يُكتب في رسم المصحف ولا يُقرأ", "كَفَرُواْ",
         "حرف مرسوم في المصحف لثبوته في الرسم العثماني، يمرّ عليه البصر ولا يخرج صوته في القراءة وصلًا ولا وقفًا، مثل الألف بعد واو الجماعة."},
        {"madda_normal", "مدّ طبيعي", "يُمدّ بمقدار حركتين", "مَٰلِكِ",
         "حرف مدّ (ألف أو واو أو ياء) لا يأتي بعده همزة ولا سكون، يُطال صوته بمقدار حركتين فقط، وهو أصل المدود الذي تُقاس عليه بقية المدود."},
        {"madda_arid", "مدّ عارض للسكون", "عند الوقف يجوز مدّه حركتين أو أربعًا أو ستًّا", "نَسْتَعِينُ",
         "حرف مدّ قبل الحرف الأخير من الكلمة إذا سكنّاه للوقف؛ في الوصل يُقرأ مدًّا طبيعيًّا حركتين، وعند الوقف عليه يجوز مدّه حركتين أو أربعًا أو ستًّا."},
        {"madda_permissible", "مدّ جائز منفصل", "حرف مدّ في آخر كلمة وهمزة في أول التالية، يُمدّ أربع أو خمس حركات", "بِمَآ أُنزِلَ",
         "حرف مدّ في نهاية كلمة وهمزة في أول الكلمة التي بعدها، سُمّي منفصلًا لانفصال المدّ عن الهمزة في كلمتين، ويُمدّ أربع أو خمس حركات."},
        {"madda_obligatory", "مدّ واجب متصل", "حرف مدّ بعده همزة في الكلمة نفسها، يُمدّ أربع أو خمس حركات", "سَوَآءٌ",
         "حرف مدّ تأتي بعده همزة في الكلمة نفسها، سُمّي متصلًا لاتصال المدّ بالهمزة في كلمة واحدة، ويجب مدّه أربع أو خمس حركات ولا يجوز قصره."},
        {"madda_necessary", "مدّ لازم", "يُمدّ ست حركات لزومًا", "وَلَا ٱلضَّآلِّينَ",
         "حرف مدّ يأتي بعده حرف ساكن سكونًا لازمًا وصلًا ووقفًا أو حرف مشدّد، يُمدّ ست حركات لزومًا عند جميع القرّاء، وهو أطول المدود."},
        {"ghunnah", "غنّة", "صوت من الخيشوم بمقدار حركتين في النون والميم المشدّدتين", "إِنَّ",
         "صوت رخيم يخرج من الخيشوم (الأنف) بمقدار حركتين، يصاحب النون والميم المشدّدتين، ولا عمل للسان فيه؛ يُسمع كطنين خفيف قبل إكمال الحرف."},
        {"idgham_ghunnah", "إدغام بغنّة", "النون الساكنة أو التنوين قبل حروف «ينمو» تُدغم فيها مع غنّة", "مَن يَقُولُ",
         "إذا جاءت النون الساكنة أو التنوين قبل أحد حروف «ينمو» (الياء والنون والميم والواو) ذاب صوت النون في الحرف الذي بعدها، فيُنطقان حرفًا واحدًا مشدّدًا مع غنّة بمقدار حركتين."},
        {"idgham_wo_ghunnah", "إدغام بلا غنّة", "النون الساكنة أو التنوين قبل اللام أو الراء تُدغم كاملة بلا غنّة", "مِن رَّبِّهِمْ",
         "إذا جاءت النون الساكنة أو التنوين قبل اللام أو الراء أُدغمت فيهما إدغامًا كاملًا، فيُنطق اللام أو الراء مشدّدًا وحده دون غنّة ودون بقاء أثر لصوت النون."},
        {"idgham_shafawi", "إدغام شفوي", "الميم الساكنة قبل ميم مثلها تُدغم فيها مع غنّة", "قُلُوبِهِم مَّرَضٌ",
         "إذا جاءت الميم الساكنة قبل ميم متحركة مثلها أُدغمت فيها، فتصيران ميمًا واحدة مشدّدة مع غنّة حركتين، وسُمّي شفويًّا لخروج الميم من الشفتين."},
        {"ikhafa", "إخفاء حقيقي", "النون الساكنة أو التنوين قبل أحد خمسة عشر حرفًا، بين الإظهار والإدغام مع غنّة", "مِن شَرِّ",
         "إذا جاءت النون الساكنة أو التنوين قبل أحد خمسة عشر حرفًا (التاء والثاء والجيم والدال والذال والزاي والسين والشين والصاد والضاد والطاء والظاء والفاء والقاف والكاف) لم تُظهر النون كاملة ولم تُدغم كاملة، بل تُخفى عند الحرف الذي بعدها مع غنّة حركتين وتهيئة الفم لمخرج ذلك الحرف."},
        {"ikhafa_shafawi", "إخفاء شفوي", "الميم الساكنة قبل الباء تُخفى مع غنّة", "هُم بِمُؤْمِنِينَ",
         "إذا جاءت الميم الساكنة قبل الباء أُخفيت عندها بإطباق الشفتين إطباقًا خفيفًا دون كزّ، مع غنّة بمقدار حركتين، ثم يُنطق الباء."},
        {"iqlab", "إقلاب", "النون الساكنة أو التنوين قبل الباء تُقلب ميمًا مخفاة مع غنّة", "مِنۢ بَعْدِ",
         "إذا جاءت النون الساكنة أو التنوين قبل الباء قُلبت النون ميمًا مخفاة عند الباء، مع غنّة بمقدار حركتين وإطباق الشفتين، فتُقرأ «من بعد» بميم مخفاة لا بنون ظاهرة."},
        {"qalaqah", "قلقلة", "اضطراب في صوت الحرف الساكن من حروف «قطب جد»", "أَحَدٌ",
         "إذا سكن أحد حروف «قطب جد» (القاف والطاء والباء والجيم والدال) اضطرب صوته وانفكّ مخرجه بنبرة مسموعة؛ تكون صغرى في وسط الكلام، وكبرى أبين عند الوقف على الحرف."},
    };

    /**
     * Append markup text to the builder, colouring tagged spans.
     * Plain text (no tags) is appended as-is, so callers can pass
     * either form. The ayah-end span is dropped (callers draw
     * their own gold ayah marker).
     */
    public static void append(SpannableStringBuilder sb, String markup) {
        if (markup == null) return;
        try {
            int i = 0, n = markup.length();
            while (i < n) {
                int lt = markup.indexOf('<', i);
                if (lt < 0) { sb.append(markup.substring(i)); break; }
                if (lt > i) sb.append(markup.substring(i, lt));
                int gt = markup.indexOf('>', lt);
                if (gt < 0) { sb.append(markup.substring(lt)); break; }
                String tag = markup.substring(lt + 1, gt).trim();
                boolean closing = tag.startsWith("/");
                String cls = "";
                int ci = tag.indexOf("class=");
                if (ci >= 0) {
                    cls = tag.substring(ci + 6).trim()
                            .replaceAll("[\"'\\s].*$", "");
                }
                if (closing || cls.isEmpty()) { i = gt + 1; continue; }
                // Find the matching close tag.
                String name = tag.split("\\s+")[0];
                String close = "</" + name + ">";
                int end = markup.indexOf(close, gt);
                if (end < 0) { i = gt + 1; continue; }
                String inner = markup.substring(gt + 1, end);
                if (!"end".equals(cls)) {
                    int start = sb.length();
                    append(sb, inner); // nested tags, if any
                    int color = colorFor(cls);
                    if (color != 0 && sb.length() > start) {
                        int[] ls = letterSpan(sb, start, sb.length(), cls);
                        ls = clusterSpan(sb, ls[0], ls[1]);
                        sb.setSpan(new ForegroundColorSpan(color),
                                ls[0], ls[1],
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
                i = end + close.length();
            }
        } catch (Throwable t) {
            // Never break the ayah display over colouring: fall
            // back to the plain text with tags stripped.
            try {
                sb.append(markup.replaceAll("<[^>]+>", ""));
            } catch (Throwable ignored) {}
        }
    }



    /** v1.10.41 (Ali's close photo, Baqarah 17: the alif and
     *  its madda overlap, marks distorted, colours partial):
     *  a colour-span boundary inside a grapheme cluster —
     *  between a letter and its combining mark, e.g. the
     *  alif of \u0623\u0636\u064e\u0627\u0653\u0621\u064e\u062a\u0652 where the source
     *  segment ends before the madda sign — makes Android
     *  shape the two halves separately, so the mark lands
     *  on the letter and only part of it is coloured. Every
     *  colour span is therefore widened to the whole
     *  cluster: following combining marks are included, and
     *  a span starting on a mark (tanwin) takes its carrier
     *  letter too. Still one letter, never the whole word,
     *  and the text itself is never touched. */
    static int[] clusterSpan(CharSequence text, int start, int end) {
        int n = text.length();
        start = Math.max(0, Math.min(start, n));
        end = Math.max(start, Math.min(end, n));
        while (start > 0 && isMark(text.charAt(start))
                && text.charAt(start - 1) != ' ')
            start--;
        while (end < n && isMark(text.charAt(end)))
            end++;
        return new int[]{start, end};
    }

    /** One markup segment: text + tajweed class ("" = uncoloured). */
    private static void parseSegments(String markup, String cls,
                                      java.util.List<String[]> out) {
        int i = 0, n = markup.length();
        while (i < n) {
            int lt = markup.indexOf('<', i);
            if (lt < 0) { out.add(new String[]{markup.substring(i), cls}); break; }
            if (lt > i) out.add(new String[]{markup.substring(i, lt), cls});
            int gt = markup.indexOf('>', lt);
            if (gt < 0) { out.add(new String[]{markup.substring(lt), cls}); break; }
            String tag = markup.substring(lt + 1, gt).trim();
            boolean closing = tag.startsWith("/");
            String c = "";
            int ci = tag.indexOf("class=");
            if (ci >= 0) c = tag.substring(ci + 6).trim()
                    .replaceAll("[\"'\\s].*$", "");
            if (closing || c.isEmpty()) { i = gt + 1; continue; }
            String name = tag.split("\\s+")[0];
            String close = "</" + name + ">";
            int end = markup.indexOf(close, gt);
            if (end < 0) { i = gt + 1; continue; }
            if (!"end".equals(c))
                parseSegments(markup.substring(gt + 1, end), c, out);
            i = end + close.length();
        }
    }

    /** Characters the tajweed source writes differently for the
     *  same letter/mark in the Uthmani text (alignment only —
     *  the displayed character is always the Uthmani one). */
    private static boolean equivalent(char a, char b) {
        if (a == b) return true;
        String groups = "\u0670\u0672|\u06df\u0652\u06e1|\u0649\u066e"
                + "|\u064b\u064c\u064d\u064e\u064f\u0650\u08f0\u08f1\u08f2"
                + "|\u0623\u0625\u0671\u0627\u0640\u0654";
        for (String g : groups.split("\\|"))
            if (g.indexOf(a) >= 0 && g.indexOf(b) >= 0) return true;
        return false;
    }

    /** Map every character of the markup's plain text to the
     *  index of the same character in the displayed text (-1
     *  when the markup has an extra character the displayed
     *  text does not). Greedy local alignment with a short
     *  resync lookahead: the two texts differ only in isolated
     *  spelling marks (verified over all 6236 bundled ayahs;
     *  55 of 59844 colour segments land on a character the
     *  King Fahd text writes combined, and those colour the
     *  neighbouring character instead — see appendPlain),
     *  never in word order. */
    public static int[] mapMarkupToPlain(String plain, String markupPlain) {
        int n = markupPlain.length(), m = plain.length();
        int[] map = new int[n];
        java.util.Arrays.fill(map, -1);
        int i = 0, j = 0;
        while (i < n && j < m) {
            char a = markupPlain.charAt(i), b = plain.charAt(j);
            if (a == '\u200c') { i++; continue; }
            if (equivalent(a, b)) { map[i] = j; i++; j++; continue; }
            int skipM = 0, skipP = 0;
            for (int skip = 1; skip <= 4 && skipM == 0 && skipP == 0; skip++) {
                if (run(markupPlain, plain, i + skip, j) >= 2) skipM = skip;
                else if (run(markupPlain, plain, i, j + skip) >= 2) skipP = skip;
            }
            if (skipM > 0) i += skipM;
            else if (skipP > 0) j += skipP;
            else { map[i] = j; i++; j++; }
        }
        return map;
    }

    private static int run(String mp, String plain, int i, int j) {
        int c = 0;
        while (c < 3 && i + c < mp.length() && j + c < plain.length()
                && equivalent(mp.charAt(i + c), plain.charAt(j + c))) c++;
        return c;
    }

    /** Append the Uthmani text EXACTLY as given — no letter
     *  added, removed or changed — with tajweed colours from
     *  the markup mapped onto it. This is the only way Qur'an
     *  text is displayed with colours (v1.10.35). */
    public static void appendPlain(SpannableStringBuilder sb,
                                   String plainText, String markup) {
        appendPlain(sb, plainText, markup, true);
    }

    /** @param ayahEnd true when plainText ends the ayah (the
     *  whole ayah, or its last word): a natural madd followed
     *  by exactly one final letter is then madd 'arid
     *  li-s-sukun on stopping, its own rule in SurahQuran's
     *  guide (v1.10.36), coloured as such. */
    public static void appendPlain(SpannableStringBuilder sb,
                                   String plainText, String markup,
                                   boolean ayahEnd) {
        if (plainText == null) return;
        int base = sb.length();
        sb.append(plainText);
        if (markup == null || markup.isEmpty()) return;
        try {
            java.util.List<String[]> segments = new java.util.ArrayList<>();
            parseSegments(markup, "", segments);
            StringBuilder mp = new StringBuilder();
            for (String[] seg : segments) mp.append(seg[0]);
            int[] map = mapMarkupToPlain(plainText, mp.toString());
            int pos = 0;
            for (String[] seg : segments) {
                int len = seg[0].length();
                if (len > 0) {
                    int start = -1, end = -1;
                    for (int k = pos; k < pos + len && k < map.length; k++) {
                        if (map[k] >= 0) {
                            if (start < 0) start = map[k];
                            end = map[k] + 1;
                        }
                    }
                    if (start < 0) {
                        // The King Fahd text writes this segment
                        // combined into a neighbouring character:
                        // colour that character instead of losing
                        // the rule (55 of 59844 segments).
                        for (int k = pos - 1; k >= 0 && start < 0; k--)
                            if (map[k] >= 0) { start = map[k]; end = start + 1; }
                        for (int k = pos + len; k < map.length && start < 0; k++)
                            if (map[k] >= 0) { start = map[k]; end = start + 1; }
                    }
                    String cls = seg[1];
                    if (ayahEnd && "madda_normal".equals(cls)
                            && end > start
                            && baseLettersAfter(plainText, end) == 1)
                        cls = "madda_arid";
                    int color = colorFor(cls);
                    if (color != 0 && start >= 0 && end > start) {
                        // v1.10.38 (Ali): colours for the letters,
                        // not whole words — trim the source
                        // segment (often noon + next letter, or
                        // tanwin + next word) to the one letter
                        // the rule belongs to, with its marks.
                        int[] ls = letterSpan(plainText, start, end, cls);
                        ls = clusterSpan(plainText, ls[0], ls[1]);
                        sb.setSpan(new ForegroundColorSpan(color),
                                base + ls[0], base + ls[1],
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
                pos += len;
            }
        } catch (Throwable ignored) {
            // Colouring must never break or alter the text: the
            // exact Uthmani text is already appended above.
        }
    }

    private static boolean isMark(char c) {
        int t = Character.getType(c);
        return t == Character.NON_SPACING_MARK
                || t == Character.COMBINING_SPACING_MARK
                || (c >= '\u064b' && c <= '\u065f')
                || (c >= '\u06d6' && c <= '\u06ed')
                || (c >= '\u08d3' && c <= '\u08ff');
    }

    private static boolean isRuleLetter(char c) {
        if (c == '\u0670' || c == '\u06e5' || c == '\u06e6')
            return true; // dagger alif / small waw / small ya: the madd letter
        if (c >= '\u0621' && c <= '\u064a' && c != '\u0640') return true;
        return c >= '\u066e' && c <= '\u06d3' && !isMark(c);
    }

    /**
     * Trim a colour segment to the ONE letter the rule
     * belongs to, with its own marks (v1.10.38, Ali: colours
     * for the letters, not whole words). The source wraps
     * e.g. ikhafa as noon+next letter and idgham as
     * tanwin-carrier + next word's first letter; only the
     * noon/mim/tanwin (ikhafa/idgham/iqlab), the madd letter
     * (madd: the segment's vowel mark belongs to the letter
     * before it and is skipped), or the single
     * qalqalah/ghunnah/hamzat-wasl/shamsi/silent letter is
     * coloured. A segment that is only a tanwin/shadda mark
     * colours that mark alone.
     */
    static int[] letterSpan(CharSequence text, int start, int end,
                            String cls) {
        if (start < 0) start = 0;
        if (end > text.length()) end = text.length();
        if (end <= start) return new int[]{start, end};
        boolean noonRule = cls != null && (cls.startsWith("idgham")
                || cls.startsWith("ikhafa") || "iqlab".equals(cls));
        int i = start;
        while (i < end) {
            char c = text.charAt(i);
            if (c == ' ' || c == '\u200c' || c == '\u0640'
                    || (c >= '\u06d6' && c <= '\u06dc')
                    || c == '\u06de' || c == '\u06e9') { i++; continue; }
            break;
        }
        if (i >= end) return new int[]{start, end};
        char first = text.charAt(i);
        if (isMark(first) && !isRuleLetter(first)) {
            if (noonRule && ((first >= '\u064b' && first <= '\u064d')
                    || first == '\u0651')) {
                int j = i + 1;
                while (j < end && isMark(text.charAt(j))) j++;
                return new int[]{i, j}; // the tanwin alone
            }
            // Vowel mark of the previous letter (madd segments
            // like َا / ِي): skip to the rule letter itself.
            while (i < end && isMark(text.charAt(i))
                    && !isRuleLetter(text.charAt(i))) i++;
            if (i >= end) return new int[]{start, end};
        }
        if (!isRuleLetter(text.charAt(i))) {
            // No letter in the segment: colour its marks only.
            int j = i;
            while (j < end && text.charAt(j) != ' ') j++;
            return new int[]{i, Math.max(i + 1, j)};
        }
        int j = i + 1;
        while (j < end && isMark(text.charAt(j))) j++;
        return new int[]{i, j};
    }

    /** Arabic base letters after index (diacritics, tatweel
     *  and markers ignored) — 1 means the madd before them is
     *  'arid on stopping at the ayah end. */
    private static int baseLettersAfter(String text, int from) {
        int count = 0;
        for (int i = Math.max(0, from); i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u0621' && c <= '\u064a' && c != '\u0640')
                    || (c >= '\u066e' && c <= '\u06d3'
                        && Character.getType(c)
                            != Character.NON_SPACING_MARK))
                count++;
        }
        return count;
    }

    /** Plain text of markup (tags stripped, ayah-end dropped). */
    public static String plain(String markup) {
        if (markup == null) return "";
        SpannableStringBuilder sb = new SpannableStringBuilder();
        append(sb, markup);
        return sb.toString();
    }
}
