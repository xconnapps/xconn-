package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.View;

/**
 * Player progress as a glowing line of light (v1.8): the light travels
 * from the right (start, RTL) toward a mushaf drawn at the left end, as
 * if the light is heading to the Quran. Focusable; D-pad left/right
 * seeks by 10 seconds, OK toggles play/pause via the listener.
 */
public class LightProgressView extends View {
    public interface Listener {
        void onSeekFraction(float fraction);
        void onTogglePlay();
    }
    private float fraction = 0f;
    private Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public LightProgressView(Context c) {
        super(c);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setContentDescription(Lang.s("تقدّم التلاوة - خط من النور يتجه إلى المصحف"));
    }
    public void setListener(Listener l) { listener = l; }
    public void setFraction(float f) {
        float nf = Math.max(0f, Math.min(1f, f));
        if (Math.abs(nf - fraction) > 0.0005f) { fraction = nf; invalidate(); }
    }
    public float fraction() { return fraction; }

    @Override protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect r) {
        super.onFocusChanged(gainFocus, direction, r); invalidate();
    }
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (listener != null) {
            // RTL: light moves right->left; LEFT advances, RIGHT goes back.
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) { listener.onSeekFraction(Math.min(1f, fraction + 0.02f)); return true; }
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) { listener.onSeekFraction(Math.max(0f, fraction - 0.02f)); return true; }
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) { listener.onTogglePlay(); return true; }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float mushafW = Ui.dp(getContext(), 54);
        float padR = Ui.dp(getContext(), 14);
        float startX = w - padR;                 // right = start
        float endX = mushafW + Ui.dp(getContext(), 10); // left = mushaf
        float y = h * 0.55f;
        float headX = startX - (startX - endX) * fraction;

        // faint full track
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Ui.dp(getContext(), 3));
        paint.setColor(Color.parseColor("#3A2F18"));
        canvas.drawLine(endX, y, startX, y, paint);

        // glowing travelled light (gradient + halo strokes)
        if (fraction > 0.001f) {
            LinearGradient grad = new LinearGradient(startX, y, headX, y,
                    new int[]{Color.parseColor("#8A6A1F"), Color.parseColor("#E8C97A"),
                            Color.parseColor("#FFF3C4")},
                    null, Shader.TileMode.CLAMP);
            paint.setShader(grad);
            paint.setStrokeWidth(Ui.dp(getContext(), 11));
            paint.setAlpha(46);
            canvas.drawLine(headX, y, startX, y, paint);
            paint.setStrokeWidth(Ui.dp(getContext(), 6));
            paint.setAlpha(110);
            canvas.drawLine(headX, y, startX, y, paint);
            paint.setStrokeWidth(Ui.dp(getContext(), 3));
            paint.setAlpha(255);
            canvas.drawLine(headX, y, startX, y, paint);
            paint.setShader(null);
        }
        // bright head orb with halo
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#FFD766"));
        paint.setAlpha(70);
        canvas.drawCircle(headX, y, Ui.dp(getContext(), 13), paint);
        paint.setAlpha(255);
        paint.setColor(Color.parseColor("#FFF6D8"));
        canvas.drawCircle(headX, y, Ui.dp(getContext(), 5), paint);

        drawMushaf(canvas, Ui.dp(getContext(), 4), y, mushafW, h);
        // focus ring
        if (isFocused()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 3));
            paint.setColor(Color.parseColor("#FFF8DC"));
            paint.setAlpha(255);
            canvas.drawRoundRect(new RectF(2, 2, w - 2, h - 2),
                    Ui.dp(getContext(), 10), Ui.dp(getContext(), 10), paint);
            paint.setAlpha(255);
        }
    }

    /** Small open mushaf on a rehal-like stand at the end of the light. */
    private void drawMushaf(Canvas canvas, float x, float cy, float w, int h) {
        float bookH = Math.min(h * 0.72f, Ui.dp(getContext(), 46));
        float top = cy - bookH / 2f, bottom = cy + bookH / 2f;
        float mid = x + w / 2f;
        // glow behind mushaf grows as light approaches
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#FFD766"));
        paint.setAlpha((int) (30 + 90 * fraction));
        canvas.drawCircle(mid, cy, w * 0.62f, paint);
        paint.setAlpha(255);
        // cover
        Path cover = new Path();
        cover.moveTo(x, top + bookH * 0.16f);
        cover.quadTo(mid, top - bookH * 0.06f, x + w, top + bookH * 0.16f);
        cover.lineTo(x + w, bottom);
        cover.quadTo(mid, bottom - bookH * 0.2f, x, bottom);
        cover.close();
        paint.setColor(Color.parseColor("#14532D"));
        canvas.drawPath(cover, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 2));
        paint.setColor(Ui.GOLD);
        canvas.drawPath(cover, paint);
        // pages
        float inset = Ui.dp(getContext(), 4);
        Path pages = new Path();
        pages.moveTo(x + inset, top + bookH * 0.2f);
        pages.quadTo(mid, top + bookH * 0.02f, x + w - inset, top + bookH * 0.2f);
        pages.lineTo(x + w - inset, bottom - inset);
        pages.quadTo(mid, bottom - bookH * 0.22f, x + inset, bottom - inset);
        pages.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#F7EFD8"));
        canvas.drawPath(pages, paint);
        // centre spine + text lines
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 1)));
        paint.setColor(Color.parseColor("#B08A2E"));
        canvas.drawLine(mid, top + bookH * 0.08f, mid, bottom - bookH * 0.16f, paint);
        paint.setColor(Color.parseColor("#C9B37E"));
        for (int i = 0; i < 3; i++) {
            float ly = top + bookH * (0.34f + i * 0.18f);
            canvas.drawLine(x + inset * 2, ly, mid - inset, ly - bookH * 0.04f, paint);
            canvas.drawLine(mid + inset, ly - bookH * 0.04f, x + w - inset * 2, ly, paint);
        }
        // gold medallion
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.GOLD);
        canvas.drawCircle(mid, cy, Ui.dp(getContext(), 4), paint);
    }
}
