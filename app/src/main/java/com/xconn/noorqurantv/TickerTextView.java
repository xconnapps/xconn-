package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.SystemClock;
import android.util.TypedValue;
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
 */
public class TickerTextView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler();
    private String text = "";
    private float textWidth = 0;
    private float speedPxPerSec;
    private long startAt = 0;
    private boolean running = false;
    private boolean rtl = true;

    private final Runnable frame = new Runnable() {
        @Override public void run() {
            // v1.10.11: was 60fps forever while attached, even when
            // the window was hidden or the text fitted statically.
            try {
                if (!running) return;
                invalidate();
                if (needsScroll()) handler.postDelayed(this, 33);
            } catch (Throwable t) { running = false; }
        }
    };
    private boolean needsScroll() {
        int w = getWidth();
        return w > 0 && textWidth > w - Ui.dp(getContext(), 20);
    }
    private void restartFrame() {
        handler.removeCallbacks(frame);
        if (running && getWindowVisibility() == VISIBLE) handler.post(frame);
    }

    public TickerTextView(Context ctx, float sp, int color) {
        super(ctx);
        // v1.10.4: popup dua/verse ticker in Amiri Quran (mushaf face),
        // +15% because its glyphs sit small in the thin strip.
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp * 1.15f,
                ctx.getResources().getDisplayMetrics()));
        paint.setColor(color);
        paint.setTypeface(Fonts.quranBold(ctx));
        paint.setShadowLayer(3f, 0f, 1f, 0xCC000000);
        speedPxPerSec = Ui.dp(ctx, 42); // slow default; Prefs overrides
        rtl = Lang.rtl(ctx);
    }

    public void setSpeedDpPerSec(int dpPerSec) {
        speedPxPerSec = Ui.dp(getContext(), dpPerSec);
        startAt = SystemClock.uptimeMillis();
    }

    public void setTickerText(String s) {
        String v = s == null ? "" : s.replace('\n', ' ').trim();
        if (v.equals(text)) return;
        text = v;
        textWidth = paint.measureText(text);
        startAt = SystemClock.uptimeMillis();
        invalidate();
        restartFrame();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        startAt = SystemClock.uptimeMillis();
        restartFrame();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) restartFrame();
        else handler.removeCallbacks(frame);
    }
    @Override protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility == VISIBLE) restartFrame();
        else handler.removeCallbacks(frame);
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        restartFrame();
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        handler.removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (text.isEmpty()) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0) return;
        // Amiri Quran's font metrics are far taller than its glyphs,
        // so centre visually (~0.35em below middle) instead of by
        // ascent/descent, which would push the text down and clip
        // tashkeel in the thin strip.
        float baseline = h / 2f + paint.getTextSize() * 0.35f;
        int pad = Ui.dp(getContext(), 10);
        float avail = w - pad * 2;
        if (textWidth <= avail) {
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(text, w / 2f, baseline, paint);
            return;
        }
        // Language may switch while the strip is on screen: adopt the
        // new direction immediately and restart the cycle from the
        // sentence start.
        boolean nowRtl = Lang.rtl(getContext());
        if (nowRtl != rtl) {
            rtl = nowRtl;
            startAt = SystemClock.uptimeMillis();
        }
        // Scroll: hold, travel revealing the rest, hold, loop.
        float distance = textWidth - avail + Ui.dp(getContext(), 70);
        long travelMs = (long) (distance / Math.max(1f, speedPxPerSec) * 1000f);
        long holdStart = 1000, holdEnd = 700;
        long cycle = holdStart + travelMs + holdEnd;
        long t = (SystemClock.uptimeMillis() - startAt) % Math.max(1, cycle);
        float shift;
        if (t < holdStart) shift = 0;
        else if (t < holdStart + travelMs) shift = distance * (t - holdStart) / (float) travelMs;
        else shift = distance;
        canvas.save();
        canvas.clipRect(0, 0, w, h);
        if (rtl) {
            // Arabic: start at the right edge, travel rightwards.
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(text, w - pad + shift, baseline, paint);
        } else {
            // English/French: start at the left edge, travel
            // leftwards — reading progresses left to right.
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(text, pad - shift, baseline, paint);
        }
        canvas.restore();
    }
}
