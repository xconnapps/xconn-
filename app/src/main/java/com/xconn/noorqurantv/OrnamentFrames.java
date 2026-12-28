package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;

/**
 * Ornamental frames inspired by the two reference shapes Ali sent
 * (v1.10.6). The reference images carry a stock watermark, so nothing
 * is copied or used as an asset: both shapes are redrawn from scratch
 * in code (Canvas) in the app's gold identity.
 *
 * Shape 1 (selection frame + popup ticker strip): lattice ornament
 * bands along the top and bottom edges and a rotating sun/star
 * medallion at each end, turning in place.
 * Shape 2 (ayah / dua rectangles): a gold mandala in each corner,
 * slowly turning in place, with triangle-ornament bands top/bottom.
 *
 * Motion is limited to the focused/visible element at a modest frame
 * rate and stops on focus loss / hide / detach; with ornament
 * animation disabled in Settings the shapes stay static and clear.
 * On the phone panels animate only briefly on appearance.
 */
public final class OrnamentFrames {
    private OrnamentFrames() {}

    public static final int SHAPE1 = 1;
    public static final int SHAPE2 = 2;

    private static final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path path = new Path();

    static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    /** Rotation angle (degrees) for a full turn every periodMs. */
    public static float angle(long periodMs) {
        return (SystemClock.uptimeMillis() % periodMs) * 360f / periodMs;
    }

    private static void petal(Canvas canvas, float cx, float cy, float r,
                              float angleDeg, float widthRatio) {
        double a = Math.toRadians(angleDeg);
        float tipX = cx + (float) Math.cos(a) * r;
        float tipY = cy + (float) Math.sin(a) * r;
        double pa = a + Math.PI / 2;
        float bx = cx + (float) Math.cos(a) * r * 0.34f;
        float by = cy + (float) Math.sin(a) * r * 0.34f;
        float hw = r * widthRatio;
        path.reset();
        path.moveTo(tipX, tipY);
        path.quadTo(bx + (float) Math.cos(pa) * hw, by + (float) Math.sin(pa) * hw, cx, cy);
        path.quadTo(bx - (float) Math.cos(pa) * hw, by - (float) Math.sin(pa) * hw, tipX, tipY);
        path.close();
        canvas.drawPath(path, stroke);
    }

    private static void star8(Canvas canvas, float cx, float cy, float r, float rotDeg) {
        for (int sq = 0; sq < 2; sq++) {
            path.reset();
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(rotDeg + sq * 45f + i * 90f);
                float x = cx + (float) Math.cos(a) * r;
                float y = cy + (float) Math.sin(a) * r;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close();
            canvas.drawPath(path, stroke);
        }
    }

