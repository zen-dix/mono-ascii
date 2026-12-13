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
        float padX = 12f * s;

        NetClient.WeatherData w = NetClient.loadWeather(ctx);
        boolean useF = Prefs.isFahrenheit(ctx);
        String city = AsciiDraw.ellipsize(w.city.toUpperCase(Locale.US), 9);
        String[] miniSpin = { "* ", "+ ", ". ", ": ", ". ", "+ " };
        String unitTag = (frameIdx >= 0 ? miniSpin[frameIdx % 6] : "") + (useF ? "°F" : "°C");
        AsciiDraw.drawTuiFrame(sf, "WTTR // " + city, unitTag);

        double temp = useF ? (w.tempC * 9.0 / 5.0 + 32.0) : w.tempC;
        double minT = useF ? (w.minC * 9.0 / 5.0 + 32.0) : w.minC;
        double maxT = useF ? (w.maxC * 9.0 / 5.0 + 32.0) : w.maxC;

        String[] miniArt = miniIcon(w.code, w.isDay, frameIdx < 0 ? 0 : frameIdx);
        float artTop = 28f * s;
        int artColor = (frameIdx >= 0 && (frameIdx % 3 == 1)) ? pal.inkPrimary : pal.accent;
        AsciiDraw.drawAsciiBlock(c, miniArt, padX, artTop, 7.6f * s, 8.6f * s, 4.8f * s, artColor, true);

        long tRnd = Math.round(temp);
        Paint tempP = AsciiDraw.pooledMonoPaint(0, 20f * s, pal.inkPrimary, true, Paint.Align.LEFT);
        c.drawText((tRnd > 0 ? "+" : "") + tRnd + "°", padX + 36f * s, 48f * s, tempP);

        float rightX = sf.w - padX;
        Paint metaP = AsciiDraw.pooledMonoPaint(1, 7.4f * s, pal.inkSecondary, true, Paint.Align.RIGHT);
        String topMeta = String.format(Locale.US, "H:%d%% W:%d", w.humidity, Math.round(w.windKmh));
        String botMeta = String.format(Locale.US, "%d/%d°", Math.round(minT), Math.round(maxT));
        c.drawText(topMeta, rightX, 37f * s, metaP);
        metaP.setColor((frameIdx >= 0 && (frameIdx & 1) == 0) ? pal.inkSecondary : pal.inkMuted);
        c.drawText(botMeta, rightX, 49f * s, metaP);

        return sf.bitmap;
    }

    private static String[] miniIcon(int code, boolean isDay, int phase) {
        int p = phase % 6;
        if (code == 0 || code == 1) {
            if (isDay) {
                switch (p) {
                    case 1: return new String[] { " -|- ", "-(*)-", " -|- " };
                    case 2: return new String[] { " /|\\ ", " -(O)-", " \\|/ " };
                    case 3: return new String[] { "  |  ", "=(*)= ", "  |  " };
                    case 4: return new String[] { ".\\|/.", "-(O)-", "'/|\\'" };
                    case 5: return new String[] { " \\|/ ", "=(@)=", " /|\\ " };
                    default: return new String[] { " \\|/ ", " -(O)-", " /|\\ " };
                }
            } else {
                switch (p) {
                    case 1: return new String[] { "  _..", ".'  +", " '._*" };
                    case 2: return new String[] { "* _..", ".'  .", " '._ " };
                    case 3: return new String[] { "  _..", ".'  *", " '._." };
                    case 4: return new String[] { "+ _..", ".'  o", " '._*" };
                    case 5: return new String[] { " . _..", ".'  *", " '._+" };
                    default: return new String[] { "  _..", ".'  *", " '._ " };
                }
            }
        } else if (code == 2 || code == 3) {
            return (p % 3 == 0)
                    ? new String[] { " (~~) ", "(~  ~)", " ~~~~ " }
                    : (p % 3 == 1 ? new String[] { "(~~)  ", "(~ ~) ", " ~~~  " }
                                  : new String[] { "  (~~)", "(~  ~)", "  ~~~ " });
        } else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            switch (p) {
                case 1: return new String[] { "(~~~~)", " / / /", "/ / / " };
                case 2: return new String[] { " (~~~)", "/ / / ", " / / /" };
                case 3: return new String[] { "(~~~~)", " / , /", ", / , " };
                case 4: return new String[] { "(~~~) ", "/ / , ", " / , /" };
                case 5: return new String[] { " (~~~)", " / / /", "o , o " };
                default: return new String[] { "(~~~~)", "/ / / ", " / / /" };
            }
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            switch (p) {
                case 1: return new String[] { "(~~~~)", " *  * ", "  * * " };
                case 2: return new String[] { " (~~~)", "*  *  ", " *  * " };
                case 3: return new String[] { "(~~~~)", " . * .", "*  + *" };
                case 4: return new String[] { "(~~~) ", "* + * ", " . * ." };
                case 5: return new String[] { " (~~~)", " + * +", "*  . *" };
                default: return new String[] { "(~~~~)", "* * * ", " * * *" };
            }
        } else if (code >= 95) {
            return (p % 2 == 0)
                    ? new String[] { "(~##~)", " /_/ /", "/ / / " }
                    : new String[] { "(~##~)", "/ /_/", " / * /" };
        }
        return (p & 1) == 0
                ? new String[] { "~ - ~", "- ~ -", "~ - ~" }
                : new String[] { "- ~ -", "~ - ~", "- ~ -" };
    }
}
