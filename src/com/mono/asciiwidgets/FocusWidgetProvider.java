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
        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                ctx, appWidgetId * 10 + 1, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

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
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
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

        String stateTag = running ? "RUN ●" : "IDLE ○";
        AsciiDraw.drawHeader(sf, "FOCUS", stateTag);

        long totalSec = (remMs + 999L) / 1000L;
        long mm = totalSec / 60L;
        long ss = totalSec % 60L;
        String timeStr = String.format(Locale.US, "%02d:%02d", mm, ss);

        float bodyTop = 34f * s;
        float btnTop = sf.h - 34f * s;
        float bodyH = Math.max(36f * s, btnTop - bodyTop);

        float tSize = Math.min(dpW < 200 ? 27f : 34f, bodyH / s * 0.42f) * s;
        Paint timeP = AsciiDraw.monoPaint(tSize, pal.inkPrimary, true);
        timeP.setTextAlign(Paint.Align.CENTER);
        c.drawText(timeStr, sf.w * 0.5f, bodyTop + bodyH * 0.44f, timeP);

        // Progress bar
        float elapsedFrac = 1f - (remMs / (float) Math.max(1L, totalMs));
        AsciiDraw.drawSegmentedBar(c, padX, bodyTop + bodyH * 0.56f, sf.w - padX * 2f, 5.5f * s, elapsedFrac, 16, pal);

        // Session dots
        StringBuilder sessSb = new StringBuilder("SESS ");
        for (int i = 0; i < 4; i++) {
            sessSb.append(i < (sessions % 4) || (sessions > 0 && sessions % 4 == 0) ? "● " : "○ ");
        }
        if (sessions >= 4) sessSb.append("×").append(sessions);
        Paint sp = AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, false);
        sp.setTextAlign(Paint.Align.CENTER);
        c.drawText(sessSb.toString().trim(), sf.w * 0.5f, bodyTop + bodyH * 0.86f, sp);

        // Bottom control pills matching widget_focus.xml weights (1.4, 0.8, 1.0)
        float btnBot = sf.h - 8f * s;
        float innerW = sf.w - 20f * s;
        float w1 = innerW * (1.4f / 3.2f);
        float w2 = innerW * (0.8f / 3.2f);
        float w3 = innerW * (1.0f / 3.2f);
        float x1 = 10f * s;
        float x2 = x1 + w1;
        float x3 = x2 + w2;

        drawPillBtn(c, x1 + 2f * s, btnTop, x1 + w1 - 2f * s, btnBot,
                running ? "❚❚ PAUSE" : "▶ START", running, s, pal);
        drawPillBtn(c, x2 + 2f * s, btnTop, x2 + w2 - 2f * s, btnBot,
                "↺", false, s, pal);
        drawPillBtn(c, x3 + 2f * s, btnTop, x3 + w3 - 2f * s, btnBot,
                Prefs.getFocusModeLabel(mode), false, s, pal);

        return sf.bitmap;
    }

    private static void drawPillBtn(Canvas c, float l, float t, float r, float b,
                                    String label, boolean inverted, float s, ThemePalette pal) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(inverted ? pal.inkPrimary : pal.bgElevated);
        c.drawRoundRect(new RectF(l, t, r, b), 8f * s, 8f * s, bg);

        Paint bd = new Paint(Paint.ANTI_ALIAS_FLAG);
        bd.setStyle(Paint.Style.STROKE);
        bd.setStrokeWidth(Math.max(1f, 0.8f * s));
        bd.setColor(pal.border);
        c.drawRoundRect(new RectF(l, t, r, b), 8f * s, 8f * s, bd);

        Paint tp = AsciiDraw.monoPaint(8.2f * s, inverted ? pal.bg : pal.inkPrimary, true);
        tp.setTextAlign(Paint.Align.CENTER);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + 3f * s, tp);
    }
}
