package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;

/**
 * Bundled mushaf-style fonts (v1.10.4, Ali's request: the whole app in
 * Qur'an script). Amiri Quran (Uthmani Qur'an text face) for ayahs,
 * adhkar and duas; Amiri Regular/Bold (same naskh family) for titles
 * and UI text, because Amiri Quran's very tall line metrics
 * (ascent 1.82em) would clip fixed-height TV/phone cards, while Amiri
 * keeps the same mushaf spirit with safe metrics and a real bold.
 * All three are SIL OFL 1.1 — see docs/Amiri-OFL.txt and
 * docs/THIRD-PARTY-NOTICES.md. Latin/digits are covered by the fonts;
 * anything missing falls back to the system font automatically.
 */
public final class Fonts {
    private Fonts() {}

    private static Typeface regular, bold, quran, quranBold;

    private static Typeface load(Context c, String asset) {
        try {
            return Typeface.createFromAsset(c.getAssets(), asset);
        } catch (Exception e) {
            return null; // fall back to system font, never crash on a font
        }
    }

    public static synchronized Typeface regular(Context c) {
        if (regular == null) regular = load(c, "fonts/Amiri-Regular.ttf");
        return regular != null ? regular : Typeface.DEFAULT;
    }

    public static synchronized Typeface bold(Context c) {
        if (bold == null) bold = load(c, "fonts/Amiri-Bold.ttf");
        return bold != null ? bold : Typeface.DEFAULT_BOLD;
    }

    public static synchronized Typeface quran(Context c) {
        // v1.10.35: Qur'an TEXT is the King Fahd Complex
        // (KFGQPC) Hafs v3.0 release, letter for letter.
        // v1.10.41 (Ali's close photos, Baqarah 4 and 17:
        // the alif and its madda overlap and marks look
        // distorted on his receiver): the Complex font's
        // mark positioning renders badly in the receiver's
        // older text engine, so ayat are drawn with Amiri
        // Quran — a mushaf face whose madda and tashkeel
        // stay clear and separate on real receivers. The
        // text itself is unchanged, still the Complex's.
        if (quran == null) quran = load(c, "fonts/AmiriQuran-Regular.ttf");
        if (quran == null) quran = load(c, "fonts/KFGQPC-Hafs-v30.ttf");
        return quran != null ? quran : regular(c);
    }

    /** Amiri Quran has no bold cut; synthesise it for the ticker. */
    public static synchronized Typeface quranBold(Context c) {
        if (quranBold == null) quranBold = Typeface.create(quran(c), Typeface.BOLD);
        return quranBold;
    }

    /**
     * Mark a TextView as Qur'an/adhkar text: Amiri Quran, slightly
     * larger (its glyphs sit small) with line spacing wide enough for
     * full tashkeel. Call after Ui.text (which already scaled size).
     */
    public static void applyQuran(TextView t) {
        if (t == null) return;
        t.setTypeface(quran(t.getContext()));
        t.setIncludeFontPadding(false);
        // KFGQPC Hafs line box is ~1.76em (ascent 2400, descent
        // -1200 of 2048 upem); 0.95 keeps diacritics clear
        // without huge gaps.
        t.setLineSpacing(0, 0.95f);
    }
}
