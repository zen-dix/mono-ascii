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
 * Singularity // Black Hole procedural relativistic accretion disk & gravitational lensing
 * widget (12 seamless orbital frames, zero-bitmap ViewFlipper, Clean mode, 3 palettes on tap).
 */
public class BlackHoleWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_THEME = "com.mono.asciiwidgets.ACTION_BLACKHOLE_THEME";

    private static final int COLS = 26;
    private static final int ROWS = 13;
    private static final String RAMP = " .,:;~=+*#%$@";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] THEME_TITLES = {
        "SINGULARITY // MONO  ↻",
        "GARGANTUA // AMBER  ↻",
        "QUASAR // CYAN  ↻"
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int theme = Prefs.getBlackHoleTheme(ctx) % THEME_TITLES.length;

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, THEME_TITLES[theme]);
            rv.setTextColor(R.id.anim_tag, pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, theme, pal, chars, cols);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            CharSequence cs = (f == 0) ? idleText : renderFrameSpannable(f, theme, pal, chars, cols);
            rv.setTextViewText(FRAME_IDS[f], cs);
        }

        Intent ni = new Intent(ctx, BlackHoleWidgetProvider.class);
        ni.setAction(ACTION_NEXT_THEME);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1802, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_THEME.equals(intent.getAction())) {
            Prefs.setBlackHoleTheme(context, (Prefs.getBlackHoleTheme(context) + 1) % THEME_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, BlackHoleWidgetProvider.class));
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
        int theme = Prefs.getBlackHoleTheme(ctx) % THEME_TITLES.length;
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        computeFrame(2, theme, pal, chars, cols);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(THEME_TITLES[theme], sf.w * 0.5f, 17f * s, tagP);
        }

        float bodyTop = clean ? 8f * s : 23f * s;
        float bodyH = Math.max(40f * s, sf.h - bodyTop - 8f * s);
        float fontSize = Math.max(5.2f * s, Math.min((sf.w - 16f * s) / (COLS * 0.62f), bodyH / (ROWS * 1.05f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.05f;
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

    private static CharSequence renderFrameSpannable(int frameIdx, int theme, ThemePalette pal,
                                                     char[] chars, int[] cols) {
        computeFrame(frameIdx, theme, pal, chars, cols);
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

    private static void computeFrame(int frameIdx, int theme, ThemePalette pal,
                                     char[] outChars, int[] outColors) {
        int hotColor;
        int warmColor;
        int midColor;
        int coolColor;

        if (theme == 1) { // GARGANTUA AMBER
            hotColor = pal.isLight ? 0xFF451A03 : 0xFFFFFBEB;
            warmColor = pal.isLight ? 0xFFB45309 : 0xFFFBBF24;
            midColor = pal.isLight ? 0xFFD97706 : 0xFFF97316;
            coolColor = pal.isLight ? 0xFF9A3412 : 0xFF9A3412;
        } else if (theme == 2) { // QUASAR CYAN
            hotColor = pal.isLight ? 0xFF082F49 : 0xFFECFEFF;
            warmColor = pal.isLight ? 0xFF0284C7 : 0xFF22D3EE;
            midColor = pal.isLight ? 0xFF2563EB : 0xFF3B82F6;
            coolColor = pal.isLight ? 0xFF4338CA : 0xFF4F46E5;
        } else { // SINGULARITY MONO
            hotColor = pal.inkPrimary;
            warmColor = pal.hasAccent ? pal.accent : pal.inkSecondary;
            midColor = pal.hasAccent ? pal.accentSoft : pal.inkMuted;
            coolColor = pal.levelColors[1];
        }

        double phase = (2.0 * Math.PI * frameIdx) / FRAME_IDS.length;
        double cosT = Math.cos(-0.18);
        double sinT = Math.sin(-0.18);
        int rampMax = RAMP.length() - 1;

        for (int r = 0; r < ROWS; r++) {
            double py = (r - 6.0) * 1.05 / 6.30;
            for (int c = 0; c < COLS; c++) {
                double px = (c - 12.5) * 0.62 / 6.30;
                double rad = Math.hypot(px, py);

                // Tilted equatorial coordinates for foreground accretion disk
                double tx = px * cosT - py * sinT;
                double ty = px * sinT + py * cosT;
                double diskR = Math.hypot(tx, ty * 3.85);
                double diskAngle = Math.atan2(ty * 3.85, tx);

                // 1. Photon ring & gravitationally lensed upper/lower arches around event horizon
                double photonRing = Math.exp(-Math.pow((rad - 0.395) / 0.075, 2.0));
                double lensAngle = Math.atan2(py, px);
                double swirlHalo = 0.72 + 0.28 * Math.sin(3.0 * lensAngle - phase + rad * 5.0);
                double lensHalo = Math.exp(-Math.pow((rad - 0.51) / 0.145, 2.0))
                        * (0.58 + 0.42 * Math.abs(py / Math.max(0.08, rad))) * swirlHalo;

                // 2. Relativistic equatorial accretion disk
                double diskMask = 0.0;
                if (diskR >= 0.36 && diskR <= 1.24) {
                    // Shadow occlusion: if behind sphere center (ty < 0) & inside photon sphere, occulted
                    if (!(ty < -0.02 && rad < 0.355)) {
                        double radialEnv = Math.exp(-Math.pow((diskR - 0.72) / 0.34, 2.0));
                        double plasma = 0.62 + 0.24 * Math.sin(3.0 * diskAngle - phase + diskR * 4.0)
                                + 0.14 * Math.cos(5.0 * diskAngle - 2.0 * phase);
                        // Relativistic Doppler beaming: approaching left side (tx < 0) glows brighter
                        double doppler = 1.0 - 0.28 * Math.max(-1.0, Math.min(1.0, tx));
                        diskMask = radialEnv * plasma * doppler;
                    }
                }

                // Event horizon black core punch-out (allows foreground disk ty >= -0.02 to pass in front!)
                double horizonCut = 1.0;
                if (rad < 0.345 && ty < 0.04) {
                    horizonCut = 0.0;
                } else if (rad < 0.31 && ty >= 0.04) {
                    // Slight foreground belt transparency over deep core
                    horizonCut = 0.92;
                }

                double lum = Math.max(photonRing * 0.96 + lensHalo * 0.62, diskMask * 1.05) * horizonCut;

                int idx = r * COLS + c;
                if (lum < 0.13) {
                    // Crisp sparse outer starfield
                    int h = (c * 73856093 ^ r * 19349663) & 0x7fffffff;
                    if (rad > 0.72 && (h % 29 == 0)) {
                        boolean twinkle = ((h + frameIdx) % 6) < 2;
                        outChars[idx] = twinkle ? '+' : '.';
                        outColors[idx] = twinkle ? midColor : coolColor;
                    } else {
                        outChars[idx] = ' ';
                        outColors[idx] = coolColor;
                    }
                } else {
                    double clamped = Math.min(1.0, lum);
                    int ri = Math.max(1, Math.min(rampMax, (int) Math.round(clamped * rampMax)));
                    outChars[idx] = RAMP.charAt(ri);
                    if (clamped > 0.78) {
                        outColors[idx] = hotColor;
                    } else if (clamped > 0.50) {
                        outColors[idx] = warmColor;
                    } else if (clamped > 0.28) {
                        outColors[idx] = midColor;
                    } else {
                        outColors[idx] = coolColor;
                    }
                }
            }
        }
    }
}
