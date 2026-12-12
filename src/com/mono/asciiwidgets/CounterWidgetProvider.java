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
import java.util.Locale;

public class CounterWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_INC = "com.mono.asciiwidgets.ACTION_CNT_INC";
    public static final String ACTION_DEC = "com.mono.asciiwidgets.ACTION_CNT_DEC";
    public static final String ACTION_RESET = "com.mono.asciiwidgets.ACTION_CNT_RESET";

    @Override protected int getDefaultWidthDp() { return 155; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_counter; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        rv.setOnClickPendingIntent(R.id.cnt_btn_dec, actPi(ctx, ACTION_DEC, 301));
        rv.setOnClickPendingIntent(R.id.cnt_btn_reset, actPi(ctx, ACTION_RESET, 302));
        rv.setOnClickPendingIntent(R.id.cnt_btn_inc, actPi(ctx, ACTION_INC, 303));
    }

    private static PendingIntent actPi(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, CounterWidgetProvider.class);
        i.setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (act == null) return;
        boolean changed = false;
        int val = Prefs.getCounterValue(context);
        if (ACTION_INC.equals(act)) {
            Prefs.setCounterValue(context, val + 1);
            changed = true;
        } else if (ACTION_DEC.equals(act)) {
            Prefs.setCounterValue(context, val - 1);
            changed = true;
        } else if (ACTION_RESET.equals(act)) {
            Prefs.setCounterValue(context, 0);
            changed = true;
        }
        if (changed) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, CounterWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false);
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
        float padX = 14f * s;

        String label = AsciiDraw.ellipsize(Prefs.getCounterLabel(ctx), 10);
        int val = Prefs.getCounterValue(ctx);
        String rightTag = (frameIdx >= 0 && (frameIdx & 1) == 0 ? "* " : "") + "±1";
        AsciiDraw.drawTuiFrame(sf, "CNT // " + label, rightTag);

        float bodyTop = 26f * s;
        float btnTop = sf.h - 33f * s;
        float bodyH = Math.max(36f * s, btnTop - bodyTop);

        String numStr = String.format(Locale.US, "%04d", val);
        int accentCol = (frameIdx >= 0 && frameIdx == 2) ? pal.inkPrimary : pal.accent;
        AsciiDraw.drawBlockTime(c, numStr, sf.w * 0.5f, bodyTop + bodyH * 0.36f,
                sf.w - padX * 2.2f, bodyH * 0.46f,
                pal.inkPrimary, accentCol, pal.levelColors[0]);

        float modFrac = (val % 10) / 10f;
        if (val > 0 && val % 10 == 0) modFrac = 1f;
        float barY = bodyTop + bodyH * 0.74f;
        float barW = sf.w - padX * 2f;
        float pulseFrac = frameIdx >= 0 ? Math.min(1f, modFrac + (frameIdx == 1 ? 0.08f : 0f)) : modFrac;
        AsciiDraw.drawSegmentedBar(c, padX, barY, barW, 4.8f * s, pulseFrac, 10, pal);
        if (frameIdx >= 0) {
            float scanSegW = barW / 10f;
            float scanX = padX + (((frameIdx * 3) % 10)) * scanSegW;
            c.drawRoundRect(new RectF(scanX, barY, scanX + scanSegW - 1.5f * s, barY + 4.8f * s),
                    1.2f * s, 1.2f * s, AsciiDraw.fillPaint(pal.inkPrimary));
        }

        // Sharp TUI controls matching widget_counter.xml weights (1.0, 0.7, 1.3)
        float btnBot = sf.h - 11f * s;
        float innerW = sf.w - 22f * s;
        float w1 = innerW * (1.0f / 3.0f);
        float w2 = innerW * (0.7f / 3.0f);
        float w3 = innerW * (1.3f / 3.0f);
        float x1 = 11f * s;
        float x2 = x1 + w1;
        float x3 = x2 + w2;

        drawPill(c, x1 + 1.5f * s, btnTop, x1 + w1 - 1.5f * s, btnBot, "-", false, s, pal);
        drawPill(c, x2 + 1.5f * s, btnTop, x2 + w2 - 1.5f * s, btnBot, "0", false, s, pal);
        drawPill(c, x3 + 1.5f * s, btnTop, x3 + w3 - 1.5f * s, btnBot,
                frameIdx >= 0 && (frameIdx & 1) == 0 ? "[+1]" : "+1", true, s, pal);

        return sf.bitmap;
    }

    private static void drawPill(Canvas c, float l, float t, float r, float b,
                                 String txt, boolean filled, float s, ThemePalette pal) {
        Paint bg = AsciiDraw.fillPaint(filled ? pal.accent : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bg);

        Paint bd = AsciiDraw.strokePaint(filled ? pal.accent : pal.border, Math.max(1f, 0.8f * s));
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bd);

        Paint tp = AsciiDraw.pooledMonoPaint(0, 9.0f * s, filled ? pal.accentTextOn : pal.inkPrimary, true, Paint.Align.CENTER);
        c.drawText(txt, (l + r) * 0.5f, (t + b) * 0.5f + 3.0f * s, tp);
    }
}
