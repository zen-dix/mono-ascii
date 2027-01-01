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
                "x ship tui v2.5\npolish oneui widgets\ncheck github streak\nstay focused");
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

    // --- Btop History & Net Delta ---
    public static void appendBtopSample(Context ctx, float cpuPct, float rxKbps) {
        SharedPreferences p = sp(ctx);
        String cHist = pushHist(p.getString("btop_cpu_hist", ""), Math.round(cpuPct));
        String rHist = pushHist(p.getString("btop_rx_hist", ""), Math.round(Math.min(9999f, rxKbps)));
        p.edit().putString("btop_cpu_hist", cHist).putString("btop_rx_hist", rHist).apply();
    }

    private static String pushHist(String existing, int val) {
        String[] parts = existing.isEmpty() ? new String[0] : existing.split(",");
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, parts.length - 15);
        for (int i = start; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                if (sb.length() > 0) sb.append(',');
                sb.append(parts[i]);
            }
        }
        if (sb.length() > 0) sb.append(',');
        sb.append(val);
        return sb.toString();
    }

    public static float[] getBtopCpuHist(Context ctx) {
        return parseHist(sp(ctx).getString("btop_cpu_hist", "28,34,42,38,51,45,40"));
    }

    public static float[] getBtopRxHist(Context ctx) {
        return parseHist(sp(ctx).getString("btop_rx_hist", "4,12,8,24,18,10,14"));
    }

    private static float[] parseHist(String raw) {
        String[] parts = raw.split(",");
        float[] out = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { out[i] = Float.parseFloat(parts[i]); } catch (Exception e) { out[i] = 0f; }
        }
        return out;
    }

    public static long[] getLastNetSample(Context ctx) {
        SharedPreferences p = sp(ctx);
        return new long[] {
            p.getLong("net_rx_bytes", -1L),
            p.getLong("net_tx_bytes", -1L),
            p.getLong("net_sample_ms", 0L)
        };
    }

    public static void setLastNetSample(Context ctx, long rx, long tx, long ms) {
        sp(ctx).edit().putLong("net_rx_bytes", rx).putLong("net_tx_bytes", tx).putLong("net_sample_ms", ms).apply();
    }

    // --- Now Playing ---
    public static void setNowPlaying(Context ctx, String artist, String title, boolean playing, long posMs, long durMs) {
        sp(ctx).edit()
                .putString("np_artist", artist == null ? "" : artist)
                .putString("np_title", title == null ? "" : title)
                .putBoolean("np_playing", playing)
                .putLong("np_pos_ms", posMs)
                .putLong("np_dur_ms", durMs)
                .putLong("np_upd_ms", System.currentTimeMillis())
                .apply();
    }

    public static String getNpArtist(Context ctx) { return sp(ctx).getString("np_artist", ""); }
    public static String getNpTitle(Context ctx) { return sp(ctx).getString("np_title", ""); }
    public static boolean isNpPlaying(Context ctx) { return sp(ctx).getBoolean("np_playing", false); }
    public static long getNpPosMs(Context ctx) { return sp(ctx).getLong("np_pos_ms", 0L); }
    public static long getNpDurMs(Context ctx) { return sp(ctx).getLong("np_dur_ms", 0L); }

    // --- Netstat Ping ---
    public static int getLastPingMs(Context ctx) { return sp(ctx).getInt("ping_ms", -1); }
    public static long getLastPingTime(Context ctx) { return sp(ctx).getLong("ping_at_ms", 0L); }
    public static void setLastPing(Context ctx, int rttMs) {
        sp(ctx).edit().putInt("ping_ms", rttMs).putLong("ping_at_ms", System.currentTimeMillis()).apply();
    }

    // --- Toggle Action Widget ---
    public static final int TOGGLE_TORCH = 0;
    public static final int TOGGLE_WIFI = 1;
    public static final int TOGGLE_TERMUX = 2;

    public static int getToggleMode(Context ctx) { return sp(ctx).getInt("toggle_mode", TOGGLE_TORCH); }
    public static void setToggleMode(Context ctx, int mode) { sp(ctx).edit().putInt("toggle_mode", mode % 3).apply(); }
    public static boolean isTorchOn(Context ctx) { return sp(ctx).getBoolean("torch_on", false); }
    public static void setTorchOn(Context ctx, boolean on) { sp(ctx).edit().putBoolean("torch_on", on).apply(); }

    // --- Fastfetch Distro Logo ---
    public static int getDistroLogo(Context ctx) { return sp(ctx).getInt("ff_distro", 0); }
    public static void setDistroLogo(Context ctx, int idx) { sp(ctx).edit().putInt("ff_distro", idx).apply(); }

    // --- CRT Scanlines ---
    public static boolean isScanlines(Context ctx) { return sp(ctx).getBoolean("crt_scanlines", false); }
    public static void setScanlines(Context ctx, boolean on) { sp(ctx).edit().putBoolean("crt_scanlines", on).apply(); }

    // --- Game of Life ---
    public static String getLifeGrid(Context ctx) { return sp(ctx).getString("life_grid", null); }
    public static int getLifeGen(Context ctx) { return sp(ctx).getInt("life_gen", 0); }
    public static void setLifeState(Context ctx, String grid, int gen) {
        sp(ctx).edit().putString("life_grid", grid).putInt("life_gen", gen).apply();
    }

    // --- RNG Terminal ---
    public static String getRngOutput(Context ctx) { return sp(ctx).getString("rng_out", "17"); }
    public static String getRngModeLabel(Context ctx) { return sp(ctx).getString("rng_mode", "D20"); }
    public static void setRngResult(Context ctx, String mode, String out) {
        sp(ctx).edit().putString("rng_mode", mode).putString("rng_out", out).apply();
    }

    // --- Distro Logo Widget Color Mode ---
    public static boolean isDistroColor(Context ctx) { return sp(ctx).getBoolean("distro_color", true); }
    public static void setDistroColor(Context ctx, boolean color) { sp(ctx).edit().putBoolean("distro_color", color).apply(); }

    // --- Animated Dance Style (5 styles) ---
    public static int getDanceStyle(Context ctx) { return sp(ctx).getInt("dance_style", 0); }
    public static void setDanceStyle(Context ctx, int st) { sp(ctx).edit().putInt("dance_style", Math.abs(st) % 5).apply(); }

    // --- Meme Cats ---
    public static int getMemeCatIndex(Context ctx) { return sp(ctx).getInt("meme_cat_idx", 0); }
    public static void setMemeCatIndex(Context ctx, int idx) { sp(ctx).edit().putInt("meme_cat_idx", Math.abs(idx) % 4).apply(); }

    // --- Btop Display Modes (0=CORES, 1=PROCS, 2=POWER_MA) ---
    public static int getBtopMode(Context ctx) { return Math.abs(sp(ctx).getInt("btop_mode", 0)) % 3; }
    public static void setBtopMode(Context ctx, int mode) { sp(ctx).edit().putInt("btop_mode", Math.abs(mode) % 3).apply(); }

    public static void appendBtopMaSample(Context ctx, int absMa) {
        SharedPreferences p = sp(ctx);
        String maHist = pushHist(p.getString("btop_ma_hist", ""), Math.max(10, Math.min(9999, absMa)));
        p.edit().putString("btop_ma_hist", maHist).apply();
    }

    public static float[] getBtopMaHist(Context ctx) {
        return parseHist(sp(ctx).getString("btop_ma_hist", "320,380,410,360,440,390,350"));
    }

    // --- Crypto & Currency Ticker (25+ assets across 4 selectable slots + quote currency) ---
    public static String getCryptoCache(Context ctx) { return sp(ctx).getString("crypto_cache", null); }
    public static long getCryptoLastSync(Context ctx) { return sp(ctx).getLong("crypto_sync_ms", 0L); }
    public static void setCryptoCache(Context ctx, String json) {
        sp(ctx).edit()
                .putString("crypto_cache", json)
                .putLong("crypto_sync_ms", System.currentTimeMillis())
                .apply();
    }

    private static final String[] DEFAULT_CRYPTO_SLOTS = { "BTC", "TON", "ETH", "USD/RUB" };

    public static String[] getCryptoSlots(Context ctx) {
        String raw = sp(ctx).getString("crypto_slots_csv", "BTC,TON,ETH,USD/RUB");
        String[] parts = (raw == null || raw.trim().isEmpty()) ? new String[0] : raw.split(",");
        String[] out = new String[4];
        for (int i = 0; i < 4; i++) {
            String k = (i < parts.length) ? parts[i].trim().toUpperCase(Locale.US) : "";
            out[i] = k.isEmpty() ? DEFAULT_CRYPTO_SLOTS[i] : k;
        }
        return out;
    }

    public static void setCryptoSlots(Context ctx, String[] slots) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i > 0) sb.append(',');
            String k = (slots != null && i < slots.length && slots[i] != null && !slots[i].trim().isEmpty())
                    ? slots[i].trim().toUpperCase(Locale.US) : DEFAULT_CRYPTO_SLOTS[i];
            sb.append(k);
        }
        sp(ctx).edit()
                .putString("crypto_slots_csv", sb.toString())
                .putLong("crypto_sync_ms", 0L)
                .apply();
    }

    public static String getCryptoQuoteCurrency(Context ctx) {
        String q = sp(ctx).getString("crypto_quote", "USD");
        if ("RUB".equalsIgnoreCase(q)) return "RUB";
        if ("EUR".equalsIgnoreCase(q)) return "EUR";
        return "USD";
    }

    public static void setCryptoQuoteCurrency(Context ctx, String quote) {
        String q = "USD";
        if ("RUB".equalsIgnoreCase(quote)) q = "RUB";
        else if ("EUR".equalsIgnoreCase(quote)) q = "EUR";
        sp(ctx).edit()
                .putString("crypto_quote", q)
                .putLong("crypto_sync_ms", 0L)
                .apply();
    }

    public static int getCryptoCoin(Context ctx) { return Math.abs(sp(ctx).getInt("crypto_coin", 0)) % 4; }
    public static void setCryptoCoin(Context ctx, int idx) { sp(ctx).edit().putInt("crypto_coin", Math.abs(idx) % 4).apply(); }

    public static int getCryptoCompactCoin(Context ctx) { return Math.abs(sp(ctx).getInt("crypto_compact_coin", 0)) % 4; }
    public static void setCryptoCompactCoin(Context ctx, int idx) { sp(ctx).edit().putInt("crypto_compact_coin", Math.abs(idx) % 4).apply(); }

    // --- 3D ASCII Shapes (0=DONUT, 1=CUBE, 2=PYRAMID) ---
    public static int getAscii3dShape(Context ctx) { return Math.abs(sp(ctx).getInt("ascii3d_shape", 0)) % 3; }
    public static void setAscii3dShape(Context ctx, int shape) { sp(ctx).edit().putInt("ascii3d_shape", Math.abs(shape) % 3).apply(); }

    // --- Cava Style (0=ASCII BLOCKS, 1=MIRROR WAVE, 2=TERMINAL PEAK, 3=ROUND BARS) ---
    public static int getCavaStyle(Context ctx) { return Math.abs(sp(ctx).getInt("cava_style", 0)) % 4; }
    public static void setCavaStyle(Context ctx, int st) { sp(ctx).edit().putInt("cava_style", Math.abs(st) % 4).apply(); }

    // --- Lightning String Visualizer (0=TESLA ARC, 1=DUAL HARMONIC, 2=SURGE SPIKE) ---
    public static int getLightningMode(Context ctx) { return Math.abs(sp(ctx).getInt("lightning_mode", 0)) % 3; }
    public static void setLightningMode(Context ctx, int m) { sp(ctx).edit().putInt("lightning_mode", Math.abs(m) % 3).apply(); }

    // --- Gothic ASCII Eye Theme (0=ASH, 1=CRIMSON, 2=VIOLET, 3=ROSE) ---
    public static int getAsciiEyeTheme(Context ctx) { return Math.abs(sp(ctx).getInt("ascii_eye_theme", 1)) % 4; }
    public static void setAsciiEyeTheme(Context ctx, int t) { sp(ctx).edit().putInt("ascii_eye_theme", Math.abs(t) % 4).apply(); }

    // --- Clean / No-Header Art Mode ---
    public static boolean isCleanArt(Context ctx) { return sp(ctx).getBoolean("clean_art_mode", false); }
    public static void setCleanArt(Context ctx, boolean clean) { sp(ctx).edit().putBoolean("clean_art_mode", clean).apply(); }

    // --- CMatrix Color Mode (0=MATRIX GREEN, 1=MONO, 2=CYBER CYAN) ---
    public static int getCmatrixMode(Context ctx) { return Math.abs(sp(ctx).getInt("cmatrix_mode", 0)) % 3; }
    public static void setCmatrixMode(Context ctx, int m) { sp(ctx).edit().putInt("cmatrix_mode", Math.abs(m) % 3).apply(); }

    // --- Singularity Black Hole Theme (0=MONO, 1=AMBER, 2=VIOLET) ---
    public static int getBlackHoleTheme(Context ctx) { return Math.abs(sp(ctx).getInt("blackhole_theme", 0)) % 3; }
    public static void setBlackHoleTheme(Context ctx, int t) { sp(ctx).edit().putInt("blackhole_theme", Math.abs(t) % 3).apply(); }

    // --- Widget-only Tap Variations (no MainActivity launch) ---
    public static boolean isBonsaiColor(Context ctx) { return sp(ctx).getBoolean("bonsai_color", false); }
    public static void setBonsaiColor(Context ctx, boolean col) { sp(ctx).edit().putBoolean("bonsai_color", col).apply(); }

    public static boolean isNoteCleanMode(Context ctx) { return sp(ctx).getBoolean("note_clean", false); }
    public static void setNoteCleanMode(Context ctx, boolean clean) { sp(ctx).edit().putBoolean("note_clean", clean).apply(); }

    public static boolean isSysAsciiBars(Context ctx) { return sp(ctx).getBoolean("sys_ascii_bars", false); }
    public static void setSysAsciiBars(Context ctx, boolean ascii) { sp(ctx).edit().putBoolean("sys_ascii_bars", ascii).apply(); }

    // --- Accent Color (0 = Pure Mono, otherwise ARGB 0xFFRRGGBB; or Material 3 dynamic source) ---
    public static final int ACCENT_SRC_CUSTOM = 0;
    public static final int ACCENT_SRC_M3 = 1;

    public static int getAccentColor(Context ctx) {
        return sp(ctx).getInt("accent_color", 0);
    }

    public static void setAccentColor(Context ctx, int argb) {
        int clean = (argb == 0) ? 0 : (0xFF000000 | (argb & 0x00FFFFFF));
        sp(ctx).edit()
                .putInt("accent_src", ACCENT_SRC_CUSTOM)
                .putInt("accent_color", clean)
                .apply();
    }

    public static int getAccentSource(Context ctx) {
        return sp(ctx).getInt("accent_src", ACCENT_SRC_CUSTOM);
    }

    public static int getAccentM3Slot(Context ctx) {
        return Math.abs(sp(ctx).getInt("accent_m3_slot", 0)) % 3;
    }

    public static void setAccentMaterial3(Context ctx, int slot) {
        sp(ctx).edit()
                .putInt("accent_src", ACCENT_SRC_M3)
                .putInt("accent_m3_slot", Math.abs(slot) % 3)
                .apply();
    }

    // --- World Clock Selectable Cities (4 slots) ---
    private static final String[] DEFAULT_WORLD_ZONES = { "LOCAL", "UTC", "NYC", "TYO" };

    public static String[] getWorldZones(Context ctx) {
        String raw = sp(ctx).getString("world_zones_csv", "LOCAL,UTC,NYC,TYO");
        String[] parts = (raw == null || raw.trim().isEmpty()) ? new String[0] : raw.split(",");
        String[] out = new String[4];
        for (int i = 0; i < 4; i++) {
            String k = (i < parts.length) ? parts[i].trim().toUpperCase(Locale.US) : "";
            out[i] = k.isEmpty() ? DEFAULT_WORLD_ZONES[i] : k;
        }
        return out;
    }

    public static void setWorldZones(Context ctx, String[] zones) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i > 0) sb.append(',');
            String z = (zones != null && i < zones.length && zones[i] != null && !zones[i].trim().isEmpty())
                    ? zones[i].trim().toUpperCase(Locale.US) : DEFAULT_WORLD_ZONES[i];
            sb.append(z);
        }
        sp(ctx).edit().putString("world_zones_csv", sb.toString()).apply();
    }

    // --- Universal Micro-Animations (enabled by default, auto-pauses on SCREEN_OFF) ---
    public static boolean isMicroAnimEnabled(Context ctx) {
        return sp(ctx).getBoolean("micro_anim_enabled", true);
    }

    public static void setMicroAnimEnabled(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean("micro_anim_enabled", enabled).apply();
    }

    // --- Fastfetch Custom User Handle ---
    public static String getFastfetchHost(Context ctx) {
        String s = sp(ctx).getString("ff_user_handle", "zen");
        return (s == null || s.trim().isEmpty()) ? "zen" : s.trim();
    }

    public static void setFastfetchHost(Context ctx, String handle) {
        String clean = (handle == null) ? "zen" : handle.trim();
        if (clean.isEmpty()) clean = "zen";
        sp(ctx).edit().putString("ff_user_handle", clean).apply();
    }

    // --- Cozy Ambient Hearth Scene (0=FIREPLACE, 1=RAIN WINDOW, 2=STAR WARP) ---
    public static int getHearthScene(Context ctx) { return Math.abs(sp(ctx).getInt("hearth_scene", 0)) % 3; }
    public static void setHearthScene(Context ctx, int s) { sp(ctx).edit().putInt("hearth_scene", Math.abs(s) % 3).apply(); }

    // --- Storage & RAM Gauge Mode (0=OVERVIEW, 1=SWAP/ZRAM & UPTIME) ---
    public static int getStorageMode(Context ctx) { return Math.abs(sp(ctx).getInt("storage_mode", 0)) % 2; }
    public static void setStorageMode(Context ctx, int m) { sp(ctx).edit().putInt("storage_mode", Math.abs(m) % 2).apply(); }

    // --- ASCII Pet / Tamagotchi Neko ---
    public static int getPetHunger(Context ctx) {
        long last = sp(ctx).getLong("pet_last_ms", 0L);
        int base = sp(ctx).getInt("pet_hunger", 82);
        if (last <= 0L) return base;
        int decay = (int) ((System.currentTimeMillis() - last) / (45L * 60_000L));
        return Math.max(15, Math.min(100, base - decay));
    }

    public static int getPetMood(Context ctx) {
        long last = sp(ctx).getLong("pet_last_ms", 0L);
        int base = sp(ctx).getInt("pet_mood", 88);
        if (last <= 0L) return base;
        int decay = (int) ((System.currentTimeMillis() - last) / (50L * 60_000L));
        return Math.max(20, Math.min(100, base - decay));
    }

    public static int getPetXp(Context ctx) {
        return sp(ctx).getInt("pet_xp", 42);
    }

    public static int getPetAction(Context ctx) {
        return Math.abs(sp(ctx).getInt("pet_action", 0)) % 3; // 0=IDLE, 1=FED, 2=LOVED
    }

    public static void feedPet(Context ctx) {
        int hunger = Math.min(100, getPetHunger(ctx) + 22);
        int mood = Math.min(100, getPetMood(ctx) + 8);
        int xp = getPetXp(ctx) + 12;
        sp(ctx).edit()
                .putInt("pet_hunger", hunger)
                .putInt("pet_mood", mood)
                .putInt("pet_xp", xp)
                .putInt("pet_action", 1)
                .putLong("pet_last_ms", System.currentTimeMillis())
                .apply();
    }

    public static void lovePet(Context ctx) {
        int hunger = getPetHunger(ctx);
        int mood = Math.min(100, getPetMood(ctx) + 20);
        int xp = getPetXp(ctx) + 15;
        sp(ctx).edit()
                .putInt("pet_hunger", hunger)
                .putInt("pet_mood", mood)
                .putInt("pet_xp", xp)
                .putInt("pet_action", 2)
                .putLong("pet_last_ms", System.currentTimeMillis())
                .apply();
    }

    // --- Live Stopwatch / Chrono ---
    public static boolean isChronoRunning(Context ctx) {
        return sp(ctx).getBoolean("chrono_running", false);
    }

    public static long getChronoElapsedBaseMs(Context ctx) {
        return sp(ctx).getLong("chrono_accum_ms", 0L);
    }

    public static long getChronoStartRealtime(Context ctx) {
        return sp(ctx).getLong("chrono_start_rt", 0L);
    }

    public static long getChronoTotalMs(Context ctx) {
        long accum = getChronoElapsedBaseMs(ctx);
        if (!isChronoRunning(ctx)) return accum;
        long rt = getChronoStartRealtime(ctx);
        return accum + Math.max(0L, android.os.SystemClock.elapsedRealtime() - rt);
    }

    public static void toggleChrono(Context ctx) {
        if (isChronoRunning(ctx)) {
            long total = getChronoTotalMs(ctx);
            sp(ctx).edit()
                    .putBoolean("chrono_running", false)
                    .putLong("chrono_accum_ms", total)
                    .apply();
        } else {
            sp(ctx).edit()
                    .putBoolean("chrono_running", true)
                    .putLong("chrono_start_rt", android.os.SystemClock.elapsedRealtime())
                    .apply();
        }
    }

    public static void resetChrono(Context ctx) {
        sp(ctx).edit()
                .putBoolean("chrono_running", false)
                .putLong("chrono_accum_ms", 0L)
                .putLong("chrono_start_rt", 0L)
                .apply();
    }

    // --- Retro CRT TV 90s-00s Channel (0..4) ---
    public static int getTvChannel(Context ctx) { return Math.abs(sp(ctx).getInt("retro_tv_ch", 0)) % 5; }
    public static void setTvChannel(Context ctx, int ch) { sp(ctx).edit().putInt("retro_tv_ch", Math.abs(ch) % 5).apply(); }

    // --- TUI System Logs (dmesg / journalctl) ---
    public static int getLogsMode(Context ctx) { return Math.abs(sp(ctx).getInt("syslogs_mode", 0)) % 3; }
    public static void setLogsMode(Context ctx, int m) { sp(ctx).edit().putInt("syslogs_mode", Math.abs(m) % 3).apply(); }

    // --- ASCII Coder Tamagotchi ---
    public static int getCoderMode(Context ctx) { return Math.abs(sp(ctx).getInt("coder_mode", 0)) % 3; }
    public static void setCoderMode(Context ctx, int m) { sp(ctx).edit().putInt("coder_mode", Math.abs(m) % 3).apply(); }
    public static int getCoderBuildPct(Context ctx) { return sp(ctx).getInt("coder_pct", 42); }
    public static void bumpCoderBuild(Context ctx) {
        int next = (getCoderBuildPct(ctx) + 17) % 100;
        sp(ctx).edit().putInt("coder_pct", next).apply();
    }

    // --- Holiday / New Year ASCII Widgets ---
    public static int getGarlandStyle(Context ctx) { return Math.abs(sp(ctx).getInt("xmas_garland", 0)) % 3; }
    public static void setGarlandStyle(Context ctx, int s) { sp(ctx).edit().putInt("xmas_garland", Math.abs(s) % 3).apply(); }
    public static int getXmasTreeStyle(Context ctx) { return Math.abs(sp(ctx).getInt("xmas_tree", 0)) % 3; }
    public static void setXmasTreeStyle(Context ctx, int s) { sp(ctx).edit().putInt("xmas_tree", Math.abs(s) % 3).apply(); }
    public static int getSnowmanStyle(Context ctx) { return Math.abs(sp(ctx).getInt("xmas_snowman", 0)) % 3; }
    public static void setSnowmanStyle(Context ctx, int s) { sp(ctx).edit().putInt("xmas_snowman", Math.abs(s) % 3).apply(); }
    public static int getSnowballMode(Context ctx) { return Math.abs(sp(ctx).getInt("xmas_snowball", 0)) % 2; }
    public static void setSnowballMode(Context ctx, int m) { sp(ctx).edit().putInt("xmas_snowball", Math.abs(m) % 2).apply(); }

    // --- Water Ripple / Perlin 3D Terrain Mode (0..2) ---
    public static int getRippleMode(Context ctx) { return Math.abs(sp(ctx).getInt("ripple_mode", 0)) % 3; }
    public static void setRippleMode(Context ctx, int m) { sp(ctx).edit().putInt("ripple_mode", Math.abs(m) % 3).apply(); }

    // --- Custom Widget Constructor (v2.7) + Deep Editor profiles (v3) ---
    public static final int CUSTOM_PROFILE_COUNT = 4;

    private static int clampProfile(int slot) {
        return Math.max(0, Math.min(CUSTOM_PROFILE_COUNT - 1, slot));
    }

    public static int getCustomActiveProfile(Context ctx) {
        return clampProfile(sp(ctx).getInt("custom_active_slot", 0));
    }

    public static void setCustomActiveProfile(Context ctx, int slot) {
        sp(ctx).edit().putInt("custom_active_slot", clampProfile(slot)).apply();
    }

    public static String getCustomProfileJson(Context ctx, int slot) {
        String s = sp(ctx).getString("custom_slot_json_" + clampProfile(slot), "");
        return s == null ? "" : s;
    }

    /** Writes a profile slot; the active slot is mirrored into the legacy key used by the widget provider. */
    public static void setCustomProfileJson(Context ctx, int slot, String json) {
        int s = clampProfile(slot);
        String val = json == null ? "" : json;
        SharedPreferences.Editor e = sp(ctx).edit().putString("custom_slot_json_" + s, val);
        if (s == getCustomActiveProfile(ctx)) {
            e.putString("custom_widget_json", val);
        }
        e.apply();
    }

    public static String getCustomProfileName(Context ctx, int slot) {
        String n = sp(ctx).getString("custom_slot_name_" + clampProfile(slot), null);
        return (n == null || n.trim().isEmpty()) ? ("P" + (clampProfile(slot) + 1)) : n.trim();
    }

    public static void setCustomProfileName(Context ctx, int slot, String name) {
        String clean = name == null ? "" : name.trim().toUpperCase(Locale.US);
        if (clean.length() > 10) clean = clean.substring(0, 10);
        SharedPreferences.Editor e = sp(ctx).edit();
        if (clean.isEmpty()) {
            e.remove("custom_slot_name_" + clampProfile(slot));
        } else {
            e.putString("custom_slot_name_" + clampProfile(slot), clean);
        }
        e.apply();
    }

    /** One-time migration of the legacy single custom widget JSON into profile slot 1. */
    public static void ensureCustomProfiles(Context ctx) {
        SharedPreferences p = sp(ctx);
        boolean any = false;
        for (int i = 0; i < CUSTOM_PROFILE_COUNT; i++) {
            if (p.contains("custom_slot_json_" + i)) { any = true; break; }
        }
        if (any) return;
        String legacy = p.getString("custom_widget_json", "");
        if (legacy == null || legacy.trim().isEmpty()) {
            legacy = CustomWidgetSpec.preset(0).toJson();
        }
        p.edit()
                .putString("custom_slot_json_0", legacy)
                .putInt("custom_active_slot", 0)
                .apply();
    }

    public static String getCustomWidgetJson(Context ctx) {
        SharedPreferences p = sp(ctx);
        int active = clampProfile(p.getInt("custom_active_slot", 0));
        String slotJson = p.getString("custom_slot_json_" + active, null);
        if (slotJson != null && !slotJson.trim().isEmpty()) return slotJson;
        String legacy = p.getString("custom_widget_json", "");
        return legacy == null ? "" : legacy;
    }

    public static void setCustomWidgetJson(Context ctx, String json) {
        String val = json == null ? "" : json;
        int active = getCustomActiveProfile(ctx);
        sp(ctx).edit()
                .putString("custom_widget_json", val)
                .putString("custom_slot_json_" + active, val)
                .apply();
    }

    // --- Photo & Video -> ASCII Art Multi-Slot Widget (v2.8) ---
    public static final int PHOTO_COLOR_1TO1 = 0;
    public static final int PHOTO_COLOR_MONO = 1;
    public static final int PHOTO_COLOR_ACCENT = 2;
    public static final int PHOTO_FX_NONE = 0; // Default: no twinkle effects on pictures
    public static final int PHOTO_FX_STARS = 1;
    public static final int PHOTO_SLOT_COUNT = 4;

    public static int getPhotoAsciiMode(Context ctx) { return Math.abs(sp(ctx).getInt("photo_ascii_mode", PHOTO_COLOR_1TO1)) % 3; }
    public static void setPhotoAsciiMode(Context ctx, int m) { sp(ctx).edit().putInt("photo_ascii_mode", Math.abs(m) % 3).apply(); }

    public static int getPhotoAsciiFx(Context ctx) { return Math.abs(sp(ctx).getInt("photo_ascii_fx", PHOTO_FX_NONE)) % 2; }
    public static void setPhotoAsciiFx(Context ctx, int fx) { sp(ctx).edit().putInt("photo_ascii_fx", Math.abs(fx) % 2).apply(); }

    public static int getPhotoAsciiDensity(Context ctx) { return Math.abs(sp(ctx).getInt("photo_ascii_dens", 1)) % 3; }
    public static void setPhotoAsciiDensity(Context ctx, int d) { sp(ctx).edit().putInt("photo_ascii_dens", Math.abs(d) % 3).apply(); }

    public static int getPhotoAsciiContrast(Context ctx) { return Math.abs(sp(ctx).getInt("photo_ascii_ctr", 1)) % 3; }
    public static void setPhotoAsciiContrast(Context ctx, int c) { sp(ctx).edit().putInt("photo_ascii_ctr", Math.abs(c) % 3).apply(); }

    public static int getPhotoActiveSlot(Context ctx) {
        return Math.abs(sp(ctx).getInt("photo_active_slot", 0)) % PHOTO_SLOT_COUNT;
    }

    public static void setPhotoActiveSlot(Context ctx, int slot) {
        sp(ctx).edit().putInt("photo_active_slot", Math.abs(slot) % PHOTO_SLOT_COUNT).apply();
    }

    public static int getPhotoWidgetSlot(Context ctx, int appWidgetId) {
        if (appWidgetId <= 0) return getPhotoActiveSlot(ctx);
        String key = "photo_wid_slot_" + appWidgetId;
        if (!sp(ctx).contains(key)) return getPhotoActiveSlot(ctx);
        return Math.abs(sp(ctx).getInt(key, 0)) % PHOTO_SLOT_COUNT;
    }

    public static void setPhotoWidgetSlot(Context ctx, int appWidgetId, int slot) {
        if (appWidgetId <= 0) return;
        sp(ctx).edit().putInt("photo_wid_slot_" + appWidgetId, Math.abs(slot) % PHOTO_SLOT_COUNT).apply();
    }

    public static void clearPhotoWidgetSlot(Context ctx, int appWidgetId) {
        sp(ctx).edit().remove("photo_wid_slot_" + appWidgetId).apply();
    }

    // --- Standalone Linux Eye-Candy Widgets (v2.9) ---
    public static int getLavatMode(Context ctx) { return Math.abs(sp(ctx).getInt("lavat_mode", 0)) % 4; }
    public static void setLavatMode(Context ctx, int m) { sp(ctx).edit().putInt("lavat_mode", Math.abs(m) % 4).apply(); }
    public static int getAquariumMode(Context ctx) { return Math.abs(sp(ctx).getInt("aquarium_mode", 0)) % 3; }
    public static void setAquariumMode(Context ctx, int m) { sp(ctx).edit().putInt("aquarium_mode", Math.abs(m) % 3).apply(); }
    public static int getPipesMode(Context ctx) { return Math.abs(sp(ctx).getInt("pipes_mode", 0)) % 3; }
    public static void setPipesMode(Context ctx, int m) { sp(ctx).edit().putInt("pipes_mode", Math.abs(m) % 3).apply(); }
    public static int getSlTrainMode(Context ctx) { return Math.abs(sp(ctx).getInt("sl_train_mode", 0)) % 3; }
    public static void setSlTrainMode(Context ctx, int m) { sp(ctx).edit().putInt("sl_train_mode", Math.abs(m) % 3).apply(); }
}
