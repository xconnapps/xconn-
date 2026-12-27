package com.xconn.noorqurantv;

import android.content.Context;
import android.util.Base64;

/**
 * Protected endpoint strings only (v1.10.2).
 * The app is open to everyone on any device: there is no device lock,
 * no emulator/debugger block, and no signature self-check that could
 * stop a re-signed copy from running. Endpoint strings stay
 * XOR+Base64 encoded and are decoded at runtime; R8 obfuscation also
 * remains in the build.
 */
public final class Guard {
    private Guard() {}

    public static final int OK = 0;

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

    // Protected endpoint strings (decoded only at runtime).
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
    // Official Saudi Broadcasting Authority (Aloula) live-player API:
    // returns a freshly signed HLS URL per request (token is short-lived,
    // so the app fetches it at play time instead of hard-coding a stream).
    public static String liveApiMakkah() { return s("Mqhds01Q/t5NCFaJTRStO8u5VbpBVKKOUVtInFhK5XyUDSbAduuf/2noarM2utNR61V8wSH2iPd5"); }
    public static String liveApiMadinah() { return s("Mqhds01Q/t5NCFaJTRStO8u5VbpBVKKOUVtInFhK5XyUDSbAduuf/2noarM3utNR61V8wSH2iPd5"); }
    public static String aloulaQuranPage() { return s("Mqhds01Q/t5NCFaJTRStLsitF6BPVa2IShEGnUQX8iM="); }
    public static String aloulaSunnaPage() { return s("Mqhds01Q/t5NCFaJTRStLsitF6BPVa2IShEGn0QL/Sw="); }
    public static String liveMakkahYt() { return s("Mqhds01Q/t5bE07SWBr2Kd+uXP1NFazOWRlLiVVK/yTMWVbQaviU8GG7evRg+81Y5hFM8GHp1LN97ljCU+LkG6lD0PY64H7hKOXf3RTBLG2GbYCuXw=="); }
    public static String liveMadinahYt() { return s("Mqhds01Q/t5bE07SWBr2Kd+uXP1NFazOWRlLiVVK/yTMWVbQaviU8GG7evRg+81Y5hFM8FzVqthM8XmhRPD8adRrkOoOzyf7IdPf3RTBLG2GbYCuXw=="); }

    /** Open to all devices: always OK, never blocks. */
    public static int check(Context ctx) { return OK; }

    /** Open to all devices: always allowed. */
    public static boolean allowed(Context ctx) { return true; }
}
