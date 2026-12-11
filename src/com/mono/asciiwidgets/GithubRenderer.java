package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public final class GithubRenderer {

    public static final int MODE_COMPACT = 0; // 2x1
    public static final int MODE_MEDIUM = 1;  // 4x2
    public static final int MODE_LARGE = 2;   // 4x3+

    public static Bitmap render(Context ctx, int dpW, int dpH, int mode) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, 220_000L);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        NetClient.GhData data = NetClient.loadGithub(ctx);
        String userTag = "@" + AsciiDraw.ellipsize(data.username, 14);
        String syncHint = data.isDemo ? "DEMO ↻" : "↻";

        if (mode == MODE_COMPACT || dpH < 95) {
            renderCompact(sf, data, userTag, syncHint);
        } else if (mode == MODE_LARGE || dpH >= 175) {
            renderLarge(sf, data, userTag, syncHint);
        } else {
            renderMedium(sf, data, userTag, syncHint);
        }
        return sf.bitmap;
    }

    private static void renderCompact(AsciiDraw.Surface sf, NetClient.GhData data, String userTag, String syncHint) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 12f * s;

        String shortUser = "@" + AsciiDraw.ellipsize(data.username, 8);
        Paint hp = AsciiDraw.monoPaint(8.8f * s, pal.hasAccent ? pal.accent : pal.inkSecondary, true);
        c.drawText("GH//" + shortUser, padX, 16f * s, hp);

        Paint rp = AsciiDraw.monoPaint(8.3f * s, pal.inkMuted, false);
        rp.setTextAlign(Paint.Align.RIGHT);
        c.drawText(data.total + "·" + data.currentStreak + "d " + syncHint, sf.w - padX, 16f * s, rp);

        // Compute how many weeks fit cleanly across width
        float gridTop = 21f * s;
        float gridBottom = sf.h - 9f * s;
        float availH = Math.max(20f * s, gridBottom - gridTop);
        float availW = sf.w - padX * 2f;

        float cellPitchY = availH / 7f;
        int weeks = Math.max(10, Math.min(26, (int) Math.floor(availW / cellPitchY)));
        drawHeatmapGrid(c, data.days, weeks, padX, gridTop, availW, availH, pal, false);
    }

    private static void renderMedium(AsciiDraw.Surface sf, NetClient.GhData data, String userTag, String syncHint) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        String right = String.format(Locale.US, "%,d CONTRIBS  %s", data.total, syncHint);
        AsciiDraw.drawHeader(sf, "GH // " + userTag, right);

        float leftLabelW = 12f * s;
        float monthY = 40f * s;
        float gridTop = 44f * s;
        float gridBottom = sf.h - 24f * s;
        float availW = sf.w - padX * 2f - leftLabelW;
        float availH = Math.max(35f * s, gridBottom - gridTop);

        float cellPitchY = availH / 7f;
        int weeks = Math.max(14, Math.min(34, (int) Math.floor(availW / (cellPitchY * 0.96f))));

        drawWeekdayLabels(c, padX, gridTop, availH, s, pal);
        drawMonthHeaders(c, data.days, weeks, padX + leftLabelW, monthY, availW, s, pal);
        drawHeatmapGrid(c, data.days, weeks, padX + leftLabelW, gridTop, availW, availH, pal, true);

        // Footer telemetry + ASCII legend
        float footY = sf.h - 9f * s;
        Paint fp = AsciiDraw.monoPaint(8.5f * s, pal.inkSecondary, false);
        String stats = String.format(Locale.US, "+%d TODAY  ·  STRK %dd  ·  MAX %dd",
                data.todayCount, data.currentStreak, data.longestStreak);
        c.drawText(stats, padX, footY, fp);

        drawLegend(c, sf.w - padX, footY, s, pal);
    }

    private static void renderLarge(AsciiDraw.Surface sf, NetClient.GhData data, String userTag, String syncHint) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        String right = String.format(Locale.US, "52W: %,d  %s", data.total, syncHint);
        AsciiDraw.drawHeader(sf, "GH.LOG // " + userTag, right);

        float leftLabelW = 12f * s;
        float monthY = 40f * s;
        float gridTop = 45f * s;
        float availW = sf.w - padX * 2f - leftLabelW;

        // 52 weeks across full width
        int weeks = 52;
        float cellPitch = availW / weeks;
        float gridH = cellPitch * 7f;
        // Clamp if short
        float maxGridH = (sf.h - 76f * s) * 0.62f;
        if (gridH > maxGridH) {
            gridH = Math.max(35f * s, maxGridH);
        }

        drawWeekdayLabels(c, padX, gridTop, gridH, s, pal);
        drawMonthHeaders(c, data.days, weeks, padX + leftLabelW, monthY, availW, s, pal);
        drawHeatmapGrid(c, data.days, weeks, padX + leftLabelW, gridTop, availW, gridH, pal, true);

        // Monthly activity ASCII bar chart section
        float dividerY = gridTop + gridH + 10f * s;
        Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
        dp.setColor(pal.border);
        dp.setStrokeWidth(Math.max(1f, 0.8f * s));
        c.drawLine(padX, dividerY, sf.w - padX, dividerY, dp);

        float barSectionTop = dividerY + 11f * s;
        Paint subP = AsciiDraw.monoPaint(8f * s, pal.inkMuted, true);
        subP.setLetterSpacing(0.08f);
        c.drawText("MONTHLY CADENCE", padX, barSectionTop, subP);
        drawLegend(c, sf.w - padX, barSectionTop, s, pal);

        float chartTop = barSectionTop + 6f * s;
        float footerH = 22f * s;
        float chartH = Math.max(16f * s, sf.h - footerH - chartTop - 8f * s);
        drawMonthlyBars(c, data.days, padX, chartTop, sf.w - padX * 2f, chartH, s, pal);

        // Bottom 4-stat strip
        float footY = sf.h - 8f * s;
        Paint statP = AsciiDraw.monoPaint(8.5f * s, pal.inkPrimary, true);
        int activeDays = 0;
        int peakDay = 0;
        for (NetClient.GhDay d : data.days) {
            if (d.count > 0 || d.level > 0) activeDays++;
            if (d.count > peakDay) peakDay = d.count;
        }
        String strip = String.format(Locale.US,
                "TODAY +%d   STRK %dd   BEST %dd   ACTV %d%%   PEAK %d",
                data.todayCount, data.currentStreak, data.longestStreak,
                data.days.isEmpty() ? 0 : Math.round(activeDays * 100f / data.days.size()),
                peakDay);
        c.drawText(strip, padX, footY, statP);
    }

    private static void drawWeekdayLabels(Canvas c, float x, float top, float gridH, float s, ThemePalette pal) {
        Paint wp = AsciiDraw.monoPaint(7.2f * s, pal.inkMuted, false);
        float rowH = gridH / 7f;
        c.drawText("M", x, top + rowH * 1.75f, wp);
        c.drawText("W", x, top + rowH * 3.75f, wp);
        c.drawText("F", x, top + rowH * 5.75f, wp);
    }

    private static void drawMonthHeaders(Canvas c, List<NetClient.GhDay> days, int weeks,
                                         float x, float baselineY, float w, float s, ThemePalette pal) {
        if (days.isEmpty()) return;
        Paint mp = AsciiDraw.monoPaint(7.5f * s, pal.inkMuted, false);
        Calendar cal = Calendar.getInstance();
        int todayRow = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int usedCells = weeks * 7 - (6 - todayRow);
        int startIdx = Math.max(0, days.size() - usedCells);
        float colW = w / weeks;
        String[] months = { "JAN","FEB","MAR","APR","MAY","JUN","JUL","AUG","SEP","OCT","NOV","DEC" };
        String lastMonth = "";
        float lastLabelX = -999f;

        for (int col = 0; col < weeks; col++) {
            int dayIdx = startIdx + col * 7;
            if (dayIdx >= days.size()) break;
            String dt = days.get(dayIdx).date; // yyyy-MM-dd
            if (dt.length() >= 7) {
                String mm = dt.substring(5, 7);
                if (!mm.equals(lastMonth)) {
                    lastMonth = mm;
                    float lx = x + col * colW;
                    if (lx - lastLabelX >= 22f * s) {
                        try {
                            int mNum = Integer.parseInt(mm) - 1;
                            if (mNum >= 0 && mNum < 12) {
                                c.drawText(months[mNum], lx, baselineY, mp);
                                lastLabelX = lx;
                            }
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
        }
    }

    private static void drawHeatmapGrid(Canvas c, List<NetClient.GhDay> days, int weeks,
                                        float x, float y, float w, float h, ThemePalette pal, boolean preferBlocks) {
        boolean glyphMode = !pal.asciiLevels[4].equals("█");

        float colW = w / weeks;
        float rowH = h / 7f;
        float cellSize = Math.min(colW, rowH) * 0.80f;
        float offsetX = (w - colW * weeks) * 0.5f;

        int totalCells = weeks * 7;
        // Align end of grid to today's day-of-week so column ends neatly
        Calendar cal = Calendar.getInstance();
        int dow = cal.get(Calendar.DAY_OF_WEEK); // Sun=1..Sat=7
        int todayRow = (dow - Calendar.SUNDAY); // 0=Sun..6=Sat
        int trailingEmpty = 6 - todayRow;
        int usedCells = totalCells - trailingEmpty;
        int startIdx = Math.max(0, days.size() - usedCells);

        Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint glyphPaint = AsciiDraw.monoPaint(cellSize * 1.15f, pal.inkPrimary, true);
        glyphPaint.setTextAlign(Paint.Align.CENTER);
        float radius = cellSize * 0.22f;

        for (int col = 0; col < weeks; col++) {
            for (int row = 0; row < 7; row++) {
                int cellIdx = col * 7 + row;
                if (cellIdx >= usedCells) continue;
                int dataIdx = startIdx + cellIdx;
                int level = 0;
                if (dataIdx >= 0 && dataIdx < days.size()) {
                    level = days.get(dataIdx).level;
                }
                float cx = x + offsetX + col * colW + (colW - cellSize) * 0.5f;
                float cy = y + row * rowH + (rowH - cellSize) * 0.5f;

                if (glyphMode && !preferBlocks) {
                    glyphPaint.setColor(level == 0 ? pal.inkMuted : pal.levelColors[level]);
                    String g = pal.asciiLevels[level];
                    c.drawText(g, cx + cellSize * 0.5f, cy + cellSize * 0.85f, glyphPaint);
                } else if (glyphMode && cellSize >= 12f) {
                    // Draw crisp subtle background cell + ASCII char inside for modern hybrid look
                    tilePaint.setColor(pal.bgElevated);
                    c.drawRoundRect(cx, cy, cx + cellSize, cy + cellSize, radius, radius, tilePaint);
                    glyphPaint.setColor(level == 0 ? pal.inkMuted : pal.levelColors[level]);
                    c.drawText(pal.asciiLevels[level], cx + cellSize * 0.5f, cy + cellSize * 0.84f, glyphPaint);
                } else {
                    tilePaint.setColor(pal.levelColors[level]);
                    c.drawRoundRect(cx, cy, cx + cellSize, cy + cellSize, radius, radius, tilePaint);
                }
            }
        }
    }

    private static Context nullSafe() { return null; }

    private static void drawLegend(Canvas c, float rightX, float baselineY, float s, ThemePalette pal) {
        Paint lp = AsciiDraw.monoPaint(7.5f * s, pal.inkMuted, false);
        lp.setTextAlign(Paint.Align.RIGHT);
        String legend = "LESS " + pal.asciiLevels[0] + pal.asciiLevels[1] + pal.asciiLevels[2] + pal.asciiLevels[4] + " MORE";
        c.drawText(legend, rightX, baselineY, lp);
    }

    private static void drawMonthlyBars(Canvas c, List<NetClient.GhDay> days,
                                        float x, float y, float w, float h, float s, ThemePalette pal) {
        int[] buckets = new int[12];
        String[] labels = new String[12];
        Calendar cal = Calendar.getInstance();
        SimpleDateFormat ym = new SimpleDateFormat("yyyy-MM", Locale.US);
        SimpleDateFormat lblFmt = new SimpleDateFormat("MMM", Locale.US);

        cal.add(Calendar.MONTH, -11);
        for (int i = 0; i < 12; i++) {
            String key = ym.format(cal.getTime());
            labels[i] = lblFmt.format(cal.getTime()).substring(0, 1).toUpperCase(Locale.US);
            int sum = 0;
            for (NetClient.GhDay d : days) {
                if (d.date.startsWith(key)) sum += d.count;
            }
            buckets[i] = sum;
            cal.add(Calendar.MONTH, 1);
        }

        int max = 1;
        for (int b : buckets) if (b > max) max = b;

        float labelH = 10f * s;
        float barAreaH = Math.max(8f * s, h - labelH);
        float colW = w / 12f;
        float barW = colW * 0.56f;
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint lp = AsciiDraw.monoPaint(7.5f * s, pal.inkMuted, false);
        lp.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < 12; i++) {
            float norm = buckets[i] / (float) max;
            float bh = Math.max(2f * s, norm * barAreaH);
            float bx = x + i * colW + (colW - barW) * 0.5f;
            float by = y + barAreaH - bh;
            int lvl = buckets[i] == 0 ? 0 : Math.min(4, Math.max(1, Math.round(norm * 3f) + 1));
            bp.setColor(pal.levelColors[lvl]);
            c.drawRoundRect(bx, by, bx + barW, y + barAreaH, 2f * s, 2f * s, bp);
            c.drawText(labels[i], x + i * colW + colW * 0.5f, y + barAreaH + labelH * 0.9f, lp);
        }
    }

    private static final int[] GH_FRAME_IDS = { R.id.gh_f0, R.id.gh_f1, R.id.gh_f2, R.id.gh_f3 };

    /**
     * Binds 4 ultra-lightweight transparent twinkle overlays highlighting sparse active commit cells.
     * Auto-pauses cleanly when SCREEN_OFF or ALIVE is disabled.
     */
    public static void bindTwinkle(Context ctx, RemoteViews rv, int dpW, int dpH, int mode) {
        boolean active = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        rv.setViewVisibility(R.id.gh_flipper, active ? View.VISIBLE : View.GONE);
        if (!active) return;

        NetClient.GhData data = NetClient.loadGithub(ctx);
        ThemePalette pal = ThemePalette.resolve(ctx);
        for (int f = 0; f < GH_FRAME_IDS.length; f++) {
            rv.setImageViewBitmap(GH_FRAME_IDS[f], renderTwinkleOverlay(ctx, dpW, dpH, mode, f, data, pal));
        }
    }

    private static Bitmap renderTwinkleOverlay(Context ctx, int dpW, int dpH, int mode, int phaseIdx,
                                               NetClient.GhData data, ThemePalette pal) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.25f, Math.min(density, 2.25f));
        int w = Math.max(120, Math.round(dpW * s));
        int h = Math.max(64, Math.round(dpH * s));
        long maxPx = 18_000L;
        long pixels = (long) w * h;
        if (pixels > maxPx) {
            float factor = (float) Math.sqrt(maxPx / (double) pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        if (mode == MODE_COMPACT || dpH < 95) {
            float padX = 12f * s;
            float gridTop = 21f * s;
            float gridBottom = h - 9f * s;
            float availH = Math.max(20f * s, gridBottom - gridTop);
            float availW = w - padX * 2f;
            float cellPitchY = availH / 7f;
            int weeks = Math.max(10, Math.min(26, (int) Math.floor(availW / cellPitchY)));
            drawHeatmapTwinkle(c, data.days, weeks, padX, gridTop, availW, availH, pal, phaseIdx);
        } else if (mode == MODE_LARGE || dpH >= 175) {
            float padX = 16f * s;
            float leftLabelW = 12f * s;
            float gridTop = 45f * s;
            float availW = w - padX * 2f - leftLabelW;
            int weeks = 52;
            float cellPitch = availW / weeks;
            float gridH = cellPitch * 7f;
            float maxGridH = (h - 76f * s) * 0.62f;
            if (gridH > maxGridH) gridH = Math.max(35f * s, maxGridH);
            drawHeatmapTwinkle(c, data.days, weeks, padX + leftLabelW, gridTop, availW, gridH, pal, phaseIdx);
        } else {
            float padX = 16f * s;
            float leftLabelW = 12f * s;
            float gridTop = 44f * s;
            float gridBottom = h - 24f * s;
            float availW = w - padX * 2f - leftLabelW;
            float availH = Math.max(35f * s, gridBottom - gridTop);
            float cellPitchY = availH / 7f;
            int weeks = Math.max(14, Math.min(34, (int) Math.floor(availW / (cellPitchY * 0.96f))));
            drawHeatmapTwinkle(c, data.days, weeks, padX + leftLabelW, gridTop, availW, availH, pal, phaseIdx);
        }
        return bmp;
    }

    private static void drawHeatmapTwinkle(Canvas c, List<NetClient.GhDay> days, int weeks,
                                           float x, float y, float w, float h, ThemePalette pal, int phaseIdx) {
        float colW = w / weeks;
        float rowH = h / 7f;
        float cellSize = Math.min(colW, rowH) * 0.80f;
        float offsetX = (w - colW * weeks) * 0.5f;

        int totalCells = weeks * 7;
        Calendar cal = Calendar.getInstance();
        int todayRow = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY);
        int usedCells = totalCells - (6 - todayRow);
        int startIdx = Math.max(0, days.size() - usedCells);

        int baseGlow = pal.hasAccent ? pal.inkPrimary : (pal.isLight ? 0xFF09090B : 0xFFFFFFFF);
        int softGlow = (0x99 << 24) | (baseGlow & 0x00FFFFFF);
        Paint glowP = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowP.setColor(softGlow);
        float radius = cellSize * 0.22f;

        for (int col = 0; col < weeks; col++) {
            for (int row = 0; row < 7; row++) {
                int cellIdx = col * 7 + row;
                if (cellIdx >= usedCells) continue;
                int dataIdx = startIdx + cellIdx;
                int level = (dataIdx >= 0 && dataIdx < days.size()) ? days.get(dataIdx).level : 0;
                if (level <= 0) continue;

                // ~25% of active commits twinkle smoothly across the 4 frames
                int bucket = ((col * 17 + row * 31 + level * 7) & 0x7fffffff) % 4;
                if (bucket != phaseIdx) continue;

                float cx = x + offsetX + col * colW + (colW - cellSize) * 0.5f;
                float cy = y + row * rowH + (rowH - cellSize) * 0.5f;
                c.drawRoundRect(cx, cy, cx + cellSize, cy + cellSize, radius, radius, glowP);
            }
        }
    }
}
