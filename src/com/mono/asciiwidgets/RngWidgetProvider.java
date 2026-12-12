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
import java.security.SecureRandom;
import java.util.Locale;

public class RngWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_D20 = "com.mono.asciiwidgets.ACTION_RNG_D20";
    public static final String ACTION_COIN = "com.mono.asciiwidgets.ACTION_RNG_COIN";
    public static final String ACTION_HEX = "com.mono.asciiwidgets.ACTION_RNG_HEX";
    private static final SecureRandom RNG = new SecureRandom();

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_rng; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        rv.setOnClickPendingIntent(R.id.rng_btn_d20, pi(ctx, ACTION_D20, 901));
        rv.setOnClickPendingIntent(R.id.rng_btn_coin, pi(ctx, ACTION_COIN, 902));
        rv.setOnClickPendingIntent(R.id.rng_btn_hex, pi(ctx, ACTION_HEX, 903));
    }

    private static PendingIntent pi(Context ctx, String act, int code) {
        Intent i = new Intent(ctx, RngWidgetProvider.class);
        i.setAction(act);
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (act == null) return;
        boolean upd = false;
        if (ACTION_D20.equals(act)) {
            Prefs.setRngResult(context, "D20", String.format(Locale.US, "%02d", RNG.nextInt(20) + 1));
            upd = true;
        } else if (ACTION_COIN.equals(act)) {
            Prefs.setRngResult(context, "COIN", RNG.nextBoolean() ? "HEADS" : "TAILS");
            upd = true;
        } else if (ACTION_HEX.equals(act)) {
            Prefs.setRngResult(context, "HEX32", String.format(Locale.US, "%08X", RNG.nextInt()));
            upd = true;
        }
        if (upd) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, RngWidgetProvider.class));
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

        String mode = Prefs.getRngModeLabel(ctx);
        String out = Prefs.getRngOutput(ctx);
        String[] noiseTags = { "0x9F", "0x3A", "0xE7", "0x5C" };
        String rightTag = frameIdx >= 0 ? ("ENT//" + noiseTags[frameIdx & 3]) : "ENTROPY";
        AsciiDraw.drawTuiFrame(sf, "RNG // " + mode, rightTag);

        float bodyTop = 26f * s;
        float btnTop = sf.h - 33f * s;
        float bodyH = Math.max(34f * s, btnTop - bodyTop);

        String dispOut = out;
        if (frameIdx >= 0) {
            dispOut = (frameIdx & 1) == 0 ? ("[ " + out + " ]") : ("< " + out + " >");
        }
        float baseSize = out.length() > 5 ? 16f : (out.length() > 3 ? 21f : 31f);
        float fontSize = Math.min(baseSize, bodyH / s * 0.48f) * s;
        Paint op = AsciiDraw.monoPaint(fontSize,
                (frameIdx == 0 && pal.hasAccent) ? pal.accent : pal.inkPrimary, true);
        op.setTextAlign(Paint.Align.CENTER);
        c.drawText(dispOut, sf.w * 0.5f, bodyTop + bodyH * 0.54f, op);

        String[] subSpin = { "[|] TAP TO ROLL", "[/] TAP TO ROLL", "[-] TAP TO ROLL", "[\\] TAP TO ROLL" };
        Paint sub = AsciiDraw.monoPaint(7.4f * s, pal.inkMuted, false);
        sub.setTextAlign(Paint.Align.CENTER);
        c.drawText(frameIdx >= 0 ? subSpin[frameIdx & 3] : "TAP BELOW TO ROLL",
                sf.w * 0.5f, bodyTop + bodyH * 0.84f, sub);

        float btnBot = sf.h - 10f * s;
        float bw = (sf.w - 22f * s) / 3f;
        float x1 = 11f * s;
        drawBtn(c, x1 + 1.5f * s, btnTop, x1 + bw - 1.5f * s, btnBot, "D20", "D20".equals(mode), s, pal);
        drawBtn(c, x1 + bw + 1.5f * s, btnTop, x1 + bw * 2f - 1.5f * s, btnBot, "COIN", "COIN".equals(mode), s, pal);
        drawBtn(c, x1 + bw * 2f + 1.5f * s, btnTop, x1 + bw * 3f - 1.5f * s, btnBot, "HEX", "HEX32".equals(mode), s, pal);

        return sf.bitmap;
    }

    private static void drawBtn(Canvas c, float l, float t, float r, float b,
                                String lbl, boolean active, float s, ThemePalette pal) {
        Paint bg = AsciiDraw.fillPaint(active ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bg);
        Paint bd = AsciiDraw.strokePaint(active ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.border, Math.max(1f, 0.8f * s));
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bd);
        Paint tp = AsciiDraw.pooledMonoPaint(0, 8.2f * s, active ? pal.accentTextOn : pal.inkPrimary, true, Paint.Align.CENTER);
        c.drawText(lbl, (l + r) * 0.5f, (t + b) * 0.5f + 2.8f * s, tp);
    }
}
