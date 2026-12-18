package com.mono.asciiwidgets;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Interactive visual constructor for CustomWidgetProvider.
 * Lets users compose 1- or 2-column TUI widget layouts with real-time Bitmap preview.
 */
public class WidgetBuilderActivity extends Activity {

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private CustomWidgetSpec spec;
    private int selectedIdx = 0;
    private int previewSizeMode = 0; // 0=4x2, 1=2x2, 2=4x3
    private int previewGen = 0;
    private boolean syncingText = false;

    private ImageView ivPreview;
    private LinearLayout rowSizes;
    private LinearLayout rowPresets;
    private LinearLayout rowFrameOpts;
    private LinearLayout colBlocks;
    private LinearLayout rowAddTypes;
    private LinearLayout colInspector;
    private TextView tvBlocksHdr;
    private TextView tvInspHdr;
    private EditText etTitle;
    private EditText etTag;
    private TextView btnPin;
    private TextView btnSave;

    private int previewAnimTick = 0;
    private boolean tickerActive = false;

    private static final String[] PRESET_NAMES = { "SYS+CLK", "CYBER ANIM", "DEV HUD", "MINIMAL", "MKT+WX", "STARTER" };
    private static final int[] PREVIEW_W = { 320, 170, 320 };
    private static final int[] PREVIEW_H = { 150, 170, 210 };
    private static final String[] PREVIEW_LABELS = { "4x2", "2x2", "4x3" };

