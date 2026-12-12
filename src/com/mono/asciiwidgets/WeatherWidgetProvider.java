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

        NetClient.WeatherData w = NetClient.loadWeather(ctx);
        boolean useF = Prefs.isFahrenheit(ctx);
        String city = AsciiDraw.ellipsize(w.city.toUpperCase(Locale.US), 14);
        String unitTag = (w.isDemo ? "DEMO " : "") + (useF ? "°F" : "°C");
        AsciiDraw.drawTuiFrame(sf, "WTTR.IN // " + city, unitTag);

        double temp = useF ? (w.tempC * 9.0 / 5.0 + 32.0) : w.tempC;
        double feels = useF ? (w.feelsC * 9.0 / 5.0 + 32.0) : w.feelsC;
        double minT = useF ? (w.minC * 9.0 / 5.0 + 32.0) : w.minC;
        double maxT = useF ? (w.maxC * 9.0 / 5.0 + 32.0) : w.maxC;

        String[] art = asciiArtForCode(w.code, w.isDay, frameIdx < 0 ? 0 : frameIdx);
        String cond = labelForCode(w.code);
        boolean wide = dpW >= 210;

        float[] vals = new float[w.next12hC.length];
        for (int i = 0; i < w.next12hC.length; i++) {
            vals[i] = useF ? (w.next12hC[i] * 9f / 5f + 32f) : w.next12hC[i];
        }

        String[] animMarkers = { "[*]", "[+]", "[.]", "[:]", "[o]", "[~]" };
        int wf = frameIdx < 0 ? 0 : (frameIdx % 6);
        String condLine = frameIdx >= 0 ? (animMarkers[wf] + " " + cond) : cond;

        if (wide) {
            // Left: Animated 5-line wttr.in ASCII weather art
            float artFont = 9.0f * s;
            float cellW = 5.6f * s;
            float lineH = 10.6f * s;
            int artCol = (frameIdx >= 0 && (wf % 3 == 0) && pal.hasAccent) ? pal.accent : pal.inkPrimary;
            AsciiDraw.drawAsciiBlock(c, art, padX, 34f * s, artFont, lineH, cellW, artCol, true);

            Paint condP = AsciiDraw.pooledMonoPaint(0, 7.8f * s,
                    (frameIdx >= 0 && wf == 0) ? pal.inkPrimary : pal.inkSecondary, true, Paint.Align.LEFT);
            condP.setLetterSpacing(0.04f);
            c.drawText(condLine, padX, sf.h - 13f * s, condP);

            // Vertical TUI rule separator
            float divX = padX + 86f * s;
            c.drawLine(divX, 23f * s, divX, sf.h - 11f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.75f * s)));

            // Right: aligned wttr.in readout + animated 12h trend bar
            float rx = divX + 10f * s;
            float rightEdge = sf.w - padX;
            long tRnd = Math.round(temp);
            String tempStr = (tRnd > 0 ? "+" : "") + tRnd + (useF ? "°F" : "°C");

            Paint tempP = AsciiDraw.pooledMonoPaint(1, 22f * s, pal.inkPrimary, true, Paint.Align.LEFT);
            c.drawText(tempStr, rx, 44f * s, tempP);

            Paint flP = AsciiDraw.pooledMonoPaint(2, 8.2f * s, pal.inkMuted, false, Paint.Align.RIGHT);
            c.drawText(String.format(Locale.US, "FEELS %d°", Math.round(feels)), rightEdge, 44f * s, flP);

            Paint metaP = AsciiDraw.pooledMonoPaint(3, 8.2f * s, pal.inkSecondary, false, Paint.Align.LEFT);
            String[] windAnim = { ">  ", " > ", "  >", ">> ", " >>", "  >" };
            String windSep = frameIdx >= 0 ? windAnim[wf] : " ";
            c.drawText(String.format(Locale.US, "WIND %s %d km/h", windSep, Math.round(w.windKmh)), rx, 62f * s, metaP);
            c.drawText(String.format(Locale.US, "HUM  %d%% · %d/%d°", w.humidity, Math.round(minT), Math.round(maxT)),
                    rx, 76f * s, metaP);

            c.drawLine(rx, 86f * s, rightEdge, 86f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.7f * s)));

            Paint lbl12 = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkMuted, true, Paint.Align.LEFT);
            c.drawText("12H", rx, sf.h - 13f * s, lbl12);

            int maxCols = Math.max(8, Math.min(12, (int) ((rightEdge - rx - 24f * s) / (7.5f * s))));
            String spk = AsciiDraw.makeTextSparkline(vals, maxCols);
            if (frameIdx >= 0 && spk.length() >= 4) {
                int hl = (wf * spk.length()) / 6;
                char[] ch = spk.toCharArray();
                if (ch[hl] < '█') ch[hl] = '▇';
                spk = new String(ch);
            }
            Paint spkP = AsciiDraw.pooledMonoPaint(1, 10.5f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true, Paint.Align.RIGHT);
            c.drawText(spk, rightEdge, sf.h - 12.5f * s, spkP);
        } else {
            // Compact 2x2 wttr.in block
            AsciiDraw.drawAsciiBlock(c, art, padX, 34f * s, 8.0f * s, 9.2f * s, 5.0f * s,
                    (frameIdx >= 0 && (wf % 3 == 0) && pal.hasAccent) ? pal.accent : pal.inkSecondary, true);

            long tRnd = Math.round(temp);
            Paint tempP = AsciiDraw.pooledMonoPaint(0, 23f * s, pal.inkPrimary, true, Paint.Align.RIGHT);
            c.drawText((tRnd > 0 ? "+" : "") + tRnd + "°", sf.w - padX, 55f * s, tempP);

            String spk = AsciiDraw.makeTextSparkline(vals, 8);
            if (frameIdx >= 0 && spk.length() >= 4) {
                int hl = (wf * spk.length()) / 6;
                char[] ch = spk.toCharArray();
                if (ch[hl] < '█') ch[hl] = '▇';
                spk = new String(ch);
            }
            Paint spkP = AsciiDraw.pooledMonoPaint(1, 8.2f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.RIGHT);
            c.drawText(spk, sf.w - padX, 71f * s, spkP);

            c.drawLine(padX, sf.h - 33f * s, sf.w - padX, sf.h - 33f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.7f * s)));

            Paint condP = AsciiDraw.pooledMonoPaint(2, 7.8f * s, pal.inkPrimary, true, Paint.Align.LEFT);
            c.drawText(condLine, padX, sf.h - 21.5f * s, condP);

            Paint metaP = AsciiDraw.pooledMonoPaint(3, 7.4f * s, pal.inkMuted, false, Paint.Align.LEFT);
            c.drawText(String.format(Locale.US, "H:%d%% W:%d %d/%d°",
                    w.humidity, Math.round(w.windKmh), Math.round(minT), Math.round(maxT)),
                    padX, sf.h - 11.5f * s, metaP);
        }
        return sf.bitmap;
    }

    private static String[] asciiArtForCode(int code, boolean isDay, int phase) {
        int p = phase % 6;
        if (code == 0 || code == 1) {
            if (isDay) {
                switch (p) {
                    case 1: return new String[] {
                        "     |     ",
                        "  \\ .-. /  ",
                        " --(   )-- ",
                        "  / `-' \\  ",
                        "     |     "
                    };
                    case 2: return new String[] {
                        "   /   \\   ",
                        "    .-.    ",
                        " -=( * )=- ",
                        "    `-'    ",
                        "   \\   /   "
                    };
                    case 3: return new String[] {
                        "   . | .   ",
                        "    .-.    ",
                        " - (   ) - ",
                        "    `-'    ",
                        "   . | .   "
                    };
                    case 4: return new String[] {
                        "  \\  |  /  ",
                        "   '.-.'   ",
                        " ==( O )== ",
                        "   .'-'.   ",
                        "  /  |  \\  "
                    };
                    case 5: return new String[] {
                        "    \\|/    ",
                        "  . .-. .  ",
                        " --(   )-- ",
                        "  ' `-' '  ",
                        "    /|\\    "
                    };
                    default: return new String[] {
                        "   \\   /   ",
                        "    .-.    ",
                        " - (   ) - ",
                        "    `-'    ",
                        "   /   \\   "
                    };
                }
            }
            switch (p) {
                case 1: return new String[] {
                    " *  _..    ",
                    "  .'   +   ",
                    "  |    .   ",
                    "  '.__   * ",
                    "           "
                };
                case 2: return new String[] {
                    "    _..  . ",
                    "  .'   *   ",
                    "  |        ",
                    "  '.__  +  ",
                    "     *     "
                };
                case 3: return new String[] {
                    "  . _..    ",
                    "  .'   .   ",
                    "  |    *   ",
                    "  '.__     ",
                    "       .   "
                };
                case 4: return new String[] {
                    " +  _..  * ",
                    "  .'   o   ",
                    "  |    .   ",
                    "  '.__     ",
                    "   *       "
                };
                case 5: return new String[] {
                    "   ._..  . ",
                    "  .'   *   ",
                    "  |    +   ",
                    "  '.__   . ",
                    "     .     "
                };
                default: return new String[] {
                    "    _..    ",
                    "  .'   *   ",
                    "  |    .   ",
                    "  '.__     ",
                    "           "
                };
            }
        } else if (code == 2) {
            switch (p % 3) {
                case 1: return new String[] {
                    "   |       ",
                    " _ /\"\".-.  ",
                    "  -\\_(   ).",
                    "   /(___(__)",
                    "           "
                };
                case 2: return new String[] {
                    "  .  |  .  ",
                    " _ /\"\".-.  ",
                    "   \\_(   ).",
                    "   /(___(__)",
                    "           "
                };
                default: return new String[] {
                    "  \\  /     ",
                    " _ /\"\".-.  ",
                    "   \\_(   ).",
                    "   /(___(__)",
                    "           "
                };
            }
        } else if (code == 3) {
            return (p % 2) == 0 ? new String[] {
                "    .--.   ",
                " .-(    ). ",
                "(___.__)__)",
                "           ",
                "           "
            } : new String[] {
                "   .--.    ",
                ".-(    ).  ",
                "(___.__)__)",
                "           ",
                "           "
            };
        } else if (code == 45 || code == 48) {
            return (p % 2) == 0 ? new String[] {
                " _ - _ - _ ",
                "  _ - _ -  ",
                " _ - _ - _ ",
                "  _ - _ -  ",
                "           "
            } : new String[] {
                "  _ - _ -  ",
                " _ - _ - _ ",
                "  _ - _ -  ",
                " _ - _ - _ ",
                "           "
            };
        } else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            switch (p) {
                case 1: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " , ' , '   ",
                    "  ' , ' ,  "
                };
                case 2: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    "  / / / /  ",
                    " / / / /   "
                };
                case 3: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " . ' . '   ",
                    "' . ' .    "
                };
                case 4: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " , / , /   ",
                    " / , / ,   "
                };
                case 5: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " ' . ' .   ",
                    "  . ' . '  "
                };
                default: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    "  ' ' ' '  ",
                    " ' ' ' '   "
                };
            }
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            switch (p) {
                case 1: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " *   *   * ",
                    "  * *  *   "
                };
                case 2: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    "   *  *  * ",
                    " *  *  *   "
                };
                case 3: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " *  *   *  ",
                    "  *   *  * "
                };
                case 4: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    "  +  *  +  ",
                    " *  +  *   "
                };
                case 5: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    " . *  * .  ",
                    "  *  .  *  "
                };
                default: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    "  *  *  *  ",
                    " *  *  *   "
                };
            }
        } else if (code >= 95) {
            switch (p % 3) {
                case 1: return new String[] {
                    "    .--.   ",
                    " .-( *  ). ",
                    "(___.__)__)",
                    "   //  //  ",
                    "  '  '     "
                };
                case 2: return new String[] {
                    "    .--.   ",
                    " .-(  * ). ",
                    "(___.__)__)",
                    "  /_ / /_  ",
                    "  '   /    "
                };
                default: return new String[] {
                    "    .--.   ",
                    " .-(    ). ",
                    "(___.__)__)",
                    "  /_/ /_/  ",
                    "  /  /     "
                };
            }
        }
        return new String[] {
            "    .--.   ",
            " .-(    ). ",
            "(___.__)__)",
            "           ",
            "           "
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
