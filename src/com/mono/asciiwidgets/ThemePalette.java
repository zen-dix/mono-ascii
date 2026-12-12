package com.mono.asciiwidgets;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;

public final class ThemePalette {
    public final int bg;
    public final int bgElevated;
    public final int border;
    public final int inkPrimary;
    public final int inkSecondary;
    public final int inkMuted;
    public final int[] levelColors; // 5 shades (0 = empty, 4 = max)
    public final String[] asciiLevels; // 5 glyph levels matching style
    public final boolean isLight;
    public final int bgDrawableRes;
    public final int bgTuiDrawableRes;
    public final int accent;
    public final int accentSoft;
    public final int accentTextOn;
    public final boolean hasAccent;

    private static final String[][] GLYPH_BANKS = {
        { "░", "▒", "▓", "▓", "█" },
        { "·", ":", "+", "*", "#" },
        { "·", "∘", "○", "◎", "●" }
    };

    private static final int[] LIGHT_LEVELS = { 0xFFE4E4E7, 0xFFA1A1AA, 0xFF71717A, 0xFF3F3F46, 0xFF09090B };
    private static final int[] GLASS_LEVELS = { 0x5527272A, 0xFF52525B, 0xFF8A8A93, 0xFFD4D4D8, 0xFFFFFFFF };
    private static final int[] DARK_LEVELS  = { 0xFF18181B, 0xFF3F3F46, 0xFF71717A, 0xFFB4B4BC, 0xFFFAFAFA };

    private ThemePalette(
            int bg, int bgElevated, int border,
            int inkPrimary, int inkSecondary, int inkMuted,
            int[] levelColors, String[] asciiLevels, boolean isLight, int bgDrawableRes, int bgTuiDrawableRes,
            int accent, int accentSoft, int accentTextOn, boolean hasAccent) {
        this.bg = bg;
        this.bgElevated = bgElevated;
        this.border = border;
        this.inkPrimary = inkPrimary;
        this.inkSecondary = inkSecondary;
        this.inkMuted = inkMuted;
        this.levelColors = levelColors;
        this.asciiLevels = asciiLevels;
        this.isLight = isLight;
        this.bgDrawableRes = bgDrawableRes;
        this.bgTuiDrawableRes = bgTuiDrawableRes;
        this.accent = accent;
        this.accentSoft = accentSoft;
        this.accentTextOn = accentTextOn;
        this.hasAccent = hasAccent;
    }

    public static int mixColor(int c0, int c1, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int a = Math.round(Color.alpha(c0) + (Color.alpha(c1) - Color.alpha(c0)) * clamped);
        int r = Math.round(Color.red(c0) + (Color.red(c1) - Color.red(c0)) * clamped);
        int g = Math.round(Color.green(c0) + (Color.green(c1) - Color.green(c0)) * clamped);
        int b = Math.round(Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * clamped);
        return Color.argb(a, r, g, b);
    }

