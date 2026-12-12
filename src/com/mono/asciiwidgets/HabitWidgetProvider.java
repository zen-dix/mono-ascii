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

public class HabitWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_HABIT = "com.mono.asciiwidgets.ACTION_HABIT_TOGGLE";
    private static final String EXTRA_HABIT_IDX = "habit_idx";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 148; }
    @Override protected int getLayoutId() { return R.layout.widget_habit; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        int[] rowIds = { R.id.habit_row_0, R.id.habit_row_1, R.id.habit_row_2, R.id.habit_row_3 };
        for (int i = 0; i < 4; i++) {
            Intent ti = new Intent(ctx, HabitWidgetProvider.class);
            ti.setAction(ACTION_TOGGLE_HABIT);
            ti.putExtra(EXTRA_HABIT_IDX, i);
            PendingIntent pi = PendingIntent.getBroadcast(
                    ctx, 200 + i, ti, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(rowIds[i], pi);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_HABIT.equals(intent.getAction())) {
            int idx = intent.getIntExtra(EXTRA_HABIT_IDX, -1);
            if (idx >= 0 && idx < 4) {
                Prefs.toggleHabitToday(context, idx);
                AppWidgetManager mgr = AppWidgetManager.getInstance(context);
                int[] ids = mgr.getAppWidgetIds(new ComponentName(context, HabitWidgetProvider.class));
                if (ids != null && ids.length > 0) {
                    updateAsync(context, mgr, ids, false);
                }
            }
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
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        String[] names = Prefs.getHabitNames(ctx);
        int todayMask = Prefs.getHabitMaskForDay(ctx, Prefs.dateKey(0));
        int doneToday = Integer.bitCount(todayMask & 0xF);

        int donePct = Math.round(doneToday * 100f / 4f);
        String rightTag = donePct + "% · " + doneToday + "/4" + (frameIdx >= 0 && (frameIdx & 1) == 0 ? " *" : "");
        AsciiDraw.drawTuiFrame(sf, "HABITS // 14D", rightTag);

        int daysToShow = dpW < 210 ? 7 : 14;
        float topY = 26f * s;
        float availH = sf.h - topY - 12f * s;
        float rowH = availH / 4f;

        Paint nameP = AsciiDraw.pooledMonoPaint(0, 8.6f * s, pal.inkPrimary, true, Paint.Align.LEFT);
        Paint strkP = AsciiDraw.pooledMonoPaint(1, 7.8f * s, pal.inkMuted, false, Paint.Align.RIGHT);
        Paint cellP = AsciiDraw.fillPaint(pal.accent);
        RectF cellR = new RectF();

        int focusRow = frameIdx >= 0 ? (frameIdx % 4) : -1;

        for (int row = 0; row < 4; row++) {
            float cy = topY + row * rowH;
            float baseline = cy + rowH * 0.65f;
            boolean checkedToday = (todayMask & (1 << row)) != 0;
            boolean isFocus = (row == focusRow);

            String box = checkedToday
                    ? (isFocus ? "[*] " : "[x] ")
                    : (isFocus ? "[_] " : "[ ] ");
            nameP.setColor(checkedToday ? (pal.hasAccent ? pal.accent : pal.inkPrimary)
                    : (isFocus ? pal.inkPrimary : pal.inkSecondary));
            c.drawText(box + AsciiDraw.ellipsize(names[row], 7), padX, baseline, nameP);

            // Compute current streak
            int streak = 0;
            for (int d = 0; d < 60; d++) {
                int m = Prefs.getHabitMaskForDay(ctx, Prefs.dateKey(d));
                if ((m & (1 << row)) != 0) streak++;
                else if (d > 0) break;
            }
            strkP.setColor(isFocus && streak > 0 ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.inkMuted);
            c.drawText(streak + "d", sf.w - padX, baseline, strkP);

            // Draw 14-day (or 7-day) dense monospace ASCII matrix with wave shimmer
            float gridRight = sf.w - padX - 28f * s;
            float gridLeft = padX + 74f * s;
            float gridW = gridRight - gridLeft;
            if (gridW > 20f * s) {
                float pitch = gridW / daysToShow;
                float sz = Math.min(pitch * 0.76f, rowH * 0.56f);
                float cellY = cy + (rowH - sz) * 0.5f;
                for (int d = 0; d < daysToShow; d++) {
                    int daysAgo = daysToShow - 1 - d;
                    int m = Prefs.getHabitMaskForDay(ctx, Prefs.dateKey(daysAgo));
                    boolean done = (m & (1 << row)) != 0;
                    boolean wave = frameIdx >= 0 && ((d + row) % 4 == frameIdx);
                    if (done) {
                        cellP.setColor((daysAgo == 0 || wave) ? pal.accent : pal.levelColors[3]);
                    } else {
                        cellP.setColor(wave ? pal.levelColors[1] : pal.levelColors[0]);
                    }
                    float drawSz = (done && wave) ? sz * 1.08f : sz;
                    float cx = gridLeft + d * pitch + (pitch - drawSz) * 0.5f;
                    float cyBox = cy + (rowH - drawSz) * 0.5f;
                    cellR.set(cx, cyBox, cx + drawSz, cyBox + drawSz);
                    c.drawRoundRect(cellR, drawSz * 0.14f, drawSz * 0.14f, cellP);
                }
            }
        }
        return sf.bitmap;
    }
}
