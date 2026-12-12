package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

public class CryptoCompactWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_COIN = "com.mono.asciiwidgets.ACTION_CRYPTO_MINI_NEXT";

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 68; }

    @Override
    protected boolean needsNetworkRefresh(Context ctx, boolean explicitRefresh) {
        if (explicitRefresh) return true;
        return System.currentTimeMillis() - Prefs.getCryptoLastSync(ctx) > 5 * 60 * 1000L;
    }

    @Override
    protected void performNetworkFetch(Context ctx) {
        NetClient.fetchCrypto(ctx);
    }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent ni = new Intent(ctx, CryptoCompactWidgetProvider.class);
        ni.setAction(ACTION_NEXT_COIN);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 5, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_COIN.equals(intent.getAction())) {
            Prefs.setCryptoCompactCoin(context, (Prefs.getCryptoCompactCoin(context) + 1) % 4);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, CryptoCompactWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return CryptoRenderer.render(ctx, dpW, dpH, true);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return CryptoRenderer.render(ctx, dpW, dpH, true, frameIdx);
    }
}
