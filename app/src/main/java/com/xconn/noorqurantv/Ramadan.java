package com.xconn.noorqurantv;

import android.content.Context;
import java.util.Calendar;
import java.util.TimeZone;

/**
 * Ramadan countdown. Expected 1 Ramadan dates from the Umm al-Qura calendar
 * for coming years (table), with a tabular Islamic-calendar fallback beyond
 * the table so it works on minSdk 21 without java.time. The actual start may
 * differ by moon sighting; user can adjust by -1/0/+1 day in Settings.
 */
public final class Ramadan {
    private Ramadan() {}

    // {hijriYear, gregYear, month(1-12), day} expected 1 Ramadan (Umm al-Qura).
    private static final int[][] TABLE = {
            {1447, 2026, 2, 18}, {1448, 2027, 2, 8}, {1449, 2028, 1, 28},
            {1450, 2029, 1, 16}, {1451, 2030, 1, 5}, {1452, 2030, 12, 26},
            {1453, 2031, 12, 15}, {1454, 2032, 12, 4}, {1455, 2033, 11, 23},
            {1456, 2034, 11, 12}, {1457, 2035, 11, 1},
    };
    private static final String[] MONTHS = {"يناير","فبراير","مارس","أبريل","مايو","يونيو",
            "يوليو","أغسطس","سبتمبر","أكتوبر","نوفمبر","ديسمبر"};
    private static final String[] WEEKDAYS = {"الأحد","الاثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت"};

    public static final String[][] DUAS = {
            {"اللهم بلّغنا رمضان وبارك لنا فيه، وأعنّا على صيامه وقيامه إيمانًا واحتسابًا.", "دعاء لبلوغ رمضان"},
            {"اللهم سلّمنا لرمضان وسلّم رمضان لنا وتسلّمه منا متقبلًا.", "دعاء لبلوغ رمضان"},
            {"اللهم اجعلنا ممن يصوم رمضان إيمانًا واحتسابًا فيُغفر له ما تقدّم من ذنبه.", "متفق عليه - بمعناه"},
            {"اللهم ارزقنا في رمضان تلاوة القرآن وتدبّره والعمل به.", "دعاء"},
            {"اللهم اجعل رمضان شهر صدقة وإحسان، وافتح لنا فيه أبواب رحمتك وفضلك.", "دعاء"},
            {"اللهم بلّغنا ليلة القدر واجعلنا فيها من المقبولين الفائزين.", "دعاء"},
            {"استعدّوا لرمضان بالتوبة وردّ الحقوق وصلة الأرحام والصدقة، فهو موسم عظيم لا يُفوَّت.", "تشجيع"},
            {"من الآن: عوّد نفسك على قيام الليل وقراءة ورد يومي من القرآن لتستقبل رمضان بقوة.", "تشجيع"},
    };

    // Virtues of Ramadan, rotated in the popup with the
    // countdown and a Ramadan dua (Ali v1.10.40).
    public static final String[] VIRTUES = {
            "فضل رمضان: من صام رمضان إيمانًا واحتسابًا غُفر له ما تقدّم من ذنبه - متفق عليه",
            "فضل رمضان: إذا جاء رمضان فُتحت أبواب الجنة وغُلّقت أبواب النار وصُفّدت الشياطين - متفق عليه",
            "فضل رمضان: شَهْرُ رَمَضَانَ الَّذِي أُنزِلَ فِيهِ الْقُرْآنُ هُدًى لِّلنَّاسِ - البقرة 185",
            "فضل رمضان: لَيْلَةُ الْقَدْرِ خَيْرٌ مِّنْ أَلْفِ شَهْرٍ - القدر 3",
            "فضل رمضان: الصيام جُنّة، وللصائم فرحتان: فرحة عند فطره وفرحة عند لقاء ربه - متفق عليه بمعناه",
            "فضل رمضان: من قام رمضان إيمانًا واحتسابًا غُفر له ما تقدّم من ذنبه - متفق عليه",
    };

    public static final class Info {
        public Calendar start; public int hijriYear; public boolean inRamadan;
        public long millisToStart() { return start.getTimeInMillis() - System.currentTimeMillis(); }
        public long daysToStart() { return Math.max(0, (millisToStart() + 86399999L) / 86400000L); }
    }

