package com.mono.asciiwidgets;

import android.app.AlarmManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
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

        float timeSize = (dpW < 200 || dpH < 90) ? 23f : 31f;
        rv.setTextViewTextSize(R.id.clock_time, TypedValue.COMPLEX_UNIT_SP, timeSize);
        rv.setViewVisibility(R.id.clock_date, dpH < 85 ? android.view.View.GONE : android.view.View.VISIBLE);
        float d = ctx.getResources().getDisplayMetrics().density;
        rv.setViewPadding(R.id.clock_live_overlay, Math.round(20 * d), Math.round((dpH < 85 ? 24 : 30) * d),
                Math.round(20 * d), Math.round(14 * d));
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
        return render(ctx, dpW, dpH, false, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, false, frameIdx);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean drawPreviewClockText) {
        return render(ctx, dpW, dpH, drawPreviewClockText, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean drawPreviewClockText, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        Calendar now = Calendar.getInstance();
        String tz2Id = Prefs.getClockTz2(ctx);
        SimpleDateFormat tzFmt = new SimpleDateFormat("HH:mm", Locale.US);
        tzFmt.setTimeZone(TimeZone.getTimeZone(tz2Id));
        String tz2Label = tz2Id.contains("/") ? tz2Id.substring(tz2Id.indexOf('/') + 1).toUpperCase(Locale.US) : tz2Id;
        if (tz2Label.length() > 4) tz2Label = tz2Label.substring(0, 4);

        boolean use24 = Prefs.isClock24h(ctx);
        boolean blinkOn = frameIdx < 0 || (frameIdx & 1) == 0;
        String tzFormatted = tzFmt.format(now.getTime());
        if (!blinkOn) tzFormatted = tzFormatted.replace(':', ' ');
        String[] liveTags = { ">..", ".>.", "..>", ":::", "<..", ".<." };
        String animMark = frameIdx >= 0 ? (" " + liveTags[frameIdx % 6]) : "";
        String rightTag = tz2Label + " " + tzFormatted + " · " + (use24 ? "24H" : "12H");
        AsciiDraw.drawTuiFrame(sf, "TTY-CLOCK // W" + now.get(Calendar.WEEK_OF_YEAR) + animMark, rightTag);

        boolean wide = (dpW >= 215 && dpH >= 96);
        float leftBoxL = 13f * s;
        float leftBoxT = 24f * s;
        float leftBoxR = wide ? Math.max(146f * s, sf.w * 0.49f) : (sf.w - 13f * s);
        float leftBoxB = wide ? (sf.h - 13f * s) : (dpH >= 95 ? sf.h - 26f * s : sf.h - 13f * s);

        // Clean outlined tty-clock surface pane (no opaque grey block obscuring live TextClock)
        float boxCr = 6f * s;
        c.drawRoundRect(new RectF(leftBoxL, leftBoxT, leftBoxR, leftBoxB), boxCr, boxCr,
                AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.85f * s)));
        if (frameIdx >= 0) {
            float span = (leftBoxR - leftBoxL) - 16f * s;
            float segW = span / 6f;
            float sx = leftBoxL + 8f * s + segW * (frameIdx % 6);
            float segCr = 1f * s;
            c.drawRoundRect(new RectF(sx, leftBoxB - 2.6f * s, sx + segW, leftBoxB - 1.0f * s),
                    segCr, segCr, AsciiDraw.fillPaint(pal.hasAccent ? pal.accent : pal.inkSecondary));
        }

        if (drawPreviewClockText) {
            String tStr = new SimpleDateFormat(use24 ? "HH:mm" : "hh:mm", Locale.US).format(now.getTime());
            float clockCenterX = (leftBoxL + leftBoxR) * 0.5f;
            float clockAreaH = Math.max(24f * s, (leftBoxB - leftBoxT) * 0.52f);
            float clockCenterY = leftBoxT + (leftBoxB - leftBoxT) * 0.40f;
            AsciiDraw.drawBlockTime(c, tStr, clockCenterX, clockCenterY,
                    (leftBoxR - leftBoxL) - 18f * s, clockAreaH,
                    pal.inkPrimary, pal.hasAccent ? pal.accent : pal.inkSecondary, pal.levelColors[0]);

            Paint dp = AsciiDraw.pooledMonoPaint(1, 8.2f * s, pal.hasAccent ? pal.accent : pal.inkSecondary, true, Paint.Align.CENTER);
            dp.setLetterSpacing(0.04f);
            String dStr = "> " + new SimpleDateFormat("EEE dd MMM yyyy", Locale.US).format(now.getTime()).toUpperCase(Locale.US);
            c.drawText(dStr, clockCenterX, leftBoxB - 8.5f * s, dp);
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

        if (wide) {
            float colX = leftBoxR + 10f * s;
            float rightEdge = sf.w - 13f * s;
            float colW = rightEdge - colX;

            Paint lbl = AsciiDraw.pooledMonoPaint(0, 7.8f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            Paint val = AsciiDraw.pooledMonoPaint(1, 7.8f * s, pal.inkPrimary, true, Paint.Align.RIGHT);

            float y1 = 35f * s;
            c.drawText("DAY", colX, y1, lbl);
            c.drawText(Math.round(dayFrac * 100f) + "%", rightEdge, y1, val);
            float pulseDay = frameIdx >= 0 ? Math.min(1f, dayFrac + ((frameIdx % 6 <= 1) ? 0.05f : 0f)) : dayFrac;
            AsciiDraw.drawSegmentedBar(c, colX, y1 + 4f * s, colW, 5.0f * s, pulseDay, 14, pal);

            float y2 = 60f * s;
            c.drawText("YEAR", colX, y2, lbl);
            c.drawText(Math.round(yearFrac * 100f) + "%", rightEdge, y2, val);
            float pulseYear = frameIdx >= 0 ? Math.min(1f, yearFrac + ((frameIdx % 6 == 3 || frameIdx % 6 == 4) ? 0.05f : 0f)) : yearFrac;
            AsciiDraw.drawSegmentedBar(c, colX, y2 + 4f * s, colW, 5.0f * s, pulseYear, 14, pal);

            c.drawLine(colX, 82f * s, rightEdge, 82f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.7f * s)));

            float y3 = 96f * s;
            c.drawText("TZ2", colX, y3, lbl);
            c.drawText(tz2Label + " " + tzFormatted, rightEdge, y3, val);

            float y4 = sf.h - 14f * s;
            c.drawText("ALM", colX, y4, lbl);
            val.setColor(pal.hasAccent && !"NONE".equals(alarmStr) ? pal.accent : pal.inkPrimary);
            c.drawText((frameIdx >= 0 && !"NONE".equals(alarmStr) && !blinkOn ? "* " : "") + alarmStr, rightEdge, y4, val);
        } else if (dpH >= 95) {
            Paint bp = AsciiDraw.pooledMonoPaint(2, 7.5f * s,
                    (frameIdx >= 0 && (frameIdx & 1) == 0 && pal.hasAccent) ? pal.accent : pal.inkSecondary, true, Paint.Align.LEFT);
            String cur = frameIdx >= 0 ? (" " + liveTags[frameIdx % 6]) : "";
            String bar = "DAY " + AsciiDraw.makeAsciiBar(dayFrac, 8, pal) + " " + Math.round(dayFrac * 100f) + "%" + cur;
            c.drawText(bar, 14f * s, sf.h - 12.5f * s, bp);
        }

        return sf.bitmap;
    }
}
