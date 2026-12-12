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

        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.DAY_OF_MONTH);
        int maxDays = now.getActualMaximum(Calendar.DAY_OF_MONTH);
        String monthTitle = new SimpleDateFormat("MMM yyyy", Locale.US).format(now.getTime()).toUpperCase(Locale.US);
        int weekNum = now.get(Calendar.WEEK_OF_YEAR);

        String tagRight = (frameIdx >= 0 && (frameIdx & 1) == 0 ? "* " : "") + "W" + weekNum;
        AsciiDraw.drawTuiFrame(sf, "CAL // " + monthTitle, tagRight);

        Calendar first = (Calendar) now.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int firstDow = first.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int offset = (firstDow == Calendar.SUNDAY) ? 6 : (firstDow - Calendar.MONDAY); // Mon-first 0..6

        boolean wide = dpW >= 225;
        float padX = 13f * s;
        float calW = wide ? (sf.w * 0.56f - padX) : (sf.w - padX * 2f);

        String[] dowLabels = { "Mo", "Tu", "We", "Th", "Fr", "Sa", "Su" };
        float colW = calW / 7f;
        float dowY = 31f * s;
        Paint dowP = AsciiDraw.pooledMonoPaint(0, (wide ? 7.4f : 6.9f) * s, pal.inkMuted, true, Paint.Align.CENTER);
        for (int i = 0; i < 7; i++) {
            boolean dowHi = frameIdx >= 0 && ((i & 3) == frameIdx);
            dowP.setColor(dowHi ? pal.inkPrimary : (i >= 5 ? pal.inkMuted : pal.inkSecondary));
            c.drawText(dowLabels[i], padX + (i + 0.5f) * colW, dowY, dowP);
        }

        Paint ruleP = AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.7f * s));
        c.drawLine(padX, 34.5f * s, padX + calW, 34.5f * s, ruleP);

        float gridTop = 37f * s;
        float gridBottom = wide ? (sf.h - 12f * s) : (sf.h - 29f * s);
        float rowH = (gridBottom - gridTop) / 6f;

        Paint dayP = AsciiDraw.pooledMonoPaint(1, (wide ? 8.0f : 7.6f) * s, pal.inkPrimary, false, Paint.Align.CENTER);
        Paint invBg = AsciiDraw.fillPaint(pal.hasAccent ? pal.accent : pal.inkPrimary);
        Paint haloStroke = AsciiDraw.strokePaint(pal.inkPrimary, Math.max(1f, 0.9f * s));
        RectF invR = new RectF();

        int day = 1;
        for (int row = 0; row < 6 && day <= maxDays; row++) {
            for (int col = 0; col < 7 && day <= maxDays; col++) {
                if (row == 0 && col < offset) continue;
                float cx = padX + (col + 0.5f) * colW;
                float cy = gridTop + (row + 0.5f) * rowH;

                if (day == today) {
                    float boxW = Math.min(colW * 0.92f, rowH * 0.90f);
                    boolean pulseBig = frameIdx >= 0 && (frameIdx & 1) == 0;
                    if (pulseBig) boxW *= 1.06f;
                    invR.set(cx - boxW * 0.5f, cy - boxW * 0.5f, cx + boxW * 0.5f, cy + boxW * 0.5f);
                    c.drawRoundRect(invR, 1.8f * s, 1.8f * s, invBg);
                    if (frameIdx >= 0 && !pulseBig) {
                        invR.inset(-1.2f * s, -1.2f * s);
                        c.drawRoundRect(invR, 2.2f * s, 2.2f * s, haloStroke);
                    }
                    dayP.setColor(pal.accentTextOn);
                    dayP.setFakeBoldText(true);
                } else if (day < today) {
                    boolean wave = frameIdx >= 0 && ((row + col) % 4 == frameIdx);
                    dayP.setColor(wave ? pal.inkSecondary : pal.inkMuted);
                    dayP.setFakeBoldText(false);
                } else if (col >= 5) {
                    boolean wave = frameIdx >= 0 && ((row + col) % 4 == frameIdx);
                    dayP.setColor(wave ? pal.inkSecondary : pal.inkMuted);
                    dayP.setFakeBoldText(false);
                } else {
                    boolean wave = frameIdx >= 0 && ((row + col) % 4 == frameIdx);
                    dayP.setColor(wave && pal.hasAccent ? pal.accent : pal.inkPrimary);
                    dayP.setFakeBoldText(wave);
                }
                c.drawText(String.format(Locale.US, "%2d", day), cx, cy + 2.7f * s, dayP);
                day++;
            }
        }

        // Countdown computation
        String cdTitle = AsciiDraw.ellipsize(Prefs.getCountdownTitle(ctx), 13);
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
        float monthFrac = today / (float) Math.max(1, maxDays);

        if (wide) {
            float rx = sf.w * 0.60f;
            float rightEdge = sf.w - padX;
            c.drawLine(rx - 8f * s, 22f * s, rx - 8f * s, sf.h - 11f * s, ruleP);

            Paint lbl = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkMuted, true, Paint.Align.LEFT);
            lbl.setLetterSpacing(0.04f);
            c.drawText("COUNTDOWN", rx, 31f * s, lbl);

            Paint bigT = AsciiDraw.pooledMonoPaint(1, 19.5f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true, Paint.Align.LEFT);
            c.drawText((frameIdx >= 0 && (frameIdx & 1) == 0 ? "[" : "{") + tMinus + (frameIdx >= 0 && (frameIdx & 1) == 0 ? "]" : "}"),
                    rx, 56f * s, bigT);

            Paint ttlP = AsciiDraw.pooledMonoPaint(2, 8.0f * s, pal.inkPrimary, true, Paint.Align.LEFT);
            c.drawText("> " + cdTitle + (frameIdx >= 0 && (frameIdx & 1) == 0 ? "_" : ""), rx, 73f * s, ttlP);

            Paint barP = AsciiDraw.pooledMonoPaint(3, 7.2f * s, pal.hasAccent ? pal.accent : pal.inkSecondary, true, Paint.Align.LEFT);
            int barCells = Math.max(6, Math.min(10, (int) ((rightEdge - rx) / (7.8f * s)) - 4));
            float barPulse = frameIdx >= 0 ? Math.min(1f, monthFrac + (frameIdx == 1 ? 0.08f : 0f)) : monthFrac;
            c.drawText(AsciiDraw.makeAsciiBar(barPulse, barCells, pal) + " " + Math.round(monthFrac * 100f) + "%",
                    rx, sf.h - 24f * s, barP);

            Paint dtP = AsciiDraw.pooledMonoPaint(0, 7.2f * s, pal.inkMuted, false, Paint.Align.LEFT);
            c.drawText("DUE " + cdDate, rx, sf.h - 12f * s, dtP);
        } else {
            c.drawLine(padX, sf.h - 25f * s, sf.w - padX, sf.h - 25f * s, ruleP);

            Paint fp = AsciiDraw.pooledMonoPaint(0, 7.4f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            c.drawText("> " + AsciiDraw.ellipsize(cdTitle, 9), padX, sf.h - 12.5f * s, fp);

            Paint tp = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true, Paint.Align.RIGHT);
            c.drawText("[" + tMinus + "]" + (frameIdx >= 0 && (frameIdx & 1) == 0 ? "*" : ""), sf.w - padX, sf.h - 12.5f * s, tp);
        }
        return sf.bitmap;
    }
}
