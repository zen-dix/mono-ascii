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
 * Classic falling CMatrix digital rain widget rendered via zero-bitmap 12-frame
 * TextView ViewFlipper. Cycles palettes (GREEN / MONO / CYAN) on tap, honors Clean Mode,
 * and auto-pauses when screen is off or locked.
 */
public class CmatrixWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_CMATRIX_MODE";

    private static final int COLS = 24;
    private static final int ROWS = 12;
    private static final String GLYPHS = "0123456789ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂ#$%*+=:";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] MODE_TITLES = {
        "CMATRIX // GREEN  ↻",
        "CMATRIX // MONO  ↻",
        "CMATRIX // CYAN  ↻"
    };

    // Deterministic column start row, trail length, and speed (1 or 2 divide 12 cleanly -> seamless loop)
    private static final int[] COL_START = {
        0, 5, 2, 9, 4, 11, 1, 7, 3, 10, 6, 0,
        8, 2, 11, 5, 1, 9, 4, 6, 10, 3, 7, 2
    };
    private static final int[] COL_LEN = {
        7, 5, 8, 6, 7, 4, 9, 6, 5, 8, 6, 7,
        5, 9, 6, 7, 4, 8, 6, 5, 7, 8, 5, 6
    };
    private static final int[] COL_SPEED = {
        1, 2, 1, 1, 2, 1, 1, 2, 1, 1, 2, 1,
        2, 1, 1, 2, 1, 1, 2, 1, 1, 2, 1, 1
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getCmatrixMode(ctx) % MODE_TITLES.length;

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, MODE_TITLES[mode]);
            rv.setTextColor(R.id.anim_tag, pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, mode, pal, chars, cols);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            CharSequence cs = (f == 0) ? idleText : renderFrameSpannable(f, mode, pal, chars, cols);
            rv.setTextViewText(FRAME_IDS[f], cs);
        }

        Intent ni = new Intent(ctx, CmatrixWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1801, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setCmatrixMode(context, (Prefs.getCmatrixMode(context) + 1) % MODE_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, CmatrixWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Studio preview card renderer. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getCmatrixMode(ctx) % MODE_TITLES.length;
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        computeFrame(3, mode, pal, chars, cols);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(MODE_TITLES[mode], sf.w * 0.5f, 17f * s, tagP);
        }

        float bodyTop = clean ? 8f * s : 23f * s;
        float bodyH = Math.max(40f * s, sf.h - bodyTop - 8f * s);
        float fontSize = Math.max(5.2f * s, Math.min((sf.w - 16f * s) / (COLS * 0.62f), bodyH / (ROWS * 1.06f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.06f;
        float startX = (sf.w - COLS * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - ROWS * lineH) * 0.5f + lineH * 0.72f;

        Paint cellP = AsciiDraw.pooledMonoPaint(0, fontSize, pal.inkPrimary, true, Paint.Align.CENTER);
        for (int r = 0; r < ROWS; r++) {
            float y = startY + r * lineH;
            int off = r * COLS;
            for (int col = 0; col < COLS; col++) {
                char ch = chars[off + col];
                if (ch == ' ') continue;
                cellP.setColor(cols[off + col]);
                c.drawText(chars, off + col, 1, startX + (col + 0.5f) * cellW, y, cellP);
            }
        }
        return sf.bitmap;
    }

    private static CharSequence renderFrameSpannable(int frameIdx, int mode, ThemePalette pal,
                                                     char[] chars, int[] cols) {
        computeFrame(frameIdx, mode, pal, chars, cols);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) sb.append('\n');
            int rowStart = sb.length();
            int off = r * COLS;
            sb.append(new String(chars, off, COLS));
            int runStart = 0;
            int runColor = cols[off];
            for (int c = 1; c < COLS; c++) {
                if (cols[off + c] != runColor) {
                    if (hasVisible(chars, off + runStart, c - runStart)) {
                        sb.setSpan(new ForegroundColorSpan(runColor),
                                rowStart + runStart, rowStart + c, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    runStart = c;
                    runColor = cols[off + c];
                }
            }
            if (hasVisible(chars, off + runStart, COLS - runStart)) {
                sb.setSpan(new ForegroundColorSpan(runColor),
                        rowStart + runStart, rowStart + COLS, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return sb;
    }

    private static boolean hasVisible(char[] arr, int off, int len) {
        for (int i = 0; i < len; i++) {
            if (arr[off + i] != ' ') return true;
        }
        return false;
    }

    private static void computeFrame(int frameIdx, int mode, ThemePalette pal,
                                     char[] outChars, int[] outColors) {
        int headColor;
        int brightColor;
        int midColor;
        int tailColor;

        if (mode == 1) { // MONO
            headColor = pal.inkPrimary;
            brightColor = pal.hasAccent ? pal.accent : pal.inkSecondary;
            midColor = pal.hasAccent ? pal.accentSoft : pal.inkMuted;
            tailColor = pal.levelColors[1];
        } else if (mode == 2) { // CYAN
            headColor = pal.isLight ? 0xFF083344 : 0xFFECFEFF;
            brightColor = pal.isLight ? 0xFF0E7490 : 0xFF22D3EE;
            midColor = pal.isLight ? 0xFF0891B2 : 0xFF0891B2;
            tailColor = pal.isLight ? 0xFFA5F3FC : 0xFF164E63;
        } else { // GREEN (Classic CMatrix)
            headColor = pal.isLight ? 0xFF052E16 : 0xFFFAFAFA;
            brightColor = pal.isLight ? 0xFF15803D : 0xFF4ADE80;
            midColor = pal.isLight ? 0xFF22C55E : 0xFF16A34A;
            tailColor = pal.isLight ? 0xFFBBF7D0 : 0xFF14532D;
        }

        int gLen = GLYPHS.length();
        for (int c = 0; c < COLS; c++) {
            int head = (COL_START[c] + frameIdx * COL_SPEED[c]) % ROWS;
            int len = COL_LEN[c];
            for (int r = 0; r < ROWS; r++) {
                int idx = r * COLS + c;
                int dist = (head - r + ROWS) % ROWS;
                if (dist >= len) {
                    outChars[idx] = ' ';
                    outColors[idx] = tailColor;
                } else {
                    // Mutate glyphs gently near the head & deterministically elsewhere
                    int seed = c * 31 + r * 17 + (dist == 0 ? frameIdx * 7 : (frameIdx / 2) * 3);
                    outChars[idx] = GLYPHS.charAt(Math.abs(seed) % gLen);
                    if (dist == 0) {
                        outColors[idx] = headColor;
                    } else if (dist <= 2) {
                        outColors[idx] = brightColor;
                    } else if (dist <= len - 2) {
                        outColors[idx] = midColor;
                    } else {
                        outColors[idx] = tailColor;
                    }
                }
            }
        }
    }
}
