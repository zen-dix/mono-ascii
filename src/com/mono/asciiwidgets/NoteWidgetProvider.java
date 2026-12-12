package com.mono.asciiwidgets;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.RemoteViews;
import java.util.Locale;

public class NoteWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NOTE_STYLE = "com.mono.asciiwidgets.ACTION_NOTE_STYLE";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 136; }
    @Override protected int getLayoutId() { return R.layout.widget_note; }

    private static final int[] NOTE_FRAMES = {
        R.id.note_f0, R.id.note_f1, R.id.note_f2, R.id.note_f3, R.id.note_f4, R.id.note_f5
    };

    private SpannableStringBuilder buildNoteFrame(ThemePalette pal, String[] lines, boolean clean,
                                                  int maxLines, int maxChars, int frameIdx) {
        SpannableStringBuilder body = new SpannableStringBuilder();
        int count = Math.min(maxLines, lines.length);
        int cursorPos = count > 0 ? (frameIdx % count) : 0;
        boolean blinkCursor = (frameIdx & 1) == 0;
        for (int i = 0; i < count; i++) {
            if (i > 0) body.append('\n');
            String rawLine = lines[i].trim();
            boolean isDone = rawLine.startsWith("[x]") || rawLine.startsWith("[X]") || rawLine.startsWith("x ");
            String taskText = rawLine;
            if (rawLine.startsWith("[x]") || rawLine.startsWith("[X]") || rawLine.startsWith("[ ]") || rawLine.startsWith("[>]")) {
                taskText = rawLine.substring(3).trim();
            } else if (rawLine.startsWith("x ") || rawLine.startsWith("X ")) {
                taskText = rawLine.substring(2).trim();
            }

            boolean isSwept = (i == cursorPos) && frameIdx >= 0;
            String prefix;
            if (isDone) {
                prefix = isSwept ? "[*] " : "[x] ";
            } else if (clean) {
                prefix = isSwept ? "[>] " : "[ ] ";
            } else {
                prefix = isSwept ? ">" + (i + 1) + ". " : String.format(Locale.US, "[%d] ", i + 1);
            }

            int pStart = body.length();
            body.append(prefix);
            int pColor = isSwept ? pal.accent : (isDone ? pal.inkMuted : pal.inkSecondary);
            body.setSpan(new ForegroundColorSpan(pColor), pStart, body.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

            String suffix = (i == cursorPos && frameIdx >= 0 && blinkCursor) ? "_" : "";
            String txt = AsciiDraw.ellipsize(taskText, Math.max(4, maxChars - suffix.length())) + suffix;
            int tStart = body.length();
            body.append(txt);
            int tColor = isDone ? (isSwept ? pal.inkSecondary : pal.inkMuted)
                    : (isSwept ? pal.inkPrimary : pal.inkSecondary);
            body.setSpan(new ForegroundColorSpan(tColor), tStart, body.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return body;
    }

    /**
     * Pure TextView ViewFlipper RemoteViews — 0-blur vector typography with ~2 KB Binder payload.
     */
    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean clean = Prefs.isNoteCleanMode(ctx);
        boolean animOn = Prefs.isMicroAnimEnabled(ctx) && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        String raw = Prefs.getNotesText(ctx);
        String[] lines = raw.split("\\r?\\n");
        String[] prompts = { ">_ ", " _ ", ">_ ", "   " };

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            int maxLines = dp[1] >= 170 ? 7 : 4;
            int maxChars = Math.max(14, Math.round((dp[0] - 58f) / 6.3f));

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_note);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgTuiDrawableRes);
            rv.setTextViewText(R.id.note_title, clean ? "[ TASKS // CLI ]" : "[ TASKS // LIST ]");
            rv.setTextColor(R.id.note_title, pal.hasAccent ? pal.accent : pal.inkSecondary);
            rv.setTextViewText(R.id.note_meta, "[ " + lines.length + " LN " + (animOn ? prompts[0].trim() : "") + " ]");
            rv.setTextColor(R.id.note_meta, pal.inkMuted);
            rv.setInt(R.id.note_divider, "setBackgroundColor", pal.border);

            rv.setTextViewText(R.id.note_body, buildNoteFrame(pal, lines, clean, maxLines, maxChars, -1));
            if (animOn) {
                for (int f = 0; f < NOTE_FRAMES.length; f++) {
                    rv.setTextViewText(NOTE_FRAMES[f], buildNoteFrame(pal, lines, clean, maxLines, maxChars, f));
                }
            }
            rv.setViewVisibility(R.id.tui_flipper, animOn ? android.view.View.VISIBLE : android.view.View.GONE);
            rv.setViewVisibility(R.id.note_body, animOn ? android.view.View.GONE : android.view.View.VISIBLE);

            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        android.content.Intent i = new android.content.Intent(ctx, NoteWidgetProvider.class);
        i.setAction(ACTION_NOTE_STYLE);
        rv.setOnClickPendingIntent(R.id.widget_root, android.app.PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 1, i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, android.content.Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NOTE_STYLE.equals(intent.getAction())) {
            Prefs.setNoteCleanMode(context, !Prefs.isNoteCleanMode(context));
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, NoteWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Used exclusively for in-app Studio preview cards. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        String raw = Prefs.getNotesText(ctx);
        String[] lines = raw.split("\\r?\\n");
        AsciiDraw.drawTuiFrame(sf, "TASKS // CLI", lines.length + " LN");

        float topY = 30f * s;
        int maxLines = dpH >= 170 ? 7 : 4;
        float availH = Math.max(40f * s, sf.h - topY - 12f * s);
        float step = availH / maxLines;

        Paint boxP = AsciiDraw.pooledMonoPaint(0, 8.4f * s, pal.inkMuted, true, Paint.Align.LEFT);
        Paint txtP = AsciiDraw.pooledMonoPaint(1, 8.8f * s, pal.inkPrimary, false, Paint.Align.LEFT);
        int maxChars = Math.max(14, (int) ((sf.w - padX * 2f - 28f * s) / (8.8f * s * 0.6f)));

        int count = Math.min(maxLines, lines.length);
        boolean firstOpenMarked = false;
        for (int i = 0; i < count; i++) {
            float y = topY + i * step + 4f * s;
            String rawLine = lines[i].trim();
            boolean isDone = rawLine.startsWith("[x]") || rawLine.startsWith("[X]") || rawLine.startsWith("x ");
            String taskText = rawLine;
            if (rawLine.startsWith("[x]") || rawLine.startsWith("[X]") || rawLine.startsWith("[ ]") || rawLine.startsWith("[>]")) {
                taskText = rawLine.substring(3).trim();
            } else if (rawLine.startsWith("x ") || rawLine.startsWith("X ")) {
                taskText = rawLine.substring(2).trim();
            }
            boolean highlightOpen = !isDone && !firstOpenMarked;
            if (highlightOpen) firstOpenMarked = true;

            boxP.setColor(isDone ? pal.inkMuted : (highlightOpen ? pal.accent : pal.inkSecondary));
            c.drawText(isDone ? "[x]" : (highlightOpen ? "[>]" : "[ ]"), padX, y, boxP);

            txtP.setColor(isDone ? pal.inkMuted : pal.inkPrimary);
            String txt = (i == count - 1) ? AsciiDraw.ellipsize(taskText, maxChars - 1) + "_" : AsciiDraw.ellipsize(taskText, maxChars);
            c.drawText(txt, padX + 24f * s, y, txtP);
        }
        return sf.bitmap;
    }
}
