package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.RemoteViews;
import android.widget.Toast;

public class ToggleWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TRIGGER = "com.mono.asciiwidgets.ACTION_TOGGLE_TRIGGER";
    public static final String ACTION_MODE = "com.mono.asciiwidgets.ACTION_TOGGLE_MODE";

    @Override protected int getDefaultWidthDp() { return 155; }
    @Override protected int getDefaultHeightDp() { return 155; }
    @Override protected int getLayoutId() { return R.layout.widget_toggle; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent trig = new Intent(ctx, ToggleWidgetProvider.class);
        trig.setAction(ACTION_TRIGGER);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 701, trig, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent mode = new Intent(ctx, ToggleWidgetProvider.class);
        mode.setAction(ACTION_MODE);
        rv.setOnClickPendingIntent(R.id.toggle_mode_zone, PendingIntent.getBroadcast(
                ctx, 702, mode, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String act = intent.getAction();
        if (act == null) return;
        boolean refresh = false;

        if (ACTION_MODE.equals(act)) {
            Prefs.setToggleMode(context, (Prefs.getToggleMode(context) + 1) % 3);
            refresh = true;
        } else if (ACTION_TRIGGER.equals(act)) {
            int mode = Prefs.getToggleMode(context);
            if (mode == Prefs.TOGGLE_TORCH) {
                toggleTorch(context);
                refresh = true;
            } else if (mode == Prefs.TOGGLE_WIFI) {
                openWifiPanel(context);
                refresh = true;
            } else {
                launchTermux(context);
                refresh = true;
            }
        }

        if (refresh) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, ToggleWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false);
            }
        }
    }

    private static void toggleTorch(Context ctx) {
        try {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash) && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    boolean next = !Prefs.isTorchOn(ctx);
                    cm.setTorchMode(id, next);
                    Prefs.setTorchOn(ctx, next);
                    return;
                }
            }
        } catch (Throwable e) {
            try { Toast.makeText(ctx, "Torch unavailable", Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
        }
    }

    private static void openWifiPanel(Context ctx) {
        try {
            Intent i = new Intent(Build.VERSION.SDK_INT >= 29
                    ? Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                    : Settings.ACTION_WIFI_SETTINGS);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {}
    }

    private static void launchTermux(Context ctx) {
        try {
            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage("com.termux");
            if (launch != null) {
                launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(launch);
                return;
            }
        } catch (Throwable ignored) {}
        try { Toast.makeText(ctx, "Termux not installed", Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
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

        int mode = Prefs.getToggleMode(ctx);
        boolean active = false;
        String title;
        String statusStr;
        String[] art;

        if (mode == Prefs.TOGGLE_TORCH) {
            active = Prefs.isTorchOn(ctx);
            title = "TORCH";
            statusStr = active ? "[ ON  ■ ]" : "[ ■ OFF ]";
            art = active
                    ? new String[] { "  \\ | /  ", " --(█)-- ", "  / | \\  " }
                    : new String[] { "   ...   ", "  ( o )  ", "   '''   " };
        } else if (mode == Prefs.TOGGLE_WIFI) {
            title = "NET";
            statusStr = "[ WI-FI ]";
            art = new String[] { "  .---.  ", " / .-. \\ ", "  /   \\  " };
        } else {
            title = "TERMUX";
            statusStr = "[ >_ SH ]";
            art = new String[] { " ┌─────┐ ", " │ >_  │ ", " └─────┘ " };
        }

        AsciiDraw.drawHeader(sf, "ACT // " + title, "[MODE]");

        float artW = 9f * 5.8f * s;
        float artTop = Math.max(36f * s, sf.h * 0.38f);
        AsciiDraw.drawAsciiBlock(c, art, (sf.w - artW) * 0.5f, artTop, 9f * s, 10.5f * s, 5.8f * s,
                active ? pal.inkPrimary : pal.inkSecondary, true);

        Paint swP = AsciiDraw.monoPaint(12.5f * s, active ? pal.inkPrimary : pal.inkSecondary, true);
        swP.setTextAlign(Paint.Align.CENTER);
        c.drawText(statusStr, sf.w * 0.5f, sf.h - 12f * s, swP);

        return sf.bitmap;
    }
}
