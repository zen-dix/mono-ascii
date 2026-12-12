package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.util.Locale;

/**
 * Live Hardware Chronometer Stopwatch widget.
 * Uses Android's native RemoteViews Chronometer (ticks every second inside the launcher with zero wakeup),
 * plus Start/Pause/Reset controls and animated corner MicroAnim.
 */
public class ChronoWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE = "com.mono.asciiwidgets.ACTION_CHRONO_TOGGLE";
    public static final String ACTION_RESET = "com.mono.asciiwidgets.ACTION_CHRONO_RESET";

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_chrono; }

    private static final int[] CHRONO_FRAMES = {
        R.id.chrono_f0, R.id.chrono_f1, R.id.chrono_f2, R.id.chrono_f3, R.id.chrono_f4, R.id.chrono_f5
    };

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean animOn = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean running = Prefs.isChronoRunning(ctx);
        long totalMs = Prefs.getChronoTotalMs(ctx);
        long base = SystemClock.elapsedRealtime() - totalMs;

        String[] runFrames = {
            "[|] RUNNING >>>...",
            "[/] RUNNING .>>>..",
            "[-] RUNNING ..>>>.",
            "[\\] RUNNING ...>>>",
            "[|] RUNNING ....>>",
            "[/] RUNNING >....>"
        };
        String[] pauseFrames = {
            "[||] PAUSED :: READY",
            "[::] PAUSED -- READY",
            "[||] PAUSED .. READY",
            "[--] PAUSED :: READY",
            "[||] PAUSED -- READY",
            "[::] PAUSED .. READY"
        };
        String[] readyFrames = {
            "[*] READY [>.......]",
            "[+] READY [.>......]",
            "[*] READY [..>.....]",
            "[.] READY [...>....]",
            "[+] READY [....>...]",
            "[*] READY [.....>..]"
        };
        String[] frames = running ? runFrames : (totalMs > 0L ? pauseFrames : readyFrames);

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_chrono);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgTuiDrawableRes);
            rv.setTextViewText(R.id.chrono_title, "[ CHRONO // LIVE ]");
            rv.setTextColor(R.id.chrono_title, pal.hasAccent ? pal.accent : pal.inkSecondary);
            rv.setInt(R.id.chrono_divider, "setBackgroundColor", pal.border);

            float sizeSp = (dp[0] < 150 || dp[1] < 130) ? 24f : 31f;
            rv.setTextViewTextSize(R.id.chrono_clock, TypedValue.COMPLEX_UNIT_SP, sizeSp);
            rv.setTextColor(R.id.chrono_clock, pal.inkPrimary);
            rv.setChronometer(R.id.chrono_clock, base, null, running);

            rv.setTextViewText(R.id.chrono_state, running ? "> RUNNING" : (totalMs > 0L ? "|| PAUSED" : "* READY"));
            rv.setTextColor(R.id.chrono_state, running ? pal.accent : pal.inkMuted);
            if (animOn) {
                for (int f = 0; f < CHRONO_FRAMES.length; f++) {
                    rv.setTextViewText(CHRONO_FRAMES[f], frames[f]);
                    rv.setTextColor(CHRONO_FRAMES[f], running ? pal.accent : ((f & 1) == 0 ? pal.inkSecondary : pal.inkMuted));
                }
            }
            rv.setViewVisibility(R.id.tui_flipper, animOn ? android.view.View.VISIBLE : android.view.View.GONE);
            rv.setViewVisibility(R.id.chrono_state, animOn ? android.view.View.GONE : android.view.View.VISIBLE);

            rv.setTextViewText(R.id.chrono_btn_toggle, running ? "[|| PAUSE]" : "[> START]");
            rv.setTextColor(R.id.chrono_btn_toggle, running ? pal.accent : pal.inkPrimary);
            rv.setTextColor(R.id.chrono_btn_reset, pal.inkSecondary);

            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ti = new Intent(ctx, ChronoWidgetProvider.class);
        ti.setAction(ACTION_TOGGLE);
        PendingIntent togglePi = PendingIntent.getBroadcast(
                ctx, 1921, ti, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.chrono_btn_toggle, togglePi);
        rv.setOnClickPendingIntent(R.id.widget_root, togglePi);

        Intent ri = new Intent(ctx, ChronoWidgetProvider.class);
        ri.setAction(ACTION_RESET);
        rv.setOnClickPendingIntent(R.id.chrono_btn_reset, PendingIntent.getBroadcast(
                ctx, 1922, ri, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (ACTION_TOGGLE.equals(act) || ACTION_RESET.equals(act)) {
            if (ACTION_RESET.equals(act)) {
                Prefs.resetChrono(context);
            } else {
                Prefs.toggleChrono(context);
            }
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, ChronoWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Studio gallery preview card. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;

        boolean running = Prefs.isChronoRunning(ctx);
        long totalSec = Prefs.getChronoTotalMs(ctx) / 1000L;
        if (totalSec == 0L) totalSec = 259; // pleasant sample 04:19 when fresh
        String fmt = String.format(Locale.US, "%02d:%02d", (totalSec / 60L) % 100L, totalSec % 60L);

        AsciiDraw.drawTuiFrame(sf, "CHRONO // LIVE", running ? "RUN" : "SEC");

        AsciiDraw.drawBlockTime(c, fmt, sf.w * 0.5f, sf.h * 0.44f,
                sf.w - 30f * s, sf.h * 0.34f,
                pal.inkPrimary, pal.hasAccent ? pal.accent : pal.inkSecondary, pal.levelColors[0]);

        Paint stP = AsciiDraw.pooledMonoPaint(1, 8.0f * s, running ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
        c.drawText(running ? "> RUNNING" : "* READY", sf.w * 0.5f, sf.h - 32f * s, stP);

        Paint btnP = AsciiDraw.pooledMonoPaint(2, 8.0f * s, pal.inkSecondary, true, Paint.Align.CENTER);
        c.drawText((running ? "[|| PAUSE]" : "[> START]") + "  [RST]", sf.w * 0.5f, sf.h - 15f * s, btnP);
        return sf.bitmap;
    }
}
