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
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Arrays;

/**
 * Standalone resizable Unix "sl" (Steam Locomotive) widget (starts 2x1, scales up to 4x3).
 * Expands automatically with extra wagons ([MONO], [LINUX], [ASCII]) when widened,
 * and adds starry night sky / drifting clouds when stretched taller. Tap cycles train preset.
 */
public class SlTrainWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_SL_TRAIN";

    private static final int[] FRAME_IDS = {
        R.id.tui_f0, R.id.tui_f1, R.id.tui_f2, R.id.tui_f3,
        R.id.tui_f4, R.id.tui_f5, R.id.tui_f6, R.id.tui_f7,
        R.id.tui_f8, R.id.tui_f9, R.id.tui_f10, R.id.tui_f11
    };

    private static final String[] MODES = { "MONO EXP", "LINUX FRT", "NIGHT RUN" };

    @Override protected int getDefaultWidthDp() { return 175; }
    @Override protected int getDefaultHeightDp() { return 72; }
    @Override protected int getLayoutId() { return R.layout.widget_video12; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ni = new Intent(ctx, SlTrainWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        ni.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 6, ni,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, pi);
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int mode = Prefs.getSlTrainMode(ctx);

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
            Prefs.setSlTrainMode(context, (Prefs.getSlTrainMode(context) + 1) % MODES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SlTrainWidgetProvider.class));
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
        return renderFrame(ctx, dpW, dpH, frameIdx, Prefs.getSlTrainMode(ctx), 140_000L);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return renderFrame(ctx, dpW, dpH, 3, Prefs.getSlTrainMode(ctx), 220_000L);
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
                AsciiDraw.drawTuiFrame(sf, "SL // " + MODES[mode], "TAP");
                topY = 26f * s;
            } else {
                float hy = 12.5f * s;
                c.drawRoundRect(new RectF(padX, hy - 5.5f * s, padX + 2f * s, hy + 0.4f * s),
                        1f * s, 1f * s, AsciiDraw.fillPaint(acc));
                Paint lp = AsciiDraw.pooledMonoPaint(0, 6.7f * s, acc, true, Paint.Align.LEFT);
                lp.setLetterSpacing(0.05f);
                c.drawText("SL // " + MODES[mode], padX + 4.8f * s, hy, lp);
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

        int gCols = Math.max(28, Math.min(54, Math.round(availW / (6.0f * s))));
        int gRows = Math.max(5, Math.min(12, Math.round(availH / (11.5f * s))));
        float fs = Math.max(5.0f * s, Math.min(availW / (gCols * 0.62f), availH / (gRows * 1.12f)));
        float cw = fs * 0.62f;
        float lh = fs * 1.12f;
        float sx = padX + (availW - gCols * cw) * 0.5f;
        float sy = topY + (availH - gRows * lh) * 0.5f + fs * 0.82f;

        char[] chars = new char[gCols * gRows];
        int[] cols = new int[gCols * gRows];
        Arrays.fill(chars, ' ');
        Arrays.fill(cols, pal.inkPrimary);

        int railR = gRows - 1;
        // Continuous moving rails
        for (int col = 0; col < gCols; col++) {
            boolean tie = ((col + frame) % 3 == 0);
            chars[railR * gCols + col] = tie ? '=' : '-';
            cols[railR * gCols + col] = tie ? pal.inkSecondary : pal.inkMuted;
        }

        // Extra sky details when resized taller or in NIGHT RUN mode
        if (gRows >= 6 || mode == 2) {
            int skyRows = Math.max(1, railR - 4);
            for (int st = 0; st < (mode == 2 ? 10 : 5); st++) {
                int sr = (st * 2) % skyRows;
                int sc = (st * 9 + 3) % gCols;
                boolean twinkle = ((frame + st) % 4 == 0);
                chars[sr * gCols + sc] = (mode == 2 && twinkle) ? '*' : '.';
                cols[sr * gCols + sc] = (mode == 2 && twinkle) ? acc : pal.inkMuted;
            }
            if (gRows >= 7) {
                put(chars, cols, gCols, gRows, 0, gCols - 6, mode == 2 ? "(C)" : "(~~~)", pal.inkSecondary);
            }
        }

        // Build train cars dynamically based on width and selected preset
        String wA = (frame % 2 == 0) ? "o" : "+";
        String wB = (frame % 2 == 0) ? "+" : "o";
        String car2 = (mode == 1) ? " .-------." : "";
        String car2Mid = (mode == 1) ? "_| LINUX |" : "";
        String car2Bot = (mode == 1) ? "  " + wA + "-----" + wB + " " : "";
        String car3 = (gCols >= 40) ? " .-------." : "";
        String car3Mid = (gCols >= 40) ? "_| ASCII |" : "";
        String car3Bot = (gCols >= 40) ? "  " + wB + "-----" + wA + " " : "";

        String[] smokeFrames = {
            "   . ( ) (  )  .     ",
            "    ( )   ()  .  .   ",
            "  .  () ( )  .       "
        };
        String locoRow0 = smokeFrames[frame % smokeFrames.length];
        String locoRow1 = "   () .              ";
        String locoRow2 = "  _|_|_____ .-------." + car2 + car3;
        String locoRow3 = " /_|_[o]__|_| MONO  |" + car2Mid + car3Mid;
        String locoRow4 = " =" + wA + "-" + wB + "==" + wA + "-" + wB + "=== " + wB + "-----" + wA + " " + car2Bot + car3Bot;

        int trainLen = locoRow2.length();
        int span = gCols + trainLen;
        int step = Math.max(3, Math.round(span / 12f));
        int tx = gCols - (((frame + 6) * step) % span);

        // Optional headlight glow cone in NIGHT RUN mode
        if (mode == 2 && tx > 0 && tx < gCols + 6) {
            float hx = sx + tx * cw;
            float hy = sy + (railR - 1) * lh - fs * 0.35f;
            float coneLen = Math.min(hx - padX, cw * 11f);
            if (coneLen > 4f) {
                Path beam = new Path();
                beam.moveTo(hx, hy);
                beam.lineTo(hx - coneLen, hy - lh * 0.72f);
                beam.lineTo(hx - coneLen, hy + lh * 0.62f);
                beam.close();
                c.drawPath(beam, AsciiDraw.fillPaint(Color.argb(38, Color.red(acc), Color.green(acc), Color.blue(acc))));
            }
        }

        String[] sprite = { locoRow0, locoRow1, locoRow2, locoRow3, locoRow4 };
        for (int sRow = 0; sRow < 5; sRow++) {
            int r = railR - (4 - sRow);
            if (r < 0 || r >= gRows) continue;
            String line = sprite[sRow];
            for (int i = 0; i < line.length(); i++) {
                char ch = line.charAt(i);
                if (ch == ' ') continue;
                int cx = tx + i;
                if (cx < 0 || cx >= gCols) continue;
                chars[r * gCols + cx] = ch;
                if (sRow <= 1) cols[r * gCols + cx] = (ch == '.') ? pal.inkMuted : pal.inkSecondary;
                else if (sRow == 4 && (ch == 'o' || ch == '+')) cols[r * gCols + cx] = acc;
                else if (sRow == 3 && Character.isLetter(ch) && ch != 'o') cols[r * gCols + cx] = acc;
                else if (ch == '_' || ch == '[' || ch == ']') cols[r * gCols + cx] = pal.inkSecondary;
                else cols[r * gCols + cx] = pal.inkPrimary;
            }
        }

        // Headlight spark
        if (tx >= 1 && tx < gCols && railR - 1 >= 0) {
            chars[(railR - 1) * gCols + tx - 1] = (frame % 2 == 0) ? '*' : '>';
            cols[(railR - 1) * gCols + tx - 1] = acc;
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

    private static void put(char[] chars, int[] cols, int gCols, int gRows,
                            int r, int startCol, String str, int color) {
        if (r < 0 || r >= gRows) return;
        for (int i = 0; i < str.length(); i++) {
            int cx = startCol + i;
            if (cx < 0 || cx >= gCols) continue;
            chars[r * gCols + cx] = str.charAt(i);
            cols[r * gCols + cx] = color;
        }
    }
}
