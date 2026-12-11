package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Locale;

public class WeatherMiniWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_UNIT = WeatherWidgetProvider.ACTION_TOGGLE_UNIT;

    @Override protected int getDefaultWidthDp() { return 155; }
    @Override protected int getDefaultHeightDp() { return 66; }

    @Override
    protected void bindCustomViews(Context ctx, android.widget.RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        android.content.Intent ui = new android.content.Intent(ctx, WeatherMiniWidgetProvider.class);
        ui.setAction(ACTION_TOGGLE_UNIT);
        rv.setOnClickPendingIntent(R.id.widget_root, android.app.PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 4, ui,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, android.content.Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_UNIT.equals(intent.getAction())) {
            Prefs.setFahrenheit(context, !Prefs.isFahrenheit(context));
            android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, WeatherMiniWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected boolean needsNetworkRefresh(Context ctx, boolean explicitRefresh) {
        if (explicitRefresh) return true;
        return System.currentTimeMillis() - Prefs.getWeatherLastSync(ctx) > 30 * 60 * 1000L;
    }

    @Override
    protected void performNetworkFetch(Context ctx) {
        NetClient.fetchWeather(ctx);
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
        float padX = 12f * s;

        NetClient.WeatherData w = NetClient.loadWeather(ctx);
        boolean useF = Prefs.isFahrenheit(ctx);
        double temp = useF ? (w.tempC * 9.0 / 5.0 + 32.0) : w.tempC;
        double minT = useF ? (w.minC * 9.0 / 5.0 + 32.0) : w.minC;
        double maxT = useF ? (w.maxC * 9.0 / 5.0 + 32.0) : w.maxC;

        String[] miniArt = miniIcon(w.code, w.isDay);
        float artTop = sf.h * 0.5f - 10f * s;
        AsciiDraw.drawAsciiBlock(c, miniArt, padX, artTop, 8.2f * s, 9.5f * s, 5.2f * s, pal.accent, true);

        Paint tempP = AsciiDraw.monoPaint(24f * s, pal.inkPrimary, true);
        float tempX = padX + 38f * s;
        c.drawText(Math.round(temp) + "°", tempX, sf.h * 0.5f + 8f * s, tempP);

        float rightX = sf.w - padX;
        Paint cityP = AsciiDraw.monoPaint(8.5f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true);
        cityP.setTextAlign(Paint.Align.RIGHT);
        c.drawText(AsciiDraw.ellipsize(w.city.toUpperCase(Locale.US), 10), rightX - 18f * s, sf.h * 0.5f - 4f * s, cityP);

        Paint metaP = AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, false);
        metaP.setTextAlign(Paint.Align.RIGHT);
        String meta = dpW >= 210
                ? String.format(Locale.US, "H%d%% · %d/%d° · W%d", w.humidity, Math.round(minT), Math.round(maxT), Math.round(w.windKmh))
                : String.format(Locale.US, "%d/%d° · H%d%%", Math.round(minT), Math.round(maxT), w.humidity);
        c.drawText(meta, rightX, sf.h * 0.5f + 10f * s, metaP);

        return sf.bitmap;
    }

    private static String[] miniIcon(int code, boolean isDay) {
        if (code == 0 || code == 1) {
            return isDay
                    ? new String[] { " \\|/ ", " -(O)-", " /|\\ " }
                    : new String[] { "  _..", ".'  *", " '._ " };
        } else if (code == 2 || code == 3) {
            return new String[] { "  .--.", ".(   )", "(___)" };
        } else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            return new String[] { " .--.", "(___)", " / / " };
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            return new String[] { " .--.", "(___)", " * * " };
        } else if (code >= 95) {
            return new String[] { " .--.", "(___)", " /_/ " };
        }
        return new String[] { " ~~~ ", "~~~~ ", " ~~~ " };
    }
}
