package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Self-contained bitmap ingestion (Gallery URI + EXIF orientation), multi-slot persistence (4 slots),
 * unsharp high-detail ASCII mosaic rendering (1:1 Color / Mono / Accent), and starry-sky shimmer.
 */
public final class PhotoProcessor {

    // Visually density-sorted character ramps for crisp high-detail tonal gradients
    private static final String RAMP_MED = " .'`^,:;!~+-=?*#%$&W@";
    private static final String RAMP_ULTRA = " .'`^\",:;!i><~+_-?][}{1)(|/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$";

    // 6-phase starry-sky twinkle wave: smooth glow brighter then slightly dimmer back to baseline
    private static final float[] STAR_WAVE = { 0.0f, 0.28f, 0.52f, 0.18f, -0.32f, -0.15f };

    private PhotoProcessor() {}

    public static String slotKey(int slot) {
        return "photo_slot_" + (Math.abs(slot) % Prefs.PHOTO_SLOT_COUNT);
    }

    public static File getSlotFile(Context ctx, int slot) {
        return new File(ctx.getFilesDir(), slotKey(slot) + ".jpg");
    }

    public static boolean hasCustomPhoto(Context ctx, int slot) {
        File f = getSlotFile(ctx, slot);
        return f.exists() && f.length() > 128L;
    }

    public static int countCustomPhotos(Context ctx) {
        int n = 0;
        for (int i = 0; i < Prefs.PHOTO_SLOT_COUNT; i++) {
            if (hasCustomPhoto(ctx, i)) n++;
        }
        return n;
    }

    public static int nextFilledSlot(Context ctx, int currentSlot) {
        List<Integer> filled = new ArrayList<>(Prefs.PHOTO_SLOT_COUNT);
        for (int i = 0; i < Prefs.PHOTO_SLOT_COUNT; i++) {
            if (hasCustomPhoto(ctx, i)) filled.add(i);
        }
        if (filled.isEmpty()) return Math.abs(currentSlot) % Prefs.PHOTO_SLOT_COUNT;
        if (filled.size() == 1) return filled.get(0);
        for (int i = 0; i < filled.size(); i++) {
            if (filled.get(i) > currentSlot) return filled.get(i);
        }
        return filled.get(0);
    }

    public static boolean clearPhoto(Context ctx, int slot) {
        File f = getSlotFile(ctx, slot);
        return !f.exists() || f.delete();
    }

