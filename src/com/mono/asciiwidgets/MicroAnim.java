package com.mono.asciiwidgets;

import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Coordinates smooth full-width top/bottom crossfading accent scan beams across all
 * standard canvas and text widgets. Zero corner clutter, zero hearts/emojis, zero bitmaps,
 * and auto-pauses cleanly on SCREEN_OFF.
 */
public final class MicroAnim {

    private static final int[] TOP_BEAM_IDS = {
        R.id.micro_top_0, R.id.micro_top_1, R.id.micro_top_2,
        R.id.micro_top_3, R.id.micro_top_4, R.id.micro_top_5
    };

    private static final int[] BOT_BEAM_IDS = {
        R.id.micro_bot_0, R.id.micro_bot_1, R.id.micro_bot_2,
        R.id.micro_bot_3, R.id.micro_bot_4, R.id.micro_bot_5
    };

    private MicroAnim() {}

    public static void bind(Context ctx, RemoteViews rv, Class<?> providerCls, ThemePalette pal) {
        if (rv == null || providerCls == null) return;
        boolean inlineOnly = (providerCls == NoteWidgetProvider.class || providerCls == QuoteWidgetProvider.class);
        boolean active = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);

        int base = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int beamStrong = (0x88 << 24) | (base & 0x00FFFFFF);
        int beamSoft = (0x55 << 24) | (base & 0x00FFFFFF);
        int idleCol = (0x22 << 24) | (base & 0x00FFFFFF);

        rv.setInt(R.id.micro_idle, "setBackgroundColor", idleCol);
        rv.setViewVisibility(R.id.micro_idle, active ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.micro_flipper, active ? View.VISIBLE : View.GONE);

        for (int i = 0; i < TOP_BEAM_IDS.length; i++) {
            rv.setInt(TOP_BEAM_IDS[i], "setBackgroundColor", beamStrong);
        }
        if (!inlineOnly) {
            for (int i = 0; i < BOT_BEAM_IDS.length; i++) {
                rv.setInt(BOT_BEAM_IDS[i], "setBackgroundColor", beamSoft);
            }
        }
    }
}
