package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

public final class AsciiDraw {

    public static final class Surface {
        public final Bitmap bitmap;
        public final Canvas canvas;
        public final float w;
        public final float h;
        public final float s; // scale factor relative to dp
        public final ThemePalette pal;

        Surface(Bitmap bitmap, Canvas canvas, float w, float h, float s, ThemePalette pal) {
            this.bitmap = bitmap;
            this.canvas = canvas;
            this.w = w;
            this.h = h;
            this.s = s;
            this.pal = pal;
        }
    }

    public static Surface create(Context ctx, int dpWidth, int dpHeight) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.25f, Math.min(density, 2.25f));
        int pxW = Math.max(120, Math.round(dpWidth * s));
        int pxH = Math.max(72, Math.round(dpHeight * s));

        // Safe Binder IPC cap (~1.9 MB ARGB_8888) across MIUI/HyperOS/ColorOS/OneUI
        long pixels = (long) pxW * pxH;
        if (pixels > 480_000L) {
            float factor = (float) Math.sqrt(480_000.0 / pixels);
            pxW = Math.round(pxW * factor);
            pxH = Math.round(pxH * factor);
            s *= factor;
        }

        Bitmap bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        ThemePalette pal = ThemePalette.resolve(ctx);

        // Borderless crisp OneUI squircle background
        float radius = 22f * s;
        RectF rect = new RectF(0f, 0f, pxW, pxH);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(pal.bg);
        bgPaint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(rect, radius, radius, bgPaint);

        return new Surface(bmp, c, pxW, pxH, s, pal);
    }

    public static Paint monoPaint(float textSizePx, int color, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL));
        p.setTextSize(textSizePx);
        p.setColor(color);
        return p;
    }

    public static void drawHeader(Surface sf, String leftTag, String rightTag) {
        float s = sf.s;
        float padX = 16f * s;
        float topY = 21f * s;

        Paint lp = monoPaint(9.5f * s, sf.pal.inkSecondary, true);
        lp.setLetterSpacing(0.08f);
        sf.canvas.drawText(leftTag, padX, topY, lp);

        if (rightTag != null && !rightTag.isEmpty()) {
            Paint rp = monoPaint(9.0f * s, sf.pal.inkMuted, false);
            rp.setTextAlign(Paint.Align.RIGHT);
            rp.setLetterSpacing(0.04f);
            sf.canvas.drawText(rightTag, sf.w - padX, topY, rp);
        }

        // Subtle hairline divider with corner ticks
        float lineY = 27.5f * s;
        Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        lineP.setColor(sf.pal.border);
        lineP.setStrokeWidth(Math.max(1f, 0.8f * s));
        sf.canvas.drawLine(padX, lineY, sf.w - padX, lineY, lineP);
    }

    /**
     * Draws multi-line ASCII art on a strict monospace character grid so glyphs never drift.
     */
    public static void drawAsciiBlock(Canvas c, String[] lines, float x, float topY,
                                      float fontSizePx, float lineHeightPx, float cellW, int color, boolean bold) {
        Paint p = monoPaint(fontSizePx, color, bold);
        p.setTextAlign(Paint.Align.CENTER);
        for (int row = 0; row < lines.length; row++) {
            String line = lines[row];
            float y = topY + row * lineHeightPx;
            for (int col = 0; col < line.length(); col++) {
                char ch = line.charAt(col);
                if (ch == ' ') continue;
                c.drawText(String.valueOf(ch), x + (col + 0.5f) * cellW, y, p);
            }
        }
    }

    /**
     * Builds a fixed-width ASCII bar like [▓▓▓▓▓▓░░░░] using the active ASCII style.
     */
    public static String makeAsciiBar(float fraction, int length, ThemePalette pal) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        int filled = Math.round(clamped * length);
        String fillCh = pal.asciiLevels[4];
        String emptyCh = pal.asciiLevels[0];
        StringBuilder sb = new StringBuilder(length + 2);
        sb.append('[');
        for (int i = 0; i < length; i++) {
            sb.append(i < filled ? fillCh : emptyCh);
        }
        sb.append(']');
        return sb.toString();
    }

    /**
     * Draws a modern geometric + ASCII hybrid progress bar (crisp rounded micro-segments).
     */
    public static void drawSegmentedBar(Canvas c, float x, float y, float width, float height,
                                      float fraction, int segments, ThemePalette pal) {
        float gap = Math.max(1.5f, width * 0.012f);
        float segW = (width - gap * (segments - 1)) / segments;
        float clamped = Math.max(0f, Math.min(1f, fraction));
        int active = Math.round(clamped * segments);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = Math.min(segW, height) * 0.28f;
        for (int i = 0; i < segments; i++) {
            p.setColor(i < active ? pal.inkPrimary : pal.levelColors[0]);
            float sx = x + i * (segW + gap);
            c.drawRoundRect(sx, y, sx + segW, y + height, r, r, p);
        }
    }

    /**
     * Draws a monochrome sparkline chart using crisp vertical ASCII/micro-bars.
     */
    public static void drawSparkline(Canvas c, float[] values, float x, float y, float w, float h,
                                     ThemePalette pal, boolean drawLabels) {
        if (values == null || values.length == 0) return;
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float v : values) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        float range = Math.max(0.5f, max - min);
        int n = values.length;
        float gap = Math.max(2f, w * 0.015f);
        float barW = (w - gap * (n - 1)) / n;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int i = 0; i < n; i++) {
            float norm = (values[i] - min) / range;
            float barH = Math.max(h * 0.14f, norm * h);
            float bx = x + i * (barW + gap);
            float by = y + h - barH;
            int shadeIdx = Math.min(4, Math.max(1, Math.round(norm * 3f) + 1));
            p.setColor(pal.levelColors[shadeIdx]);
            float r = Math.min(barW * 0.35f, 3f);
            c.drawRoundRect(bx, by, bx + barW, y + h, r, r, p);
        }

        if (drawLabels) {
            Paint lp = monoPaint(Math.max(12f, h * 0.28f), pal.inkMuted, false);
            c.drawText(String.format(java.util.Locale.US, "%.0f°", min), x, y + h + lp.getTextSize() * 1.15f, lp);
            lp.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.format(java.util.Locale.US, "%.0f°", max), x + w, y + h + lp.getTextSize() * 1.15f, lp);
        }
    }

    public static void applyScanlines(Context ctx, Bitmap bmp) {
        if (bmp == null || !Prefs.isScanlines(ctx)) return;
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();
        ThemePalette pal = ThemePalette.resolve(ctx);
        p.setColor(pal.isLight ? 0x12000000 : 0x28000000);
        p.setStrokeWidth(1.2f);
        int h = bmp.getHeight();
        int w = bmp.getWidth();
        for (int y = 0; y < h; y += 4) {
            c.drawLine(0, y, w, y, p);
        }
    }

    public static String ellipsize(String text, int maxChars) {
        if (text == null) return "";
        if (text.length() <= maxChars) return text;
        if (maxChars <= 1) return text.substring(0, maxChars);
        return text.substring(0, maxChars - 1) + "…";
    }
}