    private static Calendar calFor(Context ctx, int y, int m, int d) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone(Prefs.city(ctx).tz));
        c.set(Calendar.YEAR, y); c.set(Calendar.MONTH, m - 1); c.set(Calendar.DAY_OF_MONTH, d);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, Prefs.ramadanAdjust(ctx));
        return c;
    }

    /** Tabular (arithmetic) Islamic date -> Gregorian, for years beyond table. */
    private static Calendar tabularRamadan(Context ctx, int hijriYear) {
        // Julian day of 1 Ramadan (month 9) in tabular Islamic calendar.
        long jd = (long) Math.floor((3 + 11.0 * hijriYear) / 30.0) + 354L * hijriYear
                + 30L * 9 - (long) Math.floor((9 - 1) / 2.0) + 1 + 1948440L - 385;
        // JD -> Gregorian (Fliegel-Van Flandern)
        long l = jd + 68569, n = (4 * l) / 146097;
        l = l - (146097 * n + 3) / 4;
        long i = (4000 * (l + 1)) / 1461001;
        l = l - (1461 * i) / 4 + 31;
        long j = (80 * l) / 2447;
        long day = l - (2447 * j) / 80;
        l = j / 11;
        long month = j + 2 - 12 * l;
        long year = 100 * (n - 49) + i + l;
        return calFor(ctx, (int) year, (int) month, (int) day);
    }

    public static Info info(Context ctx) {
        long now = System.currentTimeMillis();
        Info prev = null;
        for (int[] row : TABLE) {
            Info inf = new Info();
            inf.hijriYear = row[0];
            inf.start = calFor(ctx, row[1], row[2], row[3]);
            if (inf.start.getTimeInMillis() > now) {
                // If previous Ramadan is still running (within 30 days), report it.
                if (prev != null && now - prev.start.getTimeInMillis() < 30L * 86400000L) {
                    prev.inRamadan = true; return prev;
                }
                return inf;
            }
            prev = inf;
        }
        // Beyond table: estimate hijri year and use tabular conversion.
        int hy = TABLE[TABLE.length - 1][0] + 1;
        for (int k = 0; k < 60; k++, hy++) {
            Calendar c = tabularRamadan(ctx, hy);
            if (c.getTimeInMillis() > now) {
                Info inf = new Info(); inf.hijriYear = hy; inf.start = c; return inf;
            }
        }
        Info inf = new Info(); inf.hijriYear = hy; inf.start = tabularRamadan(ctx, hy); return inf;
    }

    public static String dateLabel(Info inf) {
        Calendar c = inf.start;
        return Lang.s(WEEKDAYS[c.get(Calendar.DAY_OF_WEEK) - 1]) + " " + c.get(Calendar.DAY_OF_MONTH)
                + " " + Lang.s(MONTHS[c.get(Calendar.MONTH)]) + " " + c.get(Calendar.YEAR)
                + Lang.s(" م - 1 رمضان ") + inf.hijriYear + Lang.s(" هـ (متوقع)");
    }

    public static String countdownText(Info inf) {
        if (inf.inRamadan) return Lang.s("نحن في شهر رمضان المبارك - تقبّل الله منا ومنكم");
        long ms = Math.max(0, inf.millisToStart());
        long d = ms / 86400000L, h = (ms % 86400000L) / 3600000L,
             m = (ms % 3600000L) / 60000L, s = (ms % 60000L) / 1000L;
        return d + Lang.s(" يوم و") + h + Lang.s(" ساعة و") + m + Lang.s(" دقيقة و") + s + Lang.s(" ثانية");
    }

    /** Progress through the Hijri year toward Ramadan, 0..100. */
    public static int progressPercent(Info inf) {
        if (inf.inRamadan) return 100;
        long yearMs = 354L * 86400000L;
        long remaining = Math.max(0, inf.millisToStart());
        long pct = 100 - (remaining * 100 / yearMs);
        return (int) Math.max(0, Math.min(100, pct));
    }

    public static String[] duaForToday() {
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        return DUAS[day % DUAS.length];
    }

    /**
     * Next Ramadan popup time for auto/daily modes (interval mode is handled
     * by Scheduler's persisted cadence; off returns -1).
     * Auto (Muse's chosen schedule, default): more than 30 days away weekly
     * Friday 20:00; within 30 days daily 20:00; stronger encouragement in
     * the last 7 days / during Ramadan. Daily: every day at the user's time.
     */
    public static long nextPopupMillis(Context ctx) {
        int mode = Prefs.ramadanFreqMode(ctx);
        if (mode == 2 || mode == 3) return -1;
        Info inf = info(ctx);
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone(Prefs.city(ctx).tz));
        c.set(Calendar.HOUR_OF_DAY, mode == 1 ? Prefs.ramadanDailyHour(ctx) : 20);
        c.set(Calendar.MINUTE, mode == 1 ? Prefs.ramadanDailyMin(ctx) : 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long now = System.currentTimeMillis();
        if (mode == 0 && !inf.inRamadan && inf.daysToStart() > 30) {
            // Next Friday 20:00
            while (c.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY
                    || c.getTimeInMillis() <= now) c.add(Calendar.DAY_OF_MONTH, 1);
            return c.getTimeInMillis();
        }
        if (c.getTimeInMillis() <= now) c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    public static String popupBody(Context ctx) {
        return popupBody(ctx, Calendar.getInstance().get(Calendar.DAY_OF_YEAR));
    }

    /** Popup body with dua/encouragement rotated by slot (interval mode). */
    public static String popupBody(Context ctx, long slot) {
        Info inf = info(ctx);
        String[] dua = DUAS[(int) Math.abs(slot % DUAS.length)];
        String head;
        if (inf.inRamadan) head = Lang.s("رمضان مبارك - أكثروا من الصدقة وقراءة القرآن وقيام الليل");
        else if (inf.daysToStart() <= 7) head = Lang.s("اقترب رمضان جدًا: بقي ") + inf.daysToStart()
                + Lang.s(" أيام - استعدّوا بالتوبة والصدقة وصلة الأرحام");
        else head = Lang.s("العد التنازلي لرمضان: بقي ") + inf.daysToStart() + Lang.s(" يومًا - ") + dateLabel(inf);
        String virtue = VIRTUES[(int) Math.abs((slot + 3) % VIRTUES.length)];
        return head + "\n" + Lang.s(virtue) + "\n" + Lang.s(dua[0]);
    }
}
