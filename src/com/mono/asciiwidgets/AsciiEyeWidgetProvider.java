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
 * Procedural gothic ASCII eye inspired by excepterr/asciieye (gaze, saccades, radial iris, blink).
 * Runs on 12-frame zero-bitmap TextView ViewFlipper and auto-pauses on screen off / lock.
 */
public class AsciiEyeWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_THEME = "com.mono.asciiwidgets.ACTION_EYE_THEME";

    private static final int COLS = 26;
    private static final int ROWS = 13;
    private static final String RAMP = " .,-~:;=!*#$@";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] THEME_TITLES = {
        "EYE // ASH  ↻",
        "EYE // CRIMSON  ↻",
        "EYE // VIOLET  ↻",
        "EYE // ROSE  ↻"
    };

    // Gaze keyframes across 12 frames: { yaw, pitch, lidOpen, pupilScale }
    private static final float[][] GAZE_KEYS = {
        {  0.00f,  0.00f, 0.86f, 1.00f },
        {  0.08f, -0.04f, 0.86f, 0.98f },
        { -0.28f, -0.02f, 0.84f, 0.94f },
        { -0.38f,  0.06f, 0.82f, 0.92f },
        { -0.14f,  0.02f, 0.34f, 0.96f }, // closing blink
        {  0.00f,  0.00f, 0.09f, 1.05f }, // closed blink
        {  0.06f, -0.06f, 0.78f, 1.12f }, // open flash
        {  0.34f, -0.16f, 0.86f, 0.95f },
        {  0.40f, -0.12f, 0.84f, 0.92f },
        {  0.18f,  0.10f, 0.82f, 0.96f },
        {  0.02f,  0.04f, 0.76f, 0.88f }, // narrow gothic focus
        { -0.04f,  0.01f, 0.84f, 0.96f }
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    /** Zero-bitmap Spannable TextView ViewFlipper — auto-pauses on screen off/lock. */
    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int eyeTheme = Prefs.getAsciiEyeTheme(ctx);

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, THEME_TITLES[eyeTheme]);
            rv.setTextColor(R.id.anim_tag, pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, eyeTheme, pal, chars, cols);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            CharSequence cs = (f == 0) ? idleText : renderFrameSpannable(f, eyeTheme, pal, chars, cols);
            rv.setTextViewText(FRAME_IDS[f], cs);
        }

        Intent ni = new Intent(ctx, AsciiEyeWidgetProvider.class);
        ni.setAction(ACTION_NEXT_THEME);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1701, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_THEME.equals(intent.getAction())) {
            Prefs.setAsciiEyeTheme(context, (Prefs.getAsciiEyeTheme(context) + 1) % THEME_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, AsciiEyeWidgetProvider.class));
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
        int eyeTheme = Prefs.getAsciiEyeTheme(ctx);
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        computeEyeFrame(1, eyeTheme, pal, chars, cols);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(THEME_TITLES[eyeTheme], sf.w * 0.5f, 17f * s, tagP);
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

    private static CharSequence renderFrameSpannable(int frameIdx, int eyeTheme, ThemePalette pal,
                                                     char[] chars, int[] cols) {
        computeEyeFrame(frameIdx, eyeTheme, pal, chars, cols);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) sb.append('\n');
            int rowStart = sb.length();
            int off = r * COLS;
            sb.append(new String(chars, off, COLS));
            // Run-length encode ForegroundColorSpan per row to keep RemoteViews Parcel tiny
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

    private static void computeEyeFrame(int frameIdx, int eyeTheme, ThemePalette pal,
                                        char[] outChars, int[] outColors) {
        float[] g = GAZE_KEYS[frameIdx % GAZE_KEYS.length];
        double yaw = g[0];
        double pitch = g[1];
        double lidOpen = g[2];
        double pupilScale = g[3];

        double cy = Math.cos(-yaw), sy = Math.sin(-yaw);
        double cp = Math.cos(pitch), sp = Math.sin(pitch);
        double pupilR = 0.14 * pupilScale;
        double outer = 0.35;
        double rs = 1.18;
        double aspect = 1.24;

        // Palette selection matching Ash / Crimson / Violet / Rose
        int irisHi, irisMid, scleraCol, lashCol, glintCol;
        switch (eyeTheme) {
            case 1: // CRIMSON
                irisHi = 0xFFFF3B3B; irisMid = 0xFF991B1B;
                scleraCol = pal.isLight ? 0xFF52525B : 0xFFE5E5EA;
                lashCol = pal.isLight ? 0xFF09090B : 0xFF52525B;
                glintCol = 0xFFFFFFFF;
                break;
            case 2: // VIOLET
                irisHi = 0xFFC084FC; irisMid = 0xFF6B21A8;
                scleraCol = pal.isLight ? 0xFF52525B : 0xFFE4E4E7;
                lashCol = pal.isLight ? 0xFF09090B : 0xFF52525B;
                glintCol = 0xFFFAF5FF;
                break;
            case 3: // ROSE
                irisHi = 0xFFFB7185; irisMid = 0xFF9F1239;
                scleraCol = pal.isLight ? 0xFF52525B : 0xFFF4F4F5;
                lashCol = pal.isLight ? 0xFF09090B : 0xFF52525B;
                glintCol = 0xFFFFF1F2;
                break;
            default: // ASH MONO
                irisHi = pal.inkPrimary; irisMid = pal.inkSecondary;
                scleraCol = pal.inkSecondary;
                lashCol = pal.inkMuted;
                glintCol = pal.inkPrimary;
                break;
        }

        for (int r = 0; r < ROWS; r++) {
            double gy = -1.0 + 2.0 * r / (ROWS - 1.0);
            for (int cc = 0; cc < COLS; cc++) {
                double gx = -1.0 + 2.0 * cc / (COLS - 1.0);
                double ax = gx * aspect;
                double ay = gy;
                int p = r * COLS + cc;

                // Gothic tilted almond eyelid (ported from asciieye engine.rs)
                double tx = ax * 0.97 + ay * 0.14;
                double ty = -ax * 0.14 + ay * 0.97;
                double shift = pitch * 0.26;
                double q0 = Math.max(0.0, Math.min(1.0, 1.0 - (tx / 1.38) * (tx / 1.38)));
                double arch = Math.pow(q0, 0.75);
                double uy = -lidOpen * 0.90 * arch + shift * 0.55;
                double ly = lidOpen * 0.80 * arch + shift * 0.30;

                boolean inside = (ty > uy && ty < ly && Math.abs(tx) < 1.38);
                boolean isRim = Math.abs(tx) < 1.38
                        && (Math.abs(ty - uy) < 0.085 || Math.abs(ty - ly) < 0.068);
                boolean isLash = !inside && Math.abs(tx) < 1.34 && ty <= uy + 0.04 && ty > uy - 0.32
                        && (Math.sin(tx * 22.0 + Math.sin(ty * 14.0) * 1.8) + 0.5 * Math.cos(tx * 39.0 - ty * 9.0))
                                > (0.35 + (uy - ty) * 2.1);

                if (isRim) {
                    outChars[p] = (Math.abs(ty - uy) < 0.085) ? '=' : '-';
                    outColors[p] = pal.inkPrimary;
                    continue;
                }
                if (isLash) {
                    outChars[p] = (tx < 0) ? '\\' : '/';
                    outColors[p] = lashCol;
                    continue;
                }
                if (!inside) {
                    // Subtle gothic brow/socket shading around the eye
                    double env = Math.sqrt(ax * ax * 0.45 + ay * ay * 0.95);
                    if (env < 1.25 && Math.sin(ax * 9.0 + ay * 7.0) > 0.35) {
                        outChars[p] = '.';
                        outColors[p] = lashCol;
                    } else {
                        outChars[p] = ' ';
                        outColors[p] = pal.inkMuted;
                    }
                    continue;
                }

                // Spherical cornea normal rotated by gaze
                double r2 = ax * ax + ay * ay;
                double nz = Math.sqrt(Math.max(0.0, rs * rs - r2)) / rs;
                double nx = ax / rs;
                double ny = ay / rs;

                double x1 = nx * cy + nz * sy;
                double z1 = -nx * sy + nz * cy;
                double y2 = ny * cp - z1 * sp;
                double z2 = ny * sp + z1 * cp;
                double proj = 0.54 / Math.max(0.35, z2 + 0.50);
                double du = x1 * proj;
                double dv = y2 * proj;
                double rad = Math.sqrt(du * du + dv * dv);
                double ang = Math.atan2(dv, du);

                // Dual specular cornea glints
                double g1x = ax + 0.16 - yaw * 0.42;
                double g1y = ay + 0.15 - pitch * 0.42;
                double g2x = ax - 0.20 - yaw * 0.32;
                double g2y = ay - 0.10 - pitch * 0.32;
                double glint = Math.exp(-(g1x * g1x + g1y * g1y) / 0.012)
                        + 0.75 * Math.exp(-(g2x * g2x + g2y * g2y) / 0.006);

                if (glint > 0.58) {
                    outChars[p] = '@';
                    outColors[p] = glintCol;
                    continue;
                }

                if (rad < pupilR) {
                    outChars[p] = ' ';
                    outColors[p] = pal.inkPrimary;
                } else if (rad < outer) {
                    // Radial gothic iris pattern + limbal edge
                    double fibers = 0.45 + 0.55 * Math.abs(Math.sin(ang * 14.0 + Math.sin(rad * 22.0) * 1.6));
                    boolean limbal = rad > outer - 0.045;
                    double lum = limbal ? 0.30 : (0.48 + 0.50 * fibers);
                    int idx = Math.max(3, Math.min(RAMP.length() - 2, (int) Math.round(lum * (RAMP.length() - 1))));
                    outChars[p] = RAMP.charAt(idx);
                    outColors[p] = (lum > 0.76 && !limbal) ? irisHi : irisMid;
                } else {
                    // Sclera with subtle gothic corner shadow & veins
                    double lidShadow = Math.min(1.0, (ty - uy) / 0.18) * Math.min(1.0, (ly - ty) / 0.10);
                    double vein = Math.pow(Math.abs(Math.sin(ang * 11.0 + rad * 18.0)), 8.0);
                    double lum = Math.max(0.12, Math.min(0.72, (0.58 - (rad - outer) * 0.75) * (0.35 + 0.65 * lidShadow)));
                    int idx = Math.max(1, Math.min(7, (int) Math.round(lum * 8.0)));
                    outChars[p] = (vein > 0.78) ? '~' : RAMP.charAt(idx);
                    outColors[p] = (vein > 0.78 && eyeTheme != 0) ? irisMid : scleraCol;
                }
            }
        }
    }
}
