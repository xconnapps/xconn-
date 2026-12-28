package com.xconn.noorqurantv;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * In-app online auto-update (v1.6).
 *
 * The app checks update.json on the public GitHub repo (raw URL, with a
 * cache-busting query) at every launch, on returning to the home
 * screen, periodically while open, and manually from Settings.
 * When a newer versionCode is published, MainActivity shows an ornamental
 * dialog with the full Arabic changelog; «تحديث الآن» downloads the APK
 * from the GitHub Release asset URL inside the app (progress + cancel,
 * SHA-256 verified when the metadata provides one) and launches the
 * Android package installer. Installing over the current app requires the
 * SAME signing key for every release — see README «التحديثات».
 */
public final class Updater {
    private Updater() {}

    public static final String UPDATE_JSON_URL = Guard.updateUrl();
    /** Minimum gap between automatic fetches triggered by returning
     *  home / resuming, so navigation cannot hammer the network.
     *  A fresh launch always checks regardless of this gap. */
    public static final long AUTO_CHECK_MIN_GAP_MS = 60L * 1000; // 1 minute
    /** Periodic automatic check while the app stays open/foreground. */
    public static final long AUTO_CHECK_PERIODIC_MS = 15L * 60 * 1000; // 15 minutes
    /** «لاحقًا» snoozes the same version for a day (manual check overrides). */
    public static final long SNOOZE_MS = 24L * 60 * 60 * 1000;

    public static final class Info {
        public int versionCode;
        public String versionName = "";
        public String apkUrl = "";
        public String sha256 = "";
        public boolean mandatory = false;
        public String releaseDate = "";
        public String notesAr = "";
        public String notesEn = "";
        public String notesFr = "";
        public final List<String> changelogAr = new ArrayList<>();
        public final List<String> changelogEn = new ArrayList<>();
        public final List<String> changelogFr = new ArrayList<>();
        public String notes() {
            String l = Lang.current();
            if (Lang.EN.equals(l) && !notesEn.isEmpty()) return notesEn;
            if (Lang.FR.equals(l) && !notesFr.isEmpty()) return notesFr;
            return notesAr;
        }
        public List<String> changelog() {
            String l = Lang.current();
            if (Lang.EN.equals(l) && !changelogEn.isEmpty()) return changelogEn;
            if (Lang.FR.equals(l) && !changelogFr.isEmpty()) return changelogFr;
            return changelogAr;
        }
    }

    public interface ProgressListener { void onProgress(int percent, long done, long total); }

    // ---------- preferences ----------
    private static SharedPreferences sp(Context c) { return Prefs.sp(c); }
    public static boolean autoOn(Context c) { return sp(c).getBoolean("update_auto_on", true); }
    public static void setAutoOn(Context c, boolean v) { sp(c).edit().putBoolean("update_auto_on", v).apply(); }
    public static long lastCheck(Context c) { return sp(c).getLong("update_last_check", 0); }
    public static String lastStatus(Context c) { return sp(c).getString("update_last_status", ""); }
    public static void recordCheck(Context c, String statusAr) {
        sp(c).edit().putLong("update_last_check", System.currentTimeMillis())
                .putString("update_last_status", statusAr).apply();
    }
    public static int skippedVersion(Context c) { return sp(c).getInt("update_skipped_version", 0); }
    public static void setSkippedVersion(Context c, int v) {
        sp(c).edit().putInt("update_skipped_version", v).apply();
    }
    public static void snooze(Context c, int versionCode) {
        sp(c).edit().putInt("update_snoozed_version", versionCode)
                .putLong("update_snooze_until", System.currentTimeMillis() + SNOOZE_MS).apply();
    }
    /** True when an automatic (non-manual) prompt for this version should stay hidden. */
    public static boolean isSuppressed(Context c, Info info) {
        if (info.mandatory) return false;
        if (skippedVersion(c) == info.versionCode) return true;
        return sp(c).getInt("update_snoozed_version", 0) == info.versionCode
                && System.currentTimeMillis() < sp(c).getLong("update_snooze_until", 0);
    }
    public static boolean autoCheckDue(Context c) {
        return autoOn(c) && System.currentTimeMillis() - lastCheck(c) >= AUTO_CHECK_MIN_GAP_MS;
    }

