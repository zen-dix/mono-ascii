package com.mono.asciiwidgets;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/**
 * JSON-backed specification for user-constructed TUI widgets built in WidgetBuilderActivity.
 */
public final class CustomWidgetSpec {

    public static final int MAX_BLOCKS = 8;

    public static final String TYPE_CLOCK   = "CLOCK";
    public static final String TYPE_TEXT    = "TEXT";
    public static final String TYPE_BAR     = "BAR";
    public static final String TYPE_SPARK   = "SPARK";
    public static final String TYPE_CMATRIX = "CMATRIX";
    public static final String TYPE_CAVA    = "CAVA";
    public static final String TYPE_WAVE    = "WAVE";
    public static final String TYPE_STARS   = "STARS";
    public static final String TYPE_WEATHER = "WEATHER";
    public static final String TYPE_GITHUB  = "GITHUB";
    public static final String TYPE_CRYPTO  = "CRYPTO";
    public static final String TYPE_DIVIDER = "DIVIDER";
    public static final String TYPE_DOTS    = "DOTS";

    public static final String[] ALL_TYPES = {
        TYPE_CLOCK, TYPE_TEXT, TYPE_BAR, TYPE_CMATRIX, TYPE_CAVA, TYPE_WAVE, TYPE_STARS,
        TYPE_SPARK, TYPE_WEATHER, TYPE_GITHUB, TYPE_CRYPTO, TYPE_DIVIDER, TYPE_DOTS
    };

    public static final int WIDTH_FULL = 0;
    public static final int WIDTH_HALF = 1;

    public static final int ALIGN_LEFT   = 0;
    public static final int ALIGN_CENTER = 1;
    public static final int ALIGN_RIGHT  = 2;

    public static final int SIZE_S = 0;
    public static final int SIZE_M = 1;
    public static final int SIZE_L = 2;

    public static final int TINT_PRIMARY   = 0;
    public static final int TINT_ACCENT    = 1;
    public static final int TINT_SECONDARY = 2;
    public static final int TINT_MUTED     = 3;

    public static final int BORDER_ROUNDED = 0;
    public static final int BORDER_SHARP   = 1;
    public static final int BORDER_DASHED  = 2;
    public static final int BORDER_NONE    = 3;

    public static final int COLOR_THEME  = 0;
    public static final int COLOR_MONO   = 1;
    public static final int COLOR_ACCENT = 2;

    public static final int TAP_CONSTRUCTOR = 0;
    public static final int TAP_REFRESH     = 1;

    public static final String[] BAR_METRICS   = { "BAT", "RAM", "DISK", "CPU", "YEAR", "DAY" };
    public static final String[] BAR_STYLES    = { "SEG", "ASCII", "LINE" };
    public static final String[] SPARK_SRCS    = { "WX 12H", "CRYPTO", "CPU" };
    public static final String[] CMATRIX_MODES = { "ACCENT", "GREEN", "MONO" };
    public static final String[] CAVA_STYLES   = { "BARS", "BLOCKS", "MIRROR" };
    public static final String[] WAVE_MODES    = { "RIPPLE", "PERLIN", "SINE" };
    public static final String[] STARS_MODES   = { "TWINKLE", "WARP" };

    public String title = "CUSTOM // HUD";
    public String rightTag = "LIVE";
    public boolean showFrame = true;
    public int borderStyle = BORDER_ROUNDED;
    public int colorMode = COLOR_THEME;
    public int tapAction = TAP_CONSTRUCTOR;
    public final List<Block> blocks = new ArrayList<>();

    public static final class Block {
        public String type = TYPE_TEXT;
        public int width = WIDTH_FULL;
        public int align = ALIGN_LEFT;
        public int size = SIZE_M;
        public int tint = TINT_PRIMARY;
        public String paramA = "HELLO TERMINAL";
        public int paramB = 0;

        public Block() {}

        public Block(String type, int width, int align, int size, int tint, String paramA, int paramB) {
            this.type = type;
            this.width = width;
            this.align = align;
            this.size = size;
            this.tint = tint;
            this.paramA = paramA == null ? "" : paramA;
            this.paramB = paramB;
        }

        public Block copy() {
            return new Block(type, width, align, size, tint, paramA, paramB);
        }

