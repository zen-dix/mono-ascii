package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Arrays;

public class Ascii3dWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_SHAPE = "com.mono.asciiwidgets.ACTION_ASCII3D_NEXT";

    private static final String SHADE = ".,-~:;=!*#$@";
    private static final int COLS = 24;
    private static final int ROWS = 12;

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] SHAPE_TITLES = {
        "DONUT // 3D  ↻",
        "CUBE // 3D  ↻",
        "PYRAMID // 3D  ↻"
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    /**
     * Zero-bitmap 12-frame pure TextView ViewFlipper — auto-pauses when screen is off/locked.
     */
    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int shape = Prefs.getAscii3dShape(ctx);

        float[] zbuf = new float[COLS * ROWS];
        char[] screen = new char[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, SHAPE_TITLES[shape]);
            rv.setTextColor(R.id.anim_tag, pal.inkMuted);
        }

        int artCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        String idleFrame = renderFrameString(shape, 2, zbuf, screen);
        rv.setTextViewText(R.id.anim_idle, idleFrame);
        rv.setTextColor(R.id.anim_idle, artCol);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            String txt = (f == 2) ? idleFrame : renderFrameString(shape, f, zbuf, screen);
            rv.setTextViewText(FRAME_IDS[f], txt);
            rv.setTextColor(FRAME_IDS[f], artCol);
        }

        Intent ni = new Intent(ctx, Ascii3dWidgetProvider.class);
        ni.setAction(ACTION_NEXT_SHAPE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1501, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_SHAPE.equals(intent.getAction())) {
            Prefs.setAscii3dShape(context, (Prefs.getAscii3dShape(context) + 1) % 3);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, Ascii3dWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Used for Studio preview card. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        boolean clean = Prefs.isCleanArt(ctx);
        int shape = Prefs.getAscii3dShape(ctx);
        float[] zbuf = new float[COLS * ROWS];
        char[] screen = new char[COLS * ROWS];
        String[] lines = renderFrameLines(shape, 2, zbuf, screen);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(SHAPE_TITLES[shape], sf.w * 0.5f, 17f * s, tagP);
        }

        float bodyTop = clean ? 8f * s : 23f * s;
        float bodyH = Math.max(40f * s, sf.h - bodyTop - 8f * s);
        float fontSize = Math.max(5.5f * s, Math.min((sf.w - 18f * s) / (COLS * 0.62f), bodyH / (ROWS * 1.12f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.12f;
        float startX = (sf.w - COLS * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - ROWS * lineH) * 0.5f + lineH * 0.72f;

        AsciiDraw.drawAsciiBlock(c, lines, startX, startY, fontSize, lineH, cellW, pal.hasAccent ? pal.accent : pal.inkPrimary, true);
        return sf.bitmap;
    }

    private static String renderFrameString(int shape, int frameIdx, float[] zbuf, char[] screen) {
        rasterize(shape, frameIdx, zbuf, screen);
        StringBuilder sb = new StringBuilder(ROWS * (COLS + 1));
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) sb.append('\n');
            sb.append(screen, r * COLS, COLS);
        }
        return sb.toString();
    }

    private static String[] renderFrameLines(int shape, int frameIdx, float[] zbuf, char[] screen) {
        rasterize(shape, frameIdx, zbuf, screen);
        String[] out = new String[ROWS];
        for (int r = 0; r < ROWS; r++) {
            out[r] = new String(screen, r * COLS, COLS);
        }
        return out;
    }

    private static void rasterize(int shape, int frameIdx, float[] zbuf, char[] screen) {
        Arrays.fill(zbuf, 0f);
        Arrays.fill(screen, ' ');
        double phase = (frameIdx / (double) FRAME_IDS.length) * Math.PI * 2.0;

        if (shape == 1) {
            renderCube(phase, zbuf, screen);
        } else if (shape == 2) {
            renderPyramid(phase, zbuf, screen);
        } else {
            renderDonut(phase, zbuf, screen);
        }
    }

    /** Classic Andy Sloane donut.c torus projected onto 24x12 ASCII grid. */
    private static void renderDonut(double phase, float[] zbuf, char[] screen) {
        double A = 0.55 + phase;
        double B = 0.35 + phase;
        double cosA = Math.cos(A), sinA = Math.sin(A);
        double cosB = Math.cos(B), sinB = Math.sin(B);

        final double r1 = 1.0;
        final double r2 = 2.0;
        final double k2 = 5.0;
        final double kx = 17.5;
        final double ky = 10.2;

        for (double theta = 0.0; theta < 6.283185; theta += 0.08) {
            double cosT = Math.cos(theta), sinT = Math.sin(theta);
            double cx = r2 + r1 * cosT;
            double cy = r1 * sinT;

            for (double phi = 0.0; phi < 6.283185; phi += 0.03) {
                double cosP = Math.cos(phi), sinP = Math.sin(phi);

                double x = cx * (cosB * cosP + sinA * sinB * sinP) - cy * cosA * sinB;
                double y = cx * (sinB * cosP - sinA * cosB * sinP) + cy * cosA * cosB;
                double z = k2 + cosA * cx * sinP + cy * sinA;
                double ooz = 1.0 / z;

                int xp = (int) Math.round(COLS * 0.5 + kx * ooz * x);
                int yp = (int) Math.round(ROWS * 0.5 - ky * ooz * y);
                if (xp < 0 || xp >= COLS || yp < 0 || yp >= ROWS) continue;

                double L = cosP * cosT * sinB - cosA * cosT * sinP - sinA * sinT
                        + cosB * (cosA * sinT - cosT * sinA * sinP);

                int idx = yp * COLS + xp;
                if (ooz > zbuf[idx]) {
                    zbuf[idx] = (float) ooz;
                    int lumIdx = (int) Math.round((L + 0.35) * 6.5);
                    lumIdx = Math.max(0, Math.min(SHADE.length() - 1, lumIdx));
                    screen[idx] = SHADE.charAt(lumIdx);
                }
            }
        }
    }

    /** 3D Rotating Cube with directional light + subtle edge contrast boost. */
    private static void renderCube(double phase, float[] zbuf, char[] screen) {
        double rx = 0.52 + 0.24 * Math.sin(phase);
        double ry = phase;
        double rz = 0.22 * Math.cos(phase);

        double[][] normals = {
            { 0,  0,  1}, { 0,  0, -1},
            { 1,  0,  0}, {-1,  0,  0},
            { 0,  1,  0}, { 0, -1,  0}
        };

        for (int face = 0; face < 6; face++) {
            double[] fn = rotate(normals[face][0], normals[face][1], normals[face][2], rx, ry, rz);
            // Light from upper-front-left: (0.28, 0.72, -0.63)
            double dot = fn[0] * 0.28 + fn[1] * 0.72 + fn[2] * (-0.63);
            double baseLum = Math.max(0.06, Math.min(1.0, (dot + 0.55) / 1.55));

            for (double u = -0.92; u <= 0.92; u += 0.065) {
                for (double v = -0.92; v <= 0.92; v += 0.065) {
                    double px, py, pz;
                    switch (face) {
                        case 0: px = u; py = v; pz = 0.92; break;
                        case 1: px = u; py = v; pz = -0.92; break;
                        case 2: px = 0.92; py = u; pz = v; break;
                        case 3: px = -0.92; py = u; pz = v; break;
                        case 4: px = u; py = 0.92; pz = v; break;
                        default: px = u; py = -0.92; pz = v; break;
                    }
                    double[] p = rotate(px, py, pz, rx, ry, rz);
                    boolean edge = Math.abs(u) > 0.79 || Math.abs(v) > 0.79;
                    plotPoint(p[0], p[1], p[2], edge ? Math.min(1.0, baseLum + 0.16) : baseLum, 4.1, 18.0, 10.6, zbuf, screen);
                }
            }
        }
    }

    /** 3D Rotating Square Pyramid with 4 triangular faces + base. */
    private static void renderPyramid(double phase, float[] zbuf, char[] screen) {
        double rx = 0.26 + 0.16 * Math.sin(phase);
        double ry = phase;
        double rz = 0.10 * Math.cos(phase);

        double[][] baseVerts = {
            {-1.0, -0.78, -1.0},
            { 1.0, -0.78, -1.0},
            { 1.0, -0.78,  1.0},
            {-1.0, -0.78,  1.0}
        };
        double[] apex = { 0.0, 1.15, 0.0 };

        // 4 slant triangular faces
        for (int f = 0; f < 4; f++) {
            double[] v1 = baseVerts[f];
            double[] v2 = baseVerts[(f + 1) % 4];
            // Face outward normal via cross((v2 - v1), (apex - v1))
            double ax = v2[0] - v1[0], ay = v2[1] - v1[1], az = v2[2] - v1[2];
            double bx = apex[0] - v1[0], by = apex[1] - v1[1], bz = apex[2] - v1[2];
            double nx = ay * bz - az * by;
            double ny = az * bx - ax * bz;
            double nz = ax * by - ay * bx;
            double len = Math.max(1e-6, Math.sqrt(nx * nx + ny * ny + nz * nz));
            nx /= len; ny /= len; nz /= len;
            // Ensure outward (dot with centroid)
            double cx = (v1[0] + v2[0]) * 0.33, cy = (v1[1] + v2[1] + apex[1]) * 0.33, cz = (v1[2] + v2[2]) * 0.33;
            if (nx * cx + ny * cy + nz * cz < 0) { nx = -nx; ny = -ny; nz = -nz; }

            double[] rn = rotate(nx, ny, nz, rx, ry, rz);
            double dot = rn[0] * 0.25 + rn[1] * 0.72 + rn[2] * (-0.65);
            double lum = Math.max(0.08, Math.min(1.0, (dot + 0.55) / 1.50));

            for (double s = 0.0; s <= 1.0; s += 0.035) {
                for (double t = 0.0; t <= 1.0 - s; t += 0.035) {
                    double w = 1.0 - s - t;
                    double px = w * v1[0] + s * v2[0] + t * apex[0];
                    double py = w * v1[1] + s * v2[1] + t * apex[1];
                    double pz = w * v1[2] + s * v2[2] + t * apex[2];
                    double[] p = rotate(px, py, pz, rx, ry, rz);
                    boolean edge = s < 0.05 || t < 0.05 || w < 0.05;
                    plotPoint(p[0], p[1], p[2], edge ? Math.min(1.0, lum + 0.14) : lum, 4.1, 18.0, 10.6, zbuf, screen);
                }
            }
        }

        // Bottom square cap
        double[] bn = rotate(0, -1, 0, rx, ry, rz);
        double bDot = bn[0] * 0.25 + bn[1] * 0.72 + bn[2] * (-0.65);
        double bLum = Math.max(0.05, Math.min(0.85, (bDot + 0.50) / 1.55));
        for (double u = -1.0; u <= 1.0; u += 0.07) {
            for (double v = -1.0; v <= 1.0; v += 0.07) {
                double[] p = rotate(u, -0.78, v, rx, ry, rz);
                plotPoint(p[0], p[1], p[2], bLum, 4.1, 18.0, 10.6, zbuf, screen);
            }
        }
    }

    private static double[] rotate(double x, double y, double z, double rx, double ry, double rz) {
        double cy = Math.cos(rx), sy = Math.sin(rx);
        double y1 = y * cy - z * sy;
        double z1 = y * sy + z * cy;
        double cx = Math.cos(ry), sx = Math.sin(ry);
        double x2 = x * cx + z1 * sx;
        double z2 = -x * sx + z1 * cx;
        double cz = Math.cos(rz), sz = Math.sin(rz);
        double x3 = x2 * cz - y1 * sz;
        double y3 = x2 * sz + y1 * cz;
        return new double[] { x3, y3, z2 };
    }

    private static void plotPoint(double x, double y, double z, double lum,
                                  double dist, double kx, double ky,
                                  float[] zbuf, char[] screen) {
        double ooz = 1.0 / (dist + z);
        int xp = (int) Math.round(COLS * 0.5 + kx * ooz * x);
        int yp = (int) Math.round(ROWS * 0.5 - ky * ooz * y);
        if (xp < 0 || xp >= COLS || yp < 0 || yp >= ROWS) return;
        int idx = yp * COLS + xp;
        if (ooz > zbuf[idx]) {
            zbuf[idx] = (float) ooz;
            int si = Math.max(0, Math.min(SHADE.length() - 1, (int) Math.round(lum * (SHADE.length() - 1))));
            screen[idx] = SHADE.charAt(si);
        }
    }
}
