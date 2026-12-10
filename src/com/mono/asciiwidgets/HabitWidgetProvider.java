package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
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
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        String[] names = Prefs.getHabitNames(ctx);
        int todayMask = Prefs.getHabitMaskForDay(ctx, Prefs.dateKey(0));
        int doneToday = Integer.bitCount(todayMask & 0xF);

        AsciiDraw.drawHeader(sf, "HABITS // 14D", doneToday + "/4 TODAY  ↻");

        int daysToShow = dpW < 210 ? 7 : 14;
        float topY = 36f * s;
        float availH = sf.h - topY - 10f * s;
        float rowH = availH / 4f;

        Paint nameP = AsciiDraw.monoPaint(9f * s, pal.inkPrimary, true);
        Paint strkP = AsciiDraw.monoPaint(8f * s, pal.inkMuted, false);
        strkP.setTextAlign(Paint.Align.RIGHT);
        Paint cellP = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int row = 0; row < 4; row++) {
            float cy = topY + row * rowH;
            float baseline = cy + rowH * 0.64f;
            boolean checkedToday = (todayMask & (1 << row)) != 0;

            String box = checkedToday ? "[■] " : "[ ] ";
            nameP.setColor(checkedToday ? pal.inkPrimary : pal.inkSecondary);
            c.drawText(box + AsciiDraw.ellipsize(names[row], 7), padX, baseline, nameP);

            // Compute current streak
            int streak = 0;
            for (int d = 0; d < 60; d++) {
                int m = Prefs.getHabitMaskForDay(ctx, Prefs.dateKey(d));
                if ((m & (1 << row)) != 0) streak++;
                else if (d > 0) break;
            }
            c.drawText(streak + "d", sf.w - padX, baseline, strkP);

            // Draw 14-day (or 7-day) monochrome ASCII matrix
            float gridRight = sf.w - padX - 28f * s;
            float gridLeft = padX + 74f * s;
            float gridW = gridRight - gridLeft;
            if (gridW > 20f * s) {
                float pitch = gridW / daysToShow;
                float sz = Math.min(pitch * 0.72f, rowH * 0.56f);
                float cellY = cy + (rowH - sz) * 0.5f;
                for (int d = 0; d < daysToShow; d++) {
                    int daysAgo = daysToShow - 1 - d;
                    int m = Prefs.getHabitMaskForDay(ctx, Prefs.dateKey(daysAgo));
                    boolean done = (m & (1 << row)) != 0;
                    cellP.setColor(done ? (daysAgo == 0 ? pal.inkPrimary : pal.levelColors[3]) : pal.levelColors[0]);
                    float cx = gridLeft + d * pitch + (pitch - sz) * 0.5f;
                    c.drawRoundRect(cx, cellY, cx + sz, cellY + sz, sz * 0.22f, sz * 0.22f, cellP);
                }
            }
        }
        return sf.bitmap;
    }
}
