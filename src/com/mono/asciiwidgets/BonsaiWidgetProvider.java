package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

public class BonsaiWidgetProvider extends BaseAsciiWidgetProvider {

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7
    };

    private static final String[][] BONSAI_FRAMES = {
        {
            "     &&& &&  &    ",
            "  && &\\/&\\|& ()   ",
            "  &\\/(/&/&||/&    ",
            "   &() &\\/&|()    ",
            "     \\_\\/ /_/     ",
            "       || |       ",
            "      / ||        ",
            "   \\_________/    "
        },
        {
            "      &&& &&  &   ",
            "   && &\\/&\\|& ()  ",
            "   &\\/(/&/&||/& . ",
            "    &() &\\/&|()   ",
            "     \\_\\/ /_/     ",
            "       || |       ",
            "      / ||        ",
            "   \\_________/    "
        },
        {
            "      &&& &&  &   ",
            "   && &\\/&\\|& ()  ",
            "   &\\/(/&/&||/&   ",
            "  * &() &\\/&|() . ",
            "     \\_\\/ /_/     ",
            "       || |       ",
            "      / ||        ",
            "   \\_________/    "
        },
        {
            "     &&& &&  &    ",
            "  && &\\/&\\|& ()   ",
            "  &\\/(/&/&||/&    ",
            "   &() &\\/&|()    ",
            "  .  \\_\\/ /_/   * ",
            "       || |       ",
            "      / ||        ",
            "   \\_________/    "
        },
        {
            "    &&& &&  &     ",
            " && &\\/&\\|& ()    ",
            " &\\/(/&/&||/&     ",
            "  &() &\\/&|()     ",
            "     \\_\\/ /_/     ",
            "  *    || |     . ",
            "      / ||        ",
            "   \\_________/    "
        },
        {
            "     &&& &&  &    ",
            "  && &\\/&\\|& ()   ",
            "  &\\/(/&/&||/&    ",
            "   &() &\\/&|()    ",
            "     \\_\\/ /_/     ",
            "       || |       ",
            "   .  / ||    *   ",
            "   \\_________/    "
        },
        {
            "     &&& &&  &    ",
            "  && &\\/&\\|& () * ",
            "  &\\/(/&/&||/&    ",
            "   &() &\\/&|()    ",
            "     \\_\\/ /_/     ",
            "       || |       ",
            "      / ||        ",
            "   \\___.__*__/    "
        },
        {
            "     &&& &&  &    ",
            "  && &\\/&\\|& ()   ",
            "  &\\/(/&/&||/&  * ",
            "   &() &\\/&|()    ",
            "     \\_\\/ /_/     ",
            "       || |       ",
            "      / ||        ",
            "   \\_________/    "
        }
    };

    public static final String ACTION_BONSAI_COLOR = "com.mono.asciiwidgets.ACTION_BONSAI_COLOR";

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }
    @Override protected int getLayoutId() { return R.layout.widget_anim8; }

    private static CharSequence buildFrameText(int frameIdx, ThemePalette pal, boolean colored) {
        String[] lines = BONSAI_FRAMES[frameIdx % BONSAI_FRAMES.length];
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < lines.length; r++) {
            if (r > 0) sb.append('\n');
            int start = sb.length();
            sb.append(lines[r]);
            int col;
            if (colored) {
                col = (r <= 3) ? 0xFF4ADE80 : (r <= 6 ? 0xFFD97706 : 0xFF94A3B8);
                // Highlight sakura petals in pink when colored
                for (int k = 0; k < lines[r].length(); k++) {
                    char ch = lines[r].charAt(k);
                    if (ch == '*' || ch == '.') {
                        sb.setSpan(new ForegroundColorSpan(0xFFF472B6), start + k, start + k + 1,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
            } else {
                col = (r <= 3) ? pal.inkPrimary : (r <= 6 ? pal.inkSecondary : pal.inkMuted);
            }
            sb.setSpan(new ForegroundColorSpan(col), start, start + lines[r].length(), Spanned.SPAN_INCLUSIVE_EXCLUSIVE);
            if (colored) {
                for (int k = 0; k < lines[r].length(); k++) {
                    char ch = lines[r].charAt(k);
                    if (ch == '*' || ch == '.') {
                        sb.setSpan(new ForegroundColorSpan(0xFFF472B6), start + k, start + k + 1,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
            }
        }
        return sb;
    }

    /** Zero-bitmap TextView ViewFlipper — automatically paused when screen off or locked. */
    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean colored = Prefs.isBonsaiColor(ctx);
        CharSequence idleText = buildFrameText(0, pal, colored);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim8);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, View.GONE);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], buildFrameText(f, pal, colored));
        }

        Intent ref = new Intent(ctx, BonsaiWidgetProvider.class);
        ref.setAction(ACTION_BONSAI_COLOR);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1201, ref, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_BONSAI_COLOR.equals(intent.getAction())) {
            Prefs.setBonsaiColor(context, !Prefs.isBonsaiColor(context));
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, BonsaiWidgetProvider.class));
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
        drawBonsai(sf.canvas, sf.w, sf.h, sf.s, sf.pal, 0);
        return sf.bitmap;
    }

    private static void drawBonsai(Canvas c, float w, float h, float s, ThemePalette pal, int frameIdx) {
        String[] lines = BONSAI_FRAMES[frameIdx % BONSAI_FRAMES.length];
        int cols = lines[0].length();
        int rows = lines.length;
        float fontSize = Math.max(6.5f * s, Math.min((w - 20f * s) / (cols * 0.62f), (h - 20f * s) / (rows * 1.2f)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.2f;
        float startX = (w - cols * cellW) * 0.5f;
        float startY = (h - rows * lineH) * 0.5f + lineH * 0.72f;

        String[] singleRow = new String[1];
        for (int r = 0; r < rows; r++) {
            int col = (r <= 3) ? pal.inkPrimary : (r <= 6 ? pal.inkSecondary : pal.inkMuted);
            singleRow[0] = lines[r];
            AsciiDraw.drawAsciiBlock(c, singleRow, startX, startY + r * lineH,
                    fontSize, lineH, cellW, col, r <= 3);
        }
    }
}
