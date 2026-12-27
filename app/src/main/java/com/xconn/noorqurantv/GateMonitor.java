package com.xconn.noorqurantv;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Stage-1 protection-unification monitor (v1.9, test only).
 *
 * Observation and local logging ONLY: this class never blocks, allows,
 * or otherwise changes app behaviour. Guard.check remains the sole gate,
 * exactly as in v1.8.2. The monitor collects system identity categories,
 * classifies the device under the approved future policy (explicit block
 * before acceptance; unknown blocked only after this monitoring stage
 * proves legitimate xcyber variants; TV OnAir is a supporting signal
 * only and never opens the app by itself), stores the result locally,
 * and renders a secret-free diagnostic summary for Settings.
 *
 * A native (NDK/arm) gate is deferred: the current build environment
 * has no Android NDK, and shipping a native library without a trusted
 * Android toolchain risks ABI/compatibility failures on the receiver.
 * Re-evaluate when an NDK and real-device testing are available.
 */
public final class GateMonitor {
    private GateMonitor() {}

    public static final int ACCEPT = 0;
    public static final int EXPLICIT_BLOCK = 1;
    public static final int UNKNOWN = 2;

    // Marker words, XOR+Base64 protected like the rest of Guard.
    private static final String M_XCONN = "Ir9GrVA=";
    private static final String M_XCYBER = "Ir9QoVsY";
    private static final String M_ACECONN = "O79MoFEEvw==";
    private static final String M_ACECON = "O79MoFEE";
    private static final String M_TVONAIR = "LqpGrV8Dow==";
    private static final String[] BLOCK_MARKERS = {"Pb1TolI=", "MrlbrA="};