        public String summary() {
            String wTag = (width == WIDTH_HALF) ? "1/2" : "FULL";
            String detail;
            if (TYPE_BAR.equals(type)) {
                detail = paramA + " (" + BAR_STYLES[Math.abs(paramB) % BAR_STYLES.length] + ")";
            } else if (TYPE_SPARK.equals(type)) {
                detail = SPARK_SRCS[Math.abs(paramB) % SPARK_SRCS.length];
            } else if (TYPE_CMATRIX.equals(type)) {
                detail = "ANIM · " + CMATRIX_MODES[Math.abs(paramB) % CMATRIX_MODES.length];
            } else if (TYPE_CAVA.equals(type)) {
                detail = "ANIM · " + CAVA_STYLES[Math.abs(paramB) % CAVA_STYLES.length];
            } else if (TYPE_WAVE.equals(type)) {
                detail = "ANIM · " + WAVE_MODES[Math.abs(paramB) % WAVE_MODES.length];
            } else if (TYPE_STARS.equals(type)) {
                detail = "ANIM · " + STARS_MODES[Math.abs(paramB) % STARS_MODES.length];
            } else if (TYPE_CLOCK.equals(type)) {
                detail = ((paramB & 1) == 0 ? "BLOCK" : "MONO") + ((paramB & 2) != 0 ? " +DATE" : "");
            } else if (TYPE_CRYPTO.equals(type)) {
                detail = "SLOT #" + ((Math.abs(paramB) % 4) + 1);
            } else if (TYPE_TEXT.equals(type) || TYPE_DIVIDER.equals(type)) {
                detail = paramA.isEmpty() ? "---" : AsciiDraw.ellipsize(paramA, 14);
            } else if (TYPE_DOTS.equals(type)) {
                detail = paramA.isEmpty() ? "DOTS" : paramA;
            } else {
                detail = "LIVE";
            }
            return type + " [" + wTag + "] · " + detail;
        }
    }

    public static Block makeDefaultBlock(String type) {
        if (TYPE_CLOCK.equals(type))   return new Block(TYPE_CLOCK, WIDTH_FULL, ALIGN_CENTER, SIZE_L, TINT_PRIMARY, "", 2);
        if (TYPE_BAR.equals(type))     return new Block(TYPE_BAR, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "BAT", 0);
        if (TYPE_CMATRIX.equals(type)) return new Block(TYPE_CMATRIX, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0);
        if (TYPE_CAVA.equals(type))    return new Block(TYPE_CAVA, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0);
        if (TYPE_WAVE.equals(type))    return new Block(TYPE_WAVE, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0);
        if (TYPE_STARS.equals(type))   return new Block(TYPE_STARS, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "", 0);
        if (TYPE_SPARK.equals(type))   return new Block(TYPE_SPARK, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0);
        if (TYPE_WEATHER.equals(type)) return new Block(TYPE_WEATHER, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "", 0);
        if (TYPE_GITHUB.equals(type))  return new Block(TYPE_GITHUB, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0);
        if (TYPE_CRYPTO.equals(type))  return new Block(TYPE_CRYPTO, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0);
        if (TYPE_DIVIDER.equals(type)) return new Block(TYPE_DIVIDER, WIDTH_FULL, ALIGN_CENTER, SIZE_S, TINT_MUTED, "STATUS", 0);
        if (TYPE_DOTS.equals(type))    return new Block(TYPE_DOTS, WIDTH_FULL, ALIGN_CENTER, SIZE_S, TINT_ACCENT, "YEAR", 0);
        return new Block(TYPE_TEXT, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "MONO//ASCII TERMINAL", 0);
    }

