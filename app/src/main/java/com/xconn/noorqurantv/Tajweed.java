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
 * guessing at the Uthmani text. Colours are bright on the black
 * background and distinct from the gold word-highlight
 * background, which stays clearly visible over them.
 */
public final class Tajweed {
    private Tajweed() {}

    /** Colour per Quran.com tajweed class; 0 = default text colour. */
    public static int colorFor(String cls) {
        if (cls == null) return 0;
        switch (cls) {
            case "ghunnah": return Color.parseColor("#FF8A65");       // orange
            case "ikhafa":
            case "ikhafa_shafawi": return Color.parseColor("#BA68C8"); // purple
            case "iqlab": return Color.parseColor("#4FC3F7");          // sky
            case "idgham_ghunnah":
            case "idgham_shafawi":
            case "idgham_mutajanisayn": return Color.parseColor("#81C784"); // green
            case "idgham_wo_ghunnah": return Color.parseColor("#AED581");   // light green
            case "qalaqah": return Color.parseColor("#FF5252");        // red
            case "madda_normal": return Color.parseColor("#64B5F6");   // blue
            case "madda_permissible": return Color.parseColor("#7986CB"); // indigo
            case "madda_obligatory": return Color.parseColor("#9575CD");  // violet
            case "madda_necessary": return Color.parseColor("#F06292");   // pink
            case "ham_wasl":
            case "laam_shamsiyah":
            case "slnt": return Color.parseColor("#9E9E9E");           // grey (silent)
            default: return 0;
        }
    }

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
                    if (color != 0 && sb.length() > start)
                        sb.setSpan(new ForegroundColorSpan(color),
                                start, sb.length(),
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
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

    /** Plain text of markup (tags stripped, ayah-end dropped). */
    public static String plain(String markup) {
        if (markup == null) return "";
        SpannableStringBuilder sb = new SpannableStringBuilder();
        append(sb, markup);
        return sb.toString();
    }
}