    private static final String[] FIELD_NAMES = {
            "MANUFACTURER", "BRAND", "MODEL", "DEVICE", "PRODUCT",
            "HARDWARE", "FINGERPRINT", "DISPLAY", "BOARD", "ID"};

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("noor", Context.MODE_PRIVATE);
    }

    private static boolean has(String normValue, String encMarker) {
        return normValue.contains(Guard.norm(Guard.s(encMarker)));
    }

    /**
     * TV OnAir tag via legitimate public APIs only: the visible label of
     * a launcher app, or the tag appearing in system identity values.
     * The label may change, break, or disappear, so this is supporting
     * evidence only.
     */
    private static boolean tvOnAirSeen(Context ctx, List<String> identity) {
        for (String v : identity) if (has(Guard.norm(v), M_TVONAIR)) return true;
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
            if (apps != null) {
                for (ResolveInfo ri : apps) {
                    try {
                        CharSequence label = ri.loadLabel(pm);
                        if (label != null && has(Guard.norm(label.toString()), M_TVONAIR))
                            return true;
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Run one monitoring pass and persist it. Returns elapsed ms.
     * gateMs is the measured duration of the existing Guard.check, kept
     * as the before/after startup baseline.
     */
    public static long run(Context ctx, long gateMs) {
        long t0 = System.nanoTime();
        try {
            List<String> identity = Guard.identityValues();
            String[] build = {Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE,
                    Build.PRODUCT, Build.HARDWARE, Build.FINGERPRINT, Build.DISPLAY,
                    Build.BOARD, Build.ID};

            boolean xconn = false, xcyber = false, aceconn = false, blocked = false;
            List<String> hits = new ArrayList<>();
            for (int i = 0; i < build.length; i++) {
                if (build[i] == null) continue;
                String n = Guard.norm(build[i]);
                if (has(n, M_XCYBER)) { xcyber = true; hits.add(FIELD_NAMES[i] + ":xcyber"); }
                else if (has(n, M_XCONN)) { xconn = true; hits.add(FIELD_NAMES[i] + ":xconn"); }
                if (has(n, M_ACECONN) || has(n, M_ACECON)) {
                    aceconn = true; hits.add(FIELD_NAMES[i] + ":aceconn");
                }
                for (String bm : BLOCK_MARKERS) {
                    if (has(n, bm)) { blocked = true; hits.add(FIELD_NAMES[i] + ":حجب-صريح"); }
                }
            }
            // System-property identity values beyond the Build fields.
            for (String v : identity) {
                String n = Guard.norm(v);
                if (has(n, M_XCYBER)) xcyber = true;
                if (has(n, M_XCONN)) xconn = true;
                if (has(n, M_ACECONN) || has(n, M_ACECON)) aceconn = true;
                for (String bm : BLOCK_MARKERS) if (has(n, bm)) blocked = true;
            }

            boolean tvOnAir = tvOnAirSeen(ctx, identity);

            // Approved future policy, classification only:
            // explicit block first; acceptance requires xcyber-family
            // identity (xconn/xcyber as today); aceconn alone and
            // TV OnAir alone never accept.
            int cls = blocked ? EXPLICIT_BLOCK
                    : (xcyber || xconn) ? ACCEPT : UNKNOWN;

            long ms = (System.nanoTime() - t0) / 1000000L;
            SharedPreferences p = sp(ctx);
            String countKey = cls == ACCEPT ? "gate_mon_accept"
                    : cls == EXPLICIT_BLOCK ? "gate_mon_block" : "gate_mon_unknown";
            StringBuilder markerText = new StringBuilder();
            if (xcyber) markerText.append("xcyber ");
            if (xconn) markerText.append("xconn ");
            if (aceconn) markerText.append("aceconn ");
            if (tvOnAir) markerText.append("TV-OnAir ");
            if (blocked) markerText.append("حجب-صريح ");
            if (markerText.length() == 0) markerText.append("لا علامات معروفة");
            StringBuilder hitText = new StringBuilder();
            for (String h : hits) {
                if (hitText.length() > 0) hitText.append("، ");
                hitText.append(h);
            }
            if (hitText.length() == 0) hitText.append("لا تطابق في حقول Build");
            p.edit()
                    .putInt("gate_mon_cls", cls)
                    .putString("gate_mon_markers", markerText.toString().trim())
                    .putString("gate_mon_hits", hitText.toString())
                    .putBoolean("gate_mon_tvonair", tvOnAir)
                    .putLong("gate_mon_gate_ms", gateMs)
                    .putLong("gate_mon_ms", ms)
                    .putLong("gate_mon_when", System.currentTimeMillis())
                    .putInt(countKey, p.getInt(countKey, 0) + 1)
                    .apply();
            return ms;
        } catch (Exception e) {
            return (System.nanoTime() - t0) / 1000000L;
        }
    }

    /** Total time from onCreate start until the first frame is posted. */
    public static void recordStartup(Context ctx, long totalMs) {
        try {
            sp(ctx).edit().putLong("gate_mon_startup_ms", totalMs).apply();
        } catch (Exception ignored) {}
    }

    private static String clsArabic(int cls) {
        return cls == ACCEPT ? "قبول (هوية xcyber)"
                : cls == EXPLICIT_BLOCK ? "حجب صريح"
                : "مجهول (لا هوية xcyber)";
    }

    /** Secret-free diagnostic summary Ali can photograph from Settings. */
    public static String summaryArabic(Context ctx) {
        SharedPreferences p = sp(ctx);
        String when = "-";
        long w = p.getLong("gate_mon_when", 0);
        if (w > 0) {
            try {
                when = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(w));
            } catch (Exception ignored) {}
        }
        String abi = "-";
        try {
            if (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0)
                abi = Build.SUPPORTED_ABIS[0];
        } catch (Exception ignored) {}
        long startup = p.getLong("gate_mon_startup_ms", -1);
        return "وضع المراقبة فقط (1.9 اختبار): لا يغيّر الحظر الحالي إطلاقًا."
                + "\nالتصنيف: " + clsArabic(p.getInt("gate_mon_cls", UNKNOWN))
                + "\nالعلامات المرصودة: " + p.getString("gate_mon_markers", "-")
                + "\nحقول الهوية المطابقة: " + p.getString("gate_mon_hits", "-")
                + "\nوسم TV OnAir: " + (p.getBoolean("gate_mon_tvonair", false)
                        ? "مرصود (إشارة مساندة فقط)" : "غير مرصود")
                + "\nالموديل: " + (Build.MODEL == null ? "-" : Build.MODEL)
                + " | أندرويد: " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ") | المعمارية: " + abi
                + "\nزمن فحص البوابة الحالية: " + p.getLong("gate_mon_gate_ms", -1) + "ms"
                + " | زمن طبقة المراقبة: " + p.getLong("gate_mon_ms", -1) + "ms"
                + "\nزمن بدء التشغيل حتى الواجهة: "
                + (startup < 0 ? "يُقاس عند التشغيل التالي" : startup + "ms")
                + "\nسجل التصنيفات: قبول " + p.getInt("gate_mon_accept", 0)
                + " | حجب صريح " + p.getInt("gate_mon_block", 0)
                + " | مجهول " + p.getInt("gate_mon_unknown", 0)
                + "\nآخر رصد: " + when;
    }
}