    public static CustomWidgetSpec preset(int idx) {
        CustomWidgetSpec s = new CustomWidgetSpec();
        switch (Math.abs(idx) % 6) {
            case 1: // CYBER ANIM HUD
                s.title = "CYBER // ANIM HUD";
                s.rightTag = "LIVE";
                s.borderStyle = BORDER_ROUNDED;
                s.blocks.add(new Block(TYPE_CLOCK, WIDTH_HALF, ALIGN_CENTER, SIZE_M, TINT_PRIMARY, "", 2));
                s.blocks.add(new Block(TYPE_CMATRIX, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_CAVA, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_HALF, ALIGN_LEFT, SIZE_S, TINT_ACCENT, "BAT", 0));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_HALF, ALIGN_LEFT, SIZE_S, TINT_PRIMARY, "RAM", 0));
                break;
            case 2: // DEV HUD
                s.title = "DEV // WORKSPACE";
                s.rightTag = "LIVE";
                s.borderStyle = BORDER_SHARP;
                s.blocks.add(new Block(TYPE_GITHUB, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_DIVIDER, WIDTH_FULL, ALIGN_CENTER, SIZE_S, TINT_MUTED, "TELEMETRY", 0));
                s.blocks.add(new Block(TYPE_WEATHER, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "", 0));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "BAT", 1));
                s.blocks.add(new Block(TYPE_TEXT, WIDTH_FULL, ALIGN_CENTER, SIZE_S, TINT_SECONDARY, "> git push && sleep", 0));
                break;
            case 3: // MINIMAL
                s.title = "MINIMAL // CLK";
                s.rightTag = "";
                s.showFrame = false;
                s.borderStyle = BORDER_NONE;
                s.blocks.add(new Block(TYPE_STARS, WIDTH_FULL, ALIGN_LEFT, SIZE_S, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_CLOCK, WIDTH_FULL, ALIGN_CENTER, SIZE_L, TINT_PRIMARY, "", 2));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_FULL, ALIGN_LEFT, SIZE_S, TINT_ACCENT, "BAT", 2));
                break;
            case 4: // MKT + WX
                s.title = "MARKET // WTTR";
                s.rightTag = "SYNC";
                s.borderStyle = BORDER_DASHED;
                s.blocks.add(new Block(TYPE_CRYPTO, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_WEATHER, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "", 0));
                s.blocks.add(new Block(TYPE_WAVE, WIDTH_FULL, ALIGN_LEFT, SIZE_L, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_FULL, ALIGN_LEFT, SIZE_S, TINT_SECONDARY, "YEAR", 1));
                break;
            case 5: // BLANK STARTER
                s.title = "MY // WIDGET";
                s.rightTag = "v2.7";
                s.borderStyle = BORDER_ROUNDED;
                s.blocks.add(new Block(TYPE_TEXT, WIDTH_FULL, ALIGN_CENTER, SIZE_L, TINT_ACCENT, "CUSTOM TUI", 0));
                break;
            default: // 0: SYS + CLK HUD
                s.title = "CUSTOM // HUD";
                s.rightTag = "TTY0";
                s.borderStyle = BORDER_ROUNDED;
                s.blocks.add(new Block(TYPE_CLOCK, WIDTH_HALF, ALIGN_CENTER, SIZE_L, TINT_PRIMARY, "", 2));
                s.blocks.add(new Block(TYPE_WEATHER, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "", 0));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_ACCENT, "BAT", 0));
                s.blocks.add(new Block(TYPE_BAR, WIDTH_HALF, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "RAM", 0));
                s.blocks.add(new Block(TYPE_CAVA, WIDTH_FULL, ALIGN_LEFT, SIZE_S, TINT_ACCENT, "", 0));
                break;
        }
        return s;
    }

    public static CustomWidgetSpec load(Context ctx) {
        String raw = Prefs.getCustomWidgetJson(ctx);
        if (raw != null && !raw.trim().isEmpty()) {
            try {
                CustomWidgetSpec parsed = fromJson(raw);
                if (parsed != null) return parsed;
            } catch (Throwable ignored) {}
        }
        return preset(0);
    }

    public void save(Context ctx) {
        Prefs.setCustomWidgetJson(ctx, toJson());
    }

    public CustomWidgetSpec copy() {
        CustomWidgetSpec c = new CustomWidgetSpec();
        c.title = title;
        c.rightTag = rightTag;
        c.showFrame = showFrame;
        c.borderStyle = borderStyle;
        c.colorMode = colorMode;
        c.tapAction = tapAction;
        for (Block b : blocks) c.blocks.add(b.copy());
        return c;
    }

    public String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("title", title);
            o.put("rightTag", rightTag);
            o.put("showFrame", showFrame);
            o.put("borderStyle", borderStyle);
            o.put("colorMode", colorMode);
            o.put("tapAction", tapAction);
            JSONArray arr = new JSONArray();
            for (Block b : blocks) {
                JSONObject bo = new JSONObject();
                bo.put("type", b.type);
                bo.put("width", b.width);
                bo.put("align", b.align);
                bo.put("size", b.size);
                bo.put("tint", b.tint);
                bo.put("paramA", b.paramA);
                bo.put("paramB", b.paramB);
                arr.put(bo);
            }
            o.put("blocks", arr);
            return o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static CustomWidgetSpec fromJson(String raw) {
        try {
            JSONObject o = new JSONObject(raw);
            CustomWidgetSpec s = new CustomWidgetSpec();
            s.title = o.optString("title", "CUSTOM // HUD");
            s.rightTag = o.optString("rightTag", "LIVE");
            s.showFrame = o.optBoolean("showFrame", true);
            s.borderStyle = Math.abs(o.optInt("borderStyle", BORDER_ROUNDED)) % 4;
            s.colorMode = Math.abs(o.optInt("colorMode", COLOR_THEME)) % 3;
            s.tapAction = Math.abs(o.optInt("tapAction", TAP_CONSTRUCTOR)) % 2;
            JSONArray arr = o.optJSONArray("blocks");
            if (arr != null) {
                for (int i = 0; i < Math.min(MAX_BLOCKS, arr.length()); i++) {
                    JSONObject bo = arr.optJSONObject(i);
                    if (bo == null) continue;
                    s.blocks.add(new Block(
                            bo.optString("type", TYPE_TEXT),
                            bo.optInt("width", WIDTH_FULL) == WIDTH_HALF ? WIDTH_HALF : WIDTH_FULL,
                            Math.abs(bo.optInt("align", ALIGN_LEFT)) % 3,
                            Math.abs(bo.optInt("size", SIZE_M)) % 3,
                            Math.abs(bo.optInt("tint", TINT_PRIMARY)) % 4,
                            bo.optString("paramA", ""),
                            bo.optInt("paramB", 0)
                    ));
                }
            }
            return s;
        } catch (Throwable t) {
            return null;
        }
    }
}
