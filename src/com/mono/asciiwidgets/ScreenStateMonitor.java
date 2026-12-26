package com.mono.asciiwidgets;

import android.app.KeyguardManager;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Coordinates power/unlock lifecycle across all animated ViewFlipper widgets and CavaService.
 * Stops all flipper animations immediately on ACTION_SCREEN_OFF and resumes only on ACTION_USER_PRESENT.
 */
public final class ScreenStateMonitor {

    private static volatile boolean registered = false;

    private static final Class<?>[] ANIM_PROVIDERS = {
        BonsaiWidgetProvider.class,
        AnimeDanceWidgetProvider.class,
        MemeCatWidgetProvider.class,
        Ascii3dWidgetProvider.class,
        AsciiEyeWidgetProvider.class,
        CmatrixWidgetProvider.class,
        BlackHoleWidgetProvider.class,
        PetWidgetProvider.class,
        HearthWidgetProvider.class,
        DistroLogoWidgetProvider.class,
        RetroTvWidgetProvider.class,
        SystemLogsWidgetProvider.class,
        CoderPetWidgetProvider.class,
        XmasGarlandWidgetProvider.class,
        XmasTreeWidgetProvider.class,
        SnowmanWidgetProvider.class,
        SnowballWidgetProvider.class,
        RippleTerrainWidgetProvider.class,
        LavatWidgetProvider.class,
        AsciiquariumWidgetProvider.class,
        PipesWidgetProvider.class,
        SlTrainWidgetProvider.class
    };

    private static final int[] ANIM_LAYOUTS = {
        R.layout.widget_anim8,
        R.layout.widget_anim8_fast,
        R.layout.widget_anim8_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_pet,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim8,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_logs,
        R.layout.widget_video12,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_video12,
        R.layout.widget_video12,
        R.layout.widget_video12,
        R.layout.widget_video12
    };

    private static final Class<?>[] MICRO_PROVIDERS = {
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
        NetstatWidgetProvider.class,
        ToggleWidgetProvider.class,
        LifeWidgetProvider.class,
        RngWidgetProvider.class,
        CryptoCompactWidgetProvider.class,
        CryptoWidgetProvider.class,
        StorageWidgetProvider.class,
        ChronoWidgetProvider.class,
        CustomWidgetProvider.class
    };

    private static final int[] MICRO_LAYOUTS = {
        R.layout.widget_github, R.layout.widget_github, R.layout.widget_github,
        R.layout.widget_canvas, R.layout.widget_canvas,
        R.layout.widget_clock, R.layout.widget_canvas,
        R.layout.widget_canvas, R.layout.widget_canvas,
        R.layout.widget_focus, R.layout.widget_habit,
        R.layout.widget_canvas, R.layout.widget_canvas, R.layout.widget_canvas,
        R.layout.widget_note, R.layout.widget_counter, R.layout.widget_quote,
        R.layout.widget_canvas, R.layout.widget_netstat, R.layout.widget_toggle,
        R.layout.widget_life, R.layout.widget_rng,
        R.layout.widget_canvas, R.layout.widget_canvas,
        R.layout.widget_canvas, R.layout.widget_chrono,
        R.layout.widget_canvas
    };

