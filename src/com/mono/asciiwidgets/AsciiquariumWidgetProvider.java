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
import java.util.Arrays;

/**
 * Standalone resizable Asciiquarium widget (starts 2x1, scales dynamically up to 4x3).
 * Features shimmering surface waves, multi-lane swimming ASCII fish (more species when taller!),
 * swaying kelp stalks, rising bubble streams, and sandy seabed. Tap cycles color palette.
 */
public class AsciiquariumWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_ASCIIQUARIUM";

    private static final int[] FRAME_IDS = {
        R.id.tui_f0, R.id.tui_f1, R.id.tui_f2, R.id.tui_f3,
        R.id.tui_f4, R.id.tui_f5, R.id.tui_f6, R.id.tui_f7,
        R.id.tui_f8, R.id.tui_f9, R.id.tui_f10, R.id.tui_f11
    };

    private static final String[] PALETTES = { "OCEAN", "ABYSS", "CORAL" };

    @Override protected int getDefaultWidthDp() { return 175; }
    @Override protected int getDefaultHeightDp() { return 72; }
    @Override protected int getLayoutId() { return R.layout.widget_video12; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ni = new Intent(ctx, AsciiquariumWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        ni.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 4, ni,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, pi);
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int mode = Prefs.getAquariumMode(ctx);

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
            Prefs.setAquariumMode(context, (Prefs.getAquariumMode(context) + 1) % PALETTES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, AsciiquariumWidgetProvider.class));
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
        return renderFrame(ctx, dpW, dpH, frameIdx, Prefs.getAquariumMode(ctx), 140_000L);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return renderFrame(ctx, dpW, dpH, 3, Prefs.getAquariumMode(ctx), 220_000L);
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frame, int mode, long pixelCap) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, pixelCap);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        boolean clean = Prefs.isCleanArt(ctx);

        int waterCol, fishACol, fishBCol, kelpCol;
        if (mode == 1) {
            // ABYSS pure monochrome
            waterCol = pal.inkSecondary;
            fishACol = pal.inkPrimary;
            fishBCol = pal.inkSecondary;
            kelpCol = pal.inkMuted;
        } else if (mode == 2) {
            // CORAL colorful aquarium
            waterCol = 0xFF22D3EE;
            fishACol = 0xFFFB923C;
            fishBCol = 0xFFFDE047;
            kelpCol = 0xFF4ADE80;
        } else {
            // OCEAN accent theme
            waterCol = pal.hasAccent ? pal.accent : pal.inkSecondary;
            fishACol = pal.hasAccent ? pal.accent : pal.inkPrimary;
            fishBCol = pal.inkPrimary;
            kelpCol = pal.hasAccent ? pal.accent : pal.inkMuted;
        }

        float padX = 11f * s;
        float topY;
        if (!clean) {
            if (dpH >= 110) {
                AsciiDraw.drawTuiFrame(sf, "ASCIIQUARIUM // " + PALETTES[mode], "TAP");
                topY = 26f * s;
            } else {
                float hy = 12.5f * s;
                c.drawRoundRect(new RectF(padX, hy - 5.5f * s, padX + 2f * s, hy + 0.4f * s),
                        1f * s, 1f * s, AsciiDraw.fillPaint(waterCol));
                Paint lp = AsciiDraw.pooledMonoPaint(0, 6.7f * s, waterCol, true, Paint.Align.LEFT);
                lp.setLetterSpacing(0.05f);
                c.drawText("AQUARIUM // " + PALETTES[mode], padX + 4.8f * s, hy, lp);
                Paint rp = AsciiDraw.pooledMonoPaint(1, 6.2f * s, pal.inkMuted, true, Paint.Align.RIGHT);
                c.drawText("TAP", sf.w - padX, hy, rp);
                topY = 17.5f * s;
            }
        } else {
            topY = 7f * s;
        }

        float botY = sf.h - (clean ? 7f * s : 7.5f * s);
        float availW = sf.w - padX * 2f;
        float availH = Math.max(24f * s, botY - topY);

        // Dynamic grid scaling based on actual widget dimensions
        int gCols = Math.max(26, Math.min(48, Math.round(availW / (6.0f * s))));
        int gRows = Math.max(5, Math.min(14, Math.round(availH / (10.5f * s))));
        float fs = Math.max(5.2f * s, Math.min(availW / (gCols * 0.62f), availH / (gRows * 1.12f)));
        float cw = fs * 0.62f;
        float lh = fs * 1.12f;
        float sx = padX + (availW - gCols * cw) * 0.5f;
        float sy = topY + (availH - gRows * lh) * 0.5f + fs * 0.82f;

        char[] chars = new char[gCols * gRows];
        int[] cols = new int[gCols * gRows];
        Arrays.fill(chars, ' ');
        Arrays.fill(cols, pal.inkPrimary);

        // Row 0: shimmering water surface wave
        String wave = "~-~^~-.~-~.^~-~";
        for (int col = 0; col < gCols; col++) {
            char w = wave.charAt((col + frame) % wave.length());
            chars[col] = w;
            cols[col] = (w == '^' || w == '~') ? waterCol : pal.inkSecondary;
        }

        // Bottom row: sandy seabed
        String sand = ".::.:..:::.::..";
        int lastR = gRows - 1;
        for (int col = 0; col < gCols; col++) {
            chars[lastR * gCols + col] = sand.charAt(col % sand.length());
            cols[lastR * gCols + col] = pal.inkMuted;
        }

        // Swaying kelp stalks scaled across tank width & height
        int kelpCount = Math.max(3, gCols / 8);
        for (int k = 0; k < kelpCount; k++) {
            int kc = 2 + (k * (gCols - 5)) / Math.max(1, kelpCount - 1);
            int maxH = Math.max(2, Math.min(gRows - 2, 2 + (k % 3) + (gRows >= 8 ? 2 : 0)));
            int phase = (frame / 2 + k) % 4;
            for (int r = lastR - 1; r >= lastR - maxH; r--) {
                if (r <= 0) break;
                chars[r * gCols + kc] = ((phase + r) % 2 == 0) ? ')' : '(';
                cols[r * gCols + kc] = (r == lastR - 1) ? pal.inkMuted : kelpCol;
            }
            chars[lastR * gCols + kc] = '|';
            cols[lastR * gCols + kc] = pal.inkMuted;
        }

        // Rising bubble streams
        int bStreams = Math.max(3, gCols / 7);
        int swimH = Math.max(3, gRows - 2);
        for (int b = 0; b < bStreams; b++) {
            int bc = (4 + b * 6) % (gCols - 2);
            int br = (lastR - 1) - ((frame + b * 3) / 2) % swimH;
            if (br > 0 && br < lastR) {
                char ch = (br == 1) ? 'O' : (br % 2 == 0 ? 'o' : '.');
                int cx = bc + (((frame + b) % 4 == 0) ? 1 : 0);
                if (cx < gCols) {
                    chars[br * gCols + cx] = ch;
                    cols[br * gCols + cx] = (ch == 'O') ? pal.inkPrimary : waterCol;
                }
            }
        }

        // Multi-lane fish population — scales cleanly from 2x1 up to 4x3!
        int fishLanes = Math.max(3, gRows - 2);
        for (int lane = 0; lane < fishLanes; lane++) {
            int r = 1 + lane;
            if (r >= lastR) break;
            if (lane == 0) {
                String f = (frame % 2 == 0) ? "><((o>" : ">=((o>";
                drawFish(chars, cols, gCols, r, f, ((frame * 2 + 2) % (gCols + 8)) - 4, fishACol, pal.inkPrimary, 'o');
            } else if (lane == 1) {
                String f = (frame % 3 == 0) ? ">o>" : "->o";
                drawFish(chars, cols, gCols, r, f, ((frame * 3 + 12) % (gCols + 6)) - 3, waterCol, pal.inkPrimary, 'o');
            } else if (lane == 2) {
                String f = (frame % 2 == 0) ? "<*))><" : "<*)}><";
                drawFish(chars, cols, gCols, r, f, gCols + 2 - ((frame * 2 + 7) % (gCols + 8)), fishBCol, fishACol, '*');
            } else if (lane % 3 == 0 && gCols >= 32) {
                // Big cruising shark/whale silhouette on tall tanks!
                String f = (frame % 2 == 0) ? "><(((((o>" : ">=(((((o>";
                drawFish(chars, cols, gCols, r, f, ((frame * 2 + lane * 5) % (gCols + 12)) - 6, fishACol, pal.inkPrimary, 'o');
            } else if (lane % 2 == 1) {
                String f = (frame % 2 == 0) ? "<o((><" : "<o((=<";
                drawFish(chars, cols, gCols, r, f, gCols + 3 - ((frame * 2 + lane * 4) % (gCols + 9)), waterCol, pal.inkPrimary, 'o');
            } else {
                String f = (frame % 2 == 0) ? "><>" : ">=)";
                drawFish(chars, cols, gCols, r, f, ((frame * 3 + lane * 6) % (gCols + 5)) - 2, fishBCol, fishACol, '>');
            }
        }

        // Tiny ambient plankton sparkles on larger tanks
        if (gRows >= 7) {
            for (int sp = 0; sp < 5; sp++) {
                int sr = 1 + ((sp * 3 + frame) % (gRows - 2));
                int sc = (sp * 11 + frame * 2) % gCols;
                if (chars[sr * gCols + sc] == ' ') {
                    chars[sr * gCols + sc] = '.';
                    cols[sr * gCols + sc] = pal.inkMuted;
                }
            }
        }

        Paint p = AsciiDraw.pooledMonoPaint(0, fs, pal.inkPrimary, true, Paint.Align.CENTER);
        for (int r = 0; r < gRows; r++) {
            float y = sy + r * lh;
            for (int col = 0; col < gCols; col++) {
                char ch = chars[r * gCols + col];
                if (ch == ' ') continue;
                p.setColor(cols[r * gCols + col]);
                c.drawText(String.valueOf(ch), sx + (col + 0.5f) * cw, y, p);
            }
        }
        return sf.bitmap;
    }

    private static void drawFish(char[] chars, int[] cols, int gCols, int row, String fish,
                                 int startCol, int bodyCol, int eyeCol, char eyeChar) {
        for (int i = 0; i < fish.length(); i++) {
            int cx = startCol + i;
            if (cx < 0 || cx >= gCols) continue;
            char ch = fish.charAt(i);
            chars[row * gCols + cx] = ch;
            cols[row * gCols + cx] = (ch == eyeChar) ? eyeCol : bodyCol;
        }
    }
}
