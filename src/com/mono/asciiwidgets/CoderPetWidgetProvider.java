package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.BatteryManager;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Locale;

/**
 * ASCII Coder Tamagotchi ("BUILD PET"):
 * Types code on keyboard with live build bar when active (screen on & battery >= 20% or charging),
 * and curls up sleeping ("zZz") when battery drops below 20% while unplugged.
 */
public class CoderPetWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_CODER_PET";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] MODES = { "COMPILE", "DEPLOY", "COFFEE" };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        BatState bat = readBattery(ctx);
        int mode = Prefs.getCoderMode(ctx);
        int basePct = Prefs.getCoderBuildPct(ctx);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            String hdr = bat.sleeping
                    ? ("LOW BAT " + bat.pct + "% · zZz  ↻")
                    : ("DEV // " + MODES[mode] + "  ↻");
            rv.setTextViewText(R.id.anim_tag, hdr);
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, bat, mode, basePct, pal, true);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], renderFrameSpannable(f, bat, mode, basePct, pal, false));
        }

        Intent ni = new Intent(ctx, CoderPetWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1952, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setCoderMode(context, (Prefs.getCoderMode(context) + 1) % MODES.length);
            Prefs.bumpCoderBuild(context);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, CoderPetWidgetProvider.class));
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
        BatState bat = readBattery(ctx);
        int mode = Prefs.getCoderMode(ctx);
        int basePct = Prefs.getCoderBuildPct(ctx);

        if (!clean) {
            String hdr = bat.sleeping ? ("LOW BAT " + bat.pct + "% · zZz") : ("DEV // " + MODES[mode]);
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(hdr, sf.w * 0.5f, 17f * s, tagP);
        }

        String[] lines = buildFrameLines(2, bat, mode, basePct, false);
        float bodyTop = clean ? 12f * s : 28f * s;
        float bodyH = sf.h - bodyTop - 10f * s;
        float fs = Math.max(6.0f * s, Math.min((sf.w - 20f * s) / (20 * 0.62f), bodyH / (lines.length * 1.15f)));
        AsciiDraw.drawAsciiBlock(c, lines, (sf.w - 20 * fs * 0.62f) * 0.5f, bodyTop + 10f * s,
                fs, fs * 1.14f, fs * 0.62f, pal.inkPrimary, true);
        return sf.bitmap;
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

    private static String[] buildFrameLines(int frame, BatState bat, int mode, int basePct, boolean isIdle) {
        if (bat.sleeping || isIdle) {
            int zPhase = frame % 4;
            String z0 = zPhase == 2 ? "          zZz       " : (zPhase == 3 ? "           Zzz      " : "                    ");
            String z1 = zPhase == 0 ? "       zZ           " : (zPhase == 1 ? "        zZz         " : "      .             ");
            String tag = bat.sleeping
                    ? String.format(Locale.US, " [ZZZ.. BAT:%2d%%]    ", bat.pct)
                    : " [PAUSED · SCREEN OFF]";
            return new String[] {
                z0,
                z1,
                "    .---.    .----. ",
                "   (-_- )zz  |IDLE| ",
                "  /(_____)\\  |____| ",
                "  |_______|__[====] ",
                tag
            };
        }

        int pct = (basePct + frame * 5) % 100;
        int filled = Math.max(1, (pct * 8) / 100);
        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < 8; i++) bar.append(i < filled ? '#' : '.');
        bar.append(']');

        String[] tokens = { "{ }", "=> ", "0x1", ";; ", "++ ", "( )", "fn ", "[*]", "&& ", "<?>", "git", "OK!" };
        String codeFly = tokens[frame % tokens.length];
        String[] faces = { "(o_o)", "(^.^)", "(>_<)", "(o.o)", "(-.-)", "(*_*)" };
        String face = faces[(frame / 2) % faces.length];

        String arms;
        String kb;
        if (mode == 2) {
            // Coffee break + coding
            arms = (frame % 2 == 0) ? " /|" + face + "|c[_]" : " \\|" + face + "| c[_]";
            kb = "  |____|_____[===]  ";
        } else {
            // Rapid typing hands animation
            switch (frame % 4) {
                case 0:  arms = "  /" + face + "\\.   .|"; kb = "  |_[==]_|__|==|    "; break;
                case 1:  arms = "  |" + face + "|._  .|"; kb = "  |_[==]_|__|.=|    "; break;
                case 2:  arms = "  \\" + face + "/ .  .|"; kb = "  |_[==]_|__|= |    "; break;
                default: arms = "  |" + face + "| _. .|"; kb = "  |_[==]_|__|==|    "; break;
            }
        }

        String monTop = (frame % 3 == 0) ? "       " + codeFly + "  .------." : "        *   .------.";
        String monMid = "           | " + ((frame % 2 == 0) ? ">_  " : ">   ") + " |";
        String status = String.format(Locale.US, " %s %2d%% %s",
                bar.toString(), pct, bat.charging ? "+CHG" : (bat.pct + "%"));
        while (status.length() < 20) status += " ";

        return new String[] {
            monTop,
            "   .---.   " + monMid.substring(11),
            "  " + face + "   | " + codeFly + "  |",
            arms.length() >= 20 ? arms.substring(0, 20) : arms,
            kb,
            status,
            " [" + MODES[mode] + "] TAP>NEXT  "
        };
    }

    private static CharSequence renderFrameSpannable(int frame, BatState bat, int mode, int basePct,
                                                     ThemePalette pal, boolean isIdle) {
        String[] lines = buildFrameLines(frame, bat, mode, basePct, isIdle);
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int dim = pal.inkMuted;
        int sec = pal.inkSecondary;
        int pri = pal.inkPrimary;

        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < lines.length; r++) {
            String row = lines[r];
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                int col = pri;
                if (ch == 'z' || ch == 'Z' || ch == '*' || ch == '#' || ch == '>' || ch == '_') {
                    col = (r >= 5 || ch == 'z' || ch == 'Z' || ch == '*') ? acc : sec;
                } else if (ch == '.' || ch == '|') {
                    col = dim;
                } else if (r == 6) {
                    col = acc;
                }
                int st = sb.length();
                sb.append(ch);
                sb.setSpan(new ForegroundColorSpan(col), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (r < lines.length - 1) sb.append('\n');
        }
        return sb;
    }
}
