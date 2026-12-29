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
        return pending(ctx, code, type, title, body, action, openItem, audioUrl, ttsText, soundKind, 0);
    }
    private static PendingIntent pending(Context ctx, int code, String type, String title, String body,
                                         String action, int openItem, String audioUrl, String ttsText,
                                         String soundKind, int durationSec) {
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
        i.putExtra("duration_sec", durationSec);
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
            // Daily mode rotates by day among the types the
            // user left on (Ali v1.10.40): varied dua / Hisn
            // adhkar with sound / selected life verses /
            // Ramadan countdown with its virtue and duas —
            // no type monopolises the popup. Prayer reminders
            // keep their own times with adhan/approach sound.
            int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
            java.util.List<String> enabled = new java.util.ArrayList<>();
            if (Prefs.duaVariedOn(ctx)) enabled.add("dua");
            if (Prefs.hisnPopupOn(ctx)) enabled.add("hisn");
            if (Prefs.verseDuaPopupOn(ctx)) enabled.add("verse");
            if (Prefs.ramadanOn(ctx)) enabled.add("ramadan");
            if (enabled.isEmpty()) enabled.add("dua");
            String kind = enabled.get(day % enabled.size());
            String action = "quranic"; String title = Lang.s("دعاء وذكر");
            String body;
            if ("hisn".equals(kind)) {
                String[] d = duaForToday(); action = "hisn"; title = Lang.s("حصن المسلم");
                body = d[0] + "\n" + Lang.s(d[1]);
            } else if ("verse".equals(kind)) {
                String[] d = verseDuaForSlot(day); title = Lang.s("آيات مختارة - تفاؤل وخير");
                body = d[0] + "\n" + Lang.s(d[1]);
            } else if ("ramadan".equals(kind)) {
                action = "ramadan"; title = Lang.s("العد التنازلي لرمضان");
                body = Ramadan.popupBody(ctx, day);
            } else {
                String[] d = duaForToday();
                body = d[0] + "\n" + Lang.s(d[1]);
            }
            setAlarm(ctx, nextDaily(Prefs.duaHour(ctx), Prefs.duaMin(ctx)),
                    pending(ctx, 1002, TYPE_DUA, title, body, action, 0, null, null, null,
                            Prefs.popupDurationSecType(ctx, kind)));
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
        int ramadanMode = Prefs.ramadanFreqMode(ctx);
        boolean ramadanChain = ramadanMode == 2
                && Prefs.duaOn(ctx) && Prefs.duaMode(ctx) == 1;
        if (!ramadanChain) cancel(ctx, 1006);
        if (ramadanMode == 2) {
            // Interval mode: Ramadan is one of the per-type
            // chains above (own on/off, interval and
            // duration), not a second alarm — do not cancel
            // the chain alarm just set.
            if (!ramadanChain && Prefs.ramadanOn(ctx))
                scheduleRamadanInterval(ctx);
        } else if (Prefs.ramadanOn(ctx)) {
            long ramadanWhen = Ramadan.nextPopupMillis(ctx);
            if (ramadanWhen > 0) {
                setAlarm(ctx, ramadanWhen, pending(ctx, 1006, TYPE_RAMADAN,
                        Lang.s("العد التنازلي لرمضان"), Ramadan.popupBody(ctx), "ramadan",
                        0, null, null, null, Prefs.popupDurationSecType(ctx, "ramadan")));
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
                    long pre = when.getTimeInMillis() - Prefs.prayerPreMin(ctx) * 60L * 1000;
                    if (pre > System.currentTimeMillis()) {
                        String[] pd = prayerDuaForToday();
                        // v1.10.16: spoken "prayer is near" (own option).
                        String voice = Prefs.prayerPreVoiceOn(ctx)
                                ? prayerApproachPhrase(ctx, idx) : null;
                        setAlarm(ctx, pre, pending(ctx, preCode, TYPE_PRAYER_PRE,
                                Lang.s("اقترب وقت صلاة ") + Lang.s(Prayer.NAMES[idx]),
                                Lang.s("صلاة ") + Lang.s(Prayer.NAMES[idx]) + Lang.s(" بعد ") + Prefs.prayerPreMin(ctx) + Lang.s(" دقائق - ") + timeStr + " - " + city.label()
                                        + "\n" + pd[0], "prayer", 0, null, voice,
                                voice != null ? "prayer_pre_voice" : null,
                                Prefs.popupDurationSecType(ctx, "prayer")));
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
                            // v1.10.48 (Ali): always mark the prayer
                            // announcement as the adhan popup, so it
                            // stays until the adhan is complete even
                            // if its sound is switched off/muted
                            // (PopupAudio still honours that switch).
                            "adhan",
                            Prefs.popupDurationSecType(ctx, "prayer")));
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

    /** Restart every type chain staggered (mode change). */
    public static void resetDuaInterval(Context ctx) {
        long now = System.currentTimeMillis();
        Prefs.setPopupNext(ctx, "dua", now + 10L * 60 * 1000);
        Prefs.setPopupNext(ctx, "hisn", now + 20L * 60 * 1000);
        Prefs.setPopupNext(ctx, "verse", now + 30L * 60 * 1000);
        Prefs.setPopupNext(ctx, "ramadan", now + 40L * 60 * 1000);
    }
    /** Restart one type from its own interval (Settings change). */
    public static void resetPopupType(Context ctx, String key) {
        Prefs.setPopupNext(ctx, key,
                System.currentTimeMillis() + Prefs.popupIntervalMin(ctx, key) * 60L * 1000);
    }

    /**
     * Per-type interval popups (Ali v1.10.40): Ramadan
     * countdown with virtue and duas, selected life verses,
     * varied duas and Hisn al-Muslim with sound each have
     * their own saved on/off, appearance interval and
     * display duration in Settings. Defaults are equal —
     * every type every 40 minutes, staggered 10 minutes
     * apart — so the rotation is balanced and no type
     * dominates; the user may change any one alone.
     * Prayer reminders keep their own prayer times with
     * the adhan / approach voice and their own duration.
     * Next-due times are persisted so scheduleAll() calls
     * do not push reminders back or stack duplicates.
     */
    private static void scheduleDuaInterval(Context ctx) {
        schedulePopupType(ctx, "dua", 1005, Prefs.duaVariedOn(ctx), 10);
        schedulePopupType(ctx, "hisn", 1007, Prefs.hisnPopupOn(ctx), 20);
        schedulePopupType(ctx, "verse", 1008, Prefs.verseDuaPopupOn(ctx), 30);
        if (Prefs.ramadanFreqMode(ctx) == 2)
            schedulePopupType(ctx, "ramadan", 1006, true, 40);
        else
            cancel(ctx, 1006);
    }

    private static void schedulePopupType(Context ctx, String key, int code,
                                          boolean on, int staggerMin) {
        cancel(ctx, code);
        if (!on) return;
        long intervalMs = Prefs.popupIntervalMin(ctx, key) * 60L * 1000;
        long now = System.currentTimeMillis();
        long next = Prefs.popupNext(ctx, key);
        if (next <= 0) {
            next = now + staggerMin * 60L * 1000;
        } else if (next <= now) {
            next = (now - next > intervalMs) ? now + intervalMs : next + intervalMs;
            while (next <= now) next += intervalMs;
        }
        Prefs.setPopupNext(ctx, key, next);
        long cycle = next / intervalMs;
        String title = Lang.s("دعاء وذكر");
        String action = "quranic";
        String body;
        if ("hisn".equals(key)) {
            // Receiver fetches the next Hisn item in book
            // order, with its sound (popup audio option).
            String[] d = duaForToday();
            action = "hisn";
            title = Lang.s("حصن المسلم");
            body = d[0] + "\n" + Lang.s(d[1]);
        } else if ("verse".equals(key)) {
            String[][] pool = new String[Data.VERSE_DUAS.length + Data.VERSES.length][];
            System.arraycopy(Data.VERSE_DUAS, 0, pool, 0, Data.VERSE_DUAS.length);
            System.arraycopy(Data.VERSES, 0, pool, Data.VERSE_DUAS.length, Data.VERSES.length);
            String[] d = pool[(int) (cycle % pool.length)];
            title = Lang.s("آيات مختارة - تفاؤل وخير");
            body = d[0] + "\n" + Lang.s(d[1]);
        } else if ("ramadan".equals(key)) {
            action = "ramadan";
            title = Lang.s("العد التنازلي لرمضان");
            body = Ramadan.popupBody(ctx, cycle);
        } else {
            String[][] pool = new String[Data.DUAS.length + Data.PRAYER_DUAS.length][];
            System.arraycopy(Data.DUAS, 0, pool, 0, Data.DUAS.length);
            System.arraycopy(Data.PRAYER_DUAS, 0, pool, Data.DUAS.length, Data.PRAYER_DUAS.length);
            String[] d = pool[(int) (cycle % pool.length)];
            body = d[0] + "\n" + Lang.s(d[1]);
        }
        setAlarm(ctx, next, pending(ctx, code, TYPE_DUA_INTERVAL,
                title, body, action, 0, null, null, null,
                Prefs.popupDurationSecType(ctx, key)));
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
        long intervalMs = Prefs.popupIntervalMin(ctx, "ramadan") * 60L * 1000;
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
                Lang.s("العد التنازلي لرمضان"), Ramadan.popupBody(ctx, slot), "ramadan",
                0, null, null, null, Prefs.popupDurationSecType(ctx, "ramadan")));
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
