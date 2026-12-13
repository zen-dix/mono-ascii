package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.RemoteViews;
import java.util.Random;

public class LifeWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_STEP = "com.mono.asciiwidgets.ACTION_LIFE_STEP";
    public static final String ACTION_SEED = "com.mono.asciiwidgets.ACTION_LIFE_SEED";

    private static final int COLS = 20;
    private static final int ROWS = 10;

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 160; }
    @Override protected int getLayoutId() { return R.layout.widget_life; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent si = new Intent(ctx, LifeWidgetProvider.class);
        si.setAction(ACTION_STEP);
        rv.setOnClickPendingIntent(R.id.life_btn_step, PendingIntent.getBroadcast(
                ctx, 801, si, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent ri = new Intent(ctx, LifeWidgetProvider.class);
        ri.setAction(ACTION_SEED);
        rv.setOnClickPendingIntent(R.id.life_btn_seed, PendingIntent.getBroadcast(
                ctx, 802, ri, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_STEP.equals(act)) {
            boolean[][] g = loadOrSeed(context);
            boolean[][] next = step(g);
            Prefs.setLifeState(context, encode(next), Prefs.getLifeGen(context) + 1);
            refreshSelf(context);
        } else if (ACTION_SEED.equals(act)) {
            boolean[][] g = randomGrid();
            Prefs.setLifeState(context, encode(g), 0);
            refreshSelf(context);
        }
    }

    private static void refreshSelf(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, LifeWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            new LifeWidgetProvider().updateAsync(ctx, mgr, ids, false);
        }
    }

    private static boolean[][] randomGrid() {
        boolean[][] g = new boolean[ROWS][COLS];
        Random rng = new Random();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                g[r][c] = rng.nextInt(10) < 3;
            }
        }
        return g;
    }

    private static boolean[][] loadOrSeed(Context ctx) {
        String raw = Prefs.getLifeGrid(ctx);
        if (raw == null || raw.length() != ROWS * COLS) {
            boolean[][] g = randomGrid();
            Prefs.setLifeState(ctx, encode(g), 0);
            return g;
        }
        boolean[][] g = new boolean[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                g[r][c] = raw.charAt(r * COLS + c) == '1';
            }
        }
        return g;
    }

    private static String encode(boolean[][] g) {
        StringBuilder sb = new StringBuilder(ROWS * COLS);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                sb.append(g[r][c] ? '1' : '0');
            }
        }
        return sb.toString();
    }

    private static boolean[][] step(boolean[][] g) {
        boolean[][] n = new boolean[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int nb = 0;
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        int rr = (r + dr + ROWS) % ROWS;
                        int cc = (c + dc + COLS) % COLS;
                        if (g[rr][cc]) nb++;
                    }
                }
                n[r][c] = g[r][c] ? (nb == 2 || nb == 3) : (nb == 3);
            }
        }
        return n;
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
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 12f * s;

        boolean[][] g = loadOrSeed(ctx);
        int baseGen = Prefs.getLifeGen(ctx);
        int displayGen = baseGen;
        if (frameIdx > 0) {
            for (int k = 0; k < frameIdx; k++) {
                g = step(g);
            }
            displayGen = baseGen + frameIdx;
        }
        int pop = 0;
        for (int r = 0; r < ROWS; r++) for (int col = 0; col < COLS; col++) if (g[r][col]) pop++;

        AsciiDraw.drawTuiFrame(sf, "LIFE // G" + displayGen, "POP " + pop);

        float top = 28f * s;
        float bot = sf.h - 38f * s;
        float availW = sf.w - padX * 2f;
        float availH = Math.max(30f * s, bot - top);
        float colW = availW / COLS;
        float rowH = availH / ROWS;
        float sz = Math.min(colW, rowH) * 0.78f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int r = 0; r < ROWS; r++) {
            for (int col = 0; col < COLS; col++) {
                boolean alive = g[r][col];
                boolean shimmer = alive && frameIdx >= 0 && ((r + col + frameIdx) % 3 == 0);
                p.setColor(alive ? (shimmer ? pal.inkPrimary : (pal.hasAccent ? pal.accent : pal.inkPrimary))
                        : pal.levelColors[0]);
                float cx = padX + col * colW + (colW - sz) * 0.5f;
                float cy = top + r * rowH + (rowH - sz) * 0.5f;
                float cr = sz * 0.22f;
                c.drawRoundRect(cx, cy, cx + sz, cy + sz, cr, cr, p);
            }
        }

        // Bottom pills [STEP] [SEED]
        float btnTop = sf.h - 34f * s;
        float btnBot = sf.h - 10f * s;
        float hw = (sf.w - 22f * s) / 2f;
        drawBtn(c, 11f * s + 1.5f * s, btnTop, 11f * s + hw - 1.5f * s, btnBot,
                frameIdx >= 0 && (frameIdx & 1) == 0 ? "STEP >>" : "STEP >", true, s, pal);
        drawBtn(c, 11f * s + hw + 1.5f * s, btnTop, sf.w - 11f * s - 1.5f * s, btnBot, "SEED", false, s, pal);

        return sf.bitmap;
    }

    private static void drawBtn(Canvas c, float l, float t, float r, float b,
                                String lbl, boolean filled, float s, ThemePalette pal) {
        Paint bg = AsciiDraw.fillPaint(filled ? pal.accent : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bg);
        Paint bd = AsciiDraw.strokePaint(filled ? pal.accent : pal.border, Math.max(1f, 0.8f * s));
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bd);
        Paint tp = AsciiDraw.pooledMonoPaint(0, 8.2f * s, filled ? pal.accentTextOn : pal.inkPrimary, true, Paint.Align.CENTER);
        c.drawText(lbl, (l + r) * 0.5f, (t + b) * 0.5f + 2.8f * s, tp);
    }
}
