package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;

public class GithubCompactWidgetProvider extends BaseAsciiWidgetProvider {
    @Override protected int getDefaultWidthDp() { return 150; }
    @Override protected int getDefaultHeightDp() { return 64; }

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
