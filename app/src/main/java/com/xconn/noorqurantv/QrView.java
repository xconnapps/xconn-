package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;

import java.util.EnumMap;
import java.util.Map;

/**
 * QR barcode drawn directly on canvas (v1.10.15, Ali: the barcode
 * did not show on his receiver). The previous path rendered a
 * Bitmap into an ImageView; on some receiver firmwares that image
 * silently never appeared. Drawing the modules as plain black
 * rectangles on white has no bitmap allocation, no image scaling
 * and no hardware-acceleration size limit, so the barcode always
 * shows. Generation itself is the vendored ZXing encoder, tested
 * on the computer for both contents (37 and 33 modules).
 */
public class QrView extends View {
    private final Paint black = new Paint();
    private final Paint white = new Paint();
    private ByteMatrix matrix;
    private boolean failed = false;

    public QrView(Context c, String content) {
        super(c);
        black.setColor(Color.BLACK);
        black.setStyle(Paint.Style.FILL);
        white.setColor(Color.WHITE);
        white.setStyle(Paint.Style.FILL);
        setBackgroundColor(Color.WHITE);
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            if (content == null || content.isEmpty()) throw new IllegalArgumentException("empty");
            QRCode qr = Encoder.encode(content, ErrorCorrectionLevel.M, hints);
            matrix = qr.getMatrix();
            if (matrix == null || matrix.getWidth() <= 0) throw new IllegalStateException("no matrix");
        } catch (Throwable t) {
            failed = true;
            try { CrashLog.record(c, "توليد الباركود", t); } catch (Throwable ignored) {}
        }
    }

    public boolean failed() { return failed || matrix == null; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawRect(0, 0, w, h, white);
        if (failed || matrix == null) return;
        int quiet = 4;
        int modules = matrix.getWidth() + quiet * 2;
        float cell = Math.min(w, h) / (float) modules;
        float ox = (w - cell * modules) / 2f;
        float oy = (h - cell * modules) / 2f;
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                if (matrix.get(x, y) == 1) {
                    float left = ox + (x + quiet) * cell;
                    float top = oy + (y + quiet) * cell;
                    // +1px overlap avoids hairline gaps between modules
                    canvas.drawRect(left, top, left + cell + 1f, top + cell + 1f, black);
                }
            }
        }
    }
}
