package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.RemoteViews;

public class MemeCatWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_CAT = "com.mono.asciiwidgets.ACTION_NEXT_MEME_CAT";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    private static final String[] CAT_TITLES = {
        "OIIA SPIN", "MAXWELL", "POP CAT", "BONGO CAT"
    };

    // 4 animated meme cats x 8 frames
    private static final String[][][] MEME_CATS = {
        // 0: OIIA Spinning Cat (full 360 rotation!)
        {
            {
                "   /\\___/\\   ",
                "  (  o.o  )  ",
                "  (  =^=  )  ",
                "  /|     |\\  ",
                " (_|_____|_) ",
                "  o i i a i  "
            },
            {
                "    /\\__/\\   ",
                "   (   o.o)  ",
                "   (   =^=)  ",
                "   /|    |\\  ",
                "  (_|____|_) ",
                "   i i a i o "
            },
            {
                "     /\\/\\    ",
                "    (  | )   ",
                "    (  | )   ",
                "    (  | )~  ",
                "    (__|_)   ",
                "  i a i o i  "
            },
            {
                "   /\\__/\\    ",
                "  (      )   ",
                "  (      )   ",
                "  /|    |\\~  ",
                " (_|____|_)  ",
                "  a i o i i  "
            },
            {
                "   /\\___/\\   ",
                "  (       )  ",
                "  (   ~   )  ",
                "  /|     |\\  ",
                " (_|_____|_) ",
                "  i o i i a  "
            },
            {
                "   /\\__/\\    ",
                "  (o.o   )   ",
                "  (=^=   )   ",
                "  /|    |\\   ",
                " (_|____|_)  ",
                "  o i i a i  "
            },
            {
                "    /\\/\\     ",
                "   ( |  )    ",
                "   ( |  )    ",
                "  ~( |  )    ",
                "   (_|__)    ",
                "  i i a i o  "
            },
            {
                "   /\\__/\\    ",
                "  ( o.o  )   ",
                "  ( =^=  )   ",
                "  /|    |\\   ",
                " (_|____|_)  ",
                "  a i o i i  "
            }
        },
        // 1: Maxwell Spinning Loaf
        {
            {
                "   /\\___/\\   ",
                "  (  o_o  )  ",
                " /  =====  \\ ",
                "|___________|",
                "  [MAXWELL]  "
            },
            {
                "    /\\__/\\   ",
                "   (   o_o)  ",
                "  /  ===== \\ ",
                " |__________|",
                "  [MAXWELL]  "
            },
            {
                "     /\\/\\    ",
                "    (  o )   ",
                "    |====|~  ",
                "    |____|   ",
                "  [MAXWELL]  "
            },
            {
                "    /\\__/\\   ",
                "   (      )  ",
                "  /  ~~~~  \\ ",
                " |__________|",
                "  [MAXWELL]  "
            },
            {
                "   /\\___/\\   ",
                "  (       )  ",
                " /   ~~~   \\ ",
                "|___________|",
                "  [MAXWELL]  "
            },
            {
                "   /\\__/\\    ",
                "  (o_o   )   ",
                " / =====  \\  ",
                "|__________| ",
                "  [MAXWELL]  "
            },
            {
                "     /\\/\\    ",
                "    ( o  )   ",
                "   ~|====|   ",
                "    |____|   ",
                "  [MAXWELL]  "
            },
            {
                "   /\\__/\\    ",
                "  ( o_o  )   ",
                " / =====  \\  ",
                "|__________| ",
                "  [MAXWELL]  "
            }
        },
        // 2: Pop Cat
        {
            {
                "   /\\___/\\   ",
                "  (  o.o  )  ",
                "  (   -   )  ",
                "  /       \\  ",
                "    ·   ·    "
            },
            {
                "   /\\___/\\   ",
                "  (  O.O  )  ",
                "  (  (O)  )  ",
                "  /       \\  ",
                "    *POP*    "
            },
            {
                "   /\\___/\\   ",
                "  (  o.o  )  ",
                "  (   -   )  ",
                "  /       \\  ",
                "    ·   ·    "
            },
            {
                "   /\\___/\\   ",
                "  (  O.O  )  ",
                "  (  (O)  )  ",
                "  /       \\  ",
                "    *POP*    "
            },
            {
                "   /\\___/\\   ",
                "  (  ^.^  )  ",
                "  (   -   )  ",
                "  /       \\  ",
                "    ·   ·    "
            },
            {
                "   /\\___/\\   ",
                "  (  O.O  )  ",
                "  (  (O)  )  ",
                "  /       \\  ",
                "   *POP!*    "
            },
            {
                "   /\\___/\\   ",
                "  (  o.o  )  ",
                "  (   -   )  ",
                "  /       \\  ",
                "    ·   ·    "
            },
            {
                "   /\\___/\\   ",
                "  (  O.O  )  ",
                "  (  (O)  )  ",
                "  /       \\  ",
                "   *POP!*    "
            }
        },
        // 3: Bongo Cat
        {
            {
                "   /\\___/\\   ",
                "  (  ^.^  )  ",
                "  /|     |\\  ",
                " |=========| ",
                "  TAP · · ·  "
            },
            {
                "   /\\___/\\   ",
                "  (  ^.^  )  ",
                "  /|     |__ ",
                " |=========| ",
                "  · · · BAM! "
            },
            {
                "   /\\___/\\   ",
                "  (  ^ω^  )  ",
                " __|     |\\  ",
                " |=========| ",
                "  BAM! · · · "
            },
            {
                "   /\\___/\\   ",
                "  (  ^▽^  )  ",
                " __|     |__ ",
                " |=========| ",
                "  *BONGO!*   "
            },
            {
                "   /\\___/\\   ",
                "  (  ^.^  )  ",
                "  /|     |\\  ",
                " |=========| ",
                "  · · · · ·  "
            },
            {
                "   /\\___/\\   ",
                "  (  ^.^  )  ",
                " __|     |\\  ",
                " |=========| ",
                "  BAM! · · · "
            },
            {
                "   /\\___/\\   ",
                "  (  ^ω^  )  ",
                "  /|     |__ ",
                " |=========| ",
                "  · · · BAM! "
            },
            {
                "   /\\___/\\   ",
                "  (  >▽<  )  ",
                " __|     |__ ",
                " |=========| ",
                "  *BONGO!*   "
            }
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

            Intent ni = new Intent(ctx, MemeCatWidgetProvider.class);
            ni.setAction(ACTION_NEXT_CAT);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, 1401, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_CAT.equals(intent.getAction())) {
            int next = (getCatIdx(context) + 1) % MEME_CATS.length;
            context.getSharedPreferences("mono_ascii_prefs", Context.MODE_PRIVATE)
                    .edit().putInt("meme_cat_idx", next).apply();
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, MemeCatWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false);
            }
        }
    }

    private static int getCatIdx(Context ctx) {
        return Math.abs(ctx.getSharedPreferences("mono_ascii_prefs", Context.MODE_PRIVATE)
                .getInt("meme_cat_idx", 0)) % MEME_CATS.length;
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        drawCat(ctx, sf.canvas, sf.w, sf.h, sf.s, sf.pal, 0);
        return sf.bitmap;
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        float s = 1.35f;
        int w = Math.max(120, Math.min(260, Math.round(dpW * s)));
        int h = Math.max(96, Math.min(260, Math.round(dpH * s)));
        float scale = w / (float) Math.max(1, dpW);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawCat(ctx, c, w, h, scale, ThemePalette.resolve(ctx), frameIdx);
        return bmp;
    }

    private static void drawCat(Context ctx, Canvas c, float w, float h, float s,
                                ThemePalette pal, int frameIdx) {
        int catIdx = getCatIdx(ctx);
        String[] lines = MEME_CATS[catIdx][frameIdx % 8];

        Paint tagP = AsciiDraw.monoPaint(7.5f * s, pal.inkMuted, true);
        tagP.setTextAlign(Paint.Align.CENTER);
        c.drawText(CAT_TITLES[catIdx] + "  ↻", w * 0.5f, 18f * s, tagP);

        int cols = lines[0].length();
        int rows = lines.length;
        float bodyTop = 26f * s;
        float bodyH = Math.max(40f * s, h - bodyTop - 10f * s);
        float fontSize = Math.max(6.8f * s, Math.min((w - 20f * s) / (cols * 0.62f), bodyH / (rows * 1.24f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.24f;
        float startX = (w - cols * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - rows * lineH) * 0.5f + lineH * 0.72f;

        AsciiDraw.drawAsciiBlock(c, lines, startX, startY, fontSize, lineH, cellW, pal.inkPrimary, true);
    }
}
