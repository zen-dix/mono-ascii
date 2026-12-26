package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Standalone resizable pipes.sh widget (starts 2x1, scales dynamically up to 4x3).
 * Generates continuous orthogonal twisting pipes with fading trails, joint caps, and glowing heads.
 * Tap cycles style: MULTI (classic colors), ACCENT (theme + mono), DOUBLE (double-rail retro pipes).
 */
public class PipesWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_PIPES_MODE";

    private static final int[] FRAME_IDS = {
        R.id.tui_f0, R.id.tui_f1, R.id.tui_f2, R.id.tui_f3,
        R.id.tui_f4, R.id.tui_f5, R.id.tui_f6, R.id.tui_f7,
        R.id.tui_f8, R.id.tui_f9, R.id.tui_f10, R.id.tui_f11
    };

    private static final String[] STYLES = { "MULTI", "ACCENT", "DOUBLE" };
    private static final int[] MULTI_COLORS = { 0xFF22D3EE, 0xFF4ADE80, 0xFFFBBF24, 0xFFF472B6 };

    @Override protected int getDefaultWidthDp() { return 175; }
    @Override protected int getDefaultHeightDp() { return 72; }
    @Override protected int getLayoutId() { return R.layout.widget_video12; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ni = new Intent(ctx, PipesWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        ni.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 5, ni,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, pi);
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int mode = Prefs.getPipesMode(ctx);

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_video12);

            Bitmap idleBmp = renderFrame(ctx, dp[0], dp[1], 0, mode, 105_000L);
            AsciiDraw.applyScanlines(ctx, idleBmp);
            rv.setImageViewBitmap(R.id.widget_canvas, idleBmp);

            if (awake) {
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    Bitmap fBmp = renderFrame(ctx, dp[0], dp[1], f, mode, 105_000L);
                    AsciiDraw.applyScanlines(ctx, fBmp);
                    rv.setImageViewBitmap(FRAME_IDS[f], fBmp);
                }
            }
            rv.setViewVisibility(R.id.widget_canvas, awake ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.tui_flipper, awake ? View.VISIBLE : View.GONE);

            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setPipesMode(context, (Prefs.getPipesMode(context) + 1) % STYLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, PipesWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return renderFrame(ctx, dpW, dpH, frameIdx, Prefs.getPipesMode(ctx), 140_000L);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return renderFrame(ctx, dpW, dpH, 4, Prefs.getPipesMode(ctx), 220_000L);
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frame, int mode, long pixelCap) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, pixelCap);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        boolean clean = Prefs.isCleanArt(ctx);
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;

        float padX = 11f * s;
        float topY;
        if (!clean) {
            if (dpH >= 110) {
                AsciiDraw.drawTuiFrame(sf, "PIPES.SH // " + STYLES[mode], "TAP");
                topY = 26f * s;
            } else {
                float hy = 12.5f * s;
                c.drawRoundRect(new RectF(padX, hy - 5.5f * s, padX + 2f * s, hy + 0.4f * s),
                        1f * s, 1f * s, AsciiDraw.fillPaint(acc));
                Paint lp = AsciiDraw.pooledMonoPaint(0, 6.7f * s, acc, true, Paint.Align.LEFT);
                lp.setLetterSpacing(0.05f);
                c.drawText("PIPES.SH // " + STYLES[mode], padX + 4.8f * s, hy, lp);
                Paint rp = AsciiDraw.pooledMonoPaint(1, 6.2f * s, pal.inkMuted, true, Paint.Align.RIGHT);
                c.drawText("TAP", sf.w - padX, hy, rp);
                topY = 17.5f * s;
            }
        } else {
            topY = 8f * s;
        }

        float botY = sf.h - (clean ? 8f * s : 8.5f * s);
        float availW = sf.w - padX * 2f;
        float availH = Math.max(24f * s, botY - topY);

        // Keep cells close to square at ANY aspect ratio
        int gCols = Math.max(12, Math.min(26, Math.round(availW / (11f * s))));
        int gRows = Math.max(5, Math.min(14, Math.round(availH / (10.5f * s))));
        float stepX = availW / (gCols - 1f);
        float stepY = availH / (gRows - 1f);

        // Subtle terminal dot matrix grid
        Paint dotP = AsciiDraw.fillPaint(pal.border);
        float dotR = Math.max(0.8f, 0.9f * s);
        for (int r = 0; r < gRows; r++) {
            float cy = topY + r * stepY;
            for (int col = 0; col < gCols; col++) {
                c.drawCircle(padX + col * stepX, cy, dotR, dotP);
            }
        }

        int numPipes = (gRows >= 8) ? 4 : 3;
        int segCount = 24;
        for (int pIdx = 0; pIdx < numPipes; pIdx++) {
            int[][] path = buildOrthogonalPath(gCols, gRows, segCount, pIdx);
            int color;
            if (mode == 0) {
                color = (pIdx == 0 && pal.hasAccent) ? pal.accent : MULTI_COLORS[pIdx % MULTI_COLORS.length];
            } else {
                color = (pIdx == 0) ? acc : (pIdx == 1 ? pal.inkPrimary : (pIdx == 2 ? pal.inkSecondary : pal.inkMuted));
            }
            drawPipeStream(c, path, frame * 2 + pIdx * 5, 11 + (gCols / 6), color, s,
                    padX, topY, stepX, stepY, mode == 2, pal.bg);
        }
        return sf.bitmap;
    }

    // Deterministic step-1 Manhattan snake path constrained strictly within [0..gCols-1] x [0..gRows-1]
    private static int[][] buildOrthogonalPath(int gCols, int gRows, int len, int seed) {
        int[][] path = new int[len][2];
        int x = (seed * 3) % gCols;
        int y = (seed * 2 + 1) % gRows;
        int dir = seed % 4; // 0=R, 1=D, 2=L, 3=U
        int[] dx = { 1, 0, -1, 0 };
        int[] dy = { 0, 1, 0, -1 };

        int h = seed * 977 + 131;
        int straight = 0;
        for (int i = 0; i < len; i++) {
            path[i][0] = x;
            path[i][1] = y;
            h = h * 1103515245 + 12345;
            boolean wantTurn = (straight >= 2 && ((h >>> 16) % 3 == 0)) || straight >= 4;
            int nx = x + dx[dir];
            int ny = y + dy[dir];
            boolean blocked = nx < 0 || nx >= gCols || ny < 0 || ny >= gRows;
            if (blocked || wantTurn) {
                int turn = ((h >>> 20) & 1) == 0 ? 1 : 3;
                int d1 = (dir + turn) % 4;
                int d2 = (dir + 4 - turn) % 4;
                if (inBounds(x + dx[d1], y + dy[d1], gCols, gRows)) dir = d1;
                else if (inBounds(x + dx[d2], y + dy[d2], gCols, gRows)) dir = d2;
                else if (blocked) dir = (dir + 2) % 4;
                straight = 0;
            }
            x = Math.max(0, Math.min(gCols - 1, x + dx[dir]));
            y = Math.max(0, Math.min(gRows - 1, y + dy[dir]));
            straight++;
        }
        return path;
    }

    private static boolean inBounds(int x, int y, int w, int h) {
        return x >= 0 && x < w && y >= 0 && y < h;
    }

    private static void drawPipeStream(Canvas c, int[][] path, int headOffset, int trailLen,
                                       int baseColor, float s, float ox, float oy,
                                       float stepX, float stepY, boolean doubleRail, int bgColor) {
        int n = path.length;
        int headIdx = ((headOffset % n) + n) % n;
        int r0 = Color.red(baseColor);
        int g0 = Color.green(baseColor);
        int b0 = Color.blue(baseColor);
        float strokeW = Math.max(2f, (doubleRail ? 3.8f : 2.5f) * s);

        Paint segP = AsciiDraw.strokePaint(baseColor, strokeW);
        segP.setStrokeCap(Paint.Cap.ROUND);
        segP.setStrokeJoin(Paint.Join.ROUND);
        Paint innerP = AsciiDraw.strokePaint(bgColor, Math.max(1f, strokeW * 0.42f));
        innerP.setStrokeCap(Paint.Cap.ROUND);
        Paint jointP = AsciiDraw.fillPaint(baseColor);

        for (int k = trailLen - 1; k >= 1; k--) {
            int i1 = (headIdx - k + n * 4) % n;
            int i2 = (headIdx - k + 1 + n * 4) % n;
            int x1 = path[i1][0], y1 = path[i1][1];
            int x2 = path[i2][0], y2 = path[i2][1];
            if (Math.abs(x1 - x2) + Math.abs(y1 - y2) != 1) continue;

            float frac = 1f - (k / (float) trailLen);
            int alpha = Math.max(40, Math.min(255, Math.round(60 + 195 * frac)));
            int col = Color.argb(alpha, r0, g0, b0);
            float px1 = ox + x1 * stepX, py1 = oy + y1 * stepY;
            float px2 = ox + x2 * stepX, py2 = oy + y2 * stepY;
            segP.setColor(col);
            c.drawLine(px1, py1, px2, py2, segP);
            if (doubleRail) {
                c.drawLine(px1, py1, px2, py2, innerP);
            } else {
                jointP.setColor(col);
                c.drawCircle(px2, py2, strokeW * 0.54f, jointP);
            }
        }

        // Glowing head cap
        float hx = ox + path[headIdx][0] * stepX;
        float hy = oy + path[headIdx][1] * stepY;
        c.drawCircle(hx, hy, strokeW * 1.35f, AsciiDraw.fillPaint(Color.argb(65, r0, g0, b0)));
        c.drawCircle(hx, hy, strokeW * 0.65f, AsciiDraw.fillPaint(Color.argb(255,
                Math.min(255, r0 + 55), Math.min(255, g0 + 55), Math.min(255, b0 + 55))));
    }
}
