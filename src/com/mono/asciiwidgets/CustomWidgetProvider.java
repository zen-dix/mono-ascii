package com.mono.asciiwidgets;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.widget.RemoteViews;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Renders user-constructed TUI widgets built from CustomWidgetSpec blocks.
 */
public class CustomWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 150; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        CustomWidgetSpec spec = CustomWidgetSpec.load(ctx);
        if (spec.tapAction == CustomWidgetSpec.TAP_CONSTRUCTOR) {
            Intent ei = new Intent(ctx, WidgetBuilderActivity.class);
            ei.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                    ctx, appWidgetId * 10 + 9, ei,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
    }

    @Override
    protected boolean needsNetworkRefresh(Context ctx, boolean explicitRefresh) {
        return explicitRefresh;
    }

    @Override
    protected void performNetworkFetch(Context ctx) {
        CustomWidgetSpec spec = CustomWidgetSpec.load(ctx);
        for (CustomWidgetSpec.Block b : spec.blocks) {
            if (CustomWidgetSpec.TYPE_WEATHER.equals(b.type) || (CustomWidgetSpec.TYPE_SPARK.equals(b.type) && (b.paramB % 3) == 0)) {
                NetClient.fetchWeather(ctx);
            } else if (CustomWidgetSpec.TYPE_GITHUB.equals(b.type)) {
                NetClient.fetchGithubContributions(ctx, Prefs.getGithubUser(ctx));
            } else if (CustomWidgetSpec.TYPE_CRYPTO.equals(b.type) || (CustomWidgetSpec.TYPE_SPARK.equals(b.type) && (b.paramB % 3) == 1)) {
                NetClient.fetchCrypto(ctx);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, frameIdx);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        return renderSpec(ctx, CustomWidgetSpec.load(ctx), dpW, dpH, frameIdx);
    }

    public static Bitmap renderSpec(Context ctx, CustomWidgetSpec spec, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        boolean clean = Prefs.isCleanArt(ctx) || !spec.showFrame;
        int accentCol = (spec.colorMode == CustomWidgetSpec.COLOR_MONO)
                ? pal.inkPrimary
                : (pal.hasAccent ? pal.accent : pal.inkPrimary);
        int frameCol = spec.frameColor != 0
                ? spec.frameColor
                : (spec.colorMode == CustomWidgetSpec.COLOR_ACCENT ? accentCol : pal.border);
        int headerCol = spec.frameColor != 0 ? spec.frameColor : accentCol;

        // Outer frame / custom border styles
        if (spec.showFrame) {
            drawCustomBorder(sf, spec, frameCol);
            if (!clean) {
                String hdrLeft = (spec.title == null || spec.title.trim().isEmpty())
                        ? "CUSTOM // TUI"
                        : AsciiDraw.ellipsize(spec.title.trim().toUpperCase(Locale.US), 20);
                String hdrRight = spec.rightTag == null ? "" : spec.rightTag.trim();
                if (frameIdx >= 0 && !hdrRight.isEmpty()) {
                    hdrRight = hdrRight + ((frameIdx & 1) == 0 ? " *" : " :");
                }
                Paint lp = AsciiDraw.pooledMonoPaint(0, 7.6f * s, headerCol, true, Paint.Align.LEFT);
                c.drawText(hdrLeft, 13f * s, 17f * s, lp);
                if (!hdrRight.isEmpty()) {
                    Paint rp = AsciiDraw.pooledMonoPaint(1, 7.3f * s, pal.inkMuted, false, Paint.Align.RIGHT);
                    c.drawText(AsciiDraw.ellipsize(hdrRight, 14), sf.w - 13f * s, 17f * s, rp);
                }
                Paint sep = AsciiDraw.strokePaint(frameCol, Math.max(1f, 0.7f * s));
                c.drawLine(12f * s, 21f * s, sf.w - 12f * s, 21f * s, sep);
            }
        }

        float padX = (clean ? 10f : 13f) * s;
        float topY = (spec.showFrame && !clean) ? 25f * s : 10f * s;
        float botY = sf.h - (clean ? 8f : 10f) * s;
        float availW = Math.max(40f * s, sf.w - padX * 2f);
        float availH = Math.max(24f * s, botY - topY);

        if (spec.blocks.isEmpty()) {
            Paint ep = AsciiDraw.pooledMonoPaint(0, 10f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText("[ EMPTY CONSTRUCTOR · ADD BLOCKS ]", sf.w * 0.5f, sf.h * 0.54f, ep);
            return sf.bitmap;
        }

        // Group blocks into visual rows (two adjacent HALF blocks share 1 row)
        List<CustomWidgetSpec.Block[]> rows = new ArrayList<>();
        for (int i = 0; i < spec.blocks.size(); i++) {
            CustomWidgetSpec.Block cur = spec.blocks.get(i);
            if (cur.width == CustomWidgetSpec.WIDTH_HALF && i + 1 < spec.blocks.size()
                    && spec.blocks.get(i + 1).width == CustomWidgetSpec.WIDTH_HALF) {
                rows.add(new CustomWidgetSpec.Block[] { cur, spec.blocks.get(i + 1) });
                i++;
            } else {
                rows.add(new CustomWidgetSpec.Block[] { cur });
            }
        }

        float totalWeight = 0f;
        float[] rowWeights = new float[rows.size()];
        for (int r = 0; r < rows.size(); r++) {
            float wMax = 0.5f;
            for (CustomWidgetSpec.Block b : rows.get(r)) {
                wMax = Math.max(wMax, weightFor(b));
            }
            rowWeights[r] = wMax;
            totalWeight += wMax;
        }

        float rowGap = (rows.size() > 4 ? 3.5f : 5.5f) * s;
        float netH = Math.max(16f * s, availH - rowGap * Math.max(0, rows.size() - 1));
        float colGap = 8f * s;
        float curY = topY;

        for (int r = 0; r < rows.size(); r++) {
            float rh = netH * (rowWeights[r] / Math.max(0.1f, totalWeight));
            CustomWidgetSpec.Block[] row = rows.get(r);
            if (row.length == 2) {
                float hw = (availW - colGap) * 0.5f;
                renderBlock(ctx, sf, spec, row[0], padX, curY, hw, rh, accentCol, frameIdx);
                Paint div = AsciiDraw.strokePaint(pal.border, Math.max(0.8f, 0.6f * s));
                c.drawLine(padX + hw + colGap * 0.5f, curY + 2f * s,
                        padX + hw + colGap * 0.5f, curY + rh - 2f * s, div);
                renderBlock(ctx, sf, spec, row[1], padX + hw + colGap, curY, hw, rh, accentCol, frameIdx);
            } else if (row[0].width == CustomWidgetSpec.WIDTH_HALF) {
                float hw = (availW - colGap) * 0.5f;
                renderBlock(ctx, sf, spec, row[0], padX, curY, hw, rh, accentCol, frameIdx);
            } else {
                renderBlock(ctx, sf, spec, row[0], padX, curY, availW, rh, accentCol, frameIdx);
            }
            curY += rh + rowGap;
        }
        return sf.bitmap;
    }

    private static void drawCustomBorder(AsciiDraw.Surface sf, CustomWidgetSpec spec, int borderCol) {
        if (spec.borderStyle == CustomWidgetSpec.BORDER_NONE) return;
        float s = sf.s;
        Canvas c = sf.canvas;
        Paint p = AsciiDraw.strokePaint(borderCol, Math.max(1f, 0.95f * s));
        RectF rect = new RectF(4f * s, 4f * s, sf.w - 4f * s, sf.h - 4f * s);
        if (spec.borderStyle == CustomWidgetSpec.BORDER_SHARP) {
            c.drawRect(rect, p);
        } else if (spec.borderStyle == CustomWidgetSpec.BORDER_DASHED) {
            p.setPathEffect(new DashPathEffect(new float[] { 6f * s, 4f * s }, 0f));
            c.drawRoundRect(rect, 8f * s, 8f * s, p);
            p.setPathEffect(null);
        } else {
            c.drawRoundRect(rect, 12f * s, 12f * s, p);
        }
    }

    private static float weightFor(CustomWidgetSpec.Block b) {
        String t = b.type;
        float base = 1.0f;
        if (CustomWidgetSpec.TYPE_CLOCK.equals(t)) base = 1.65f;
        else if (CustomWidgetSpec.TYPE_SPARK.equals(t)) base = 1.45f;
        else if (CustomWidgetSpec.TYPE_GITHUB.equals(t)) base = 1.55f;
        else if (CustomWidgetSpec.TYPE_CMATRIX.equals(t)) base = 1.50f;
        else if (CustomWidgetSpec.TYPE_CAVA.equals(t)) base = 1.28f;
        else if (CustomWidgetSpec.TYPE_WAVE.equals(t)) base = 1.32f;
        else if (CustomWidgetSpec.TYPE_STARS.equals(t)) base = 0.95f;
        else if (CustomWidgetSpec.TYPE_DIVIDER.equals(t)) base = 0.45f;
        else if (CustomWidgetSpec.TYPE_DOTS.equals(t)) base = 0.55f;
        else if (CustomWidgetSpec.TYPE_BAR.equals(t)) base = 0.85f;
        else if (CustomWidgetSpec.TYPE_ART.equals(t)) {
            int rows = 1;
            if (b.paramA != null && !b.paramA.trim().isEmpty()) {
                String[] lines = b.paramA.split("\\r?\\n", -1);
                rows = lines.length;
                while (rows > 1 && lines[rows - 1].trim().isEmpty()) rows--;
            }
            base = 0.55f + 0.13f * Math.max(1, Math.min(10, rows));
        }
        if (b.size == CustomWidgetSpec.SIZE_L) base *= 1.25f;
        else if (b.size == CustomWidgetSpec.SIZE_S) base *= 0.80f;
        return base;
    }

    private static int resolveTint(ThemePalette pal, CustomWidgetSpec spec, CustomWidgetSpec.Block b, int accentCol) {
        if (b.color != 0) return b.color;
        if (spec.colorMode == CustomWidgetSpec.COLOR_MONO) {
            if (b.tint == CustomWidgetSpec.TINT_MUTED) return pal.inkMuted;
            if (b.tint == CustomWidgetSpec.TINT_SECONDARY) return pal.inkSecondary;
            return pal.inkPrimary;
        }
        if (spec.colorMode == CustomWidgetSpec.COLOR_ACCENT && b.tint == CustomWidgetSpec.TINT_PRIMARY) {
            return accentCol;
        }
        switch (b.tint) {
            case CustomWidgetSpec.TINT_ACCENT: return accentCol;
            case CustomWidgetSpec.TINT_SECONDARY: return pal.inkSecondary;
            case CustomWidgetSpec.TINT_MUTED: return pal.inkMuted;
            default: return pal.inkPrimary;
        }
    }

    private static Paint.Align toAlign(int a) {
        if (a == CustomWidgetSpec.ALIGN_CENTER) return Paint.Align.CENTER;
        if (a == CustomWidgetSpec.ALIGN_RIGHT) return Paint.Align.RIGHT;
        return Paint.Align.LEFT;
    }

    private static float alignX(int a, float x, float w) {
        if (a == CustomWidgetSpec.ALIGN_CENTER) return x + w * 0.5f;
        if (a == CustomWidgetSpec.ALIGN_RIGHT) return x + w;
        return x;
    }

    private static void renderBlock(Context ctx, AsciiDraw.Surface sf, CustomWidgetSpec spec,
                                    CustomWidgetSpec.Block b, float x, float y, float w, float h,
                                    int accentCol, int frameIdx) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        int col = resolveTint(pal, spec, b, accentCol);
        float sizeScale = b.size == CustomWidgetSpec.SIZE_L ? 1.24f : (b.size == CustomWidgetSpec.SIZE_S ? 0.82f : 1.0f);

        // Per-block inner padding (dp): shrink the render rect before drawing.
        if (b.pad > 0) {
            float pp = Math.min(b.pad, 16) * s;
            x += pp;
            y += pp;
            w = Math.max(6f * s, w - 2f * pp);
            h = Math.max(4f * s, h - 2f * pp);
        }

        if (CustomWidgetSpec.TYPE_CLOCK.equals(b.type)) {
            Calendar now = Calendar.getInstance();
            String fmt = Prefs.isClock24h(ctx) ? "HH:mm" : "hh:mm";
            String tStr = new SimpleDateFormat(fmt, Locale.US).format(now.getTime());
            boolean blinkOff = (frameIdx >= 0 && (frameIdx & 1) == 1);
            boolean showDate = (b.paramB & 2) != 0;
            boolean monoText = (b.paramB & 1) != 0;
            float clkH = showDate ? h * 0.72f : h;

            if (monoText) {
                if (blinkOff) tStr = tStr.replace(':', ' ');
                float fs = Math.min(clkH * 0.76f, w * 0.28f * sizeScale);
                Paint p = AsciiDraw.pooledMonoPaint(0, fs, col, true, toAlign(b.align));
                c.drawText(tStr, alignX(b.align, x, w), y + clkH * 0.74f, p);
            } else {
                float cx = b.align == CustomWidgetSpec.ALIGN_LEFT ? x + Math.min(w * 0.35f, clkH * 1.4f)
                        : (b.align == CustomWidgetSpec.ALIGN_RIGHT ? x + w - Math.min(w * 0.35f, clkH * 1.4f) : x + w * 0.5f);
                int offCol = pal.isLight ? 0x16000000 : 0x16FFFFFF;
                int colonCol = blinkOff ? offCol : accentCol;
                AsciiDraw.drawBlockTime(c, tStr, cx, y + clkH * 0.5f,
                        w * 0.94f, clkH * 0.88f, col, offCol, colonCol);
            }
            if (showDate) {
                String dStr = new SimpleDateFormat("EEE · dd MMM", Locale.US).format(now.getTime()).toUpperCase(Locale.US);
                Paint dp = AsciiDraw.pooledMonoPaint(1, Math.min(9.5f * s, h * 0.22f), pal.inkSecondary, false, toAlign(b.align));
                c.drawText(dStr, alignX(b.align, x, w), y + h - 1f * s, dp);
            }
        } else if (CustomWidgetSpec.TYPE_ART.equals(b.type)) {
            renderArtBlock(c, b, x, y, w, h, col, s);
        } else if (CustomWidgetSpec.TYPE_TEXT.equals(b.type)) {
            String raw = (b.paramA == null || b.paramA.isEmpty()) ? "TEXT BLOCK" : b.paramA;
            raw = expandTemplateTokens(ctx, raw);
            String[] lines = raw.split("\\n");
            int count = Math.min(lines.length, 3);
            float lineStep = h / Math.max(1, count);
            float fs = Math.min(lineStep * 0.68f, (b.size == CustomWidgetSpec.SIZE_L ? 15f : (b.size == CustomWidgetSpec.SIZE_S ? 8.8f : 11.5f)) * s);
            Paint p = AsciiDraw.pooledMonoPaint(0, fs, col, b.size != CustomWidgetSpec.SIZE_S, toAlign(b.align));
            int maxChars = Math.max(6, (int) (w / (fs * 0.61f)));
            for (int i = 0; i < count; i++) {
                String ln = AsciiDraw.ellipsize(lines[i], maxChars);
                if (frameIdx >= 0 && i == count - 1 && ln.length() < maxChars && (frameIdx & 1) == 0 && b.tint == CustomWidgetSpec.TINT_ACCENT) {
                    ln = ln + "_";
                }
                c.drawText(ln, alignX(b.align, x, w), y + lineStep * i + lineStep * 0.70f, p);
            }
        } else if (CustomWidgetSpec.TYPE_BAR.equals(b.type)) {
            StatSample st = sampleMetric(ctx, b.paramA);
            int style = Math.abs(b.paramB) % 3;
            float labelFs = Math.min(h * 0.36f, 9.2f * s * sizeScale);
            Paint lp = AsciiDraw.pooledMonoPaint(0, labelFs, col, true, Paint.Align.LEFT);
            Paint vp = AsciiDraw.pooledMonoPaint(1, labelFs * 0.92f, pal.inkSecondary, false, Paint.Align.RIGHT);
            float textY = y + h * 0.38f;
            int maxLbl = Math.max(6, (int) ((w * 0.6f) / (labelFs * 0.61f)));
            c.drawText(AsciiDraw.ellipsize(st.label, maxLbl), x, textY, lp);
            c.drawText(st.valText, x + w, textY, vp);

            float barTop = y + h * 0.54f;
            float barH = Math.max(4f * s, h * 0.34f);
            float frac = st.frac;
            if (style == 1) {
                int len = Math.max(8, Math.min(24, (int) (w / (6.8f * s))));
                String ascii = AsciiDraw.makeAsciiBar(frac, len, pal);
                Paint ap = AsciiDraw.pooledMonoPaint(2, Math.min(barH * 0.85f, 10f * s), col, true, Paint.Align.LEFT);
                c.drawText(ascii, x, barTop + barH * 0.82f, ap);
            } else if (style == 2) {
                Paint track = AsciiDraw.fillPaint(pal.levelColors[0]);
                Paint fill = AsciiDraw.fillPaint(col);
                float midY = barTop + barH * 0.5f;
                float th = Math.max(2.4f * s, barH * 0.36f);
                c.drawRoundRect(x, midY - th * 0.5f, x + w, midY + th * 0.5f, th * 0.5f, th * 0.5f, track);
                c.drawRoundRect(x, midY - th * 0.5f, x + Math.max(th, w * frac), midY + th * 0.5f, th * 0.5f, th * 0.5f, fill);
            } else {
                int segs = Math.max(10, Math.min(28, (int) (w / (8f * s))));
                float gap = Math.max(1.4f, w * 0.014f);
                float segW = (w - gap * (segs - 1)) / segs;
                int active = Math.round(Math.max(0f, Math.min(1f, frac)) * segs);
                Paint sp = AsciiDraw.fillPaint(col);
                float r = Math.min(segW, barH) * 0.25f;
                for (int i = 0; i < segs; i++) {
                    sp.setColor(i < active ? col : pal.levelColors[0]);
                    float sx = x + i * (segW + gap);
                    c.drawRoundRect(sx, barTop, sx + segW, barTop + barH, r, r, sp);
                }
            }
        } else if (CustomWidgetSpec.TYPE_SPARK.equals(b.type)) {
            int src = Math.abs(b.paramB) % 3;
            String hdr;
            float[] vals;
            if (src == 1) {
                NetClient.CryptoData cd = NetClient.loadCrypto(ctx);
                NetClient.CoinQuote q = cd.quotes[Prefs.getCryptoCoin(ctx) % cd.quotes.length];
                hdr = q.symbol + " 24H " + CryptoRenderer.formatPct(q.change24h);
                vals = q.spark24h;
            } else if (src == 2) {
                StatSample cpu = sampleMetric(ctx, "CPU");
                hdr = "CPU WAVE // " + cpu.valText;
                vals = new float[12];
                for (int i = 0; i < 12; i++) {
                    double ph = (i * 0.55) + (frameIdx >= 0 ? frameIdx * 0.45 : 0.0);
                    vals[i] = Math.max(8f, Math.min(98f, cpu.frac * 80f + (float) (Math.sin(ph) * 18.0 + Math.cos(ph * 1.7) * 10.0)));
                }
            } else {
                NetClient.WeatherData wd = NetClient.loadWeather(ctx);
                hdr = AsciiDraw.ellipsize(wd.city.toUpperCase(Locale.US), 10) + " 12H";
                vals = wd.next12hC;
            }
            float hdrFs = Math.min(h * 0.25f, 8.6f * s);
            Paint hp = AsciiDraw.pooledMonoPaint(0, hdrFs, col, true, Paint.Align.LEFT);
            c.drawText(hdr, x, y + hdrFs * 1.05f, hp);
            float gY = y + hdrFs * 1.45f;
            float gH = Math.max(10f * s, h - (gY - y) - 2f * s);
            AsciiDraw.drawSparkline(c, vals, x, gY, w, gH, pal, false);
        } else if (CustomWidgetSpec.TYPE_WEATHER.equals(b.type)) {
            NetClient.WeatherData wd = NetClient.loadWeather(ctx);
            boolean useF = Prefs.isFahrenheit(ctx);
            double temp = useF ? (wd.tempC * 9.0 / 5.0 + 32.0) : wd.tempC;
            long tRnd = Math.round(temp);
            String tStr = (tRnd > 0 ? "+" : "") + tRnd + (useF ? "°F" : "°C");
            String cond = WeatherWidgetProvider.labelForCode(wd.code);
            String city = AsciiDraw.ellipsize(wd.city.toUpperCase(Locale.US), w < 140f * s ? 8 : 14);
            float topFs = Math.min(h * 0.28f, 8.5f * s);
            float bigFs = Math.min(h * 0.48f, 16f * s * sizeScale);
            Paint cp = AsciiDraw.pooledMonoPaint(0, topFs, pal.inkSecondary, true, toAlign(b.align));
            Paint tp = AsciiDraw.pooledMonoPaint(1, bigFs, col, true, toAlign(b.align));
            c.drawText(city + " · " + cond, alignX(b.align, x, w), y + topFs * 1.05f, cp);
            c.drawText(tStr + " · " + wd.humidity + "%", alignX(b.align, x, w), y + h - 2f * s, tp);
        } else if (CustomWidgetSpec.TYPE_CRYPTO.equals(b.type)) {
            NetClient.CryptoData cd = NetClient.loadCrypto(ctx);
            int slot = Math.abs(b.paramB) % 4;
            NetClient.CoinQuote q = cd.quotes[slot % cd.quotes.length];
            float topFs = Math.min(h * 0.28f, 8.5f * s);
            float bigFs = Math.min(h * 0.44f, 14f * s * sizeScale);
            Paint sp = AsciiDraw.pooledMonoPaint(0, topFs, col, true, toAlign(b.align));
            Paint pp = AsciiDraw.pooledMonoPaint(1, bigFs, pal.inkPrimary, true, toAlign(b.align));
            c.drawText(q.symbol + " " + CryptoRenderer.formatPct(q.change24h), alignX(b.align, x, w), y + topFs * 1.05f, sp);
            c.drawText(CryptoRenderer.formatPrice(q), alignX(b.align, x, w), y + h - 2f * s, pp);
        } else if (CustomWidgetSpec.TYPE_GITHUB.equals(b.type)) {
            NetClient.GhData gh = NetClient.loadGithub(ctx);
            float topFs = Math.min(h * 0.26f, 8.5f * s);
            Paint gp = AsciiDraw.pooledMonoPaint(0, topFs, col, true, Paint.Align.LEFT);
            Paint rp = AsciiDraw.pooledMonoPaint(1, topFs * 0.94f, pal.inkSecondary, false, Paint.Align.RIGHT);
            c.drawText("GH//@" + AsciiDraw.ellipsize(gh.username, 12), x, y + topFs * 1.05f, gp);
            c.drawText(gh.total + " CMT · " + gh.currentStreak + "D", x + w, y + topFs * 1.05f, rp);

            int weeks = Math.max(8, Math.min(18, (int) (w / (8.5f * s))));
            float mTop = y + topFs * 1.45f;
            float mH = Math.max(12f * s, h - (mTop - y) - 2f * s);
            float colW = w / weeks;
            float rowH = mH / 7f;
            float cell = Math.max(2f, Math.min(colW, rowH) * 0.78f);
            float rad = cell * 0.22f;
            int totalCells = weeks * 7;
            int startIdx = Math.max(0, gh.days.size() - totalCells);
            Paint cp = AsciiDraw.fillPaint(col);
            for (int colIdx = 0; colIdx < weeks; colIdx++) {
                for (int rowIdx = 0; rowIdx < 7; rowIdx++) {
                    int di = startIdx + colIdx * 7 + rowIdx;
                    int lvl = (di >= 0 && di < gh.days.size()) ? gh.days.get(di).level : 0;
                    cp.setColor(lvl == 0 ? pal.levelColors[0]
                            : (spec.colorMode == CustomWidgetSpec.COLOR_MONO ? pal.levelColors[lvl]
                            : ThemePalette.mixColor(pal.levelColors[0], col, lvl / 4f)));
                    float cx = x + colIdx * colW + (colW - cell) * 0.5f;
                    float cy = mTop + rowIdx * rowH + (rowH - cell) * 0.5f;
                    c.drawRoundRect(cx, cy, cx + cell, cy + cell, rad, rad, cp);
                }
            }
        } else if (CustomWidgetSpec.TYPE_DIVIDER.equals(b.type)) {
            float midY = y + h * 0.52f;
            Paint lp = AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.8f * s));
            String lbl = b.paramA == null ? "" : b.paramA.trim();
            if (lbl.isEmpty()) {
                c.drawLine(x, midY, x + w, midY, lp);
            } else {
                Paint tp = AsciiDraw.pooledMonoPaint(0, 7.4f * s, col, true, Paint.Align.CENTER);
                String tag = "[ " + AsciiDraw.ellipsize(lbl.toUpperCase(Locale.US), 16) + " ]";
                float tw = tp.measureText(tag) + 8f * s;
                float cx = x + w * 0.5f;
                if (w > tw + 16f * s) {
                    c.drawLine(x, midY, cx - tw * 0.5f, midY, lp);
                    c.drawLine(cx + tw * 0.5f, midY, x + w, midY, lp);
                }
                c.drawText(tag, cx, midY + 2.6f * s, tp);
            }
        } else if (CustomWidgetSpec.TYPE_CMATRIX.equals(b.type)) {
            int f = frameIdx < 0 ? 1 : (frameIdx % 6);
            int mode = Math.abs(b.paramB) % 3;
            int headCol = (mode == 1) ? 0xFFB9FBC0 : (mode == 2 ? pal.inkPrimary : (pal.hasAccent ? pal.inkPrimary : 0xFFFAFAFA));
            int trailCol = (mode == 1) ? 0xFF22C55E : (mode == 2 ? pal.inkSecondary : (pal.hasAccent ? pal.accent : pal.inkSecondary));
            int dimCol = (mode == 1) ? 0xFF14532D : ThemePalette.mixColor(pal.bg, trailCol, 0.38f);
            float fs = Math.max(6.2f * s, Math.min(9.5f * s * sizeScale, h / 4.2f));
            float cw = fs * 0.62f;
            float lh = fs * 1.05f;
            int cols = Math.max(6, Math.min(36, (int) (w / cw)));
            int rows = Math.max(2, Math.min(8, (int) (h / lh)));
            float ox = x + (w - cols * cw) * 0.5f;
            float oy = y + (h - rows * lh) * 0.5f + lh * 0.78f;
            String glyphs = "0123456789ABCDEF#$%*+:";
            Paint mp = AsciiDraw.pooledMonoPaint(0, fs, trailCol, true, Paint.Align.CENTER);
            char[] ch = new char[1];
            for (int cIdx = 0; cIdx < cols; cIdx++) {
                int speed = (cIdx % 3 == 0) ? 2 : 1;
                int headRow = ((cIdx * 5 + 2) + f * speed) % (rows + 2);
                int trail = 2 + (cIdx % Math.max(2, rows - 1));
                for (int rIdx = 0; rIdx < rows; rIdx++) {
                    int dist = headRow - rIdx;
                    if (dist < 0 || dist > trail) continue;
                    mp.setColor(dist == 0 ? headCol : (dist <= 1 ? trailCol : dimCol));
                    int gIdx = (cIdx * 17 + rIdx * 31 + f * 7) & 0x7fffffff;
                    ch[0] = glyphs.charAt(gIdx % glyphs.length());
                    c.drawText(ch, 0, 1, ox + (cIdx + 0.5f) * cw, oy + rIdx * lh, mp);
                }
            }
        } else if (CustomWidgetSpec.TYPE_CAVA.equals(b.type)) {
            int f = frameIdx < 0 ? 2 : (frameIdx % 6);
            int style = Math.abs(b.paramB) % 3;
            int bars = Math.max(8, Math.min(28, (int) (w / (8.5f * s))));
            float gap = Math.max(1.5f, w * 0.015f);
            float bw = (w - gap * (bars - 1)) / bars;
            Paint bp = AsciiDraw.fillPaint(col);
            Paint tp = AsciiDraw.pooledMonoPaint(0, Math.min(11f * s, bw * 1.15f), col, true, Paint.Align.CENTER);
            String lvls = "▁▂▃▄▅▆▇█";
            for (int i = 0; i < bars; i++) {
                double normPos = bars > 1 ? (i / (double) (bars - 1)) : 0.5;
                double mirror = (style == 2) ? (1.0 - Math.abs(normPos - 0.5) * 1.6) : 1.0;
                double ph1 = i * 0.72 + f * (Math.PI / 3.0);
                double ph2 = i * 1.35 - f * (Math.PI / 3.0) * 2.0;
                float val = (float) ((0.46 + 0.34 * Math.sin(ph1) + 0.20 * Math.cos(ph2)) * mirror);
                val = Math.max(0.12f, Math.min(1.0f, val));
                if (style == 1) {
                    int rows = Math.max(2, Math.min(5, (int) (h / (9f * s))));
                    float lh = h / rows;
                    int lit = Math.max(1, Math.round(val * rows));
                    for (int rIdx = 0; rIdx < lit; rIdx++) {
                        bp.setColor(rIdx >= rows - 1 ? pal.inkPrimary : col);
                        float ry = y + h - (rIdx + 1) * lh + 1f * s;
                        c.drawRoundRect(x + i * (bw + gap), ry, x + i * (bw + gap) + bw, ry + lh - 2f * s, 1.5f * s, 1.5f * s, bp);
                    }
                } else {
                    float bh = Math.max(3f * s, val * h * 0.92f);
                    float bx = x + i * (bw + gap);
                    if (bw >= 5.5f * s && style == 0) {
                        bp.setColor(val > 0.78f ? pal.inkPrimary : col);
                        c.drawRoundRect(bx, y + h - bh, bx + bw, y + h, 1.6f * s, 1.6f * s, bp);
                    } else {
                        char ch = lvls.charAt(Math.min(lvls.length() - 1, Math.round(val * (lvls.length() - 1))));
                        tp.setColor(val > 0.78f ? pal.inkPrimary : col);
                        c.drawText(String.valueOf(ch), bx + bw * 0.5f, y + h - 1f * s, tp);
                    }
                }
            }
        } else if (CustomWidgetSpec.TYPE_WAVE.equals(b.type)) {
            int f = frameIdx < 0 ? 1 : (frameIdx % 6);
            int mode = Math.abs(b.paramB) % 3;
            float fs = Math.max(6.2f * s, Math.min(9.6f * s * sizeScale, h / 4.0f));
            float cw = fs * 0.60f;
            float lh = fs * 1.04f;
            int cols = Math.max(10, Math.min(44, (int) (w / cw)));
            int rows = Math.max(2, Math.min(7, (int) (h / lh)));
            float ox = x + (w - cols * cw) * 0.5f;
            float oy = y + (h - rows * lh) * 0.5f + lh * 0.78f;
            String ramp = " .:-=+*#%@";
            Paint wp = AsciiDraw.pooledMonoPaint(0, fs, col, true, Paint.Align.CENTER);
            char[] ch = new char[1];
            double phase = f * (Math.PI / 3.0);
            for (int rIdx = 0; rIdx < rows; rIdx++) {
                for (int cIdx = 0; cIdx < cols; cIdx++) {
                    double v;
                    if (mode == 1) { // Perlin-like terrain waves
                        v = 0.5 + 0.30 * Math.sin(cIdx * 0.35 + phase) * Math.cos(rIdx * 0.75 - phase * 0.5)
                                + 0.20 * Math.sin((cIdx + rIdx) * 0.45 - phase);
                    } else if (mode == 2) { // Sine oscilloscope ribbon
                        double waveY = (rows - 1) * 0.5 + (rows * 0.42) * Math.sin(cIdx * 0.42 + phase);
                        double dist = Math.abs(rIdx - waveY);
                        v = Math.max(0.0, 1.0 - dist / Math.max(0.8, rows * 0.42));
                    } else { // Concentric water ripple
                        double dx = cIdx - cols * 0.5;
                        double dy = (rIdx - rows * 0.5) * 1.8;
                        double d = Math.hypot(dx, dy);
                        v = 0.5 + 0.48 * Math.sin(d * 0.9 - phase * 1.5);
                    }
                    int idx = Math.min(ramp.length() - 1, Math.max(0, (int) Math.round(v * (ramp.length() - 1))));
                    if (ramp.charAt(idx) == ' ') continue;
                    wp.setColor(idx >= 7 ? pal.inkPrimary : (idx >= 4 ? col : pal.inkMuted));
                    ch[0] = ramp.charAt(idx);
                    c.drawText(ch, 0, 1, ox + (cIdx + 0.5f) * cw, oy + rIdx * lh, wp);
                }
            }
        } else if (CustomWidgetSpec.TYPE_STARS.equals(b.type)) {
            int f = frameIdx < 0 ? 1 : (frameIdx % 6);
            boolean warp = (b.paramB % 2) == 1;
            float fs = Math.max(6.8f * s, Math.min(10.5f * s * sizeScale, h / 2.6f));
            float cw = fs * 0.65f;
            float lh = fs * 1.1f;
            int cols = Math.max(10, Math.min(38, (int) (w / cw)));
            int rows = Math.max(2, Math.min(5, (int) (h / lh)));
            float ox = x + (w - cols * cw) * 0.5f;
            float oy = y + (h - rows * lh) * 0.5f + lh * 0.78f;
            Paint sp = AsciiDraw.pooledMonoPaint(0, fs, col, false, Paint.Align.CENTER);
            String glyphs = ".·+*";
            char[] ch = new char[1];
            for (int rIdx = 0; rIdx < rows; rIdx++) {
                for (int cIdx = 0; cIdx < cols; cIdx++) {
                    int srcCol = warp ? ((cIdx + f * (1 + (rIdx % 2))) % cols) : cIdx;
                    int hVal = ((srcCol * 73856093) ^ (rIdx * 19349663)) & 0x7fffffff;
                    if (hVal % 7 != 0) continue;
                    int phase = (f + (hVal % 6)) % 6;
                    boolean bright = (phase == 1 || phase == 2);
                    boolean dim = (phase == 4 || phase == 5);
                    sp.setColor(bright ? pal.inkPrimary : (dim ? pal.inkMuted : col));
                    ch[0] = glyphs.charAt(bright ? 3 : (dim ? 0 : 2));
                    c.drawText(ch, 0, 1, ox + (cIdx + 0.5f) * cw, oy + rIdx * lh, sp);
                }
            }
        } else if (CustomWidgetSpec.TYPE_DOTS.equals(b.type)) {
            boolean dayMode = "DAY".equalsIgnoreCase(b.paramA);
            Calendar cal = Calendar.getInstance();
            float frac = dayMode
                    ? (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f
                    : cal.get(Calendar.DAY_OF_YEAR) / (float) Math.max(365, cal.getActualMaximum(Calendar.DAY_OF_YEAR));
            int count = Math.max(10, Math.min(28, (int) (w / (8.5f * s))));
            int lit = Math.round(frac * count);
            float step = w / count;
            float r = Math.min(step * 0.28f, Math.min(h * 0.30f, 3.2f * s));
            Paint dp = AsciiDraw.fillPaint(col);
            float cy = y + h * 0.52f;
            for (int i = 0; i < count; i++) {
                boolean active = i < lit;
                dp.setColor(active ? col : pal.levelColors[0]);
                c.drawCircle(x + (i + 0.5f) * step, cy, active ? r : r * 0.78f, dp);
            }
        }
    }

    /**
     * Renders a fixed multi-line ASCII art block. The art is scaled to fit inside
     * the block rect (both width and height) and clipped to it. {{ and }} escape braces.
     */
    private static void renderArtBlock(Canvas c, CustomWidgetSpec.Block b,
                                       float x, float y, float w, float h, int col, float s) {
        String raw = b.paramA == null ? "" : b.paramA;
        if (raw.trim().isEmpty()) {
            Paint ep = AsciiDraw.pooledMonoPaint(0, Math.min(9f * s, h * 0.5f), col, false, Paint.Align.CENTER);
            c.drawText("[ ART ]", x + w * 0.5f, y + h * 0.62f, ep);
            return;
        }
        String[] lines = raw.split("\\r?\\n", -1);
        int lineCount = lines.length;
        while (lineCount > 1 && lines[lineCount - 1].trim().isEmpty()) lineCount--;
        int cols = 0;
        for (int i = 0; i < lineCount; i++) cols = Math.max(cols, lines[i].length());
        if (cols == 0) return;

        float fsByH = h / (lineCount * 1.08f);
        float fsByW = w / (cols * 0.62f);
        float fs = Math.min(fsByH, fsByW);
        float sizeFactor = b.size == CustomWidgetSpec.SIZE_L ? 1.15f
                : (b.size == CustomWidgetSpec.SIZE_S ? 0.85f : 1.0f);
        fs = Math.max(4.5f * s, Math.min(fs, 22f * s * sizeFactor));

        Paint p = AsciiDraw.pooledMonoPaint(0, fs, col, false, Paint.Align.LEFT);
        float lh = fs * 1.08f;
        float charW = fs * 0.62f;
        float artW = cols * charW;
        float startX = b.align == CustomWidgetSpec.ALIGN_CENTER ? x + (w - artW) * 0.5f
                : (b.align == CustomWidgetSpec.ALIGN_RIGHT ? x + w - artW : x);
        float artH = lineCount * lh;
        float startY = y + Math.max(0f, (h - artH) * 0.5f);
        float baseY = startY + fs * 0.86f;

        int save = c.save();
        c.clipRect(x, y, x + w, y + h);
        for (int i = 0; i < lineCount; i++) {
            if (!lines[i].isEmpty()) {
                c.drawText(lines[i], startX, baseY + i * lh, p);
            }
        }
        c.restoreToCount(save);
    }

    /** Replaces {time} {date} {bat} {ram} {cpu} {disk} {temp} {city} {gh} {btc} tokens in TEXT blocks. */
    private static String expandTemplateTokens(Context ctx, String raw) {
        if (raw == null || raw.indexOf('{') < 0) return raw;
        final String OPEN = "\u0001";
        final String CLOSE = "\u0002";
        String s = raw.replace("{{", OPEN).replace("}}", CLOSE);
        if (s.indexOf('{') < 0) return s.replace(OPEN, "{").replace(CLOSE, "}");
        Calendar now = Calendar.getInstance();
        if (s.contains("{time}")) {
            s = s.replace("{time}", new SimpleDateFormat("HH:mm", Locale.US).format(now.getTime()));
        }
        if (s.contains("{date}")) {
            s = s.replace("{date}", new SimpleDateFormat("dd.MM", Locale.US).format(now.getTime()));
        }
        if (s.contains("{bat}")) s = s.replace("{bat}", sampleMetric(ctx, "BAT").valText);
        if (s.contains("{ram}")) s = s.replace("{ram}", sampleMetric(ctx, "RAM").valText);
        if (s.contains("{cpu}")) s = s.replace("{cpu}", sampleMetric(ctx, "CPU").valText);
        if (s.contains("{disk}")) s = s.replace("{disk}", sampleMetric(ctx, "DISK").valText);
        if (s.contains("{temp}") || s.contains("{city}")) {
            NetClient.WeatherData wd = NetClient.loadWeather(ctx);
            if (s.contains("{city}")) s = s.replace("{city}", wd.city);
            if (s.contains("{temp}")) {
                boolean useF = Prefs.isFahrenheit(ctx);
                double tv = useF ? wd.tempC * 9.0 / 5.0 + 32.0 : wd.tempC;
                long tr = Math.round(tv);
                s = s.replace("{temp}", (tr > 0 ? "+" : "") + tr + (useF ? "°F" : "°C"));
            }
        }
        if (s.contains("{gh}")) {
            NetClient.GhData gh = NetClient.loadGithub(ctx);
            s = s.replace("{gh}", gh.total + " CMT/" + gh.currentStreak + "D");
        }
        if (s.contains("{btc}")) {
            NetClient.CryptoData cd = NetClient.loadCrypto(ctx);
            NetClient.CoinQuote q = cd.quotes[Prefs.getCryptoCoin(ctx) % cd.quotes.length];
            s = s.replace("{btc}", q.symbol + " " + CryptoRenderer.formatPrice(q));
        }
        return s.replace(OPEN, "{").replace(CLOSE, "}");
    }

    private static final class StatSample {
        final String label;
        final String valText;
        final float frac;
        StatSample(String label, String valText, float frac) {
            this.label = label;
            this.valText = valText;
            this.frac = Math.max(0f, Math.min(1f, frac));
        }
    }

    private static StatSample sampleMetric(Context ctx, String key) {
        String k = key == null ? "BAT" : key.toUpperCase(Locale.US);
        if ("RAM".equals(k)) {
            try {
                ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                if (am != null) {
                    am.getMemoryInfo(mi);
                    double tot = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                    double used = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
                    float f = (float) (used / Math.max(0.1, tot));
                    return new StatSample("RAM", String.format(Locale.US, "%.1f/%.0fG", used, tot), f);
                }
            } catch (Throwable ignored) {}
            return new StatSample("RAM", "52%", 0.52f);
        }
        if ("DISK".equals(k)) {
            try {
                StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
                double tot = fs.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
                double used = tot - fs.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0);
                float f = (float) (used / Math.max(1.0, tot));
                return new StatSample("DISK", String.format(Locale.US, "%.0f/%.0fG", used, tot), f);
            } catch (Throwable ignored) {}
            return new StatSample("DISK", "48%", 0.48f);
        }
        if ("CPU".equals(k)) {
            int cores = Runtime.getRuntime().availableProcessors();
            long maxK = 0L, curK = 0L;
            for (int idx = cores - 1; idx >= 0; idx--) {
                long m = readSysLong("/sys/devices/system/cpu/cpu" + idx + "/cpufreq/cpuinfo_max_freq");
                long c = readSysLong("/sys/devices/system/cpu/cpu" + idx + "/cpufreq/scaling_cur_freq");
                if (m > 0 && c > 0) { maxK = m; curK = c; break; }
            }
            if (maxK > 0 && curK > 0) {
                float f = Math.max(0.08f, Math.min(1f, curK / (float) maxK));
                return new StatSample("CPU", Math.round(f * 100f) + "%", f);
            }
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                    if (pm != null) {
                        int th = pm.getCurrentThermalStatus();
                        float f = Math.min(1f, (th + 1) / 6f);
                        return new StatSample("CPU", Math.round(f * 100f) + "%", f);
                    }
                } catch (Throwable ignored) {}
            }
            return new StatSample("CPU", cores + "C", 0.35f);
        }
        if ("YEAR".equals(k)) {
            Calendar cal = Calendar.getInstance();
            int day = cal.get(Calendar.DAY_OF_YEAR);
            int max = Math.max(365, cal.getActualMaximum(Calendar.DAY_OF_YEAR));
            float f = day / (float) max;
            return new StatSample("YEAR", Math.round(f * 100f) + "%", f);
        }
        if ("DAY".equals(k)) {
            Calendar cal = Calendar.getInstance();
            float f = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f;
            return new StatSample("DAY", Math.round(f * 100f) + "%", f);
        }
        // Default: BAT
        int lvl = 80;
        boolean chg = false;
        try {
            Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int s = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (r >= 0 && s > 0) lvl = Math.round(r * 100f / s);
                int st = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                chg = (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL);
            }
        } catch (Throwable ignored) {}
        return new StatSample("BAT", lvl + "%" + (chg ? "+" : ""), lvl / 100f);
    }

    private static long readSysLong(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(new File(path)))) {
            String line = br.readLine();
            if (line != null) return Long.parseLong(line.trim());
        } catch (Throwable ignored) {}
        return -1L;
    }
}
