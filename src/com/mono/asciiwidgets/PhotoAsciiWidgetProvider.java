package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

/**
 * Multi-photo -> High-Detail ASCII Art widget (4 independent photo slots).
 * Supports 1:1 photo colors, Monochrome, Accent tint, and starry-sky animation.
 * Body tap cycles through uploaded photo slots (or color mode if 1 photo); top-right corner cycles color mode.
 */
public class PhotoAsciiWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_CYCLE_MODE = "com.mono.asciiwidgets.ACTION_PHOTO_ASCII_MODE";
    public static final String ACTION_CYCLE_SLOT = "com.mono.asciiwidgets.ACTION_PHOTO_ASCII_SLOT";

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent slotIntent = new Intent(ctx, PhotoAsciiWidgetProvider.class);
        slotIntent.setAction(ACTION_CYCLE_SLOT);
        slotIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 5, slotIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent modeIntent = new Intent(ctx, PhotoAsciiWidgetProvider.class);
        modeIntent.setAction(ACTION_CYCLE_MODE);
        modeIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 6, modeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        super.onDeleted(context, appWidgetIds);
        if (appWidgetIds != null) {
            for (int id : appWidgetIds) {
                Prefs.clearPhotoWidgetSlot(context, id);
            }
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_CYCLE_MODE.equals(act)) {
            Prefs.setPhotoAsciiMode(context, (Prefs.getPhotoAsciiMode(context) + 1) % 3);
            refreshAllInstances(context);
        } else if (ACTION_CYCLE_SLOT.equals(act)) {
            int wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (PhotoProcessor.countCustomPhotos(context) > 1 && wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
                int cur = Prefs.getPhotoWidgetSlot(context, wid);
                int next = PhotoProcessor.nextFilledSlot(context, cur);
                Prefs.setPhotoWidgetSlot(context, wid, next);
                AppWidgetManager mgr = AppWidgetManager.getInstance(context);
                updateAsync(context, mgr, new int[] { wid }, false, false);
            } else {
                Prefs.setPhotoAsciiMode(context, (Prefs.getPhotoAsciiMode(context) + 1) % 3);
                refreshAllInstances(context);
            }
        }
    }

    private static void refreshAllInstances(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, PhotoAsciiWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            Intent ui = new Intent(ctx, PhotoAsciiWidgetProvider.class);
            ui.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            ui.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            ctx.sendBroadcast(ui);
        }
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean animActive = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int[] frameIds = {
            R.id.tui_f0, R.id.tui_f1, R.id.tui_f2, R.id.tui_f3, R.id.tui_f4, R.id.tui_f5
        };
        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            int slot = Prefs.getPhotoWidgetSlot(ctx, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_canvas);
            if (animActive) {
                try {
                    AsciiDraw.setFrameCap(220_000L);
                    Bitmap idleBmp = renderSlot(ctx, slot, dp[0], dp[1], -1);
                    AsciiDraw.applyScanlines(ctx, idleBmp);
                    rv.setImageViewBitmap(R.id.widget_canvas, idleBmp);

                    AsciiDraw.setFrameCap(340_000L);
                    for (int f = 0; f < frameIds.length; f++) {
                        Bitmap fBmp = renderSlot(ctx, slot, dp[0], dp[1], f);
                        AsciiDraw.applyScanlines(ctx, fBmp);
                        rv.setImageViewBitmap(frameIds[f], fBmp);
                    }
                } finally {
                    AsciiDraw.clearFrameCap();
                }
                rv.setViewVisibility(R.id.widget_canvas, android.view.View.GONE);
                rv.setViewVisibility(R.id.tui_flipper, android.view.View.VISIBLE);
            } else {
                Bitmap bmp = renderSlot(ctx, slot, dp[0], dp[1], -1);
                AsciiDraw.applyScanlines(ctx, bmp);
                rv.setImageViewBitmap(R.id.widget_canvas, bmp);
                rv.setViewVisibility(R.id.widget_canvas, android.view.View.VISIBLE);
                rv.setViewVisibility(R.id.tui_flipper, android.view.View.GONE);
            }
            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, frameIdx);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return renderSlot(ctx, Prefs.getPhotoActiveSlot(ctx), dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        return renderSlot(ctx, Prefs.getPhotoActiveSlot(ctx), dpW, dpH, frameIdx);
    }

    public static Bitmap renderSlot(Context ctx, int slot, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, AsciiDraw.getFrameCap(460_000L));
        PhotoProcessor.drawPhotoAscii(sf, ctx, slot, frameIdx);
        return sf.bitmap;
    }
}