    /** Rotating sun medallion (shape 1 ends), redrawn cleanly:
     *  one fine outer ring, eight slender petals turning in place,
     *  a counter-turning inner ring of dots and a small centre.
     *  Deliberately sparse so it never crowds the text. */
    public static void sun(Canvas canvas, float cx, float cy, float r, float angleDeg, int alpha) {
        if (r < 4f) return;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, r * 0.055f));
        stroke.setColor(Color.parseColor("#E8C97A"));
        stroke.setAlpha(alpha);
        // outer halo of twelve slender pointed petals (the turning
        // circle Ali asked for), then fine double rings
        for (int i = 0; i < 12; i++)
            petal(canvas, cx, cy, r, angleDeg + i * 30f, 0.07f);
        canvas.drawCircle(cx, cy, r * 0.80f, stroke);
        canvas.drawCircle(cx, cy, r * 0.70f, stroke);
        for (int i = 0; i < 8; i++)
            petal(canvas, cx, cy, r * 0.66f, -angleDeg * 0.8f + i * 45f, 0.11f);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.parseColor("#FFF3C4"));
        fill.setAlpha(alpha);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(-angleDeg + i * 45f + 22.5f);
            canvas.drawCircle(cx + (float) Math.cos(a) * r * 0.52f,
                    cy + (float) Math.sin(a) * r * 0.46f, Math.max(1f, r * 0.04f), fill);
        }
        stroke.setColor(Color.parseColor("#FFF3C4"));
        canvas.drawCircle(cx, cy, r * 0.30f, stroke);
        fill.setColor(Color.parseColor("#FFC400"));
        fill.setAlpha((int) (alpha * 0.85f));
        canvas.drawCircle(cx, cy, r * 0.13f, fill);
    }

    /** Corner mandala (shape 2), redrawn cleanly: two fine rings,
     *  eight slender petals turning one way and eight dots the
     *  other, around a small eight-point star. Sparse linework. */
    public static void mandala(Canvas canvas, float cx, float cy, float r, float angleDeg, int alpha) {
        if (r < 6f) return;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, r * 0.04f));
        stroke.setColor(Color.parseColor("#D9B45B"));
        stroke.setAlpha(alpha);
        for (int i = 0; i < 12; i++)
            petal(canvas, cx, cy, r, angleDeg + i * 30f, 0.075f);
        canvas.drawCircle(cx, cy, r * 0.82f, stroke);
        canvas.drawCircle(cx, cy, r * 0.74f, stroke);
        for (int i = 0; i < 8; i++)
            petal(canvas, cx, cy, r * 0.70f, -angleDeg * 0.8f + i * 45f, 0.12f);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.parseColor("#E8C97A"));
        fill.setAlpha(alpha);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(-angleDeg + i * 45f + 22.5f);
            canvas.drawCircle(cx + (float) Math.cos(a) * r * 0.58f,
                    cy + (float) Math.sin(a) * r * 0.52f, Math.max(1f, r * 0.032f), fill);
        }
        stroke.setColor(Color.parseColor("#FFF3C4"));
        canvas.drawCircle(cx, cy, r * 0.36f, stroke);
        star8(canvas, cx, cy, r * 0.28f, -angleDeg * 0.7f);
        fill.setColor(Color.parseColor("#FFC400"));
        fill.setAlpha((int) (alpha * 0.85f));
        canvas.drawCircle(cx, cy, r * 0.08f, fill);
    }

    /** Diamond-lattice ornament band (shape 1 top/bottom strips). */
    public static void latticeBand(Canvas canvas, float x, float y, float w, float h, int alpha) {
        if (w < 12f || h < 3f) return;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, h * 0.11f));
        stroke.setColor(Color.parseColor("#D9B45B"));
        stroke.setAlpha(alpha);
        canvas.drawLine(x, y, x + w, y, stroke);
        canvas.drawLine(x, y + h, x + w, y + h, stroke);
        float step = h * 2.4f;
        int save = canvas.save();
        canvas.clipRect(x, y, x + w, y + h);
        for (float dx = step / 2f; dx < w; dx += step) {
            float cx = x + dx, cy = y + h / 2f, rr = h * 0.34f;
            path.reset();
            path.moveTo(cx, cy - rr); path.lineTo(cx + rr, cy);
            path.lineTo(cx, cy + rr); path.lineTo(cx - rr, cy); path.close();
            canvas.drawPath(path, stroke);
        }
        canvas.restoreToCount(save);
    }

    /** Triangle (chevron) ornament band (shape 2 top/bottom strips). */
    public static void triangleBand(Canvas canvas, float x, float y, float w, float h, int alpha) {
        if (w < 12f || h < 3f) return;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, h * 0.14f));
        stroke.setColor(Color.parseColor("#C49A45"));
        stroke.setAlpha(alpha);
        float step = h * 3.0f;
        path.reset();
        boolean up = true;
        for (float dx = 0; dx <= w + step; dx += step / 2f) {
            float px = x + dx;
            float py = up ? y : y + h;
            if (dx == 0) path.moveTo(px, py); else path.lineTo(px, py);
            up = !up;
        }
        int save = canvas.save();
        canvas.clipRect(x, y - h * 0.3f, x + w, y + h * 1.3f);
        canvas.drawPath(path, stroke);
        canvas.restoreToCount(save);
    }

    /**
     * Shape 1 over a w×h rectangle: lattice bands top/bottom and a
     * rotating sun at each end. {@code sunR} caps the medallion size
     * so small elements stay simplified and text stays readable.
     */
    public static void drawShape1(Context c, Canvas canvas, float w, float h,
                                  float angleDeg, float sunR, int alpha) {
        float bandH = Math.max(dp(c, 3), Math.min(dp(c, 5), h * 0.11f));
        float sidePad = Math.min(sunR, dp(c, 12)) + dp(c, 8);
        if (w > sidePad * 2 + dp(c, 30)) {
            latticeBand(canvas, sidePad, dp(c, 1.5f), w - 2 * sidePad, bandH, alpha);
            latticeBand(canvas, sidePad, h - dp(c, 1.5f) - bandH, w - 2 * sidePad, bandH, alpha);
        }
        float r = Math.min(Math.min(sunR, dp(c, 12)), h * 0.34f);
        float cx = r + dp(c, 4);
        sun(canvas, cx, h / 2f, r, angleDeg, alpha);
        sun(canvas, w - cx, h / 2f, r, -angleDeg, alpha);
    }

    /** Shape 2 over a w×h rectangle: triangle bands and a slowly
     *  turning mandala in each corner. */
    public static void drawShape2(Context c, Canvas canvas, float w, float h,
                                  float angleDeg, int alpha) {
        float bandH = Math.max(dp(c, 3), Math.min(dp(c, 6), h * 0.045f));
        float r = Math.min(dp(c, 23), Math.min(w, h) * 0.20f);
        float sidePad = r * 0.9f;
        if (w > sidePad * 2 + dp(c, 40)) {
            triangleBand(canvas, sidePad, dp(c, 2), w - 2 * sidePad, bandH, alpha);
            triangleBand(canvas, sidePad, h - dp(c, 2) - bandH, w - 2 * sidePad, bandH, alpha);
        }
        float cx = r * 0.78f, cy = r * 0.78f;
        mandala(canvas, cx, cy, r, angleDeg, alpha);
        mandala(canvas, w - cx, cy, r, -angleDeg, alpha);
        mandala(canvas, cx, h - cy, r, -angleDeg, alpha);
        mandala(canvas, w - cx, h - cy, r, angleDeg, alpha);
    }

    // v1.10.12: player screen while playing — ayah panel frame
    // drops to ~7fps so hours of playback stay light.
    public static volatile boolean slowMode = false;
    // v1.10.13: completely static frames on the player screen.
    public static volatile boolean freezeAnimation = false;

    private static boolean animationOn(Context c) {
        if (freezeAnimation) return false;
        try { return Prefs.animationOn(c); } catch (Exception e) { return true; }
    }

    /** Overlay view drawing one of the two shapes; animates only
     *  while visible (phone: briefly on appearance for panels). */
    public static class FrameView extends View {
        private final int style;
        private final boolean briefOnPhone;
        private boolean ticking = false;
        private long attachedAt = 0;
        private final Rect visibleRect = new Rect();
        private final Runnable ticker = new Runnable() {
            @Override public void run() {
                ticking = false;
                try {
                    if (shouldAnimate()) { invalidate(); updateTicker(); }
                    else scheduleRecheck();
                } catch (Throwable t) { ticking = false; }
            }
        };
        // Attached but scrolled off-screen: recheck slowly instead
        // of invalidating at animation rate (v1.10.11).
        private void scheduleRecheck() {
            if (!ticking && isAttachedToWindow() && getVisibility() == VISIBLE
                    && getWindowVisibility() == VISIBLE
                    && !(briefOnPhone && DeviceMode.isPhone(getContext())
                         && SystemClock.uptimeMillis() - attachedAt >= 2600)) {
                ticking = true; postDelayed(ticker, 500);
            }
        }

        public FrameView(Context c, int style, boolean briefOnPhone) {
            super(c);
            this.style = style;
            this.briefOnPhone = briefOnPhone;
            setFocusable(false);
            setClickable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private boolean shouldAnimate() {
            if (!animationOn(getContext()) || !isAttachedToWindow()
                    || getVisibility() != VISIBLE || getWindowVisibility() != VISIBLE)
                return false;
            if (briefOnPhone && DeviceMode.isPhone(getContext()))
                return SystemClock.uptimeMillis() - attachedAt < 2600;
            if (!getGlobalVisibleRect(visibleRect)) return false;
            return getHeight() <= 0 || visibleRect.height() > getHeight() * 0.35f;
        }
        private void updateTicker() {
            if (shouldAnimate()) {
                if (!ticking) { ticking = true; postDelayed(ticker, slowMode ? 150 : 50); }
            } else if (ticking) { ticking = false; removeCallbacks(ticker); }
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            attachedAt = SystemClock.uptimeMillis();
            updateTicker();
        }
        @Override protected void onDetachedFromWindow() {
            ticking = false; removeCallbacks(ticker); super.onDetachedFromWindow();
        }
        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility); updateTicker();
        }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility); updateTicker();
        }
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            boolean anim = animationOn(getContext());
            if (style == SHAPE1) {
                float sunR = Math.min(dp(getContext(), 15), h * 0.46f);
                drawShape1(getContext(), canvas, w, h, anim ? angle(9000) : 0f, sunR, 195);
            } else {
                drawShape2(getContext(), canvas, w, h, anim ? angle(24000) : 0f, 165);
            }
        }
    }

    /**
     * Panel layout that can wear the shape-2 ayah/dua frame. The
     * mandalas turn slowly only while the panel is (mostly) on
     * screen, at ~10fps, so long adhkar lists stay smooth; on the
     * phone they turn briefly on appearance only.
     */
    public static class PanelLayout extends LinearLayout {
        private int style = 0;
        private boolean ticking = false;
        private long attachedAt = 0;
        private final Rect visibleRect = new Rect();
        private final Runnable ticker = new Runnable() {
            @Override public void run() {
                ticking = false;
                try {
                    if (shouldAnimate()) { invalidate(); updateTicker(); }
                    else if (style != 0 && isAttachedToWindow()
                            && getVisibility() == VISIBLE
                            && getWindowVisibility() == VISIBLE
                            && !(DeviceMode.isPhone(getContext())
                                 && SystemClock.uptimeMillis() - attachedAt >= 2600)) {
                        // Off-screen panel in a long list: slow recheck
                        // only (was a 10fps ticker per panel, v1.10.11).
                        ticking = true; postDelayed(ticker, 500);
                    }
                } catch (Throwable t) { ticking = false; }
            }
        };

        public PanelLayout(Context c) { super(c); }

        public void setOrnamentStyle(int style) { this.style = style; invalidate(); updateTicker(); }

        private boolean shouldAnimate() {
            if (style == 0 || !animationOn(getContext()) || !isAttachedToWindow()
                    || getVisibility() != VISIBLE || getWindowVisibility() != VISIBLE)
                return false;
            if (DeviceMode.isPhone(getContext()))
                return SystemClock.uptimeMillis() - attachedAt < 2600;
            if (!getGlobalVisibleRect(visibleRect)) return false;
            int visibleH = visibleRect.height();
            return getHeight() <= 0 || visibleH > getHeight() * 0.35f;
        }
        private void updateTicker() {
            if (shouldAnimate()) {
                if (!ticking) { ticking = true; postDelayed(ticker, slowMode ? 150 : 100); }
            } else if (ticking) { ticking = false; removeCallbacks(ticker); }
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            attachedAt = SystemClock.uptimeMillis();
            updateTicker();
        }
        @Override protected void onDetachedFromWindow() {
            ticking = false; removeCallbacks(ticker); super.onDetachedFromWindow();
        }
        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility); updateTicker();
        }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility); updateTicker();
        }
        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (style != SHAPE2) return;
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            boolean anim = animationOn(getContext());
            drawShape2(getContext(), canvas, w, h, anim ? angle(24000) : 0f, 155);
        }
    }
}
