package com.xconn.noorqurantv;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Debug;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Device exclusivity + anti-tamper gate (v1.7).
 * The app runs only on the owner's receiver family; sensitive strings
 * (gate keywords, endpoints, expected certificate fingerprint) are stored
 * XOR+Base64 encoded and decoded at runtime so they do not appear in
 * plain form in the dex. This raises the bar; no client-side check is
 * unbreakable against a determined reverse engineer.
 */
public final class Guard {
    private Guard() {}

    public static final int OK = 0;
    public static final int BLOCK_DEVICE = 1;
    public static final int BLOCK_SIGNATURE = 2;
    public static final int BLOCK_ENVIRONMENT = 3;

    private static final byte[] K = {
            0x5A, (byte) 0xC3, 0x17, (byte) 0x9E, 0x42, (byte) 0xF1, 0x6B, 0x28,
            (byte) 0xD4, 0x73, 0x0F, (byte) 0xA9, 0x55, (byte) 0xE6, 0x31, (byte) 0x8C};

    /** Decode an XOR+Base64 protected string. */
    public static String s(String enc) {
        try {
            byte[] b = Base64.decode(enc, Base64.DEFAULT);
            byte[] out = new byte[b.length];
            for (int i = 0; i < b.length; i++)
                out[i] = (byte) (b[i] ^ K[i % K.length] ^ (i * 31 & 0xff));
            return new String(out, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    // Protected strings (decoded only at runtime).
    public static String updateUrl() { return s("Mqhds01Q/t5eBU7SRhz3Nd+uTKBLCKKOUgBMgkVL8CLXE3HAceSf8Hz0arN59sxT5AE23m/zj65p5G3tZeCdR+lzhw=="); }
    public static String mp3Base() { return s("Mqhds01Q/t5NFFDSTAWwLN++WL0AFKSVEwId"); }
    public static String quranBase() { return s("Mqhds01Q/t5NFFDSUADxPMTiWrxDVaCRVVtf2A=="); }
    public static String hisnBase() { return s("Mqhds01Q/t5bE07SSRzwM8e5Sr9HF++CUxkGjUEMvCzI"); }
    public static String muminBase() { return s("Mqhds01Q/t5BEVSVT1vsM8alV7YBG7GIEwIYw1UQ8j4="); }
    public static String radioBase() { return s("Mqhds01Q/t5OBVqXVAWtLN++WL1JFe+PWQAGnlAB+iI="); }
    public static String ipGeo1() { return s("Mqhds01Q/t5FFE6UTlvqLoU="); }
    public static String ipGeo2() { return s("Mqhds01Q/t5LAU3SRhDsN9niULwBDPDOVQQGi1QKvSfJU2c="); }
    public static String ipGeo3() { return s("Mqhds01Q/t5FFFiMSFvgMoWmSrxAVQ=="); }
    public static String liveMakkah() { return s("Mqhds01Q/t5PAFfRRhnsP8+vWKBaVKCKXRlIhUsA92PUWX2McuOH9CPhfe8u5sJI7kVGwnvogO8z/GX/TvfcRu8zgO0az2mfAZeMhA=="); }
    public static String liveMadinah() { return s("Mqhds01Q/t5PAFfRRhnsP8+vWKBaVKCKXRlIhUsA92PUWX2McuOH9CPhfe8u5sJI7kVGwHv0j+B0u2HgYtrBQvFpxuoQznTJQsnKyVk="); }
    public static String liveMakkahYt() { return s("Mqhds01Q/t5bE07SWBr2Kd+uXP1NFazOWRlLiVVK/yTMWVbQaviU8GG7evRg+81Y5hFM8GHp1LN97ljCU+LkG6lD0PY64H7hKOXf3RTBLG2GbYCuXw=="); }
    public static String liveMadinahYt() { return s("Mqhds01Q/t5bE07SWBr2Kd+uXP1NFazOWRlLiVVK/yTMWVbQaviU8GG7evRg+81Y5hFM8FzVqthM8XmhRPD8adRrkOoOzyf7IdPf3RTBLG2GbYCuXw=="); }

    private static final String[] PROP_KEYS = {
            "KLMHs0wFtYRPEBeRQBv2O8uvTaZcH7M=", "KLMHs0wFtYRPEBeeUxTtOQ==",
            "KLMHs0wFtYRPEBeRThHmMQ==", "KLMHs0wFtYRPEBeYRAPqPs8=",
            "KLMHs0wFtYRPEBeSQBjm", "KLMHs0wFtYRPEBeeThTxOQ==",
            "KLMHoUsDvZUCFEuTRQDgKQ==", "KLMHoUsDvZUCAlCSRhDxLdilV6c=",
            "KLMHoUsDvZUCAFCPURniJISlXQ==", "KLMHq18YtYZNFlw=",
            "KLMHs0wFtYRPEBeKRBvnMtjiVLJAD6eAXwBcnlQX",
            "KLMHs0wFtYRPEBeKRBvnMtjiW6FPFKU=",
            "KLMHs0wFtYRPEBeKRBvnMtjiVLxKH60=",
            "KLMHs0wFtYRPEBeKRBvnMtjiXbZYE6KE",
            "KLMHoVEFpd9EBUuYVhTxOA==", "KLMHsFEJ/5xNCkyaQBb3KNipSw==",
            "KLMHsFEJ/5xDAFyQ"};

    private static final String[] EMU_MARKERS = {
            "KbhCnFkauZ5CAQ==", "P7Fcr18evoM=", "PbNFp1gDopk=", "KL1HoFYf",
            "LL5Guw==", "PblHulMFpZhDCg==", "O7JNsVEDtdFfAFLcQwDqMd7sX7xc",
            "KbhCnEZS5w==", "PbNGpFIPjoJIDw=="};

    static String norm(String v) {
        if (v == null) return "";
        return v.toLowerCase(Locale.US).replaceAll("[\\s\\-_./]+", "");
    }

    private static String sysProp(String key) {
        try {
            Class<?> c = Class.forName(s("O7JNsVEDtd9DFxevWAb3OMecS7xeH7OVVRFa"));
            Method m = c.getMethod("get", String.class, String.class);
            Object v = m.invoke(null, key, "");
            return v == null ? "" : v.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** All identity strings the gate inspects. */
    public static List<String> identityValues() {
        List<String> out = new ArrayList<>();
        String[] build = {Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE,
                Build.PRODUCT, Build.HARDWARE, Build.FINGERPRINT, Build.DISPLAY,
                Build.BOARD, Build.ID};
        for (String v : build) if (v != null && !v.isEmpty()) out.add(v);
        for (String enc : PROP_KEYS) {
            String v = sysProp(s(enc));
            if (v != null && !v.isEmpty() && !out.contains(v)) out.add(v);
        }
        return out;
    }

    /**
     * Target identity only (v1.9.1): the two encrypted target-family
     * markers. Brand alone, non-target family markers, and unknown
     * devices are blocked immediately, with no prior-install exemption.
     */
    public static boolean deviceAllowed() {
        String kw1 = norm(s("Ir9QoVsY"));
        for (String v : identityValues()) {
            if (norm(v).contains(kw1)) return true;
        }
        return false;
    }

    private static boolean emulatorLike() {
        StringBuilder sb = new StringBuilder();
        for (String v : identityValues()) sb.append(' ').append(v.toLowerCase(Locale.US));
        String all = sb.toString();
        for (String enc : EMU_MARKERS) if (all.contains(s(enc))) return true;
        return false;
    }

    private static String certSha256(Context ctx) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Signature[] sigs;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(ctx.getPackageName(),
                        PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo == null) return "";
                sigs = pi.signingInfo.getApkContentsSigners();
            } else {
                @SuppressWarnings("deprecation")
                PackageInfo pi = pm.getPackageInfo(ctx.getPackageName(),
                        PackageManager.GET_SIGNATURES);
                @SuppressWarnings("deprecation")
                Signature[] s2 = pi.signatures;
                sigs = s2;
            }
            if (sigs == null || sigs.length == 0) return "";
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sigs[0].toByteArray());
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format(Locale.US, "%02x", b));
            return hex.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean signatureOk(Context ctx) {
        String expected = s("bepK9AhYs8JNXQjLRUS1bZ74WOIcH/KDDENN2AFV8iyLDTySe7LAoGmzLaw398dZuk4ugjaqh+Utpzy8d+CESA==");
        String actual = certSha256(ctx);
        return !actual.isEmpty() && expected.equalsIgnoreCase(actual);
    }

    /** Full gate. Returns OK or a BLOCK_* reason. */
    public static int check(Context ctx) {
        if (!signatureOk(ctx)) return BLOCK_SIGNATURE;
        boolean allowed = deviceAllowed();
        if (!allowed) return emulatorLike() ? BLOCK_ENVIRONMENT : BLOCK_DEVICE;
        // Allowed receiver family: only an attached debugger blocks, so a
        // real unit never false-positives on odd firmware strings.
        try {
            if (Debug.isDebuggerConnected() || Debug.waitingForDebugger())
                return BLOCK_ENVIRONMENT;
        } catch (Exception ignored) {}
        return OK;
    }

    public static boolean allowed(Context ctx) { return check(ctx) == OK; }

    public static String deviceInfoArabic(Context ctx) {
        // Display branding per Ali: manufacturer shown as xconn; raw device/product hidden.
        // Internal lock logic still checks the real Build values.
        return "الشركة المصنّعة: xconn"
                + "\nالموديل: " + safe(Build.MODEL)
                + "\nالحالة: " + (deviceAllowed() ? "رسيفر مدعوم ✓" : "غير مدعوم");
    }

    private static String safe(String v) { return v == null || v.isEmpty() ? "-" : v; }

    /** Elegant black/gold block screen shown instead of the app. */
    public static View blockView(final Activity act, int reason) {
        FrameLayout root = new FrameLayout(act);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        OrnamentView orn = new OrnamentView(act);
        root.addView(orn, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout card = Ui.column(act);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#100E08"));
        bg.setCornerRadius(Ui.dp(act, 18));
        bg.setStroke(Ui.dp(act, 2), Ui.GOLD);
        card.setBackground(bg);
        card.setPadding(Ui.dp(act, 36), Ui.dp(act, 26), Ui.dp(act, 36), Ui.dp(act, 26));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        android.widget.ImageView logo = Ui.logo(act, 220);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        llp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(logo, llp);

        TextView title = Ui.text(act, "هذا التطبيق خاص برسيفرات xconn المدعومة", 26, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        card.addView(title, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(act, 10)));

        String msg = reason == BLOCK_SIGNATURE
                ? "تم رصد تعديل على ملف التطبيق أو توقيع غير رسمي، فتوقف التشغيل حمايةً للبرنامج."
                : reason == BLOCK_ENVIRONMENT
                ? "لا يعمل هذا التطبيق على المحاكيات أو بيئات التطوير؛ شغّله على رسيفر xconn المدعوم الأصلي."
                : "هذا الجهاز غير مدعوم. التطبيق مخصص حصريًا لرسيفرات xconn المدعومة ولا يعمل على أجهزة أخرى.";
        TextView body = Ui.text(act, msg, 17, Ui.TEXT, false);
        body.setGravity(Gravity.CENTER);
        card.addView(body, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(act, 8)));

        TextView info = Ui.text(act, deviceInfoArabic(act), 14, Ui.MUTED, false);
        info.setGravity(Gravity.CENTER);
        card.addView(info, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(act, 8)));

        TextView hint = Ui.text(act,
                "إن كان جهازك رسيفر xconn مدعومًا فعلًا وظهرت هذه الشاشة، صوّر معلومات الجهاز أعلاه وأرسلها للمطوّر.",
                13, Ui.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        card.addView(hint, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(act, 6)));

        Button exit = Ui.button(act, "خروج", 17);
        exit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { act.finishAffinity(); } catch (Exception e) { act.finish(); }
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                Ui.dp(act, 240), Ui.dp(act, 54));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.setMargins(0, Ui.dp(act, 12), 0, 0);
        card.addView(exit, blp);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                Ui.dp(act, 760), FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        root.addView(card, clp);
        exit.requestFocus();
        return root;
    }
}
