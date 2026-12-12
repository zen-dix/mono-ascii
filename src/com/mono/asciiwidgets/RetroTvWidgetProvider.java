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
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * Retro 1990s-2000s CRT ("LT-99") Television widget with 12 seamless zero-bitmap frames.
 * Tap cycles 5 iconic retro TV channels:
 * 1) Static Snow / NO SIGNAL  2) SMPTE Test Card  3) VHS 1998 Play  4) Teletext P100  5) DVD Bounce.
 */
public class RetroTvWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_CH = "com.mono.asciiwidgets.ACTION_RETRO_TV_CH";

    private static final int COLS = 24;
    private static final int ROWS = 12;
    private static final int SCR_W = 17;
    private static final int SCR_H = 5;

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] CH_TITLES = {
        "CRT-TV // STATIC  ↻",
        "CRT-TV // TEST-98  ↻",
        "CRT-TV // VHS SP  ↻",
        "CRT-TV // TXT P100  ↻",
        "CRT-TV // DVD-00  ↻"
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int ch = Prefs.getTvChannel(ctx) % CH_TITLES.length;
        String hhmm = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, CH_TITLES[ch]);
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, ch, hhmm, pal, chars, cols);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            CharSequence cs = (f == 0) ? idleText : renderFrameSpannable(f, ch, hhmm, pal, chars, cols);
            rv.setTextViewText(FRAME_IDS[f], cs);
        }

        Intent ni = new Intent(ctx, RetroTvWidgetProvider.class);
        ni.setAction(ACTION_NEXT_CH);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1940, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_CH.equals(intent.getAction())) {
            Prefs.setTvChannel(context, (Prefs.getTvChannel(context) + 1) % CH_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, RetroTvWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        boolean clean = Prefs.isCleanArt(ctx);
        int ch = Prefs.getTvChannel(ctx) % CH_TITLES.length;
        String hhmm = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        computeFrame(2, ch, hhmm, pal, chars, cols);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(CH_TITLES[ch], sf.w * 0.5f, 17f * s, tagP);
        }

        float bodyTop = clean ? 8f * s : 23f * s;
        float bodyH = Math.max(40f * s, sf.h - bodyTop - 8f * s);
        float fontSize = Math.max(5.2f * s, Math.min((sf.w - 16f * s) / (COLS * 0.62f), bodyH / (ROWS * 1.06f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.06f;
        float startX = (sf.w - COLS * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - ROWS * lineH) * 0.5f + lineH * 0.72f;

        Paint cellP = AsciiDraw.pooledMonoPaint(0, fontSize, pal.inkPrimary, true, Paint.Align.CENTER);
        for (int r = 0; r < ROWS; r++) {
            float y = startY + r * lineH;
            int off = r * COLS;
            for (int col = 0; col < COLS; col++) {
                char sym = chars[off + col];
                if (sym == ' ') continue;
                cellP.setColor(cols[off + col]);
                c.drawText(chars, off + col, 1, startX + (col + 0.5f) * cellW, y, cellP);
            }
        }
        return sf.bitmap;
    }

    private static CharSequence renderFrameSpannable(int frameIdx, int ch, String hhmm, ThemePalette pal,
                                                     char[] chars, int[] cols) {
        computeFrame(frameIdx, ch, hhmm, pal, chars, cols);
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

    private static void putStr(char[] chars, int[] cols, int row, int col, String txt, int color) {
        if (row < 0 || row >= ROWS) return;
        for (int i = 0; i < txt.length(); i++) {
            int cx = col + i;
            if (cx >= 0 && cx < COLS) {
                chars[row * COLS + cx] = txt.charAt(i);
                cols[row * COLS + cx] = color;
            }
        }
    }

    private static void computeFrame(int f, int ch, String hhmm, ThemePalette pal, char[] chars, int[] cols) {
        Arrays.fill(chars, ' ');
        int shell = pal.inkSecondary;
        int bezel = pal.inkMuted;
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int bright = pal.inkPrimary;
        int ledCol = (f % 4 < 2) ? (pal.hasAccent ? pal.accent : 0xFFEF4444) : pal.inkMuted;

        Arrays.fill(cols, shell);

        // Classic 90s-00s rabbit-ear TV antenna with subtle reception spark
        String antTop = (f % 4 == 0) ? "    *\\        /*        " : "     \\        /         ";
        putStr(chars, cols, 0, 0, antTop, bezel);
        if (f % 4 == 0) {
            cols[4] = acc;
            cols[15] = acc;
        }
        putStr(chars, cols, 1, 0, "      \\______/          ", bezel);

        // Rounded CRT chassis + right control/speaker bezel (24 chars per line)
        putStr(chars, cols, 2, 0, " .-----------------+--. ", shell);
        String[] dials = { "o)", "+)", "*)", "-)" };
        String[] spkTop = { "::", "::", "::", "::" };
        for (int r = 3; r <= 7; r++) {
            putStr(chars, cols, r, 0, " |", shell);
            putStr(chars, cols, r, 19, "|", shell);
            String side = (r == 4) ? dials[f % 4] : (r == 5 ? dials[(f + 2) % 4] : (r == 6 ? "==" : spkTop[0]));
            putStr(chars, cols, r, 20, side, (r == 4 || r == 5) ? acc : bezel);
            putStr(chars, cols, r, 22, "| ", shell);
        }
        putStr(chars, cols, 8, 0, " |_________________|::| ", shell);

        // 1990s LT-99 brand nameplate + blinking LED + channel readout
        char led = (f % 2 == 0) ? '*' : 'o';
        String panel = String.format(Locale.US, " | [LT-99] %c AV-0%d |::| ", led, (ch % 5) + 1);
        putStr(chars, cols, 9, 0, panel, bezel);
        putStr(chars, cols, 9, 3, "[LT-99]", bright);
        chars[9 * COLS + 11] = led;
        cols[9 * COLS + 11] = ledCol;
        putStr(chars, cols, 9, 13, "AV-0" + ((ch % 5) + 1), pal.inkSecondary);
        putStr(chars, cols, 9, 1, "|", shell);
        putStr(chars, cols, 9, 19, "|", shell);
        putStr(chars, cols, 9, 22, "| ", shell);

        putStr(chars, cols, 10, 0, " '-----------------+--' ", shell);
        putStr(chars, cols, 11, 0, "    //            \\\\    ", bezel);

        // Render active channel inside 17x5 CRT tube (rows 3..7, cols 2..18)
        switch (ch % 5) {
            case 1:
                renderTestCard(chars, cols, f, pal);
                break;
            case 2:
                renderVhs(chars, cols, f, pal);
                break;
            case 3:
                renderTeletext(chars, cols, f, hhmm, pal);
                break;
            case 4:
                renderDvdBounce(chars, cols, f, pal);
                break;
            default:
                renderStaticSnow(chars, cols, f, pal);
                break;
        }
    }

    // CH 01: Classic analog static noise snow + rolling sync bar + NO SIGNAL
    private static void renderStaticSnow(char[] chars, int[] cols, int f, ThemePalette pal) {
        char[] snow = { ' ', '.', ':', ';', '*', '+', '=', '#' };
        int rollRow = (f / 2) % SCR_H;
        for (int r = 0; r < SCR_H; r++) {
            for (int c = 0; c < SCR_W; c++) {
                int h = ((r * 31 + c * 17 + f * 43 + r * c * 7) & 0x7fffffff);
                char ch = (r == rollRow && ((c + f) % 3 == 0)) ? '~' : snow[h % snow.length];
                int col = (r == rollRow) ? (pal.hasAccent ? pal.accentSoft : pal.inkSecondary)
                        : ((h % 5 == 0) ? pal.inkPrimary : pal.inkMuted);
                chars[(3 + r) * COLS + (2 + c)] = ch;
                cols[(3 + r) * COLS + (2 + c)] = col;
            }
        }
        if (f % 4 != 3) {
            putStr(chars, cols, 5, 5, "[ NO SIGNAL ]", pal.hasAccent ? pal.accent : pal.inkPrimary);
        }
    }

    // CH 02: 90s Broadcast Test Card (SMPTE / UEIT bars + crosshair)
    private static void renderTestCard(char[] chars, int[] cols, int f, ThemePalette pal) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int[] palBars = {
            acc, pal.inkPrimary, pal.levelColors[3], pal.inkSecondary, pal.inkMuted, pal.levelColors[1]
        };
        char[] fill = { '#', '=', ':', '.', '+', '*' };
        int shift = f % 6;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < SCR_W; c++) {
                int stripe = (c * 6 / SCR_W + (r == 2 ? shift : 0)) % 6;
                chars[(3 + r) * COLS + (2 + c)] = (r == 2) ? fill[stripe] : '|';
                cols[(3 + r) * COLS + (2 + c)] = palBars[stripe];
            }
        }
        putStr(chars, cols, 4, 6, (f % 2 == 0) ? "[ + 98 ]" : "[ * 98 ]", pal.inkPrimary);
        putStr(chars, cols, 6, 2, "=================", pal.inkSecondary);
        int marker = 2 + ((f * 3) % SCR_W);
        chars[6 * COLS + marker] = '*';
        cols[6 * COLS + marker] = acc;
        putStr(chars, cols, 7, 3, (f % 2 == 0) ? "1KHZ TEST  AV-1" : "1KHZ TEST  SP  ", pal.inkMuted);
    }

    // CH 03: VHS 1998 Deck Playback + Tracking Wave
    private static void renderVhs(char[] chars, int[] cols, int f, ThemePalette pal) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        putStr(chars, cols, 3, 3, (f % 2 == 0) ? "> PLAY       SP" : "  PLAY       SP", acc);
        putStr(chars, cols, 4, 3, String.format(Locale.US, "98-08-19  00:%02d", 10 + f), pal.inkPrimary);

        // Tracking waveform bars across screen
        char[] wave = { '_', '.', '-', '~', '^', '~', '-', '.' };
        StringBuilder wb = new StringBuilder(SCR_W);
        for (int i = 0; i < SCR_W; i++) {
            wb.append(wave[(i + f) % wave.length]);
        }
        putStr(chars, cols, 5, 2, wb.toString(), pal.inkSecondary);
        putStr(chars, cols, 6, 2, (f % 3 == 0) ? "-=- TRACKING -=- " : "=== HI-FI VHS ===", pal.inkMuted);

        String bar = "[=====>---------]";
        int pos = 1 + ((f * 13) / 12);
        StringBuilder pb = new StringBuilder("[" );
        for (int i = 0; i < 15; i++) pb.append(i == pos ? '>' : (i < pos ? '=' : '-'));
        pb.append(']');
        putStr(chars, cols, 7, 2, pb.toString(), acc);
    }

    // CH 04: Teletext P100 90s Broadcast Page
    private static void renderTeletext(char[] chars, int[] cols, int f, String hhmm, ThemePalette pal) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        putStr(chars, cols, 3, 2, "P100", acc);
        putStr(chars, cols, 3, 7, "TELETEXT", pal.inkPrimary);
        putStr(chars, cols, 3, 16, f % 2 == 0 ? "**" : "::", pal.inkMuted);

        putStr(chars, cols, 4, 3, "## ## == ", pal.inkSecondary);
        putStr(chars, cols, 4, 13, hhmm, acc);

        String ticker = "   >>> RETRO CRT TV 1999 LIVE CH-04 TELETEXT >>>   ";
        int off = f % (ticker.length() - SCR_W);
        putStr(chars, cols, 5, 2, ticker.substring(off, off + SCR_W), pal.inkPrimary);

        putStr(chars, cols, 6, 3, "101 NEWS  200 FX ", pal.inkSecondary);
        putStr(chars, cols, 7, 3, (f % 3 == 0) ? "300 WX    400 SYS" : "300 WX   >400 SYS", pal.inkMuted);
    }

    // CH 05: Classic 2000s DVD Screensaver Bouncing inside CRT
    private static void renderDvdBounce(char[] chars, int[] cols, int f, ThemePalette pal) {
        // 17x5 inner tube: logo "[DVD]" has width 5, valid x = 0..12, valid y = 0..4
        int[] xs = { 0, 2, 4, 6, 8, 10, 12, 10, 8, 6, 4, 2 };
        int[] ys = { 0, 1, 2, 3, 4, 3,  2,  1,  0, 1, 2, 3 };
        int x = xs[f % xs.length];
        int y = ys[f % ys.length];

        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int[] cycleCols = { acc, pal.inkPrimary, pal.levelColors[3], pal.inkSecondary };
        boolean cornerHit = (x == 0 || x == 12) && (y == 0 || y == 4);
        int dvdCol = cornerHit ? pal.inkPrimary : cycleCols[(f / 2) % cycleCols.length];

        // Subtle phosphor scanlines in empty screen background
        for (int r = 0; r < SCR_H; r++) {
            for (int c = 0; c < SCR_W; c++) {
                if ((r & 1) == 1 && ((c + f) % 4 == 0)) {
                    chars[(3 + r) * COLS + (2 + c)] = '.';
                    cols[(3 + r) * COLS + (2 + c)] = pal.bgElevated;
                }
            }
        }
        putStr(chars, cols, 3 + y, 2 + x, "[DVD]", dvdCol);
        if (cornerHit) {
            putStr(chars, cols, 7, 13, "CORNER", acc);
        }
    }
}
