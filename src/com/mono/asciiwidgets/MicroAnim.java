package com.mono.asciiwidgets;

import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Binds lightweight, zero-bitmap 6-frame cute ASCII micro-animations
 * into the corner/header of standard canvas & text widgets.
 * Automatically pauses when screen is off/locked or disabled in Studio.
 */
public final class MicroAnim {

    private static final int[] FRAME_IDS = {
        R.id.micro_f0, R.id.micro_f1, R.id.micro_f2,
        R.id.micro_f3, R.id.micro_f4, R.id.micro_f5
    };

    private MicroAnim() {}

    public static void bind(Context ctx, RemoteViews rv, Class<?> providerCls, ThemePalette pal) {
        if (rv == null || providerCls == null) return;
        String[] frames = framesFor(providerCls);
        int color = pal.hasAccent ? pal.accent : pal.inkSecondary;

        boolean active = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        rv.setTextViewText(R.id.micro_idle, frames[0]);
        rv.setTextColor(R.id.micro_idle, pal.inkMuted);
        rv.setViewVisibility(R.id.micro_idle, active ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.micro_flipper, active ? View.VISIBLE : View.GONE);

        for (int i = 0; i < FRAME_IDS.length; i++) {
            rv.setTextViewText(FRAME_IDS[i], frames[i % frames.length]);
            rv.setTextColor(FRAME_IDS[i], (i % 2 == 0) ? color : pal.inkPrimary);
        }
    }

    private static String[] framesFor(Class<?> cls) {
        if (cls == ClockWidgetProvider.class || cls == WorldClockWidgetProvider.class) {
            return new String[] { "◐", "◓", "◑", "◒", "✦", "✧" };
        }
        if (cls == WeatherWidgetProvider.class || cls == WeatherMiniWidgetProvider.class) {
            return new String[] { "✦~", "✧~", "·✦", "~✧", "✦·", "✧~" };
        }
        if (cls == GithubCompactWidgetProvider.class
                || cls == GithubMediumWidgetProvider.class
                || cls == GithubLargeWidgetProvider.class) {
            return new String[] { "▁▃▆", "▃▆█", "▆█▃", "█▃▁", "▃▁▃", "▆▃▁" };
        }
        if (cls == CryptoCompactWidgetProvider.class || cls == CryptoWidgetProvider.class) {
            return new String[] { "↗✦", "↗✧", "•↗", "◦↗", "✦↗", "✧↗" };
        }
        if (cls == BtopWidgetProvider.class
                || cls == SystemWidgetProvider.class
                || cls == StorageWidgetProvider.class) {
            return new String[] { "█··", "·█·", "··█", "·█·", "▓░░", "░▓░" };
        }
        if (cls == FastfetchWidgetProvider.class || cls == DistroLogoWidgetProvider.class) {
            return new String[] { ">_", "> ", "✦_", "✧ ", "^ω^", "^‿^" };
        }
        if (cls == AstroWidgetProvider.class) {
            return new String[] { "◐✦", "◓✧", "◑✦", "◒✧", "●✦", "○✧" };
        }
        if (cls == CalendarWidgetProvider.class || cls == YearDotsWidgetProvider.class) {
            return new String[] { "✦·", "·✦", "✧·", "·✧", "★·", "✧✦" };
        }
        if (cls == FocusWidgetProvider.class) {
            return new String[] { "•‿•", "•ω•", "•‿•", "•o•", "•ᴗ•", "•‿•" };
        }
        if (cls == HabitWidgetProvider.class || cls == CounterWidgetProvider.class) {
            return new String[] { "★✦", "✦✧", "✧★", "★✧", "✦★", "✧✦" };
        }
        if (cls == LifeWidgetProvider.class || cls == RngWidgetProvider.class) {
            return new String[] { "[#]", "[+]", "[*]", "[#]", "[•]", "[+]" };
        }
        if (cls == NetstatWidgetProvider.class || cls == ToggleWidgetProvider.class) {
            return new String[] { "⚡·", "·⚡", "●·", "·●", "✦·", "·✦" };
        }
        if (cls == NoteWidgetProvider.class || cls == QuoteWidgetProvider.class) {
            return new String[] { "✎_", "✎▌", "✎_", "✎✦", "✎▌", "✎✧" };
        }
        if (cls == ChronoWidgetProvider.class) {
            return new String[] { "⧖|", "⧗/", "⧖-", "⧗\\", "⧖✦", "⧗✧" };
        }
        return new String[] { "✦", "✧", "●", "○", "✦", "·" };
    }
}
