package com.xconn.noorqurantv;

import android.content.Context;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * v1.10.49 (Ali): adhan voice choice from Assabile's adhan page
 * (https://ar.assabile.com/adhan-call-prayer). The bundled catalog
 * (assets/adhan_catalog.tsv, generated from that page on
 * 2026-12-29) holds its 259 recordings de-duplicated to 210:
 * one recording per muezzin+place, keeping the best sound quality
 * (highest bitrate, complete recordings preferred), plus every
 * distinct unknown-muezzin recording. Audio streams from
 * media.assabile.com like the reciters do; the chosen voice is
 * also downloaded into the app cache so the prayer adhan works
 * offline, and the bundled Haram adhan remains the last fallback.
 */
public final class AdhanVoices {
    private AdhanVoices() {}

    public static final String BUNDLED = "bundled";
    public static final String DEFAULT_ID = "a54"; // Muhammad Ramadan Saad, Haram, 128 kbps

    public static final class Voice {
        public String id, name, place, url;
        public int durationSec, kbps;
        public String label() {
            String n = name == null || name.isEmpty()
                    ? Lang.s("مؤذن غير معروف") : name;
            StringBuilder sb = new StringBuilder(n);
            if (place != null && !place.isEmpty()) sb.append(" - ").append(place);
            sb.append(" (").append(durationSec / 60).append(':');
            int s = durationSec % 60;
            if (s < 10) sb.append('0');
            sb.append(s);
            if (kbps > 0) sb.append("، ").append(kbps).append(" kbps");
            sb.append(')');
            return sb.toString();
        }
    }

    private static List<Voice> catalog;

    public static synchronized List<Voice> catalog(Context ctx) {
        if (catalog != null) return catalog;
        List<Voice> out = new ArrayList<>();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(
                    ctx.getAssets().open("adhan_catalog.tsv"), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 6) continue;
                Voice v = new Voice();
                v.id = p[0]; v.name = p[1]; v.place = p[2];
                try { v.durationSec = Integer.parseInt(p[3]); } catch (Exception e) { v.durationSec = 0; }
                try { v.kbps = Integer.parseInt(p[4]); } catch (Exception e) { v.kbps = 0; }
                v.url = p[5];
                out.add(v);
            }
        } catch (Throwable ignored) {
        } finally {
            if (br != null) try { br.close(); } catch (Throwable ignored) {}
        }
        catalog = out;
        return out;
    }

    public static Voice byId(Context ctx, String id) {
        if (id == null || BUNDLED.equals(id)) return null;
        for (Voice v : catalog(ctx)) if (id.equals(v.id)) return v;
        return null;
    }

    public static Voice selected(Context ctx) {
        return byId(ctx, Prefs.adhanVoiceId(ctx));
    }

    public static String selectedLabel(Context ctx) {
        Voice v = selected(ctx);
        return v == null ? Lang.s("أذان الحرم المكي (المدمج)") : v.label();
    }

    private static File cacheFile(Context ctx, Voice v) {
        File dir = new File(ctx.getCacheDir(), "adhan");
        return new File(dir, v.id + ".mp3");
    }

    /** Downloaded copy of the chosen voice, or null. */
    public static File cachedFile(Context ctx, Voice v) {
        if (v == null) return null;
        File f = cacheFile(ctx, v);
        return f.isFile() && f.length() > 10000 ? f : null;
    }

    private static volatile boolean downloading = false;

    /** Download the chosen voice into the cache in the background
     *  so the prayer adhan does not depend on the network. */
    public static void ensureCached(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        final Voice v = selected(app);
        if (v == null || cachedFile(app, v) != null || downloading) return;
        downloading = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try { download(app, v); }
                catch (Throwable ignored) {
                } finally { downloading = false; }
            }
        }, "adhan-cache").start();
    }

    private static void download(Context ctx, Voice v) throws Exception {
        File f = cacheFile(ctx, v);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        File tmp = new File(dir, v.id + ".part");
        HttpURLConnection conn = (HttpURLConnection) new URL(v.url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        InputStream in = null;
        FileOutputStream out = null;
        try {
            in = conn.getInputStream();
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) {}
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            conn.disconnect();
        }
        if (tmp.length() > 10000) {
            if (f.exists()) f.delete();
            tmp.renameTo(f);
        } else tmp.delete();
    }
}
