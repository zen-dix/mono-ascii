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
        BlackHoleWidgetProvider.class
    };

    private static final int[] ANIM_LAYOUTS = {
        R.layout.widget_anim8,
        R.layout.widget_anim8_fast,
        R.layout.widget_anim8_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast,
        R.layout.widget_anim12_fast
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
                            }
                        });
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
                rv.setViewVisibility(R.id.anim_flipper, active ? View.VISIBLE : View.GONE);
                rv.setViewVisibility(R.id.anim_idle, active ? View.GONE : View.VISIBLE);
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
    }
}