    public static boolean isAwakeAndUnlocked(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) {
                return false;
            }
            KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null && km.isKeyguardLocked()) {
                return false;
            }
        } catch (Throwable ignored) {}
        return true;
    }

    public static void register(Context appCtx) {
        if (registered) return;
        registered = true;
        final Context ctx = appCtx.getApplicationContext();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        filter.addAction(Intent.ACTION_BATTERY_LOW);
        filter.addAction(Intent.ACTION_BATTERY_OKAY);
        try {
            ctx.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    String act = intent.getAction();
                    if (Intent.ACTION_SCREEN_OFF.equals(act)) {
                        BaseAsciiWidgetProvider.EXEC.execute(() -> setAnimatedWidgetsActive(ctx, false));
                    } else if (Intent.ACTION_USER_PRESENT.equals(act)) {
                        BaseAsciiWidgetProvider.EXEC.execute(() -> {
                            boolean unlocked = isAwakeAndUnlocked(ctx);
                            setAnimatedWidgetsActive(ctx, unlocked);
                            if (unlocked) {
                                NowPlayingWidgetProvider.pokeCavaIfPinned(ctx);
                                CoderPetWidgetProvider.pokeFromMonitor(ctx);
                            }
                        });
                    } else if (Intent.ACTION_POWER_CONNECTED.equals(act)
                            || Intent.ACTION_POWER_DISCONNECTED.equals(act)
                            || Intent.ACTION_BATTERY_LOW.equals(act)
                            || Intent.ACTION_BATTERY_OKAY.equals(act)) {
                        BaseAsciiWidgetProvider.EXEC.execute(() -> CoderPetWidgetProvider.pokeFromMonitor(ctx));
                    }
                }
            }, filter);
        } catch (Throwable ignored) {}
    }

    public static void setAnimatedWidgetsActive(Context ctx, boolean active) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int i = 0; i < ANIM_PROVIDERS.length; i++) {
            try {
                int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, ANIM_PROVIDERS[i]));
                if (ids == null || ids.length == 0) continue;
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), ANIM_LAYOUTS[i]);
                if (ANIM_LAYOUTS[i] == R.layout.widget_video12) {
                    rv.setViewVisibility(R.id.tui_flipper, active ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.widget_canvas, active ? View.GONE : View.VISIBLE);
                } else {
                    rv.setViewVisibility(R.id.anim_flipper, active ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.anim_idle, active ? View.GONE : View.VISIBLE);
                }
                for (int id : ids) {
                    mgr.partiallyUpdateAppWidget(id, rv);
                }
            } catch (Throwable ignored) {}
        }

        // Cava always runs ambient ViewFlipper when unlocked, stops when screen off/locked
        try {
            int[] cavaIds = mgr.getAppWidgetIds(new ComponentName(ctx, NowPlayingWidgetProvider.class));
            if (cavaIds != null && cavaIds.length > 0) {
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_cava);
                rv.setViewVisibility(R.id.cava_live, View.GONE);
                rv.setViewVisibility(R.id.cava_flipper, active ? View.VISIBLE : View.GONE);
                rv.setViewVisibility(R.id.cava_idle, active ? View.GONE : View.VISIBLE);
                for (int id : cavaIds) {
                    mgr.partiallyUpdateAppWidget(id, rv);
                }
            }
        } catch (Throwable ignored) {}

        // Lightning String always runs 20 FPS ViewFlipper when unlocked, stops when screen off/locked
        try {
            int[] lnIds = mgr.getAppWidgetIds(new ComponentName(ctx, LightningWidgetProvider.class));
            if (lnIds != null && lnIds.length > 0) {
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_lightning);
                rv.setViewVisibility(R.id.lightning_live, View.GONE);
                rv.setViewVisibility(R.id.lightning_flipper, active ? View.VISIBLE : View.GONE);
                rv.setViewVisibility(R.id.lightning_idle, active ? View.GONE : View.VISIBLE);
                for (int id : lnIds) {
                    mgr.partiallyUpdateAppWidget(id, rv);
                }
            }
        } catch (Throwable ignored) {}

        // Universal whole-widget TUI animations across info & utility widgets
        boolean animOn = active && Prefs.isMicroAnimEnabled(ctx);
        for (int i = 0; i < MICRO_PROVIDERS.length; i++) {
            try {
                int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, MICRO_PROVIDERS[i]));
                if (ids == null || ids.length == 0) continue;
                int layoutId = MICRO_LAYOUTS[i];
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), layoutId);
                if (MICRO_LAYOUTS[i] == R.layout.widget_github) {
                    rv.setViewVisibility(R.id.gh_flipper, animOn ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.widget_canvas, animOn ? View.GONE : View.VISIBLE);
                } else if (MICRO_LAYOUTS[i] == R.layout.widget_note) {
                    rv.setViewVisibility(R.id.tui_flipper, animOn ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.note_body, animOn ? View.GONE : View.VISIBLE);
                } else if (MICRO_LAYOUTS[i] == R.layout.widget_quote) {
                    rv.setViewVisibility(R.id.tui_flipper, animOn ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.quote_body, animOn ? View.GONE : View.VISIBLE);
                } else if (MICRO_LAYOUTS[i] == R.layout.widget_chrono) {
                    rv.setViewVisibility(R.id.tui_flipper, animOn ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.chrono_state, animOn ? View.GONE : View.VISIBLE);
                } else {
                    rv.setViewVisibility(R.id.tui_flipper, animOn ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.widget_canvas, animOn ? View.GONE : View.VISIBLE);
                }
                for (int id : ids) {
                    mgr.partiallyUpdateAppWidget(id, rv);
                }
            } catch (Throwable ignored) {}
        }

        // Photo & Video -> ASCII widget: animate only for videos or when FX: STARS is enabled
        try {
            int[] photoIds = mgr.getAppWidgetIds(new ComponentName(ctx, PhotoAsciiWidgetProvider.class));
            if (photoIds != null && photoIds.length > 0) {
                boolean starsFx = (Prefs.getPhotoAsciiFx(ctx) == Prefs.PHOTO_FX_STARS);
                for (int id : photoIds) {
                    int slot = Prefs.getPhotoWidgetSlot(ctx, id);
                    boolean isVid = PhotoProcessor.isVideoSlot(ctx, slot);
                    boolean slotAnim = animOn && (isVid || starsFx);
                    int layoutId = isVid ? R.layout.widget_video12 : R.layout.widget_canvas;
                    RemoteViews rv = new RemoteViews(ctx.getPackageName(), layoutId);
                    rv.setViewVisibility(R.id.tui_flipper, slotAnim ? View.VISIBLE : View.GONE);
                    rv.setViewVisibility(R.id.widget_canvas, slotAnim ? View.GONE : View.VISIBLE);
                    mgr.partiallyUpdateAppWidget(id, rv);
                }
            }
        } catch (Throwable ignored) {}
    }
}
