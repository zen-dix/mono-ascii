package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.AudioManager;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.RemoteViews;
import java.util.Locale;

public class NowPlayingWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_PREV = "com.mono.asciiwidgets.ACTION_NP_PREV";
    public static final String ACTION_PLAY = "com.mono.asciiwidgets.ACTION_NP_PLAY";
    public static final String ACTION_NEXT = "com.mono.asciiwidgets.ACTION_NP_NEXT";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 140; }
    @Override protected int getLayoutId() { return R.layout.widget_nowplaying; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        if (!MediaListenerService.isPermissionGranted(ctx)) {
            Intent permIntent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            permIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                    ctx, 500, permIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }

        rv.setOnClickPendingIntent(R.id.np_btn_prev, keyPi(ctx, ACTION_PREV, 501));
        rv.setOnClickPendingIntent(R.id.np_btn_play, keyPi(ctx, ACTION_PLAY, 502));
        rv.setOnClickPendingIntent(R.id.np_btn_next, keyPi(ctx, ACTION_NEXT, 503));
    }

    private static PendingIntent keyPi(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, NowPlayingWidgetProvider.class);
        i.setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (act == null) return;
        int keyCode = -1;
        if (ACTION_PREV.equals(act)) keyCode = KeyEvent.KEYCODE_MEDIA_PREVIOUS;
        else if (ACTION_PLAY.equals(act)) keyCode = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        else if (ACTION_NEXT.equals(act)) keyCode = KeyEvent.KEYCODE_MEDIA_NEXT;

        if (keyCode != -1) {
            try {
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
                    am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
                }
            } catch (Throwable ignored) {}
            MediaListenerService.syncActiveSession(context);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, NowPlayingWidgetProvider.class));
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
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        boolean hasPerm = MediaListenerService.isPermissionGranted(ctx);
        String artist = Prefs.getNpArtist(ctx);
        String title = Prefs.getNpTitle(ctx);
        boolean playing = Prefs.isNpPlaying(ctx);
        if (!playing) {
            try {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am != null && am.isMusicActive()) playing = true;
            } catch (Throwable ignored) {}
        }
        long pos = Prefs.getNpPosMs(ctx);
        long dur = Prefs.getNpDurMs(ctx);

        String trackText;
        if (!title.isEmpty()) {
            trackText = artist.isEmpty() ? title : (artist + " - " + title);
        } else if (!hasPerm) {
            trackText = "TAP TO GRANT MEDIA ACCESS";
        } else if (playing) {
            trackText = "STREAM ACTIVE";
        } else {
            trackText = "NO ACTIVE TRACK";
        }

        AsciiDraw.drawHeader(sf, "TERM // AUDIO", (playing ? "PLAY ●" : "IDLE ○") + "  ↻");

        // Console command prompt
        String cmd = "$ now_playing --track \"" + trackText + "\"";
        float cmdSize = dpW < 210 ? 7.8f * s : 8.8f * s;
        Paint cmdP = AsciiDraw.monoPaint(cmdSize, pal.inkPrimary, true);
        int maxCols = Math.max(16, (int) ((sf.w - padX * 2f) / (cmdSize * 0.6f)));
        if (cmd.length() <= maxCols) {
            c.drawText(cmd, padX, 45f * s, cmdP);
        } else {
            c.drawText(cmd.substring(0, maxCols), padX, 43f * s, cmdP);
            c.drawText(AsciiDraw.ellipsize(cmd.substring(maxCols).trim(), maxCols), padX, 55f * s, cmdP);
        }

        // ASCII progress bar [====>-----] + visualizer
        float frac = (dur > 0) ? Math.max(0f, Math.min(1f, pos / (float) dur)) : (playing ? 0.42f : 0f);
        int barLen = dpW < 210 ? 10 : 18;
        int arrowIdx = Math.min(barLen - 1, Math.round(frac * (barLen - 1)));
        StringBuilder pb = new StringBuilder("[");
        for (int i = 0; i < barLen; i++) {
            if (i < arrowIdx) pb.append('=');
            else if (i == arrowIdx && frac > 0f) pb.append('>');
            else pb.append('-');
        }
        pb.append(']');

        String timeMeta = (dur > 0)
                ? (fmtTime(pos) + "/" + fmtTime(dur))
                : (playing ? "LIVE" : "--:--");

        float progY = sf.h - 46f * s;
        Paint pbP = AsciiDraw.monoPaint(8.4f * s, pal.inkSecondary, false);
        c.drawText(pb + " " + timeMeta, padX, progY, pbP);

        // Mini ASCII equalizer bars on right if wide
        if (dpW >= 220) {
            String[] eqBars = { "▂", "▄", "▆", "█", "▅", "▃", "▇", "▄" };
            int shift = (int) ((System.currentTimeMillis() / 1000L) % eqBars.length);
            StringBuilder eq = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                eq.append(playing ? eqBars[(i + shift) % eqBars.length] : "▁");
            }
            Paint eqP = AsciiDraw.monoPaint(9.5f * s, playing ? pal.inkPrimary : pal.inkMuted, true);
            eqP.setTextAlign(Paint.Align.RIGHT);
            c.drawText(eq.toString(), sf.w - padX, progY, eqP);
        }

        // Bottom control pills matching widget_nowplaying.xml weights (1, 1, 1)
        float btnTop = sf.h - 36f * s;
        float btnBot = sf.h - 10f * s;
        float innerW = sf.w - 20f * s;
        float bw = innerW / 3f;
        float x1 = 10f * s;
        drawBtn(c, x1 + 2f * s, btnTop, x1 + bw - 2f * s, btnBot, "[ << ]", false, s, pal);
        drawBtn(c, x1 + bw + 2f * s, btnTop, x1 + bw * 2f - 2f * s, btnBot, playing ? "[ || ]" : "[ ▶ ]", playing, s, pal);
        drawBtn(c, x1 + bw * 2f + 2f * s, btnTop, x1 + bw * 3f - 2f * s, btnBot, "[ >> ]", false, s, pal);

        return sf.bitmap;
    }

    private static String fmtTime(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L);
    }

    private static void drawBtn(Canvas c, float l, float t, float r, float b,
                                String lbl, boolean active, float s, ThemePalette pal) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(active ? pal.inkPrimary : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 8f * s, 8f * s, bg);

        Paint tp = AsciiDraw.monoPaint(8.8f * s, active ? pal.bg : pal.inkPrimary, true);
        tp.setTextAlign(Paint.Align.CENTER);
        c.drawText(lbl, (l + r) * 0.5f, (t + b) * 0.5f + 3f * s, tp);
    }
}
