package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class WorldClockWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 126; }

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

        AsciiDraw.drawHeader(sf, "WORLD // ZONES", "4 CITIES  ↻");

        String[] tzIds = {
            TimeZone.getDefault().getID(),
            "UTC",
            "America/New_York",
            "Asia/Tokyo"
        };
        String[] labels = { "LOCAL", "UTC", "NYC", "TYO" };

        Date now = new Date();
        boolean use24 = Prefs.isClock24h(ctx);
        SimpleDateFormat tFmt = new SimpleDateFormat(use24 ? "HH:mm" : "hh:mm", Locale.US);
        SimpleDateFormat hFmt = new SimpleDateFormat("HH", Locale.US);
        SimpleDateFormat dFmt = new SimpleDateFormat("EEE", Locale.US);
        int localOffset = TimeZone.getDefault().getOffset(now.getTime());

        boolean fourCols = dpW >= 220;
        int cols = fourCols ? 4 : 2;
        int rows = fourCols ? 1 : 2;
        float startY = 38f * s;
        float availW = sf.w - padX * 2f;
        float availH = sf.h - startY - 10f * s;
        float colW = availW / cols;
        float rowH = availH / rows;

        Paint lblP = AsciiDraw.monoPaint(8.5f * s, pal.inkSecondary, true);
        Paint timeP = AsciiDraw.monoPaint((fourCols ? 20f : 17f) * s, pal.inkPrimary, true);
        Paint subP = AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, false);
        Paint divP = new Paint(Paint.ANTI_ALIAS_FLAG);
        divP.setColor(pal.border);
        divP.setStrokeWidth(Math.max(1f, 0.7f * s));

        for (int i = 0; i < 4; i++) {
            int col = i % cols;
            int row = i / cols;
            float cx = padX + col * colW + (col > 0 ? 6f * s : 0f);
            float cy = startY + row * rowH;

            if (col > 0) {
                float lx = padX + col * colW - 2f * s;
                c.drawLine(lx, cy + 4f * s, lx, cy + rowH - 4f * s, divP);
            }

            TimeZone tz = TimeZone.getTimeZone(tzIds[i]);
            tFmt.setTimeZone(tz);
            hFmt.setTimeZone(tz);
            dFmt.setTimeZone(tz);

            int hr = Integer.parseInt(hFmt.format(now));
            String icon = (hr >= 6 && hr < 19) ? "☀" : "☾";
            int diffH = Math.round((tz.getOffset(now.getTime()) - localOffset) / 3600000f);
            String diffStr = (diffH == 0) ? "0H" : ((diffH > 0 ? "+" : "") + diffH + "H");

            c.drawText(labels[i] + " " + icon, cx, cy + rowH * 0.24f, lblP);
            c.drawText(tFmt.format(now), cx, cy + rowH * (fourCols ? 0.62f : 0.64f), timeP);
            c.drawText(dFmt.format(now).toUpperCase(Locale.US) + " · " + diffStr,
                    cx, cy + rowH * (fourCols ? 0.86f : 0.90f), subP);
        }

        return sf.bitmap;
    }
}
