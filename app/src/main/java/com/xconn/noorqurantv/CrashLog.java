package com.xconn.noorqurantv;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v1.10.13: last-error / last-unexpected-close record, shown in
 * Settings > app info so the real cause is visible if it recurs.
 * Stores only time, thread, exception class/message and the top
 * stack frames of our own code — no personal data, no URLs with
 * tokens, nothing sensitive.
 */
public final class CrashLog {
    private CrashLog() {}
    private static final String KEY = "last_error_log";
    private static boolean installed = false;

    public static synchronized void install(final Context ctx) {
        if (installed || ctx == null) return;
        installed = true;
        final Context app = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(
                new Thread.UncaughtExceptionHandler() {
                    @Override public void uncaughtException(Thread t, Throwable e) {
                        try { record(app, "إغلاق غير متوقع", t, e); }
                        catch (Throwable ignored) {}
                        // v1.10.13 whole-app sweep: an uncaught error
                        // on a BACKGROUND thread (network, server,
                        // sync, tracking...) records and ends only
                        // that thread — it must never kill the whole
                        // app. Only a main-thread crash is fatal.
                        boolean main = t == android.os.Looper.getMainLooper().getThread();
                        if (main && prev != null) prev.uncaughtException(t, e);
                    }
                });
    }

    public static void record(Context ctx, String what, Throwable e) {
        record(ctx, what, Thread.currentThread(), e);
    }

    public static void record(Context ctx, String what, Thread t, Throwable e) {
        if (ctx == null) return;
        try {
            StringBuilder sb = new StringBuilder();
            sb.append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date()));
            sb.append(" | ").append(what);
            if (t != null) sb.append(" | thread=").append(t.getName());
            if (e != null) {
                sb.append("\n").append(e.getClass().getName());
                if (e.getMessage() != null) sb.append(": ").append(e.getMessage());
                int shown = 0;
                for (StackTraceElement el : e.getStackTrace()) {
                    if (shown >= 6) break;
                    sb.append("\n  at ").append(el.getClassName())
                      .append('.').append(el.getMethodName())
                      .append(':').append(el.getLineNumber());
                    shown++;
                }
                Throwable cause = e.getCause();
                if (cause != null && cause != e) {
                    sb.append("\ncause: ").append(cause.getClass().getName());
                    if (cause.getMessage() != null)
                        sb.append(": ").append(cause.getMessage());
                }
            }
            String s = sb.toString();
            if (s.length() > 6000) s = s.substring(s.length() - 6000);
            SharedPreferences sp = Prefs.sp(ctx.getApplicationContext());
            // commit (not apply): the process may die right after.
            sp.edit().putString(KEY, s).commit();
        } catch (Throwable ignored) {}
    }

    public static void recordMessage(Context ctx, String what, String detail) {
        if (ctx == null) return;
        try {
            String s = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date()) + " | " + what
                    + (detail != null && !detail.isEmpty() ? "\n" + detail : "");
            if (s.length() > 6000) s = s.substring(s.length() - 6000);
            Prefs.sp(ctx.getApplicationContext()).edit()
                    .putString(KEY, s).commit();
        } catch (Throwable ignored) {}
    }


    /** v1.10.19 test: append a diagnostic line, keeping the tail. */
    public static synchronized void appendMessage(Context ctx, String what, String detail) {
        if (ctx == null) return;
        try {
            String line = new SimpleDateFormat("HH:mm:ss", Locale.US)
                    .format(new Date()) + " | " + what
                    + (detail != null && !detail.isEmpty() ? " | " + detail : "");
            SharedPreferences sp = Prefs.sp(ctx.getApplicationContext());
            String old = sp.getString(KEY, "");
            String s = (old == null || old.isEmpty()) ? line : old + "\n" + line;
            if (s.length() > 6000) s = s.substring(s.length() - 6000);
            sp.edit().putString(KEY, s).commit();
        } catch (Throwable ignored) {}
    }

    public static String last(Context ctx) {
        try {
            return Prefs.sp(ctx).getString(KEY, "");
        } catch (Throwable e) { return ""; }
    }
}
