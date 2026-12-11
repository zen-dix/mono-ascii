package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

public class GithubCompactWidgetProvider extends BaseAsciiWidgetProvider {
    @Override protected int getDefaultWidthDp() { return 150; }
    @Override protected int getDefaultHeightDp() { return 64; }
    @Override protected int getLayoutId() { return R.layout.widget_github; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        GithubRenderer.bindTwinkle(ctx, rv, dpW, dpH, GithubRenderer.MODE_COMPACT);
    }

    @Override
    protected boolean needsNetworkRefresh(Context ctx, boolean explicitRefresh) {
        if (explicitRefresh) return true;
        return System.currentTimeMillis() - Prefs.getGithubLastSync(ctx) > 30 * 60 * 1000L;
    }

    @Override
    protected void performNetworkFetch(Context ctx) {
        NetClient.fetchGithubContributions(ctx, Prefs.getGithubUser(ctx));
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return GithubRenderer.render(ctx, dpW, dpH, GithubRenderer.MODE_COMPACT);
    }
}
