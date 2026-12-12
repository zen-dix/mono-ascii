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

public class AnimeDanceWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_SWAP = "com.mono.asciiwidgets.ACTION_DANCE_SWAP";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    private static final String[] STYLE_TITLES = {
        "IDOL // TWIN-TAIL  ~",
        "DIVA // CYBER  ~",
        "MAID // CAFE  ~",
        "KITSU // SHRINE  ~",
        "NEKO // VIBE  ~"
    };

    // 5 styles x 8 crisp monospace animation frames (4 anime girls + neko cat)
    private static final String[][][] STYLES = {
        // 0: Cute Twin-Tail Anime Idol with ribbons, hair strands & rhythmic skirt sway
        {
            {
                " *    .=\"\"\"=.    ",
                "    /(*/_\\_\\*)\\  ",
                "   ((  ^ _ ^  )) ",
                "   ~( \\| o |/ )  ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                "       /   \\   + "
            },
            {
                "     .=\"\"\"=.   * ",
                "   /(*/_\\_\\*)\\   ",
                "  ((  ^ ◡ ^  ))~ ",
                "   \\ (\\| o |/)   ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                " +     |   \\     "
            },
            {
                " +   .=\"\"\"=.     ",
                "  \\ /(*/_\\_\\*)\\/ ",
                "  ((  * ▽ *  ))  ",
                "   ~(  | o |  )  ",
                "      /=====\\    ",
                "    /_/_/|\\_\\_\\  ",
                "      /     \\  * "
            },
            {
                "     .=\"\"\"=.   + ",
                "   /(*/_\\_\\*)\\ / ",
                "  ((  > ▽ <  ))~ ",
                "   (   | o |  )  ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                " *    /     |    "
            },
            {
                " *   .=\"\"\"=.     ",
                "  \\ /(*/_\\_\\*)\\  ",
                "   ((  ^ ω ^  )) ",
                "   ~(  | o |  )~ ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                "      \\     /  + "
            },
            {
                "     .=\"\"\"=.   * ",
                "   /(*/_\\_\\*)\\   ",
                "  ((  ^ ◡ ^  ))  ",
                "  ~(  /| o |\\ )  ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                " +     d   b     "
            },
            {
                " +   .=\"\"\"=.     ",
                "   /(*/_\\_\\*)\\/  ",
                "  ((  ^ _ ^  ))~ ",
                "   (  \\| o |  )  ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                "      /     \\  * "
            },
            {
                "     .=\"\"\"=.  +  ",
                "   /(*/_\\_\\*)\\   ",
                "  ((  * ◡ *  ))  ",
                "  ~(  /| o |\\)~  ",
                "      /=====\\    ",
                "     /_/_|_\\_\\   ",
                " *     |   |     "
            }
        },
        // 1: Cyber Diva (long sweeping twin-tails + headset)
        {
            {
                " *   _[===]_     ",
                "   //( /\\_/\\ )\\\\ ",
                "  // [ ^ ▽ ^ ] \\\\",
                " //  \\/|===|\\/  \\\\",
                " ~    /| | |\\   ~",
                "     /_/_|_\\_\\   ",
                "      d     b  + "
            },
            {
                "     _[===]_   * ",
                "  //( /\\_/\\ )\\\\  ",
                " // [ > ▽ < ] \\\\ ",
                "//  ~( |===| )\\ \\\\",
                "~     /| | |\\   ~",
                "     /_/_|_\\_\\   ",
                " +     /   \\     "
            },
            {
                " +   _[===]_     ",
                "   //( /\\_/\\ )\\\\ ",
                "  // [ * ◡ * ] \\\\",
                " // /( |===| )\\ \\\\",
                "     /| | | |\\   ",
                "    /_/_/|\\_\\_\\  ",
                "      d     b  * "
            },
            {
                "     _[===]_   + ",
                "   //( /\\_/\\ )\\\\ ",
                "  // [ ^ ω ^ ] \\\\",
                " //  \\/|===| )~ \\\\",
                "      /| | |\\    ",
                "     /_/_|_\\_\\   ",
                " *    /     |    "
            },
            {
                " *   _[===]_     ",
                "  //( /\\_/\\ )\\\\  ",
                " // [ ◡ ▽ ◡ ] \\\\ ",
                "//   /(|===|)\\ \\\\",
                "      /| | |\\    ",
                "     /_/_|_\\_\\   ",
                "      b     d  + "
            },
            {
                "     _[===]_   * ",
                "   //( /\\_/\\ )\\\\ ",
                "  // [ ^ ▽ ^ ] \\\\",
                " // ~( |===| )\\ \\\\",
                "      /| | |\\    ",
                "     /_/_|_\\_\\   ",
                " +     \\   /     "
            },
            {
                " +   _[===]_     ",
                "   //( /\\_/\\ )\\\\ ",
                "  // [ ^ - ^ ] \\\\",
                " //  ( |===| )~ \\\\",
                "     /| | | |\\   ",
                "     /_/_|_\\_\\   ",
                "      d     b  * "
            },
            {
                "     _[===]_  +  ",
                "  //( /\\_/\\ )\\\\  ",
                " // [ * ω * ] \\\\ ",
                "//  ~( |===| )~ \\\\",
                "      /| | |\\    ",
                "     /_/_|_\\_\\   ",
                " *     |   |     "
            }
        },
        // 2: Cafe Maid Girl (frilled headband, wink & apron skirt)
        {
            {
                " *   .mMmMm.     ",
                "    /( /_\\_\\)\\   ",
                "   (  ^ ᴗ -  )+  ",
                "   ~\\ |^ ^| /~   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                "      d   b    * "
            },
            {
                "     .mMmMm.   * ",
                "    /( /_\\_\\)\\   ",
                "   (  ^ ◡ ^  )+  ",
                "   /( |^ ^| )~   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                " *    /   \\      "
            },
            {
                " +   .mMmMm.     ",
                "   /( /_\\_\\)\\    ",
                "  (  * ▽ *  ) *  ",
                "  ~(  |^ ^| )\\   ",
                "     /|===|\\     ",
                "   /_/|___|_\\_\\  ",
                "     d     b   + "
            },
            {
                "     .mMmMm.   + ",
                "   /( /_\\_\\)\\    ",
                "  (  > ᴗ <  ) *  ",
                "   /( |^ ^| )~   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                " +    |   \\      "
            },
            {
                " *   .mMmMm.     ",
                "    /( /_\\_\\)\\   ",
                "   (  ^ ω ^  )+  ",
                "   ~( |^ ^| )~   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                "      b   d    * "
            },
            {
                "     .mMmMm.   * ",
                "   /( /_\\_\\)\\    ",
                "  (  - ᴗ ^  ) +  ",
                "  ~( \\|^ ^|/ )   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                " *    \\   /      "
            },
            {
                " +   .mMmMm.     ",
                "    /( /_\\_\\)\\   ",
                "   (  ^ ◡ ^  )*  ",
                "   ( /|^ ^| )~   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                "      d   b    + "
            },
            {
                "     .mMmMm.  +  ",
                "   /( /_\\_\\)\\    ",
                "  (  * ᴗ *  ) *  ",
                "  ~(  |^ ^| )~   ",
                "     /|===|\\     ",
                "    /_|___|__\\   ",
                " +    |   |      "
            }
        },
        // 3: Kitsune Shrine Girl (fox ears, miko sleeves & fluffy tail)
        {
            {
                " *   /\\___/\\     ",
                "    ( /_\\_\\ )    ",
                "   (  ^ ω ^  )   ",
                "  ~/( |\\Y/| )\\   ",
                " (((  /===\\      ",
                "  `` /_/_\\_\\     ",
                "      d   b    * "
            },
            {
                "     /\\___/\\   * ",
                "    ( /_\\_\\ )    ",
                "   (  ^ ◡ ^  )   ",
                "   ~( |\\Y/| )\\~  ",
                "   ((( /===\\     ",
                "    ``/_/_\\_\\    ",
                " *    /   \\      "
            },
            {
                " +   /\\___/\\     ",
                "    ( /_\\_\\ )    ",
                "   (  * ▽ *  )   ",
                "  /(  |\\Y/|  )~  ",
                " (((  /===\\      ",
                "  `` /_/_\\_\\     ",
                "     d     b   + "
            },
            {
                "     /\\___/\\   + ",
                "    ( /_\\_\\ )    ",
                "   (  > ω <  )   ",
                "  ~(  |\\Y/|  )\\  ",
                "     /===\\ )))   ",
                "    /_/_\\_\\``    ",
                " +    |   /      "
            },
            {
                " *   /\\___/\\     ",
                "    ( /_\\_\\ )    ",
                "   (  ^ ◡ ^  )   ",
                "  ~/( |\\Y/| )~   ",
                "     /===\\ )))   ",
                "    /_/_\\_\\``    ",
                "      b   d    * "
            },
            {
                "     /\\___/\\   * ",
                "    ( /_\\_\\ )    ",
                "   (  - ω ^  )   ",
                "  ~( \\|\\Y/|/ )   ",
                " (((  /===\\      ",
                "  `` /_/_\\_\\     ",
                " *    \\   /      "
            },
            {
                " +   /\\___/\\     ",
                "    ( /_\\_\\ )    ",
                "   (  ^ _ ^  )   ",
                "   ( /|\\Y/| )~   ",
                "  ((( /===\\      ",
                "   ``/_/_\\_\\     ",
                "      d   b    + "
            },
            {
                "     /\\___/\\  +  ",
                "    ( /_\\_\\ )    ",
                "   (  ^ ω ^  )   ",
                "  ~(  |\\Y/|  )~  ",
                "     /===\\ )))   ",
                "    /_/_\\_\\``    ",
                " +    |   |      "
            }
        },
        // 4: Cute Neko Vibe Cat
        {
            {
                " *   /\\_/\\       ",
                "    ( ^.^ )  ~   ",
                "    (  >  ) /    ",
                "    /|   |\\      ",
                "   (_|___|_ ) +  "
            },
            {
                "    /\\_/\\     *  ",
                "   ( ^w^ )   ~   ",
                "   (  <  )  /    ",
                "   /|   |\\       ",
                " + (_|___|_ )    "
            },
            {
                " +  /\\_/\\        ",
                "   ( o.o )  ~    ",
                "  /(  v  )       ",
                "   /|   |\\       ",
                "  (_|___|_ )  *  "
            },
            {
                "    /\\_/\\    +   ",
                "   ( ^▽^ )   ~   ",
                "   (  ^  ) \\     ",
                "   /|   |\\       ",
                " * (_|___|_ )    "
            },
            {
                " *  /\\_/\\        ",
                "   ( >.< )  ~    ",
                "   /( v )\\       ",
                "   /|   |\\       ",
                "  (_|___|_ ) +   "
            },
            {
                "    /\\_/\\    *   ",
                "   ( ^.^ )  ~    ",
                "   (  <  ) /     ",
                "   /|   |\\       ",
                " + (_|___|_ )    "
            },
            {
                " +  /\\_/\\        ",
                "   ( ^ω^ )   ~   ",
                "   (  >  )\\      ",
                "   /|   |\\       ",
                "  (_|___|_ )  *  "
            },
            {
                "    /\\_/\\    +   ",
                "   ( o_o )  ~    ",
                "  /(  -  )       ",
                "   /|   |\\       ",
                " * (_|___|_ )    "
            }
        }
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_anim8_fast; }

    private static String joinLines(String[] lines) {
        StringBuilder sb = new StringBuilder(140);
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
        int st = Math.abs(Prefs.getDanceStyle(ctx)) % STYLES.length;
        String[][] bank = STYLES[st];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim8_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, STYLE_TITLES[st]);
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

        Intent si = new Intent(ctx, AnimeDanceWidgetProvider.class);
        si.setAction(ACTION_SWAP);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1301, si, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_SWAP.equals(intent.getAction())) {
            Prefs.setDanceStyle(context, (Prefs.getDanceStyle(context) + 1) % STYLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, AnimeDanceWidgetProvider.class));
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
        drawDance(ctx, sf.canvas, sf.w, sf.h, sf.s, sf.pal, 0);
        return sf.bitmap;
    }

    private static void drawDance(Context ctx, Canvas c, float w, float h, float s,
                                  ThemePalette pal, int frameIdx) {
        boolean clean = Prefs.isCleanArt(ctx);
        int st = Math.abs(Prefs.getDanceStyle(ctx)) % STYLES.length;
        String[][] bank = STYLES[st];
        String[] lines = bank[frameIdx % bank.length];

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.2f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(STYLE_TITLES[st], w * 0.5f, 17f * s, tagP);
        }

        int cols = lines[0].length();
        int rows = lines.length;
        float bodyTop = clean ? 8f * s : 24f * s;
        float bodyH = Math.max(36f * s, h - bodyTop - 8f * s);
        float fontSize = Math.max(6.2f * s, Math.min((w - 18f * s) / (cols * 0.62f), bodyH / (rows * 1.22f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.22f;
        float startX = (w - cols * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - rows * lineH) * 0.5f + lineH * 0.72f;

        AsciiDraw.drawAsciiBlock(c, lines, startX, startY, fontSize, lineH, cellW, pal.hasAccent ? pal.accent : pal.inkPrimary, true);
    }
}