    private final Runnable animTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!tickerActive || isFinishing()) return;
            if (hasAnimatedBlocks()) {
                previewAnimTick = (previewAnimTick + 1) % 6;
                refreshPreviewFrame(previewAnimTick);
            }
            ui.postDelayed(this, 360L);
        }
    };

    private boolean hasAnimatedBlocks() {
        if (spec == null) return false;
        for (CustomWidgetSpec.Block b : spec.blocks) {
            if (CustomWidgetSpec.TYPE_CMATRIX.equals(b.type)
                    || CustomWidgetSpec.TYPE_CAVA.equals(b.type)
                    || CustomWidgetSpec.TYPE_WAVE.equals(b.type)
                    || CustomWidgetSpec.TYPE_STARS.equals(b.type)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_builder);

        spec = CustomWidgetSpec.load(this);
        if (spec.blocks.isEmpty()) selectedIdx = -1;

        ivPreview = findViewById(R.id.iv_bld_preview);
        rowSizes = findViewById(R.id.row_bld_sizes);
        rowPresets = findViewById(R.id.row_bld_presets);
        rowFrameOpts = findViewById(R.id.row_bld_frame_opts);
        colBlocks = findViewById(R.id.col_bld_blocks);
        rowAddTypes = findViewById(R.id.row_bld_add_types);
        colInspector = findViewById(R.id.col_bld_inspector);
        tvBlocksHdr = findViewById(R.id.tv_bld_blocks_hdr);
        tvInspHdr = findViewById(R.id.tv_bld_insp_hdr);
        etTitle = findViewById(R.id.et_bld_title);
        etTag = findViewById(R.id.et_bld_tag);
        btnPin = findViewById(R.id.btn_bld_pin);
        btnSave = findViewById(R.id.btn_bld_save);

        ThemePalette pal = ThemePalette.resolve(this);
        findViewById(R.id.builder_root).setBackgroundColor(0xFF09090B);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        btnPin.setBackgroundColor(onBg);
        btnPin.setTextColor(onFg);
        btnSave.setBackgroundColor(onBg);
        btnSave.setTextColor(onFg);

        findViewById(R.id.btn_bld_back).setOnClickListener(v -> finish());
        btnPin.setOnClickListener(v -> {
            saveAndBroadcast(false);
            pinCustomWidget();
        });
        btnSave.setOnClickListener(v -> {
            saveAndBroadcast(true);
            finish();
        });

        syncHeaderInputs();
        TextWatcher titleWatch = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingText) return;
                spec.title = etTitle.getText().toString();
                spec.rightTag = etTag.getText().toString();
                refreshPreview();
            }
        };
        etTitle.addTextChangedListener(titleWatch);
        etTag.addTextChangedListener(titleWatch);

        rebuildAll();
        refreshPreview();
    }

    @Override
    protected void onResume() {
        super.onResume();
        tickerActive = true;
        ui.removeCallbacks(animTickRunnable);
        ui.postDelayed(animTickRunnable, 360L);
    }

    @Override
    protected void onPause() {
        tickerActive = false;
        ui.removeCallbacks(animTickRunnable);
        super.onPause();
    }

    private void syncHeaderInputs() {
        syncingText = true;
        etTitle.setText(spec.title);
        etTag.setText(spec.rightTag);
        syncingText = false;
    }

    private void rebuildAll() {
        buildSizeStrip();
        buildPresetStrip();
        buildFrameOpts();
        buildBlockStack();
        buildAddStrip();
        buildInspector();
    }

    private void buildSizeStrip() {
        rowSizes.removeAllViews();
        for (int i = 0; i < PREVIEW_LABELS.length; i++) {
            final int idx = i;
            TextView tv = makeChip(PREVIEW_LABELS[i], i == previewSizeMode);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(24));
            lp.setMargins(dp(3), 0, 0, 0);
            tv.setLayoutParams(lp);
            tv.setPadding(dp(8), 0, dp(8), 0);
            tv.setTextSize(8.8f);
            tv.setOnClickListener(v -> {
                previewSizeMode = idx;
                buildSizeStrip();
                refreshPreview();
            });
            rowSizes.addView(tv);
        }
    }

    private void buildPresetStrip() {
        rowPresets.removeAllViews();
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            final int idx = i;
            TextView p = makeChip(PRESET_NAMES[i], false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            lp.setMargins(0, 0, dp(6), 0);
            p.setLayoutParams(lp);
            p.setPadding(dp(12), 0, dp(12), 0);
            p.setOnClickListener(v -> {
                spec = CustomWidgetSpec.preset(idx);
                selectedIdx = spec.blocks.isEmpty() ? -1 : 0;
                syncHeaderInputs();
                rebuildAll();
                refreshPreview();
            });
            rowPresets.addView(p);
        }
    }

    private void buildFrameOpts() {
        rowFrameOpts.removeAllViews();
        String[] bLabels = { "BOX:RND", "BOX:SHARP", "BOX:DASH", "BOX:OFF" };
        String[] cLabels = { "CLR:THM", "CLR:MONO", "CLR:ACC" };
        String[] tLabels = { "TAP:EDIT", "TAP:SYNC" };

        TextView btnFrame = makeFlexChip(spec.showFrame ? "HDR:ON" : "HDR:OFF", spec.showFrame);
        btnFrame.setOnClickListener(v -> {
            spec.showFrame = !spec.showFrame;
            buildFrameOpts();
            refreshPreview();
        });

        TextView btnBorder = makeFlexChip(bLabels[spec.borderStyle % 4], spec.borderStyle != CustomWidgetSpec.BORDER_NONE);
        btnBorder.setOnClickListener(v -> {
            spec.borderStyle = (spec.borderStyle + 1) % 4;
            buildFrameOpts();
            refreshPreview();
        });

        TextView btnColor = makeFlexChip(cLabels[spec.colorMode % 3], spec.colorMode != 0);
        btnColor.setOnClickListener(v -> {
            spec.colorMode = (spec.colorMode + 1) % 3;
            buildFrameOpts();
            refreshPreview();
        });

        TextView btnTap = makeFlexChip(tLabels[spec.tapAction % 2], false);
        btnTap.setOnClickListener(v -> {
            spec.tapAction = (spec.tapAction + 1) % 2;
            buildFrameOpts();
        });

        rowFrameOpts.addView(btnFrame);
        rowFrameOpts.addView(btnBorder);
        rowFrameOpts.addView(btnColor);
        rowFrameOpts.addView(btnTap);
    }

    private void buildBlockStack() {
        colBlocks.removeAllViews();
        tvBlocksHdr.setText("03 // BLOCKS STACK (" + spec.blocks.size() + "/" + CustomWidgetSpec.MAX_BLOCKS + " · TAP TO EDIT)");
        if (spec.blocks.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setTypeface(Typeface.MONOSPACE);
            empty.setTextSize(10f);
            empty.setTextColor(0xFF71717A);
            empty.setText("[ EMPTY · TAP ANY + BLOCK BELOW ]");
            empty.setPadding(dp(4), dp(8), dp(4), dp(8));
            colBlocks.addView(empty);
            return;
        }

        ThemePalette pal = ThemePalette.resolve(this);
        int acc = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int accFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;

        for (int i = 0; i < spec.blocks.size(); i++) {
            final int idx = i;
            CustomWidgetSpec.Block b = spec.blocks.get(i);
            boolean sel = (i == selectedIdx);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(sel ? 0xFF232329 : 0xFF16161A);
            row.setPadding(dp(10), dp(7), dp(6), dp(7));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(5);
            row.setLayoutParams(rlp);

            TextView badge = new TextView(this);
            badge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            badge.setTextSize(9.5f);
            badge.setGravity(Gravity.CENTER);
            badge.setText(String.valueOf(i + 1));
            badge.setBackgroundColor(sel ? acc : 0xFF27272A);
            badge.setTextColor(sel ? accFg : 0xFFD4D4D8);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(22), dp(22));
            blp.rightMargin = dp(8);
            badge.setLayoutParams(blp);
            row.addView(badge);

            TextView lbl = new TextView(this);
            lbl.setTypeface(Typeface.MONOSPACE, sel ? Typeface.BOLD : Typeface.NORMAL);
            lbl.setTextSize(10f);
            lbl.setTextColor(sel ? 0xFFFAFAFA : 0xFFA1A1AA);
            lbl.setText(b.summary());
            lbl.setSingleLine(true);
            lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(lbl);

            TextView btnUp = makeMiniAction("^");
            btnUp.setOnClickListener(v -> {
                if (idx > 0) {
                    CustomWidgetSpec.Block moved = spec.blocks.remove(idx);
                    spec.blocks.add(idx - 1, moved);
                    selectedIdx = idx - 1;
                    buildBlockStack();
                    buildInspector();
                    refreshPreview();
                }
            });
            TextView btnDn = makeMiniAction("v");
            btnDn.setOnClickListener(v -> {
                if (idx < spec.blocks.size() - 1) {
                    CustomWidgetSpec.Block moved = spec.blocks.remove(idx);
                    spec.blocks.add(idx + 1, moved);
                    selectedIdx = idx + 1;
                    buildBlockStack();
                    buildInspector();
                    refreshPreview();
                }
            });
            TextView btnDel = makeMiniAction("x");
            btnDel.setOnClickListener(v -> {
                spec.blocks.remove(idx);
                if (spec.blocks.isEmpty()) selectedIdx = -1;
                else if (selectedIdx >= spec.blocks.size()) selectedIdx = spec.blocks.size() - 1;
                buildBlockStack();
                buildInspector();
                refreshPreview();
            });

            row.addView(btnUp);
            row.addView(btnDn);
            row.addView(btnDel);
            row.setOnClickListener(v -> {
                selectedIdx = idx;
                buildBlockStack();
                buildInspector();
            });
            colBlocks.addView(row);
        }
    }

    private void buildAddStrip() {
        rowAddTypes.removeAllViews();
        for (final String type : CustomWidgetSpec.ALL_TYPES) {
            TextView btn = makeChip("+" + type, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            lp.setMargins(0, 0, dp(6), 0);
            btn.setLayoutParams(lp);
            btn.setPadding(dp(10), 0, dp(10), 0);
            btn.setOnClickListener(v -> {
                if (spec.blocks.size() >= CustomWidgetSpec.MAX_BLOCKS) {
                    Toast.makeText(this, "Max " + CustomWidgetSpec.MAX_BLOCKS + " blocks", Toast.LENGTH_SHORT).show();
                    return;
                }
                spec.blocks.add(CustomWidgetSpec.makeDefaultBlock(type));
                selectedIdx = spec.blocks.size() - 1;
                buildBlockStack();
                buildInspector();
                refreshPreview();
            });
            rowAddTypes.addView(btn);
        }
    }

    private void buildInspector() {
        colInspector.removeAllViews();
        if (selectedIdx < 0 || selectedIdx >= spec.blocks.size()) {
            tvInspHdr.setText("04 // BLOCK INSPECTOR");
            TextView hint = new TextView(this);
            hint.setTypeface(Typeface.MONOSPACE);
            hint.setTextSize(10f);
            hint.setTextColor(0xFF71717A);
            hint.setText("Select or add a block above to customize it.");
            colInspector.addView(hint);
            return;
        }

        final CustomWidgetSpec.Block b = spec.blocks.get(selectedIdx);
        tvInspHdr.setText("04 // INSPECTOR · #" + (selectedIdx + 1) + " " + b.type);

        // Row 1: Width + Align
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        TextView wFull = makeFlexChip("WIDTH: FULL", b.width == CustomWidgetSpec.WIDTH_FULL);
        TextView wHalf = makeFlexChip("WIDTH: 1/2", b.width == CustomWidgetSpec.WIDTH_HALF);
        wFull.setOnClickListener(v -> { b.width = CustomWidgetSpec.WIDTH_FULL; onBlockEdited(); });
        wHalf.setOnClickListener(v -> { b.width = CustomWidgetSpec.WIDTH_HALF; onBlockEdited(); });
        r1.addView(wFull);
        r1.addView(wHalf);

        String[] aLabels = { "ALIGN:L", "ALIGN:C", "ALIGN:R" };
        for (int a = 0; a < 3; a++) {
            final int av = a;
            TextView ab = makeFlexChip(aLabels[a], b.align == av);
            ab.setOnClickListener(v -> { b.align = av; onBlockEdited(); });
            r1.addView(ab);
        }
        colInspector.addView(r1);

        // Row 2: Size + Tint
        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = dp(6);
        r2.setLayoutParams(r2lp);

        String[] sLabels = { "SZ:S", "SZ:M", "SZ:L" };
        for (int s = 0; s < 3; s++) {
            final int sv = s;
            TextView sb = makeFlexChip(sLabels[s], b.size == sv);
            sb.setOnClickListener(v -> { b.size = sv; onBlockEdited(); });
            r2.addView(sb);
        }

        String[] tLabels = { "PRI", "ACC", "SEC", "MUT" };
        for (int t = 0; t < 4; t++) {
            final int tv = t;
            TextView tb = makeFlexChip(tLabels[t], b.tint == tv);
            tb.setOnClickListener(v -> { b.tint = tv; onBlockEdited(); });
            r2.addView(tb);
        }
        colInspector.addView(r2);

        // Type-specific parameters
        if (CustomWidgetSpec.TYPE_TEXT.equals(b.type) || CustomWidgetSpec.TYPE_DIVIDER.equals(b.type)) {
            EditText et = new EditText(this);
            et.setTypeface(Typeface.MONOSPACE);
            et.setBackgroundColor(0xFF1A1A1E);
            et.setTextColor(0xFFFAFAFA);
            et.setHintTextColor(0xFF71717A);
            et.setTextSize(12f);
            et.setPadding(dp(10), dp(8), dp(10), dp(8));
            et.setHint(CustomWidgetSpec.TYPE_DIVIDER.equals(b.type) ? "Optional divider label..." : "Enter text (supports \\n lines)...");
            et.setText(b.paramA);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = dp(8);
            et.setLayoutParams(elp);
            et.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    b.paramA = s.toString();
                    buildBlockStack();
                    refreshPreview();
                }
            });
            colInspector.addView(et);
        } else if (CustomWidgetSpec.TYPE_BAR.equals(b.type)) {
            LinearLayout mRow = new LinearLayout(this);
            mRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = dp(8);
            mRow.setLayoutParams(mlp);
            for (final String metric : CustomWidgetSpec.BAR_METRICS) {
                TextView mb = makeFlexChip(metric, metric.equalsIgnoreCase(b.paramA));
                mb.setOnClickListener(v -> { b.paramA = metric; onBlockEdited(); });
                mRow.addView(mb);
            }
            colInspector.addView(mRow);

            LinearLayout stRow = new LinearLayout(this);
            stRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(6);
            stRow.setLayoutParams(slp);
            for (int st = 0; st < CustomWidgetSpec.BAR_STYLES.length; st++) {
                final int stVal = st;
                TextView sb = makeFlexChip("BAR:" + CustomWidgetSpec.BAR_STYLES[st], (b.paramB % 3) == stVal);
                sb.setOnClickListener(v -> { b.paramB = stVal; onBlockEdited(); });
                stRow.addView(sb);
            }
            colInspector.addView(stRow);
        } else if (CustomWidgetSpec.TYPE_SPARK.equals(b.type)) {
            LinearLayout sRow = new LinearLayout(this);
            sRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(8);
            sRow.setLayoutParams(slp);
            for (int i = 0; i < CustomWidgetSpec.SPARK_SRCS.length; i++) {
                final int srcVal = i;
                TextView sb = makeFlexChip("SRC:" + CustomWidgetSpec.SPARK_SRCS[i], (b.paramB % 3) == srcVal);
                sb.setOnClickListener(v -> { b.paramB = srcVal; onBlockEdited(); });
                sRow.addView(sb);
            }
            colInspector.addView(sRow);
        } else if (CustomWidgetSpec.TYPE_CLOCK.equals(b.type)) {
            LinearLayout cRow = new LinearLayout(this);
            cRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(8);
            cRow.setLayoutParams(clp);
            boolean monoTxt = (b.paramB & 1) != 0;
            boolean showDate = (b.paramB & 2) != 0;
            TextView bBlk = makeFlexChip("STYLE: BLOCK 5x3", !monoTxt);
            TextView bMon = makeFlexChip("STYLE: MONO TXT", monoTxt);
            TextView bDat = makeFlexChip(showDate ? "DATE: ON" : "DATE: OFF", showDate);
            bBlk.setOnClickListener(v -> { b.paramB = (b.paramB & ~1); onBlockEdited(); });
            bMon.setOnClickListener(v -> { b.paramB = (b.paramB | 1); onBlockEdited(); });
            bDat.setOnClickListener(v -> { b.paramB = (b.paramB ^ 2); onBlockEdited(); });
            cRow.addView(bBlk);
            cRow.addView(bMon);
            cRow.addView(bDat);
            colInspector.addView(cRow);
        } else if (CustomWidgetSpec.TYPE_CRYPTO.equals(b.type)) {
            LinearLayout fxRow = new LinearLayout(this);
            fxRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = dp(8);
            fxRow.setLayoutParams(flp);
            String[] slots = Prefs.getCryptoSlots(this);
            for (int i = 0; i < 4; i++) {
                final int si = i;
                String lbl = "#" + (i + 1) + " " + slots[i];
                TextView cb = makeFlexChip(lbl, (b.paramB % 4) == si);
                cb.setOnClickListener(v -> { b.paramB = si; onBlockEdited(); });
                fxRow.addView(cb);
            }
            colInspector.addView(fxRow);
        } else if (CustomWidgetSpec.TYPE_DOTS.equals(b.type)) {
            LinearLayout dRow = new LinearLayout(this);
            dRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(8);
            dRow.setLayoutParams(dlp);
            boolean day = "DAY".equalsIgnoreCase(b.paramA);
            TextView bYr = makeFlexChip("PROGRESS: YEAR", !day);
            TextView bDy = makeFlexChip("PROGRESS: DAY", day);
            bYr.setOnClickListener(v -> { b.paramA = "YEAR"; onBlockEdited(); });
            bDy.setOnClickListener(v -> { b.paramA = "DAY"; onBlockEdited(); });
            dRow.addView(bYr);
            dRow.addView(bDy);
            colInspector.addView(dRow);
        } else if (CustomWidgetSpec.TYPE_CMATRIX.equals(b.type)
                || CustomWidgetSpec.TYPE_CAVA.equals(b.type)
                || CustomWidgetSpec.TYPE_WAVE.equals(b.type)
                || CustomWidgetSpec.TYPE_STARS.equals(b.type)) {
            String[] opts = CustomWidgetSpec.TYPE_CMATRIX.equals(b.type) ? CustomWidgetSpec.CMATRIX_MODES
                    : (CustomWidgetSpec.TYPE_CAVA.equals(b.type) ? CustomWidgetSpec.CAVA_STYLES
                    : (CustomWidgetSpec.TYPE_WAVE.equals(b.type) ? CustomWidgetSpec.WAVE_MODES
                    : CustomWidgetSpec.STARS_MODES));
            LinearLayout aRow = new LinearLayout(this);
            aRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.topMargin = dp(8);
            aRow.setLayoutParams(alp);
            for (int i = 0; i < opts.length; i++) {
                final int vIdx = i;
                TextView ab = makeFlexChip("ANIM:" + opts[i], (Math.abs(b.paramB) % opts.length) == vIdx);
                ab.setOnClickListener(v -> { b.paramB = vIdx; onBlockEdited(); });
                aRow.addView(ab);
            }
            colInspector.addView(aRow);
        }

        // Duplicate / Remove row
        LinearLayout rFoot = new LinearLayout(this);
        rFoot.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = dp(8);
        rFoot.setLayoutParams(flp);
        TextView btnDup = makeFlexChip("+ DUPLICATE", false);
        TextView btnRem = makeFlexChip("REMOVE BLOCK", false);
        btnDup.setOnClickListener(v -> {
            if (spec.blocks.size() < CustomWidgetSpec.MAX_BLOCKS) {
                spec.blocks.add(selectedIdx + 1, b.copy());
                selectedIdx++;
                onBlockEdited();
            } else {
                Toast.makeText(this, "Max " + CustomWidgetSpec.MAX_BLOCKS + " blocks", Toast.LENGTH_SHORT).show();
            }
        });
        btnRem.setOnClickListener(v -> {
            spec.blocks.remove(selectedIdx);
            if (spec.blocks.isEmpty()) selectedIdx = -1;
            else if (selectedIdx >= spec.blocks.size()) selectedIdx = spec.blocks.size() - 1;
            onBlockEdited();
        });
        rFoot.addView(btnDup);
        rFoot.addView(btnRem);
        colInspector.addView(rFoot);
    }

    private void onBlockEdited() {
        buildBlockStack();
        buildInspector();
        refreshPreview();
    }

    private void refreshPreview() {
        refreshPreviewFrame(hasAnimatedBlocks() ? previewAnimTick : -1);
    }

    private void refreshPreviewFrame(int frameIdx) {
        final int gen = ++previewGen;
        final CustomWidgetSpec snapshot = spec.copy();
        final int w = PREVIEW_W[previewSizeMode];
        final int h = PREVIEW_H[previewSizeMode];
        exec.execute(() -> {
            Bitmap b = CustomWidgetProvider.renderSpec(this, snapshot, w, h, frameIdx);
            AsciiDraw.applyScanlines(this, b);
            ui.post(() -> {
                if (gen == previewGen && !isFinishing()) {
                    ivPreview.setImageBitmap(b);
                }
            });
        });
    }

    private void saveAndBroadcast(boolean showToast) {
        spec.save(this);
        WidgetUpdater.refreshAll(this, false);
        if (showToast) {
            Toast.makeText(this, "Custom widget saved & applied", Toast.LENGTH_SHORT).show();
        }
    }

    private void pinCustomWidget() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
                boolean sent = mgr.requestPinAppWidget(new ComponentName(this, CustomWidgetProvider.class), null, null);
                if (!sent) {
                    Toast.makeText(this, "Hold Home Screen -> Widgets -> MONO//ASCII", Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "Hold Home Screen -> Widgets -> MONO//ASCII", Toast.LENGTH_LONG).show();
            }
        } catch (Throwable ignored) {}
    }

    private TextView makeChip(String text, boolean active) {
        ThemePalette pal = ThemePalette.resolve(this);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(9.2f);
        tv.setText(text);
        tv.setBackgroundColor(active ? onBg : 0xFF1A1A1E);
        tv.setTextColor(active ? onFg : 0xFFD4D4D8);
        return tv;
    }

    private TextView makeFlexChip(String text, boolean active) {
        TextView tv = makeChip(text, active);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        tv.setLayoutParams(lp);
        tv.setTextSize(8.6f);
        tv.setSingleLine(true);
        return tv;
    }

    private TextView makeMiniAction(String label) {
        TextView tv = new TextView(this);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(10f);
        tv.setGravity(Gravity.CENTER);
        tv.setText(label);
        tv.setBackgroundColor(0xFF27272A);
        tv.setTextColor(0xFFE4E4E7);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(24), dp(24));
        lp.leftMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
