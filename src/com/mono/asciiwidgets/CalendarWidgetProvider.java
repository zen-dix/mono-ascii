package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class CalendarWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.DAY_OF_MONTH);
        int maxDays = now.getActualMaximum(Calendar.DAY_OF_MONTH);
        String monthTitle = new SimpleDateFormat("MMM yyyy", Locale.US).format(now.getTime()).toUpperCase(Locale.US);
        int weekNum = now.get(Calendar.WEEK_OF_YEAR);

        AsciiDraw.drawHeader(sf, monthTitle, "W" + weekNum + "  ↻");

        Calendar first = (Calendar) now.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int firstDow = first.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int offset = (firstDow == Calendar.SUNDAY) ? 6 : (firstDow - Calendar.MONDAY); // Monday-first 0..6

        boolean wide = dpW >= 225;
        float calW = wide ? (sf.w * 0.56f - padX) : (sf.w - padX * 2f);

        String[] dowLabels = { "M", "T", "W", "T", "F", "S", "S" };
        float colW = calW / 7f;
        float dowY = 41f * s;
        Paint dowP = AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, true);
        dowP.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) {
            c.drawText(dowLabels[i], padX + (i + 0.5f) * colW, dowY, dowP);
        }

        float gridTop = 46f * s;
        float gridBottom = wide ? (sf.h - 12f * s) : (sf.h - 32f * s);
        float rowH = (gridBottom - gridTop) / 6f;

        Paint dayP = AsciiDraw.monoPaint(8.4f * s, pal.inkSecondary, false);
        dayP.setTextAlign(Paint.Align.CENTER);
        Paint pillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        pillP.setColor(pal.accent);

        int day = 1;
        for (int row = 0; row < 6 && day <= maxDays; row++) {
            for (int col = 0; col < 7 && day <= maxDays; col++) {
                if (row == 0 && col < offset) continue;
                float cx = padX + (col + 0.5f) * colW;
                float cy = gridTop + (row + 0.5f) * rowH;

                if (day == today) {
                    float boxW = Math.min(colW * 0.88f, rowH * 0.88f);
                    c.drawRoundRect(new RectF(cx - boxW * 0.5f, cy - boxW * 0.5f, cx + boxW * 0.5f, cy + boxW * 0.5f),
                            4f * s, 4f * s, pillP);
                    dayP.setColor(pal.accentTextOn);
                    dayP.setFakeBoldText(true);
                } else if (col >= 5) {
                    dayP.setColor(pal.inkMuted);
                    dayP.setFakeBoldText(false);
                } else {
                    dayP.setColor(pal.inkSecondary);
                    dayP.setFakeBoldText(false);
                }
                c.drawText(String.valueOf(day), cx, cy + 3f * s, dayP);
                day++;
            }
        }

        // Countdown computation
        String cdTitle = AsciiDraw.ellipsize(Prefs.getCountdownTitle(ctx), 14);
        String cdDate = Prefs.getCountdownDate(ctx);
        long diffDays = 0;
        try {
            Date target = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(cdDate);
            if (target != null) {
                Calendar tCal = Calendar.getInstance();
                tCal.setTime(target);
                tCal.set(Calendar.HOUR_OF_DAY, 0); tCal.set(Calendar.MINUTE, 0); tCal.set(Calendar.SECOND, 0);
                Calendar nCal = Calendar.getInstance();
                nCal.set(Calendar.HOUR_OF_DAY, 0); nCal.set(Calendar.MINUTE, 0); nCal.set(Calendar.SECOND, 0);
                diffDays = Math.round((tCal.getTimeInMillis() - nCal.getTimeInMillis()) / 86400000.0);
            }
        } catch (Exception ignored) {}

        String tMinus = diffDays >= 0 ? ("T-" + diffDays + "D") : ("T+" + Math.abs(diffDays) + "D");

        if (wide) {
            float rx = sf.w * 0.60f;
            Paint divP = new Paint(Paint.ANTI_ALIAS_FLAG);
            divP.setColor(pal.border);
            divP.setStrokeWidth(Math.max(1f, 0.8f * s));
            c.drawLine(rx - 10f * s, 36f * s, rx - 10f * s, sf.h - 12f * s, divP);

            Paint lbl = AsciiDraw.monoPaint(8f * s, pal.inkMuted, true);
            c.drawText("COUNTDOWN", rx, 46f * s, lbl);

            Paint bigT = AsciiDraw.monoPaint(24f * s, pal.inkPrimary, true);
            c.drawText(tMinus, rx, 76f * s, bigT);

            Paint ttlP = AsciiDraw.monoPaint(8.8f * s, pal.inkSecondary, true);
            c.drawText(cdTitle, rx, 94f * s, ttlP);

            Paint dtP = AsciiDraw.monoPaint(7.8f * s, pal.inkMuted, false);
            c.drawText(cdDate, rx, sf.h - 14f * s, dtP);
        } else {
            Paint divP = new Paint(Paint.ANTI_ALIAS_FLAG);
            divP.setColor(pal.border);
            divP.setStrokeWidth(Math.max(1f, 0.8f * s));
            c.drawLine(padX, sf.h - 26f * s, sf.w - padX, sf.h - 26f * s, divP);

            Paint fp = AsciiDraw.monoPaint(8f * s, pal.inkSecondary, true);
            c.drawText(AsciiDraw.ellipsize(cdTitle, 11), padX, sf.h - 11f * s, fp);

            Paint tp = AsciiDraw.monoPaint(8.5f * s, pal.inkPrimary, true);
            tp.setTextAlign(Paint.Align.RIGHT);
            c.drawText(tMinus, sf.w - padX, sf.h - 11f * s, tp);
        }
        return sf.bitmap;
    }
}
