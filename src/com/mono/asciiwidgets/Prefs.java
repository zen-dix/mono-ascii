package com.mono.asciiwidgets;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class Prefs {
    private static final String PREF_NAME = "mono_ascii_prefs";

    public static final int THEME_AUTO = 0;
    public static final int THEME_OLED = 1;
    public static final int THEME_PAPER = 2;
    public static final int THEME_GLASS = 3;

    public static final int STYLE_SHADE = 0; // ░ ▒ ▓ █
    public static final int STYLE_CHARS = 1; // . : + * #
    public static final int STYLE_DOTS = 2;  // · ∘ ○ ●

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getTheme(Context ctx) {
        return sp(ctx).getInt("theme_mode", THEME_OLED);
    }

    public static void setTheme(Context ctx, int theme) {
        sp(ctx).edit().putInt("theme_mode", theme).apply();
    }

    public static int getAsciiStyle(Context ctx) {
        return sp(ctx).getInt("ascii_style", STYLE_SHADE);
    }

    public static void setAsciiStyle(Context ctx, int style) {
        sp(ctx).edit().putInt("ascii_style", style).apply();
    }

    // --- GitHub ---
    public static String getGithubUser(Context ctx) {
        String u = sp(ctx).getString("gh_user", "torvalds");
        return (u == null || u.trim().isEmpty()) ? "torvalds" : u.trim();
    }

    public static void setGithubUser(Context ctx, String user) {
        sp(ctx).edit().putString("gh_user", user == null ? "" : user.trim()).apply();
    }

    public static String getGithubCache(Context ctx) {
        return sp(ctx).getString("gh_cache", null);
    }

    public static void setGithubCache(Context ctx, String json) {
        sp(ctx).edit()
                .putString("gh_cache", json)
                .putLong("gh_sync_ms", System.currentTimeMillis())
                .apply();
    }

    public static long getGithubLastSync(Context ctx) {
        return sp(ctx).getLong("gh_sync_ms", 0L);
    }

    // --- Weather ---
    public static String getWeatherCity(Context ctx) {
        return sp(ctx).getString("wx_city", "Moscow");
    }

    public static double getWeatherLat(Context ctx) {
        return Double.longBitsToDouble(sp(ctx).getLong("wx_lat", Double.doubleToRawLongBits(55.7558)));
    }

    public static double getWeatherLon(Context ctx) {
        return Double.longBitsToDouble(sp(ctx).getLong("wx_lon", Double.doubleToRawLongBits(37.6173)));
    }

    public static void setWeatherLocation(Context ctx, String city, double lat, double lon) {
        sp(ctx).edit()
                .putString("wx_city", city)
                .putLong("wx_lat", Double.doubleToRawLongBits(lat))
                .putLong("wx_lon", Double.doubleToRawLongBits(lon))
                .apply();
    }

    public static boolean isFahrenheit(Context ctx) {
        return sp(ctx).getBoolean("wx_fahrenheit", false);
    }

    public static void setFahrenheit(Context ctx, boolean f) {
        sp(ctx).edit().putBoolean("wx_fahrenheit", f).apply();
    }

    public static String getWeatherCache(Context ctx) {
        return sp(ctx).getString("wx_cache", null);
    }

    public static void setWeatherCache(Context ctx, String json) {
        sp(ctx).edit()
                .putString("wx_cache", json)
                .putLong("wx_sync_ms", System.currentTimeMillis())
                .apply();
    }

    public static long getWeatherLastSync(Context ctx) {
        return sp(ctx).getLong("wx_sync_ms", 0L);
    }

    // --- Clock ---
    public static boolean isClock24h(Context ctx) {
        return sp(ctx).getBoolean("clock_24h", true);
    }

    public static void setClock24h(Context ctx, boolean is24h) {
        sp(ctx).edit().putBoolean("clock_24h", is24h).apply();
    }

    public static String getClockTz2(Context ctx) {
        return sp(ctx).getString("clock_tz2", "UTC");
    }

    public static void setClockTz2(Context ctx, String tz) {
        sp(ctx).edit().putString("clock_tz2", tz).apply();
    }

    // --- Focus Timer ---
    public static int getFocusMode(Context ctx) {
        return sp(ctx).getInt("focus_mode", 0);
    }

    public static long getFocusDurationMs(int mode) {
        switch (mode) {
            case 1: return 50 * 60 * 1000L;
            case 2: return 5 * 60 * 1000L;
            default: return 25 * 60 * 1000L;
        }
    }

    public static String getFocusModeLabel(int mode) {
        switch (mode) {
            case 1: return "50M";
            case 2: return "05M";
            default: return "25M";
        }
    }

    public static void setFocusMode(Context ctx, int mode) {
        sp(ctx).edit()
                .putInt("focus_mode", mode)
                .putBoolean("focus_running", false)
                .putLong("focus_remaining_ms", getFocusDurationMs(mode))
                .apply();
    }

    public static boolean isFocusRunning(Context ctx) {
        return sp(ctx).getBoolean("focus_running", false);
    }

    public static long getFocusRemainingMs(Context ctx) {
        SharedPreferences p = sp(ctx);
        int mode = p.getInt("focus_mode", 0);
        if (p.getBoolean("focus_running", false)) {
            long end = p.getLong("focus_end_ms", 0L);
            long rem = end - System.currentTimeMillis();
            return Math.max(0L, rem);
        }
        return p.getLong("focus_remaining_ms", getFocusDurationMs(mode));
    }

    public static void setFocusState(Context ctx, boolean running, long remainingMs, long endMs) {
        sp(ctx).edit()
                .putBoolean("focus_running", running)
                .putLong("focus_remaining_ms", remainingMs)
                .putLong("focus_end_ms", endMs)
                .apply();
    }

    public static int getFocusSessions(Context ctx) {
        return sp(ctx).getInt("focus_sessions", 0);
    }

    public static void incrementFocusSessions(Context ctx) {
        sp(ctx).edit().putInt("focus_sessions", getFocusSessions(ctx) + 1).apply();
    }

    // --- Habits ---
    public static String[] getHabitNames(Context ctx) {
        SharedPreferences p = sp(ctx);
        return new String[] {
            p.getString("habit_name_0", "CODE"),
            p.getString("habit_name_1", "READ"),
            p.getString("habit_name_2", "TRAIN"),
            p.getString("habit_name_3", "WATER")
        };
    }

    public static void setHabitNames(Context ctx, String[] names) {
        SharedPreferences.Editor e = sp(ctx).edit();
        for (int i = 0; i < 4 && i < names.length; i++) {
            String clean = names[i].trim().toUpperCase(Locale.US);
            if (!clean.isEmpty()) {
                e.putString("habit_name_" + i, clean);
            }
        }
        e.apply();
    }

    public static String dateKey(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    public static int getHabitMaskForDay(Context ctx, String dayKey) {
        return sp(ctx).getInt("habit_day_" + dayKey, 0);
    }

    public static void toggleHabitToday(Context ctx, int index) {
        if (index < 0 || index > 3) return;
        String today = dateKey(0);
        int mask = getHabitMaskForDay(ctx, today);
        mask ^= (1 << index);
        sp(ctx).edit().putInt("habit_day_" + today, mask).apply();
    }

    // --- Calendar & Countdown ---
    public static String getCountdownTitle(Context ctx) {
        return sp(ctx).getString("cd_title", "NEXT MILESTONE");
    }

    public static String getCountdownDate(Context ctx) {
        String d = sp(ctx).getString("cd_date", null);
        if (d == null) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, 14);
            d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
            sp(ctx).edit().putString("cd_date", d).apply();
        }
        return d;
    }

    public static void setCountdown(Context ctx, String title, String dateStr) {
        sp(ctx).edit()
                .putString("cd_title", title == null ? "EVENT" : title.trim().toUpperCase(Locale.US))
                .putString("cd_date", dateStr)
                .apply();
    }

    // --- Terminal Notes ---
    public static String getNotesText(Context ctx) {
        return sp(ctx).getString("notes_text",
                "ship monochrome v2\npolish oneui widgets\ncheck github streak\nstay focused");
    }

    public static void setNotesText(Context ctx, String text) {
        sp(ctx).edit().putString("notes_text", text == null ? "" : text).apply();
    }

    // --- Counter ---
    public static String getCounterLabel(Context ctx) {
        String l = sp(ctx).getString("cnt_label", "TALLY");
        return (l == null || l.trim().isEmpty()) ? "TALLY" : l.trim().toUpperCase(Locale.US);
    }

    public static void setCounterLabel(Context ctx, String label) {
        sp(ctx).edit().putString("cnt_label", label == null ? "TALLY" : label.trim().toUpperCase(Locale.US)).apply();
    }

    public static int getCounterValue(Context ctx) {
        return sp(ctx).getInt("cnt_value", 0);
    }

    public static void setCounterValue(Context ctx, int val) {
        sp(ctx).edit().putInt("cnt_value", Math.max(0, Math.min(9999, val))).apply();
    }

    // --- Quotes ---
    public static int getQuoteIndex(Context ctx) {
        return sp(ctx).getInt("quote_idx", 0);
    }

    public static void setQuoteIndex(Context ctx, int idx) {
        sp(ctx).edit().putInt("quote_idx", idx).apply();
    }
}
