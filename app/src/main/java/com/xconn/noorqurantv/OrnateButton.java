package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.widget.Button;

/**
 * Compact button shaped like an Islamic engraved plaque: pointed (arch) ends,
 * an inner gold line and small eight-point stars near each end.
 * Focused state fills with gold so D-pad focus is unmistakable on TV.
 */
public class OrnateButton extends Button {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    // v1.10.3 high-contrast focus: gold fill + near-black bold text.
    // The button owns its text colour so a later setTextColor() accent
    // (e.g. gold Ramadan/prayer cards) can never leave light text on gold.
    private boolean accentText = false;
    public void setAccentText(boolean accent) { accentText = accent; applyTextColor(); }
    private void applyTextColor() {
        boolean hot = isFocused() || isPressed();
        super.setTextColor(hot ? 0xFF0A0700 : (accentText ? Ui.GOLD : Ui.TEXT));
    }
    @Override protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        applyTextColor(); invalidate();
    }

    public OrnateButton(Context c) {
        super(c);
        setBackgroundColor(0x00000000);
        fill.setStyle(Paint.Style.FILL);
        applyTextColor();
        stroke.setStyle(Paint.Style.STROKE);
        inner.setStyle(Paint.Style.STROKE);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private void plaquePath(float inset, float top, float w, float h) {
        float point = Math.min(dp(20), h * 0.42f);
        path.reset();
        path.moveTo(inset + point, top);
        path.lineTo(w - inset - point, top);
        path.lineTo(w - inset, top + h / 2f);
        path.lineTo(w - inset - point, top + h);
        path.lineTo(inset + point, top + h);
        path.lineTo(inset, top + h / 2f);
        path.close();
    }

    private void star(Canvas canvas, float cx, float cy, float r, Paint p) {
        for (int sq = 0; sq < 2; sq++) {
            Path s = new Path();
            float base = sq * 45f;
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(base + i * 90f);
                float x = cx + (float) (r * Math.cos(a));
                float y = cy + (float) (r * Math.sin(a));
                if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
            }
            s.close();
            canvas.drawPath(s, p);
        }
        canvas.drawCircle(cx, cy, r * 0.35f, p);
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w > 0 && h > 0) {
            boolean focused = isFocused();
            boolean pressed = isPressed();
            float m = dp(2);
            if (focused) { // outer glow so focus is unmistakable on TV
                plaquePath(dp(0.5f), dp(0.5f), w - dp(1), h - dp(1));
                stroke.setStrokeWidth(dp(4f));
                stroke.setColor(Color.parseColor("#FFC400"));
                stroke.setAlpha(120);
                canvas.drawPath(path, stroke);
                stroke.setAlpha(255);
            }
            plaquePath(m, m, w - 2 * m, h - 2 * m);
            if (focused) {
                fill.setShader(new LinearGradient(0, 0, 0, h,
                        Color.parseColor("#FFE27A"), Color.parseColor("#F5B301"), Shader.TileMode.CLAMP));
            } else if (pressed) {
                fill.setShader(new LinearGradient(0, 0, 0, h,
                        Color.parseColor("#FFD54A"), Color.parseColor("#E8A90C"), Shader.TileMode.CLAMP));
            } else {
                fill.setShader(new LinearGradient(0, 0, 0, h,
                        Color.parseColor("#262017"), Color.parseColor("#14110B"), Shader.TileMode.CLAMP));
            }
            canvas.drawPath(path, fill);
            stroke.setStrokeWidth(dp(focused ? 3f : 1.5f));
            stroke.setColor(Color.parseColor(focused ? "#FFF8DC" : "#A8843A"));
            canvas.drawPath(path, stroke);
            // inner engraved gold line
            float im = dp(6);
            if (w > dp(70) && h > dp(26)) {
                plaquePath(im, im, w - 2 * im, h - 2 * im);
                inner.setStrokeWidth(Math.max(1f, dp(0.8f)));
                inner.setColor(Color.parseColor(focused ? "#7A5A08" : "#57471F"));
                inner.setAlpha(focused ? 190 : 220);
                canvas.drawPath(path, inner);
            }
            // small eight-point stars near the pointed ends
            if (w > dp(150)) {
                inner.setColor(Color.parseColor(focused ? "#7A5A08" : "#D9B45B"));
                inner.setAlpha(focused ? 200 : 170);
                float r = Math.min(dp(8), h * 0.20f);
                float sx = Math.min(dp(20), h * 0.42f) + dp(13);
                star(canvas, sx, h / 2f, r, inner);
                star(canvas, w - sx, h / 2f, r, inner);
            }
        }
        super.onDraw(canvas);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        applyTextColor();
        invalidate();
    }
}
