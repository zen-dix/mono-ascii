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
        String city = AsciiDraw.ellipsize(w.city.toUpperCase(Locale.US), 13);

        double temp = useF ? (w.tempC * 9.0 / 5.0 + 32.0) : w.tempC;
        double feels = useF ? (w.feelsC * 9.0 / 5.0 + 32.0) : w.feelsC;
        double minT = useF ? (w.minC * 9.0 / 5.0 + 32.0) : w.minC;
        double maxT = useF ? (w.maxC * 9.0 / 5.0 + 32.0) : w.maxC;

        int wf = frameIdx < 0 ? 0 : (frameIdx % 6);
        String cond = labelForCode(w.code);
        boolean wide = dpW >= 210;

        long tRnd = Math.round(temp);
        String tempShort = (tRnd > 0 ? "+" : "") + tRnd + (useF ? "°F" : "°C");
        String unitTag = wide ? ((w.isDemo ? "DEMO " : "") + (useF ? "°F" : "°C")) : tempShort;
        AsciiDraw.drawTuiFrame(sf, "WTTR // " + city, unitTag);

        float[] vals = new float[w.next12hC.length];
        for (int i = 0; i < w.next12hC.length; i++) {
            vals[i] = useF ? (w.next12hC[i] * 9f / 5f + 32f) : w.next12hC[i];
        }

        int sceneCols = wide ? 24 : 24;
        String[] scene = buildWeatherLandscape(w.code, w.isDay, wf, sceneCols);

        if (wide) {
            // Left: 24x6 full scenic animated ASCII Weather landscape
            float sceneW = sf.w * 0.54f - padX;
            float divX = padX + sceneW + 6f * s;
            float fontSize = Math.max(6.4f * s, Math.min(sceneW / (sceneCols * 0.62f), (sf.h - 46f * s) / (scene.length * 1.16f)));
            float cellW = fontSize * 0.61f;
            float lineH = fontSize * 1.14f;
            float sceneTop = 31f * s;

            drawColoredWeatherScene(c, scene, padX, sceneTop, fontSize, lineH, cellW, pal, w.code, wf);

            Paint condP = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            condP.setLetterSpacing(0.04f);
            c.drawText(cond + String.format(Locale.US, " · %d/%d°", Math.round(minT), Math.round(maxT)),
                    padX, sf.h - 12.5f * s, condP);

            // Vertical rule separator
            c.drawLine(divX, 23f * s, divX, sf.h - 11f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.75f * s)));

            // Right compact HUD
            float rx = divX + 9f * s;
            float rightEdge = sf.w - padX;
            Paint tempP = AsciiDraw.pooledMonoPaint(1, 21f * s, pal.inkPrimary, true, Paint.Align.LEFT);
            c.drawText(tempShort, rx, 44f * s, tempP);

            Paint metaP = AsciiDraw.pooledMonoPaint(2, 7.8f * s, pal.inkSecondary, false, Paint.Align.LEFT);
            c.drawText(String.format(Locale.US, "FEELS %+d°", Math.round(feels)), rx, 59f * s, metaP);
            String[] windAnim = { ">..", ".>.", "..>", ">>.", ".>>", ">.>" };
            String windSep = frameIdx >= 0 ? windAnim[wf] : " ";
            c.drawText(String.format(Locale.US, "W:%s %dkm", windSep, Math.round(w.windKmh)), rx, 72f * s, metaP);
            c.drawText(String.format(Locale.US, "HUM: %d%%", w.humidity), rx, 85f * s, metaP);

            c.drawLine(rx, 93f * s, rightEdge, 93f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.7f * s)));

            Paint lbl12 = AsciiDraw.pooledMonoPaint(0, 7.2f * s, pal.inkMuted, true, Paint.Align.LEFT);
            c.drawText("12H", rx, sf.h - 12.5f * s, lbl12);

            int maxCols = Math.max(6, Math.min(10, (int) ((rightEdge - rx - 22f * s) / (6.8f * s))));
            String spk = AsciiDraw.makeTextSparkline(vals, maxCols);
            if (frameIdx >= 0 && spk.length() >= 4) {
                int hl = (wf * spk.length()) / 6;
                char[] ch = spk.toCharArray();
                if (ch[hl] < '█') ch[hl] = '▇';
                spk = new String(ch);
            }
            Paint spkP = AsciiDraw.pooledMonoPaint(1, 9.8f * s, pal.hasAccent ? pal.accent : pal.inkPrimary, true, Paint.Align.RIGHT);
            c.drawText(spk, rightEdge, sf.h - 12f * s, spkP);
        } else {
            // Compact 2x2: full-width scenic ASCII weather art + footer bar
            float innerW = sf.w - padX * 2f;
            float fontSize = Math.max(5.8f * s, Math.min(innerW / (sceneCols * 0.62f), (sf.h - 54f * s) / (scene.length * 1.12f)));
            float cellW = fontSize * 0.61f;
            float lineH = fontSize * 1.12f;
            float sceneX = (sf.w - sceneCols * cellW) * 0.5f;
            drawColoredWeatherScene(c, scene, sceneX, 30f * s, fontSize, lineH, cellW, pal, w.code, wf);

            c.drawLine(padX, sf.h - 24f * s, sf.w - padX, sf.h - 24f * s,
                    AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.7f * s)));

            Paint metaP = AsciiDraw.pooledMonoPaint(2, 7.5f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            c.drawText(cond + String.format(Locale.US, "  H:%d%% W:%d", w.humidity, Math.round(w.windKmh)),
                    padX, sf.h - 12f * s, metaP);
        }
        return sf.bitmap;
    }

    private static void drawColoredWeatherScene(Canvas c, String[] lines, float x, float y,
                                                float fontSize, float lineH, float cellW,
                                                ThemePalette pal, int code, int phase) {
        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        Paint p = AsciiDraw.pooledMonoPaint(3, fontSize, pal.inkPrimary, true, Paint.Align.CENTER);
        boolean stormFlash = (code >= 95) && (phase == 1 || phase == 4);

        for (int r = 0; r < lines.length; r++) {
            String row = lines[r];
            float ry = y + r * lineH;
            for (int i = 0; i < row.length(); i++) {
                char ch = row.charAt(i);
                if (ch == ' ') continue;
                int col;
                if (ch == '(' || ch == ')' || ch == '~' || ch == '#') {
                    col = (r <= 1) ? pal.inkSecondary : acc;
                } else if (ch == '/' || ch == '|' || ch == ',' || ch == '\'') {
                    col = stormFlash ? pal.inkPrimary : acc;
                } else if (ch == '*' || ch == '+' || ch == '@' || ch == 'O') {
                    col = acc;
                } else if (r == lines.length - 1) {
                    col = (ch == 'o' || ch == '~') ? acc : pal.inkMuted;
                } else {
                    col = pal.inkPrimary;
                }
                p.setColor(col);
                c.drawText(String.valueOf(ch), x + (i + 0.5f) * cellW, ry, p);
            }
        }
    }

    private static String shiftWrap(String s, int shift) {
        int n = s.length();
        if (n == 0) return s;
        int k = ((shift % n) + n) % n;
        return s.substring(n - k) + s.substring(0, n - k);
    }

    private static String[] buildWeatherLandscape(int code, boolean isDay, int phase, int w) {
        int p = ((phase % 6) + 6) % 6;
        String c0 = shiftWrap("   (~~~)       (~ ~~)   ", p * 2);
        String c1 = shiftWrap("  (~   ~)     (~~   ~)  ", p * 2);

        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            // Animated rain: clouds of parentheses/tildes + falling / + puddle splashes
            char[][] grid = new char[6][w];
            for (int r = 0; r < 6; r++) java.util.Arrays.fill(grid[r], ' ');
            putRow(grid[0], c0);
            putRow(grid[1], c1);
            for (int r = 2; r <= 4; r++) {
                for (int col = 0; col < w; col++) {
                    if ((col + r * 2 + p) % 5 == 0) grid[r][col] = '/';
                    else if ((col * 3 + r + p * 2) % 11 == 0) grid[r][col] = ',';
                }
            }
            String ground = (p % 2 == 0)
                    ? "__o..___.,.__~o~___._o__"
                    : "_.,.___~o~___..o.___.,._";
            putRow(grid[5], ground);
            return rowsToStrings(grid);
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            // Animated snowfall: winter clouds + drifting * + snowy pine hills
            char[][] grid = new char[6][w];
            for (int r = 0; r < 6; r++) java.util.Arrays.fill(grid[r], ' ');
            putRow(grid[0], c0);
            putRow(grid[1], c1);
            for (int r = 2; r <= 4; r++) {
                int sway = (p + r) % 3 - 1;
                for (int col = 0; col < w; col++) {
                    int m = (col - r + p + 24) % 6;
                    if (m == 0) {
                        int tx = Math.max(0, Math.min(w - 1, col + sway));
                        grid[r][tx] = ((col + r) % 2 == 0) ? '*' : '+';
                    } else if ((col + p * 2 + r) % 9 == 0) {
                        grid[r][col] = '.';
                    }
                }
            }
            putRow(grid[5], "__/\\__^___/\\__/\\___^____");
            return rowsToStrings(grid);
        } else if (code >= 95) {
            // Thunderstorm: heavy clouds + flashing lightning bolts + angled rain
            char[][] grid = new char[6][w];
            for (int r = 0; r < 6; r++) java.util.Arrays.fill(grid[r], ' ');
            putRow(grid[0], shiftWrap("  (~##~)     (~~##~~)   ", p));
            putRow(grid[1], shiftWrap(" (~####~)   (~######~)  ", p));
            boolean bolt = (p == 1 || p == 4);
            for (int r = 2; r <= 4; r++) {
                for (int col = 0; col < w; col++) {
                    if ((col + r * 2 + p) % 4 == 0) grid[r][col] = '/';
                }
            }
            if (bolt) {
                int bx = (p == 1) ? 7 : 15;
                if (bx + 2 < w) {
                    grid[2][bx] = '/'; grid[2][bx + 1] = '_'; grid[2][bx + 2] = '/';
                    grid[3][bx] = '/'; grid[3][bx + 1] = '/';
                    grid[4][bx - 1] = '/';
                }
            }
            putRow(grid[5], "~o~__.,.__~o~__.,.__~o~_");
            return rowsToStrings(grid);
        } else if (code == 45 || code == 48) {
            // Fog / Mist: gliding tilde haze layers across pines
            String f0 = shiftWrap(" ~ - ~ _ ~ - ~ _ ~ - ~  ", p);
            String f1 = shiftWrap("  ~ _ ~ - ~ _ ~ - ~ _ ~ ", p * 2);
            String f2 = shiftWrap("~-~  _~-~_  ~-~  _~-~_  ", p);
            return new String[] {
                f0,
                f1,
                "   /\\      /\\      /\\   ",
                f2,
                f0,
                "__/  \\____/  \\____/  \\__"
            };
        } else if (code == 2 || code == 3) {
            // Cloudy / Partly Cloudy: drifting clouds made of parentheses and tildes
            String sky0 = (code == 2 && isDay)
                    ? shiftWrap("  (O)   (~~~)   (~ ~~)  ", p)
                    : c0;
            String sky1 = c1;
            String sky2 = shiftWrap("      (~~~~)      (~ ~) ", p + 2);
            return new String[] {
                sky0,
                sky1,
                sky2,
                "                        ",
                "    /\\           /\\     ",
                ".-^/  \\^-.____.-/  \\^-. "
            };
        } else if (isDay) {
            // Clear Day: beaming ASCII sun + wispy tilde cloudlets + horizon hills
            String[] raysTop = { "   \\ | /   ", "    \\|/    ", "   . | .   ", "    \\|/    ", "   \\ | /   ", "   - | -   " };
            String[] raysMid = { "  --(O)--  ", "  -=(*)=-  ", "  --(O)--  ", "  ==(@)==  ", "  --(O)--  ", "  -=(O)=-  " };
            String[] raysBot = { "   / | \\   ", "    /|\\    ", "   ' | '   ", "    /|\\    ", "   / | \\   ", "   - | -   " };
            String wisp = shiftWrap("      (~ ~)     (~~)    ", p);
            return new String[] {
                raysTop[p] + "             ",
                raysMid[p] + wisp.substring(11),
                raysBot[p] + "             ",
                "                        ",
                "        .-^-._     /\\   ",
                "___.-^-'      '-.-/  \\__"
            };
        } else {
            // Clear Night: moon + twinkling * stars + hills
            String s1 = shiftWrap("  *     .      +     *  ", p);
            String s2 = shiftWrap("     +     *      .     ", p * 2);
            return new String[] {
                "  _..   " + s1.substring(8),
                " .'  *  " + s2.substring(8),
                " |      " + s1.substring(8),
                " '.__   " + s2.substring(8),
                "    /\\       .-^-._ /\\  ",
                "___/  \\__.-^-'     /  \\_"
            };
        }
    }

    private static void putRow(char[] dst, String src) {
        for (int i = 0; i < dst.length && i < src.length(); i++) {
            dst[i] = src.charAt(i);
        }
    }

    private static String[] rowsToStrings(char[][] grid) {
        String[] out = new String[grid.length];
        for (int i = 0; i < grid.length; i++) out[i] = new String(grid[i]);
        return out;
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
