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
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class WorldClockWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_24H = "com.mono.asciiwidgets.ACTION_WORLD_TOGGLE_24H";

    // { shortCode, TimeZoneId, displayName }
    public static final String[][] CITY_CATALOG = {
        { "LOCAL", "",                    "Device Local" },
        { "UTC",   "UTC",                 "Coordinated UTC" },
        { "LON",   "Europe/London",       "London" },
        { "PAR",   "Europe/Paris",        "Paris" },
        { "BER",   "Europe/Berlin",       "Berlin" },
        { "MSK",   "Europe/Moscow",       "Moscow" },
        { "IST",   "Europe/Istanbul",     "Istanbul" },
        { "DXB",   "Asia/Dubai",          "Dubai" },
        { "DEL",   "Asia/Kolkata",        "New Delhi" },
        { "BKK",   "Asia/Bangkok",        "Bangkok" },
        { "SIN",   "Asia/Singapore",      "Singapore" },
        { "HKG",   "Asia/Hong_Kong",      "Hong Kong" },
        { "SHA",   "Asia/Shanghai",       "Shanghai" },
        { "TYO",   "Asia/Tokyo",          "Tokyo" },
        { "SEL",   "Asia/Seoul",          "Seoul" },
        { "SYD",   "Australia/Sydney",    "Sydney" },
        { "AKL",   "Pacific/Auckland",    "Auckland" },
        { "NYC",   "America/New_York",    "New York" },
        { "LAX",   "America/Los_Angeles", "Los Angeles" },
        { "TOR",   "America/Toronto",     "Toronto" },
        { "SAO",   "America/Sao_Paulo",   "Sao Paulo" }
    };

    public static String resolveTzId(String code) {
        if (code == null || "LOCAL".equalsIgnoreCase(code.trim())) {
            return TimeZone.getDefault().getID();
        }
        String up = code.trim().toUpperCase(Locale.US);
        for (String[] row : CITY_CATALOG) {
            if (row[0].equals(up)) {
                return row[1].isEmpty() ? TimeZone.getDefault().getID() : row[1];
            }
        }
        return up;
    }

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 126; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent ti = new Intent(ctx, WorldClockWidgetProvider.class);
        ti.setAction(ACTION_TOGGLE_24H);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 5, ti,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_24H.equals(intent.getAction())) {
            Prefs.setClock24h(context, !Prefs.isClock24h(context));
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, WorldClockWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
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

        boolean use24 = Prefs.isClock24h(ctx);
        boolean wide = dpW >= 220;
        String[] zones = Prefs.getWorldZones(ctx);

        AsciiDraw.drawTuiFrame(sf, wide ? "TIMEDATECTL // ZONES" : "TIMEDATECTL", use24 ? "24H" : "12H");

        Date now = new Date();
        SimpleDateFormat tFmt = new SimpleDateFormat(use24 ? "HH:mm" : "hh:mm", Locale.US);
        SimpleDateFormat hFmt = new SimpleDateFormat("HH", Locale.US);
        SimpleDateFormat dFmt = new SimpleDateFormat("EEE", Locale.US);
        int localOffset = TimeZone.getDefault().getOffset(now.getTime());

        float leftX = 14f * s;
        float rightX = sf.w - 14f * s;
        float availW = rightX - leftX;

        // timedatectl column header + divider
        float hdrY = 30f * s;
        Paint hdrP = AsciiDraw.pooledMonoPaint(0, (wide ? 7.6f : 7.2f) * s, pal.inkMuted, true, Paint.Align.LEFT);
        if (wide) {
            c.drawText("ZONE", leftX + 10f * s, hdrY, hdrP);
            c.drawText("LOCAL TIME", leftX + availW * 0.24f, hdrY, hdrP);
            c.drawText("PHASE", leftX + availW * 0.53f, hdrY, hdrP);
            c.drawText("OFFSET", leftX + availW * 0.72f, hdrY, hdrP);
            hdrP.setTextAlign(Paint.Align.RIGHT);
            c.drawText("DAY", rightX, hdrY, hdrP);
        } else {
            c.drawText("ZONE", leftX + 8f * s, hdrY, hdrP);
            c.drawText("TIME", leftX + availW * 0.40f, hdrY, hdrP);
            hdrP.setTextAlign(Paint.Align.RIGHT);
            c.drawText("OFFS", rightX, hdrY, hdrP);
        }

        float ruleY = 34f * s;
        c.drawLine(leftX, ruleY, rightX, ruleY, AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.75f * s)));

        float rowsTop = 38f * s;
        float rowsBot = sf.h - 11f * s;
        float rowH = (rowsBot - rowsTop) / 4f;

        Paint ptrP = AsciiDraw.pooledMonoPaint(0, (wide ? 9.6f : 8.8f) * s, pal.accent, true, Paint.Align.LEFT);
        Paint zoneP = AsciiDraw.pooledMonoPaint(1, (wide ? 9.6f : 8.8f) * s, pal.inkPrimary, true, Paint.Align.LEFT);
        Paint timeP = AsciiDraw.pooledMonoPaint(2, (wide ? 11.0f : 9.8f) * s, pal.inkPrimary, true, Paint.Align.LEFT);
        Paint metaP = AsciiDraw.pooledMonoPaint(3, (wide ? 8.6f : 7.8f) * s, pal.inkSecondary, false, Paint.Align.LEFT);

        int activeRow = frameIdx >= 0 ? (frameIdx % 4) : 0;
        boolean blinkOn = frameIdx < 0 || (frameIdx & 1) == 0;

        for (int i = 0; i < 4; i++) {
            float cy = rowsTop + rowH * (i + 0.68f);
            boolean isFocus = (i == activeRow);
            if (frameIdx >= 0 && isFocus) {
                float rTop = rowsTop + rowH * i + 1f * s;
                c.drawRoundRect(new RectF(leftX - 3f * s, rTop, rightX + 3f * s, rTop + rowH - 2f * s),
                        4f * s, 4f * s, AsciiDraw.fillPaint(pal.bgElevated));
            }

            String code = zones[i];
            TimeZone tz = TimeZone.getTimeZone(resolveTzId(code));
            tFmt.setTimeZone(tz);
            hFmt.setTimeZone(tz);
            dFmt.setTimeZone(tz);

            int hr = Integer.parseInt(hFmt.format(now));
            boolean isDay = (hr >= 6 && hr < 19);
            int offMinTotal = tz.getOffset(now.getTime()) / 60000;
            int relMin = (tz.getOffset(now.getTime()) - localOffset) / 60000;
            String sign = offMinTotal >= 0 ? "+" : "-";
            int absMin = Math.abs(offMinTotal);
            String isoOff = String.format(Locale.US, "%s%02d:%02d", sign, absMin / 60, absMin % 60);
            String relStr = relMin == 0 ? "0H" : ((relMin > 0 ? "+" : "") + Math.round(relMin / 60f) + "H");

            String shortLbl = code.equals("LOCAL") ? "LOC" : AsciiDraw.ellipsize(code, 5);
            String timeStr = tFmt.format(now);
            if (!blinkOn) timeStr = timeStr.replace(':', ' ');
            String dayStr = dFmt.format(now).toUpperCase(Locale.US);

            if (isFocus) {
                ptrP.setColor(pal.hasAccent ? pal.accent : pal.inkPrimary);
                c.drawText(">", leftX, cy, ptrP);
            }

            if (wide) {
                zoneP.setColor(isFocus && pal.hasAccent ? pal.accent : pal.inkPrimary);
                c.drawText(shortLbl, leftX + 10f * s, cy, zoneP);
                timeP.setColor(isFocus ? pal.inkPrimary : pal.inkSecondary);
                c.drawText(timeStr, leftX + availW * 0.24f, cy, timeP);

                metaP.setTextAlign(Paint.Align.LEFT);
                metaP.setColor(isDay ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.inkMuted);
                c.drawText(isDay ? (isFocus ? "*DAY*" : "[DAY]") : "[NGT]", leftX + availW * 0.53f, cy, metaP);

                metaP.setColor(pal.inkSecondary);
                c.drawText(isoOff, leftX + availW * 0.72f, cy, metaP);

                metaP.setTextAlign(Paint.Align.RIGHT);
                metaP.setColor(isFocus ? pal.inkPrimary : pal.inkMuted);
                c.drawText(dayStr, rightX, cy, metaP);
            } else {
                zoneP.setColor(isFocus && pal.hasAccent ? pal.accent : pal.inkPrimary);
                c.drawText(shortLbl, leftX + 8f * s, cy, zoneP);
                timeP.setColor(isFocus ? pal.inkPrimary : pal.inkSecondary);
                c.drawText(timeStr, leftX + availW * 0.40f, cy, timeP);

                metaP.setTextAlign(Paint.Align.RIGHT);
                metaP.setColor(isDay && pal.hasAccent ? pal.accent : pal.inkMuted);
                c.drawText((isDay ? "D " : "N ") + relStr, rightX, cy, metaP);
            }
        }

        return sf.bitmap;
    }
}
