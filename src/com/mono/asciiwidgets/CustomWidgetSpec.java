package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Color;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * JSON-backed specification for user-constructed TUI widgets built in WidgetBuilderActivity.
 *
 * Schema v2 (backward compatible with v1):
 *  - top-level: title, rightTag, showFrame, borderStyle, colorMode, tapAction,
 *    frameColor (0 = auto), blocks[]
 *  - block: type, width, align, size, tint, paramA, paramB,
 *    color (0 = auto / tint based), pad (inner padding in dp, 0..16)
 *  - new block type: ART (multi-line ASCII art stored in paramA)
 *  - TEXT supports template variables: {time} {date} {bat} {ram} {cpu} {disk}
 *    {temp} {city} {gh} {btc}, literal braces via {{ and }}
 */
public final class CustomWidgetSpec {

    public static final int SPEC_VERSION = 2;
    public static final int MAX_BLOCKS = 8;
    public static final int MAX_ART_CHARS = 4096;
    public static final int MAX_TEXT_CHARS = 400;
    public static final int MAX_TITLE_CHARS = 48;
    public static final int MAX_TAG_CHARS = 16;
    public static final int MAX_PAD = 16;

    public static final String TYPE_CLOCK   = "CLOCK";
    public static final String TYPE_TEXT    = "TEXT";
    public static final String TYPE_ART     = "ART";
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
        TYPE_CLOCK, TYPE_TEXT, TYPE_ART, TYPE_CMATRIX, TYPE_CAVA, TYPE_WAVE, TYPE_STARS,
        TYPE_SPARK, TYPE_WEATHER, TYPE_GITHUB, TYPE_CRYPTO, TYPE_DIVIDER, TYPE_DOTS, TYPE_BAR
    };

    public static final String DEFAULT_ART = " /\\_/\\\n( o.o )\n > ^ <";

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

    public static final String[] TEMPLATE_TOKENS = {
        "{time}", "{date}", "{bat}", "{ram}", "{cpu}", "{disk}", "{temp}", "{city}", "{gh}", "{btc}"
    };

    public String title = "CUSTOM // HUD";
    public String rightTag = "LIVE";
    public boolean showFrame = true;
    public int borderStyle = BORDER_ROUNDED;
    public int colorMode = COLOR_THEME;
    public int tapAction = TAP_CONSTRUCTOR;
    public int frameColor = 0; // 0 = theme border/accent, otherwise ARGB
    public final List<Block> blocks = new ArrayList<>();

    public static final class Block {
        public String type = TYPE_TEXT;
        public int width = WIDTH_FULL;
        public int align = ALIGN_LEFT;
        public int size = SIZE_M;
        public int tint = TINT_PRIMARY;
        public String paramA = "HELLO TERMINAL";
        public int paramB = 0;
        public int color = 0; // 0 = resolve via tint/theme, otherwise custom ARGB
        public int pad = 0;   // inner padding in dp (0..MAX_PAD)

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
            Block c = new Block(type, width, align, size, tint, paramA, paramB);
            c.color = color;
            c.pad = pad;
            return c;
        }

        public boolean hasCustomColor() {
            return color != 0;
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
            } else if (TYPE_ART.equals(type)) {
                String[] lines = paramA == null ? new String[0] : paramA.split("\n", -1);
                int cols = 0;
                String first = "";
                for (String ln : lines) {
                    cols = Math.max(cols, ln.length());
                }
                for (String ln : lines) {
                    if (!ln.trim().isEmpty()) { first = ln.trim(); break; }
                }
                detail = lines.length + "×" + cols + (first.isEmpty() ? "" : " · " + AsciiDraw.ellipsize(first, 12));
            } else if (TYPE_TEXT.equals(type) || TYPE_DIVIDER.equals(type)) {
                detail = paramA.isEmpty() ? "---" : AsciiDraw.ellipsize(paramA.replace("\n", "⏎"), 14);
            } else if (TYPE_DOTS.equals(type)) {
                detail = paramA.isEmpty() ? "DOTS" : paramA;
            } else {
                detail = "LIVE";
            }
            return type + " [" + wTag + "] · " + detail;
        }
    }

    public static boolean isKnownType(String type) {
        if (type == null) return false;
        for (String t : ALL_TYPES) {
            if (t.equals(type)) return true;
        }
        return false;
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
        if (TYPE_ART.equals(type))     return new Block(TYPE_ART, WIDTH_FULL, ALIGN_CENTER, SIZE_M, TINT_ACCENT, DEFAULT_ART, 0);
        return new Block(TYPE_TEXT, WIDTH_FULL, ALIGN_LEFT, SIZE_M, TINT_PRIMARY, "MONO//ASCII TERMINAL", 0);
    }

    public static final int PRESET_COUNT = 7;

    public static CustomWidgetSpec preset(int idx) {
        CustomWidgetSpec s = new CustomWidgetSpec();
        switch (Math.abs(idx) % PRESET_COUNT) {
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
                s.rightTag = "v3";
                s.borderStyle = BORDER_ROUNDED;
                s.blocks.add(new Block(TYPE_TEXT, WIDTH_FULL, ALIGN_CENTER, SIZE_L, TINT_ACCENT, "CUSTOM TUI", 0));
                break;
            case 6: // ASCII ART
                s.title = "ASCII // ART";
                s.rightTag = "DEEP";
                s.borderStyle = BORDER_DASHED;
                s.blocks.add(new Block(TYPE_ART, WIDTH_FULL, ALIGN_CENTER, SIZE_M, TINT_ACCENT,
                        "  .----------------.\n /  MONO // ASCII   \\\n|   DEEP EDITOR v3   |\n \\  [][][][][][][]  /\n  '----------------'", 0));
                s.blocks.add(new Block(TYPE_TEXT, WIDTH_FULL, ALIGN_CENTER, SIZE_S, TINT_SECONDARY,
                        "{date} {time} · BAT {bat}", 0));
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
        c.frameColor = frameColor;
        for (Block b : blocks) c.blocks.add(b.copy());
        return c;
    }

    public String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", SPEC_VERSION);
            o.put("title", title == null ? "" : title);
            o.put("rightTag", rightTag == null ? "" : rightTag);
            o.put("showFrame", showFrame);
            o.put("borderStyle", borderStyle);
            o.put("colorMode", colorMode);
            o.put("tapAction", tapAction);
            o.put("frameColor", frameColor);
            JSONArray arr = new JSONArray();
            for (Block b : blocks) {
                JSONObject bo = new JSONObject();
                bo.put("type", b.type);
                bo.put("width", b.width);
                bo.put("align", b.align);
                bo.put("size", b.size);
                bo.put("tint", b.tint);
                bo.put("paramA", b.paramA == null ? "" : b.paramA);
                bo.put("paramB", b.paramB);
                bo.put("color", b.color);
                bo.put("pad", b.pad);
                arr.put(bo);
            }
            o.put("blocks", arr);
            return o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public String toPrettyJson() {
        try {
            return new JSONObject(toJson()).toString(2);
        } catch (Throwable t) {
            return toJson();
        }
    }

    /** Lenient parser used for loading stored specs and v1 compatibility. Returns null on failure. */
    public static CustomWidgetSpec fromJson(String raw) {
        try {
            return parse(raw, false);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Strict parser for the JSON editor.
     * @throws IllegalArgumentException with a human readable message when the spec is invalid.
     */
    public static CustomWidgetSpec parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("JSON is empty");
        }
        try {
            return parse(raw, true);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Throwable t) {
            String msg = t.getMessage();
            throw new IllegalArgumentException("Invalid JSON: " + (msg == null ? t.getClass().getSimpleName() : msg));
        }
    }

    private static int optColor(JSONObject bo, String key, String where) {
        if (!bo.has(key) || bo.isNull(key)) return 0;
        Object v = bo.opt(key);
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        if (v instanceof String) {
            String s = ((String) v).trim().toUpperCase(Locale.US);
            if (s.isEmpty() || "AUTO".equals(s) || "THEME".equals(s) || "NONE".equals(s) || "0".equals(s)) return 0;
            if (!s.startsWith("#")) s = "#" + s;
            if (s.length() != 7 && s.length() != 9) {
                throw new IllegalArgumentException(where + ": invalid color \"" + v + "\" (use #RRGGBB or #AARRGGBB)");
            }
            try {
                int c = Color.parseColor(s);
                // Normalize #RRGGBB to opaque ARGB so it never renders as fully transparent.
                return s.length() == 7 ? (0xFF000000 | c) : c;
            } catch (Throwable t) {
                throw new IllegalArgumentException(where + ": invalid color \"" + v + "\" (use #RRGGBB or #AARRGGBB)");
            }
        }
        throw new IllegalArgumentException(where + ": color must be a number or \"#RRGGBB\" string");
    }

    private static CustomWidgetSpec parse(String raw, boolean strict) throws Exception {
        JSONObject o = new JSONObject(raw);
        CustomWidgetSpec s = new CustomWidgetSpec();

        String title = o.optString("title", "CUSTOM // HUD");
        if (strict && title.length() > MAX_TITLE_CHARS) {
            throw new IllegalArgumentException("title is too long (max " + MAX_TITLE_CHARS + " chars)");
        }
        s.title = title.length() > MAX_TITLE_CHARS ? title.substring(0, MAX_TITLE_CHARS) : title;

        String tag = o.optString("rightTag", "LIVE");
        if (strict && tag.length() > MAX_TAG_CHARS) {
            throw new IllegalArgumentException("rightTag is too long (max " + MAX_TAG_CHARS + " chars)");
        }
        s.rightTag = tag.length() > MAX_TAG_CHARS ? tag.substring(0, MAX_TAG_CHARS) : tag;

        s.showFrame = o.optBoolean("showFrame", true);

        int bs = o.optInt("borderStyle", BORDER_ROUNDED);
        if (strict && (bs < 0 || bs > 3)) throw new IllegalArgumentException("borderStyle must be 0..3");
        s.borderStyle = Math.abs(bs) % 4;

        int cm = o.optInt("colorMode", COLOR_THEME);
        if (strict && (cm < 0 || cm > 2)) throw new IllegalArgumentException("colorMode must be 0..2");
        s.colorMode = Math.abs(cm) % 3;

        int ta = o.optInt("tapAction", TAP_CONSTRUCTOR);
        if (strict && (ta < 0 || ta > 1)) throw new IllegalArgumentException("tapAction must be 0 or 1");
        s.tapAction = Math.abs(ta) % 2;

        s.frameColor = optColor(o, "frameColor", "frameColor");

        JSONArray arr = o.optJSONArray("blocks");
        if (strict && o.has("blocks") && !o.isNull("blocks") && arr == null) {
            throw new IllegalArgumentException("\"blocks\" must be an array");
        }
        if (arr != null) {
            if (strict && arr.length() > MAX_BLOCKS) {
                throw new IllegalArgumentException("too many blocks (" + arr.length() + ", max " + MAX_BLOCKS + ")");
            }
            for (int i = 0; i < Math.min(MAX_BLOCKS, arr.length()); i++) {
                int n = i + 1;
                Object item = arr.opt(i);
                if (!(item instanceof JSONObject)) {
                    if (strict) throw new IllegalArgumentException("block #" + n + ": expected an object");
                    continue;
                }
                JSONObject bo = (JSONObject) item;
                String where = "block #" + n;

                String type = bo.optString("type", TYPE_TEXT);
                if (!isKnownType(type)) {
                    if (strict) throw new IllegalArgumentException(where + ": unknown type \"" + type + "\"");
                    type = TYPE_TEXT;
                }

                int width = bo.optInt("width", WIDTH_FULL);
                if (strict && width != WIDTH_FULL && width != WIDTH_HALF) {
                    throw new IllegalArgumentException(where + ": width must be 0 (FULL) or 1 (1/2)");
                }
                width = (width == WIDTH_HALF) ? WIDTH_HALF : WIDTH_FULL;

                int align = bo.optInt("align", ALIGN_LEFT);
                if (strict && (align < 0 || align > 2)) throw new IllegalArgumentException(where + ": align must be 0..2");
                align = Math.abs(align) % 3;

                int size = bo.optInt("size", SIZE_M);
                if (strict && (size < 0 || size > 2)) throw new IllegalArgumentException(where + ": size must be 0..2");
                size = Math.abs(size) % 3;

                int tint = bo.optInt("tint", TINT_PRIMARY);
                if (strict && (tint < 0 || tint > 3)) throw new IllegalArgumentException(where + ": tint must be 0..3");
                tint = Math.abs(tint) % 4;

                String paramA = bo.optString("paramA", "");
                int maxA = TYPE_ART.equals(type) ? MAX_ART_CHARS : MAX_TEXT_CHARS;
                if (strict && paramA.length() > maxA) {
                    throw new IllegalArgumentException(where + ": paramA is too long (max " + maxA + " chars)");
                }
                if (paramA.length() > maxA) paramA = paramA.substring(0, maxA);

                int paramB = bo.optInt("paramB", 0);

                int pad = bo.optInt("pad", 0);
                if (strict && (pad < 0 || pad > MAX_PAD)) {
                    throw new IllegalArgumentException(where + ": pad must be 0.." + MAX_PAD);
                }
                pad = Math.max(0, Math.min(MAX_PAD, pad));

                int color = optColor(bo, "color", where);

                Block b = new Block(type, width, align, size, tint, paramA, paramB);
                b.pad = pad;
                b.color = color;
                s.blocks.add(b);
            }
        }
        return s;
    }
}
