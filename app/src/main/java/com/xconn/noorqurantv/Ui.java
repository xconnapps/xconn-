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
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT);
        t.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        if (!Lang.rtl(c)) t.setGravity(Gravity.LEFT);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }
    public static Button button(Context c, String s, float sp) {
        Button b = new OrnateButton(c);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        // Text colour is owned by OrnateButton (near-black on gold when
        // focused/pressed, light/gold otherwise) for high contrast.
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setGravity(Gravity.CENTER);
        b.setLayoutDirection(Lang.rtl(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        b.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
        b.setMinHeight(dp(c, 34));
        b.setMinimumHeight(dp(c, 34));
        b.setAllCaps(false);
        b.setElevation(dp(c, 2));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                float scale = focused ? 1.02f : 1.0f;
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
                v.setElevation(dp(v.getContext(), focused ? 8 : 2));
            }
        });
        return b;
    }
    /** Ali's xconn logo + نور القرآن lockup (logo_lockup.png). Width in dp. */
    public static ImageView logo(Context c, int widthDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.logo_lockup);
        iv.setContentDescription("شعار xconn نور القرآن");
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, widthDp), dp(c, widthDp * 7 / 15)));
        return iv;
    }
    /** Horizontal xconn + نور القرآن lockup for popups. */
    public static ImageView lockup(Context c, int widthDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.logo_lockup);
        iv.setContentDescription("xconn نور القرآن");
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
        b.setPadding(dp(c, 4), dp(c, 3), dp(c, 4), dp(c, 3));
        b.setSingleLine(true);
        return b;
    }
    /** Small square xconn mark for popup strips / player bar. Size in dp. */
    public static ImageView logoMark(Context c, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.logo_mark);
        iv.setContentDescription("شعار xconn");
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }
    public static LinearLayout panel(Context c, boolean hero) {
        LinearLayout l = column(c);
        l.setBackgroundResource(hero ? R.drawable.hero_bg : R.drawable.panel_bg);
        l.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        l.setElevation(dp(c, hero ? 8 : 4));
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
