package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Process;
import android.widget.RemoteViews;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public abstract class BaseAsciiWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.mono.asciiwidgets.ACTION_REFRESH";

    protected static final ExecutorService EXEC = Executors.newFixedThreadPool(3, new ThreadFactory() {
        private int seq = 0;
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(() -> {
                try { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); } catch (Throwable ignored) {}
                r.run();
            }, "MonoWorker-" + (++seq));
            t.setDaemon(true);
            return t;
        }
    });

    protected abstract int getDefaultWidthDp();
    protected abstract int getDefaultHeightDp();
    protected int getLayoutId() { return R.layout.widget_canvas; }
    protected boolean needsNetworkRefresh(Context ctx, boolean explicitRefresh) { return false; }
    protected void performNetworkFetch(Context ctx) {}
    protected abstract Bitmap renderWidget(Context ctx, int dpW, int dpH);

    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                ctx, appWidgetId * 10 + 1, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, openPi);

        Intent refIntent = new Intent(ctx, getClass());
        refIntent.setAction(ACTION_REFRESH);
        refIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent refPi = PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 2, refIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, refPi);
    }

    protected int[] resolveDpSize(AppWidgetManager mgr, int appWidgetId) {
        int w = 0;
        int h = 0;
        try {
            Bundle opts = mgr.getAppWidgetOptions(appWidgetId);
            if (opts != null) {
                w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            }
        } catch (Throwable ignored) {}
        if (w <= 0) w = getDefaultWidthDp();
        if (h <= 0) h = getDefaultHeightDp();
        w = Math.max(96, Math.min(520, w));
        h = Math.max(48, Math.min(520, h));
        return new int[] { w, h };
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateAsync(context, appWidgetManager, appWidgetIds, false, true);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager,
                                          int appWidgetId, Bundle newOptions) {
        // Resize / configuration changes must strictly render from cache — zero network hits
        updateAsync(context, appWidgetManager, new int[] { appWidgetId }, false, false);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_REFRESH.equals(act)
                || Intent.ACTION_TIME_CHANGED.equals(act)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(act)
                || Intent.ACTION_DATE_CHANGED.equals(act)) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int singleId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            int[] ids = (singleId != AppWidgetManager.INVALID_APPWIDGET_ID)
                    ? new int[] { singleId }
                    : mgr.getAppWidgetIds(new ComponentName(context, getClass()));
            if (ids != null && ids.length > 0) {
                boolean explicit = ACTION_REFRESH.equals(act);
                updateAsync(context, mgr, ids, explicit, explicit);
            }
        }
    }

    protected void updateAsync(final Context ctx, final AppWidgetManager mgr,
                               final int[] ids, final boolean explicitRefresh) {
        updateAsync(ctx, mgr, ids, explicitRefresh, explicitRefresh);
    }

    protected void updateAsync(final Context ctx, final AppWidgetManager mgr,
                               final int[] ids, final boolean explicitRefresh, final boolean allowNetwork) {
        final Context appCtx = ctx.getApplicationContext();
        final PendingResult pending = goAsync();
        EXEC.execute(() -> {
            try {
                pushRender(appCtx, mgr, ids);
                if (allowNetwork && needsNetworkRefresh(appCtx, explicitRefresh)) {
                    performNetworkFetch(appCtx);
                    pushRender(appCtx, mgr, ids);
                }
            } catch (Throwable ignored) {
            } finally {
                if (pending != null) {
                    try { pending.finish(); } catch (Throwable ignored) {}
                }
            }
        });
    }

    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            Bitmap bmp = renderWidget(ctx, dp[0], dp[1]);
            AsciiDraw.applyScanlines(ctx, bmp);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), getLayoutId());
            rv.setImageViewBitmap(R.id.widget_canvas, bmp);
            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }
}
