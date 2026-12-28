package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.os.SystemClock;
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
    // v1.10.6 ornate animated focus frame (Ali): an Islamic ornamental
    // frame around the selected element with a glowing gold line that
    // travels around its border. Only the focused button animates
    // (~20fps, stops on focus loss / hide / detach, static frame when
    // ornament animation is disabled in Settings). Phone: the frame
    // shows only while pressed, no permanent motion.
    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path borderPath = new Path();
    private final Path segmentPath = new Path();
    private final Path scratchPath = new Path();
    private final RectF scratchRect = new RectF();
    private PathMeasure borderMeasure;
    private int borderKey = -1;
    private boolean ticking = false;
    // v1.10.12: player screen while playing — focus frame ~7fps.
    public static volatile boolean slowMode = false;
    // v1.10.13: completely static frame on the player screen.
    public static volatile boolean freezeAnimation = false;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            ticking = false;
            try {
                if (shouldAnimateFrame()) {
                    invalidate();
                    if (!ticking) { ticking = true; postDelayed(ticker, slowMode ? 200 : 100); }
                }
            }
            catch (Throwable t) { ticking = false; }
        }
    };
    private boolean animationEnabled() {
        try { return Prefs.animationOn(getContext()); } catch (Exception e) { return true; }
    }
    private boolean frameHot() { return phone ? isPressed() : (isFocused() || isPressed()); }
    private boolean shouldAnimateFrame() {
        return !freezeAnimation && animationEnabled() && isAttachedToWindow()
                && getVisibility() == VISIBLE && getWindowVisibility() == VISIBLE
                && (phone ? isPressed() : isFocused());
    }
    private void updateTicker() {
        if (shouldAnimateFrame()) {
            // v1.10.15: start only after focus has settled 180ms, so
            // buttons the cursor merely passes over during fast
            // navigation never start an animation loop; tick at
            // ~10fps instead of ~20.
            if (!ticking) { ticking = true; postDelayed(ticker, 180); }
        } else if (ticking) { ticking = false; removeCallbacks(ticker); }
    }
    // v1.10.3 high-contrast focus: gold fill + near-black bold text.
    // The button owns its text colour so a later setTextColor() accent
    // (e.g. gold Ramadan/prayer cards) can never leave light text on gold.
    private boolean accentText = false;
    // v1.10.6 (Ali's receiver photo): top nav tabs on TV used the
    // small pointed plaque with a near-black fill and a thin dim
    // frame, so the boxes vanished into the background and the
    // near-black focused text looked like a black selection with no
    // visible box. Nav tabs now draw a clear rounded ornate box,
    // like the cards/phone plaques, with a glowing gold focused
    // state and cream text. Other TV buttons are unchanged.
    private boolean navPlaque = false;
    public void setNavPlaque(boolean nav) { navPlaque = nav; applyTextColor(); invalidate(); }
    // Phone only: cache gradients (allocating one per draw per button
    // janks long lists); TV path unchanged.
    private final boolean phone = DeviceMode.isPhone(getContext());
    private LinearGradient cachedGrad; private int cachedGradKey = -1;
    private boolean lastHot = false;
    private LinearGradient grad(int top, int bottom, float h) {
        // v1.10.11: cache on TV too — a new gradient per draw per
        // button at animation frame rates churned the heap.
        int key = top ^ bottom ^ (int) h;
        if (cachedGrad == null || cachedGradKey != key) {
            cachedGrad = new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP);
            cachedGradKey = key;
        }
        return cachedGrad;
    }
    public void setAccentText(boolean accent) { accentText = accent; applyTextColor(); }
    private void applyTextColor() {
        boolean hot = isFocused() || isPressed();
        if (navPlaque) {
            // v1.10.9: nav box is the bright-gold selector background
            // (R.drawable.nav_bg); focused/pressed text is near-black
            // on bright gold, current-screen (selected) cream on deep
            // gold, idle light text on the dark gold-framed box.
            super.setTextColor(hot ? 0xFF0A0700
                    : (isSelected() ? 0xFFFFF3C4 : Ui.TEXT));
        } else if (phone) {
            super.setTextColor(hot ? 0xFFFFF8DC : (accentText ? Ui.GOLD : Ui.TEXT));
        } else {
            super.setTextColor(hot ? 0xFF0A0700 : (accentText ? Ui.GOLD : Ui.TEXT));
        }
    }
    @Override protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        applyTextColor(); invalidate(); updateTicker();
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); updateTicker(); }
    @Override protected void onDetachedFromWindow() {
        ticking = false; removeCallbacks(ticker); super.onDetachedFromWindow();
    }
    @Override protected void onVisibilityChanged(android.view.View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility); updateTicker();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility); updateTicker();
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
        plaquePathInto(path, inset, top, w, h);
    }
    private void plaquePathInto(Path p, float inset, float top, float w, float h) {
        float point = Math.min(dp(20), h * 0.42f);
        p.reset();
        p.moveTo(inset + point, top);
        p.lineTo(w - inset - point, top);
        p.lineTo(w - inset, top + h / 2f);
        p.lineTo(w - inset - point, top + h);
        p.lineTo(inset + point, top + h);
        p.lineTo(inset, top + h / 2f);
        p.close();
    }

    private void diamond(Canvas canvas, float cx, float cy, float r, Paint p) {
        Path d = scratchPath; d.reset();
        d.moveTo(cx, cy - r); d.lineTo(cx + r, cy); d.lineTo(cx, cy + r); d.lineTo(cx - r, cy);
        d.close();
        canvas.drawPath(d, p);
    }

    /** Ornamental focus frame: corner stars / diamonds in the app's
     *  gold identity plus a glowing gold line travelling around the
     *  border. Static (full bright frame) when animation is off. */
    private void drawOrnateFocusFrame(Canvas canvas, float w, float h, boolean rounded) {
        if (!frameHot() || w < dp(30) || h < dp(24)) return;
        float inset = dp(2.5f);
        int key = ((int) w * 31 + (int) h) * 2 + (rounded ? 1 : 0);
        if (borderMeasure == null || borderKey != key) {
            borderKey = key;
            if (rounded) {
                borderPath.reset();
                scratchRect.set(inset, inset, w - inset, h - inset);
                borderPath.addRoundRect(scratchRect,
                        dp(10), dp(10), Path.Direction.CW);
            } else {
                plaquePathInto(borderPath, inset, inset, w - 2 * inset, h - 2 * inset);
            }
            borderMeasure = new PathMeasure(borderPath, true);
        }
        // base ornamental frame + inner engraved line
        frame.setStyle(Paint.Style.STROKE);
        frame.setStrokeCap(Paint.Cap.ROUND);
        frame.setStrokeWidth(dp(2f));
        frame.setColor(Color.parseColor("#FFE9A8"));
        frame.setAlpha(235);
        canvas.drawPath(borderPath, frame);
        float im = dp(5.5f);
        frame.setStrokeWidth(Math.max(1f, dp(0.9f)));
        frame.setColor(Color.parseColor("#FFF3C4"));
        frame.setAlpha(130);
        if (rounded) {
            scratchRect.set(im, im, w - im, h - im);
            canvas.drawRoundRect(scratchRect, dp(7), dp(7), frame);
        } else {
            Path innerPath = scratchPath;
            plaquePathInto(innerPath, im, im, w - 2 * im, h - 2 * im);
            canvas.drawPath(innerPath, frame);
        }
        // Shape-1 ornaments (Ali's reference, redrawn in code):
        // lattice bands top/bottom and a sun medallion at each end
        // turning in place while selected. Simplified on small
        // elements so the text stays dominant and readable; drawn
        // before the text, which super.onDraw paints on top.
        boolean anim = animationEnabled();
        float sunR = Math.min(dp(navPlaque || phone ? 11 : 12), h * 0.34f);
        if (w < dp(90)) sunR = Math.min(sunR, h * 0.34f);
        OrnamentFrames.drawShape1(getContext(), canvas, w, h,
                anim ? OrnamentFrames.angle(phone ? 7000 : 9000) : 0f,
                sunR, 195);
        if (!animationEnabled()) return; // static ornamental frame
        // travelling glowing line around the border
        float len = borderMeasure.getLength();
        if (len <= 0) return;
        float period = phone ? 1400f : 2600f;
        float phase = (SystemClock.uptimeMillis() % (long) period) / period;
        float segLen = Math.max(dp(40), len * 0.16f);
        float start = phase * len;
        drawBorderSegment(canvas, start, start + segLen, len, dp(5f),
                Color.parseColor("#FFC400"), 95);
        drawBorderSegment(canvas, start, start + segLen, len, dp(2.6f),
                Color.parseColor("#FFF8DC"), 255);
        // a fainter companion line opposite, for a woven feel
        float start2 = start + len / 2f;
        drawBorderSegment(canvas, start2, start2 + segLen * 0.55f, len, dp(1.8f),
                Color.parseColor("#FFE27A"), 150);
    }

    private void drawBorderSegment(Canvas canvas, float start, float end, float len,
                                   float width, int color, int alpha) {
        frame.setStyle(Paint.Style.STROKE);
        frame.setStrokeCap(Paint.Cap.ROUND);
        frame.setStrokeWidth(width);
        frame.setColor(color);
        frame.setAlpha(alpha);
        float s = start % len;
        float e = s + (end - start);
        segmentPath.reset();
        if (e <= len) {
            if (borderMeasure.getSegment(s, e, segmentPath, true))
                canvas.drawPath(segmentPath, frame);
        } else {
            if (borderMeasure.getSegment(s, len, segmentPath, true))
                canvas.drawPath(segmentPath, frame);
            segmentPath.reset();
            if (borderMeasure.getSegment(0, e - len, segmentPath, true))
                canvas.drawPath(segmentPath, frame);
        }
    }

    private void star(Canvas canvas, float cx, float cy, float r, Paint p) {
        for (int sq = 0; sq < 2; sq++) {
            Path s = scratchPath; s.reset();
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
        if (phone && w > 0 && h > 0) { drawPhonePlaque(canvas, w, h); drawOrnateFocusFrame(canvas, w, h, true); super.onDraw(canvas); return; }
        if (navPlaque && w > 0 && h > 0) {
            // v1.10.9: the visible box/fill comes from the selector
            // background drawable (framework-drawn, cannot vanish on
            // a real receiver); onDraw adds only the ornate frame.
            drawOrnateFocusFrame(canvas, w, h, true); super.onDraw(canvas); return;
        }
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
                fill.setShader(grad(Color.parseColor("#FFE27A"), Color.parseColor("#F5B301"), h));
            } else if (pressed) {
                fill.setShader(grad(Color.parseColor("#FFD54A"), Color.parseColor("#E8A90C"), h));
            } else {
                fill.setShader(grad(Color.parseColor("#262017"), Color.parseColor("#14110B"), h));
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
            drawOrnateFocusFrame(canvas, w, h, false);
        }
        super.onDraw(canvas);
    }

    /** TV top-nav tab: a clear rounded ornate box like the cards —
     *  dark fill with a strong gold frame when idle, glowing rich
     *  gold with a bright frame and cream text when focused, so the
     *  selected tab is unmistakable from across the room. */
    private void drawNavPlaque(Canvas canvas, float w, float h) {
        boolean hot = isFocused() || isPressed();
        float m = dp(1.5f);
        float r = dp(10);
        scratchRect.set(m, m, w - m, h - m);
        android.graphics.RectF box = scratchRect;
        if (hot) {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dp(5f));
            stroke.setColor(Color.parseColor("#FFC400"));
            stroke.setAlpha(130);
            scratchRect.set(dp(0.5f), dp(0.5f), w - dp(0.5f), h - dp(0.5f));
            canvas.drawRoundRect(scratchRect, r, r, stroke);
            scratchRect.set(m, m, w - m, h - m);
            stroke.setAlpha(255);
            fill.setShader(grad(Color.parseColor("#D9A41C"), Color.parseColor("#8A5A00"), h));
        } else {
            fill.setShader(grad(Color.parseColor("#2E2412"), Color.parseColor("#171208"), h));
        }
        canvas.drawRoundRect(box, r, r, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(dp(hot ? 2.5f : 2f));
        stroke.setColor(Color.parseColor(hot ? "#FFE27A" : "#C49A45"));
        canvas.drawRoundRect(box, r, r, stroke);
        float im = dp(5);
        if (w > dp(64) && h > dp(30)) {
            inner.setStyle(Paint.Style.STROKE);
            inner.setStrokeWidth(Math.max(1f, dp(0.8f)));
            inner.setColor(Color.parseColor(hot ? "#FFE9A8" : "#7A5F24"));
            inner.setAlpha(hot ? 210 : 230);
            scratchRect.set(im, im, w - im, h - im);
            canvas.drawRoundRect(scratchRect, dp(7), dp(7), inner);
            scratchRect.set(m, m, w - m, h - m);
        }
        if (w > dp(130)) {
            inner.setColor(Color.parseColor(hot ? "#FFF3C4" : "#D9B45B"));
            inner.setAlpha(hot ? 220 : 180);
            float sr = Math.min(dp(6), h * 0.16f);
            star(canvas, dp(15), h / 2f, sr, inner);
            star(canvas, w - dp(15), h / 2f, sr, inner);
        }
    }

    /** Phone plaque: same ornate gold identity as the receiver, but a
     *  clearly visible rounded box (the pointed TV plaque blended into
     *  the phone background) and a beautiful gold pressed state with
     *  cream text instead of black. TV drawing is untouched. */
    private void drawPhonePlaque(Canvas canvas, float w, float h) {
        boolean hot = isFocused() || isPressed() || isSelected();
        float m = dp(1.5f);
        float r = dp(10);
        scratchRect.set(m, m, w - m, h - m);
        android.graphics.RectF box = scratchRect;
        if (hot) {
            // soft outer glow
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dp(4f));
            stroke.setColor(Color.parseColor("#FFC400"));
            stroke.setAlpha(110);
            scratchRect.set(dp(0.5f), dp(0.5f), w - dp(0.5f), h - dp(0.5f));
            canvas.drawRoundRect(scratchRect, r, r, stroke);
            scratchRect.set(m, m, w - m, h - m);
            stroke.setAlpha(255);
            fill.setShader(grad(Color.parseColor("#C98F12"), Color.parseColor("#7A4D00"), h));
        } else {
            fill.setShader(grad(Color.parseColor("#2A2113"), Color.parseColor("#14100A"), h));
        }
        canvas.drawRoundRect(box, r, r, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(dp(hot ? 2f : 1.5f));
        stroke.setColor(Color.parseColor(hot ? "#FFE27A" : "#C49A45"));
        canvas.drawRoundRect(box, r, r, stroke);
        // inner engraved gold line, as on the receiver
        float im = dp(5);
        if (w > dp(70) && h > dp(30)) {
            inner.setStyle(Paint.Style.STROKE);
            inner.setStrokeWidth(Math.max(1f, dp(0.8f)));
            inner.setColor(Color.parseColor(hot ? "#FFE9A8" : "#6B551F"));
            inner.setAlpha(hot ? 200 : 220);
            scratchRect.set(im, im, w - im, h - im);
            canvas.drawRoundRect(scratchRect, dp(7), dp(7), inner);
            scratchRect.set(m, m, w - m, h - m);
        }
        // small eight-point stars near the ends, as on the receiver
        if (w > dp(150)) {
            inner.setColor(Color.parseColor(hot ? "#FFF3C4" : "#D9B45B"));
            inner.setAlpha(hot ? 220 : 180);
            float sr = Math.min(dp(7), h * 0.18f);
            star(canvas, dp(18), h / 2f, sr, inner);
            star(canvas, w - dp(18), h / 2f, sr, inner);
        }
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        applyTextColor();
        boolean hot = isFocused() || isPressed();
        if (!phone || hot != lastHot) invalidate();
        lastHot = hot;
        updateTicker();
    }
}
