package com.xconn.noorqurantv;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TimeZone;

public final class Prefs {
    private Prefs() {}
    public static SharedPreferences sp(Context c) { return c.getSharedPreferences("noor", Context.MODE_PRIVATE); }

    public static boolean cityConfirmed(Context c) { return sp(c).getBoolean("city_confirmed", false); }
    public static Data.City city(Context c) {
        Data.City city = Data.City.parse(sp(c).getString("city", null));
        if (city != null) return city; // manual/internet selection wins
        // v1.10.13: weather-app city sync deleted (Ali); city is
        // internet (IP) detection or manual choice only.
        return Data.suggestedCityForTimezone(TimeZone.getDefault().getID());
    }
    public static void setCity(Context c, Data.City city) {
        sp(c).edit().putString("city", city.serialize()).putBoolean("city_confirmed", true)
                .putLong("prayer_settings_ts", System.currentTimeMillis()).apply();
    }
    public static int method(Context c) { return sp(c).getInt("method", 0); } // 0 UmmAlQura
    public static void setMethod(Context c, int m) {
        sp(c).edit().putInt("method", m)
                .putLong("prayer_settings_ts", System.currentTimeMillis()).apply();
    }
    public static boolean hanafi(Context c) { return sp(c).getBoolean("hanafi", false); }
    public static void setHanafi(Context c, boolean v) {
        sp(c).edit().putBoolean("hanafi", v)
                .putLong("prayer_settings_ts", System.currentTimeMillis()).apply();
    }
    /** When city/method/Asr were last edited here (local sync, v1.10.4). */
    public static long prayerSettingsTs(Context c) {
        return sp(c).getLong("prayer_settings_ts", 0);
    }
    public static int offset(Context c, int prayer) { return sp(c).getInt("offset_" + prayer, 0); }
    public static void setOffset(Context c, int prayer, int v) { sp(c).edit().putInt("offset_" + prayer, v).apply(); }

