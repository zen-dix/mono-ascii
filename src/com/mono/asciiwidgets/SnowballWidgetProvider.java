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
import java.util.Arrays;

/**
 * Animated ASCII Snowball Fight ("SNOWBALL // THROW"):
 * A bundled-up ASCII character scoops snow, winds up, and hurls snowballs
 * across a parabolic arc into a target / snowman or straight at the glass!
 * Tap toggles mode: DUEL vs SPLAT AT YOU.
 */
public class SnowballWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_XMAS_SNOWBALL";

    private static final int COLS = 28;
    private static final int ROWS = 8;

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] MODE_NAMES = { "SNOWBALL DUEL", "SPLAT AT YOU" };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 140; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getSnowballMode(ctx);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, "WINTER // " + MODE_NAMES[mode] + "  ↻");
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, mode, pal, true);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], renderFrameSpannable(f, mode, pal, false));
        }

        Intent ni = new Intent(ctx, SnowballWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1956, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setSnowballMode(context, (Prefs.getSnowballMode(context) + 1) % MODE_NAMES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SnowballWidgetProvider.class));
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
        int mode = Prefs.getSnowballMode(ctx);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText("WINTER // " + MODE_NAMES[mode], sf.w * 0.5f, 16f * s, tagP);
        }

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        buildFrame(5, mode, pal, false, chars, cols);

        float top = clean ? 8f * s : 22f * s;
        float bh = sf.h - top - 8f * s;
        float fs = Math.max(5.5f * s, Math.min((sf.w - 18f * s) / (COLS * 0.62f), bh / (ROWS * 1.12f)));
        float cw = fs * 0.62f;
        float lh = fs * 1.12f;
        float sx = (sf.w - COLS * cw) * 0.5f;
        float sy = top + (bh - ROWS * lh) * 0.5f + lh * 0.72f;
        Paint p = AsciiDraw.pooledMonoPaint(0, fs, pal.inkPrimary, true, Paint.Align.CENTER);
        for (int r = 0; r < ROWS; r++) {
            float y = sy + r * lh;
            for (int col = 0; col < COLS; col++) {
                char ch = chars[r * COLS + col];
                if (ch == ' ') continue;
                p.setColor(cols[r * COLS + col]);
                c.drawText(String.valueOf(ch), sx + (col + 0.5f) * cw, y, p);
            }
        }
        return sf.bitmap;
    }

    private static void putStr(char[] dst, int[] colDst, int row, int col, String s, int color) {
        if (row < 0 || row >= ROWS) return;
        for (int i = 0; i < s.length(); i++) {
            int cx = col + i;
            if (cx >= 0 && cx < COLS) {
                char ch = s.charAt(i);
                if (ch != ' ') {
                    dst[row * COLS + cx] = ch;
                    colDst[row * COLS + cx] = color;
                }
            }
        }
    }

    private static void buildFrame(int f, int mode, ThemePalette pal, boolean isIdle, char[] chars, int[] cols) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int pri = pal.inkPrimary;
        int sec = pal.inkSecondary;
        int dim = pal.inkMuted;

        Arrays.fill(chars, ' ');
        Arrays.fill(cols, dim);

        // Snowfall + snow ground
        if (!isIdle) {
            for (int r = 0; r < ROWS - 1; r++) {
                for (int c = 0; c < COLS; c++) {
                    if ((c * 19 + r * 23 - f * 23 + 900) % 21 == 0) {
                        chars[r * COLS + c] = '.';
                        cols[r * COLS + c] = dim;
                    }
                }
            }
        }
        putStr(chars, cols, 7, 0, "____.._____(oo)_____..______", sec);

        // Left thrower in beanie
        if (f <= 1 || isIdle) {
            // Scooping snow
            putStr(chars, cols, 3, 2, " .__.  ", acc);
            putStr(chars, cols, 4, 2, "(o_o)  ", pri);
            putStr(chars, cols, 5, 2, "/| |\\o ", pri);
            putStr(chars, cols, 6, 2, " / \\   ", sec);
        } else if (f == 2) {
            // Wind-up arm back
            putStr(chars, cols, 2, 2, " .__.  ", acc);
            putStr(chars, cols, 3, 2, "(>_<)  ", pri);
            putStr(chars, cols, 4, 1, "o\\| |- ", pri);
            putStr(chars, cols, 5, 2, " / \\   ", sec);
            putStr(chars, cols, 6, 2, "|   |  ", sec);
        } else if (f == 3) {
            // Release!
            putStr(chars, cols, 2, 2, " .__.   ", acc);
            putStr(chars, cols, 3, 2, "(^o^)>/ ", pri);
            putStr(chars, cols, 4, 2, " /| |   ", pri);
            putStr(chars, cols, 5, 2, " / \\    ", sec);
            putStr(chars, cols, 6, 2, "/   \\   ", sec);
        } else if (f >= 9) {
            // Laughing pose after hit!
            putStr(chars, cols, 2, 2, " .__. ! ", acc);
            putStr(chars, cols, 3, 2, "\\(^o^)/ ", pri);
            putStr(chars, cols, 4, 2, "  | |   ", pri);
            putStr(chars, cols, 5, 2, "  / \\   ", sec);
            putStr(chars, cols, 6, 2, " /   \\  ", sec);
        } else {
            // Watching throw fly
            putStr(chars, cols, 2, 2, " .__.   ", acc);
            putStr(chars, cols, 3, 2, "(o_o)/  ", pri);
            putStr(chars, cols, 4, 2, " /| |   ", pri);
            putStr(chars, cols, 5, 2, "  / \\   ", sec);
            putStr(chars, cols, 6, 2, " /   \\  ", sec);
        }

        if (mode == 1) {
            // SPLAT AT YOU mode: snowball grows bigger toward camera and splats!
            if (f == 4) {
                putStr(chars, cols, 3, 10, "o", acc);
            } else if (f == 5) {
                putStr(chars, cols, 2, 13, "(O)", acc);
            } else if (f == 6) {
                putStr(chars, cols, 2, 16, ".(O).", acc);
                putStr(chars, cols, 3, 17, "###", pri);
            } else if (f == 7 || f == 8) {
                putStr(chars, cols, 1, 14, "  *  (###)  * ", acc);
                putStr(chars, cols, 2, 14, " *  #######  *", pri);
                putStr(chars, cols, 3, 14, "   ####*####  ", acc);
                putStr(chars, cols, 4, 14, " *  ####### * ", pri);
                putStr(chars, cols, 5, 14, "  .  (###)  . ", sec);
            } else if (f >= 9) {
                putStr(chars, cols, 2, 15, "* SPLAT! *   ", acc);
                putStr(chars, cols, 3, 16, ".  o  *   . ", sec);
                putStr(chars, cols, 4, 17, "  .   o    ", dim);
            }
        } else {
            // DUEL mode: target friend/fort on right gets hit!
            boolean hit = (f >= 8 && f <= 10);
            String tFace = hit ? "(>_<)" : ((f == 6 || f == 7) ? "(O_O)" : "(^_^)");
            putStr(chars, cols, 2, 21, " .__. ", acc);
            putStr(chars, cols, 3, 21, tFace, pri);
            putStr(chars, cols, 4, 20, hit ? "\\/| |\\/" : " /| |\\ ", pri);
            putStr(chars, cols, 5, 21, " / \\  ", sec);
            putStr(chars, cols, 6, 20, "[=====]", dim);

            // Parabolic flying snowball frames 4..7
            if (f == 4) {
                putStr(chars, cols, 2, 10, "O", acc);
            } else if (f == 5) {
                putStr(chars, cols, 1, 13, "~O", acc);
            } else if (f == 6) {
                putStr(chars, cols, 1, 16, "~~O", acc);
            } else if (f == 7) {
                putStr(chars, cols, 2, 19, "*O", acc);
            } else if (f == 8) {
                putStr(chars, cols, 2, 19, "\\*/", acc);
                putStr(chars, cols, 3, 19, "*+*", acc);
            } else if (f == 9) {
                putStr(chars, cols, 1, 18, "* SPLAT *", acc);
                putStr(chars, cols, 4, 19, ".   .", sec);
            }
        }
    }

    private static CharSequence renderFrameSpannable(int f, int mode, ThemePalette pal, boolean isIdle) {
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        buildFrame(f, mode, pal, isIdle, chars, cols);

        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < ROWS; r++) {
            int off = r * COLS;
            int runStart = 0;
            int runCol = cols[off];
            for (int c = 0; c < COLS; c++) {
                sb.append(chars[off + c]);
                if (c > 0 && cols[off + c] != runCol) {
                    int base = sb.length() - (c + 1);
                    sb.setSpan(new ForegroundColorSpan(runCol), base + runStart, base + c, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    runStart = c;
                    runCol = cols[off + c];
                }
            }
            int base = sb.length() - COLS;
            sb.setSpan(new ForegroundColorSpan(runCol), base + runStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (r < ROWS - 1) sb.append('\n');
        }
        return sb;
    }
}
