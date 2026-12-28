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
    private boolean lifecyclePaused = false;
    // v1.10.12: on the player screen while ayahs play, the
    // full-screen ornament drops to ~7fps — still visibly alive,
    // far less steady CPU/heat during hours of playback.
    private boolean slowMode = false;
    public void setSlowMode(boolean slow) {
        if (slowMode == slow) return;
        slowMode = slow;
        if (running) invalidate();
    }
    // v1.10.13: completely static on the player screen (Ali asked
    // to remove anything that could be the cause of the closing).
    private boolean frozen = false;
    public void setFrozen(boolean f) {
        if (frozen == f) return;
        frozen = f;
        refreshAnimation();
    }
    private final Path diaPath = new Path();
    private final android.graphics.RectF arcRect = new android.graphics.RectF();
    private long startMs = System.currentTimeMillis();
    // Phone only: lighter animation so scrolling stays smooth.
    private final boolean phone = DeviceMode.isPhone(getContext());
    private long scrollPauseUntilMs = 0;
    /** Freeze ornament redraws briefly while the list scrolls
     *  (phone touch and, since v1.10.15, fast remote navigation
     *  on TV too — full-screen redraws competing with rapid focus
     *  changes saturated weak receivers). */
    public void pauseForScroll() {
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
        running = !frozen && !lifecyclePaused && animationEnabled() && isAttachedToWindow() && getVisibility() == VISIBLE;
        invalidate();
    }
    /** v1.10.11: MainActivity pauses the full-screen ornament in
     *  onPause so it never redraws (30fps, full screen) while the
     *  app is hidden — a steady CPU/memory drain on old TV boxes
     *  that can end with the system killing the app after a while. */
    public void setLifecyclePaused(boolean paused) {
        lifecyclePaused = paused;
        refreshAnimation();
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); refreshAnimation(); }
    @Override protected void onDetachedFromWindow() { running = false; super.onDetachedFromWindow(); }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        running = !frozen && !lifecyclePaused && animationEnabled() && visibility == VISIBLE && isAttachedToWindow();
        if (running) invalidate();
    }
    @Override public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        running = !frozen && !lifecyclePaused && animationEnabled() && visibility == VISIBLE && isAttachedToWindow();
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
        // A drawing failure must stop the loop, never kill the app.
        try { drawOrnament(canvas); }
        catch (Throwable t) { running = false; }
    }
    private void drawOrnament(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float density = getResources().getDisplayMetrics().density;
        double t = running ? (System.currentTimeMillis() - startMs) / 1000.0 : 0;
        if (System.currentTimeMillis() < scrollPauseUntilMs)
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
                float dr = 9f * density;
                diaPath.reset();
                diaPath.moveTo(mx, my - dr); diaPath.lineTo(mx + dr, my);
                diaPath.lineTo(mx, my + dr); diaPath.lineTo(mx - dr, my); diaPath.close();
                canvas.drawPath(diaPath, stroke);
                if ((col + row) % 2 == 0) {
                    stroke.setAlpha(22);
                    arcRect.set(mx - spacing * 0.30f, my - spacing * 0.30f,
                            mx + spacing * 0.30f, my + spacing * 0.30f);
                    android.graphics.RectF arc = arcRect;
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
        for (int i = 0; i < 4; i++) {
            float cornerX = (i == 1 || i == 3) ? w : 0;
            float cornerY = i >= 2 ? h : 0;
            stroke.setAlpha(52);
            for (int k = 0; k < 12; k++) {
                double a = Math.toRadians(t * 4.5 + i * 22 + k * 30);
                float tx = cornerX + (float) Math.cos(a) * mr * 1.45f;
                float ty = cornerY + (float) Math.sin(a) * mr * 1.45f;
                canvas.drawLine(cornerX, cornerY, tx, ty, stroke);
            }
            stroke.setAlpha(64);
            eightPointStar(canvas, cornerX, cornerY, mr, (float) (t * 4.5 + i * 22));
            stroke.setAlpha(40);
            canvas.drawCircle(cornerX, cornerY, mr * 1.28f, stroke);
            canvas.drawCircle(cornerX, cornerY, mr * 0.62f, stroke);
        }
        if (running) {
            if (phone) {
                long wait = Math.max(slowMode ? 150 : 100,
                        scrollPauseUntilMs - System.currentTimeMillis());
                postInvalidateDelayed(wait); // phone ~10fps, paused in scroll
            } else postInvalidateDelayed(slowMode ? 150 : 50); // ~20fps TV, ~7fps on player while playing
        }
    }
}
