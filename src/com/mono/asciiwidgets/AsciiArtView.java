package com.mono.asciiwidgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * Simple monospace ASCII art grid editor view.
 * Touch / drag paints the currently selected brush character into a cols x rows grid.
 * No XML attributes are required: instantiate programmatically.
 */
public class AsciiArtView extends View {

    public interface Listener {
        /** Called once at the start of a touch stroke, before any cells are modified. */
        void onArtTouchStart();
        /** Called after each cell modification with the current art as text. */
        void onArtChanged(String art);
    }

    public static final int MIN_COLS = 4;
    public static final int MAX_COLS = 48;
    public static final int MIN_ROWS = 1;
    public static final int MAX_ROWS = 16;
    public static final int DEFAULT_COLS = 24;
    public static final int DEFAULT_ROWS = 6;

    private int cols = DEFAULT_COLS;
    private int rows = DEFAULT_ROWS;
    private char[][] grid = new char[rows][cols];
    private char brush = '#';
    private Listener listener;
    private int lastTouchedRow = -1;
    private int lastTouchedCol = -1;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint();
    private final Paint charPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public AsciiArtView(Context context) {
        super(context);
        init();
    }

    public AsciiArtView(Context context, android.util.AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setFocusable(true);
        setClickable(true);
        bgPaint.setColor(0xFF0C0C0F);
        gridPaint.setColor(0x1AFFFFFF);
        gridPaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 0.5f));
        charPaint.setColor(0xFFFAFAFA);
        charPaint.setTypeface(Typeface.MONOSPACE);
        charPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setColor(0xFF52525B);
        hintPaint.setTypeface(Typeface.MONOSPACE);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        clearGrid();
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public int getCols() { return cols; }
    public int getRows() { return rows; }

    public void setBrush(char c) {
        this.brush = c;
    }

    public char getBrush() {
        return brush;
    }

    private void clearGrid() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) grid[r][c] = ' ';
        }
    }

    /** Replaces the grid from a multi-line text, deriving cols/rows from the content. */
    public void setArt(String art) {
        String raw = art == null ? "" : art.replace("\r\n", "\n").replace('\r', '\n');
        if (raw.trim().isEmpty()) {
            clearGrid();
            lastTouchedRow = -1;
            lastTouchedCol = -1;
            invalidate();
            return;
        }
        String[] lines = raw.split("\n", -1);
        int contentRows = lines.length;
        while (contentRows > 1 && lines[contentRows - 1].isEmpty()) contentRows--;
        int newRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, contentRows));
        int newCols = MIN_COLS;
        for (int i = 0; i < contentRows; i++) newCols = Math.max(newCols, lines[i].length());
        newCols = Math.min(MAX_COLS, newCols);
        cols = newCols;
        rows = newRows;
        grid = new char[rows][cols];
        clearGrid();
        for (int r = 0; r < Math.min(contentRows, rows); r++) {
            String ln = lines[r];
            for (int c = 0; c < Math.min(ln.length(), cols); c++) {
                grid[r][c] = ln.charAt(c);
            }
        }
        lastTouchedRow = -1;
        lastTouchedCol = -1;
        invalidate();
    }

    /** Resizes the grid preserving existing content in the overlapping area. */
    public void setGridSize(int newCols, int newRows) {
        newCols = Math.max(MIN_COLS, Math.min(MAX_COLS, newCols));
        newRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, newRows));
        if (newCols == cols && newRows == rows) return;
        char[][] next = new char[newRows][newCols];
        for (int r = 0; r < newRows; r++) {
            for (int c = 0; c < newCols; c++) {
                next[r][c] = (r < rows && c < cols) ? grid[r][c] : ' ';
            }
        }
        cols = newCols;
        rows = newRows;
        grid = next;
        lastTouchedRow = -1;
        lastTouchedCol = -1;
        invalidate();
    }

    public void clear() {
        clearGrid();
        lastTouchedRow = -1;
        lastTouchedCol = -1;
        invalidate();
    }

    /** Returns the grid as trimmed lines joined by \n (trailing spaces and empty lines removed). */
    public String getArt() {
        int lastRow = rows - 1;
        while (lastRow > 0) {
            boolean blank = true;
            for (int c = 0; c < cols; c++) {
                if (grid[lastRow][c] != ' ') { blank = false; break; }
            }
            if (!blank) break;
            lastRow--;
        }
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r <= lastRow; r++) {
            int lastCol = cols - 1;
            while (lastCol >= 0 && grid[r][lastCol] == ' ') lastCol--;
            if (r > 0) sb.append('\n');
            for (int c = 0; c <= lastCol; c++) sb.append(grid[r][c]);
        }
        return sb.toString();
    }

    private float cellW() { return getWidth() > 0 ? getWidth() / (float) cols : 1f; }
    private float cellH() { return getHeight() > 0 ? getHeight() / (float) rows : 1f; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(bgPaint.getColor());
        float cw = cellW();
        float ch = cellH();

        // grid lines
        for (int c = 1; c < cols; c++) canvas.drawLine(c * cw, 0, c * cw, h, gridPaint);
        for (int r = 1; r < rows; r++) canvas.drawLine(0, r * ch, w, r * ch, gridPaint);

        float density = getResources().getDisplayMetrics().density;
        float textSize = Math.min(ch * 0.80f, cw / 0.64f);
        charPaint.setTextSize(Math.max(6f * density, textSize));
        float baselineOffset = charPaint.getTextSize() * 0.36f;

        for (int r = 0; r < rows; r++) {
            float baseY = r * ch + ch * 0.5f + baselineOffset;
            for (int c = 0; c < cols; c++) {
                char glyph = grid[r][c];
                if (glyph == ' ') continue;
                canvas.drawText(String.valueOf(glyph), c * cw + cw * 0.5f, baseY, charPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (listener != null) listener.onArtTouchStart();
            lastTouchedRow = -1;
            lastTouchedCol = -1;
            paintAt(event.getX(), event.getY());
            return true;
        } else if (action == MotionEvent.ACTION_MOVE) {
            paintAt(event.getX(), event.getY());
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void paintAt(float x, float y) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        int c = (int) Math.floor(x / cellW());
        int r = (int) Math.floor(y / cellH());
        if (c < 0 || c >= cols || r < 0 || r >= rows) return;
        if (r == lastTouchedRow && c == lastTouchedCol) return;
        lastTouchedRow = r;
        lastTouchedCol = c;
        grid[r][c] = brush;
        invalidate();
        if (listener != null) listener.onArtChanged(getArt());
    }
}
