package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Locale;

public class NoteWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 136; }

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

        String raw = Prefs.getNotesText(ctx);
        String[] lines = raw.split("\\r?\\n");
        AsciiDraw.drawHeader(sf, "NOTES // SCRATCH", lines.length + " LN  ✎");

        float topY = 44f * s;
        int maxLines = dpH >= 170 ? 7 : 4;
        float availH = Math.max(40f * s, sf.h - topY - 12f * s);
        float step = availH / maxLines;

        Paint numP = AsciiDraw.monoPaint(8.2f * s, pal.inkMuted, false);
        Paint txtP = AsciiDraw.monoPaint(9.2f * s, pal.inkPrimary, false);
        int maxChars = Math.max(14, (int) ((sf.w - padX * 2f - 28f * s) / (9.2f * s * 0.6f)));

        int count = Math.min(maxLines, lines.length);
        for (int i = 0; i < count; i++) {
            float y = topY + i * step + 4f * s;
            c.drawText(String.format(Locale.US, "%02d│", i + 1), padX, y, numP);
            String txt = lines[i].trim();
            if (i == count - 1) {
                txt = AsciiDraw.ellipsize(txt, maxChars - 1) + "_";
            } else {
                txt = AsciiDraw.ellipsize(txt, maxChars);
            }
            c.drawText(txt, padX + 24f * s, y, txtP);
        }

        return sf.bitmap;
    }
}