    // ---------- current version ----------
    public static int currentVersionCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (PackageManager.NameNotFoundException e) { return 0; }
    }
    public static String currentVersionName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "" : pi.versionName;
        } catch (PackageManager.NameNotFoundException e) { return ""; }
    }
    public static String lastCheckLabel(Context c) {
        long t = lastCheck(c);
        if (t <= 0) return Lang.s("لم يتم التحقق بعد");
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(t));
    }

    private static void fillChangelog(JSONObject o, String key, List<String> out) {
        JSONArray arr = o.optJSONArray(key);
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty()) out.add(s);
        }
    }

    // ---------- fetch metadata ----------
    /** Blocking network call; run on a background thread. */
    public static Info fetch() throws Exception {
        String url = UPDATE_JSON_URL + "?t=" + System.currentTimeMillis();
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", "XconnNoorQuranTV-AndroidTV");
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("Cache-Control", "no-cache");
        try {
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        StringBuilder sb = new StringBuilder();
        BufferedReader br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), "UTF-8"));
        char[] buf = new char[8192];
        int n;
        while ((n = br.read(buf)) > 0) {
            sb.append(buf, 0, n);
            if (sb.length() > 1048576) throw new Exception("update metadata too large");
        }
        br.close();
        JSONObject o = new JSONObject(sb.toString());
        Info info = new Info();
        info.versionCode = o.optInt("versionCode", 0);
        info.versionName = o.optString("versionName", "");
        info.apkUrl = o.optString("apkUrl", "");
        info.sha256 = o.optString("sha256", "").trim().toLowerCase(Locale.US);
        info.mandatory = o.optBoolean("mandatory", false);
        info.releaseDate = o.optString("releaseDate", "");
        info.notesAr = o.optString("notesAr", "");
        info.notesEn = o.optString("notesEn", "");
        info.notesFr = o.optString("notesFr", "");
        fillChangelog(o, "changelogAr", info.changelogAr);
        fillChangelog(o, "changelogEn", info.changelogEn);
        fillChangelog(o, "changelogFr", info.changelogFr);
        if (info.versionCode <= 0 || info.apkUrl.isEmpty())
            throw new Exception(Lang.s("بيانات تحديث غير مكتملة"));
        return info;
        } finally { conn.disconnect(); }
    }

    // ---------- download ----------
    public static File updateFile(Context c) {
        File dir = new File(c.getCacheDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "update.apk");
    }

    /**
     * Blocking download to cache with progress + cancellation and SHA-256
     * verification when metadata provides a hash. Returns the APK file.
     */
    public static File download(Context c, Info info, ProgressListener listener,
                                AtomicBoolean cancelled) throws Exception {
        File out = updateFile(c);
        File tmp = new File(out.getParentFile(), "update.apk.part");
        HttpURLConnection conn = (HttpURLConnection) new URL(info.apkUrl).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "XconnNoorQuranTV-AndroidTV");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        long total = conn.getContentLength();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        InputStream in = conn.getInputStream();
        FileOutputStream fos = new FileOutputStream(tmp);
        byte[] buf = new byte[16384];
        long done = 0;
        int lastPercent = -1;
        try {
            int n;
            while ((n = in.read(buf)) != -1) {
                if (cancelled != null && cancelled.get()) {
                    fos.close(); in.close();
                    tmp.delete();
                    throw new Exception("cancelled");
                }
                fos.write(buf, 0, n);
                digest.update(buf, 0, n);
                done += n;
                if (listener != null && total > 0) {
                    int percent = (int) (done * 100 / total);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        listener.onProgress(percent, done, total);
                    }
                }
            }
            fos.flush();
        } finally {
            try { fos.close(); } catch (Exception ignored) {}
            try { in.close(); } catch (Exception ignored) {}
            conn.disconnect();
        }
        if (done < 50 * 1024) { tmp.delete(); throw new Exception(Lang.s("الملف المنزّل صغير جدًا")); }
        // Sanity: APK is a ZIP archive.
        FileInputStream head = new FileInputStream(tmp);
        int b0 = head.read(), b1 = head.read();
        head.close();
        if (b0 != 'P' || b1 != 'K') { tmp.delete(); throw new Exception(Lang.s("الملف المنزّل ليس حزمة APK صحيحة")); }
        if (info.sha256 != null && info.sha256.length() == 64) {
            String actual = toHex(digest.digest());
            if (!actual.equals(info.sha256)) {
                tmp.delete();
                throw new Exception(Lang.s("فشل التحقق من سلامة ملف التحديث (SHA-256)"));
            }
        }
        if (out.exists()) out.delete();
        if (!tmp.renameTo(out)) throw new Exception(Lang.s("تعذّر حفظ ملف التحديث"));
        if (listener != null) listener.onProgress(100, done, total > 0 ? total : done);
        return out;
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    /** True when a previously downloaded file already matches the metadata hash. */
    public static boolean cachedMatches(Context c, Info info) {
        File f = updateFile(c);
        if (!f.exists() || f.length() < 50 * 1024) return false;
        if (info.sha256 == null || info.sha256.length() != 64) return false;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) digest.update(buf, 0, n);
            in.close();
            return toHex(digest.digest()).equals(info.sha256);
        } catch (Exception e) { return false; }
    }

    // ---------- install ----------
    /** Android 8+: per-app "install unknown apps" permission. */
    public static boolean canInstall(Context c) {
        if (Build.VERSION.SDK_INT < 26) return true;
        try { return c.getPackageManager().canRequestPackageInstalls(); }
        catch (Exception e) { return false; }
    }

    public static Intent unknownSourcesSettingsIntent(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return i;
        }
        Intent i = new Intent(Settings.ACTION_SECURITY_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** Launch the system package installer for the downloaded APK. */
    public static void launchInstaller(Context c, File apk) {
        Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/update.apk");
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        c.startActivity(i);
    }
}
