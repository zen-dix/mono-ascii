package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Slender tall 1x4 (and 1x3) vertical portrait anime woman widget in shaded ASCII art.
 * Animates gently with wind-swept flowing hair, natural eye blinks, breathing sway,
 * and drifting sparkles across 8 crisp frames. Tap swaps 3 silhouettes:
 * EVENING // KITSUNE // VALKYRIE. Strictly obeys Mono / Accent palette and Clean Mode.
 */
public class AnimeTallWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_STYLE = "com.mono.asciiwidgets.ACTION_ANIME_TALL_STYLE";

    private static final int[] FRAME_IDS = {
        R.id.tall_f0, R.id.tall_f1, R.id.tall_f2, R.id.tall_f3,
        R.id.tall_f4, R.id.tall_f5, R.id.tall_f6, R.id.tall_f7
    };

    private static final String[] STYLE_NAMES = {
        "NOIR", "KITSUNE", "VALKYRIE"
    };

    // 26 cols wide x 40 rows tall — finely shaded slender anime silhouette
    private static final String[] POSE_EVENING = {
        "         .::::::.         ",
        "       .::::::::::.       ",
        "      :::::/  \\:::::      ",
        "     ::::|/    \\|::::     ",
        "     :::|  -  -  |:::     ",
        "     :::| ●    ● |:::     ",
        "     ::::\\  __  /::::     ",
        "     :::::`----':::::     ",
        "    :::::  |  |  :::::    ",
        "   .::::  /    \\  ::::.   ",
        "   ::::  /|    |\\  ::::   ",
        "  ::::  | | ## | |  ::::  ",
        "  ::::  |  ####  |  ::::  ",
        "  :::   \\  ####  /   :::  ",
        "   ::    \\  ##  /    ::   ",
        "   ::     |####|     ::   ",
        "   :     /######\\     :   ",
        "   :    /########\\    :   ",
        "       /#####/\\###\\       ",
        "      /#####/  \\###\\      ",
        "     /#####/    \\###\\     ",
        "     |####|      |###|    ",
        "     |####|      |###|    ",
        "     |###/   /|  |##/     ",
        "     |##/   / |  |#/      ",
        "     |#/   /  |  |/       ",
        "     |/   |   |  |        ",
        "    ./    |   |  |        ",
        "          |   |  |        ",
        "          |   | /|        ",
        "          |   |/ |        ",
        "          |   |  |        ",
        "          |## |  |        ",
        "          |## | #|        ",
        "          |## |/ |        ",
        "          |##/  /|        ",
        "         /___| /_|        "
    };

    private static final String[] POSE_KITSUNE = {
        "     /\\          /\\       ",
        "    /##\\  .:::. /##\\      ",
        "   |####|/:::::\\####|     ",
        "    \\:::/   \\   \\::/      ",
        "    :::|  -   -  |:::     ",
        "    :::|  ●   ●  |:::     ",
        "    ::::\\   ︶   /::::     ",
        "    :::::`-----':::::     ",
        "    ::::   | |   ::::     ",
        "   .:::  _/   \\_  :::.    ",
        "   :::  /|     |\\  :::    ",
        "   :::  \\ \\ # / /  :::    ",
        "   ::    \\ ### /    ::    ",
        "   ::    |#####|    ::    ",
        "   :     \\=###=/     :    ",
        "         /~###~\\          ",
        "        /#######\\         ",
        "       /#####/\\##\\        ",
        "      /#####/  \\##\\       ",
        "     /#####/    |##\\      ",
        "     |####|     |##|      ",
        "     |####|     |##|      ",
        "   ~ |###/  /|  |#/  ~    ",
        "  ~~ |##/  / |  |/  ~~    ",
        "  ~~ |#/  /  |  |  ~~~    ",
        "   ~ |/   |  |  | ~~~     ",
        "          |  |  | ~~      ",
        "          |  |  |         ",
        "          |  | /|         ",
        "          |  |/ |         ",
        "          |  |  |         ",
        "          |  |  |         ",
        "          |##|  |         ",
        "          |##| #|         ",
        "          |##|/ |         ",
        "          |##/ /|         ",
        "         /__/ /_|         "
    };

    private static final String[] POSE_VALKYRIE = {
        "         .======.   .::   ",
        "       .::::::::::.::::   ",
        "      :::::/  \\:::::::    ",
        "     ::::|/    \\|:::::    ",
        "     :::| ==  == |::::    ",
        "     :::| ●    ● |:::     ",
        "     ::::\\  __  /:::      ",
        "     :::::`----':::       ",
        "      :::: |==| :::       ",
        "     .::: /    \\ ::.      ",
        "    .::: /| ## |\\ ::.     ",
        "   .:::  ||####||  ::.    ",
        "   :::   \\ #### /   ::    ",
        "   ::     \\ ## /     :    ",
        "   ::     |====|     :    ",
        "   :     /######\\         ",
        "        /########\\        ",
        "       /####/\\####\\       ",
        "      /####/  \\####\\      ",
        "     |####|    |####|     ",
        "     |###/     \\###|      ",
        "     |##/       \\##|      ",
        "     |#/   /|    \\#|      ",
        "     |/   / |     \\|      ",
        "         /  |     |       ",
        "         |  |     |       ",
        "         |##|    #|       ",
        "         |##|   /#|       ",
        "         |##|  /##|       ",
        "         |##|  |##|       ",
        "         |##|  |##|       ",
        "         |##|  |##|       ",
        "         |##|  |##|       ",
        "         |#/   |#/        ",
        "         |/    |/         ",
        "        /__|  /__|        "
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

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anime_tall);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);

            Bitmap idleBmp = renderFrame(ctx, dp[0], dp[1], 0, style, clean, pal, true);
            rv.setImageViewBitmap(R.id.tall_idle, idleBmp);
            rv.setViewVisibility(R.id.tall_idle, awake ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.tall_flipper, awake ? View.VISIBLE : View.GONE);

            for (int f = 0; f < FRAME_IDS.length; f++) {
                Bitmap fb = (f == 0) ? idleBmp : renderFrame(ctx, dp[0], dp[1], f, style, clean, pal, false);
                rv.setImageViewBitmap(FRAME_IDS[f], fb);
            }

            Intent ni = new Intent(ctx, AnimeTallWidgetProvider.class);
            ni.setAction(ACTION_NEXT_STYLE);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, 1941, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            mgr.updateAppWidget(id, rv);
        }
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

    /** Studio gallery preview card renderer. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int style = Prefs.getAnimeTallStyle(ctx);
        return renderFrame(ctx, dpW, dpH, 1, style, clean, pal, true);
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frameIdx, int style,
                                      boolean clean, ThemePalette pal, boolean highRes) {
        // Keep flip frames tightly capped (38K px * 8 frames = ~300K px total, 100% Binder-safe)
        long cap = highRes ? 120_000L : 38_000L;
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, cap);
        Canvas c = sf.canvas;
        float w = sf.w;
        float h = sf.h;
        float s = sf.s;

        if (!clean) {
            Paint hdrP = AsciiDraw.pooledMonoPaint(0, Math.max(6.2f * s, 7.2f * s),
                    pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(STYLE_NAMES[style % STYLE_NAMES.length], w * 0.5f, 13f * s, hdrP);
        }

        String[] basePose = (style == 1) ? POSE_KITSUNE : (style == 2 ? POSE_VALKYRIE : POSE_EVENING);
        int rows = basePose.length;
        int cols = basePose[0].length();

        float topPad = clean ? 6f * s : 18f * s;
        float botPad = 6f * s;
        float availW = Math.max(36f, w - 8f * s);
        float availH = Math.max(80f, h - topPad - botPad);

        float cellRatio = 0.60f;
        float lineRatio = 1.04f;
        float fontSize = Math.max(4.0f, Math.min(availW / (cols * cellRatio), availH / (rows * lineRatio)));
        float cellW = fontSize * cellRatio;
        float lineH = fontSize * lineRatio;

        float blockW = cols * cellW;
        float blockH = rows * lineH;
        float startX = (w - blockW) * 0.5f;
        float startY = topPad + (availH - blockH) * 0.5f + lineH * 0.72f;

        double phase = (2.0 * Math.PI * frameIdx) / FRAME_IDS.length;
        boolean blinking = (frameIdx == 4);

        int hairCol = pal.inkSecondary;
        int outlineCol = pal.inkPrimary;
        int dressCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int eyeCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int sparkCol = pal.hasAccent ? pal.accent : pal.inkMuted;

        Paint cellP = AsciiDraw.pooledMonoPaint(1, fontSize, outlineCol, true, Paint.Align.CENTER);
        char[] one = new char[1];

        for (int r = 0; r < rows; r++) {
            String rowStr = basePose[r];
            // Graceful hair breeze sway & gentle hip/hem sway along lower skirt
            double swayFactor = (r <= 17) ? Math.sin(phase + r * 0.32) * 0.35 * cellW
                    : Math.sin(phase + r * 0.20) * 0.22 * cellW;
            float y = startY + r * lineH;

            for (int col = 0; col < rowStr.length(); col++) {
                char ch = rowStr.charAt(col);
                if (ch == ' ') continue;

                // Subtle wind ripple on outer hair columns
                float hairDrift = 0f;
                if (ch == ':' || ch == '.') {
                    hairDrift = (float) swayFactor;
                }

                // Natural eye blink on frame 4
                if (blinking && ch == '●') {
                    ch = '─';
                }

                int tint = outlineCol;
                if (ch == '#' || ch == '=') {
                    tint = dressCol;
                } else if (ch == ':' || ch == '.' || ch == '~') {
                    tint = hairCol;
                } else if (ch == '●' || ch == '─' && r == 5) {
                    tint = eyeCol;
                }

                one[0] = ch;
                cellP.setColor(tint);
                c.drawText(one, 0, 1, startX + (col + 0.5f) * cellW + hairDrift, y, cellP);
            }
        }

        // Gentle drifting ambient particles (* / .) rising smoothly around silhouette
        Paint spP = AsciiDraw.pooledMonoPaint(2, fontSize * 0.92f, sparkCol, true, Paint.Align.CENTER);
        for (int p = 0; p < 6; p++) {
            double prog = ((p / 6.0) + (frameIdx / (double) FRAME_IDS.length)) % 1.0;
            float px = (p % 2 == 0)
                    ? (startX + ((p * 3) % 5) * cellW)
                    : (startX + blockW - ((p * 3) % 5) * cellW);
            float py = topPad + availH * (float) (1.0 - prog);
            one[0] = (p % 2 == 0) ? '*' : '·';
            c.drawText(one, 0, 1, px, py, spP);
        }

        return sf.bitmap;
    }
}
