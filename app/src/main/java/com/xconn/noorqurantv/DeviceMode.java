package com.xconn.noorqurantv;

import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.hardware.input.InputManager;
import android.view.InputDevice;

/**
 * Automatic device detection (v1.10.4): TV/receiver vs phone.
 *
 * Rule, in order:
 * 1. TV wins unconditionally when the system says so: UiModeManager
 *    UI_MODE_TYPE_TELEVISION or the leanback feature. A receiver such
 *    as Forever X-CYBER therefore always keeps the exact TV layout,
 *    even if its firmware falsely declares a touchscreen.
 * 2. Otherwise the device is a phone/tablet (touch layout) only when
 *    it really has touch input: touchscreen feature AND a real
 *    touchscreen input device (or telephony, which receivers lack),
 *    plus a hand-held form factor signal (portrait display or
 *    telephony; smallest width only sizes tablet grids). A landscape TV box with a fake
 *    touchscreen feature but no touch input device stays TV.
 * 3. Everything else (no touch) is TV.
 *
 * Tablets (smallest width >= 600dp with real touch) use the touch
 * layout with more grid columns; see columns().
 */
public final class DeviceMode {
    private DeviceMode() {}

    private static Boolean cachedPhone = null;

    public static boolean isPhone(Context c) {
        if (cachedPhone != null) return cachedPhone;
        boolean phone = detect(c);
        cachedPhone = phone;
        return phone;
    }

    private static boolean detect(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            // 1) TV signals are decisive.
            UiModeManager uiMode = (UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
            if (uiMode != null
                    && uiMode.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION)
                return false;
            if (pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK))
                return false;
            // 2) Real touch is required for the phone layout.
            if (!pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN))
                return false;
            boolean telephony = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
            if (!telephony && !hasTouchscreenInput(c))
                return false; // fake-touch receiver / TV box
            Configuration cfg = c.getResources().getConfiguration();
            boolean portrait = cfg.orientation == Configuration.ORIENTATION_PORTRAIT;
            // Hand-held form factor: a real phone (telephony, any
            // orientation) or a touch device held portrait. A
            // landscape box/display is treated as TV even if it
            // claims touch, so a receiver can never flip to phone.
            return telephony || portrait;
        } catch (Exception e) {
            return false; // on any doubt keep the proven TV layout
        }
    }

    private static boolean hasTouchscreenInput(Context c) {
        try {
            InputManager im = (InputManager) c.getSystemService(Context.INPUT_SERVICE);
            if (im == null) return false;
            for (int id : im.getInputDeviceIds()) {
                InputDevice d = im.getInputDevice(id);
                if (d != null && (d.getSources() & InputDevice.SOURCE_TOUCHSCREEN)
                        == InputDevice.SOURCE_TOUCHSCREEN)
                    return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    /** Grid columns: TV count unchanged; fewer, larger cells on phone. */
    public static int columns(Context c, int tvCols) {
        if (!isPhone(c)) return tvCols;
        int sw = c.getResources().getConfiguration().smallestScreenWidthDp;
        boolean tablet = sw >= 600;
        if (tvCols >= 8) return tablet ? 5 : 3;
        if (tvCols >= 6) return tablet ? 4 : 3;
        if (tvCols >= 5) return tablet ? 3 : 2;
        if (tvCols >= 4) return tablet ? 3 : 2;
        return tvCols;
    }
}
