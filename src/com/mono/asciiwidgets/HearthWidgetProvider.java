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
 * Cozy Hearth // Ambient Scenes widget (12 seamless zero-bitmap frames).
 * Tap swaps: FIREPLACE (crackling campfire) -> RAIN WINDOW -> WARP STARS.
 */
public class HearthWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_SCENE = "com.mono.asciiwidgets.ACTION_HEARTH_SCENE";

    private static final int COLS = 24;
    private static final int ROWS = 12;

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] SCENE_TITLES = {
        "HEARTH // FIRE  ↻",
        "AMBIENT // RAIN  ↻",
        "SPACE // WARP  ↻"
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int scene = Prefs.getHearthScene(ctx) % SCENE_TITLES.length;

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, SCENE_TITLES[scene]);
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, scene, pal, chars, cols);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            CharSequence cs = (f == 0) ? idleText : renderFrameSpannable(f, scene, pal, chars, cols);
            rv.setTextViewText(FRAME_IDS[f], cs);
        }

        Intent ni = new Intent(ctx, HearthWidgetProvider.class);
        ni.setAction(ACTION_NEXT_SCENE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1911, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_SCENE.equals(intent.getAction())) {
            Prefs.setHearthScene(context, (Prefs.getHearthScene(context) + 1) % SCENE_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, HearthWidgetProvider.class));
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
        int scene = Prefs.getHearthScene(ctx) % SCENE_TITLES.length;
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        computeFrame(2, scene, pal, chars, cols);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(SCENE_TITLES[scene], sf.w * 0.5f, 17f * s, tagP);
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

    private static CharSequence renderFrameSpannable(int frameIdx, int scene, ThemePalette pal,
                                                     char[] chars, int[] cols) {
        computeFrame(frameIdx, scene, pal, chars, cols);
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

    private static void computeFrame(int frameIdx, int scene, ThemePalette pal,
                                     char[] outChars, int[] outColors) {
        double phase = (2.0 * Math.PI * frameIdx) / FRAME_IDS.length;
        if (scene == 1) {
            // Cozy cyber rain window
            int dropBright = pal.hasAccent ? pal.accent : (pal.isLight ? 0xFF0284C7 : 0xFF38BDF8);
            int dropMid = pal.isLight ? 0xFF64748B : 0xFF94A3B8;
            int splashCol = pal.inkPrimary;
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int idx = r * COLS + c;
                    if (r == ROWS - 1) {
                        int wave = (c + frameIdx) % 5;
                        outChars[idx] = (wave == 0) ? 'o' : (wave == 2 ? '~' : (wave == 4 ? '·' : '_'));
                        outColors[idx] = (wave == 0) ? dropBright : dropMid;
                        continue;
                    }
                    int colHash = (c * 13 + 5) % ROWS;
                    int speed = (c % 3 == 0) ? 2 : 1;
                    int dist = ((colHash + frameIdx * speed - r) % ROWS + ROWS) % ROWS;
                    if (dist == 0) {
                        outChars[idx] = '|';
                        outColors[idx] = splashCol;
                    } else if (dist == 1 || dist == 2) {
                        outChars[idx] = (c % 2 == 0) ? '/' : '|';
                        outColors[idx] = dropBright;
                    } else if (dist == 3) {
                        outChars[idx] = '·';
                        outColors[idx] = dropMid;
                    } else {
                        outChars[idx] = ' ';
                        outColors[idx] = dropMid;
                    }
                }
            }
            return;
        }

        if (scene == 2) {
            // Retro Starfield Warp zooming radially outward from center
            int coreCol = pal.inkPrimary;
            int fastCol = pal.hasAccent ? pal.accent : pal.inkSecondary;
            int farCol = pal.inkMuted;
            for (int i = 0; i < COLS * ROWS; i++) {
                outChars[i] = ' ';
                outColors[i] = farCol;
            }
            for (int s = 0; s < 26; s++) {
                double ang = (s * 2.39996); // golden angle distribution
                double prog = ((s / 26.0) + (frameIdx / (double) FRAME_IDS.length)) % 1.0;
                double rad = prog * prog * 1.15;
                int x = (int) Math.round(11.5 + Math.cos(ang) * rad * 11.2);
                int y = (int) Math.round(5.5 + Math.sin(ang) * rad * 5.3);
                if (x >= 0 && x < COLS && y >= 0 && y < ROWS) {
                    int idx = y * COLS + x;
                    if (prog > 0.72) {
                        outChars[idx] = (Math.abs(Math.cos(ang)) > 0.65) ? '-' : (Math.abs(Math.sin(ang)) > 0.65 ? '|' : '*');
                        outColors[idx] = coreCol;
                    } else if (prog > 0.35) {
                        outChars[idx] = '+';
                        outColors[idx] = fastCol;
                    } else {
                        outChars[idx] = '.';
                        outColors[idx] = farCol;
                    }
                }
            }
            return;
        }

        // Scene 0: Cozy Crackling Campfire / Hearth
        int emberHot = pal.isLight ? 0xFFDC2626 : 0xFFFFFBEB;
        int flameGold = pal.hasAccent ? pal.accent : (pal.isLight ? 0xFFD97706 : 0xFFFBBF24);
        int flameOrange = pal.isLight ? 0xFFEA580C : 0xFFF97316;
        int woodCol = pal.inkMuted;
        final String fRamp = " .,:^~*#@&";

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int idx = r * COLS + c;
                // Logs bed at bottom 2 rows
                if (r == ROWS - 1 && c >= 4 && c <= COLS - 5) {
                    outChars[idx] = (c == 4 || c == COLS - 5) ? '[' : '=';
                    outColors[idx] = woodCol;
                    continue;
                }
                if (r == ROWS - 2 && (c == 5 || c == 6 || c == COLS - 7 || c == COLS - 6)) {
                    outChars[idx] = (c < 12) ? '/' : '\\';
                    outColors[idx] = woodCol;
                    continue;
                }

                double cx = (c - 11.5) / 6.2;
                double ny = (ROWS - 1.8 - r) / 8.5; // 0 at base, 1 at top
                double sway = Math.sin(phase + ny * 4.5 + c * 0.4) * 0.28 * ny;
                double width = Math.max(0.18, 1.05 - ny * 0.88);
                double dist = Math.abs(cx - sway) / width;
                double turb = 0.5 + 0.5 * Math.sin(phase * 2.0 + r * 0.9 - c * 1.1);
                double heat = (1.0 - dist) * (1.08 - ny * 0.72) * (0.72 + 0.36 * turb);

                if (ny > 0.65 && heat < 0.25) {
                    // Floating rising glowing sparks
                    int sparkCol = (c * 19 + r * 7 + frameIdx) % 17;
                    if (sparkCol == 0 && Math.abs(cx) < 0.85) {
                        outChars[idx] = (frameIdx + c) % 2 == 0 ? '*' : '^';
                        outColors[idx] = flameGold;
                    } else {
                        outChars[idx] = ' ';
                        outColors[idx] = woodCol;
                    }
                } else if (heat < 0.18) {
                    outChars[idx] = ' ';
                    outColors[idx] = woodCol;
                } else {
                    int ri = Math.max(1, Math.min(fRamp.length() - 1, (int) Math.round(Math.min(1.0, heat) * (fRamp.length() - 1))));
                    outChars[idx] = fRamp.charAt(ri);
                    if (heat > 0.74) {
                        outColors[idx] = emberHot;
                    } else if (heat > 0.45) {
                        outColors[idx] = flameGold;
                    } else {
                        outColors[idx] = flameOrange;
                    }
                }
            }
        }
    }
}
