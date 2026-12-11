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

/**
 * Interactive ASCII Tamagotchi Neko pet.
 * Animates 8 cute frames (blinking, wagging tail, hopping, hearts, munching),
 * tracks hunger/mood/level in Prefs, and pauses automatically on SCREEN_OFF.
 */
public class PetWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_FEED = "com.mono.asciiwidgets.ACTION_PET_FEED";
    public static final String ACTION_LOVE = "com.mono.asciiwidgets.ACTION_PET_LOVE";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    private static final String[][] IDLE_FRAMES = {
        {
            "      /\\_/\\     ",
            "     ( •.o )   ·",
            "     />   <\\~   ",
            "   [CHILLING]   "
        },
        {
            "      /\\_/\\    ✦",
            "     ( ^.^ )    ",
            "     />   <\\ ~  ",
            "   [VIBING..]   "
        },
        {
            "                ",
            "      /\\_/\\     ",
            "     ( -.- ) ~  ",
            "     /> ♥ <\\    "
        },
        {
            "      /\\_/\\    ✧",
            "     ( •‿• )    ",
            "     />   <\\~   ",
            "   [COZY CAT]   "
        },
        {
            "      /\\_/\\     ",
            "     ( o.o )  ✦ ",
            "     />   <\\ ~  ",
            "   [LOOKING!]   "
        },
        {
            "      /\\_/\\  ♥  ",
            "     ( ^ω^ )    ",
            "     />   <\\~   ",
            "   [PURR.EXE]   "
        },
        {
            "                ",
            "      /\\_/\\    ·",
            "     ( ^-^ )  ~ ",
            "     />   <\\    "
        },
        {
            "      /\\_/\\    ✦",
            "     ( •.o )    ",
            "     />   <\\~   ",
            "   [NEKO.SYS]   "
        }
    };

    private static final String[][] HAPPY_FRAMES = {
        {
            "   ♥  /\\_/\\  ♥  ",
            "     ( ♥ω♥ )    ",
            "     />   <\\~   ",
            "   [SO HAPPY!!] "
        },
        {
            "  ✦   /\\_/\\   ✦ ",
            "     ( ^∇^ )    ",
            "    ~/> ♥ <\\    ",
            "   [PURR PURR~] "
        },
        {
            "      /\\_/\\  ♥  ",
            "     ( >ω< )    ",
            "     />   <\\~   ",
            "   [MEOW! ♥  ]  "
        },
        {
            "   ♥  /\\_/\\  ✧  ",
            "     ( ^‿^ )    ",
            "     /> ♥ <\\ ~  ",
            "   [BEST FREND] "
        },
        {
            "      /\\_/\\  ♥  ",
            "     ( ♥‿♥ )    ",
            "     />   <\\~   ",
            "   [NYAN NYAN~] "
        },
        {
            "  ✧   /\\_/\\  ♥  ",
            "     ( ^ω^ )    ",
            "    ~/>   <\\    ",
            "   [XP BOOST +] "
        },
        {
            "      /\\_/\\  ✦  ",
            "     ( ◠‿◠ )    ",
            "     /> ♥ <\\~   ",
            "   [LOVED IT ♥] "
        },
        {
            "   ♥  /\\_/\\     ",
            "     ( ^.^ )  ✧ ",
            "     />   <\\~   ",
            "   [HAPPY CAT~] "
        }
    };

    private static final String[][] FED_FRAMES = {
        {
            "      /\\_/\\     ",
            "     ( °o° ) 🐟 ",
            "     />   <\\~   ",
            "   [SNACK TIME] "
        },
        {
            "      /\\_/\\   ✦ ",
            "     ( ^ω^ ) ~  ",
            "     />🐟 <\\~   ",
            "   [NOM NOM..]  "
        },
        {
            "      /\\_/\\     ",
            "     ( >w< )  · ",
            "     /> ~ <\\ ~  ",
            "   [MUNCHING!]  "
        },
        {
            "  ✦   /\\_/\\  ♥  ",
            "     ( ^ᴗ^ )    ",
            "     />   <\\~   ",
            "   [DELICIOUS!] "
        },
        {
            "      /\\_/\\     ",
            "     ( •ω• ) ✧  ",
            "     /> ♥ <\\ ~  ",
            "   [FULL BELLY] "
        },
        {
            "      /\\_/\\   ✦ ",
            "     ( ^‿^ )    ",
            "     />   <\\~   ",
            "   [ENERGY +22] "
        },
        {
            "      /\\_/\\  ♥  ",
            "     ( ^∇^ )    ",
            "     />   <\\ ~  ",
            "   [HAPPY MEOW] "
        },
        {
            "      /\\_/\\     ",
            "     ( •‿• )  · ",
            "     />   <\\~   ",
            "   [NEKO.FED!]  "
        }
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_pet; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);

        int hunger = Prefs.getPetHunger(ctx);
        int mood = Prefs.getPetMood(ctx);
        int xp = Prefs.getPetXp(ctx);
        int level = 1 + xp / 50;
        int action = Prefs.getPetAction(ctx);
        String[][] bank = (action == 1) ? FED_FRAMES : (action == 2 ? HAPPY_FRAMES : IDLE_FRAMES);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_pet);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, "NEKO LV." + level + " · ♥" + mood + "%");
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = formatFrame(bank[0], pal, hunger, mood);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], f == 0 ? idleText : formatFrame(bank[f % bank.length], pal, hunger, mood));
        }

        rv.setTextViewText(R.id.pet_btn_feed, "[FEED " + hunger + "%]");
        rv.setTextColor(R.id.pet_btn_feed, pal.inkSecondary);
        rv.setTextViewText(R.id.pet_btn_love, "[PET ♥]");
        rv.setTextColor(R.id.pet_btn_love, pal.hasAccent ? pal.accent : pal.inkPrimary);

        Intent fi = new Intent(ctx, PetWidgetProvider.class);
        fi.setAction(ACTION_FEED);
        rv.setOnClickPendingIntent(R.id.pet_btn_feed, PendingIntent.getBroadcast(
                ctx, 1901, fi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent li = new Intent(ctx, PetWidgetProvider.class);
        li.setAction(ACTION_LOVE);
        rv.setOnClickPendingIntent(R.id.pet_btn_love, PendingIntent.getBroadcast(
                ctx, 1902, li, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent wi = new Intent(ctx, PetWidgetProvider.class);
        wi.setAction(ACTION_LOVE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1903, wi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_FEED.equals(act) || ACTION_LOVE.equals(act)) {
            if (ACTION_FEED.equals(act)) {
                Prefs.feedPet(context);
            } else {
                Prefs.lovePet(context);
            }
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, PetWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    private static CharSequence formatFrame(String[] lines, ThemePalette pal, int hunger, int mood) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int statusCol = pal.hasAccent ? pal.accent : pal.inkSecondary;
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append('\n');
            int start = sb.length();
            String ln = lines[i];
            sb.append(ln);
            int col = (i == lines.length - 1) ? statusCol : pal.inkPrimary;
            sb.setSpan(new ForegroundColorSpan(col), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            // Highlight hearts & sparkles in accent color
            for (int c = 0; c < ln.length(); c++) {
                char ch = ln.charAt(c);
                if (ch == '♥' || ch == '✦' || ch == '✧') {
                    sb.setSpan(new ForegroundColorSpan(pal.hasAccent ? pal.accent : (pal.isLight ? 0xFFE11D48 : 0xFFFB7185)),
                            start + c, start + c + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
        }
        return sb;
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
        int level = 1 + Prefs.getPetXp(ctx) / 50;
        int mood = Prefs.getPetMood(ctx);
        int hunger = Prefs.getPetHunger(ctx);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText("NEKO LV." + level + " · ♥" + mood + "%", sf.w * 0.5f, 17f * s, tagP);
        }

        String[] art = HAPPY_FRAMES[0];
        float bodyTop = clean ? 16f * s : 28f * s;
        float bodyH = Math.max(40f * s, sf.h - bodyTop - 26f * s);
        float fontSize = Math.max(7.2f * s, Math.min(11.5f * s, bodyH / (art.length * 1.18f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.16f;
        float startX = (sf.w - art[0].length() * cellW) * 0.5f;
        float startY = bodyTop + (bodyH - art.length * lineH) * 0.5f + lineH * 0.72f;
        AsciiDraw.drawAsciiBlock(c, art, startX, startY, fontSize, lineH, cellW, pal.inkPrimary, true);

        Paint fP = AsciiDraw.pooledMonoPaint(2, 7.8f * s, pal.inkSecondary, true, Paint.Align.CENTER);
        c.drawText("[FEED " + hunger + "%]   [PET ♥]", sf.w * 0.5f, sf.h - 10f * s, fP);
        return sf.bitmap;
    }
}
