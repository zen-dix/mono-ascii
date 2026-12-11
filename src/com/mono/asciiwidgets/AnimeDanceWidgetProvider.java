package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.widget.RemoteViews;

public class AnimeDanceWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_SWAP = "com.mono.asciiwidgets.ACTION_DANCE_SWAP";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    // 8 keyframes: dancing anime girl with moving twin-tails, arms, skirt & music notes
    private static final String[][] GIRL_FRAMES = {
        {
            "  ♪    .---.     ",
            "     /(^ _ ^)\\   ",
            "   ~(  /| |\\  )  ",
            "      /_/_\\_\\    ",
            "       /   \\     ",
            "      d     b  ♫ "
        },
        {
            "      .---.   ♪  ",
            "    /( ^ _ ^)\\   ",
            "   (  \\| |/  )~  ",
            "      /_/_\\_\\    ",
            "       |   \\     ",
            "   ♫   b   d     "
        },
        {
            "  ♫   .---.      ",
            "   \\ /(^ ◡ ^)/   ",
            "   ~(  | |  )    ",
            "      /_/_\\_\\    ",
            "      /     \\    ",
            "     d       b ♪ "
        },
        {
            "      .---.    ♫ ",
            "    /( ^ ▽ ^)\\ / ",
            "   (   | |   )~  ",
            "      /_/_\\_\\    ",
            "       /   |     ",
            "  ♪   d    b     "
        },
        {
            " ♪    .---.      ",
            "   \\ /(^ ω ^)\\ / ",
            "   ~(  | |  )~   ",
            "      /_/_\\_\\    ",
            "       /   \\     ",
            "      b     d  ♫ "
        },
        {
            "     .---.    ♪  ",
            "   /(^ ◡ ^ )\\    ",
            "  ~(  /| |\\  )   ",
            "     /_/_\\_\\     ",
            "      \\   /      ",
            "  ♫    d b       "
        },
        {
            "  ♫  .---.       ",
            "   /( ^ _ ^)\\ /  ",
            "   (  \\| |  )~   ",
            "     /_/_\\_\\     ",
            "      /   \\      ",
            "     d     b  ♪  "
        },
        {
            "     .---.   ♫   ",
            "   /(^ ▽ ^)\\     ",
            "  ~(  /| |\\ )~   ",
            "     /_/_\\_\\     ",
            "      |   |      ",
            "  ♪   d   b      "
        }
    };

    // 8 keyframes: cute neko cat vibing
    private static final String[][] CAT_FRAMES = {
        {
            " ♪   /\\_/\\       ",
            "    ( ^.^ )  ~   ",
            "    (  >  ) /    ",
            "    /|   |\\      ",
            "   (_|___|_ ) ♫  "
        },
        {
            "    /\\_/\\     ♪  ",
            "   ( ^w^ )   ~   ",
            "   (  <  )  /    ",
            "   /|   |\\       ",
            " ♫ (_|___|_ )    "
        },
        {
            " ♫  /\\_/\\        ",
            "   ( o.o )  ~    ",
            "  /(  v  )       ",
            "   /|   |\\       ",
            "  (_|___|_ )  ♪  "
        },
        {
            "    /\\_/\\    ♫   ",
            "   ( ^▽^ )   ~   ",
            "   (  ^  ) \\     ",
            "   /|   |\\       ",
            " ♪ (_|___|_ )    "
        },
        {
            " ♪  /\\_/\\        ",
            "   ( >.< )  ~    ",
            "   /( v )\\       ",
            "   /|   |\\       ",
            "  (_|___|_ ) ♫   "
        },
        {
            "    /\\_/\\    ♪   ",
            "   ( ^.^ )  ~    ",
            "   (  <  ) /     ",
            "   /|   |\\       ",
            " ♫ (_|___|_ )    "
        },
        {
            " ♫  /\\_/\\        ",
            "   ( ^ω^ )   ~   ",
            "   (  >  )\\      ",
            "   /|   |\\       ",
            "  (_|___|_ )  ♪  "
        },
        {
            "    /\\_/\\    ♫   ",
            "   ( o_o )  ~    ",
            "  /(  -  )       ",
            "   /|   |\\       ",
            " ♪ (_|___|_ )    "
        }
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_anim8_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim8_fast);

            Bitmap bg = AsciiDraw.create(ctx, dp[0], dp[1]).bitmap;
            AsciiDraw.applyScanlines(ctx, bg);
            rv.setImageViewBitmap(R.id.anim_bg, bg);

            for (int f = 0; f < FRAME_IDS.length; f++) {
                rv.setImageViewBitmap(FRAME_IDS[f], renderFrame(ctx, dp[0], dp[1], f));
            }

            Intent si = new Intent(ctx, AnimeDanceWidgetProvider.class);
            si.setAction(ACTION_SWAP);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, 1301, si, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_SWAP.equals(intent.getAction())) {
            Prefs.setDanceStyle(context, (Prefs.getDanceStyle(context) + 1) % 2);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, AnimeDanceWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        drawDance(ctx, sf.canvas, sf.w, sf.h, sf.s, sf.pal, 0);
        return sf.bitmap;
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        float s = 1.35f;
        int w = Math.max(120, Math.min(260, Math.round(dpW * s)));
        int h = Math.max(96, Math.min(260, Math.round(dpH * s)));
        float scale = w / (float) Math.max(1, dpW);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawDance(ctx, c, w, h, scale, ThemePalette.resolve(ctx), frameIdx);
        return bmp;
    }

    private static void drawDance(Context ctx, Canvas c, float w, float h, float s,
                                  ThemePalette pal, int frameIdx) {
        boolean cat = Prefs.getDanceStyle(ctx) == 1;
        String[][] bank = cat ? CAT_FRAMES : GIRL_FRAMES;
        String[] lines = bank[frameIdx % bank.length];
        int cols = lines[0].length();
        int rows = lines.length;
        float fontSize = Math.max(6.8f * s, Math.min((w - 18f * s) / (cols * 0.62f), (h - 20f * s) / (rows * 1.25f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.25f;
        float startX = (w - cols * cellW) * 0.5f;
        float startY = (h - rows * lineH) * 0.5f + lineH * 0.72f;

        AsciiDraw.drawAsciiBlock(c, lines, startX, startY, fontSize, lineH, cellW, pal.inkPrimary, true);
    }
}
