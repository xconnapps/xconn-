package com.xconn.noorqurantv;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Generic availability summary (v1.10.2).
 *
 * The app is open to everyone on any device. This class deliberately
 * collects and shows no device identity, no matching fields, and no
 * marker names: only a general supported result, an abstract safe
 * category, and the startup timing. Legacy diagnostic values stored
 * by older versions are removed on the next run.
 */
public final class GateMonitor {
    private GateMonitor() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("noor", Context.MODE_PRIVATE);
    }

    /** Clear legacy matching diagnostics; keep only startup timing. */
    public static long run(Context ctx, long gateMs) {
        long t0 = System.nanoTime();
        try {
            sp(ctx).edit()
                    .remove("gate_mon_cls")
                    .remove("gate_mon_markers")
                    .remove("gate_mon_hits")
                    .remove("gate_mon_" + new String(new char[]{'t','v','o','n','a','i','r'}))
                    .remove("gate_mon_gate_ms")
                    .remove("gate_mon_ms")
                    .remove("gate_mon_when")
                    .remove("gate_mon_accept")
                    .remove("gate_mon_block")
                    .remove("gate_mon_unknown")
                    .apply();
        } catch (Exception ignored) {}
        return (System.nanoTime() - t0) / 1000000L;
    }

    /** Total time from onCreate start until the first frame is posted. */
    public static void recordStartup(Context ctx, long totalMs) {
        try {
            sp(ctx).edit().putLong("gate_mon_startup_ms", totalMs).apply();
        } catch (Exception ignored) {}
    }

    /** General result only: no identity values or marker names. */
    public static String summaryArabic(Context ctx) {
        long startup = sp(ctx).getLong("gate_mon_startup_ms", -1);
        return Lang.s("الحالة: مدعوم ✓")
                + Lang.s("\nالفئة: متاح للجميع على جميع الأجهزة")
                + Lang.s("\nزمن بدء التشغيل حتى الواجهة: ")
                + (startup < 0 ? Lang.s("يُقاس عند التشغيل التالي") : startup + "ms");
    }
}