    private static float luminance(int c) {
        return (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)) / 255f;
    }

    public static int getMaterial3Color(Context ctx, int slot, boolean lightTheme) {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            int resId;
            switch (Math.abs(slot) % 3) {
                case 1:
                    resId = lightTheme ? android.R.color.system_accent2_600 : android.R.color.system_accent2_300;
                    break;
                case 2:
                    resId = lightTheme ? android.R.color.system_accent3_600 : android.R.color.system_accent3_300;
                    break;
                default:
                    resId = lightTheme ? android.R.color.system_accent1_600 : android.R.color.system_accent1_300;
                    break;
            }
            try {
                return ctx.getColor(resId);
            } catch (Throwable ignored) {}
        }
        int[] fallback = { 0xFF6750A4, 0xFF625B71, 0xFF7D5260 };
        return fallback[Math.abs(slot) % 3];
    }

    public static int getEffectiveAccentRaw(Context ctx, boolean useLight) {
        if (Prefs.getAccentSource(ctx) == Prefs.ACCENT_SRC_M3) {
            return getMaterial3Color(ctx, Prefs.getAccentM3Slot(ctx), useLight);
        }
        return Prefs.getAccentColor(ctx);
    }

    public static ThemePalette resolve(Context ctx) {
        int theme = Prefs.getTheme(ctx);
        int style = Prefs.getAsciiStyle(ctx);

        boolean useLight = false;
        boolean glass = false;
        if (theme == Prefs.THEME_PAPER) {
            useLight = true;
        } else if (theme == Prefs.THEME_GLASS) {
            glass = true;
        } else if (theme == Prefs.THEME_AUTO) {
            int uiMode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            useLight = (uiMode != Configuration.UI_MODE_NIGHT_YES);
        }

        int rawAccent = getEffectiveAccentRaw(ctx, useLight);

        int gIdx = (style == Prefs.STYLE_CHARS) ? 1 : (style == Prefs.STYLE_DOTS ? 2 : 0);
        String[] glyphs = GLYPH_BANKS[gIdx];

        int bg;
        int bgElevated;
        int border;
        int inkPrimary;
        int inkSecondary;
        int inkMuted;
        int[] baseLevels;
        int bgDrawableRes;
        int bgTuiDrawableRes;

        if (useLight) {
            bg = 0xFFF8F8FA;
            bgElevated = 0xFFEEEEF2;
            border = 0xFFD4D4D8;
            inkPrimary = 0xFF09090B;
            inkSecondary = 0xFF52525B;
            inkMuted = 0xFFA1A1AA;
            baseLevels = LIGHT_LEVELS;
            bgDrawableRes = R.drawable.bg_mono_paper;
            bgTuiDrawableRes = R.drawable.bg_tui_paper;
        } else if (glass) {
            bg = 0xC809090B;
            bgElevated = 0xAA18181B;
            border = 0x6652525B;
            inkPrimary = 0xFFFAFAFA;
            inkSecondary = 0xFFD4D4D8;
            inkMuted = 0xFF8A8A94;
            baseLevels = GLASS_LEVELS;
            bgDrawableRes = R.drawable.bg_mono_glass;
            bgTuiDrawableRes = R.drawable.bg_tui_glass;
        } else {
            bg = 0xFF09090B;
            bgElevated = 0xFF141417;
            border = 0xFF27272A;
            inkPrimary = 0xFFFAFAFA;
            inkSecondary = 0xFFA1A1AA;
            inkMuted = 0xFF787882;
            baseLevels = DARK_LEVELS;
            bgDrawableRes = R.drawable.widget_bg_mask;
            bgTuiDrawableRes = R.drawable.bg_tui_oled;
        }

        boolean hasAccent = (rawAccent != 0);
        int accent;
        int accentSoft;
        int[] levels;

        if (!hasAccent) {
            accent = inkPrimary;
            accentSoft = baseLevels[2];
            levels = baseLevels;
        } else {
            int norm = 0xFF000000 | (rawAccent & 0x00FFFFFF);
            if (useLight) {
                // Keep bright neon accents legible on light Paper theme
                accent = luminance(norm) > 0.65f ? mixColor(norm, 0xFF09090B, 0.30f) : norm;
            } else {
                // Lift very dark custom colors slightly so they stay legible on OLED dark
                accent = luminance(norm) < 0.18f ? mixColor(norm, 0xFFFFFFFF, 0.32f) : norm;
            }
            accentSoft = mixColor(bgElevated, accent, 0.48f);
            levels = new int[] {
                baseLevels[0],
                mixColor(baseLevels[0], accent, 0.28f),
                mixColor(baseLevels[0], accent, 0.52f),
                mixColor(baseLevels[0], accent, 0.76f),
                accent
            };
        }

        int accentTextOn = luminance(accent) > 0.52f ? 0xFF09090B : 0xFFFAFAFA;

        return new ThemePalette(
                bg, bgElevated, border,
                inkPrimary, inkSecondary, inkMuted,
                levels, glyphs, useLight, bgDrawableRes, bgTuiDrawableRes,
                accent, accentSoft, accentTextOn, hasAccent
        );
    }
}
