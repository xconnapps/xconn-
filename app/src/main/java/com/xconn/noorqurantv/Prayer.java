package com.xconn.noorqurantv;

import android.content.Context;
import java.util.Calendar;
import java.util.TimeZone;

/** Local prayer-time calculation (solar position, PrayTimes-style algorithm). */
public final class Prayer {
    private Prayer() {}
    public static final String[] NAMES = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    public static final String[] METHODS = {
        "أم القرى (مكة المكرمة)", "رابطة العالم الإسلامي", "الهيئة المصرية العامة للمساحة",
        "ISNA - أمريكا الشمالية", "ديانت - تركيا", "الجعفرية"
    };
    // fajr angle, isha angle (negative isha = minutes after maghrib), maghrib angle
    // (0.833 = sunset; Jafari maghrib is at 4 degrees below horizon, PrayTimes/Aladhan method 0)
    private static final double[][] ANGLES = {
        {18.5, -90, 0.833}, {18, 17, 0.833}, {19.5, 17.5, 0.833},
        {15, 15, 0.833}, {18, 17, 0.833}, {16, 14, 4}
    };

    private static double dtr(double d) { return d * Math.PI / 180.0; }
    private static double rtd(double r) { return r * 180.0 / Math.PI; }
    private static double fixAngle(double a) { a = a - 360.0 * Math.floor(a / 360.0); return a < 0 ? a + 360 : a; }
    private static double fixHour(double h) { h = h - 24.0 * Math.floor(h / 24.0); return h < 0 ? h + 24 : h; }

    private static double julian(int y, int m, int d) {
        if (m <= 2) { y -= 1; m += 12; }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    // returns {declination degrees, equation of time hours}
    private static double[] sunPosition(double jd) {
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * Math.sin(dtr(g)) + 0.020 * Math.sin(dtr(2 * g)));
        double e = 23.439 - 0.00000036 * d;
        double ra = rtd(Math.atan2(Math.cos(dtr(e)) * Math.sin(dtr(l)), Math.cos(dtr(l)))) / 15.0;
        ra = fixHour(ra);
        double decl = rtd(Math.asin(Math.sin(dtr(e)) * Math.sin(dtr(l))));
        double eqt = q / 15.0 - ra;
        if (eqt > 12) eqt -= 24; if (eqt < -12) eqt += 24;
        return new double[]{decl, eqt};
    }

    private static double hourAngle(double angle, double lat, double decl) {
        double cosH = (-Math.sin(dtr(angle)) - Math.sin(dtr(lat)) * Math.sin(dtr(decl)))
                / (Math.cos(dtr(lat)) * Math.cos(dtr(decl)));
        if (cosH < -1) cosH = -1; if (cosH > 1) cosH = 1;
        return rtd(Math.acos(cosH)) / 15.0;
    }

    /** Times in fractional local hours for the city's timezone on the given date. */
    public static double[] times(Context ctx, Data.City city, Calendar date) {
        int y = date.get(Calendar.YEAR), m = date.get(Calendar.MONTH) + 1, d = date.get(Calendar.DAY_OF_MONTH);
        double jd = julian(y, m, d) - city.lon / (15.0 * 24.0);
        double[] sun = sunPosition(jd);
        double decl = sun[0], eqt = sun[1];
        double dhuhr = fixHour(12 - eqt);
        int method = Prefs.method(ctx);
        if (method < 0 || method >= ANGLES.length) method = 0;
        double fajr = dhuhr - hourAngle(ANGLES[method][0], city.lat, decl);
        double sunrise = dhuhr - hourAngle(0.833, city.lat, decl);
        double maghrib = dhuhr + hourAngle(ANGLES[method][2], city.lat, decl);
        double isha;
        if (ANGLES[method][1] < 0) isha = maghrib + (-ANGLES[method][1]) / 60.0;
        else isha = dhuhr + hourAngle(ANGLES[method][1], city.lat, decl);
        // Asr
        double factor = Prefs.hanafi(ctx) ? 2.0 : 1.0;
        double asrAngle = -rtd(Math.atan(1.0 / (factor + Math.tan(dtr(Math.abs(city.lat - decl))))));
        double asr = dhuhr + hourAngle(asrAngle, city.lat, decl);

        TimeZone tz = TimeZone.getTimeZone(city.tz);
        Calendar probe = Calendar.getInstance(tz);
        probe.set(y, m - 1, d, 12, 0, 0);
        double tzOffsetHours = tz.getOffset(probe.getTimeInMillis()) / 3600000.0;
        double shift = tzOffsetHours - city.lon / 15.0;
        double[] t = {fajr + shift, sunrise + shift, dhuhr + shift, asr + shift, maghrib + shift, isha + shift};
        for (int i = 0; i < 6; i++) {
            t[i] = fixHour(t[i] + Prefs.offset(ctx, i) / 60.0);
        }
        return t;
    }

    public static Calendar timeOn(Context ctx, Data.City city, Calendar date, int prayerIndex) {
        double[] t = times(ctx, city, date);
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone(city.tz));
        c.set(date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        int mins = (int) Math.round(t[prayerIndex] * 60.0);
        c.add(Calendar.MINUTE, mins);
        return c;
    }

    public static String format(double fractionalHour) {
        int mins = (int) Math.round(fixHour(fractionalHour) * 60.0) % (24 * 60);
        int h = mins / 60, m = mins % 60;
        String suffix = h < 12 ? Lang.s("ص") : Lang.s("م");
        int h12 = h % 12; if (h12 == 0) h12 = 12;
        return h12 + ":" + (m < 10 ? "0" : "") + m + " " + suffix;
    }
    public static String formatClock(int h, int m) { return format(h + m / 60.0); }

    /** Index of next prayer (skipping sunrise for "next prayer" purposes is caller choice) and its Calendar. */
    public static int nextPrayerIndex(Context ctx, Data.City city, Calendar now, Calendar[] outWhen) {
        double[] t = times(ctx, city, now);
        Calendar tzNow = Calendar.getInstance(TimeZone.getTimeZone(city.tz));
        tzNow.setTimeInMillis(now.getTimeInMillis());
        double nowH = tzNow.get(Calendar.HOUR_OF_DAY) + tzNow.get(Calendar.MINUTE) / 60.0 + tzNow.get(Calendar.SECOND) / 3600.0;
        int[] order = {0, 2, 3, 4, 5}; // exclude sunrise
        for (int idx : order) {
            if (t[idx] > nowH) {
                if (outWhen != null && outWhen.length > 0) outWhen[0] = timeOn(ctx, city, tzNow, idx);
                return idx;
            }
        }
        Calendar tomorrow = (Calendar) tzNow.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        if (outWhen != null && outWhen.length > 0) outWhen[0] = timeOn(ctx, city, tomorrow, 0);
        return 0;
    }
}
