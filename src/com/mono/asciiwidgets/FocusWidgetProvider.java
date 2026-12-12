package com.mono.asciiwidgets;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.RemoteViews;
import java.util.Locale;

public class FocusWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE = "com.mono.asciiwidgets.ACTION_FOCUS_TOGGLE";
    public static final String ACTION_RESET = "com.mono.asciiwidgets.ACTION_FOCUS_RESET";
    public static final String ACTION_MODE = "com.mono.asciiwidgets.ACTION_FOCUS_MODE";
    public static final String ACTION_TICK = "com.mono.asciiwidgets.ACTION_FOCUS_TICK";

    @Override protected int getDefaultWidthDp() { return 155; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_focus; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        rv.setOnClickPendingIntent(R.id.widget_root, actionPi(ctx, ACTION_TOGGLE, 101));
        rv.setOnClickPendingIntent(R.id.focus_btn_toggle, actionPi(ctx, ACTION_TOGGLE, 101));
        rv.setOnClickPendingIntent(R.id.focus_btn_reset, actionPi(ctx, ACTION_RESET, 102));
        rv.setOnClickPendingIntent(R.id.focus_btn_mode, actionPi(ctx, ACTION_MODE, 103));
    }

    private static PendingIntent actionPi(Context ctx, String action, int reqCode) {
        Intent i = new Intent(ctx, FocusWidgetProvider.class);
        i.setAction(action);
        return PendingIntent.getBroadcast(ctx, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (act == null) return;

        boolean changed = false;
        if (ACTION_TOGGLE.equals(act)) {
            boolean running = Prefs.isFocusRunning(context);
            if (running) {
                long rem = Prefs.getFocusRemainingMs(context);
                Prefs.setFocusState(context, false, rem, 0L);
                cancelTick(context);
            } else {
                long rem = Prefs.getFocusRemainingMs(context);
                if (rem <= 1000L) {
                    rem = Prefs.getFocusDurationMs(Prefs.getFocusMode(context));
                }
                long end = System.currentTimeMillis() + rem;
                Prefs.setFocusState(context, true, rem, end);
                scheduleTick(context);
            }
            changed = true;
        } else if (ACTION_RESET.equals(act)) {
            int mode = Prefs.getFocusMode(context);
            Prefs.setFocusState(context, false, Prefs.getFocusDurationMs(mode), 0L);
            cancelTick(context);
            changed = true;
        } else if (ACTION_MODE.equals(act)) {
            int nextMode = (Prefs.getFocusMode(context) + 1) % 3;
            Prefs.setFocusMode(context, nextMode);
            cancelTick(context);
            changed = true;
        } else if (ACTION_TICK.equals(act)) {
            if (Prefs.isFocusRunning(context)) {
                long rem = Prefs.getFocusRemainingMs(context);
                if (rem <= 0L) {
                    int mode = Prefs.getFocusMode(context);
                    if (mode != 2) Prefs.incrementFocusSessions(context);
                    Prefs.setFocusState(context, false, Prefs.getFocusDurationMs(mode), 0L);
                    cancelTick(context);
                } else {
                    scheduleTick(context);
                }
                changed = true;
            }
        }

        if (changed) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, FocusWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false);
            }
        }
    }

    public static void scheduleTick(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = actionPi(ctx, ACTION_TICK, 199);
        long trigger = android.os.SystemClock.elapsedRealtime() + 30_000L; // non-waking update while active
        am.set(AlarmManager.ELAPSED_REALTIME, trigger, pi);
    }

    private static void cancelTick(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(actionPi(ctx, ACTION_TICK, 199));
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, frameIdx);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        int mode = Prefs.getFocusMode(ctx);
        boolean running = Prefs.isFocusRunning(ctx);
        long totalMs = Prefs.getFocusDurationMs(mode);
        long remMs = Prefs.getFocusRemainingMs(ctx);
        if (running && remMs <= 0L) {
            running = false;
            remMs = totalMs;
        }
        int sessions = Prefs.getFocusSessions(ctx);

        String modeLbl = Prefs.getFocusModeLabel(mode);
        boolean blinkOn = frameIdx < 0 || (frameIdx & 1) == 0;
        String stateTag = running ? (blinkOn ? "> RUN" : "* RUN") : (blinkOn ? "IDLE _" : "IDLE");
        AsciiDraw.drawTuiFrame(sf, "POMO // " + modeLbl, stateTag);

        long totalSec = (remMs + 999L) / 1000L;
        long mm = totalSec / 60L;
        long ss = totalSec % 60L;
        String timeStr = String.format(Locale.US, "%02d:%02d", mm, ss);
        if (running && !blinkOn) {
            timeStr = timeStr.replace(':', ' ');
        }

        float bodyTop = 26f * s;
        float btnTop = sf.h - 33f * s;
        float bodyH = Math.max(40f * s, btnTop - bodyTop);

        // Large tty-clock 3x5 block-matrix timer readout
        int digitColor = (frameIdx >= 0 && running && !blinkOn) ? pal.accent : pal.inkPrimary;
        AsciiDraw.drawBlockTime(c, timeStr, sf.w * 0.5f, bodyTop + bodyH * 0.34f,
                sf.w - padX * 2.2f, bodyH * 0.44f,
                digitColor, pal.hasAccent ? pal.accent : pal.inkSecondary, pal.levelColors[0]);

        // Console progress bar with 4-phase sweep pulse
        float elapsedFrac = 1f - (remMs / (float) Math.max(1L, totalMs));
        float animFrac = frameIdx >= 0 ? Math.min(1f, elapsedFrac + (frameIdx % 4 == 1 ? 0.06f : 0f)) : elapsedFrac;
        AsciiDraw.drawSegmentedBar(c, padX, bodyTop + bodyH * 0.65f, sf.w - padX * 2f, 4.8f * s, animFrac, 16, pal);

        // Taskwarrior/session markers
        StringBuilder sessSb = new StringBuilder("SESS ");
        int litCount = (sessions > 0 && sessions % 4 == 0) ? 4 : (sessions % 4);
        int activeSlot = frameIdx >= 0 ? (frameIdx % 4) : -1;
        for (int i = 0; i < 4; i++) {
            boolean lit = i < litCount;
            if (i == activeSlot) {
                sessSb.append(lit ? "[*]" : "[>]");
            } else {
                sessSb.append(lit ? "[x]" : "[ ]");
            }
            if (i < 3) sessSb.append(' ');
        }
        if (sessions >= 4) sessSb.append(" x").append(sessions);
        Paint sp = AsciiDraw.pooledMonoPaint(1, 7.1f * s, (litCount > 0 || !blinkOn) ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
        c.drawText(sessSb.toString(), sf.w * 0.5f, bodyTop + bodyH * 0.90f, sp);

        // Sharp TUI control buttons matching widget_focus.xml weights (1.4, 0.8, 1.0)
        float btnBot = sf.h - 11f * s;
        float innerW = sf.w - 22f * s;
        float w1 = innerW * (1.4f / 3.2f);
        float w2 = innerW * (0.8f / 3.2f);
        float w3 = innerW * (1.0f / 3.2f);
        float x1 = 11f * s;
        float x2 = x1 + w1;
        float x3 = x2 + w2;

        drawPillBtn(c, x1 + 1.5f * s, btnTop, x1 + w1 - 1.5f * s, btnBot,
                running ? (blinkOn ? "|| PAUSE" : ":: PAUSE") : (blinkOn ? "> START" : "* START"), true, s, pal);
        drawPillBtn(c, x2 + 1.5f * s, btnTop, x2 + w2 - 1.5f * s, btnBot,
                "RST", false, s, pal);
        drawPillBtn(c, x3 + 1.5f * s, btnTop, x3 + w3 - 1.5f * s, btnBot,
                modeLbl, false, s, pal);

        return sf.bitmap;
    }

    private static void drawPillBtn(Canvas c, float l, float t, float r, float b,
                                    String label, boolean accentFill, float s, ThemePalette pal) {
        Paint bg = AsciiDraw.fillPaint(accentFill ? pal.accent : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bg);

        Paint bd = AsciiDraw.strokePaint(accentFill ? pal.accent : pal.border, Math.max(1f, 0.8f * s));
        c.drawRoundRect(new RectF(l, t, r, b), 2.5f * s, 2.5f * s, bd);

        Paint tp = AsciiDraw.pooledMonoPaint(2, 7.6f * s, accentFill ? pal.accentTextOn : pal.inkPrimary, true, Paint.Align.CENTER);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + 2.6f * s, tp);
    }
}
