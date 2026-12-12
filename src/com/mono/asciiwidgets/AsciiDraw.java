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
                arr[i] = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
                arr[i].setHinting(Paint.HINTING_ON);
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

    private static final ThreadLocal<Long> FRAME_CAP = new ThreadLocal<>();

    public static void setFrameCap(long maxPixels) {
        FRAME_CAP.set(maxPixels);
    }

    public static void clearFrameCap() {
        FRAME_CAP.remove();
    }

    public static long getFrameCap(long defaultCap) {
        Long cap = FRAME_CAP.get();
        return cap != null ? cap : defaultCap;
    }

    public static Surface create(Context ctx, int dpWidth, int dpHeight) {
        Long cap = FRAME_CAP.get();
        return createCapped(ctx, dpWidth, dpHeight, cap != null ? cap : 520_000L);
    }

    public static Surface createCapped(Context ctx, int dpWidth, int dpHeight, long maxPixels) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.6f, Math.min(density, 2.75f));
        int pxW = Math.max(160, Math.round(dpWidth * s));
        int pxH = Math.max(84, Math.round(dpHeight * s));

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
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        p.setHinting(Paint.HINTING_ON);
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
            Paint rp = pooledMonoPaint(1, 9.0f * s, sf.pal.inkMuted, false, Paint.Align.RIGHT);
            rp.setLetterSpacing(0.04f);
            sf.canvas.drawText(rightTag, sf.w - padX, topY, rp);
        }

        float lineY = 27.5f * s;
        float divW = Math.min(44f * s, (sf.w - padX * 2f) * 0.25f);
        Paint accLine = strokePaint(sf.pal.hasAccent ? sf.pal.accent : sf.pal.inkMuted, Math.max(1f, 0.9f * s));
        sf.canvas.drawLine(padX, lineY, padX + divW, lineY, accLine);
        Paint lineP = strokePaint(sf.pal.border, Math.max(1f, 0.8f * s));
        sf.canvas.drawLine(padX + divW, lineY, sf.w - padX, lineY, lineP);
    }

    /**
     * Unified borderless-edge TUI title rail:
     * ▍ [ TITLE ] ─────────────────── [ TAG ]
     * Safely inset from launcher rounded corners so lines are never clipped.
     */
    public static void drawTuiFrame(Surface sf, String titleLeft, String tagRight) {
        float s = sf.s;
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;

        float padX = 14f * s;
        float topY = 19.5f * s;
        float rightEdge = sf.w - padX;

        // Crisp accent bar before [ TITLE ]
        RectF barR = TL_RECT.get();
        barR.set(padX, topY - 7.5f * s, padX + 2.4f * s, topY + 0.5f * s);
        c.drawRoundRect(barR, 1.2f * s, 1.2f * s, fillPaint(pal.hasAccent ? pal.accent : pal.inkPrimary));

        Paint brkP = pooledMonoPaint(0, 8.2f * s, pal.inkMuted, true, Paint.Align.LEFT);
        Paint ttlP = pooledMonoPaint(1, 8.2f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true, Paint.Align.LEFT);
        ttlP.setLetterSpacing(0.05f);

        String leftText = (titleLeft == null) ? "" : titleLeft;
        float lx = padX + 5.5f * s;
        float lbW = brkP.measureText("[");
        float ltW = ttlP.measureText(leftText);
        float rbW = brkP.measureText("]");
        float leftEnd = lx + lbW + 1.5f * s + ltW + 1.5f * s + rbW;

        c.drawText("[", lx, topY, brkP);
        c.drawText(leftText, lx + lbW + 1.5f * s, topY, ttlP);
        c.drawText("]", lx + lbW + 1.5f * s + ltW + 1.5f * s, topY, brkP);

        float rxStart = rightEdge;
        if (tagRight != null && !tagRight.isEmpty()) {
            Paint tagP = pooledMonoPaint(2, 7.6f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            tagP.setLetterSpacing(0.03f);
            float tgW = tagP.measureText(tagRight);
            float totalRW = lbW + 1.5f * s + tgW + 1.5f * s + rbW;
            float rx = rightEdge - totalRW;
            if (rx > leftEnd + 8f * s) {
                c.drawText("[", rx, topY, brkP);
                c.drawText(tagRight, rx + lbW + 1.5f * s, topY, tagP);
                c.drawText("]", rx + lbW + 1.5f * s + tgW + 1.5f * s, topY, brkP);
                rxStart = rx;
            }
        }

        // Subtle connecting TUI rail between [ TITLE ] and [ TAG ] (never touches outer corners)
        float railL = leftEnd + 5f * s;
        float railR = rxStart - 5f * s;
        float railY = topY - 3.0f * s;
        if (railR - railL >= 8f * s) {
            float segAcc = Math.min(18f * s, (railR - railL) * 0.25f);
            if (pal.hasAccent) {
                c.drawLine(railL, railY, railL + segAcc, railY, strokePaint(pal.accentSoft, Math.max(1f, 0.8f * s)));
                c.drawLine(railL + segAcc, railY, railR, railY, strokePaint(pal.border, Math.max(1f, 0.7f * s)));
            } else {
                c.drawLine(railL, railY, railR, railY, strokePaint(pal.border, Math.max(1f, 0.7f * s)));
            }
        }
    }

    // 3x5 bitmask patterns (row 0 = top 3 bits) for tty-clock block digits
    private static final int[] BLOCK_DIGITS = {
        0b111_101_101_101_111, // 0
        0b010_110_010_010_111, // 1
        0b111_001_111_100_111, // 2
        0b111_001_111_001_111, // 3
        0b101_101_111_001_001, // 4
        0b111_100_111_001_111, // 5
        0b111_100_111_101_111, // 6
        0b111_001_001_010_010, // 7
        0b111_101_111_101_111, // 8
        0b111_101_111_001_111  // 9
    };

    /**
     * Draws tty-clock style 3x5 block-matrix digits centered at (centerX, centerY) scaled cleanly inside maxW x maxH.
     */
    public static void drawBlockTime(Canvas c, String text, float centerX, float centerY,
                                     float maxW, float maxH, int onColor, int colonColor, int offColor) {
        if (text == null || text.isEmpty()) return;
        int totalCols = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            totalCols += (ch == ':') ? 1 : 3;
            if (i < text.length() - 1) totalCols += 1; // 1-unit char spacing
        }
        if (totalCols <= 0) return;

        float unitW = maxW / totalCols;
        float unitH = maxH / 5f;
        float cell = Math.max(2f, Math.min(unitW, unitH));
        float gap = Math.max(0.8f, cell * 0.16f);
        float block = cell - gap;
        float corner = Math.max(0.6f, block * 0.14f);

        float drawW = totalCols * cell - gap;
        float drawH = 5f * cell - gap;
        float startX = centerX - drawW * 0.5f;
        float startY = centerY - drawH * 0.5f;

        Paint p = TL_FILL.get();
        RectF br = TL_RECT.get();
        int colCursor = 0;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == ':') {
                for (int r = 0; r < 5; r++) {
                    boolean lit = (r == 1 || r == 3);
                    if (!lit && offColor == 0) continue;
                    p.setColor(lit ? colonColor : offColor);
                    float bx = startX + colCursor * cell;
                    float by = startY + r * cell;
                    br.set(bx, by, bx + block, by + block);
                    c.drawRoundRect(br, corner, corner, p);
                }
                colCursor += 2;
            } else if (ch >= '0' && ch <= '9') {
                int mask = BLOCK_DIGITS[ch - '0'];
                for (int r = 0; r < 5; r++) {
                    for (int col = 0; col < 3; col++) {
                        int bit = (4 - r) * 3 + (2 - col);
                        boolean lit = ((mask >> bit) & 1) == 1;
                        if (!lit && offColor == 0) continue;
                        p.setColor(lit ? onColor : offColor);
                        float bx = startX + (colCursor + col) * cell;
                        float by = startY + r * cell;
                        br.set(bx, by, bx + block, by + block);
                        c.drawRoundRect(br, corner, corner, p);
                    }
                }
                colCursor += 4;
            } else {
                if (ch == '-' && onColor != 0) {
                    for (int col = 0; col < 3; col++) {
                        p.setColor(onColor);
                        float bx = startX + (colCursor + col) * cell;
                        float by = startY + 2 * cell;
                        br.set(bx, by, bx + block, by + block);
                        c.drawRoundRect(br, corner, corner, p);
                    }
                }
                colCursor += 4;
            }
        }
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
