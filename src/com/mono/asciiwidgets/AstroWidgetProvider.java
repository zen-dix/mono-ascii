package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Calendar;
import java.util.Locale;

public class AstroWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 155; }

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

        // Synodic lunar age calculation from J2000 reference new moon (2000-01-06 18:14 UTC)
        double synodic = 29.53058867;
        double refMs = 947182440000.0; // 2000-01-06T18:14:00Z
        double daysSince = (System.currentTimeMillis() - refMs) / 86400000.0;
        double age = ((daysSince % synodic) + synodic) % synodic;
        double phase = age / synodic; // 0..1
        double illum = 0.5 * (1.0 - Math.cos(2.0 * Math.PI * phase));
        int illumPct = (int) Math.round(illum * 100.0);

        String phaseName = phaseName(phase);

        String rightTag = (frameIdx >= 0 && (frameIdx & 1) == 0 ? "* " : "") + illumPct + "%";
        AsciiDraw.drawTuiFrame(sf, "ASTRO // LUNAR", rightTag);

        // Render 7x13 ASCII shaded moon disc with twinkling ambient stars in dark space
        int rows = 7;
        int cols = 13;
        String[] moonLines = new String[rows];
        char[] starGlyphs = { '*', '+', '.', 'o' };
        for (int r = 0; r < rows; r++) {
            StringBuilder sb = new StringBuilder(cols);
            double ny = (r - (rows - 1) * 0.5) / ((rows - 1) * 0.52);
            for (int col = 0; col < cols; col++) {
                double nx = (col - (cols - 1) * 0.5) / ((cols - 1) * 0.52);
                if (nx * nx + ny * ny > 1.0) {
                    boolean hasStar = frameIdx >= 0
                            && (((r * 7 + col * 11) % 13) == 0)
                            && (((r + col + frameIdx) & 1) == 0);
                    sb.append(hasStar ? starGlyphs[(r + col + frameIdx) & 3] : ' ');
                } else {
                    double termX = Math.cos(2.0 * Math.PI * phase) * Math.sqrt(Math.max(0.0, 1.0 - ny * ny));
                    boolean lit = (phase < 0.5) ? (nx >= termX) : (nx <= -termX);
                    if (lit) {
                        double edgeDist = Math.abs(nx - (phase < 0.5 ? termX : -termX));
                        boolean shimmerRim = frameIdx >= 0 && edgeDist <= 0.35 && ((r + col + frameIdx) % 4 == 0);
                        sb.append(edgeDist > 0.35 || shimmerRim ? pal.asciiLevels[4] : pal.asciiLevels[2]);
                    } else {
                        sb.append(pal.asciiLevels[0]);
                    }
                }
            }
            moonLines[r] = sb.toString();
        }

        boolean wide = dpW >= 220;
        int moonColor = (frameIdx >= 0 && frameIdx == 2) ? pal.inkPrimary : (pal.hasAccent ? pal.accent : pal.inkPrimary);
        if (wide) {
            AsciiDraw.drawAsciiBlock(c, moonLines, padX, 34f * s, 9f * s, 10.5f * s, 5.8f * s, moonColor, true);

            // Extra ambient cosmic stars across right sky
            if (frameIdx >= 0) {
                Paint starP = AsciiDraw.monoPaint(8.0f * s, pal.inkMuted, false);
                c.drawText((frameIdx & 1) == 0 ? "*" : "+", sf.w - padX - 8f * s, 40f * s, starP);
                c.drawText((frameIdx & 1) == 1 ? "*" : ".", sf.w - padX - 18f * s, 56f * s, starP);
            }

            float rx = padX + 94f * s;
            Paint pName = AsciiDraw.monoPaint(10.5f * s, pal.inkPrimary, true);
            c.drawText(phaseName, rx, 40f * s, pName);

            Paint pMeta = AsciiDraw.monoPaint(8.2f * s, pal.inkSecondary, false);
            c.drawText(String.format(Locale.US, "ILLUM  %d%%", illumPct), rx, 58f * s, pMeta);
            c.drawText(String.format(Locale.US, "AGE    %.1f / 29.5D", age), rx, 72f * s, pMeta);

            Calendar now = Calendar.getInstance();
            float dayFrac = (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) / 1440f;
            float animDay = frameIdx >= 0 ? Math.min(1f, dayFrac + (frameIdx == 1 ? 0.05f : 0f)) : dayFrac;
            c.drawText("SOLAR CYCLE", rx, sf.h - 27f * s, AsciiDraw.monoPaint(7.4f * s, pal.inkMuted, true));
            AsciiDraw.drawSegmentedBar(c, rx, sf.h - 21f * s, sf.w - padX - rx, 5.5f * s, animDay, 14, pal);
        } else {
            float cellW = 5.2f * s;
            float blockW = cols * cellW;
            float startX = (sf.w - blockW) * 0.5f;
            AsciiDraw.drawAsciiBlock(c, moonLines, startX, 33f * s, 8.0f * s, 9.2f * s, cellW, moonColor, true);

            Paint pName = AsciiDraw.monoPaint(8.4f * s, pal.inkPrimary, true);
            pName.setTextAlign(Paint.Align.CENTER);
            c.drawText(phaseName, sf.w * 0.5f, sf.h - 25f * s, pName);

            Paint pAge = AsciiDraw.monoPaint(7.4f * s, (frameIdx >= 0 && (frameIdx & 1) == 0) ? pal.inkSecondary : pal.inkMuted, false);
            pAge.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.format(Locale.US, "AGE %.1fD · CYCLE %d%%", age, (int) (phase * 100)),
                    sf.w * 0.5f, sf.h - 13f * s, pAge);
        }

        return sf.bitmap;
    }

    private static String phaseName(double phase) {
        if (phase < 0.04 || phase >= 0.96) return "NEW MOON";
        if (phase < 0.21) return "WAXING CRESCENT";
        if (phase < 0.29) return "FIRST QUARTER";
        if (phase < 0.46) return "WAXING GIBBOUS";
        if (phase < 0.54) return "FULL MOON";
        if (phase < 0.71) return "WANING GIBBOUS";
        if (phase < 0.79) return "LAST QUARTER";
        return "WANING CRESCENT";
    }
}
