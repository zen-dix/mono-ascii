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
        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                ctx, appWidgetId * 10 + 1, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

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
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        String label = AsciiDraw.ellipsize(Prefs.getCounterLabel(ctx), 10);
        int val = Prefs.getCounterValue(ctx);
        AsciiDraw.drawHeader(sf, "CNT // " + label, "±1");

        float bodyTop = 34f * s;
        float btnTop = sf.h - 34f * s;
        float bodyH = Math.max(34f * s, btnTop - bodyTop);

        float numSize = Math.min(dpW < 200 ? 32f : 40f, bodyH / s * 0.52f) * s;
        Paint numP = AsciiDraw.monoPaint(numSize, pal.inkPrimary, true);
        numP.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.format(Locale.US, "%04d", val), sf.w * 0.5f, bodyTop + bodyH * 0.54f, numP);

        float modFrac = (val % 10) / 10f;
        if (val > 0 && val % 10 == 0) modFrac = 1f;
        AsciiDraw.drawSegmentedBar(c, padX, bodyTop + bodyH * 0.72f, sf.w - padX * 2f, 5.5f * s, modFrac, 10, pal);

        // Control pills matching widget_counter.xml weights (1.0, 0.7, 1.3)
        float btnBot = sf.h - 8f * s;
        float innerW = sf.w - 20f * s;
        float w1 = innerW * (1.0f / 3.0f);
        float w2 = innerW * (0.7f / 3.0f);
        float w3 = innerW * (1.3f / 3.0f);
        float x1 = 10f * s;
        float x2 = x1 + w1;
        float x3 = x2 + w2;

        drawPill(c, x1 + 2f * s, btnTop, x1 + w1 - 2f * s, btnBot, "−", false, s, pal);
        drawPill(c, x2 + 2f * s, btnTop, x2 + w2 - 2f * s, btnBot, "0", false, s, pal);
        drawPill(c, x3 + 2f * s, btnTop, x3 + w3 - 2f * s, btnBot, "+1", true, s, pal);

        return sf.bitmap;
    }

    private static void drawPill(Canvas c, float l, float t, float r, float b,
                                 String txt, boolean filled, float s, ThemePalette pal) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(filled ? pal.inkPrimary : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 8f * s, 8f * s, bg);

        Paint tp = AsciiDraw.monoPaint(9.5f * s, filled ? pal.bg : pal.inkPrimary, true);
        tp.setTextAlign(Paint.Align.CENTER);
        c.drawText(txt, (l + r) * 0.5f, (t + b) * 0.5f + 3.5f * s, tp);
    }
}
