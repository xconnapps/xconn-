package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Animated Islamic ornamental border for the top-strip popup (v1.3):
 * repeating eight-point stars, diamonds and arch scallops along the top and
 * bottom edges, a travelling gold shimmer, and gently rotating/pulsing
 * corner medallions. Lightweight Canvas drawing, ~30fps cap, pauses when
 * hidden/detached, static when animation is disabled in Settings.
 */
public class PopupBorderView extends View {
    // v1.10.13: completely static border on the player screen.
    public static volatile boolean freezeAnimation = false;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private boolean running = false;
    private final RectF arcRect = new RectF();
    private final RectF frameRect = new RectF();
    private final RectF innerRect = new RectF();
    private long startMs = System.currentTimeMillis();

    public PopupBorderView(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(Color.parseColor("#D9B45B"));
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.parseColor("#FFC400"));
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private boolean animationEnabled() {
        if (freezeAnimation) return false;
        try { return Prefs.animationOn(getContext()); } catch (Exception e) { return true; }
    }
    private void refresh() {
        running = animationEnabled() && isAttachedToWindow() && getVisibility() == VISIBLE;
        invalidate();
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); refresh(); }
    @Override protected void onDetachedFromWindow() { running = false; super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        running = animationEnabled() && visibility == VISIBLE && isAttachedToWindow();
        if (running) invalidate();
    }
    @Override public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        running = animationEnabled() && visibility == VISIBLE && isAttachedToWindow();
        if (running) invalidate();
    }

    private void eightPointStar(Canvas canvas, float cx, float cy, float r, float rotDeg) {
        path.reset();
        for (int sq = 0; sq < 2; sq++) {
            float base = rotDeg + sq * 45f;
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(base + i * 90f);
                float x = cx + (float) (r * Math.cos(a));
                float y = cy + (float) (r * Math.sin(a));
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close();
        }
        canvas.drawPath(path, stroke);
        canvas.drawCircle(cx, cy, r * 0.40f, stroke);
    }

    private void diamond(Canvas canvas, float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx, cy - r);
        path.lineTo(cx + r, cy);
        path.lineTo(cx, cy + r);
        path.lineTo(cx - r, cy);
        path.close();
        canvas.drawPath(path, stroke);
    }

    @Override protected void onDraw(Canvas canvas) {
        try { drawBorder(canvas); }
        catch (Throwable t) { running = false; }
    }
    private void drawBorder(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float d = getResources().getDisplayMetrics().density;
        double t = running ? (System.currentTimeMillis() - startMs) / 1000.0 : 0;
        float inset = 3.5f * d;
        float radius = 18f * d;
        frameRect.set(inset, inset, w - inset, h - inset);
        RectF rect = frameRect;

        // Double gold frame.
        stroke.setStrokeWidth(Math.max(1.4f, 1.8f * d));
        stroke.setAlpha(235);
        canvas.drawRoundRect(rect, radius, radius, stroke);
        innerRect.set(inset + 5f * d, inset + 5f * d, w - inset - 5f * d, h - inset - 5f * d);
        RectF inner = innerRect;
        stroke.setStrokeWidth(Math.max(1f, 0.9f * d));
        stroke.setAlpha(120);
        canvas.drawRoundRect(inner, radius - 4f * d, radius - 4f * d, stroke);

        // Travelling shimmer: a bright segment sweeping along top and bottom.
        float sweep = (float) ((t * 0.16) % 1.35) - 0.18f; // -0.18 .. 1.17
        float seg = w * 0.20f;
        stroke.setStrokeWidth(Math.max(2f, 2.6f * d));
        for (int edge = 0; edge < 2; edge++) {
            float y = edge == 0 ? inset : h - inset;
            float cx = (edge == 0 ? sweep : 1.17f - sweep - 0.18f) * w;
            for (int i = 0; i < 18; i++) {
                float f = i / 17f;
                float x0 = cx - seg / 2f + seg * f;
                float x1 = cx - seg / 2f + seg * (f + 1f / 17f);
                int alpha = (int) (210 * Math.sin(Math.PI * f));
                if (alpha <= 4) continue;
                stroke.setAlpha(alpha);
                canvas.drawLine(Math.max(inset, x0), y, Math.min(w - inset, x1), y, stroke);
            }
        }

        // Repeating stars / diamonds / arch scallops along top and bottom edges.
        float spacing = 54f * d;
        int count = Math.max(4, (int) (w / spacing));
        stroke.setStrokeWidth(Math.max(1f, 1.15f * d));
        for (int edge = 0; edge < 2; edge++) {
            float y = edge == 0 ? inset : h - inset;
            for (int i = 0; i <= count; i++) {
                float x = inset + (w - 2 * inset) * i / count;
                double phase = i * 0.85 + edge * 2.1;
                int alpha = (int) (130 + 105 * (0.5 + 0.5 * Math.sin(t * 2.4 - x / (90f * d) + phase)));
                stroke.setAlpha(alpha);
                float rot = (float) (t * 24 + i * 18 + edge * 45);
                if (i % 2 == 0) {
                    eightPointStar(canvas, x, y, 8.5f * d, rot);
                } else {
                    diamond(canvas, x, y, 7f * d);
                    fill.setAlpha(Math.min(255, alpha + 30));
                    canvas.drawCircle(x, y, 1.7f * d, fill);
                }
                // small arch scallop between motifs, opening inward
                if (i < count) {
                    float mx = x + (w - 2 * inset) / count / 2f;
                    float ar = 11f * d;
                    stroke.setAlpha(90);
                    arcRect.set(mx - ar, y - ar, mx + ar, y + ar);
                    RectF arc = arcRect;
                    canvas.drawArc(arc, edge == 0 ? 0 : 180, 180, false, stroke);
                }
            }
        }

        // Corner medallions: rotating star + pulsing ring, clipped by the frame.
        stroke.setStrokeWidth(Math.max(1f, 1.3f * d));
        for (int i = 0; i < 4; i++) {
            float cx = (i == 1 || i == 3) ? w - inset : inset;
            float cy = i >= 2 ? h - inset : inset;
            float pulse = (15f + 2.2f * (float) Math.sin(t * 2.2 + i * 1.57)) * d;
            stroke.setAlpha(215);
            eightPointStar(canvas, cx, cy, pulse, (float) (t * 30 + i * 45));
            stroke.setAlpha(130);
            canvas.drawCircle(cx, cy, pulse * 1.45f, stroke);
            fill.setAlpha(230);
            canvas.drawCircle(cx, cy, 2.2f * d, fill);
        }

        if (running && !freezeAnimation) postInvalidateDelayed(50); // v1.10.11: ~20fps
    }
}
