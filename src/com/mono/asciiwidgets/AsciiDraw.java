package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Locale;

public final class AsciiDraw {

    public static final Typeface MONO_NORMAL = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
    public static final Typeface MONO_BOLD = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);

    private static final ThreadLocal<Paint[]> TL_TEXT_SLOTS = new ThreadLocal<Paint[]>() {
        @Override
        protected Paint[] initialValue() {
            Paint[] arr = new Paint[4];
            for (int i = 0; i < arr.length; i++) {
                arr[i] = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            }
            return arr;
        }
    };

    private static final ThreadLocal<Paint> TL_FILL = new ThreadLocal<Paint>() {
        @Override
        protected Paint initialValue() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            return p;
        }
    };

    private static final ThreadLocal<Paint> TL_STROKE = new ThreadLocal<Paint>() {
        @Override
        protected Paint initialValue() {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            return p;
        }
    };

    private static final ThreadLocal<RectF> TL_RECT = new ThreadLocal<RectF>() {
        @Override
        protected RectF initialValue() {
            return new RectF();
        }
    };

    /**
     * Reusable offscreen Bitmap + Canvas buffer cleared via PorterDuff.Mode.CLEAR
     * to avoid per-frame Bitmap allocations in streaming visualizers/widgets.
     */
    public static final class ReusableBuffer {
        public Bitmap bitmap;
        public Canvas canvas;
        public final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        public int width;
        public int height;

        public Canvas obtain(int w, int h) {
            if (bitmap == null || width != w || height != h || bitmap.isRecycled()) {
                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
                bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                canvas = new Canvas(bitmap);
                width = w;
                height = h;
            } else {
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
            }
            return canvas;
        }

        public void release() {
            if (bitmap != null && !bitmap.isRecycled()) {
                bitmap.recycle();
            }
            bitmap = null;
            canvas = null;
            width = 0;
            height = 0;
        }
    }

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
        return createCapped(ctx, dpWidth, dpHeight, 400_000L);
    }

    public static Surface createCapped(Context ctx, int dpWidth, int dpHeight, long maxPixels) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.25f, Math.min(density, 2.25f));
        int pxW = Math.max(120, Math.round(dpWidth * s));
        int pxH = Math.max(64, Math.round(dpHeight * s));

        // Safe Binder IPC pixel cap across OneUI / HyperOS / ColorOS / Pixel
        long pixels = (long) pxW * pxH;
        if (pixels > maxPixels) {
            float factor = (float) Math.sqrt(maxPixels / (double) pixels);
            pxW = Math.round(pxW * factor);
            pxH = Math.round(pxH * factor);
            s *= factor;
        }

        Bitmap bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        ThemePalette pal = ThemePalette.resolve(ctx);

        float radius = 22f * s;
        RectF rect = TL_RECT.get();
        rect.set(0f, 0f, pxW, pxH);

        Paint bgPaint = fillPaint(pal.bg);
        c.drawRoundRect(rect, radius, radius, bgPaint);

        return new Surface(bmp, c, pxW, pxH, s, pal);
    }

    public static Paint fillPaint(int color) {
        Paint p = TL_FILL.get();
        p.setColor(color);
        return p;
    }

    public static Paint strokePaint(int color, float strokeWidth) {
        Paint p = TL_STROKE.get();
        p.setColor(color);
        p.setStrokeWidth(strokeWidth);
        return p;
    }

    /**
     * Thread-local pooled Paint slot (0..3) — zero allocation during render.
     */
    public static Paint pooledMonoPaint(int slot, float textSizePx, int color, boolean bold, Paint.Align align) {
        Paint[] slots = TL_TEXT_SLOTS.get();
        Paint p = slots[Math.abs(slot) % slots.length];
        p.setTypeface(bold ? MONO_BOLD : MONO_NORMAL);
        p.setTextSize(textSizePx);
        p.setColor(color);
        p.setTextAlign(align);
        p.setLetterSpacing(0f);
        return p;
    }

    public static Paint monoPaint(float textSizePx, int color, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(bold ? MONO_BOLD : MONO_NORMAL);
        p.setTextSize(textSizePx);
        p.setColor(color);
        return p;
    }

    public static void drawHeader(Surface sf, String leftTag, String rightTag) {
        float s = sf.s;
        float padX = 16f * s;
        float topY = 21f * s;

        // Crisp accent bar before header tag
        Paint accP = fillPaint(sf.pal.accent);
        RectF barR = TL_RECT.get();
        barR.set(padX, topY - 8.5f * s, padX + 2.6f * s, topY + 0.5f * s);
        sf.canvas.drawRoundRect(barR, 1.3f * s, 1.3f * s, accP);

        Paint lp = pooledMonoPaint(0, 9.5f * s, sf.pal.inkSecondary, true, Paint.Align.LEFT);
        lp.setLetterSpacing(0.08f);
        sf.canvas.drawText(leftTag, padX + 6.5f * s, topY, lp);

        if (rightTag != null && !rightTag.isEmpty()) {
            String cleanRight = rightTag;
            boolean hadSpin = false;
            if (cleanRight.endsWith("↻")) {
                cleanRight = cleanRight.substring(0, cleanRight.length() - 1).trim();
                hadSpin = true;
            }
            if (!cleanRight.isEmpty()) {
                Paint rp = pooledMonoPaint(1, 9.0f * s, sf.pal.inkMuted, false, Paint.Align.RIGHT);
                rp.setLetterSpacing(0.04f);
                float rightX = sf.w - padX - (hadSpin ? 21f * s : 0f);
                sf.canvas.drawText(cleanRight, rightX, topY, rp);
            }
        }

        float lineY = 27.5f * s;
        float divW = Math.min(44f * s, (sf.w - padX * 2f) * 0.25f);
        Paint accLine = strokePaint(sf.pal.hasAccent ? sf.pal.accent : sf.pal.inkMuted, Math.max(1f, 0.9f * s));
        sf.canvas.drawLine(padX, lineY, padX + divW, lineY, accLine);
        Paint lineP = strokePaint(sf.pal.border, Math.max(1f, 0.8f * s));
        sf.canvas.drawLine(padX + divW, lineY, sf.w - padX, lineY, lineP);
    }

    /**
     * Draws multi-line ASCII art on a strict monospace character grid with zero per-char String allocations.
     */
    public static void drawAsciiBlock(Canvas c, String[] lines, float x, float topY,
                                      float fontSizePx, float lineHeightPx, float cellW, int color, boolean bold) {
        Paint p = pooledMonoPaint(0, fontSizePx, color, bold, Paint.Align.CENTER);
        for (int row = 0; row < lines.length; row++) {
            String line = lines[row];
            float y = topY + row * lineHeightPx;
            int len = line.length();
            for (int col = 0; col < len; col++) {
                if (line.charAt(col) == ' ') continue;
                c.drawText(line, col, col + 1, x + (col + 0.5f) * cellW, y, p);
            }
        }
    }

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

    public static void drawSegmentedBar(Canvas c, float x, float y, float width, float height,
                                      float fraction, int segments, ThemePalette pal) {
        float gap = Math.max(1.5f, width * 0.012f);
        float segW = (width - gap * (segments - 1)) / segments;
        float clamped = Math.max(0f, Math.min(1f, fraction));
        int active = Math.round(clamped * segments);
        Paint p = TL_FILL.get();
        float r = Math.min(segW, height) * 0.28f;
        for (int i = 0; i < segments; i++) {
            p.setColor(i < active ? pal.accent : pal.levelColors[0]);
            float sx = x + i * (segW + gap);
            c.drawRoundRect(sx, y, sx + segW, y + height, r, r, p);
        }
    }

    public static void drawSparkline(Canvas c, float[] values, float x, float y, float w, float h,
                                     ThemePalette pal, boolean drawLabels) {
        if (values == null || values.length == 0) return;
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float v : values) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        float range = Math.max(0.0001f, max - min);
        if (max - min < 0.0001f) range = 1f;
        int n = values.length;
        float gap = Math.max(2f, w * 0.015f);
        float barW = (w - gap * (n - 1)) / n;
        Paint p = TL_FILL.get();

        for (int i = 0; i < n; i++) {
            float norm = (max - min < 0.0001f) ? 0.5f : (values[i] - min) / range;
            float barH = Math.max(h * 0.14f, norm * h);
            float bx = x + i * (barW + gap);
            float by = y + h - barH;
            int shadeIdx = Math.min(4, Math.max(1, Math.round(norm * 3f) + 1));
            p.setColor(pal.levelColors[shadeIdx]);
            float r = Math.min(barW * 0.35f, 3f);
            c.drawRoundRect(bx, by, bx + barW, y + h, r, r, p);
        }

        if (drawLabels) {
            Paint lp = pooledMonoPaint(2, Math.max(12f, h * 0.28f), pal.inkMuted, false, Paint.Align.LEFT);
            c.drawText(String.format(Locale.US, "%.0f°", min), x, y + h + lp.getTextSize() * 1.15f, lp);
            lp.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.format(Locale.US, "%.0f°", max), x + w, y + h + lp.getTextSize() * 1.15f, lp);
        }
    }

    /**
     * Compact inline Unicode block sparkline for pure-text displays (▁▂▃▄▅▆▇█).
     */
    public static String makeTextSparkline(float[] values, int maxCols) {
        if (values == null || values.length == 0 || maxCols <= 0) return "────────";
        final char[] blocks = { '▁', '▂', '▃', '▄', '▅', '▆', '▇', '█' };
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float v : values) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        float range = max - min;
        int len = Math.min(maxCols, values.length);
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            int idx = (int) Math.floor(i * (values.length / (double) len));
            float norm = range < 1e-6f ? 0.5f : (values[Math.min(values.length - 1, idx)] - min) / range;
            int bi = Math.max(0, Math.min(blocks.length - 1, Math.round(norm * (blocks.length - 1))));
            sb.append(blocks[bi]);
        }
        return sb.toString();
    }

    public static void applyScanlines(Context ctx, Bitmap bmp) {
        if (bmp == null || !Prefs.isScanlines(ctx)) return;
        Canvas c = new Canvas(bmp);
        ThemePalette pal = ThemePalette.resolve(ctx);
        Paint p = strokePaint(pal.isLight ? 0x12000000 : 0x28000000, 1.2f);
        int h = bmp.getHeight();
        int w = bmp.getWidth();
        for (int y = 0; y < h; y += 4) {
            c.drawLine(0, y, w, y, p);
        }
    }

    public static String ellipsize(String text, int maxChars) {
        if (text == null) return "";
        if (text.length() <= maxChars) return text;
        if (maxChars <= 1) return text.substring(0, Math.max(0, maxChars));
        return text.substring(0, maxChars - 1) + "…";
    }
}
