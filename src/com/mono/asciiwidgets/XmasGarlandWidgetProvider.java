package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Holiday ASCII Fairy Garland ("NY // GARLAND") with 12-frame ViewFlipper.
 * Tap cycles 3 lighting sequences: CHASE, TWINKLE, PULSE. Zero bitmaps, pauses on SCREEN_OFF.
 */
public class XmasGarlandWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_STYLE = "com.mono.asciiwidgets.ACTION_XMAS_GARLAND";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] STYLE_NAMES = { "CHASE", "TWINKLE", "PULSE" };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 74; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int style = Prefs.getGarlandStyle(ctx);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, "GARLAND // " + STYLE_NAMES[style] + "  ↻");
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, style, pal, true);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], renderFrameSpannable(f, style, pal, false));
        }

        Intent ni = new Intent(ctx, XmasGarlandWidgetProvider.class);
        ni.setAction(ACTION_NEXT_STYLE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1953, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_STYLE.equals(intent.getAction())) {
            Prefs.setGarlandStyle(context, (Prefs.getGarlandStyle(context) + 1) % STYLE_NAMES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, XmasGarlandWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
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
        boolean clean = Prefs.isCleanArt(ctx);
        int style = Prefs.getGarlandStyle(ctx);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText("GARLAND // " + STYLE_NAMES[style], sf.w * 0.5f, 16f * s, tagP);
        }

        String[] rows = buildLines(2, style, false);
        float topY = clean ? 12f * s : 24f * s;
        float fs = Math.max(6.4f * s, Math.min((sf.w - 18f * s) / (30 * 0.62f), (sf.h - topY - 8f * s) / (rows.length * 1.15f)));
        float cw = fs * 0.62f;
        float startX = (sf.w - 30 * cw) * 0.5f;
        AsciiDraw.drawAsciiBlock(c, rows, startX, topY + fs * 0.9f, fs, fs * 1.15f, cw,
                pal.hasAccent ? pal.accent : pal.inkPrimary, true);
        return sf.bitmap;
    }

    private static String[] buildLines(int f, int style, boolean isIdle) {
        int cols = 30;
        char[] wire = new char[cols];
        char[] cords = new char[cols];
        char[] bulbs = new char[cols];
        char[] glow = new char[cols];
        for (int i = 0; i < cols; i++) {
            wire[i] = (i % 5 == 2) ? 'v' : ((i % 2 == 0) ? '-' : '_');
            cords[i] = ' ';
            bulbs[i] = ' ';
            glow[i] = ' ';
        }

        int[] bulbCols = { 2, 7, 12, 17, 22, 27 };
        for (int b = 0; b < bulbCols.length; b++) {
            int cx = bulbCols[b];
            cords[cx] = '|';
            boolean lit;
            if (isIdle) {
                lit = (b % 2 == 0);
            } else if (style == 0) {
                lit = ((f + b) % 3 == 0);
            } else if (style == 1) {
                lit = (((b * 7 + f * 5) % 4) <= 1);
            } else {
                lit = (f % 4 < 2);
            }

            if (cx - 1 >= 0) bulbs[cx - 1] = '(';
            bulbs[cx] = lit ? '*' : 'o';
            if (cx + 1 < cols) bulbs[cx + 1] = ')';

            if (!isIdle && lit) {
                glow[cx] = ((f + b) % 2 == 0) ? '+' : '.';
                if (cx - 1 >= 0 && (f + b) % 3 == 0) glow[cx - 1] = '.';
                if (cx + 1 < cols && (f + b) % 3 == 1) glow[cx + 1] = '.';
            }
        }

        String snowRibbon = isIdle
                ? "   --*-- HAPPY NEW YEAR --*-- "
                : ((f % 4 < 2) ? " * .  --* HAPPY NEW YEAR *-- ." : " . *  -*  HAPPY NEW YEAR  *- *");

        return new String[] {
            new String(wire),
            new String(cords),
            new String(bulbs),
            new String(glow),
            snowRibbon
        };
    }

    private static CharSequence renderFrameSpannable(int f, int style, ThemePalette pal, boolean isIdle) {
        String[] rows = buildLines(f, style, isIdle);
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int warm = pal.inkPrimary;
        int dim = pal.inkMuted;
        int sec = pal.inkSecondary;

        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < rows.length; r++) {
            String line = rows[r];
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(c);
                int col = dim;
                if (ch == '*') {
                    col = ((c + f) % 2 == 0) ? acc : warm;
                } else if (ch == 'o') {
                    col = sec;
                } else if (ch == '+' || ch == '.') {
                    col = acc;
                } else if (ch == '(' || ch == ')' || ch == 'v') {
                    col = sec;
                } else if (r == 4) {
                    col = (ch >= 'A' && ch <= 'Z') ? warm : acc;
                }
                int st = sb.length();
                sb.append(ch);
                sb.setSpan(new ForegroundColorSpan(col), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (r < rows.length - 1) sb.append('\n');
        }
        return sb;
    }
}
