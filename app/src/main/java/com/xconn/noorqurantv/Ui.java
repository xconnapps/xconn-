package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class Ui {
    private Ui() {}
    public static final int BG = Color.parseColor("#050505");
    public static final int PANEL = Color.parseColor("#14120E");
    public static final int GOLD = Color.parseColor("#E8C97A");
    public static final int TEXT = Color.parseColor("#F5EFE0");
    public static final int MUTED = Color.parseColor("#C9C2B4");
    public static final int GREEN = Color.parseColor("#241C0E");

    public static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }
    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        // v1.10.4 mushaf font (Amiri): glyphs sit a little small, so
        // +12% size; its line box is ~1.76em, so 0.95 spacing keeps
        // tashkeel clear without inflating panels. Layout/colours of
        // the TV shell are otherwise untouched.
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * 1.12f);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT);
        t.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        if (!Lang.rtl(c)) t.setGravity(Gravity.LEFT);
        t.setTypeface(bold ? Fonts.bold(c) : Fonts.regular(c));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 0.95f);
        return t;
    }
    public static Button button(Context c, String s, float sp) {
        Button b = new OrnateButton(c);
        b.setText(s);
        boolean phone = DeviceMode.isPhone(c);
        // Phone: text as designed (callers already size for phone);
        // the old +1.5sp made every box look huge and wrap. TV: as-is.
        // v1.10.4 Amiri Bold mushaf font: +8% (glyphs sit small) and
        // tight 0.82 line spacing so two-line cards (title + subtitle)
        // still fit their fixed heights on TV and phone, no clipping.
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * 1.08f);
        b.setIncludeFontPadding(false);
        b.setLineSpacing(0, 0.82f);
        // Text colour is owned by OrnateButton (near-black on gold when
        // focused/pressed, light/gold otherwise) for high contrast.
        b.setTypeface(Fonts.bold(c));
        b.setFocusable(true);
        // Phone: touch must not leave the button focused (gold fill +
        // scale) after a tap; pressed state gives instant feedback.
        b.setFocusableInTouchMode(!phone);
        b.setGravity(Gravity.CENTER);
        b.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        if (phone) {
            b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
            b.setMinHeight(dp(c, 48));
            b.setMinimumHeight(dp(c, 48));
            b.setStateListAnimator(null);
        } else {
            b.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
            b.setMinHeight(dp(c, 34));
            b.setMinimumHeight(dp(c, 34));
        }
        b.setAllCaps(false);
        // Phone: no per-button shadow (247 shadows = scroll jank).
        b.setElevation(phone ? 0 : dp(c, 2));
        if (!phone) b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                // v1.10.14: focus landing (e.g. on «الرئيسية» while
                // a surah plays) must never be able to close the app.
                try {
                    float scale = focused ? 1.02f : 1.0f;
                    v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
                    v.setElevation(dp(v.getContext(), focused ? 8 : 2));
                } catch (Throwable ignored) {}
            }
        });
        return b;
    }
    /** Ali's xconn logo + نور القرآن lockup (logo_lockup.png). Width in dp. */
    public static ImageView logo(Context c, int widthDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.logo_lockup);
        iv.setContentDescription(Lang.s("شعار xconn نور القرآن"));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, widthDp), dp(c, widthDp * 7 / 15)));
        return iv;
    }
    /** Horizontal xconn + نور القرآن lockup for popups. */
    public static ImageView lockup(Context c, int widthDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.logo_lockup);
        iv.setContentDescription(Lang.s("xconn نور القرآن"));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, widthDp), dp(c, widthDp * 7 / 15)));
        return iv;
    }
    /** Gold text when unfocused, near-black on gold fill when focused. */
    public static void accent(Button b) {
        if (b instanceof OrnateButton) ((OrnateButton) b).setAccentText(true);
    }
    public static Button navButton(Context c, String s) {
        Button b = button(c, s, 12);
        if (DeviceMode.isPhone(c)) b.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        else {
            // v1.10.6: TV nav tabs are clear ornate boxes (see
            // OrnateButton.drawNavPlaque), tall enough to read as
            // boxes like the cards, text fully inside the frame.
            if (b instanceof OrnateButton) ((OrnateButton) b).setNavPlaque(true);
            // v1.10.9: guaranteed visible box + bright-gold focus via
            // selector background; no elevation animator on tabs.
            b.setBackgroundResource(R.drawable.nav_bg);
            b.setStateListAnimator(null);
            b.setElevation(0);
            b.setPadding(dp(c, 3), dp(c, 4), dp(c, 3), dp(c, 4));
            b.setMinHeight(dp(c, 44));
            b.setMinimumHeight(dp(c, 44));
        }
        b.setSingleLine(true);
        return b;
    }
    /** Small square xconn mark for popup strips / player bar. Size in dp. */
    public static ImageView logoMark(Context c, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.logo_mark);
        iv.setContentDescription(Lang.s("شعار xconn"));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }
    public static LinearLayout panel(Context c, boolean hero) {
        // PanelLayout can wear the shape-2 ayah/dua frame when asked
        // (setOrnamentStyle); plain panels draw exactly as before.
        OrnamentFrames.PanelLayout l = new OrnamentFrames.PanelLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        l.setBackgroundResource(hero ? R.drawable.hero_bg : R.drawable.panel_bg);
        if (DeviceMode.isPhone(c)) {
            l.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
            l.setElevation(0);
        } else {
            l.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
            l.setElevation(dp(c, hero ? 8 : 4));
        }
        return l;
    }
    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        return l;
    }
    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        return l;
    }
    public static LinearLayout.LayoutParams lp(int w, int h, int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(margin, margin, margin, margin);
        return p;
    }
    public static LinearLayout.LayoutParams weightLp(float weight, int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight);
        p.setMargins(margin, margin, margin, margin);
        return p;
    }
}
