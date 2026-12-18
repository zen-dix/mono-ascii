package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Arrays;
import java.util.Locale;

/**
 * ASCII Coder Tamagotchi ("DEV // PET"):
 * Crisp Canvas-rendered 12-frame developer desk scene on widget_video12:
 * types live code & sips coffee when awake (battery >= 20% or charging),
 * and slumps asleep on the desk ("zZz") when unplugged below 20% battery.
 */
public class CoderPetWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_CODER_PET";

    private static final int COLS = 24;
    private static final int ROWS = 7;

    private static final int[] FRAME_IDS = {
        R.id.tui_f0, R.id.tui_f1, R.id.tui_f2, R.id.tui_f3,
        R.id.tui_f4, R.id.tui_f5, R.id.tui_f6, R.id.tui_f7,
        R.id.tui_f8, R.id.tui_f9, R.id.tui_f10, R.id.tui_f11
    };

    private static final String[] MODES = { "COMPILE", "DEPLOY", "COFFEE" };
    private static final char[] SPINNERS = { '|', '/', '-', '\\' };

    private static final String[][] COMPILE_SCR = {
        { "$ gcc _  ", "         " },
        { "$ gcc ma_", "         " },
        { "$ gcc ok ", "> link.._" },
        { "$ gcc ok ", "> objc _ " },
        { "> objc   ", "parse.._ " },
        { "> parse  ", "opt -O3_ " },
        { "> opt -O3", "[####.]_ " },
        { "> [####.]", "[#####]_ " },
        { "> linked ", "tests 8_ " },
        { "> tests 8", "0 warn _ " },
        { "> 0 warn ", "BUILT OK!" },
        { "> BUILT  ", "DONE!  _ " }
    };

    private static final String[][] DEPLOY_SCR = {
        { "$ git pu_", "         " },
        { "$ git ok ", "> pack _ " },
        { "> pack   ", "d8 dex._ " },
        { "> d8 dex ", "zip 4b _ " },
        { "> zip 4b ", "sign v3_ " },
        { "> sign v3", "upload _ " },
        { "> upload ", "[###..]_ " },
        { "> [###..]", "[#####]_ " },
        { "> push.. ", "health _ " },
        { "> health ", "HTTP 200 " },
        { "> 200 OK ", "LIVE!! * " },
        { "> LIVE!  ", "$ _      " }
    };

    private static final String[][] COFFEE_SCR = {
        { "$ top    ", "idle.. _ " },
        { "$ top    ", "idle..   " },
        { "$ brew   ", "bean.. _ " },
        { "$ brew   ", "72C ok   " },
        { "> cafe   ", "+caffeine" },
        { "> cafe   ", "mana +25 " },
        { "> sip..  ", "focus ++ " },
        { "> sip..  ", "zen...   " },
        { "> relax  ", "* . * .  " },
        { "> relax  ", ". * . *  " },
        { "> ready! ", "back 2 c " },
        { "> ready! ", "$ _      " }
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_video12; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ni = new Intent(ctx, CoderPetWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        ni.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 7, ni,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, pi);
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        BatState bat = readBattery(ctx);
        int mode = Prefs.getCoderMode(ctx);
        int basePct = Prefs.getCoderBuildPct(ctx);

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_video12);

            Bitmap idleBmp = renderFrame(ctx, dp[0], dp[1], 0, bat, mode, basePct, true, 110_000L);
            AsciiDraw.applyScanlines(ctx, idleBmp);
            rv.setImageViewBitmap(R.id.widget_canvas, idleBmp);

            if (awake) {
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    Bitmap fBmp = renderFrame(ctx, dp[0], dp[1], f, bat, mode, basePct, false, 110_000L);
                    AsciiDraw.applyScanlines(ctx, fBmp);
                    rv.setImageViewBitmap(FRAME_IDS[f], fBmp);
                }
            }
            rv.setViewVisibility(R.id.widget_canvas, awake ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.tui_flipper, awake ? View.VISIBLE : View.GONE);

            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_NEXT_MODE.equals(act)) {
            Prefs.setCoderMode(context, (Prefs.getCoderMode(context) + 1) % MODES.length);
            Prefs.bumpCoderBuild(context);
            triggerSelfUpdate(context);
        } else if (Intent.ACTION_POWER_CONNECTED.equals(act)
                || Intent.ACTION_POWER_DISCONNECTED.equals(act)
                || Intent.ACTION_BATTERY_LOW.equals(act)
                || Intent.ACTION_BATTERY_OKAY.equals(act)) {
            triggerSelfUpdate(context);
        }
    }

    private static void triggerSelfUpdate(Context context) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, CoderPetWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                CoderPetWidgetProvider p = new CoderPetWidgetProvider();
                p.updateAsync(context, mgr, ids, false, false);
            }
        } catch (Throwable ignored) {}
    }

    public static void pokeFromMonitor(Context ctx) {
        triggerSelfUpdate(ctx);
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return renderFrame(ctx, dpW, dpH, frameIdx, readBattery(ctx),
                Prefs.getCoderMode(ctx), Prefs.getCoderBuildPct(ctx), false, 160_000L);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        BatState bat = readBattery(ctx);
        int mode = Prefs.getCoderMode(ctx);
        int basePct = Prefs.getCoderBuildPct(ctx);
        return renderFrame(ctx, dpW, dpH, 2, bat, mode, basePct, false, 220_000L);
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frame, BatState bat,
                                      int mode, int basePct, boolean isIdle, long pixelCap) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, pixelCap);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        boolean clean = Prefs.isCleanArt(ctx);
        boolean sleeping = bat.sleeping || isIdle;

        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int pri = pal.inkPrimary;
        int sec = pal.inkSecondary;
        int mut = pal.inkMuted;

        if (!clean) {
            String leftTag = bat.sleeping
                    ? "DEV // SLEEP"
                    : (isIdle ? "DEV // PAUSED" : ("DEV // " + MODES[mode]));
            String rightTag = bat.sleeping
                    ? ("BAT " + bat.pct + "%")
                    : (bat.charging ? ("CHG " + bat.pct + "%") : (bat.pct + "%"));
            AsciiDraw.drawTuiFrame(sf, leftTag, rightTag);
        }

        float stageTop = clean ? 10f * s : 26f * s;
        float footerH = clean ? 14f * s : 22f * s;
        float stageBot = sf.h - footerH - 4f * s;
        float availW = sf.w - 18f * s;
        float availH = Math.max(40f * s, stageBot - stageTop);

        float fs = Math.max(5.5f * s, Math.min(availW / (COLS * 0.62f), availH / (ROWS * 1.18f)));
        float cw = fs * 0.62f;
        float lh = fs * 1.16f;
        float gridW = COLS * cw;
        float gridH = ROWS * lh;
        float sx = (sf.w - gridW) * 0.5f;
        float sy = stageTop + (availH - gridH) * 0.5f + fs * 0.85f;

        // Soft phosphor glow inside the CRT monitor inner window (cols 14..22, rows 2..3)
        float scrLeft = sx + 14f * cw - 1.5f * s;
        float scrTop = sy + 2f * lh - fs * 0.92f;
        float scrRight = sx + 23f * cw + 1.5f * s;
        float scrBot = sy + 3f * lh + fs * 0.30f;
        int glowCol = Color.argb(sleeping ? 12 : 28, Color.red(acc), Color.green(acc), Color.blue(acc));
        RectF scrR = new RectF(scrLeft, scrTop, scrRight, scrBot);
        c.drawRoundRect(scrR, 3f * s, 3f * s, AsciiDraw.fillPaint(glowCol));

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        Arrays.fill(chars, ' ');
        Arrays.fill(cols, pri);

        composeScene(frame, bat, mode, isIdle, pal, chars, cols);

        // Micro vertical bob on coder head/shoulders ONLY (cols 1..9) so monitor & desk stay rock steady
        float charDy = 0f;
        if (sleeping) {
            charDy = (frame % 6 < 3) ? 1.8f * s : 2.6f * s;
        } else if (mode == 2 && frame >= 3 && frame <= 8) {
            charDy = -0.8f * s; // slight lean back when sipping coffee
        } else if (frame % 2 == 1) {
            charDy = 1.2f * s;  // rhythmic typing nod
        }

        Paint p = AsciiDraw.pooledMonoPaint(0, fs, pri, true, Paint.Align.CENTER);
        for (int r = 0; r < ROWS; r++) {
            float baseY = sy + r * lh;
            for (int col = 0; col < COLS; col++) {
                char ch = chars[r * COLS + col];
                if (ch == ' ') continue;
                float dy = (r >= 1 && r <= 4 && col <= 9) ? charDy : 0f;
                p.setColor(cols[r * COLS + col]);
                c.drawText(String.valueOf(ch), sx + (col + 0.5f) * cw, baseY + dy, p);
            }
        }

        // Bottom build / recharge status strip
        if (!clean) {
            drawFooterBar(sf, frame, bat, mode, basePct, isIdle, footerH);
        }

        return sf.bitmap;
    }

    private static void composeScene(int frame, BatState bat, int mode, boolean isIdle,
                                     ThemePalette pal, char[] chars, int[] cols) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int pri = pal.inkPrimary;
        int sec = pal.inkSecondary;
        int mut = pal.inkMuted;

        boolean sleeping = bat.sleeping || isIdle;

        // 1. Desk line (row 6 across all 24 cols)
        put(chars, cols, 6, 0, "========================", mut);

        // 2. CRT monitor frame (cols 13..23, rows 1..5)
        put(chars, cols, 1, 13, ".---------.", sec);
        put(chars, cols, 2, 13, "|", sec);
        put(chars, cols, 2, 23, "|", sec);
        put(chars, cols, 3, 13, "|", sec);
        put(chars, cols, 3, 23, "|", sec);
        put(chars, cols, 4, 13, "'---||----'", sec);
        put(chars, cols, 5, 16, "_||_", mut);

        // Power LED on monitor bezel
        put(chars, cols, 4, 21, sleeping ? "." : "*", sleeping ? mut : acc);

        if (sleeping) {
            // --- SLEEPING / IDLE SCENE ---
            // Floating rising z / Zzz above head
            int zStep = frame % 6;
            if (zStep == 0 || zStep == 1) {
                put(chars, cols, 1, 8, "z", acc);
                put(chars, cols, 0, 9, "zZ", sec);
            } else if (zStep == 2 || zStep == 3) {
                put(chars, cols, 1, 7, "zZ", acc);
                put(chars, cols, 0, 9, "zZz", acc);
            } else {
                put(chars, cols, 1, 8, ".", mut);
                put(chars, cols, 0, 10, "zZz", sec);
            }

            // Dim screensaver on CRT
            String scr0 = bat.sleeping ? (" BAT:" + String.format(Locale.US, "%2d%% ", bat.pct)) : " PAUSED  ";
            String scr1 = bat.sleeping ? " zZz.... " : " SCR OFF ";
            put(chars, cols, 2, 14, scr0, mut);
            put(chars, cols, 3, 14, scr1, acc);

            // Slumped programmer resting on folded arms over keyboard
            put(chars, cols, 2, 2, ".===.", mut);
            String eyes = (frame % 6 < 3) ? "(-_-)" : "(u_u)";
            put(chars, cols, 3, 1, "|", mut);
            put(chars, cols, 3, 2, eyes, pri);
            put(chars, cols, 3, 7, "|", mut);
            put(chars, cols, 4, 1, "_\\___/_", sec);
            put(chars, cols, 5, 0, "==[===]==", mut);
            put(chars, cols, 5, 10, "[c]", mut);
            return;
        }

        // --- ACTIVE CODING SCENE ---
        // 3. CRT monitor scrolling code lines
        String[][] script = (mode == 1) ? DEPLOY_SCR : (mode == 2 ? COFFEE_SCR : COMPILE_SCR);
        String[] pair = script[frame % script.length];
        put(chars, cols, 2, 14, pair[0], pri);
        put(chars, cols, 3, 14, pair[1], (frame >= 10 && mode != 2) ? acc : sec);
        // Highlight blinking cursor '_' or '*' inside screen
        for (int r = 2; r <= 3; r++) {
            for (int col = 14; col <= 22; col++) {
                char ch = chars[r * COLS + col];
                if (ch == '_' || ch == '*' || ch == '#') {
                    cols[r * COLS + col] = acc;
                }
            }
        }

        // 4. Rising ambient sparks / steam on row 0 (and col 11)
        if (mode == 2) {
            // Mug steam drifts smoothly up from col 11
            int st = frame % 4;
            if (st == 0) {
                put(chars, cols, 4, 11, "~", acc);
                put(chars, cols, 2, 10, "(", mut);
            } else if (st == 1) {
                put(chars, cols, 3, 11, ")", acc);
                put(chars, cols, 1, 11, "~", mut);
            } else if (st == 2) {
                put(chars, cols, 4, 10, "(", acc);
                put(chars, cols, 0, 11, "~", mut);
            } else {
                put(chars, cols, 3, 10, "~", acc);
                put(chars, cols, 2, 11, ")", sec);
            }
            put(chars, cols, 0, 16, "*", mut);
            put(chars, cols, 0, 20, ".", mut);
        } else {
            // Code tokens / uplink arrows drifting above monitor
            String[] sparks = (mode == 1)
                    ? new String[] { "^", ">>", "200", "^", "++", "OK!", ">>", "*", "0x", "^^", "GO", "=>" }
                    : new String[] { "{ }", "=>", "fn", "0x1", "++", ";;", "( )", "[*]", "git", "OK", "<>", "&&" };
            int s0Col = 14 + ((frame * 2) % 6);
            int s1Col = 15 + (((frame + 5) * 3) % 7);
            put(chars, cols, 0, s0Col, sparks[frame % sparks.length], acc);
            if (s1Col > s0Col + 3) {
                put(chars, cols, 0, s1Col, ".", sec);
            }
            if (frame % 3 == 0) {
                put(chars, cols, 0, 11, "~", mut);
            } else {
                put(chars, cols, 4, 11, (frame % 2 == 0) ? "~" : ".", mut);
            }
        }

        // 5. Character Head + Headphones (rows 1..3, cols 1..7)
        put(chars, cols, 1, 2, ".===.", sec);
        String face;
        boolean happyFace = false;
        if (mode == 2) {
            if (frame >= 4 && frame <= 7) face = "(-_-)";
            else face = "(^_^)";
            happyFace = true;
        } else {
            if (frame == 6) face = "(-_-)";
            else if (frame >= 10) { face = "(^o^)"; happyFace = true; }
            else if (frame == 4 || frame == 5) face = (mode == 1) ? "(O_>)" : "(o_>)";
            else face = (mode == 1) ? "(O_O)" : "(o_o)";
        }
        put(chars, cols, 2, 1, "|", sec);
        put(chars, cols, 2, 2, face, happyFace ? acc : pri);
        put(chars, cols, 2, 7, "|", sec);
        put(chars, cols, 3, 2, "\\___/", sec);

        // 6. Shoulders, Arms, Mechanical Keyboard & Mug (rows 4..5, cols 0..12)
        if (mode == 2) {
            // Coffee sip animation: mug leaves desk (cols 10..12) -> raised to face -> back down
            if (frame <= 1 || frame >= 10) {
                put(chars, cols, 4, 1, "/|   |\\", sec);
                put(chars, cols, 5, 1, "_[===]_", pri);
                put(chars, cols, 5, 10, "[c]", acc);
            } else if (frame == 2 || frame == 3 || frame == 8 || frame == 9) {
                put(chars, cols, 4, 1, "/|   |/", sec);
                put(chars, cols, 4, 9, "[c]", acc);
                put(chars, cols, 5, 1, "_[===].", mut);
            } else {
                // Holding mug by mouth!
                put(chars, cols, 3, 8, "[c]", acc);
                put(chars, cols, 4, 1, "/|   |/", sec);
                put(chars, cols, 5, 1, "_[===].", mut);
            }
        } else {
            // Typing hands + reactive keyboard keys
            switch (frame % 4) {
                case 0:
                    put(chars, cols, 4, 1, "\\|   |\\", sec);
                    put(chars, cols, 5, 1, ".[*==]_", pri);
                    put(chars, cols, 5, 3, "*", acc);
                    break;
                case 1:
                    put(chars, cols, 4, 1, "/|   |/", sec);
                    put(chars, cols, 5, 1, "_[==*].", pri);
                    put(chars, cols, 5, 5, "*", acc);
                    break;
                case 2:
                    put(chars, cols, 4, 1, "/|   |\\", sec);
                    put(chars, cols, 5, 1, "_[^=^]_", pri);
                    put(chars, cols, 5, 3, "^", acc);
                    put(chars, cols, 5, 5, "^", acc);
                    break;
                default:
                    put(chars, cols, 4, 1, " |   | ", sec);
                    put(chars, cols, 5, 1, "_[===]_", pri);
                    break;
            }
            put(chars, cols, 5, 10, "[c]", sec);
        }
    }

    private static void drawFooterBar(AsciiDraw.Surface sf, int frame, BatState bat,
                                      int mode, int basePct, boolean isIdle, float footerH) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;

        float padX = 14f * s;
        float barH = 4.2f * s;
        float barY = sf.h - footerH + 1.5f * s;
        float barW = sf.w - padX * 2f;

        boolean sleeping = bat.sleeping || isIdle;
        int pct = sleeping ? bat.pct : ((basePct + frame * 7) % 100);
        if (!sleeping && pct < 8) pct = 8;

        // Track + Fill
        RectF track = new RectF(padX, barY, padX + barW, barY + barH);
        c.drawRoundRect(track, 2f * s, 2f * s, AsciiDraw.fillPaint(pal.border));

        float fillW = Math.max(barH, barW * (pct / 100f));
        RectF fill = new RectF(padX, barY, Math.min(padX + barW, padX + fillW), barY + barH);
        c.drawRoundRect(fill, 2f * s, 2f * s, AsciiDraw.fillPaint(sleeping ? pal.inkMuted : acc));

        // Monospace caption below bar
        float lblY = sf.h - 6.5f * s;
        Paint lp = AsciiDraw.pooledMonoPaint(1, 6.8f * s, sleeping ? pal.inkMuted : pal.inkSecondary, true, Paint.Align.LEFT);
        String leftLbl = bat.sleeping
                ? "ZZZ // PLUG CHARGER"
                : (isIdle ? "SCREEN OFF // PAUSED" : (MODES[mode] + " " + pct + "% [" + SPINNERS[frame % 4] + "]"));
        c.drawText(leftLbl, padX, lblY, lp);

        Paint rp = AsciiDraw.pooledMonoPaint(2, 6.8f * s, pal.inkMuted, true, Paint.Align.RIGHT);
        c.drawText("TAP>MODE", sf.w - padX, lblY, rp);
    }

    private static void put(char[] chars, int[] cols, int r, int startCol, String str, int color) {
        if (r < 0 || r >= ROWS || str == null) return;
        for (int i = 0; i < str.length(); i++) {
            int col = startCol + i;
            if (col < 0 || col >= COLS) continue;
            chars[r * COLS + col] = str.charAt(i);
            cols[r * COLS + col] = color;
        }
    }

    private static final class BatState {
        final int pct;
        final boolean charging;
        final boolean sleeping;
        BatState(int pct, boolean charging) {
            this.pct = pct;
            this.charging = charging;
            this.sleeping = (!charging && pct < 20);
        }
    }

    private static BatState readBattery(Context ctx) {
        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = 80;
        boolean chg = false;
        if (bat != null) {
            int raw = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (raw >= 0 && sc > 0) pct = Math.round(raw * 100f / sc);
            int st = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            chg = (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL);
        }
        return new BatState(pct, chg);
    }
}
