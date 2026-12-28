package com.xconn.noorqurantv;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;

public final class Scheduler {
    private Scheduler() {}
    public static final String TYPE_VERSE = "verse";
    public static final String TYPE_DUA = "dua";
    public static final String TYPE_PRAYER_PRE = "prayer_pre";
    public static final String TYPE_PRAYER = "prayer";
    public static final String TYPE_SNOOZE = "snooze";
    public static final String TYPE_ADHKAR_MORNING = "adhkar_morning";
    public static final String TYPE_ADHKAR_EVENING = "adhkar_evening";
    public static final String TYPE_DUA_INTERVAL = "dua_interval";
    public static final String TYPE_RAMADAN = "ramadan";
    public static final String TYPE_MAKKAH = "makkah_prayer";
    public static final String TYPE_MADINAH = "madinah_prayer";

    private static PendingIntent pending(Context ctx, int code, String type, String title, String body) {
        return pending(ctx, code, type, title, body, null);
    }
    private static PendingIntent pending(Context ctx, int code, String type, String title, String body, String action) {
        return pending(ctx, code, type, title, body, action, 0);
    }
    private static PendingIntent pending(Context ctx, int code, String type, String title, String body,
                                         String action, int openItem) {
        return pending(ctx, code, type, title, body, action, openItem, null, null);
    }
    private static PendingIntent pending(Context ctx, int code, String type, String title, String body,
                                         String action, int openItem, String audioUrl, String ttsText) {
        return pending(ctx, code, type, title, body, action, openItem, audioUrl, ttsText, null);
    }
    private static PendingIntent pending(Context ctx, int code, String type, String title, String body,
                                         String action, int openItem, String audioUrl, String ttsText,
                                         String soundKind) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.setAction("com.xconn.noorqurantv.REMIND." + code);
        i.putExtra("type", type);
        i.putExtra("title", title);
        i.putExtra("body", body);
        i.putExtra("action", action);
        i.putExtra("open_item", openItem);
        i.putExtra("audio_url", audioUrl);
        i.putExtra("tts_text", ttsText);
        i.putExtra("sound_kind", soundKind);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(ctx, code, i, flags);
    }

    private static void setAlarm(Context ctx, long whenMs, PendingIntent pi) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi);
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, whenMs, pi);
            }
        } catch (Exception e) {
            try { am.set(AlarmManager.RTC_WAKEUP, whenMs, pi); } catch (Exception ignored) {}
        }
    }
    private static void cancel(Context ctx, int code) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pending(ctx, code, "", "", ""));
    }

    private static long nextDaily(int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    public static String[] verseForToday() {
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        return Data.VERSES[day % Data.VERSES.length];
    }
    public static String[] duaForToday() {
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        return Data.DUAS[day % Data.DUAS.length];
    }
    public static String[] verseDuaForSlot(long slot) {
        return Data.VERSE_DUAS[(int) Math.abs(slot % Data.VERSE_DUAS.length)];
    }
    public static String[] prayerDuaForToday() {
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        return Data.PRAYER_DUAS[day % Data.PRAYER_DUAS.length];
    }

    public static void scheduleAll(Context ctx) {
        // v1.10.11: scheduling runs from receivers/alarms; a failure
        // here must never take the process down with it.
        try { scheduleAllInner(ctx); } catch (Throwable ignored) {}
    }
    private static void scheduleAllInner(Context ctx) {
        Lang.code(ctx);
        // Verse / dua daily popups
        cancel(ctx, 1001); cancel(ctx, 1002);
        if (Prefs.verseOn(ctx)) {
            String[] v = verseForToday();
            setAlarm(ctx, nextDaily(Prefs.verseHour(ctx), Prefs.verseMin(ctx)),
                    pending(ctx, 1001, TYPE_VERSE, Lang.s("آية اليوم"), v[0] + "\n" + Lang.s(v[1])));
        }
        cancel(ctx, 1005);
        if (Prefs.duaOn(ctx) && Prefs.duaMode(ctx) == 0) {
            // Daily mode rotates the same three types by day (Ali):
            // diverse dua / Hisn adhkar / life verse — Hisn must not
            // monopolise the popup.
            int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
            int type = day % 3;
            String[] d; String action = "quranic"; String title = Lang.s("دعاء وذكر");
            if (type == 1 && Prefs.hisnPopupOn(ctx)) {
                d = duaForToday(); action = "hisn"; title = Lang.s("حصن المسلم");
            } else if (type == 2 && Prefs.verseDuaPopupOn(ctx)) {
                d = verseDuaForSlot(day); title = Lang.s("آية من القرآن");
            } else {
                d = duaForToday();
            }
            setAlarm(ctx, nextDaily(Prefs.duaHour(ctx), Prefs.duaMin(ctx)),
                    pending(ctx, 1002, TYPE_DUA, title, d[0] + "\n" + Lang.s(d[1]), action));
        } else if (Prefs.duaOn(ctx)) {
            scheduleDuaInterval(ctx);
        }
        // Morning / evening adhkar popups (open adhkar section)
        cancel(ctx, 1003); cancel(ctx, 1004);
        if (Prefs.adhkarMorningOn(ctx)) {
            setAlarm(ctx, nextDaily(Prefs.adhkarMorningHour(ctx), Prefs.adhkarMorningMin(ctx)),
                    pending(ctx, 1003, TYPE_ADHKAR_MORNING, Lang.s("أذكار الصباح"),
                            Lang.s("حان وقت أذكار الصباح - افتح قسم الأذكار والأدعية للقراءة والاستماع"), "morning"));
        }
        if (Prefs.adhkarEveningOn(ctx)) {
            setAlarm(ctx, nextDaily(Prefs.adhkarEveningHour(ctx), Prefs.adhkarEveningMin(ctx)),
                    pending(ctx, 1004, TYPE_ADHKAR_EVENING, Lang.s("أذكار المساء"),
                            Lang.s("حان وقت أذكار المساء - افتح قسم الأذكار والأدعية للقراءة والاستماع"), "evening"));
        }
        // Ramadan countdown popup: frequency from Settings
        // (0 auto smart, 1 daily at set time, 2 every interval, 3 off).
        cancel(ctx, 1006);
        int ramadanMode = Prefs.ramadanFreqMode(ctx);
        if (ramadanMode == 2) {
            scheduleRamadanInterval(ctx);
        } else {
            long ramadanWhen = Ramadan.nextPopupMillis(ctx);
            if (ramadanWhen > 0) {
                setAlarm(ctx, ramadanWhen, pending(ctx, 1006, TYPE_RAMADAN,
                        Lang.s("العد التنازلي لرمضان"), Ramadan.popupBody(ctx), "ramadan"));
            }
        }
        // Prayer reminders: today + tomorrow
        Data.City city = Prefs.city(ctx);
        int[] prayers = {0, 2, 3, 4, 5};
        for (int dayOffset = 0; dayOffset <= 1; dayOffset++) {
            Calendar date = Calendar.getInstance(java.util.TimeZone.getTimeZone(city.tz));
            date.add(Calendar.DAY_OF_MONTH, dayOffset);
            for (int idx : prayers) {
                int preCode = 2000 + dayOffset * 10 + idx;
                int atCode = 2100 + dayOffset * 10 + idx;
                cancel(ctx, preCode); cancel(ctx, atCode);
                if (!Prefs.prayerOn(ctx)) continue;
                Calendar when = Prayer.timeOn(ctx, city, date, idx);
                String timeStr = Prayer.format(Prayer.times(ctx, city, date)[idx]);
                if (Prefs.prayerPreOn(ctx)) {
                    long pre = when.getTimeInMillis() - 10L * 60 * 1000;
                    if (pre > System.currentTimeMillis()) {
                        String[] pd = prayerDuaForToday();
                        // v1.10.16: spoken "prayer is near" (own option).
                        String voice = Prefs.prayerPreVoiceOn(ctx)
                                ? prayerApproachPhrase(ctx, idx) : null;
                        setAlarm(ctx, pre, pending(ctx, preCode, TYPE_PRAYER_PRE,
                                Lang.s("اقترب وقت صلاة ") + Lang.s(Prayer.NAMES[idx]),
                                Lang.s("صلاة ") + Lang.s(Prayer.NAMES[idx]) + Lang.s(" بعد 10 دقائق - ") + timeStr + " - " + city.label()
                                        + "\n" + pd[0], "prayer", 0, null, voice,
                                voice != null ? "prayer_pre_voice" : null));
                    }
                }
                if (when.getTimeInMillis() > System.currentTimeMillis()) {
                    String[] pd = prayerDuaForToday();
                    // v1.10.16: Makkah adhan at prayer time (own option),
                    // for the chosen city/method only — fixed Makkah/
                    // Madinah reminders stay silent popups.
                    setAlarm(ctx, when.getTimeInMillis(), pending(ctx, atCode, TYPE_PRAYER,
                            Lang.s("حان وقت صلاة ") + Lang.s(Prayer.NAMES[idx]),
                            Lang.s("صلاة ") + Lang.s(Prayer.NAMES[idx]) + " - " + timeStr + " - " + city.label()
                                    + "\n" + pd[0], "after_prayer", 0, null, null,
                            Prefs.adhanAudioOn(ctx) ? "adhan" : null));
                }
            }
        }
        // Fixed Makkah + Madinah prayer reminders (v1.8), each toggleable.
        scheduleFixedCity(ctx, Data.makkah(), Prefs.makkahOn(ctx), 2200, TYPE_MAKKAH, "live_makkah",
                Lang.s("مكة المكرمة"));
        scheduleFixedCity(ctx, Data.madinah(), Prefs.madinahOn(ctx), 2300, TYPE_MADINAH, "live_madinah",
                Lang.s("المدينة المنورة"));
    }

    /** Spoken approach announcement in the UI language. */
    public static String prayerApproachPhrase(Context ctx, int idx) {
        String nameAr = Prayer.NAMES[idx];
        String code = Lang.code(ctx);
        if (Lang.EN.equals(code))
            return "The " + Lang.s(nameAr) + " prayer is approaching, in ten minutes.";
        if (Lang.FR.equals(code))
            return "La prière de " + Lang.s(nameAr) + " approche, dans dix minutes.";
        return "اقتربت صلاة " + nameAr + "، بعد عشر دقائق";
    }

    private static void scheduleFixedCity(Context ctx, Data.City fixed, boolean on,
                                          int baseCode, String type, String action, String cityName) {
        int[] prayers = {0, 2, 3, 4, 5};
        for (int dayOffset = 0; dayOffset <= 1; dayOffset++) {
            Calendar date = Calendar.getInstance(java.util.TimeZone.getTimeZone(fixed.tz));
            date.add(Calendar.DAY_OF_MONTH, dayOffset);
            for (int idx : prayers) {
                int code = baseCode + dayOffset * 10 + idx;
                cancel(ctx, code);
                if (!on) continue;
                Calendar when = Prayer.timeOn(ctx, fixed, date, idx);
                if (when.getTimeInMillis() <= System.currentTimeMillis()) continue;
                String timeStr = Prayer.format(Prayer.times(ctx, fixed, date)[idx]);
                String[] pd = prayerDuaForToday();
                setAlarm(ctx, when.getTimeInMillis(), pending(ctx, code, type,
                        Lang.s("حان وقت صلاة ") + Lang.s(Prayer.NAMES[idx]) + Lang.s(" في ") + cityName,
                        Lang.s("صلاة ") + Lang.s(Prayer.NAMES[idx]) + " - " + timeStr + Lang.s(" بتوقيت ") + cityName
                                + "\n" + pd[0], action));
            }
        }
    }

    /** Restart the interval cadence from now (used when mode/interval changes). */
    public static void resetDuaInterval(Context ctx) {
        Prefs.setDuaIntervalNext(ctx,
                System.currentTimeMillis() + Prefs.duaIntervalMin(ctx) * 60L * 1000);
    }

    /**
     * Interval duas/adhkar reminders. The next due time is persisted so
     * scheduleAll() calls (app start, prayer alarms, boot, settings edits)
     * do not keep pushing the reminder back or stack duplicates.
     */
    private static void scheduleDuaInterval(Context ctx) {
        long intervalMs = Prefs.duaIntervalMin(ctx) * 60L * 1000;
        long now = System.currentTimeMillis();
        long next = Prefs.duaIntervalNext(ctx);
        if (next <= 0) {
            next = now + intervalMs;
        } else if (next <= now) {
            // Just fired (advance one cadence) or long missed while off (restart).
            next = (now - next > intervalMs) ? now + intervalMs : next + intervalMs;
            while (next <= now) next += intervalMs;
        }
        Prefs.setDuaIntervalNext(ctx, next);
        // v1.10.13 (Ali): rotate three content types in turn —
        // diverse duas, Hisn al-Muslim adhkar, and scattered verses
        // about life matters — advancing within each pool so nothing
        // repeats nearby. (Before, Hisn action overrode every slot.)
        long slot = next / intervalMs;
        long cycle = slot / 3;
        int type = (int) (slot % 3);
        String title = Lang.s("دعاء وذكر");
        String action = "quranic";
        String[] d;
        if (type == 1 && Prefs.hisnPopupOn(ctx)) {
            // Receiver fetches the next Hisn item in book order.
            d = duaForToday();
            action = "hisn";
            title = Lang.s("حصن المسلم");
        } else if (type == 2 && Prefs.verseDuaPopupOn(ctx)) {
            String[][] pool = new String[Data.VERSE_DUAS.length + Data.VERSES.length][];
            System.arraycopy(Data.VERSE_DUAS, 0, pool, 0, Data.VERSE_DUAS.length);
            System.arraycopy(Data.VERSES, 0, pool, Data.VERSE_DUAS.length, Data.VERSES.length);
            d = pool[(int) (cycle % pool.length)];
            title = Lang.s("آية من القرآن");
        } else {
            String[][] pool = new String[Data.DUAS.length + Data.PRAYER_DUAS.length][];
            System.arraycopy(Data.DUAS, 0, pool, 0, Data.DUAS.length);
            System.arraycopy(Data.PRAYER_DUAS, 0, pool, Data.DUAS.length, Data.PRAYER_DUAS.length);
            d = pool[(int) (cycle % pool.length)];
        }
        setAlarm(ctx, next, pending(ctx, 1005, TYPE_DUA_INTERVAL,
                title, d[0] + "\n" + Lang.s(d[1]), action));
    }

    /** Restart the Ramadan interval cadence from now (mode/interval change). */
    public static void resetRamadanInterval(Context ctx) {
        Prefs.setRamadanIntervalNext(ctx,
                System.currentTimeMillis() + Prefs.ramadanIntervalMin(ctx) * 60L * 1000);
    }

    /**
     * Interval Ramadan countdown popups (every 10/15/30/60 minutes).
     * Persisted next-due time, same anti-stacking logic as dua intervals;
     * dua/encouragement rotates by time slot.
     */
    private static void scheduleRamadanInterval(Context ctx) {
        long intervalMs = Prefs.ramadanIntervalMin(ctx) * 60L * 1000;
        long now = System.currentTimeMillis();
        long next = Prefs.ramadanIntervalNext(ctx);
        if (next <= 0) {
            next = now + intervalMs;
        } else if (next <= now) {
            next = (now - next > intervalMs) ? now + intervalMs : next + intervalMs;
            while (next <= now) next += intervalMs;
        }
        Prefs.setRamadanIntervalNext(ctx, next);
        long slot = next / intervalMs;
        setAlarm(ctx, next, pending(ctx, 1006, TYPE_RAMADAN,
                Lang.s("العد التنازلي لرمضان"), Ramadan.popupBody(ctx, slot), "ramadan"));
    }

    public static void snooze(Context ctx, String title, String body, int minutes) {
        snooze(ctx, TYPE_SNOOZE, title, body, null, minutes);
    }
    public static void snooze(Context ctx, String type, String title, String body, String action, int minutes) {
        snooze(ctx, type, title, body, action, 0, minutes);
    }
    public static void snooze(Context ctx, String type, String title, String body, String action,
                              int openItem, int minutes) {
        snooze(ctx, type, title, body, action, openItem, null, null, minutes);
    }
    public static void snooze(Context ctx, String type, String title, String body, String action,
                              int openItem, String audioUrl, String ttsText, int minutes) {
        long when = System.currentTimeMillis() + minutes * 60L * 1000;
        // A snoozed Hisn popup must not advance rotation: keep chapter action.
        String a = "hisn".equals(action) ? "quranic" : action;
        setAlarm(ctx, when, pending(ctx, 3001, type == null ? TYPE_SNOOZE : type, title, body, a,
                openItem, audioUrl, ttsText));
    }
}
