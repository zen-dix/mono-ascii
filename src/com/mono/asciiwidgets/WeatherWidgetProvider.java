package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Locale;

public class WeatherWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_UNIT = "com.mono.asciiwidgets.ACTION_WX_UNIT";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 132; }

    @Override
    protected void bindCustomViews(Context ctx, android.widget.RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        android.content.Intent ui = new android.content.Intent(ctx, WeatherWidgetProvider.class);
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
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, WeatherWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
            int[] miniIds = mgr.getAppWidgetIds(new android.content.ComponentName(context, WeatherMiniWidgetProvider.class));
            if (miniIds != null && miniIds.length > 0) {
                android.content.Intent mi = new android.content.Intent(context, WeatherMiniWidgetProvider.class);
                mi.setAction(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                mi.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, miniIds);
                context.sendBroadcast(mi);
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
        float padX = 16f * s;

        NetClient.WeatherData w = NetClient.loadWeather(ctx);
        boolean useF = Prefs.isFahrenheit(ctx);
        String city = AsciiDraw.ellipsize(w.city.toUpperCase(Locale.US), 16);
        String rightTag = w.isDemo ? "DEMO ↻" : (useF ? "°F ↻" : "°C ↻");
        AsciiDraw.drawHeader(sf, "WX // " + city, rightTag);

        double temp = useF ? (w.tempC * 9.0 / 5.0 + 32.0) : w.tempC;
        double feels = useF ? (w.feelsC * 9.0 / 5.0 + 32.0) : w.feelsC;
        double minT = useF ? (w.minC * 9.0 / 5.0 + 32.0) : w.minC;
        double maxT = useF ? (w.maxC * 9.0 / 5.0 + 32.0) : w.maxC;

        String[] art = asciiArtForCode(w.code, w.isDay);
        String cond = labelForCode(w.code);
        boolean wide = dpW >= 210;

        if (wide) {
            // Left: ASCII Weather Art
            float artFont = 9.5f * s;
            float cellW = 6.2f * s;
            float lineH = 11f * s;
            AsciiDraw.drawAsciiBlock(c, art, padX, 46f * s, artFont, lineH, cellW, pal.inkPrimary, true);

            Paint condP = AsciiDraw.monoPaint(8.5f * s, pal.inkSecondary, true);
            condP.setLetterSpacing(0.06f);
            c.drawText(cond, padX, sf.h - 12f * s, condP);

            // Center: Big Temp + Telemetry
            float midX = padX + 76f * s;
            Paint tempP = AsciiDraw.monoPaint(33f * s, pal.inkPrimary, true);
            c.drawText(Math.round(temp) + "°", midX, 66f * s, tempP);

            Paint metaP = AsciiDraw.monoPaint(8.5f * s, pal.inkSecondary, false);
            c.drawText(String.format(Locale.US, "FEELS %d° · H %d%%", Math.round(feels), w.humidity), midX, 84f * s, metaP);
            c.drawText(String.format(Locale.US, "WIND  %d km/h", Math.round(w.windKmh)), midX, 97f * s, metaP);
            c.drawText(String.format(Locale.US, "L %d° / H %d°", Math.round(minT), Math.round(maxT)), midX, sf.h - 12f * s, metaP);

            // Right: 12h Monochrome Sparkline
            float sparkX = Math.max(midX + 108f * s, sf.w * 0.63f);
            float sparkW = sf.w - padX - sparkX;
            if (sparkW >= 42f * s) {
                Paint spLbl = AsciiDraw.monoPaint(7.8f * s, pal.inkMuted, true);
                spLbl.setLetterSpacing(0.06f);
                c.drawText("12H TREND", sparkX, 43f * s, spLbl);

                float[] vals = new float[w.next12hC.length];
                for (int i = 0; i < w.next12hC.length; i++) {
                    vals[i] = useF ? (w.next12hC[i] * 9f / 5f + 32f) : w.next12hC[i];
                }
                AsciiDraw.drawSparkline(c, vals, sparkX, 50f * s, sparkW, sf.h - 78f * s, pal, true);
            }
        } else {
            // Compact 2x2 vertical layout
            float artFont = 8.5f * s;
            AsciiDraw.drawAsciiBlock(c, art, padX, 44f * s, artFont, 9.8f * s, 5.5f * s, pal.inkSecondary, true);

            Paint tempP = AsciiDraw.monoPaint(28f * s, pal.inkPrimary, true);
            tempP.setTextAlign(Paint.Align.RIGHT);
            c.drawText(Math.round(temp) + "°", sf.w - padX, 68f * s, tempP);

            Paint condP = AsciiDraw.monoPaint(8.5f * s, pal.inkPrimary, true);
            c.drawText(cond, padX, sf.h - 26f * s, condP);

            Paint metaP = AsciiDraw.monoPaint(8f * s, pal.inkMuted, false);
            c.drawText(String.format(Locale.US, "H:%d%%  W:%d  %d/%d°",
                    w.humidity, Math.round(w.windKmh), Math.round(minT), Math.round(maxT)),
                    padX, sf.h - 12f * s, metaP);
        }
        return sf.bitmap;
    }

    private static String[] asciiArtForCode(int code, boolean isDay) {
        if (code == 0 || code == 1) {
            if (isDay) {
                return new String[] {
                    "  \\ | /  ",
                    " --(O)-- ",
                    "  / | \\  ",
                    "         "
                };
            }
            return new String[] {
                "   _..   ",
                " .'  *   ",
                " |   .   ",
                "  '._    "
            };
        } else if (code == 2) {
            return new String[] {
                "  \\|/    ",
                "  ( )_   ",
                " .(   ). ",
                "(__.___) "
            };
        } else if (code == 3) {
            return new String[] {
                "   .--.  ",
                " .(    ).",
                "(___.__) ",
                "         "
            };
        } else if (code == 45 || code == 48) {
            return new String[] {
                " ~~~~~~~ ",
                "  ~~~~~  ",
                " ~~~~~~~ ",
                "  ~~~~~  "
            };
        } else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            return new String[] {
                "   .--.  ",
                " .(    ).",
                "(___.__) ",
                "  / / /  "
            };
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            return new String[] {
                "   .--.  ",
                " .(    ).",
                "(___.__) ",
                "  * . *  "
            };
        } else if (code >= 95) {
            return new String[] {
                "   .--.  ",
                " .(    ).",
                "(___.__) ",
                "  /_/ /  "
            };
        }
        return new String[] {
            "   .--.  ",
            " .(    ).",
            "(___.__) ",
            "         "
        };
    }

    private static String labelForCode(int code) {
        if (code == 0) return "CLEAR SKY";
        if (code == 1) return "MAINLY CLEAR";
        if (code == 2) return "PARTLY CLOUDY";
        if (code == 3) return "OVERCAST";
        if (code == 45 || code == 48) return "FOG / MIST";
        if (code >= 51 && code <= 57) return "DRIZZLE";
        if (code >= 61 && code <= 67) return "RAIN";
        if (code >= 71 && code <= 77) return "SNOW";
        if (code >= 80 && code <= 82) return "SHOWERS";
        if (code == 85 || code == 86) return "SNOW SHOWERS";
        if (code >= 95) return "THUNDERSTORM";
        return "CLOUDY";
    }
}
