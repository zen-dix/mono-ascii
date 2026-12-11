package com.mono.asciiwidgets;

import android.app.AlarmManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class ClockWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_24H = "com.mono.asciiwidgets.ACTION_CLOCK_24H";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 126; }
    @Override protected int getLayoutId() { return R.layout.widget_clock; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        android.content.Intent ti = new android.content.Intent(ctx, ClockWidgetProvider.class);
        ti.setAction(ACTION_TOGGLE_24H);
        rv.setOnClickPendingIntent(R.id.widget_root, android.app.PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 3, ti,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE));

        ThemePalette pal = ThemePalette.resolve(ctx);
        rv.setTextColor(R.id.clock_time, pal.inkPrimary);
        rv.setTextColor(R.id.clock_date, pal.hasAccent ? pal.accent : pal.inkSecondary);

        boolean use24 = Prefs.isClock24h(ctx);
        String fmt = use24 ? "HH:mm" : "hh:mm";
        rv.setCharSequence(R.id.clock_time, "setFormat24Hour", fmt);
        rv.setCharSequence(R.id.clock_time, "setFormat12Hour", fmt);

        float timeSize = (dpW < 200 || dpH < 90) ? 26f : 40f;
        rv.setTextViewTextSize(R.id.clock_time, TypedValue.COMPLEX_UNIT_SP, timeSize);
        rv.setViewVisibility(R.id.clock_date, dpH < 85 ? android.view.View.GONE : android.view.View.VISIBLE);
        float d = ctx.getResources().getDisplayMetrics().density;
        rv.setViewPadding(R.id.clock_live_overlay, Math.round(18 * d), Math.round((dpH < 85 ? 24 : 30) * d),
                Math.round(18 * d), Math.round(10 * d));
    }

    @Override
    public void onReceive(Context context, android.content.Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_24H.equals(intent.getAction())) {
            Prefs.setClock24h(context, !Prefs.isClock24h(context));
            android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, ClockWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, false);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean drawPreviewClockText) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        Calendar now = Calendar.getInstance();
        String tz2Id = Prefs.getClockTz2(ctx);
        SimpleDateFormat tzFmt = new SimpleDateFormat("HH:mm", Locale.US);
        tzFmt.setTimeZone(TimeZone.getTimeZone(tz2Id));
        String tz2Label = tz2Id.contains("/") ? tz2Id.substring(tz2Id.indexOf('/') + 1).toUpperCase(Locale.US) : tz2Id;
        if (tz2Label.length() > 4) tz2Label = tz2Label.substring(0, 4);

        String rightTag = tz2Label + " " + tzFmt.format(now.getTime()) + "  ↻";
        AsciiDraw.drawHeader(sf, "CHRONOS // W" + now.get(Calendar.WEEK_OF_YEAR), rightTag);

        if (drawPreviewClockText) {
            Paint tp = AsciiDraw.monoPaint((dpW < 200 ? 26f : 38f) * s, pal.inkPrimary, true);
            String tStr = new SimpleDateFormat(Prefs.isClock24h(ctx) ? "HH:mm" : "hh:mm", Locale.US).format(now.getTime());
            c.drawText(tStr, padX, 72f * s, tp);

            Paint dp = AsciiDraw.monoPaint(9.5f * s, pal.inkSecondary, false);
            String dStr = new SimpleDateFormat("EEE · dd MMM yyyy", Locale.US).format(now.getTime()).toUpperCase(Locale.US);
            c.drawText(dStr, padX, 86f * s, dp);
        }

        // Compute Day & Year progress
        int minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        float dayFrac = minuteOfDay / 1440f;
        int dayOfYear = now.get(Calendar.DAY_OF_YEAR);
        int daysInYear = now.getActualMaximum(Calendar.DAY_OF_YEAR);
        float yearFrac = dayOfYear / (float) daysInYear;

        // Next Alarm
        String alarmStr = "NONE";
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null && am.getNextAlarmClock() != null) {
                long trig = am.getNextAlarmClock().getTriggerTime();
                alarmStr = new SimpleDateFormat("EEE HH:mm", Locale.US).format(new Date(trig)).toUpperCase(Locale.US);
            }
        } catch (Throwable ignored) {}

        if (dpW >= 215 && dpH >= 96) {
            // Right-side telemetry panel
            float colX = Math.max(152f * s, sf.w * 0.50f);
            float colW = sf.w - padX - colX;
            Paint lbl = AsciiDraw.monoPaint(8.2f * s, pal.inkSecondary, false);
            Paint val = AsciiDraw.monoPaint(8.2f * s, pal.inkPrimary, true);
            val.setTextAlign(Paint.Align.RIGHT);

            float y1 = 44f * s;
            c.drawText("DAY", colX, y1, lbl);
            c.drawText(Math.round(dayFrac * 100f) + "%", sf.w - padX, y1, val);
            AsciiDraw.drawSegmentedBar(c, colX, y1 + 4f * s, colW, 5.5f * s, dayFrac, 14, pal);

            float y2 = 68f * s;
            c.drawText("YEAR", colX, y2, lbl);
            c.drawText(Math.round(yearFrac * 100f) + "%", sf.w - padX, y2, val);
            AsciiDraw.drawSegmentedBar(c, colX, y2 + 4f * s, colW, 5.5f * s, yearFrac, 14, pal);

            float y3 = sf.h - 14f * s;
            c.drawText("ALM", colX, y3, lbl);
            c.drawText(alarmStr, sf.w - padX, y3, val);
        } else if (dpH >= 95) {
            // 2x2 bottom telemetry bar
            Paint bp = AsciiDraw.monoPaint(8f * s, pal.inkSecondary, false);
            String bar = "DAY " + AsciiDraw.makeAsciiBar(dayFrac, 8, pal) + " " + Math.round(dayFrac * 100f) + "%";
            c.drawText(bar, padX, sf.h - 14f * s, bp);
        }

        return sf.bitmap;
    }
}
