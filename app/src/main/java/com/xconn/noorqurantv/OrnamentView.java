package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Lightweight animated gold Islamic ornamentation on black:
 * a lattice of eight-point stars (two rotated squares + circle) with slow
 * rotation, shimmer and drift, plus larger corner medallions.
 * Capped at ~30fps, pauses when detached/invisible, static if disabled in Settings.
 * v1.2: noticeably livelier motion + lattice lines, diamonds and arabesque arcs.
 */
public class OrnamentView extends View {
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path star = new Path();
    private boolean running = false;
    private long startMs = System.currentTimeMillis();
    // Phone only: lighter animation so scrolling stays smooth.
    private final boolean phone = DeviceMode.isPhone(getContext());
    private long scrollPauseUntilMs = 0;
    /** Phone: freeze ornament redraws briefly while list scrolls. */
    public void pauseForScroll() {
        if (!phone) return;
        scrollPauseUntilMs = System.currentTimeMillis() + 180;
    }

    public OrnamentView(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(Color.parseColor("#D9B45B"));
        dot.setStyle(Paint.Style.FILL);
        dot.setColor(Color.parseColor("#FFC400"));
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private boolean animationEnabled() {
        try { return Prefs.animationOn(getContext()); } catch (Exception e) { return true; }
    }
    public void refreshAnimation() {
        running = animationEnabled() && isAttachedToWindow() && getVisibility() == VISIBLE;
        invalidate();
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); refreshAnimation(); }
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
        star.reset();
        for (int sq = 0; sq < 2; sq++) {
            float base = rotDeg + sq * 45f;
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(base + i * 90f);
                float x = cx + (float) (r * Math.cos(a));
                float y = cy + (float) (r * Math.sin(a));
                if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
            }
            star.close();
        }
        canvas.drawPath(star, stroke);
        canvas.drawCircle(cx, cy, r * 0.42f, stroke);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float density = getResources().getDisplayMetrics().density;
        double t = running ? (System.currentTimeMillis() - startMs) / 1000.0 : 0;
        if (phone && System.currentTimeMillis() < scrollPauseUntilMs)
            t = (scrollPauseUntilMs - 180 - startMs) / 1000.0;
        float spacing = (phone ? 168f : 132f) * density;
        float driftX = (float) (Math.sin(t * 0.22) * 12f * density);
        float driftY = (float) (Math.cos(t * 0.18) * 10f * density);
        stroke.setStrokeWidth(Math.max(1f, 1.1f * density));
        int cols = (int) (w / spacing) + 2;
        int rows = (int) (h / spacing) + 2;
        for (int row = -1; row < rows; row++) {
            for (int col = -1; col < cols; col++) {
                float cx = col * spacing + (row % 2 == 0 ? 0 : spacing / 2f) + driftX;
                float cy = row * spacing + driftY;
                double phase = (col * 1.7 + row * 2.3);
                int alpha = (int) (30 + 18 * (0.5 + 0.5 * Math.sin(t * 1.35 + phase)));
                stroke.setAlpha(alpha);
                float rot = (float) (((col + row) % 2 == 0 ? 1 : -1) * t * 6.0 + phase * 8);
                eightPointStar(canvas, cx, cy, spacing * 0.34f, rot);
                dot.setAlpha(alpha + 18);
                canvas.drawCircle(cx, cy, 1.8f * density, dot);
                // counter-rotating inner star + pulsing ring
                stroke.setAlpha(Math.max(12, alpha - 8));
                eightPointStar(canvas, cx, cy, spacing * 0.17f, -rot * 1.6f);
                float pulse = spacing * (0.40f + 0.035f * (float) Math.sin(t * 1.8 + phase));
                stroke.setAlpha(16);
                canvas.drawCircle(cx, cy, pulse, stroke);
                // small eight-petal rosette at the lattice midpoint,
                // turning against its neighbours (girih interlace)
                float rx = cx + spacing / 2f, ry = cy + spacing / 2f;
                stroke.setAlpha(phone ? 18 : 24);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(-rot + i * 45);
                    float tx = rx + (float) Math.cos(a) * spacing * 0.085f;
                    float ty = ry + (float) Math.sin(a) * spacing * 0.085f;
                    canvas.drawLine(rx, ry, tx, ty, stroke);
                }
                canvas.drawCircle(rx, ry, spacing * 0.045f, stroke);
                if (phone) continue; // phone: skip diamond/arc detail
                // diamond + arabesque arc at lattice midpoint (alternating)
                float mx = cx + spacing / 2f, my = cy + spacing / 2f;
                stroke.setAlpha(26);
                Path dia = new Path();
                float dr = 9f * density;
                dia.moveTo(mx, my - dr); dia.lineTo(mx + dr, my); dia.lineTo(mx, my + dr); dia.lineTo(mx - dr, my); dia.close();
                canvas.drawPath(dia, stroke);
                if ((col + row) % 2 == 0) {
                    stroke.setAlpha(22);
                    android.graphics.RectF arc = new android.graphics.RectF(
                            mx - spacing * 0.30f, my - spacing * 0.30f, mx + spacing * 0.30f, my + spacing * 0.30f);
                    float start = (float) ((t * 14 + phase * 30) % 360);
                    canvas.drawArc(arc, start, 110, false, stroke);
                    canvas.drawArc(arc, start + 180, 110, false, stroke);
                }
            }
        }
        // faint diagonal lattice lines joining the stars
        stroke.setStrokeWidth(Math.max(1f, 0.7f * density));
        stroke.setAlpha(13);
        for (int i = -rows; i < cols + rows; i++) {
            float x0 = i * spacing + driftX;
            canvas.drawLine(x0, 0, x0 + h, h, stroke);
            canvas.drawLine(x0 + h, 0, x0, h, stroke);
        }
        // Larger slowly rotating corner medallions
        stroke.setStrokeWidth(Math.max(1f, 1.4f * density));
        float mr = (phone ? 64f : 92f) * density;
        float[][] corners = {{0, 0}, {w, 0}, {0, h}, {w, h}};
        for (int i = 0; i < corners.length; i++) {
            stroke.setAlpha(52);
            for (int k = 0; k < 12; k++) {
                double a = Math.toRadians(t * 4.5 + i * 22 + k * 30);
                float tx = corners[i][0] + (float) Math.cos(a) * mr * 1.45f;
                float ty = corners[i][1] + (float) Math.sin(a) * mr * 1.45f;
                canvas.drawLine(corners[i][0], corners[i][1], tx, ty, stroke);
            }
            stroke.setAlpha(64);
            eightPointStar(canvas, corners[i][0], corners[i][1], mr, (float) (t * 4.5 + i * 22));
            stroke.setAlpha(40);
            canvas.drawCircle(corners[i][0], corners[i][1], mr * 1.28f, stroke);
            canvas.drawCircle(corners[i][0], corners[i][1], mr * 0.62f, stroke);
        }
        if (running) {
            if (phone) {
                long wait = Math.max(100, scrollPauseUntilMs - System.currentTimeMillis());
                postInvalidateDelayed(wait); // phone ~10fps, paused in scroll
            } else postInvalidateDelayed(33); // ~30fps cap for old TV boxes
        }
    }
}
