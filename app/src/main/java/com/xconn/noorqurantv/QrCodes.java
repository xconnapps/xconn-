package com.xconn.noorqurantv;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;

import java.util.EnumMap;
import java.util.Map;

/**
 * Offline QR generation (v1.10.4) using the vendored ZXing core encoder
 * subset under com.google.zxing (Apache License 2.0; see
 * docs/THIRD-PARTY-NOTICES.md). No network is used: both the download
 * QR and the dynamic phone-pairing QR are generated on the receiver.
 */
public final class QrCodes {
    private QrCodes() {}

    /** Renders content as a black-on-white QR bitmap with a quiet zone. */
    public static Bitmap bitmap(String content, int sizePx) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            if (content == null || content.isEmpty()) return null;
            // v1.10.12: cap the bitmap — a high-density receiver
            // must not allocate an oversized QR image (OOM /
            // too-large-bitmap draw failure on weak boxes).
            sizePx = Math.max(96, Math.min(sizePx, 512));
            QRCode qr = Encoder.encode(content, ErrorCorrectionLevel.M, hints);
            ByteMatrix m = qr.getMatrix();
            int quiet = 4;
            int modules = m.getWidth() + quiet * 2;
            int scale = Math.max(1, sizePx / modules);
            int dim = modules * scale;
            int[] pixels = new int[dim * dim];
            for (int y = 0; y < dim; y++) {
                int my = y / scale - quiet;
                for (int x = 0; x < dim; x++) {
                    int mx = x / scale - quiet;
                    boolean dark = mx >= 0 && my >= 0 && mx < m.getWidth() && my < m.getHeight()
                            && m.get(mx, my) == 1;
                    pixels[y * dim + x] = dark ? Color.BLACK : Color.WHITE;
                }
            }
            Bitmap bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.RGB_565);
            bmp.setPixels(pixels, 0, dim, 0, 0, dim, dim);
            return bmp;
        } catch (Throwable e) {
            // Never let QR generation close the app (v1.10.10).
            return null;
        }
    }
}
