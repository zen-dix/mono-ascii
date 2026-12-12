package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.Calendar;
import java.util.Locale;

public class YearDotsWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 138; }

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
        float padX = 14f * s;

        Calendar now = Calendar.getInstance();
        int year = now.get(Calendar.YEAR);
        int dayOfYear = now.get(Calendar.DAY_OF_YEAR);
        int totalDays = now.getActualMaximum(Calendar.DAY_OF_YEAR);
        float pct = dayOfYear * 100f / totalDays;

        String rightPct = String.format(Locale.US, "%.1f%%", pct) + (frameIdx >= 0 && (frameIdx & 1) == 0 ? " *" : "");
        AsciiDraw.drawTuiFrame(sf, "YEAR // " + year, rightPct);

        float top = 26f * s;
        float bot = sf.h - 24f * s;
        float availW = sf.w - padX * 2f;
        float availH = Math.max(28f * s, bot - top);

        int cols = dpW >= 220 ? 29 : 20;
        int rows = (int) Math.ceil(totalDays / (float) cols);
        float colW = availW / cols;
        float rowH = availH / rows;
        float sz = Math.min(colW, rowH) * 0.72f;
        float corner = sz * 0.14f;

        Paint pastP = AsciiDraw.fillPaint(pal.hasAccent ? pal.levelColors[3] : pal.levelColors[4]);
        Paint pastHiP = AsciiDraw.fillPaint(pal.hasAccent ? pal.accent : pal.inkPrimary);
        Paint futureP = AsciiDraw.fillPaint(pal.levelColors[0]);
        Paint futureHiP = AsciiDraw.fillPaint(pal.levelColors[1]);
        Paint todayP = AsciiDraw.fillPaint(pal.hasAccent ? pal.accent : pal.inkPrimary);
        Paint todayRing = AsciiDraw.strokePaint(pal.inkPrimary, Math.max(1.1f, 0.9f * s));
        RectF cellR = new RectF();

        for (int i = 0; i < totalDays; i++) {
            int col = i % cols;
            int row = i / cols;
            float cx = padX + (col + 0.5f) * colW;
            float cy = top + (row + 0.5f) * rowH;
            int d = i + 1;
            boolean inWave = frameIdx >= 0 && ((col + row * 2) % 6 == (frameIdx % 6));
            if (d < dayOfYear) {
                float hs = inWave ? sz * 0.54f : sz * 0.5f;
                cellR.set(cx - hs, cy - hs, cx + hs, cy + hs);
                c.drawRoundRect(cellR, corner, corner, inWave ? pastHiP : pastP);
            } else if (d == dayOfYear) {
                float pulse = frameIdx >= 0 ? (0.58f + ((frameIdx & 1) == 0 ? 0.14f : 0.02f)) : 0.62f;
                float hs = sz * pulse;
                cellR.set(cx - hs, cy - hs, cx + hs, cy + hs);
                c.drawRoundRect(cellR, corner, corner, todayP);
                c.drawRoundRect(cellR, corner, corner, todayRing);
            } else {
                cellR.set(cx - sz * 0.45f, cy - sz * 0.45f, cx + sz * 0.45f, cy + sz * 0.45f);
                c.drawRoundRect(cellR, corner, corner, inWave ? futureHiP : futureP);
            }
        }

        Paint fp = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkSecondary, true, Paint.Align.LEFT);
        c.drawText(String.format(Locale.US, "DAY %d/%d", dayOfYear, totalDays), padX, sf.h - 11.5f * s, fp);

        String bar = dpW >= 220
                ? AsciiDraw.makeAsciiBar(Math.min(1f, dayOfYear / (float) totalDays + (frameIdx == 1 ? 0.06f : 0f)), 10, pal) + " "
                : "";
        Paint rp = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.RIGHT);
        c.drawText(bar + "-" + (totalDays - dayOfYear) + "D LEFT", sf.w - padX, sf.h - 11.5f * s, rp);

        return sf.bitmap;
    }
}
