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
 * Animated 8-frame ASCII Distro Logo widget (zero-bitmap ViewFlipper).
 * Strictly obeys ThemePalette Mono or chosen Accent color; tap toggles shade inversion
 * and auto-pauses on SCREEN_OFF.
 */
public class DistroLogoWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_COLOR = "com.mono.asciiwidgets.ACTION_DISTRO_COLOR";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim8; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        boolean altShade = Prefs.isDistroColor(ctx);
        int distro = Math.abs(Prefs.getDistroLogo(ctx)) % FastfetchWidgetProvider.DISTRO_NAMES.length;
        String[] logo = FastfetchWidgetProvider.getLogoFor(distro);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim8);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, FastfetchWidgetProvider.DISTRO_NAMES[distro]);
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = formatShimmerFrame(logo, 0, altShade, pal);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], f == 0 ? idleText : formatShimmerFrame(logo, f, altShade, pal));
        }

        Intent ti = new Intent(ctx, DistroLogoWidgetProvider.class);
        ti.setAction(ACTION_TOGGLE_COLOR);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1101, ti, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    private static CharSequence formatShimmerFrame(String[] logo, int frameIdx, boolean altShade, ThemePalette pal) {
        int rows = logo.length;
        int waveRow = frameIdx % rows;
        int primary = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int dim = pal.hasAccent ? pal.accentSoft : pal.inkSecondary;
        int highlight = altShade ? pal.inkPrimary : (pal.hasAccent ? pal.inkPrimary : pal.inkMuted);

        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < rows; r++) {
            if (r > 0) sb.append('\n');
            int start = sb.length();
            sb.append(logo[r]);
            int dist = Math.abs(r - waveRow);
            int col = (dist == 0) ? highlight : (dist == 1 ? primary : dim);
            sb.setSpan(new ForegroundColorSpan(col), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_COLOR.equals(intent.getAction())) {
            Prefs.setDistroColor(context, !Prefs.isDistroColor(context));
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, DistroLogoWidgetProvider.class));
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

        int distro = Math.abs(Prefs.getDistroLogo(ctx)) % FastfetchWidgetProvider.DISTRO_NAMES.length;
        boolean clean = Prefs.isCleanArt(ctx);
        String[] logo = FastfetchWidgetProvider.getLogoFor(distro);

        int cols = logo[0].length();
        int rows = logo.length;
        float bodyTop = clean ? 12f * s : 24f * s;
        float bodyBot = clean ? 12f * s : 20f * s;
        float maxW = sf.w - 26f * s;
        float maxH = Math.max(40f * s, sf.h - bodyTop - bodyBot);
        float fontFromW = maxW / (cols * 0.62f);
        float fontFromH = maxH / (rows * 1.18f);
        float fontSize = Math.max(6.5f * s, Math.min(18.5f * s, Math.min(fontFromW, fontFromH)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.18f;

        float blockW = cols * cellW;
        float blockH = rows * lineH;
        float startX = (sf.w - blockW) * 0.5f;
        float startY = bodyTop + (maxH - blockH) * 0.5f + lineH * 0.72f;

        int topCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int botCol = pal.hasAccent ? pal.accentSoft : pal.inkSecondary;
        for (int r = 0; r < rows; r++) {
            int lineCol = (r >= rows / 2) ? botCol : topCol;
            AsciiDraw.drawAsciiBlock(c, new String[] { logo[r] }, startX, startY + r * lineH,
                    fontSize, lineH, cellW, lineCol, true);
        }

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(2, 7.6f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(FastfetchWidgetProvider.DISTRO_NAMES[distro], sf.w * 0.5f, sf.h - 9f * s, tagP);
        }
        return sf.bitmap;
    }
}
