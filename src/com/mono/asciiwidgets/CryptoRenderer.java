package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Locale;

public final class CryptoRenderer {

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean compactMode) {
        return render(ctx, dpW, dpH, compactMode, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean compactMode, int frameIdx) {
        NetClient.CryptoData data = NetClient.loadCrypto(ctx);
        int selectedIdx = compactMode ? Prefs.getCryptoCompactCoin(ctx) : Prefs.getCryptoCoin(ctx);
        NetClient.CoinQuote active = data.quotes[selectedIdx % data.quotes.length];

        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        if (compactMode || dpH < 95) {
            renderCompact(sf, active, data.isDemo, frameIdx);
        } else {
            renderFull(sf, data, selectedIdx, active, c, pal, s, frameIdx);
        }
        return sf.bitmap;
    }

    private static void renderCompact(AsciiDraw.Surface sf, NetClient.CoinQuote q, boolean demo, int frameIdx) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 12f * s;

        boolean pulse = frameIdx >= 0 && (frameIdx & 1) == 0;
        Paint topP = AsciiDraw.pooledMonoPaint(0, 8.6f * s, pal.hasAccent ? pal.accent : pal.inkSecondary, true, Paint.Align.LEFT);
        c.drawText(q.symbol + (demo ? " · DEMO" : "") + (pulse ? " *" : ""), padX, 16f * s, topP);

        String chgStr = formatPct(q.change24h) + (frameIdx >= 0 ? (pulse ? " ^" : " :") : "");
        Paint chgP = AsciiDraw.pooledMonoPaint(1, 8.4f * s, q.change24h >= 0 ? pal.accent : pal.inkMuted,
                q.change24h >= 0, Paint.Align.RIGHT);
        c.drawText(chgStr, sf.w - padX, 16f * s, chgP);

        String priceStr = formatPrice(q);
        float priceSize = priceStr.length() > 9 ? (sf.w < 190 * s ? 14.5f * s : 17.0f * s)
                : (sf.w < 190 * s ? 17.5f * s : 20.5f * s);
        Paint priceP = AsciiDraw.pooledMonoPaint(2, priceSize, (frameIdx == 2 && pal.hasAccent) ? pal.accent : pal.inkPrimary, true, Paint.Align.LEFT);
        c.drawText(priceStr, padX, sf.h - 14f * s, priceP);

        float sparkW = Math.max(44f * s, sf.w * 0.36f);
        float sparkX = sf.w - padX - sparkW;
        float sparkY = 23f * s;
        float sparkH = Math.max(18f * s, sf.h - sparkY - 10f * s);
        AsciiDraw.drawSparkline(c, q.spark24h, sparkX, sparkY, sparkW, sparkH, pal, false);
        if (frameIdx >= 0) {
            float dotX = sparkX + (sparkW * ((frameIdx % 6) + 0.5f) / 6f);
            Paint dotP = AsciiDraw.fillPaint(pal.hasAccent ? pal.accent : pal.inkPrimary);
            c.drawCircle(dotX, sparkY + 2f * s, 2.2f * s, dotP);
        }
    }

    private static void renderFull(AsciiDraw.Surface sf, NetClient.CryptoData data, int selIdx,
                                   NetClient.CoinQuote q, Canvas c, ThemePalette pal, float s, int frameIdx) {
        float padX = 16f * s;
        boolean blink = frameIdx < 0 || (frameIdx & 1) == 0;
        String right = (data.isDemo ? "DEMO · " : "") + "24H" + (frameIdx >= 0 ? (blink ? " *" : " :") : "");
        AsciiDraw.drawTuiFrame(sf, "MKT // " + q.symbol, right);

        String priceStr = formatPrice(q);
        float priceSize = priceStr.length() > 10 ? 19f * s : (sf.w >= 260 * s ? 25f * s : 20.5f * s);
        Paint priceP = AsciiDraw.pooledMonoPaint(0, priceSize, pal.inkPrimary, true, Paint.Align.LEFT);
        c.drawText(priceStr, padX, 58f * s, priceP);

        String arrow = q.change24h >= 0 ? (blink ? "▲ " : "+ ") : (blink ? "▼ " : "- ");
        String chgBadge = arrow + formatPct(q.change24h) + " (24H)";
        Paint chgP = AsciiDraw.pooledMonoPaint(1, 9.2f * s, q.change24h >= 0 ? pal.accent : pal.inkSecondary,
                true, Paint.Align.LEFT);
        c.drawText(chgBadge, padX, 74f * s, chgP);

        // 24h ASCII Sparkline block
        float sparkX = sf.w >= 240 * s ? Math.max(padX + 124f * s, sf.w * 0.50f) : padX;
        float sparkY = sf.w >= 240 * s ? 38f * s : 80f * s;
        float sparkW = sf.w - padX - sparkX;
        float sparkH = sf.w >= 240 * s ? Math.max(24f * s, sf.h - 68f * s) : Math.max(18f * s, sf.h - 106f * s);
        if (sparkW >= 40f * s) {
            AsciiDraw.drawSparkline(c, q.spark24h, sparkX, sparkY, sparkW, sparkH, pal, false);
            if (frameIdx >= 0) {
                float scanX = sparkX + (sparkW * ((frameIdx % 6) + 0.5f) / 6f);
                c.drawLine(scanX, sparkY, scanX, sparkY + sparkH,
                        AsciiDraw.strokePaint(pal.hasAccent ? pal.accentSoft : pal.border, Math.max(1f, 1.2f * s)));
            }
        }

        // Bottom strip: all 4 configurable assets
        Paint footP = AsciiDraw.pooledMonoPaint(2, 7.8f * s, pal.inkSecondary, false, Paint.Align.LEFT);
        Paint selP = AsciiDraw.pooledMonoPaint(3, 7.8f * s, pal.inkPrimary, true, Paint.Align.LEFT);
        Paint waveP = AsciiDraw.pooledMonoPaint(1, 7.8f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true, Paint.Align.LEFT);
        float footY = sf.h - 11f * s;
        float colW = (sf.w - padX * 2f) / 4f;
        for (int i = 0; i < 4; i++) {
            NetClient.CoinQuote item = data.quotes[i];
            String tag = shortAssetLabel(item.symbol) + " " + formatCompactPrice(item);
            float x = padX + i * colW;
            Paint p = (frameIdx >= 0 && i == frameIdx % 4) ? waveP : (i == selIdx ? selP : footP);
            c.drawText(AsciiDraw.ellipsize(tag, 10), x, footY, p);
        }
    }

    private static String shortAssetLabel(String sym) {
        if (sym == null) return "";
        if (sym.endsWith("/RUB")) return sym.substring(0, sym.length() - 4);
        if (sym.startsWith("USD/") && sym.length() > 4) return sym.substring(4);
        if (sym.equals("EUR/USD")) return "EUR";
        if (sym.equals("GBP/USD")) return "GBP";
        return sym;
    }

    private static String formatPrice(NetClient.CoinQuote q) {
        if (q.price >= 1000.0) {
            return String.format(Locale.US, "%s%,.0f", q.unitPrefix, q.price);
        } else if (q.price >= 10.0) {
            return String.format(Locale.US, "%s%.2f", q.unitPrefix, q.price);
        } else if (q.price >= 1.0) {
            return String.format(Locale.US, "%s%.3f", q.unitPrefix, q.price);
        }
        return String.format(Locale.US, "%s%.4f", q.unitPrefix, q.price);
    }

    private static String formatCompactPrice(NetClient.CoinQuote q) {
        if (q.price >= 100000.0) return String.format(Locale.US, "%.0fk", q.price / 1000.0);
        if (q.price >= 10000.0) return String.format(Locale.US, "%.1fk", q.price / 1000.0);
        if (q.price >= 1000.0) return String.format(Locale.US, "%.0f", q.price);
        if (q.price >= 10.0) return String.format(Locale.US, "%.1f", q.price);
        if (q.price >= 1.0) return String.format(Locale.US, "%.2f", q.price);
        if (q.price >= 0.1) return String.format(Locale.US, "%.3f", q.price);
        return String.format(Locale.US, "%.4f", q.price);
    }

    private static String formatPct(double pct) {
        return String.format(Locale.US, "%+.2f%%", pct);
    }
}
