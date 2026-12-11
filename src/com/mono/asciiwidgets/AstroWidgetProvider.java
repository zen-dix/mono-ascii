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
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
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

        AsciiDraw.drawHeader(sf, "ASTRO // LUNAR", illumPct + "%  ↻");

        // Render 9x13 ASCII shaded moon disc
        int rows = 7;
        int cols = 13;
        String[] moonLines = new String[rows];
        for (int r = 0; r < rows; r++) {
            StringBuilder sb = new StringBuilder(cols);
            double ny = (r - (rows - 1) * 0.5) / ((rows - 1) * 0.52);
            for (int col = 0; col < cols; col++) {
                double nx = (col - (cols - 1) * 0.5) / ((cols - 1) * 0.52);
                if (nx * nx + ny * ny > 1.0) {
                    sb.append(' ');
                } else {
                    // Terminator position based on phase
                    double termX = Math.cos(2.0 * Math.PI * phase) * Math.sqrt(Math.max(0.0, 1.0 - ny * ny));
                    boolean lit;
                    if (phase < 0.5) {
                        // Waxing: right side lit
                        lit = nx >= termX;
                    } else {
                        // Waning: left side lit
                        lit = nx <= -termX;
                    }
                    if (lit) {
                        double edgeDist = Math.abs(nx - (phase < 0.5 ? termX : -termX));
                        sb.append(edgeDist > 0.35 ? pal.asciiLevels[4] : pal.asciiLevels[2]);
                    } else {
                        sb.append(pal.asciiLevels[0]);
                    }
                }
            }
            moonLines[r] = sb.toString();
        }

        boolean wide = dpW >= 220;
        int moonColor = pal.hasAccent ? pal.accent : pal.inkPrimary;
        if (wide) {
            AsciiDraw.drawAsciiBlock(c, moonLines, padX, 46f * s, 9f * s, 10.5f * s, 5.8f * s, moonColor, true);

            float rx = padX + 94f * s;
            Paint pName = AsciiDraw.monoPaint(11f * s, pal.inkPrimary, true);
            c.drawText(phaseName, rx, 52f * s, pName);

            Paint pMeta = AsciiDraw.monoPaint(8.5f * s, pal.inkSecondary, false);
            c.drawText(String.format(Locale.US, "ILLUM  %d%%", illumPct), rx, 70f * s, pMeta);
            c.drawText(String.format(Locale.US, "AGE    %.1f / 29.5D", age), rx, 84f * s, pMeta);

            Calendar now = Calendar.getInstance();
            float dayFrac = (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) / 1440f;
            c.drawText("SOLAR CYCLE", rx, sf.h - 24f * s, AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, true));
            AsciiDraw.drawSegmentedBar(c, rx, sf.h - 19f * s, sf.w - padX - rx, 6f * s, dayFrac, 14, pal);
        } else {
            float cellW = 5.4f * s;
            float blockW = cols * cellW;
            float startX = (sf.w - blockW) * 0.5f;
            AsciiDraw.drawAsciiBlock(c, moonLines, startX, 44f * s, 8.2f * s, 9.5f * s, cellW, moonColor, true);

            Paint pName = AsciiDraw.monoPaint(8.6f * s, pal.inkPrimary, true);
            pName.setTextAlign(Paint.Align.CENTER);
            c.drawText(phaseName, sf.w * 0.5f, sf.h - 22f * s, pName);

            Paint pAge = AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, false);
            pAge.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.format(Locale.US, "AGE %.1fD · CYCLE %d%%", age, (int) (phase * 100)),
                    sf.w * 0.5f, sf.h - 10f * s, pAge);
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
