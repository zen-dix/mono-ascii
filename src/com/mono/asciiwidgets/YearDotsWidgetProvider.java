package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Calendar;
import java.util.Locale;

public class YearDotsWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 138; }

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

        Calendar now = Calendar.getInstance();
        int year = now.get(Calendar.YEAR);
        int dayOfYear = now.get(Calendar.DAY_OF_YEAR);
        int totalDays = now.getActualMaximum(Calendar.DAY_OF_YEAR);
        float pct = dayOfYear * 100f / totalDays;

        AsciiDraw.drawHeader(sf, "YEAR." + year + " // MATRIX",
                String.format(Locale.US, "%.1f%%  ↻", pct));

        float top = 36f * s;
        float bot = sf.h - 22f * s;
        float availW = sf.w - padX * 2f;
        float availH = Math.max(30f * s, bot - top);

        int cols = dpW >= 220 ? 29 : 20;
        int rows = (int) Math.ceil(totalDays / (float) cols);
        float colW = availW / cols;
        float rowH = availH / rows;
        float r = Math.min(colW, rowH) * 0.34f;

        Paint pastP = new Paint(Paint.ANTI_ALIAS_FLAG);
        pastP.setColor(pal.inkPrimary);

        Paint futureP = new Paint(Paint.ANTI_ALIAS_FLAG);
        futureP.setColor(pal.levelColors[0]);

        Paint todayRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        todayRing.setColor(pal.inkPrimary);
        todayRing.setStyle(Paint.Style.STROKE);
        todayRing.setStrokeWidth(Math.max(1.5f, 1.3f * s));

        for (int i = 0; i < totalDays; i++) {
            int col = i % cols;
            int row = i / cols;
            float cx = padX + (col + 0.5f) * colW;
            float cy = top + (row + 0.5f) * rowH;
            int d = i + 1;
            if (d < dayOfYear) {
                c.drawCircle(cx, cy, r, pastP);
            } else if (d == dayOfYear) {
                c.drawCircle(cx, cy, r * 1.2f, todayRing);
                c.drawCircle(cx, cy, r * 0.55f, pastP);
            } else {
                c.drawCircle(cx, cy, r * 0.85f, futureP);
            }
        }

        Paint fp = AsciiDraw.monoPaint(8.2f * s, pal.inkSecondary, false);
        c.drawText(String.format(Locale.US, "DAY %d / %d", dayOfYear, totalDays), padX, sf.h - 8f * s, fp);

        Paint rp = AsciiDraw.monoPaint(8.2f * s, pal.inkMuted, false);
        rp.setTextAlign(Paint.Align.RIGHT);
        c.drawText((totalDays - dayOfYear) + "D REMAINING", sf.w - padX, sf.h - 8f * s, rp);

        return sf.bitmap;
    }
}
