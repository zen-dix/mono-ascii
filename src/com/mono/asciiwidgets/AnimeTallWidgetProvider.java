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
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Slender tall 1x4 (and 1x3) vertical portrait anime woman widget.
 * Uses pure vector TextView ViewFlipper on home screen (0 Bitmaps, zero blur, <10KB IPC)
 * with wind-swept hair animation, eye blinks, and 3 silhouettes (NOIR / KITSUNE / VALKYRIE).
 */
public class AnimeTallWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_STYLE = "com.mono.asciiwidgets.ACTION_ANIME_TALL_STYLE";

    private static final int COLS = 22;
    private static final int[] FRAME_IDS = {
        R.id.tall_f0, R.id.tall_f1, R.id.tall_f2, R.id.tall_f3,
        R.id.tall_f4, R.id.tall_f5, R.id.tall_f6, R.id.tall_f7
    };

    private static final String[] STYLE_NAMES = {
        "NOIR", "KITSUNE", "VALKYRIE"
    };

    // 22 cols wide x 34 rows tall — sharp slender silhouette designed for 1x4 columns
    private static final String[] POSE_EVENING = {
        "       .::::::.       ",
        "     .::::::::::.     ",
        "    ::::/   \\:::::    ",
        "   :::|/     \\|:::    ",
        "   ::|  ─   ─  |::    ",
        "   ::|  ●   ●  |::    ",
        "   :::\\   __  /:::    ",
        "    :::`-----':::     ",
        "   ::::  | |  ::::    ",
        "  .:::  /   \\  :::.   ",
        "  :::  /|   |\\  :::   ",
        "  ::: | | # | | :::   ",
        "  ::: |  ###  | :::   ",
        "   ::  \\ ### /  ::    ",
        "   ::   \\ # /   ::    ",
        "    :    |#|    :     ",
        "    :   /###\\   :     ",
        "       /#####\\        ",
        "      /###/\\##\\       ",
        "     /###/  \\##\\      ",
        "     |##|    |##|     ",
        "     |##|    |##|     ",
        "     |#/  /| |#/      ",
        "     |/  / | |/       ",
        "        /  | |        ",
        "       |   | |        ",
        "       |   | |        ",
        "       |   |/|        ",
        "       |   / |        ",
        "       |# |  |        ",
        "       |# | #|        ",
        "       |# |/ |        ",
        "       |#/  /|        ",
        "      /__| /_|        "
    };

    private static final String[] POSE_KITSUNE = {
        "    /\\        /\\      ",
        "   /##\\ .:::. /##\\    ",
        "  |####/:::::\\####|   ",
        "   \\::/   \\   \\::/    ",
        "   ::|  ─   ─  |::    ",
        "   ::|  ●   ●  |::    ",
        "   :::\\   ︶   /:::    ",
        "   ::::`-----'::::    ",
        "    :::  | |  :::     ",
        "   .:: _/   \\_ ::.    ",
        "   :: /|     |\\ ::    ",
        "   :: \\ \\ # / / ::    ",
        "    :  \\ ### /  :     ",
        "    :  |#####|  :     ",
        "       \\=###=/        ",
        "       /~###~\\        ",
        "      /#######\\       ",
        "     /###/\\###\\       ",
        "    /###/  \\###\\      ",
        "    |###|   |##|      ",
        " ~  |###/ /||##|  ~   ",
        " ~~ |##/ / ||#/  ~~   ",
        " ~~ |#/ /  ||/  ~~~   ",
        "  ~ |/  |  |    ~~    ",
        "        |  |  |       ",
        "        |  | /|       ",
        "        |  |/ |       ",
        "        |  |  |       ",
        "        |  |  |       ",
        "        |##|  |       ",
        "        |##| #|       ",
        "        |##|/ |       ",
        "        |##/ /|       ",
        "       /__/ /_|       "
    };

    private static final String[] POSE_VALKYRIE = {
        "       .=====.  .::   ",
        "     .:::::::::.:::   ",
        "    ::::/   \\:::::    ",
        "   :::|/     \\|:::    ",
        "   ::| ==   == |::    ",
        "   ::|  ●   ●  |::    ",
        "   :::\\   __  /::     ",
        "    :::`-----'::      ",
        "     ::: |=| ::       ",
        "    .:: /   \\ :.      ",
        "   .:: /| # |\\ :.     ",
        "   ::  ||###||  :     ",
        "   ::  \\ ### /  :     ",
        "    :   \\ # /         ",
        "    :   |===|         ",
        "       /#####\\        ",
        "      /###/\\##\\       ",
        "     /###/  \\##\\      ",
        "     |##|    |##|     ",
        "     |#/     \\##|     ",
        "     |/  /|   \\#|     ",
        "        / |    \\|     ",
        "        | |    |      ",
        "        |#|   #|      ",
        "        |#|  /#|      ",
        "        |#| /##|      ",
        "        |#||##|       ",
        "        |#||##|       ",
        "        |#||##|       ",
        "        |#||##|       ",
        "        |#/|#/        ",
        "        |/ |/         ",
        "       /__|__|        ",
        "                      "
    };

    @Override protected int getDefaultWidthDp() { return 88; }
    @Override protected int getDefaultHeightDp() { return 316; }
    @Override protected int getLayoutId() { return R.layout.widget_anime_tall; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int style = Prefs.getAnimeTallStyle(ctx);
        String[] basePose = (style == 1) ? POSE_KITSUNE : (style == 2 ? POSE_VALKYRIE : POSE_EVENING);

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            float availW = Math.max(40f, dp[0] - 8f);
            float availH = Math.max(120f, dp[1] - (clean ? 14f : 26f));
            float spFromW = availW / (COLS * 0.62f);
            float spFromH = availH / (basePose.length * 0.98f);
            float fontSizeSp = Math.max(3.8f, Math.min(10.5f, Math.min(spFromW, spFromH)));

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anime_tall);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
            rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
            if (!clean) {
                rv.setTextViewText(R.id.anim_tag, STYLE_NAMES[style % STYLE_NAMES.length]);
                rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
            }

            CharSequence idleText = renderSpannableFrame(basePose, 0, pal);
            rv.setTextViewText(R.id.tall_idle, idleText);
            rv.setTextViewTextSize(R.id.tall_idle, TypedValue.COMPLEX_UNIT_SP, fontSizeSp);
            rv.setViewVisibility(R.id.tall_idle, awake ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.tall_flipper, awake ? View.VISIBLE : View.GONE);

            for (int f = 0; f < FRAME_IDS.length; f++) {
                CharSequence cs = (f == 0) ? idleText : renderSpannableFrame(basePose, f, pal);
                rv.setTextViewText(FRAME_IDS[f], cs);
                rv.setTextViewTextSize(FRAME_IDS[f], TypedValue.COMPLEX_UNIT_SP, fontSizeSp);
            }

            Intent ni = new Intent(ctx, AnimeTallWidgetProvider.class);
            ni.setAction(ACTION_NEXT_STYLE);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, 1941, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            mgr.updateAppWidget(id, rv);
        }
    }

    private static CharSequence renderSpannableFrame(String[] pose, int frameIdx, ThemePalette pal) {
        int rows = pose.length;
        int shift = (frameIdx == 1 || frameIdx == 2) ? 1 : ((frameIdx == 5 || frameIdx == 6) ? -1 : 0);
        boolean blink = (frameIdx == 4);
        int sparkRow = (rows - 1 - ((frameIdx * 4) % rows));
        int sparkCol = (frameIdx % 2 == 0) ? 1 : (COLS - 2);

        int outlineCol = pal.inkPrimary;
        int hairCol = pal.inkSecondary;
        int accentCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int sparkTint = pal.hasAccent ? pal.accent : pal.inkMuted;

        SpannableStringBuilder sb = new SpannableStringBuilder();
        char[] rowChars = new char[COLS];
        for (int r = 0; r < rows; r++) {
            if (r > 0) sb.append('\n');
            int rowStart = sb.length();
            String src = pose[r];
            for (int c = 0; c < COLS; c++) {
                rowChars[c] = (c < src.length()) ? src.charAt(c) : ' ';
            }
            // Subtle wind drift on outer hair strands
            if (shift != 0 && r >= 2 && r <= 14) {
                if (shift > 0) {
                    for (int c = COLS - 2; c >= 1; c--) {
                        if (rowChars[c] == ' ' && (rowChars[c - 1] == ':' || rowChars[c - 1] == '.')) {
                            rowChars[c] = rowChars[c - 1];
                            rowChars[c - 1] = ' ';
                        }
                    }
                } else {
                    for (int c = 1; c < COLS - 1; c++) {
                        if (rowChars[c] == ' ' && (rowChars[c + 1] == ':' || rowChars[c + 1] == '.')) {
                            rowChars[c] = rowChars[c + 1];
                            rowChars[c + 1] = ' ';
                        }
                    }
                }
            }
            if (blink && r == 5) {
                for (int c = 0; c < COLS; c++) {
                    if (rowChars[c] == '●') rowChars[c] = '─';
                }
            }
            if (r == sparkRow && rowChars[sparkCol] == ' ') {
                rowChars[sparkCol] = (frameIdx % 3 == 0) ? '*' : '·';
            }

            sb.append(new String(rowChars));
            sb.setSpan(new ForegroundColorSpan(outlineCol), rowStart, rowStart + COLS, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            for (int c = 0; c < COLS; c++) {
                char ch = rowChars[c];
                if (ch == '#' || ch == '=' || ch == '●') {
                    sb.setSpan(new ForegroundColorSpan(accentCol), rowStart + c, rowStart + c + 1,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (ch == ':' || ch == '.') {
                    sb.setSpan(new ForegroundColorSpan(hairCol), rowStart + c, rowStart + c + 1,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (ch == '*' || ch == '·') {
                    sb.setSpan(new ForegroundColorSpan(sparkTint), rowStart + c, rowStart + c + 1,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
        }
        return sb;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_STYLE.equals(intent.getAction())) {
            Prefs.setAnimeTallStyle(context, (Prefs.getAnimeTallStyle(context) + 1) % STYLE_NAMES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, AnimeTallWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Crisp high-res Studio preview card renderer. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, 280_000L);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        boolean clean = Prefs.isCleanArt(ctx);
        int style = Prefs.getAnimeTallStyle(ctx);
        String[] basePose = (style == 1) ? POSE_KITSUNE : (style == 2 ? POSE_VALKYRIE : POSE_EVENING);

        if (!clean) {
            Paint hdrP = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted,
                    true, Paint.Align.CENTER);
            c.drawText(STYLE_NAMES[style % STYLE_NAMES.length], sf.w * 0.5f, 15f * s, hdrP);
        }

        float topPad = clean ? 8f * s : 21f * s;
        float botPad = 8f * s;
        float availW = Math.max(40f, sf.w - 10f * s);
        float availH = Math.max(80f, sf.h - topPad - botPad);
        float fontSize = Math.max(4.4f * s, Math.min(availW / (COLS * 0.61f), availH / (basePose.length * 1.04f)));
        float cellW = fontSize * 0.61f;
        float lineH = fontSize * 1.04f;
        float startX = (sf.w - COLS * cellW) * 0.5f;
        float startY = topPad + (availH - basePose.length * lineH) * 0.5f + lineH * 0.72f;

        Paint cellP = AsciiDraw.pooledMonoPaint(1, fontSize, pal.inkPrimary, true, Paint.Align.CENTER);
        char[] one = new char[1];
        for (int r = 0; r < basePose.length; r++) {
            float y = startY + r * lineH;
            String ln = basePose[r];
            for (int col = 0; col < ln.length(); col++) {
                char ch = ln.charAt(col);
                if (ch == ' ') continue;
                int tint = pal.inkPrimary;
                if (ch == '#' || ch == '=' || ch == '●') tint = pal.hasAccent ? pal.accent : pal.inkPrimary;
                else if (ch == ':' || ch == '.') tint = pal.inkSecondary;
                cellP.setColor(tint);
                one[0] = ch;
                c.drawText(one, 0, 1, startX + (col + 0.5f) * cellW, y, cellP);
            }
        }
        return sf.bitmap;
    }
}