    /**
     * Imports a user-selected Gallery URI, downsamples safely to <= 540px,
     * fixes EXIF rotation, and saves cleanly into the requested slot (0..3).
     */
    public static boolean importFromUri(Context ctx, Uri uri, int slot) {
        if (uri == null) return false;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null) return false;
            BitmapFactory.decodeStream(is, null, bounds);
        } catch (Throwable t) {
            return false;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

        int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        while (maxDim / sample > 640) sample <<= 1;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null) return false;
            decoded = BitmapFactory.decodeStream(is, null, opts);
        } catch (Throwable t) {
            return false;
        }
        if (decoded == null) return false;

        int rotDeg = 0;
        boolean flipH = false;
        try (InputStream exifIn = ctx.getContentResolver().openInputStream(uri)) {
            if (exifIn != null) {
                ExifInterface exif = new ExifInterface(exifIn);
                int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (ori == ExifInterface.ORIENTATION_ROTATE_90) rotDeg = 90;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rotDeg = 180;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rotDeg = 270;
                else if (ori == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) flipH = true;
            }
        } catch (Throwable ignored) {}

        Bitmap oriented = decoded;
        if (rotDeg != 0 || flipH || Math.max(decoded.getWidth(), decoded.getHeight()) > 520) {
            Matrix mx = new Matrix();
            if (flipH) mx.postScale(-1f, 1f);
            if (rotDeg != 0) mx.postRotate(rotDeg);
            float scale = Math.min(1f, 520f / Math.max(decoded.getWidth(), decoded.getHeight()));
            if (scale < 1f) mx.postScale(scale, scale);
            try {
                Bitmap b2 = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), mx, true);
                if (b2 != decoded) {
                    decoded.recycle();
                    oriented = b2;
                }
            } catch (Throwable ignored) {}
        }

        try {
            File out = getSlotFile(ctx, slot);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                return oriented.compress(Bitmap.CompressFormat.JPEG, 94, fos);
            }
        } catch (Throwable t) {
            return false;
        } finally {
            if (!oriented.isRecycled()) oriented.recycle();
        }
    }

    public static Bitmap loadSource(Context ctx, int slot) {
        File f = getSlotFile(ctx, slot);
        if (f.exists() && f.length() > 128L) {
            try {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
                if (b != null && b.getWidth() > 4 && b.getHeight() > 4) {
                    return b;
                }
            } catch (Throwable ignored) {}
        }
        return generateFallbackArt(slot);
    }

    /** High-contrast scenic fallback art per slot so every slot looks distinct immediately. */
    private static Bitmap generateFallbackArt(int slot) {
        int w = 260;
        int h = 260;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int sIdx = Math.abs(slot) % Prefs.PHOTO_SLOT_COUNT;

        int[][] skies = {
            { 0xFF141E30, 0xFF355C7D, 0xFFF67280, 0xFFF8B195 },
            { 0xFF0F2027, 0xFF203A43, 0xFF2C5364, 0xFF4ADE80 },
            { 0xFF1A0B2E, 0xFF4A154B, 0xFFFF006E, 0xFFFFBE0B },
            { 0xFF090D16, 0xFF1D3557, 0xFF457B9D, 0xFFA8DADC }
        };
        int[] pal = skies[sIdx];

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(0, 0, 0, h, pal,
                new float[] { 0f, 0.42f, 0.72f, 1f }, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, bg);

        Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
        sun.setShader(new LinearGradient(0, 30, 0, 145, pal[3], pal[2], Shader.TileMode.CLAMP));
        c.drawCircle(w * (0.48f + sIdx * 0.04f), h * 0.39f, 50f, sun);

        Paint m1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        m1.setColor(0xFF1E1436);
        Path p1 = new Path();
        p1.moveTo(0, h);
        p1.lineTo(0, h * 0.68f);
        p1.lineTo(w * 0.28f, h * 0.46f);
        p1.lineTo(w * 0.56f, h * 0.64f);
        p1.lineTo(w * 0.84f, h * 0.40f);
        p1.lineTo(w, h * 0.58f);
        p1.lineTo(w, h);
        p1.close();
        c.drawPath(p1, m1);

        Paint m2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        m2.setColor(0xFF0B0A16);
        Path p2 = new Path();
        p2.moveTo(0, h);
        p2.lineTo(0, h * 0.78f);
        p2.lineTo(w * 0.36f, h * 0.63f);
        p2.lineTo(w * 0.68f, h * 0.79f);
        p2.lineTo(w, h * 0.67f);
        p2.lineTo(w, h);
        p2.close();
        c.drawPath(p2, m2);

        Paint cyan = new Paint(Paint.ANTI_ALIAS_FLAG);
        cyan.setColor(pal[3]);
        cyan.setStrokeWidth(2.4f);
        for (int y = (int) (h * 0.79f); y < h; y += 11) {
            c.drawLine(0, y, w, y, cyan);
        }
        return bmp;
    }

    private static Bitmap fitToGrid(Bitmap src, int targetCols, int targetRows, float aspectRatio) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        float targetRatio = (targetCols * aspectRatio) / Math.max(1f, (float) targetRows);
        float srcRatio = sw / Math.max(1f, (float) sh);

        int cropW = sw;
        int cropH = sh;
        int cropX = 0;
        int cropY = 0;
        if (srcRatio > targetRatio) {
            cropW = Math.max(1, Math.round(sh * targetRatio));
            cropX = (sw - cropW) / 2;
        } else if (srcRatio < targetRatio) {
            cropH = Math.max(1, Math.round(sw / targetRatio));
            cropY = (sh - cropH) / 2;
        }

        Bitmap cropped = Bitmap.createBitmap(src, cropX, cropY, cropW, cropH);
        Bitmap scaled = Bitmap.createScaledBitmap(cropped, Math.max(2, targetCols), Math.max(2, targetRows), true);
        if (cropped != src && cropped != scaled) cropped.recycle();
        return scaled;
    }

    /**
     * Renders Photo -> High-Detail ASCII Art with unsharp edge sharpening,
     * 1:1 original photo colors / Monochrome / Active Accent, and starry-sky shimmer.
     */
    public static void drawPhotoAscii(AsciiDraw.Surface sf, Context ctx, int slot, int frameIdx) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        int useSlot = Math.abs(slot) % Prefs.PHOTO_SLOT_COUNT;
        int colorMode = Prefs.getPhotoAsciiMode(ctx);
        int density = Prefs.getPhotoAsciiDensity(ctx);
        int contrastIdx = Prefs.getPhotoAsciiContrast(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        boolean hasPhoto = hasCustomPhoto(ctx, useSlot);

        String[] modeNames = { "1:1", "MONO", "ACC" };
        if (!clean) {
            String left = (hasPhoto ? "PIC#" + (useSlot + 1) : "DEMO#" + (useSlot + 1)) + " · " + modeNames[colorMode];
            String right = frameIdx >= 0 ? (((frameIdx & 1) == 0) ? "[*]" : "[.]") : "MODE ↻";
            AsciiDraw.drawTuiFrame(sf, left, right);
        }

        float padX = (clean ? 5f : 10f) * s;
        float topY = (clean ? 5f : 22f) * s;
        float botY = clean ? 5f * s : 9f * s;
        float innerW = Math.max(60f * s, sf.w - padX * 2f);
        float innerH = Math.max(40f * s, sf.h - topY - botY);

        // Higher-detail grid counts per density preset
        int[] baseCols = { 34, 48, 66 };
        float cellAspect = 0.56f;
        int cols = Math.max(24, Math.round(baseCols[density] * Math.min(1.55f, innerW / Math.max(1f, innerH))));
        cols = Math.min(92, Math.max(24, cols));
        float cellW = innerW / cols;
        float lineH = Math.max(3.4f, cellW / cellAspect);
        int rows = Math.max(10, Math.min(62, (int) Math.floor(innerH / lineH)));

        float fontSize = Math.min(cellW / cellAspect, innerH / (rows * 1.01f)) * 1.08f;
        cellW = fontSize * cellAspect;
        lineH = fontSize * 1.02f;
        cols = Math.max(20, Math.min(94, (int) Math.floor(innerW / cellW)));
        rows = Math.max(10, Math.min(64, (int) Math.floor(innerH / lineH)));

        float gridW = cols * cellW;
        float gridH = rows * lineH;
        float startX = (sf.w - gridW) * 0.5f;
        float startY = topY + (innerH - gridH) * 0.5f + lineH * 0.78f;

        Bitmap src = loadSource(ctx, useSlot);
        Bitmap gridBmp = fitToGrid(src, cols, rows, cellW / lineH);
        int[] px = new int[cols * rows];
        gridBmp.getPixels(px, 0, cols, 0, 0, cols, rows);
        gridBmp.recycle();
        src.recycle();

        // Precompute raw luminance grid
        float[] rawLum = new float[cols * rows];
        for (int i = 0; i < px.length; i++) {
            int argb = px[i];
            rawLum[i] = (0.2126f * Color.red(argb) + 0.7152f * Color.green(argb) + 0.0722f * Color.blue(argb)) / 255f;
        }

        // Unsharp edge-detail sharpening so facial features, foliage & object outlines stay crisp
        float sharpGain = (density == 2) ? 0.55f : 0.40f;
        float[] sharpLum = new float[cols * rows];
        for (int r = 0; r < rows; r++) {
            int rm = Math.max(0, r - 1);
            int rp = Math.min(rows - 1, r + 1);
            for (int col = 0; col < cols; col++) {
                int cm = Math.max(0, col - 1);
                int cp = Math.min(cols - 1, col + 1);
                int idx = r * cols + col;
                float avg4 = (rawLum[rm * cols + col] + rawLum[rp * cols + col]
                        + rawLum[r * cols + cm] + rawLum[r * cols + cp]) * 0.25f;
                float l = rawLum[idx] + sharpGain * (rawLum[idx] - avg4);
                sharpLum[idx] = Math.max(0f, Math.min(1f, l));
            }
        }

        float contrast = (contrastIdx == 0) ? 1.05f : (contrastIdx == 1 ? 1.32f : 1.62f);
        String ramp = (density == 2) ? RAMP_ULTRA : RAMP_MED;
        int rampLen = ramp.length();

        Paint p = AsciiDraw.pooledMonoPaint(0, fontSize, pal.inkPrimary, density == 0, Paint.Align.CENTER);
        char[] chBuf = new char[1];

        for (int r = 0; r < rows; r++) {
            float y = startY + r * lineH;
            for (int col = 0; col < cols; col++) {
                int pos = r * cols + col;
                int argb = px[pos];
                int rr = Color.red(argb);
                int gg = Color.green(argb);
                int bb = Color.blue(argb);

                float lum = Math.max(0f, Math.min(1f, (sharpLum[pos] - 0.5f) * contrast + 0.5f));
                if (pal.isLight) {
                    lum = 1f - lum;
                }
                int idx = Math.min(rampLen - 1, Math.max(0, Math.round(lum * (rampLen - 1))));
                char ch = ramp.charAt(idx);
                if (ch == ' ') continue;

                int drawColor;
                if (colorMode == Prefs.PHOTO_COLOR_1TO1) {
                    if (!pal.isLight) {
                        float lift = 0.20f + 0.80f * lum;
                        int nr = Math.min(255, Math.round(rr * 0.88f + 255f * 0.12f * lift));
                        int ng = Math.min(255, Math.round(gg * 0.88f + 255f * 0.12f * lift));
                        int nb = Math.min(255, Math.round(bb * 0.88f + 255f * 0.12f * lift));
                        drawColor = Color.rgb(nr, ng, nb);
                    } else {
                        drawColor = Color.rgb(Math.round(rr * 0.84f), Math.round(gg * 0.84f), Math.round(bb * 0.84f));
                    }
                } else if (colorMode == Prefs.PHOTO_COLOR_ACCENT) {
                    int baseAcc = pal.hasAccent ? pal.accent : pal.inkPrimary;
                    int lowTone = pal.isLight ? pal.inkMuted : ThemePalette.mixColor(pal.bg, baseAcc, 0.28f);
                    drawColor = ThemePalette.mixColor(lowTone, lum > 0.84f ? pal.inkPrimary : baseAcc, Math.min(1f, lum * 1.15f));
                } else {
                    int shade = Math.min(4, Math.max(0, Math.round(lum * 4f)));
                    drawColor = pal.isLight ? ThemePalette.mixColor(0xFF9CA3AF, 0xFF09090B, lum)
                            : ThemePalette.mixColor(0xFF3F3F46, 0xFFFAFAFA, lum);
                    if (shade >= 4) drawColor = pal.isLight ? 0xFF09090B : 0xFFFAFAFA;
                }

                drawColor = applyStarTwinkle(drawColor, col, r, frameIdx, pal, colorMode);

                p.setColor(drawColor);
                chBuf[0] = ch;
                c.drawText(chBuf, 0, 1, startX + (col + 0.5f) * cellW, y, p);
            }
        }
    }

    private static int applyStarTwinkle(int baseColor, int col, int row, int frameIdx, ThemePalette pal, int colorMode) {
        if (frameIdx < 0) return baseColor;
        int hash = ((col * 73856093) ^ (row * 19349663) ^ ((col + row) * 83492791)) & 0x7fffffff;
        if ((hash % 11) >= 6) return baseColor;
        int phase = (frameIdx + (hash % 6)) % 6;
        float delta = STAR_WAVE[phase];
        if (delta > 0f) {
            int spark = pal.isLight ? 0xFF09090B
                    : (colorMode == Prefs.PHOTO_COLOR_ACCENT && pal.hasAccent && (hash % 3 == 0) ? pal.accent : 0xFFFFFFFF);
            return ThemePalette.mixColor(baseColor, spark, delta);
        } else if (delta < 0f) {
            int dimTarget = pal.isLight ? 0xFFF4F4F5 : 0xFF09090B;
            return ThemePalette.mixColor(baseColor, dimTarget, -delta);
        }
        return baseColor;
    }
}
