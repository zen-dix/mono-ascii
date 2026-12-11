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

public class MemeCatWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_CAT = "com.mono.asciiwidgets.ACTION_NEXT_MEME_CAT";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    private static final String[] CAT_TITLES = {
        "OIIA SPIN  ↻", "MAXWELL  ↻", "POP CAT  ↻", "BONGO CAT  ↻"
    };

    private static final String[][][] MEME_CATS = {
        // 0: OIIA Spinning Cat (full 360 rotation)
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
                "  (       )  ",
                "  /|     |\\  ",
                " (_|_____|_) ",
                "  i o i i a  "
            },
            {
                "    /\\__/\\   ",
                "   (     )   ",
                "   (     )   ",
                "  ~/|   |\\   ",
                "  (_|___|_)  ",
                "  o i i a i  "
            },
            {
                "     /\\/\\    ",
                "    ( |  )   ",
                "    ( |  )   ",
                "   ~( |  )   ",
                "    (_|__)   ",
                "  i a i i o  "
            },
            {
                "   /\\__/\\    ",
                "  (o.o   )   ",
                "  (=^=   )   ",
                "  /|    |\\   ",
                " (_|____|_)  ",
                "  i i a i o  "
            }
        },
        // 1: Maxwell Spinning Cat
        {
            {
                "   /\\___/\\   ",
                "  (=^ . ^=)  ",
                "   |     |   ",
                "  /_______\\  ",
                " [ MAXWELL ] ",
                "  ~ ~ ~ ~ ~  "
            },
            {
                "    /\\__/\\   ",
                "   ( ^ .^=)  ",
                "    |    |   ",
                "   /______\\  ",
                " [ MAXWELL ] ",
                " ~ ~ ~ ~ ~   "
            },
            {
                "     /\\/\\    ",
                "    ( .^=)   ",
                "    |   |    ",
                "   /_____\\   ",
                " [ MAXWELL ] ",
                "  ~ ~ ~ ~ ~  "
            },
            {
                "    /\\__/\\   ",
                "   (     )   ",
                "    |   |    ",
                "   /_____\\   ",
                " [ MAXWELL ] ",
                "   ~ ~ ~ ~ ~ "
            },
            {
                "   /\\___/\\   ",
                "  (       )  ",
                "   |  ~  |   ",
                "  /_______\\  ",
                " [ MAXWELL ] ",
                "  ~ ~ ~ ~ ~  "
            },
            {
                "   /\\__/\\    ",
                "  (     )    ",
                "   |   |     ",
                "  /_____\\    ",
                " [ MAXWELL ] ",
                " ~ ~ ~ ~ ~   "
            },
            {
                "    /\\/\\     ",
                "   (=^. )    ",
                "    |  |     ",
                "   /____\\    ",
                " [ MAXWELL ] ",
                "  ~ ~ ~ ~ ~  "
            },
            {
                "   /\\__/\\    ",
                "  (=^. ^ )   ",
                "   |    |    ",
                "  /______\\   ",
                " [ MAXWELL ] ",
                "   ~ ~ ~ ~ ~ "
            }
        },
        // 2: Pop Cat (Closed / POP!)
        {
            {
                "   /\\___/\\   ",
                "  (  o . o)  ",
                "  (   -   )  ",
                "  /|     |\\  ",
                "             ",
                "   . . .     "
            },
            {
                "   /\\___/\\   ",
                "  (  O   O)  ",
                "  (  (O)  )  ",
                "  /|     |\\  ",
                "  *  POP! *  ",
                "             "
            },
            {
                "   /\\___/\\   ",
                "  (  o . o)  ",
                "  (   -   )  ",
                "  /|     |\\  ",
                "             ",
                "     . . .   "
            },
            {
                "   /\\___/\\   ",
                "  (  O   O)  ",
                "  (  (O)  )  ",
                "  /|     |\\  ",
                "  *  POP! *  ",
                "   *     *   "
            },
            {
                "   /\\___/\\   ",
                "  (  o . o)  ",
                "  (   _   )  ",
                "  /|     |\\  ",
                "             ",
                "  . . . .    "
            },
            {
                "   /\\___/\\   ",
                "  (  O   O)  ",
                "  (  (O)  )  ",
                "  /|     |\\  ",
                "  * POP!  *  ",
                "    *   *    "
            },
            {
                "   /\\___/\\   ",
                "  (  o . o)  ",
                "  (   -   )  ",
                "  /|     |\\  ",
                "             ",
                "   . . .     "
            },
            {
                "   /\\___/\\   ",
                "  (  O   O)  ",
                "  (  (O)  )  ",
                "  /|     |\\  ",
                "  * POP!  *  ",
                "  *     *    "
            }
        },
        // 3: Bongo Cat (alternating paws)
        {
            {
                "   /\\___/\\   ",
                "  ( ^ . ^ )  ",
                "  \\|     |   ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  *       .  "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ ▽ ^ )  ",
                "   |     |/  ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  .   TAP!   "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ . ^ )  ",
                "  \\|     |   ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  TAP!    .  "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ ω ^ )  ",
                "  \\|     |/  ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  *  BOOM! * "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ . ^ )  ",
                "   |     |/  ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  .   TAP!   "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ ▽ ^ )  ",
                "  \\|     |   ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  TAP!    *  "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ . ^ )  ",
                "   |     |   ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  .       .  "
            },
            {
                "   /\\___/\\   ",
                "  ( ^ ω ^ )  ",
                "  \\|     |/  ",
                " __\\_____\\__ ",
                " |  BONGO  | ",
                "  *  TAP!  * "
            }
        }
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_anim8_fast; }

    private static String joinLines(String[] lines) {
        StringBuilder sb = new StringBuilder(120);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines[i]);
        }
        return sb.toString();
    }

    /** Zero-bitmap TextView ViewFlipper — auto-pauses when screen is off or locked. */
    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int catIdx = Prefs.getMemeCatIndex(ctx);
        String[][] bank = MEME_CATS[catIdx];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim8_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, CAT_TITLES[catIdx]);
            rv.setTextColor(R.id.anim_tag, pal.inkMuted);
        }

        int artCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        rv.setTextViewText(R.id.anim_idle, joinLines(bank[0]));
        rv.setTextColor(R.id.anim_idle, artCol);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], joinLines(bank[f % bank.length]));
            rv.setTextColor(FRAME_IDS[f], artCol);
        }

        Intent ni = new Intent(ctx, MemeCatWidgetProvider.class);
        ni.setAction(ACTION_NEXT_CAT);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1401, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_CAT.equals(intent.getAction())) {
            Prefs.setMemeCatIndex(context, (Prefs.getMemeCatIndex(context) + 1) % MEME_CATS.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, MemeCatWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Used for Studio preview card. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        drawCat(ctx, sf.canvas, sf.w, sf.h, sf.s, sf.pal, 0);
        return sf.bitmap;
    }

    private static void drawCat(Context ctx, Canvas c, float w, float h, float s,
                                ThemePalette pal, int frameIdx) {
        boolean clean = Prefs.isCleanArt(ctx);
        int catIdx = Prefs.getMemeCatIndex(ctx);
        String[] lines = MEME_CATS[catIdx][frameIdx % 8];

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.5f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(CAT_TITLES[catIdx], w * 0.5f, 18f * s, tagP);
        }

        int cols = lines[0].length();
        int rows = lines.length;
        float bodyTop = clean ? 8f * s : 26f * s;
        float bodyH = Math.max(40f * s, h - bodyTop - 10f * s);
        float fontSize = Math.max(6.8f * s, Math.min((w - 20f * s) / (cols * 0.62f), bodyH / (rows * 1.24f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.24f;
        float startX = (w - cols * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - rows * lineH) * 0.5f + lineH * 0.72f;

        AsciiDraw.drawAsciiBlock(c, lines, startX, startY, fontSize, lineH, cellW, pal.hasAccent ? pal.accent : pal.inkPrimary, true);
    }
}
