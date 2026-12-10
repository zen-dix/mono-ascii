package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

public class QuoteWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_QUOTE = "com.mono.asciiwidgets.ACTION_NEXT_QUOTE";

    private static final String[][] QUOTES = {
        { "Simplicity is about subtracting the obvious and adding the meaningful.", "JOHN MAEDA" },
        { "Less, but better.", "DIETER RAMS" },
        { "Perfection is achieved not when there is nothing more to add, but nothing left to take away.", "SAINT-EXUPERY" },
        { "Make it work, make it right, make it fast.", "KENT BECK" },
        { "The best code is no code at all.", "JEFF ATWOOD" },
        { "Waste no more time arguing what a good man should be. Be one.", "MARCUS AURELIUS" },
        { "Discipline equals freedom.", "JOCKO WILLINK" },
        { "First, solve the problem. Then, write the code.", "JOHN JOHNSON" },
        { "Details are not the details. They make the design.", "CHARLES EAMES" },
        { "Focus is saying no to a hundred good ideas.", "STEVE JOBS" },
        { "Small daily improvements over time lead to stunning results.", "ROBIN SHARMA" },
        { "Clarity precedes mastery.", "ROBIN SHARMA" }
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 126; }
    @Override protected int getLayoutId() { return R.layout.widget_quote; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent ni = new Intent(ctx, QuoteWidgetProvider.class);
        ni.setAction(ACTION_NEXT_QUOTE);
        rv.setOnClickPendingIntent(R.id.quote_next_zone, PendingIntent.getBroadcast(
                ctx, 401, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_QUOTE.equals(intent.getAction())) {
            int next = (Prefs.getQuoteIndex(context) + 1) % QUOTES.length;
            Prefs.setQuoteIndex(context, next);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, QuoteWidgetProvider.class));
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
        float padX = 16f * s;

        int idx = Math.abs(Prefs.getQuoteIndex(ctx)) % QUOTES.length;
        String quote = QUOTES[idx][0];
        String author = QUOTES[idx][1];

        AsciiDraw.drawHeader(sf, "QUOTE // #" + (idx + 1), "↻");

        float fontSize = dpW < 200 ? 8.6f * s : 9.6f * s;
        Paint qp = AsciiDraw.monoPaint(fontSize, pal.inkPrimary, false);
        float maxW = sf.w - padX * 2f;
        List<String> wrapped = wrapText("\"" + quote + "\"", qp, maxW);

        float topY = 46f * s;
        float lineH = fontSize * 1.45f;
        int maxLines = Math.max(2, (int) ((sf.h - topY - 26f * s) / lineH));
        for (int i = 0; i < Math.min(maxLines, wrapped.size()); i++) {
            c.drawText(wrapped.get(i), padX, topY + i * lineH, qp);
        }

        Paint ap = AsciiDraw.monoPaint(8f * s, pal.inkSecondary, true);
        c.drawText("— " + author, padX, sf.h - 11f * s, ap);

        Paint np = AsciiDraw.monoPaint(8f * s, pal.inkMuted, true);
        np.setTextAlign(Paint.Align.RIGHT);
        c.drawText("[NEXT →]", sf.w - padX, sf.h - 11f * s, np);

        return sf.bitmap;
    }

    private static List<String> wrapText(String text, Paint p, float maxW) {
        List<String> out = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String w : words) {
            String cand = line.length() == 0 ? w : (line + " " + w);
            if (p.measureText(cand) <= maxW) {
                line.setLength(0);
                line.append(cand);
            } else {
                if (line.length() > 0) out.add(line.toString());
                line.setLength(0);
                line.append(w);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }
}
