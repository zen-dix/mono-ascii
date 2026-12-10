package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;

public class NowPlayingWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 148; }
    @Override protected int getLayoutId() { return R.layout.widget_canvas; }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        boolean playing = false;
        int volPct = 50;
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                playing = am.isMusicActive();
                int maxV = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                volPct = Math.round(am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxV);
            }
        } catch (Throwable ignored) {}

        String customTrack = Prefs.getNpTitle(ctx);
        String trackText;
        if (!customTrack.isEmpty()) {
            trackText = customTrack;
        } else {
            trackText = playing ? "AUDIO STREAM ACTIVE" : "STANDBY // NO AUDIO";
        }

        AsciiDraw.drawHeader(sf, "CAVA // NOW_PLAYING", (playing ? "LIVE ●" : "IDLE ○") + " · V" + volPct + "%  ↻");

        String cmd = "$ cava --track \"" + trackText + "\"";
        float cmdSize = dpW < 210 ? 7.8f * s : 8.7f * s;
        Paint cmdP = AsciiDraw.monoPaint(cmdSize, pal.inkPrimary, true);
        int maxCols = Math.max(16, (int) ((sf.w - padX * 2f) / (cmdSize * 0.6f)));
        float afterCmdY;
        if (cmd.length() <= maxCols) {
            c.drawText(cmd, padX, 44f * s, cmdP);
            afterCmdY = 56f * s;
        } else {
            c.drawText(cmd.substring(0, maxCols), padX, 42f * s, cmdP);
            c.drawText(AsciiDraw.ellipsize(cmd.substring(maxCols).trim(), maxCols), padX, 53f * s, cmdP);
            afterCmdY = 63f * s;
        }

        // Full-width CAVA spectrum visualizer with stacked monochrome bars + floating peak caps
        float specTop = afterCmdY + 6f * s;
        float specBot = sf.h - 12f * s;
        float specH = Math.max(24f * s, specBot - specTop);
        float specW = sf.w - padX * 2f;

        int cols = dpW < 210 ? 16 : 28;
        float gap = Math.max(1.8f * s, specW * 0.012f);
        float colW = (specW - gap * (cols - 1)) / cols;
        int seed = trackText.hashCode() ^ (int) (System.currentTimeMillis() / 1200L);

        Paint barP = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint capP = new Paint(Paint.ANTI_ALIAS_FLAG);
        capP.setColor(pal.inkPrimary);

        int segments = Math.max(6, Math.min(13, Math.round(specH / (4.4f * s))));
        float segGap = Math.max(1.2f, specH * 0.03f);
        float segH = (specH - segGap * (segments - 1)) / segments;

        for (int i = 0; i < cols; i++) {
            float norm;
            if (!playing) {
                norm = 0.08f + 0.06f * (float) Math.sin(i * 0.45);
            } else {
                float xNorm = i / (float) (cols - 1);
                float env = 0.88f - 0.32f * xNorm;
                float w1 = (float) Math.abs(Math.sin((i * 0.55) + (seed & 0xFF) * 0.1));
                float w2 = (float) Math.abs(Math.cos((i * 1.15) - ((seed >> 4) & 0xFF) * 0.07));
                float jit = (((i * 73 + seed) & 0x1F) / 31f) * 0.25f;
                norm = Math.max(0.16f, Math.min(0.98f, env * (0.35f + 0.45f * w1 + 0.25f * w2) + jit * 0.3f));
            }

            int activeSegs = Math.max(1, Math.round(norm * segments));
            float bx = padX + i * (colW + gap);

            for (int seg = 0; seg < activeSegs; seg++) {
                float sy = specBot - (seg + 1) * segH - seg * segGap;
                float heightRatio = seg / (float) Math.max(1, segments - 1);
                int lvl = heightRatio > 0.72f ? 4 : (heightRatio > 0.42f ? 3 : (heightRatio > 0.18f ? 2 : 1));
                barP.setColor(pal.levelColors[lvl]);
                c.drawRoundRect(bx, sy, bx + colW, sy + segH, 1.4f * s, 1.4f * s, barP);
            }

            if (playing && activeSegs < segments) {
                float capY = specBot - (activeSegs + 1) * segH - activeSegs * segGap;
                c.drawRoundRect(bx, capY + segH * 0.35f, bx + colW, capY + segH * 0.75f, 1f * s, 1f * s, capP);
            }
        }

        return sf.bitmap;
    }
}
