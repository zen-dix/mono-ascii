package com.mono.asciiwidgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public final class WidgetUpdater {
    public static final Class<?>[] ALL_PROVIDERS = new Class<?>[] {
        GithubCompactWidgetProvider.class,
        GithubMediumWidgetProvider.class,
        GithubLargeWidgetProvider.class,
        WeatherMiniWidgetProvider.class,
        WeatherWidgetProvider.class,
        ClockWidgetProvider.class,
        WorldClockWidgetProvider.class,
        SystemWidgetProvider.class,
        FastfetchWidgetProvider.class,
        FocusWidgetProvider.class,
        HabitWidgetProvider.class,
        CalendarWidgetProvider.class,
        YearDotsWidgetProvider.class,
        AstroWidgetProvider.class,
        NoteWidgetProvider.class,
        CounterWidgetProvider.class,
        QuoteWidgetProvider.class,
        BtopWidgetProvider.class,
        NowPlayingWidgetProvider.class,
        NetstatWidgetProvider.class,
        ToggleWidgetProvider.class,
        LifeWidgetProvider.class,
        RngWidgetProvider.class,
        DistroLogoWidgetProvider.class,
        BonsaiWidgetProvider.class,
        AnimeDanceWidgetProvider.class,
        MemeCatWidgetProvider.class,
        CryptoCompactWidgetProvider.class,
        CryptoWidgetProvider.class,
        Ascii3dWidgetProvider.class,
        AsciiEyeWidgetProvider.class,
        LightningWidgetProvider.class,
        CmatrixWidgetProvider.class,
        BlackHoleWidgetProvider.class,
        PetWidgetProvider.class,
        HearthWidgetProvider.class,
        StorageWidgetProvider.class,
        ChronoWidgetProvider.class,
        RetroTvWidgetProvider.class,
        SystemLogsWidgetProvider.class,
        CoderPetWidgetProvider.class,
        XmasGarlandWidgetProvider.class,
        XmasTreeWidgetProvider.class,
        SnowmanWidgetProvider.class,
        SnowballWidgetProvider.class,
        RippleTerrainWidgetProvider.class,
        CustomWidgetProvider.class,
        PhotoAsciiWidgetProvider.class,
        LavatWidgetProvider.class,
        AsciiquariumWidgetProvider.class,
        PipesWidgetProvider.class,
        SlTrainWidgetProvider.class
    };

    public static void refreshAll(Context ctx, boolean forceNetwork) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (Class<?> cls : ALL_PROVIDERS) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, cls));
            if (ids != null && ids.length > 0) {
                Intent i = new Intent(ctx, cls);
                i.setAction(forceNetwork ? BaseAsciiWidgetProvider.ACTION_REFRESH : AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
                ctx.sendBroadcast(i);
            }
        }
    }
}