    public static boolean animationOn(Context c) { return sp(c).getBoolean("animation_on", true); }
    public static boolean verseOn(Context c) { return sp(c).getBoolean("verse_on", true); }
    public static boolean duaOn(Context c) { return sp(c).getBoolean("dua_on", true); }
    public static boolean prayerOn(Context c) { return sp(c).getBoolean("prayer_on", true); }
    public static boolean prayerPreOn(Context c) { return sp(c).getBoolean("prayer_pre_on", true); }
    // v1.10.16 (Ali): adhan at prayer time + spoken "prayer is near"
    // 10 minutes before, independent saved sound options like Hisn.
    public static boolean adhanAudioOn(Context c) { return sp(c).getBoolean("adhan_audio_on", true); }
    // v1.10.49 (Ali): chosen adhan voice from Assabile's adhan
    // page (AdhanVoices catalog); "bundled" = the Haram recording
    // inside the app. Default is the page's best-quality Haram
    // voice; a choice the user saved is always preserved.
    public static String adhanVoiceId(Context c) {
        return sp(c).getString("adhan_voice_id", AdhanVoices.DEFAULT_ID);
    }
    public static void setAdhanVoiceId(Context c, String id) {
        sp(c).edit().putString("adhan_voice_id", id).apply();
    }
    public static boolean prayerPreVoiceOn(Context c) { return sp(c).getBoolean("prayer_pre_voice_on", true); }
    public static int prayerAudioVolumePercent(Context c) {
        int v = sp(c).getInt("prayer_audio_volume_percent", 65);
        return (v == 100 || v == 65 || v == 35 || v == 15 || v == 0) ? v : 65;
    }
    public static int verseHour(Context c) { return sp(c).getInt("verse_h", 7); }
    public static int verseMin(Context c) { return sp(c).getInt("verse_m", 0); }
    public static int duaHour(Context c) { return sp(c).getInt("dua_h", 19); }
    public static int duaMin(Context c) { return sp(c).getInt("dua_m", 0); }
    public static boolean adhkarMorningOn(Context c) { return sp(c).getBoolean("adhkar_morning_on", true); }
    public static boolean adhkarEveningOn(Context c) { return sp(c).getBoolean("adhkar_evening_on", true); }
    public static int adhkarMorningHour(Context c) { return sp(c).getInt("adhkar_morning_h", 6); }
    public static int adhkarMorningMin(Context c) { return sp(c).getInt("adhkar_morning_m", 45); }
    public static int adhkarEveningHour(Context c) { return sp(c).getInt("adhkar_evening_h", 17); }
    public static int adhkarEveningMin(Context c) { return sp(c).getInt("adhkar_evening_m", 45); }
    // Duas/adhkar popup scheduling: 0 = specific daily time, 1 = every
    // interval. v1.10.13 (Ali): default is every 10 minutes; a mode/
    // interval the user saved themselves is always preserved.
    public static int duaMode(Context c) {
        if (sp(c).contains("dua_mode")) {
            int v = sp(c).getInt("dua_mode", 1);
            return (v == 0 || v == 1) ? v : 1;
        }
        return 1;
    }
    public static int duaIntervalMin(Context c) {
        int v = sp(c).getInt("dua_interval_min", 10);
        return (v == 5 || v == 10 || v == 15 || v == 30 || v == 60) ? v : 10;
    }
    public static long duaIntervalNext(Context c) { return sp(c).getLong("dua_interval_next", 0); }
    public static void setDuaIntervalNext(Context c, long when) {
        sp(c).edit().putLong("dua_interval_next", when).apply();
    }
    // Popup auto-dismiss duration in seconds (default 20).
    public static int popupDurationSec(Context c) {
        int v = sp(c).getInt("popup_duration_sec", 20);
        return (v == 10 || v == 20 || v == 30 || v == 60) ? v : 20;
    }
    // Ticker popup opacity percent 30..100, default 55 (very faint, v1.8.1).
    // New key so the old 92% side-card default does not carry over.
    public static int popupOpacity(Context c) {
        int v = sp(c).getInt("popup_opacity_v2", 55);
        return Math.max(30, Math.min(100, v));
    }
    // News-ticker scroll speed: 0 slow (default since v1.10.6, Ali's
    // request), 1 medium, 2 fast. A speed the user explicitly saved
    // in Settings is respected; only the unset default became slow.
    public static int tickerSpeedMode(Context c) {
        int v = sp(c).getInt("ticker_speed_mode", 0);
        return (v >= 0 && v <= 2) ? v : 0;
    }
    public static int tickerSpeedDp(Context c) {
        int m = tickerSpeedMode(c);
        return m == 0 ? 42 : m == 2 ? 115 : 72;
    }
    public static boolean ramadanOn(Context c) { return ramadanFreqMode(c) != 3 && sp(c).getBoolean("ramadan_popup_on", true); }
    // Ramadan popup frequency: 0 auto (smart), 1 daily at set time, 2
    // interval, 3 off. v1.10.13 (Ali): default interval every 10
    // minutes; a saved user choice (or legacy off) is preserved.
    public static int ramadanFreqMode(Context c) {
        if (sp(c).contains("ramadan_freq_mode")) {
            int v = sp(c).getInt("ramadan_freq_mode", 2);
            return (v >= 0 && v <= 3) ? v : 2;
        }
        return sp(c).getBoolean("ramadan_on", true) ? 2 : 3;
    }
    public static int ramadanDailyHour(Context c) { return sp(c).getInt("ramadan_daily_h", 20); }
    public static int ramadanDailyMin(Context c) { return sp(c).getInt("ramadan_daily_m", 0); }
    public static int ramadanIntervalMin(Context c) {
        int v = sp(c).getInt("ramadan_interval_min", 10);
        return (v == 10 || v == 15 || v == 30 || v == 60) ? v : 10;
    }
    public static long ramadanIntervalNext(Context c) { return sp(c).getLong("ramadan_interval_next", 0); }
    public static void setRamadanIntervalNext(Context c, long when) {
        sp(c).edit().putLong("ramadan_interval_next", when).apply();
    }
    // Popup audio (Hisn dua / test): on by default at medium volume, per
    // Ali's request. Volume is relative to the player, never system volume.
    public static boolean popupAudioOn(Context c) { return sp(c).getBoolean("popup_audio_on", true); }
    public static int popupVolumePercent(Context c) {
        int v = sp(c).getInt("popup_volume_percent", 65);
        return (v == 100 || v == 65 || v == 35 || v == 15 || v == 0) ? v : 65;
    }
    // Hisn al-Muslim rotating popup content (enabled by default).
    public static boolean hisnPopupOn(Context c) { return sp(c).getBoolean("hisn_popup_on", true); }
    // v1.10.40 (Ali): every popup type controlled on its own
    // in Settings — on/off, appearance interval and display
    // duration, each saved separately. Defaults keep the
    // equal rotation: each type every 40 minutes, staggered
    // 10 minutes apart, 20 seconds on screen.
    public static boolean duaVariedOn(Context c) { return sp(c).getBoolean("dua_varied_on", true); }
    public static int popupIntervalMin(Context c, String key) {
        int v = sp(c).getInt("popup_interval_" + key, 40);
        return (v == 10 || v == 15 || v == 30 || v == 40 || v == 60 || v == 120) ? v : 40;
    }
    public static int popupDurationSecType(Context c, String key) {
        int v = sp(c).getInt("popup_duration_" + key, 0);
        return (v == 10 || v == 20 || v == 30 || v == 60) ? v : popupDurationSec(c);
    }
    public static long popupNext(Context c, String key) {
        return sp(c).getLong("popup_next_" + key, 0);
    }
    public static void setPopupNext(Context c, String key, long when) {
        sp(c).edit().putLong("popup_next_" + key, when).apply();
    }
    public static int prayerPreMin(Context c) {
        int v = sp(c).getInt("prayer_pre_min", 10);
        return (v == 5 || v == 10 || v == 15 || v == 30) ? v : 10;
    }
    public static int hisnChapter(Context c) {
        int v = sp(c).getInt("hisn_chapter", 1);
        return (v >= 1 && v <= 132) ? v : 1;
    }
    public static int hisnItemIndex(Context c) { return Math.max(0, sp(c).getInt("hisn_item_index", 0)); }
    public static void setHisnPosition(Context c, int chapter, int itemIndex) {
        sp(c).edit().putInt("hisn_chapter", chapter).putInt("hisn_item_index", itemIndex).apply();
    }
    public static int ramadanAdjust(Context c) {
        int v = sp(c).getInt("ramadan_adjust", 0);
        return Math.max(-1, Math.min(1, v));
    }
    public static void setBool(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    public static void setInt(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }


    // v1.8 additions
    public static boolean makkahOn(Context c) { return sp(c).getBoolean("makkah_on", true); }
    public static boolean madinahOn(Context c) { return sp(c).getBoolean("madinah_on", true); }
    public static boolean verseDuaPopupOn(Context c) { return sp(c).getBoolean("verse_dua_popup_on", true); }
    public static boolean miniPlayerOn(Context c) { return sp(c).getBoolean("mini_player_on", true); }
    // v1.10.12 (Ali): dim while reading/playing + fullscreen
    // ayah tracking, both saved choices, default off.
    public static boolean playerFullscreenOn(Context c) { return sp(c).getBoolean("player_fullscreen_on", false); }
    // v1.10.50 (Ali): fullscreen nature background choice —
    // 0 off (old black fullscreen, default), 1 still nature
    // image, 2 nature video. Saved; ayahs sit in a transparent
    // list over it.
    public static int fsBgMode(Context c) {
        int v = sp(c).getInt("fs_bg_mode", 0);
        return (v >= 0 && v <= 2) ? v : 0;
    }
    public static void setFsBgMode(Context c, int v) {
        sp(c).edit().putInt("fs_bg_mode", (v >= 0 && v <= 2) ? v : 0).apply();
    }
    // v1.10.51 (Ali): rotating nature backgrounds — each
    // fullscreen entry starts from the next scene, so it is
    // not the same video/photo every time.
    public static int fsBgNextIndex(Context c, int count) {
        int v = sp(c).getInt("fs_bg_index", 0);
        sp(c).edit().putInt("fs_bg_index", v + 1).apply();
        return count > 0 ? ((v % count) + count) % count : 0;
    }
    // v1.10.25 test (Ali): voice-recognition tracking, an extra option
    // beside timing tracking; default off, mic permission asked only
    // when the user enables it in Settings.
    public static boolean voiceTrackingOn(Context c) { return sp(c).getBoolean("voice_tracking_on", false); }
    /** Tajweed colouring of the Qur'an text (Ali, v1.10.27): on
     *  by default as he asked for it, saved toggle in Settings. */
    public static boolean tajweedOn(Context c) { return sp(c).getBoolean("tajweed_on", true); }
    /** Reading-screen ayah font size (sp), user-adjustable, saved. */
    public static int readingFontSp(Context c) {
        int v = sp(c).getInt("reading_font_sp", 0);
        return v >= 16 && v <= 34 ? v : 0; // 0 = device default
    }
    public static void setReadingFontSp(Context c, int v) {
        sp(c).edit().putInt("reading_font_sp", v).apply();
    }
    public static String citySource(Context c) { return sp(c).getString("city_source", ""); }
    public static void setCitySource(Context c, String s) { sp(c).edit().putString("city_source", s).apply(); }
    // Resume position per recitation+surah (ms), saved while playing.
    // v1.10.4 local sync: every save/clear stamps resume_ts_...; a clear
    // keeps the timestamp as a tombstone so sync does not resurrect it.
    public static int resumePosition(Context c, String code, int surah) {
        return sp(c).getInt("resume_" + code + "_" + surah, 0);
    }
    public static void setResumePosition(Context c, String code, int surah, int ms) {
        sp(c).edit().putInt("resume_" + code + "_" + surah, Math.max(0, ms))
                .putLong("resume_ts_" + code + "_" + surah, System.currentTimeMillis())
                .apply();
    }
    public static void clearResumePosition(Context c, String code, int surah) {
        sp(c).edit().remove("resume_" + code + "_" + surah)
                .putLong("resume_ts_" + code + "_" + surah, System.currentTimeMillis())
                .apply();
    }

    // ---------- local phone↔TV link (v1.10.4) ----------
    public static String linkIp(Context c) { return sp(c).getString("link_ip", ""); }
    public static String linkToken(Context c) { return sp(c).getString("link_token", ""); }
    public static void setLink(Context c, String ip, String token) {
        sp(c).edit().putString("link_ip", ip).putString("link_token", token).apply();
    }
    public static void clearLink(Context c) {
        sp(c).edit().remove("link_token").apply();
    }
    /** Persistent identity of this phone on the screen link
     *  (v1.10.27 multi-phone: first connected controls, the rest
     *  follow; identity survives re-pairing). */
    public static String linkClientId(Context c) {
        String id = sp(c).getString("link_client_id", "");
        if (id.isEmpty()) {
            id = "phone-" + java.util.UUID.randomUUID().toString();
            sp(c).edit().putString("link_client_id", id).apply();
        }
        return id;
    }
    /** TV side: keep the link server running while the app is open. */
    public static boolean linkServerEnabled(Context c) {
        return sp(c).getBoolean("link_server_enabled", false);
    }
    public static void setLinkServerEnabled(Context c, boolean v) {
        sp(c).edit().putBoolean("link_server_enabled", v).apply();
    }
    public static String linkServerToken(Context c) {
        return sp(c).getString("link_server_token", "");
    }
    public static String linkServerPin(Context c) {
        return sp(c).getString("link_server_pin", "");
    }
    public static void setLinkServerCredentials(Context c, String token, String pin) {
        sp(c).edit().putString("link_server_token", token)
                .putString("link_server_pin", pin).apply();
    }
    public static void clearLinkServerCredentials(Context c) {
        sp(c).edit().remove("link_server_token").remove("link_server_pin").apply();
    }

    /** Snapshot of everything local sync exchanges (see SyncData rules). */
    public static SyncData.Payload syncPayload(Context c) {
        SyncData.Payload p = new SyncData.Payload();
        p.favorites.addAll(favorites(c));
        java.util.Map<String, ?> all = sp(c).getAll();
        for (String key : all.keySet()) {
            boolean tsKey = key.startsWith("resume_ts_");
            if (!tsKey && !key.startsWith("resume_")) continue;
            String rest = key.substring(tsKey ? "resume_ts_".length() : "resume_".length());
            int us = rest.lastIndexOf('_');
            if (us <= 0) continue;
            String code = rest.substring(0, us);
            int surah;
            try { surah = Integer.parseInt(rest.substring(us + 1)); }
            catch (NumberFormatException e) { continue; }
            String mapKey = code + "|" + surah;
            if (p.resume.containsKey(mapKey)) continue;
            Object msObj = all.get("resume_" + code + "_" + surah);
            Object tsObj = all.get("resume_ts_" + code + "_" + surah);
            int ms = msObj instanceof Integer ? (Integer) msObj : -1;
            long ts = tsObj instanceof Long ? (Long) tsObj : 0;
            if (ms <= 0 && ts == 0) continue; // nothing meaningful stored
            p.resume.put(mapKey, new SyncData.Resume(code, surah, ms <= 0 ? -1 : ms, ts));
        }
        String citySer = sp(c).getString("city", "");
        p.city = citySer == null ? "" : citySer;
        p.method = method(c);
        p.hanafi = hanafi(c);
        p.settingsTs = prayerSettingsTs(c);
        return p;
    }

    /** Apply a merged sync payload locally (favorites/resume/settings). */
    public static void applySyncPayload(Context c, SyncData.Payload p) {
        SharedPreferences.Editor e = sp(c).edit();
        e.putStringSet("favorites", new LinkedHashSet<>(p.favorites));
        for (SyncData.Resume r : p.resume.values()) {
            if (r.ms < 0) e.remove("resume_" + r.code + "_" + r.surah);
            else e.putInt("resume_" + r.code + "_" + r.surah, r.ms);
            if (r.ts > 0) e.putLong("resume_ts_" + r.code + "_" + r.surah, r.ts);
        }
        Data.City city = Data.City.parse(p.city);
        if (city != null) {
            e.putString("city", city.serialize()).putBoolean("city_confirmed", true);
        }
        e.putInt("method", p.method);
        e.putBoolean("hanafi", p.hanafi);
        e.putLong("prayer_settings_ts", p.settingsTs);
        e.apply();
    }

    public static Set<String> favorites(Context c) {
        return new LinkedHashSet<>(sp(c).getStringSet("favorites", new LinkedHashSet<String>()));
    }
    public static boolean isFavorite(Context c, String key) { return favorites(c).contains(key); }
    public static boolean toggleFavorite(Context c, String key) {
        Set<String> s = favorites(c);
        boolean added;
        if (s.contains(key)) { s.remove(key); added = false; } else { s.add(key); added = true; }
        sp(c).edit().putStringSet("favorites", s).apply();
        return added;
    }
    public static void addRecent(Context c, String entry) {
        String old = sp(c).getString("recent", "");
        StringBuilder sb = new StringBuilder(entry);
        if (old != null && !old.isEmpty()) {
            String[] parts = old.split("\n");
            int n = 0;
            for (String p : parts) {
                if (!p.equals(entry) && n < 9) { sb.append("\n").append(p); n++; }
            }
        }
        sp(c).edit().putString("recent", sb.toString()).apply();
    }
    public static String[] recent(Context c) {
        String r = sp(c).getString("recent", "");
        if (r == null || r.isEmpty()) return new String[0];
        return r.split("\n");
    }
    public static String lastRecitation(Context c) { return sp(c).getString("last_recitation", ""); }
    public static void setLastRecitation(Context c, String s) { sp(c).edit().putString("last_recitation", s).apply(); }
}
