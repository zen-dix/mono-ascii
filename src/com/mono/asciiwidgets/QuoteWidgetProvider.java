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

    private static final int[] QUOTE_FRAMES = {
        R.id.quote_f0, R.id.quote_f1, R.id.quote_f2, R.id.quote_f3, R.id.quote_f4, R.id.quote_f5
    };

    /**
     * Pure TextView ViewFlipper RemoteViews — 0-blur vector typography over Binder.
     */
    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean animOn = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int idx = Math.abs(Prefs.getQuoteIndex(ctx)) % QUOTES.length;
        String baseQuote = QUOTES[idx][0];
        String quoteStatic = "> \"" + baseQuote + "\"";
        String author = "-- " + QUOTES[idx][1];
        String[] cursors = { "_", " ", "_", " ", "*", " " };
        String[] prompts = { "> ", ": ", "* ", "| ", "> ", ". " };

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_quote);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgTuiDrawableRes);
            rv.setTextViewText(R.id.quote_title, "[ QUOTE // #" + (idx + 1) + " ]");
            rv.setTextColor(R.id.quote_title, pal.hasAccent ? pal.accent : pal.inkSecondary);
            rv.setTextViewText(R.id.quote_refresh, "");
            rv.setViewVisibility(R.id.quote_refresh, android.view.View.GONE);
            rv.setInt(R.id.quote_divider, "setBackgroundColor", pal.border);
            rv.setTextViewText(R.id.quote_body, quoteStatic);
            rv.setTextColor(R.id.quote_body, pal.inkPrimary);
            if (animOn) {
                for (int f = 0; f < QUOTE_FRAMES.length; f++) {
                    rv.setTextViewText(QUOTE_FRAMES[f], prompts[f] + "\"" + baseQuote + "\"" + cursors[f]);
                    rv.setTextColor(QUOTE_FRAMES[f], pal.inkPrimary);
                }
            }
            rv.setViewVisibility(R.id.tui_flipper, animOn ? android.view.View.VISIBLE : android.view.View.GONE);
            rv.setViewVisibility(R.id.quote_body, animOn ? android.view.View.GONE : android.view.View.VISIBLE);
            rv.setTextViewText(R.id.quote_author, author);
            rv.setTextColor(R.id.quote_author, pal.inkSecondary);
            rv.setTextViewText(R.id.quote_next, "[NEXT >]");
            rv.setTextColor(R.id.quote_next, pal.hasAccent ? pal.accent : pal.inkMuted);
            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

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
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Used for Studio preview card. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        int idx = Math.abs(Prefs.getQuoteIndex(ctx)) % QUOTES.length;
        String quote = QUOTES[idx][0];
        String author = QUOTES[idx][1];

        AsciiDraw.drawTuiFrame(sf, "QUOTE // #" + (idx + 1), "STDIO");

        float fontSize = dpW < 200 ? 8.4f * s : 9.2f * s;
        Paint qp = AsciiDraw.pooledMonoPaint(0, fontSize, pal.inkPrimary, false, Paint.Align.LEFT);
        float maxW = sf.w - padX * 2f;
        List<String> wrapped = wrapText("\"" + quote + "\"", qp, maxW);

        float topY = 34f * s;
        float lineH = fontSize * 1.45f;
        int maxLines = Math.max(2, (int) ((sf.h - topY - 26f * s) / lineH));
        for (int i = 0; i < Math.min(maxLines, wrapped.size()); i++) {
            c.drawText(wrapped.get(i), padX, topY + i * lineH, qp);
        }

        Paint ap = AsciiDraw.pooledMonoPaint(1, 8f * s, pal.inkSecondary, true, Paint.Align.LEFT);
        c.drawText("— " + author, padX, sf.h - 11f * s, ap);

        Paint np = AsciiDraw.pooledMonoPaint(2, 8f * s, pal.inkMuted, true, Paint.Align.RIGHT);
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
