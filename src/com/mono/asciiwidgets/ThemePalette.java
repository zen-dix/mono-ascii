package com.mono.asciiwidgets;

import android.content.Context;
import android.content.res.Configuration;

public final class ThemePalette {
    public final int bg;
    public final int bgElevated;
    public final int border;
    public final int inkPrimary;
    public final int inkSecondary;
    public final int inkMuted;
    public final int[] levelColors; // 5 monochrome shades (0 = empty, 4 = max)
    public final String[] asciiLevels; // 5 glyph levels matching style
    public final boolean isLight;
    public final int bgDrawableRes;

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
            int[] levelColors, String[] asciiLevels, boolean isLight, int bgDrawableRes) {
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

        int gIdx = (style == Prefs.STYLE_CHARS) ? 1 : (style == Prefs.STYLE_DOTS ? 2 : 0);
        String[] glyphs = GLYPH_BANKS[gIdx];

        if (useLight) {
            return new ThemePalette(
                    0xFFF8F8FA,
                    0xFFEEEEF2,
                    0xFFD4D4D8,
                    0xFF09090B,
                    0xFF52525B,
                    0xFFA1A1AA,
                    LIGHT_LEVELS,
                    glyphs,
                    true,
                    R.drawable.bg_mono_paper
            );
        } else if (glass) {
            return new ThemePalette(
                    0xC809090B,
                    0xAA18181B,
                    0x6652525B,
                    0xFFFAFAFA,
                    0xFFD4D4D8,
                    0xFF8A8A94,
                    GLASS_LEVELS,
                    glyphs,
                    false,
                    R.drawable.bg_mono_glass
            );
        } else {
            return new ThemePalette(
                    0xFF09090B,
                    0xFF141417,
                    0xFF27272A,
                    0xFFFAFAFA,
                    0xFFA1A1AA,
                    0xFF787882,
                    DARK_LEVELS,
                    glyphs,
                    false,
                    R.drawable.widget_bg_mask
            );
        }
    }
}
