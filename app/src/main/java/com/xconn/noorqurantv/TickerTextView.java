package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.View;

/**
 * News-ticker text (v1.8.1): a single line that scrolls horizontally
 * like a TV news channel ticker. Direction follows the UI language
 * (v1.10.7, Ali): Arabic reads right-to-left (sentence start at the
 * right edge, text travels rightwards revealing the rest), while
 * English/French read left-to-right (sentence start at the left
 * edge, text travels leftwards revealing the rest) — the exact
 * mirror. Holds briefly at both ends and loops. Short text that
 * fits is shown static, centred. Any Arabic original inside the
 * text keeps its own right-to-left shaping via bidi rendering.
 *
 * v1.10.12 (Ali: the top strip moved in jerks, not smoothly):
 * motion is now driven by Choreographer vsync callbacks and the
 * position is computed from the frame's actual timestamp, so
 * steps are small, regular and frame-rate independent. All
 * metrics (text width, distance, cycle, baseline, padding) are
 * cached and recomputed only when text/size/speed changes —
 * onDraw does no measuring, no layout, no allocation and no
 * preference reads. Only this thin strip redraws, so CPU stays
 * low and the self-closing fix is not undone.
 */
public class TickerTextView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String text = "";
    private float textWidth = 0;
    private float speedPxPerSec;
    private boolean running = false;
    private boolean rtl = true;
    // Cached metrics (recomputed on text/size/speed change only).
    private float padPx, availPx, distancePx, baselinePx;
    private long travelMs = 1, cycleMs = 1;
    private boolean scrollNeeded = false;
    private long startNanos = 0;
    private long lastFrameNanos = 0;
    private boolean framePosted = false;
    private static final long HOLD_START_MS = 1000, HOLD_END_MS = 700;

    private final Choreographer.FrameCallback frameCallback =
            new Choreographer.FrameCallback() {
                @Override public void doFrame(long frameTimeNanos) {
                    framePosted = false;
                    try {
                        if (!running || !scrollNeeded
                                || getWindowVisibility() != VISIBLE
                                || getVisibility() != VISIBLE) return;
                        lastFrameNanos = frameTimeNanos;
                        invalidate();
                        postFrame();
                    } catch (Throwable t) { running = false; }
                }
            };

    private void postFrame() {
        if (framePosted || !running || !scrollNeeded) return;
        framePosted = true;
        try { Choreographer.getInstance().postFrameCallback(frameCallback); }
        catch (Throwable t) { framePosted = false; }
    }
    private void stopFrames() {
        framePosted = false;
        try { Choreographer.getInstance().removeFrameCallback(frameCallback); }
        catch (Throwable ignored) {}
    }
    private void restartFrame() {
        stopFrames();
        startNanos = SystemClock.uptimeMillis() * 1000000L;
        lastFrameNanos = startNanos;
        if (running && getWindowVisibility() == VISIBLE) {
            invalidate();
            postFrame();
        }
    }
    private void recompute() {
        int w = getWidth(), h = getHeight();
        padPx = Ui.dp(getContext(), 10);
        availPx = Math.max(0, w - padPx * 2);
        baselinePx = h / 2f + paint.getTextSize() * 0.35f;
        scrollNeeded = w > 0 && textWidth > availPx;
        distancePx = Math.max(0, textWidth - availPx + Ui.dp(getContext(), 70));
        travelMs = Math.max(1, (long) (distancePx
                / Math.max(1f, speedPxPerSec) * 1000f));
        cycleMs = HOLD_START_MS + travelMs + HOLD_END_MS;
    }

    public TickerTextView(Context ctx, float sp, int color) {
        super(ctx);
        // v1.10.4: popup dua/verse ticker in Amiri Quran (mushaf face),
        // +15% because its glyphs sit small in the thin strip.
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp * 1.15f,
                ctx.getResources().getDisplayMetrics()));
        paint.setColor(color);
        paint.setTypeface(Fonts.quranBold(ctx));
        paint.setShadowLayer(1.5f, 0f, 1f, 0xCC000000);
        // Subpixel positioning: fractional shifts render smoothly
        // instead of snapping to whole pixels each frame.
        paint.setSubpixelText(true);
        paint.setLinearText(true);
        speedPxPerSec = Ui.dp(ctx, 42); // slow default; Prefs overrides
        rtl = Lang.rtl(ctx);
    }

    public void setSpeedDpPerSec(int dpPerSec) {
        speedPxPerSec = Ui.dp(getContext(), dpPerSec);
        recompute();
        restartFrame();
    }

    public void setTickerText(String s) {
        String v = s == null ? "" : s.replace('\n', ' ').trim();
        if (v.equals(text)) return;
        text = v;
        rtl = Lang.rtl(getContext());
        textWidth = paint.measureText(text);
        recompute();
        restartFrame();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        rtl = Lang.rtl(getContext());
        recompute();
        restartFrame();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) { recompute(); restartFrame(); }
        else stopFrames();
    }
    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility == VISIBLE) { recompute(); restartFrame(); }
        else stopFrames();
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        recompute();
        restartFrame();
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        stopFrames();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (text.isEmpty()) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (!scrollNeeded) {
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(text, w / 2f, baselinePx, paint);
            return;
        }
        // Position from actual elapsed time (frame timestamp), not
        // from counting frames: a dropped frame advances the text
        // by exactly the time that passed — no jerk, no drift.
        long nowNanos = lastFrameNanos > 0 ? lastFrameNanos
                : SystemClock.uptimeMillis() * 1000000L;
        long t = ((nowNanos - startNanos) / 1000000L) % cycleMs;
        if (t < 0) t += cycleMs;
        float shift;
        if (t < HOLD_START_MS) shift = 0;
        else if (t < HOLD_START_MS + travelMs)
            shift = distancePx * (t - HOLD_START_MS) / (float) travelMs;
        else shift = distancePx;
        canvas.save();
        canvas.clipRect(0, 0, w, h);
        if (rtl) {
            // Arabic: start at the right edge, travel rightwards.
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(text, w - padPx + shift, baselinePx, paint);
        } else {
            // English/French: start at the left edge, travel
            // leftwards — reading progresses left to right.
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(text, padPx - shift, baselinePx, paint);
        }
        canvas.restore();
    }
}
