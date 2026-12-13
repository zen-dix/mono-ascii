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
 * Animated ASCII Frost Snowman widget ("FROSTY // WINTER") in top hat & scarf
 * waving under falling snow. Tap cycles mood: CHILL, WAVING, BLIZZARD.
 */
public class SnowmanWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_STYLE = "com.mono.asciiwidgets.ACTION_XMAS_SNOWMAN";

    private static final int COLS = 22;
    private static final int ROWS = 10;

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] STYLE_NAMES = { "CHILL", "WAVING", "BLIZZARD" };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int style = Prefs.getSnowmanStyle(ctx);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, "SNOWMAN // " + STYLE_NAMES[style] + "  ↻");
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, style, pal, true);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], renderFrameSpannable(f, style, pal, false));
        }

        Intent ni = new Intent(ctx, SnowmanWidgetProvider.class);
        ni.setAction(ACTION_NEXT_STYLE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1955, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_STYLE.equals(intent.getAction())) {
            Prefs.setSnowmanStyle(context, (Prefs.getSnowmanStyle(context) + 1) % STYLE_NAMES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SnowmanWidgetProvider.class));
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
        int style = Prefs.getSnowmanStyle(ctx);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText("SNOWMAN // " + STYLE_NAMES[style], sf.w * 0.5f, 16f * s, tagP);
        }

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        buildFrame(2, style, pal, false, chars, cols);

        float top = clean ? 8f * s : 22f * s;
        float bh = sf.h - top - 8f * s;
        float fs = Math.max(5.5f * s, Math.min((sf.w - 16f * s) / (COLS * 0.62f), bh / (ROWS * 1.08f)));
        float cw = fs * 0.62f;
        float lh = fs * 1.08f;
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

    private static void buildFrame(int f, int style, ThemePalette pal, boolean isIdle, char[] chars, int[] cols) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int pri = pal.inkPrimary;
        int sec = pal.inkSecondary;
        int dim = pal.inkMuted;

        Arrays.fill(chars, ' ');
        Arrays.fill(cols, dim);

        // Snowfall backdrop
        int mod = (style == 2) ? 10 : 17;
        if (!isIdle) {
            for (int r = 0; r < ROWS - 1; r++) {
                for (int c = 0; c < COLS; c++) {
                    if ((c * 13 + r * 29 - f * 29 + 900) % mod == 0) {
                        chars[r * COLS + c] = ((c + r + f) % 3 == 0) ? '*' : '.';
                        cols[r * COLS + c] = sec;
                    }
                }
            }
        }

        boolean waveUp = !isIdle && (style == 1 ? (f % 2 == 0) : (f % 6 < 3));
        boolean wink = !isIdle && (f == 4 || f == 5);
        boolean scarfFly = !isIdle && (f % 4 >= 2);
        String eyeLine = wink ? "       ( ^> o )       " : "       ( o> o )       ";
        String torsoL = waveUp ? "    \\__(  o   )__/    " : "     /_(  o   )_\\     ";
        String broomTop = waveUp ? "  / " : "    ";
        if (style == 1 && !isIdle) {
            torsoL = (f % 3 == 0)
                    ? "    \\__(  o   )_\\     "
                    : (f % 3 == 1 ? "     /_(  o   )__/    " : "    \\__(  o   )__/    ");
        }
        String scarfTail = scarfFly ? "       ~~===~~~       " : "        ~===~         ";

        String[] art = {
            "        .____.        ",
            "        |____|        ",
            "      _[______]_      ",
            eyeLine,
            scarfTail,
            torsoL,
            "      (   o    )    | ",
            "     (    o     )  /|\\",
            "      \\________/  / | ",
            "  ~~~~~~~~~~~~~~~~~~~~"
        };
        if (broomTop.length() == 0) art[0] = art[0];

        for (int r = 0; r < ROWS; r++) {
            String row = art[r];
            for (int c = 0; c < COLS && c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch == ' ') continue;
                int idx = r * COLS + c;
                chars[idx] = ch;
                if (r <= 2) {
                    cols[idx] = (ch == '_' || ch == '|' || ch == '.') ? sec : pri;
                } else if (r == 3 && ch == '>') {
                    cols[idx] = acc; // carrot nose
                } else if (r == 4) {
                    cols[idx] = acc; // scarf
                } else if (r >= 6 && c >= 18) {
                    cols[idx] = dim; // broom
                } else if (ch == 'o') {
                    cols[idx] = acc; // coal buttons / eyes
                } else if (ch == '~') {
                    cols[idx] = sec;
                } else {
                    cols[idx] = pri;
                }
            }
        }
    }

    private static CharSequence renderFrameSpannable(int f, int style, ThemePalette pal, boolean isIdle) {
        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        buildFrame(f, style, pal, isIdle, chars, cols);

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
