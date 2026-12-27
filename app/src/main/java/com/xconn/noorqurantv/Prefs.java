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
        if (city != null) return city; // manual selection always wins
        Data.City weather = WeatherCityProvider.cityFromWeatherApp(c);
        if (weather != null) return weather;
        return Data.suggestedCityForTimezone(TimeZone.getDefault().getID());
    }
    public static void setCity(Context c, Data.City city) {
        sp(c).edit().putString("city", city.serialize()).putBoolean("city_confirmed", true).apply();
    }
    public static int method(Context c) { return sp(c).getInt("method", 0); } // 0 UmmAlQura
    public static void setMethod(Context c, int m) { sp(c).edit().putInt("method", m).apply(); }
    public static boolean hanafi(Context c) { return sp(c).getBoolean("hanafi", false); }
    public static void setHanafi(Context c, boolean v) { sp(c).edit().putBoolean("hanafi", v).apply(); }
    public static int offset(Context c, int prayer) { return sp(c).getInt("offset_" + prayer, 0); }
    public static void setOffset(Context c, int prayer, int v) { sp(c).edit().putInt("offset_" + prayer, v).apply(); }

    public static boolean animationOn(Context c) { return sp(c).getBoolean("animation_on", true); }
    public static boolean verseOn(Context c) { return sp(c).getBoolean("verse_on", true); }
    public static boolean duaOn(Context c) { return sp(c).getBoolean("dua_on", true); }
    public static boolean prayerOn(Context c) { return sp(c).getBoolean("prayer_on", true); }
    public static boolean prayerPreOn(Context c) { return sp(c).getBoolean("prayer_pre_on", true); }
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
    // Duas/adhkar popup scheduling: 0 = specific daily time, 1 = every interval.
    public static int duaMode(Context c) { return sp(c).getInt("dua_mode", 0); }
    public static int duaIntervalMin(Context c) {
        int v = sp(c).getInt("dua_interval_min", 30);
        return (v == 5 || v == 10 || v == 15 || v == 30 || v == 60) ? v : 30;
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
    // News-ticker scroll speed: 0 slow, 1 medium (default), 2 fast.
    public static int tickerSpeedMode(Context c) {
        int v = sp(c).getInt("ticker_speed_mode", 1);
        return (v >= 0 && v <= 2) ? v : 1;
    }
    public static int tickerSpeedDp(Context c) {
        int m = tickerSpeedMode(c);
        return m == 0 ? 42 : m == 2 ? 115 : 72;
    }
    public static boolean ramadanOn(Context c) { return ramadanFreqMode(c) != 3; }
    // Ramadan popup frequency: 0 auto (smart), 1 daily at set time, 2 interval, 3 off.
    // Default auto; a legacy ramadan_on=false migrates to off.
    public static int ramadanFreqMode(Context c) {
        if (sp(c).contains("ramadan_freq_mode")) {
            int v = sp(c).getInt("ramadan_freq_mode", 0);
            return (v >= 0 && v <= 3) ? v : 0;
        }
        return sp(c).getBoolean("ramadan_on", true) ? 0 : 3;
    }
    public static int ramadanDailyHour(Context c) { return sp(c).getInt("ramadan_daily_h", 20); }
    public static int ramadanDailyMin(Context c) { return sp(c).getInt("ramadan_daily_m", 0); }
    public static int ramadanIntervalMin(Context c) {
        int v = sp(c).getInt("ramadan_interval_min", 60);
        return (v == 10 || v == 15 || v == 30 || v == 60) ? v : 60;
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
    public static String weatherStatus(Context c) { return sp(c).getString("weather_status", ""); }
    public static void setWeatherStatus(Context c, String s) { sp(c).edit().putString("weather_status", s).apply(); }
    public static void setBool(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    public static void setInt(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }


    // v1.8 additions
    public static boolean makkahOn(Context c) { return sp(c).getBoolean("makkah_on", true); }
    public static boolean madinahOn(Context c) { return sp(c).getBoolean("madinah_on", true); }
    public static boolean verseDuaPopupOn(Context c) { return sp(c).getBoolean("verse_dua_popup_on", true); }
    public static boolean miniPlayerOn(Context c) { return sp(c).getBoolean("mini_player_on", true); }
    public static String citySource(Context c) { return sp(c).getString("city_source", ""); }
    public static void setCitySource(Context c, String s) { sp(c).edit().putString("city_source", s).apply(); }
    // Resume position per recitation+surah (ms), saved while playing.
    public static int resumePosition(Context c, String code, int surah) {
        return sp(c).getInt("resume_" + code + "_" + surah, 0);
    }
    public static void setResumePosition(Context c, String code, int surah, int ms) {
        sp(c).edit().putInt("resume_" + code + "_" + surah, Math.max(0, ms)).apply();
    }
    public static void clearResumePosition(Context c, String code, int surah) {
        sp(c).edit().remove("resume_" + code + "_" + surah).apply();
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
