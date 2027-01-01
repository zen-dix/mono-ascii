package com.mono.asciiwidgets;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/**
 * Interactive visual constructor + deep editor for CustomWidgetProvider.
 * Modes: VISUAL (block stack + inspector), ART (ASCII grid canvas + raw text),
 * JSON (strict schema v2 editor). Supports profiles P1..P4, undo/redo, autosave.
 */
public class WidgetBuilderActivity extends Activity {

    private static final int MODE_VISUAL = 0;
    private static final int MODE_ART = 1;
    private static final int MODE_JSON = 2;

    private static final int HISTORY_LIMIT = 40;
    private static final long TEXT_COALESCE_MS = 800L;
    private static final long AUTOSAVE_MS = 600L;
    private static final long PREVIEW_DEBOUNCE_MS = 120L;

    private static final String KEY_DRAFT_JSON = "draft_json";
    private static final String KEY_SELECTED_IDX = "selected_idx";
    private static final String KEY_PREVIEW_MODE = "preview_mode";
    private static final String KEY_MODE = "mode";
    private static final String KEY_PROFILE = "profile";
    private static final String KEY_ART_IDX = "art_idx";
    private static final String KEY_JSON_DIRTY = "json_dirty";
    private static final String KEY_JSON_TEXT = "json_text";
    private static final String KEY_UNDO = "undo_stack";
    private static final String KEY_REDO = "redo_stack";

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private CustomWidgetSpec spec;
    private int selectedIdx = 0;
    private int previewSizeMode = 0; // 0=4x2, 1=2x2, 2=4x3
    private int previewGen = 0;
    private boolean syncingText = false;
    private int mode = MODE_VISUAL;
    private int profile = 0;
    private int artSelectedIdx = -1;

    private boolean syncingJson = false;
    private boolean jsonDirty = false;
    private boolean syncingArt = false;
    private boolean autosavePending = false;

    private final ArrayDeque<String> undoStack = new ArrayDeque<>();
    private final ArrayDeque<String> redoStack = new ArrayDeque<>();
    private String lastEditKey = null;
    private long lastEditAt = 0L;

    private ImageView ivPreview;
    private LinearLayout rowSizes;
    private LinearLayout rowPresets;
    private LinearLayout rowFrameOpts;
    private LinearLayout rowFrameColor;
    private LinearLayout colBlocks;
    private LinearLayout rowAddTypes;
    private LinearLayout colInspector;
    private TextView tvBlocksHdr;
    private TextView tvInspHdr;
    private EditText etTitle;
    private EditText etTag;
    private TextView btnPin;
    private TextView btnSave;

    private TextView btnModeVisual;
    private TextView btnModeArt;
    private TextView btnModeJson;
    private TextView btnUndo;
    private TextView btnRedo;
    private LinearLayout rowProfiles;
    private LinearLayout colVisual;
    private LinearLayout colArt;
    private LinearLayout colJson;
    private LinearLayout rowArtBlocks;
    private LinearLayout rowArtGrid;
    private LinearLayout rowArtPalette;
    private TextView tvArtHint;
    private TextView tvArtBrush;
    private AsciiArtView artView;
    private EditText etArtRaw;
    private EditText etJson;
    private TextView tvJsonStatus;
    private TextView btnJsonApply;
    private TextView btnJsonFormat;
    private TextView btnJsonCopy;
    private TextView btnJsonPaste;

    private int previewAnimTick = 0;
    private boolean tickerActive = false;

    private static final String[] PRESET_NAMES = {
            "SYS+CLK", "CYBER ANIM", "DEV HUD", "MINIMAL", "MKT+WX", "STARTER", "ASCII ART"
    };
    private static final int[] PREVIEW_W = { 320, 170, 320 };
    private static final int[] PREVIEW_H = { 150, 170, 210 };
    private static final String[] PREVIEW_LABELS = { "4x2", "2x2", "4x3" };
    private static final String[] TEXT_QUICK_TOKENS = {
            "{time}", "{date}", "{bat}", "{ram}", "{temp}", "{city}"
    };
    private static final String ART_PALETTE_CHARS =
            " .:-=+*#%@_/\\|()[]<>{}^~'\",;$&░▒▓█▀▄·";
    private static final int[] PAD_VALUES = { 0, 2, 4, 8 };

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

    private final Runnable autosaveRunnable = new Runnable() {
        @Override
        public void run() {
            autosavePending = false;
            persistCurrent();
        }
    };

    private final Runnable previewDebounceRunnable = new Runnable() {
        @Override
        public void run() {
            refreshPreview();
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

        Prefs.ensureCustomProfiles(this);

        profile = savedInstanceState != null
                ? savedInstanceState.getInt(KEY_PROFILE, Prefs.getCustomActiveProfile(this))
                : Prefs.getCustomActiveProfile(this);
        profile = Math.max(0, Math.min(Prefs.CUSTOM_PROFILE_COUNT - 1, profile));

        spec = null;
        boolean restoredDraft = false;
        if (savedInstanceState != null) {
            String draft = savedInstanceState.getString(KEY_DRAFT_JSON);
            if (draft != null) {
                spec = CustomWidgetSpec.fromJson(draft);
                restoredDraft = spec != null;
            }
        }
        if (spec == null) {
            String raw = Prefs.getCustomProfileJson(this, profile);
            if (raw != null && !raw.trim().isEmpty()) {
                spec = CustomWidgetSpec.fromJson(raw);
            }
        }
        if (spec == null) spec = CustomWidgetSpec.preset(0);

        if (savedInstanceState != null) {
            selectedIdx = savedInstanceState.getInt(KEY_SELECTED_IDX, spec.blocks.isEmpty() ? -1 : 0);
            previewSizeMode = savedInstanceState.getInt(KEY_PREVIEW_MODE, 0);
            mode = savedInstanceState.getInt(KEY_MODE, MODE_VISUAL);
            artSelectedIdx = savedInstanceState.getInt(KEY_ART_IDX, -1);
        } else {
            selectedIdx = spec.blocks.isEmpty() ? -1 : 0;
            previewSizeMode = 0;
            mode = MODE_VISUAL;
            artSelectedIdx = -1;
        }
        if (mode < MODE_VISUAL || mode > MODE_JSON) mode = MODE_VISUAL;
        if (previewSizeMode < 0 || previewSizeMode >= PREVIEW_LABELS.length) previewSizeMode = 0;
        clampSelectionAfterSpecReplace();

        ivPreview = findViewById(R.id.iv_bld_preview);
        rowSizes = findViewById(R.id.row_bld_sizes);
        rowPresets = findViewById(R.id.row_bld_presets);
        rowFrameOpts = findViewById(R.id.row_bld_frame_opts);
        rowFrameColor = findViewById(R.id.row_bld_framecolor);
        colBlocks = findViewById(R.id.col_bld_blocks);
        rowAddTypes = findViewById(R.id.row_bld_add_types);
        colInspector = findViewById(R.id.col_bld_inspector);
        tvBlocksHdr = findViewById(R.id.tv_bld_blocks_hdr);
        tvInspHdr = findViewById(R.id.tv_bld_insp_hdr);
        etTitle = findViewById(R.id.et_bld_title);
        etTag = findViewById(R.id.et_bld_tag);
        btnPin = findViewById(R.id.btn_bld_pin);
        btnSave = findViewById(R.id.btn_bld_save);

        btnModeVisual = findViewById(R.id.btn_bld_mode_visual);
        btnModeArt = findViewById(R.id.btn_bld_mode_art);
        btnModeJson = findViewById(R.id.btn_bld_mode_json);
        btnUndo = findViewById(R.id.btn_bld_undo);
        btnRedo = findViewById(R.id.btn_bld_redo);
        rowProfiles = findViewById(R.id.row_bld_profiles);
        colVisual = findViewById(R.id.col_bld_visual);
        colArt = findViewById(R.id.col_bld_art);
        colJson = findViewById(R.id.col_bld_json);
        rowArtBlocks = findViewById(R.id.row_bld_art_blocks);
        rowArtGrid = findViewById(R.id.row_bld_art_grid);
        rowArtPalette = findViewById(R.id.row_bld_art_palette);
        tvArtHint = findViewById(R.id.tv_bld_art_hint);
        tvArtBrush = findViewById(R.id.tv_bld_art_brush);
        artView = findViewById(R.id.art_bld_canvas);
        etArtRaw = findViewById(R.id.et_bld_art_raw);
        etJson = findViewById(R.id.et_bld_json);
        tvJsonStatus = findViewById(R.id.tv_bld_json_status);
        btnJsonApply = findViewById(R.id.btn_bld_json_apply);
        btnJsonFormat = findViewById(R.id.btn_bld_json_format);
        btnJsonCopy = findViewById(R.id.btn_bld_json_copy);
        btnJsonPaste = findViewById(R.id.btn_bld_json_paste);

        ThemePalette pal = ThemePalette.resolve(this);
        findViewById(R.id.builder_root).setBackgroundColor(0xFF09090B);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        btnPin.setBackgroundColor(onBg);
        btnPin.setTextColor(onFg);
        btnSave.setBackgroundColor(onBg);
        btnSave.setTextColor(onFg);
        btnJsonApply.setBackgroundColor(onBg);
        btnJsonApply.setTextColor(onFg);

        if (savedInstanceState != null) {
            ArrayList<String> savedUndo = savedInstanceState.getStringArrayList(KEY_UNDO);
            if (savedUndo != null) undoStack.addAll(savedUndo);
            ArrayList<String> savedRedo = savedInstanceState.getStringArrayList(KEY_REDO);
            if (savedRedo != null) redoStack.addAll(savedRedo);
        }

        findViewById(R.id.btn_bld_back).setOnClickListener(v -> handleBack());
        btnPin.setOnClickListener(v -> {
            if (mode == MODE_JSON && jsonDirty && !applyJsonFromEditor()) return;
            saveAndBroadcast(false);
            pinCustomWidget();
        });
        btnSave.setOnClickListener(v -> {
            if (mode == MODE_JSON && jsonDirty && !applyJsonFromEditor()) return;
            saveAndBroadcast(true);
            finish();
        });

        btnModeVisual.setOnClickListener(v -> requestMode(MODE_VISUAL));
        btnModeArt.setOnClickListener(v -> requestMode(MODE_ART));
        btnModeJson.setOnClickListener(v -> requestMode(MODE_JSON));
        btnUndo.setOnClickListener(v -> performUndo());
        btnRedo.setOnClickListener(v -> performRedo());

        btnJsonApply.setOnClickListener(v -> applyJsonFromEditor());
        btnJsonFormat.setOnClickListener(v -> formatJsonEditor());
        btnJsonCopy.setOnClickListener(v -> copyJsonEditor());
        btnJsonPaste.setOnClickListener(v -> pasteJsonEditor());

        TextWatcher titleWatch = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingText) return;
                String val = s.toString();
                if (val.length() > CustomWidgetSpec.MAX_TITLE_CHARS) {
                    val = val.substring(0, CustomWidgetSpec.MAX_TITLE_CHARS);
                    syncingText = true;
                    etTitle.setText(val);
                    etTitle.setSelection(val.length());
                    syncingText = false;
                }
                if (val.equals(spec.title)) return;
                beforeSpecEdit("title", true);
                spec.title = val;
                schedulePreviewDebounced();
                scheduleAutosave();
            }
        };
        TextWatcher tagWatch = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingText) return;
                String val = s.toString();
                if (val.length() > CustomWidgetSpec.MAX_TAG_CHARS) {
                    val = val.substring(0, CustomWidgetSpec.MAX_TAG_CHARS);
                    syncingText = true;
                    etTag.setText(val);
                    etTag.setSelection(val.length());
                    syncingText = false;
                }
                if (val.equals(spec.rightTag)) return;
                beforeSpecEdit("tag", true);
                spec.rightTag = val;
                schedulePreviewDebounced();
                scheduleAutosave();
            }
        };
        etTitle.addTextChangedListener(titleWatch);
        etTag.addTextChangedListener(tagWatch);

        etJson.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingJson) return;
                if (!jsonDirty) {
                    jsonDirty = true;
                }
                setJsonStatus("MODIFIED · PRESS APPLY", 0xFFFBBF24);
            }
        });

        etArtRaw.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncingArt) return;
                final CustomWidgetSpec.Block b = getSelectedArtBlock();
                if (b == null) return;
                String val = s.toString();
                if (val.equals(b.paramA)) return;
                if (val.length() > CustomWidgetSpec.MAX_ART_CHARS) {
                    Toast.makeText(WidgetBuilderActivity.this,
                            "Art text too long (max " + CustomWidgetSpec.MAX_ART_CHARS + " chars)",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                beforeSpecEdit("artText:" + artSelectedIdx, true);
                b.paramA = val;
                artView.setArt(val);
                buildBlockStack();
                updateArtHint();
                schedulePreviewDebounced();
                scheduleAutosave();
            }
        });

        artView.setListener(new AsciiArtView.Listener() {
            @Override
            public void onArtTouchStart() {
                if (getSelectedArtBlock() == null) return;
                beforeSpecEdit(null, false);
            }

            @Override
            public void onArtChanged(String art) {
                final CustomWidgetSpec.Block b = getSelectedArtBlock();
                if (b == null) return;
                b.paramA = art;
                setArtRawText(art);
                updateArtHint();
                buildBlockStack();
                schedulePreviewDebounced();
                scheduleAutosave();
            }
        });

        syncHeaderInputs();
        rebuildAll();
        buildProfileChips();
        ensureArtSelection();
        syncArtUi();
        applyModeVisibility();
        refreshPreview();

        if (savedInstanceState != null && savedInstanceState.getBoolean(KEY_JSON_DIRTY, false)) {
            String pendingJson = savedInstanceState.getString(KEY_JSON_TEXT);
            if (pendingJson != null) {
                setJsonText(pendingJson);
                jsonDirty = true;
                setJsonStatus("RESTORED UNAPPLIED JSON · PRESS APPLY", 0xFFFBBF24);
            } else {
                syncJsonEditorFromSpec();
            }
        } else {
            syncJsonEditorFromSpec();
            setJsonStatus("READY · PRESS APPLY TO VALIDATE", 0xFF71717A);
        }
        if (restoredDraft && mode == MODE_JSON && jsonDirty) {
            setJsonStatus("RESTORED UNAPPLIED JSON · PRESS APPLY", 0xFFFBBF24);
        }
        updateHistoryButtons();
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
        ui.removeCallbacks(previewDebounceRunnable);
        flushAutosave();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_DRAFT_JSON, spec.toJson());
        outState.putInt(KEY_SELECTED_IDX, selectedIdx);
        outState.putInt(KEY_PREVIEW_MODE, previewSizeMode);
        outState.putInt(KEY_MODE, mode);
        outState.putInt(KEY_PROFILE, profile);
        outState.putInt(KEY_ART_IDX, artSelectedIdx);
        outState.putBoolean(KEY_JSON_DIRTY, jsonDirty);
        if (jsonDirty) {
            outState.putString(KEY_JSON_TEXT, etJson.getText().toString());
        }
        outState.putStringArrayList(KEY_UNDO, new ArrayList<>(undoStack));
        outState.putStringArrayList(KEY_REDO, new ArrayList<>(redoStack));
    }

    @Override
    protected void onDestroy() {
        tickerActive = false;
        ui.removeCallbacks(animTickRunnable);
        ui.removeCallbacks(autosaveRunnable);
        ui.removeCallbacks(previewDebounceRunnable);
        flushAutosave();
        exec.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        handleBack();
    }

    private void handleBack() {
        if (mode == MODE_JSON && jsonDirty) {
            new AlertDialog.Builder(this)
                    .setTitle("Unapplied JSON")
                    .setMessage("Your JSON edits have not been applied and will be discarded.")
                    .setPositiveButton("LEAVE", (d, w) -> {
                        discardJsonDraft();
                        flushAutosave();
                        finish();
                    })
                    .setNegativeButton("CANCEL", null)
                    .show();
            return;
        }
        flushAutosave();
        finish();
    }

    // ----- Profiles & persistence -------------------------------------------

    private void persistCurrent() {
        Prefs.setCustomProfileJson(this, profile, spec.toJson());
        WidgetUpdater.refreshAll(this, false);
    }

    private void scheduleAutosave() {
        autosavePending = true;
        ui.removeCallbacks(autosaveRunnable);
        ui.postDelayed(autosaveRunnable, AUTOSAVE_MS);
    }

    private void flushAutosave() {
        ui.removeCallbacks(autosaveRunnable);
        if (autosavePending) {
            autosavePending = false;
            persistCurrent();
        }
    }

    private void saveAndBroadcast(boolean showToast) {
        ui.removeCallbacks(autosaveRunnable);
        autosavePending = false;
        Prefs.setCustomProfileJson(this, profile, spec.toJson());
        Prefs.setCustomWidgetJson(this, spec.toJson());
        WidgetUpdater.refreshAll(this, false);
        if (showToast) {
            Toast.makeText(this, "Custom widget saved & applied", Toast.LENGTH_SHORT).show();
        }
    }

    private void buildProfileChips() {
        rowProfiles.removeAllViews();
        for (int i = 0; i < Prefs.CUSTOM_PROFILE_COUNT; i++) {
            final int slot = i;
            String name = Prefs.getCustomProfileName(this, slot);
            String label = (slot + 1) + ":" + name;
            TextView chip = makeChip(label, slot == profile);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
            lp.rightMargin = dp(6);
            chip.setLayoutParams(lp);
            chip.setPadding(dp(10), 0, dp(10), 0);
            chip.setSingleLine(true);
            chip.setTextSize(8.8f);
            chip.setOnClickListener(v -> requestProfileSwitch(slot));
            chip.setOnLongClickListener(v -> {
                showRenameProfileDialog(slot);
                return true;
            });
            rowProfiles.addView(chip);
        }
    }

    private void showRenameProfileDialog(final int slot) {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setTypeface(Typeface.MONOSPACE);
        et.setTextSize(13f);
        et.setHint("PROFILE NAME (max 10)");
        String current = Prefs.getCustomProfileName(this, slot);
        String defaultName = "P" + (slot + 1);
        et.setText(defaultName.equalsIgnoreCase(current) ? "" : current);
        et.setSelection(et.getText().length());
        new AlertDialog.Builder(this)
                .setTitle("Rename profile P" + (slot + 1))
                .setView(et)
                .setPositiveButton("SAVE", (d, w) -> {
                    Prefs.setCustomProfileName(this, slot, et.getText().toString());
                    buildProfileChips();
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void requestProfileSwitch(final int target) {
        if (target == profile) return;
        if (mode == MODE_JSON && jsonDirty) {
            new AlertDialog.Builder(this)
                    .setTitle("Unapplied JSON")
                    .setMessage("Your JSON edits will be discarded if you switch profiles.")
                    .setPositiveButton("DISCARD", (d, w) -> {
                        discardJsonDraft();
                        switchProfileNow(target);
                    })
                    .setNegativeButton("CANCEL", null)
                    .show();
            return;
        }
        switchProfileNow(target);
    }

    private void switchProfileNow(int target) {
        if (target < 0 || target >= Prefs.CUSTOM_PROFILE_COUNT || target == profile) return;
        flushAutosave();
        Prefs.setCustomActiveProfile(this, target);
        profile = target;
        String raw = Prefs.getCustomProfileJson(this, profile);
        CustomWidgetSpec loaded = (raw != null && !raw.trim().isEmpty())
                ? CustomWidgetSpec.fromJson(raw) : null;
        boolean usedPreset = false;
        if (loaded == null) {
            loaded = CustomWidgetSpec.preset(0);
            usedPreset = true;
        }
        spec = loaded;
        if (usedPreset) {
            Prefs.setCustomProfileJson(this, profile, spec.toJson());
        }
        Prefs.setCustomWidgetJson(this, spec.toJson());
        selectedIdx = spec.blocks.isEmpty() ? -1 : 0;
        artSelectedIdx = -1;
        clearHistory();
        lastEditKey = null;
        lastEditAt = 0L;
        syncHeaderInputs();
        rebuildAll();
        buildProfileChips();
        validateArtSelection();
        syncArtUi();
        syncJsonEditorFromSpec();
        setJsonStatus("READY · PRESS APPLY TO VALIDATE", 0xFF71717A);
        applyModeVisibility();
        refreshPreview();
        WidgetUpdater.refreshAll(this, false);
    }

    // ----- Undo / redo ------------------------------------------------------

    private void trimUndo() {
        while (undoStack.size() > HISTORY_LIMIT) undoStack.removeLast();
    }

    private void trimRedo() {
        while (redoStack.size() > HISTORY_LIMIT) redoStack.removeLast();
    }

    private void pushUndo(String json) {
        undoStack.push(json);
        trimUndo();
    }

    private void clearHistory() {
        undoStack.clear();
        redoStack.clear();
        updateHistoryButtons();
    }

    /**
     * Call immediately BEFORE mutating spec. When coalesce=true, repeated edits with the same
     * key within TEXT_COALESCE_MS share a single undo entry (typing bursts).
     */
    private void beforeSpecEdit(String coalesceKey, boolean coalesce) {
        long now = SystemClock.uptimeMillis();
        boolean sameBurst = coalesce && coalesceKey != null
                && coalesceKey.equals(lastEditKey)
                && (now - lastEditAt) <= TEXT_COALESCE_MS;
        if (!sameBurst) {
            pushUndo(spec.toJson());
            redoStack.clear();
        }
        lastEditKey = coalesce ? coalesceKey : null;
        lastEditAt = now;
        updateHistoryButtons();
    }

    private void performUndo() {
        if (undoStack.isEmpty()) return;
        redoStack.push(spec.toJson());
        trimRedo();
        String previous = undoStack.pop();
        loadSpecFromHistory(previous);
    }

    private void performRedo() {
        if (redoStack.isEmpty()) return;
        undoStack.push(spec.toJson());
        trimUndo();
        String next = redoStack.pop();
        loadSpecFromHistory(next);
    }

    private void loadSpecFromHistory(String json) {
        CustomWidgetSpec parsed = CustomWidgetSpec.fromJson(json);
        if (parsed == null) {
            Toast.makeText(this, "Could not restore snapshot", Toast.LENGTH_SHORT).show();
            return;
        }
        spec = parsed;
        clampSelectionAfterSpecReplace();
        lastEditKey = null;
        lastEditAt = 0L;
        syncHeaderInputs();
        rebuildAll();
        validateArtSelection();
        syncArtUi();
        syncJsonEditorFromSpec();
        if (mode == MODE_JSON) {
            setJsonStatus("HISTORY RESTORED", 0xFFA1A1AA);
        }
        applyModeVisibility();
        refreshPreview();
        scheduleAutosave();
    }

    private void updateHistoryButtons() {
        boolean canUndo = !undoStack.isEmpty();
        boolean canRedo = !redoStack.isEmpty();
        btnUndo.setAlpha(canUndo ? 1f : 0.35f);
        btnRedo.setAlpha(canRedo ? 1f : 0.35f);
        btnUndo.setEnabled(canUndo);
        btnRedo.setEnabled(canRedo);
    }

    // ----- Modes ------------------------------------------------------------

    private void applyModeVisibility() {
        colVisual.setVisibility(mode == MODE_VISUAL ? View.VISIBLE : View.GONE);
        colArt.setVisibility(mode == MODE_ART ? View.VISIBLE : View.GONE);
        colJson.setVisibility(mode == MODE_JSON ? View.VISIBLE : View.GONE);
        styleModeButton(btnModeVisual, mode == MODE_VISUAL);
        styleModeButton(btnModeArt, mode == MODE_ART);
        styleModeButton(btnModeJson, mode == MODE_JSON);
        updateHistoryButtons();
    }

    private void styleModeButton(TextView tv, boolean active) {
        ThemePalette pal = ThemePalette.resolve(this);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        if (active) {
            tv.setBackgroundColor(onBg);
            tv.setTextColor(onFg);
        } else {
            tv.setBackgroundColor(0xFF1A1A1E);
            tv.setTextColor(0xFFD4D4D8);
        }
    }

    private void requestMode(final int target) {
        if (target == mode) return;
        if (mode == MODE_JSON && jsonDirty) {
            new AlertDialog.Builder(this)
                    .setTitle("Unapplied JSON")
                    .setMessage("Your JSON edits have not been applied. Discard them?")
                    .setPositiveButton("DISCARD", (d, w) -> {
                        discardJsonDraft();
                        switchMode(target);
                    })
                    .setNegativeButton("CANCEL", null)
                    .show();
            return;
        }
        if (mode == MODE_JSON) discardJsonDraft();
        switchMode(target);
    }

    private void switchMode(int target) {
        mode = target;
        if (target == MODE_JSON) {
            syncJsonEditorFromSpec();
            setJsonStatus("READY · PRESS APPLY TO VALIDATE", 0xFF71717A);
        } else if (target == MODE_ART) {
            ensureArtSelection();
            syncArtUi();
        } else {
            rebuildAll();
        }
        applyModeVisibility();
    }

    // ----- JSON deep editor -------------------------------------------------

    private void setJsonText(String text) {
        syncingJson = true;
        if (!etJson.getText().toString().equals(text)) {
            etJson.setText(text == null ? "" : text);
        }
        syncingJson = false;
    }

    private void setJsonStatus(String msg, int color) {
        tvJsonStatus.setText(msg);
        tvJsonStatus.setTextColor(color);
    }

    private void syncJsonEditorFromSpec() {
        setJsonText(spec.toPrettyJson());
        jsonDirty = false;
    }

    private void discardJsonDraft() {
        syncJsonEditorFromSpec();
        setJsonStatus("READY · PRESS APPLY TO VALIDATE", 0xFF71717A);
    }

    private boolean applyJsonFromEditor() {
        String raw = etJson.getText().toString();
        CustomWidgetSpec parsed;
        try {
            parsed = CustomWidgetSpec.parseStrict(raw);
        } catch (IllegalArgumentException e) {
            String msg = e.getMessage() == null ? "Invalid JSON" : e.getMessage();
            setJsonStatus("ERROR: " + msg, 0xFFFF6B6B);
            Toast.makeText(this, "JSON error: " + msg, Toast.LENGTH_LONG).show();
            return false;
        } catch (Throwable t) {
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            setJsonStatus("ERROR: " + msg, 0xFFFF6B6B);
            Toast.makeText(this, "JSON error: " + msg, Toast.LENGTH_LONG).show();
            return false;
        }

        boolean changed = !parsed.toJson().equals(spec.toJson());
        if (changed) beforeSpecEdit(null, false);
        spec = parsed;
        clampSelectionAfterSpecReplace();
        lastEditKey = null;
        lastEditAt = 0L;
        syncHeaderInputs();
        rebuildAll();
        validateArtSelection();
        syncArtUi();
        syncJsonEditorFromSpec();
        setJsonStatus("APPLIED OK · SCHEMA v" + CustomWidgetSpec.SPEC_VERSION, 0xFF34D399);
        applyModeVisibility();
        refreshPreview();
        scheduleAutosave();
        return true;
    }

    private void formatJsonEditor() {
        String raw = etJson.getText().toString();
        try {
            JSONObject obj = new JSONObject(raw);
            setJsonText(obj.toString(2));
            setJsonStatus(jsonDirty ? "FORMATTED · NOT APPLIED" : "FORMATTED", 0xFFFBBF24);
        } catch (Throwable t) {
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            setJsonStatus("FORMAT ERROR: " + msg, 0xFFFF6B6B);
        }
    }

    private void copyJsonEditor() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText("MONO ASCII spec", etJson.getText().toString()));
        setJsonStatus("COPIED TO CLIPBOARD", 0xFF34D399);
        Toast.makeText(this, "JSON copied", Toast.LENGTH_SHORT).show();
    }

    private void pasteJsonEditor() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) {
            setJsonStatus("CLIPBOARD EMPTY", 0xFFFF6B6B);
            return;
        }
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            setJsonStatus("CLIPBOARD EMPTY", 0xFFFF6B6B);
            return;
        }
        CharSequence seq = clip.getItemAt(0).coerceToText(this);
        String text = seq == null ? "" : seq.toString();
        if (text.trim().isEmpty()) {
            setJsonStatus("CLIPBOARD EMPTY", 0xFFFF6B6B);
            return;
        }
        setJsonText(text);
        jsonDirty = true;
        setJsonStatus("PASTED · PRESS APPLY", 0xFFFBBF24);
    }

    // ----- Header & frame ---------------------------------------------------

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
                beforeSpecEdit(null, false);
                spec = CustomWidgetSpec.preset(idx);
                selectedIdx = spec.blocks.isEmpty() ? -1 : 0;
                artSelectedIdx = -1;
                syncHeaderInputs();
                rebuildAll();
                validateArtSelection();
                syncArtUi();
                syncJsonEditorFromSpec();
                setJsonStatus("READY · PRESS APPLY TO VALIDATE", 0xFF71717A);
                refreshPreview();
                scheduleAutosave();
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
            beforeSpecEdit(null, false);
            spec.showFrame = !spec.showFrame;
            buildFrameOpts();
            refreshPreview();
            scheduleAutosave();
        });

        TextView btnBorder = makeFlexChip(bLabels[spec.borderStyle % 4], spec.borderStyle != CustomWidgetSpec.BORDER_NONE);
        btnBorder.setOnClickListener(v -> {
            beforeSpecEdit(null, false);
            spec.borderStyle = (spec.borderStyle + 1) % 4;
            buildFrameOpts();
            refreshPreview();
            scheduleAutosave();
        });

        TextView btnColor = makeFlexChip(cLabels[spec.colorMode % 3], spec.colorMode != 0);
        btnColor.setOnClickListener(v -> {
            beforeSpecEdit(null, false);
            spec.colorMode = (spec.colorMode + 1) % 3;
            buildFrameOpts();
            refreshPreview();
            scheduleAutosave();
        });

        TextView btnTap = makeFlexChip(tLabels[spec.tapAction % 2], false);
        btnTap.setOnClickListener(v -> {
            beforeSpecEdit(null, false);
            spec.tapAction = (spec.tapAction + 1) % 2;
            buildFrameOpts();
            scheduleAutosave();
        });

        rowFrameOpts.addView(btnFrame);
        rowFrameOpts.addView(btnBorder);
        rowFrameOpts.addView(btnColor);
        rowFrameOpts.addView(btnTap);

        buildFrameColorRow();
    }

    private void buildFrameColorRow() {
        rowFrameColor.removeAllViews();
        TextView lbl = new TextView(this);
        lbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        lbl.setTextSize(8.6f);
        lbl.setTextColor(0xFFA1A1AA);
        lbl.setText("FRAME COLOR");
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.rightMargin = dp(6);
        lbl.setLayoutParams(llp);
        rowFrameColor.addView(lbl);

        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setTypeface(Typeface.MONOSPACE);
        et.setBackgroundColor(0xFF1A1A1E);
        et.setTextColor(0xFFFAFAFA);
        et.setHintTextColor(0xFF71717A);
        et.setTextSize(10.5f);
        et.setPadding(dp(8), dp(6), dp(8), dp(6));
        et.setHint("#RRGGBB");
        et.setText(spec.frameColor == 0 ? "" : colorToHex(spec.frameColor));
        et.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1f));
        rowFrameColor.addView(et);

        TextView setBtn = makeChip("SET", false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        slp.leftMargin = dp(4);
        setBtn.setLayoutParams(slp);
        setBtn.setPadding(dp(10), 0, dp(10), 0);
        setBtn.setOnClickListener(v -> {
            Integer parsed = parseHexColor(et.getText().toString());
            if (parsed == null) {
                Toast.makeText(this, "Use #RRGGBB or #AARRGGBB", Toast.LENGTH_SHORT).show();
                return;
            }
            if (parsed == spec.frameColor) return;
            beforeSpecEdit(null, false);
            spec.frameColor = parsed;
            buildFrameOpts();
            refreshPreview();
            scheduleAutosave();
        });
        rowFrameColor.addView(setBtn);

        TextView autoBtn = makeChip("AUTO", false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        alp.leftMargin = dp(4);
        autoBtn.setLayoutParams(alp);
        autoBtn.setPadding(dp(10), 0, dp(10), 0);
        autoBtn.setOnClickListener(v -> {
            if (spec.frameColor == 0) return;
            beforeSpecEdit(null, false);
            spec.frameColor = 0;
            buildFrameOpts();
            refreshPreview();
            scheduleAutosave();
        });
        rowFrameColor.addView(autoBtn);
    }

    private Integer parseHexColor(String input) {
        if (input == null) return null;
        String s = input.trim().toUpperCase(Locale.US);
        if (s.isEmpty()) return null;
        if (!s.startsWith("#")) s = "#" + s;
        if (s.length() != 7 && s.length() != 9) return null;
        try {
            int c = Color.parseColor(s);
            if (s.length() == 7) c |= 0xFF000000;
            return c;
        } catch (Throwable t) {
            return null;
        }
    }

    private String colorToHex(int color) {
        if ((color >>> 24) == 0xFF) {
            return String.format(Locale.US, "#%06X", color & 0xFFFFFF);
        }
        return String.format(Locale.US, "#%08X", color);
    }

    // ----- Block stack ------------------------------------------------------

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
                    beforeSpecEdit(null, false);
                    CustomWidgetSpec.Block moved = spec.blocks.remove(idx);
                    spec.blocks.add(idx - 1, moved);
                    selectedIdx = idx - 1;
                    onBlockEdited();
                }
            });
            TextView btnDn = makeMiniAction("v");
            btnDn.setOnClickListener(v -> {
                if (idx < spec.blocks.size() - 1) {
                    beforeSpecEdit(null, false);
                    CustomWidgetSpec.Block moved = spec.blocks.remove(idx);
                    spec.blocks.add(idx + 1, moved);
                    selectedIdx = idx + 1;
                    onBlockEdited();
                }
            });
            TextView btnDel = makeMiniAction("x");
            btnDel.setOnClickListener(v -> {
                beforeSpecEdit(null, false);
                spec.blocks.remove(idx);
                if (spec.blocks.isEmpty()) selectedIdx = -1;
                else if (selectedIdx >= spec.blocks.size()) selectedIdx = spec.blocks.size() - 1;
                onBlockEdited();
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
                beforeSpecEdit(null, false);
                CustomWidgetSpec.Block nb = CustomWidgetSpec.makeDefaultBlock(type);
                spec.blocks.add(nb);
                selectedIdx = spec.blocks.size() - 1;
                if (CustomWidgetSpec.TYPE_ART.equals(type)) artSelectedIdx = selectedIdx;
                onBlockEdited();
            });
            rowAddTypes.addView(btn);
        }
    }

    // ----- Block inspector --------------------------------------------------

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
        final int blockIdx = selectedIdx;
        tvInspHdr.setText("04 // INSPECTOR · #" + (selectedIdx + 1) + " " + b.type);

        // Row 1: Width + Align
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        TextView wFull = makeFlexChip("WIDTH: FULL", b.width == CustomWidgetSpec.WIDTH_FULL);
        TextView wHalf = makeFlexChip("WIDTH: 1/2", b.width == CustomWidgetSpec.WIDTH_HALF);
        wFull.setOnClickListener(v -> {
            if (b.width == CustomWidgetSpec.WIDTH_FULL) return;
            beforeSpecEdit(null, false);
            b.width = CustomWidgetSpec.WIDTH_FULL;
            onBlockEdited();
        });
        wHalf.setOnClickListener(v -> {
            if (b.width == CustomWidgetSpec.WIDTH_HALF) return;
            beforeSpecEdit(null, false);
            b.width = CustomWidgetSpec.WIDTH_HALF;
            onBlockEdited();
        });
        r1.addView(wFull);
        r1.addView(wHalf);

        String[] aLabels = { "ALIGN:L", "ALIGN:C", "ALIGN:R" };
        for (int a = 0; a < 3; a++) {
            final int av = a;
            TextView ab = makeFlexChip(aLabels[a], b.align == av);
            ab.setOnClickListener(v -> {
                if (b.align == av) return;
                beforeSpecEdit(null, false);
                b.align = av;
                onBlockEdited();
            });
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
            sb.setOnClickListener(v -> {
                if (b.size == sv) return;
                beforeSpecEdit(null, false);
                b.size = sv;
                onBlockEdited();
            });
            r2.addView(sb);
        }

        String[] tLabels = { "PRI", "ACC", "SEC", "MUT" };
        for (int t = 0; t < 4; t++) {
            final int tv = t;
            TextView tb = makeFlexChip(tLabels[t], b.tint == tv);
            tb.setOnClickListener(v -> {
                if (b.tint == tv) return;
                beforeSpecEdit(null, false);
                b.tint = tv;
                onBlockEdited();
            });
            r2.addView(tb);
        }
        colInspector.addView(r2);

        // Row 3: custom hex color + pad
        LinearLayout colorRow = new LinearLayout(this);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crlp.topMargin = dp(8);
        colorRow.setLayoutParams(crlp);

        TextView colorLbl = new TextView(this);
        colorLbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        colorLbl.setTextSize(8.6f);
        colorLbl.setTextColor(0xFFA1A1AA);
        colorLbl.setText("COLOR");
        LinearLayout.LayoutParams cllp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cllp.rightMargin = dp(6);
        colorLbl.setLayoutParams(cllp);
        colorRow.addView(colorLbl);

        final EditText etColor = new EditText(this);
        etColor.setSingleLine(true);
        etColor.setTypeface(Typeface.MONOSPACE);
        etColor.setBackgroundColor(0xFF1A1A1E);
        etColor.setTextColor(0xFFFAFAFA);
        etColor.setHintTextColor(0xFF71717A);
        etColor.setTextSize(10.5f);
        etColor.setPadding(dp(8), dp(6), dp(8), dp(6));
        etColor.setHint("#RRGGBB");
        etColor.setText(b.color == 0 ? "" : colorToHex(b.color));
        etColor.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1f));
        colorRow.addView(etColor);

        TextView setColor = makeChip("SET", false);
        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        sclp.leftMargin = dp(4);
        setColor.setLayoutParams(sclp);
        setColor.setPadding(dp(10), 0, dp(10), 0);
        setColor.setOnClickListener(v -> {
            Integer parsed = parseHexColor(etColor.getText().toString());
            if (parsed == null) {
                Toast.makeText(this, "Use #RRGGBB or #AARRGGBB", Toast.LENGTH_SHORT).show();
                return;
            }
            if (parsed == b.color) return;
            beforeSpecEdit(null, false);
            b.color = parsed;
            onBlockEdited();
        });
        colorRow.addView(setColor);

        TextView autoColor = makeChip("AUTO", false);
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        aclp.leftMargin = dp(4);
        autoColor.setLayoutParams(aclp);
        autoColor.setPadding(dp(10), 0, dp(10), 0);
        autoColor.setOnClickListener(v -> {
            if (b.color == 0) return;
            beforeSpecEdit(null, false);
            b.color = 0;
            onBlockEdited();
        });
        colorRow.addView(autoColor);
        colInspector.addView(colorRow);

        LinearLayout padRow = new LinearLayout(this);
        padRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prlp.topMargin = dp(6);
        padRow.setLayoutParams(prlp);
        TextView padLbl = new TextView(this);
        padLbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        padLbl.setTextSize(8.6f);
        padLbl.setTextColor(0xFFA1A1AA);
        padLbl.setText("PAD");
        padLbl.setPadding(0, 0, dp(6), 0);
        padRow.addView(padLbl);
        for (int pi = 0; pi < PAD_VALUES.length; pi++) {
            final int pv = PAD_VALUES[pi];
            TextView pb = makeFlexChip("PAD " + pv, b.pad == pv);
            pb.setOnClickListener(v -> {
                if (b.pad == pv) return;
                beforeSpecEdit(null, false);
                b.pad = pv;
                onBlockEdited();
            });
            padRow.addView(pb);
        }
        colInspector.addView(padRow);

        // Type-specific parameters
        if (CustomWidgetSpec.TYPE_TEXT.equals(b.type) || CustomWidgetSpec.TYPE_DIVIDER.equals(b.type)) {
            final EditText et = new EditText(this);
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
                private boolean trimming = false;
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (trimming) return;
                    String val = s.toString();
                    if (val.length() > CustomWidgetSpec.MAX_TEXT_CHARS) {
                        val = val.substring(0, CustomWidgetSpec.MAX_TEXT_CHARS);
                        trimming = true;
                        s.replace(0, s.length(), val);
                        trimming = false;
                    }
                    if (val.equals(b.paramA)) return;
                    beforeSpecEdit("inspectorText:" + blockIdx, true);
                    b.paramA = val;
                    buildBlockStack();
                    schedulePreviewDebounced();
                    scheduleAutosave();
                }
            });
            colInspector.addView(et);

            if (CustomWidgetSpec.TYPE_TEXT.equals(b.type)) {
                TextView varsHint = new TextView(this);
                varsHint.setTypeface(Typeface.MONOSPACE);
                varsHint.setTextSize(9f);
                varsHint.setTextColor(0xFF71717A);
                varsHint.setPadding(dp(2), dp(6), dp(2), dp(4));
                varsHint.setText("VARS: {time} {date} {bat} {ram} {cpu} {disk} {temp} {city} {gh} {btc}");
                colInspector.addView(varsHint);

                HorizontalScrollView hsv = new HorizontalScrollView(this);
                hsv.setHorizontalScrollBarEnabled(false);
                LinearLayout vrow = new LinearLayout(this);
                vrow.setOrientation(LinearLayout.HORIZONTAL);
                for (final String token : TEXT_QUICK_TOKENS) {
                    TextView tb = makeChip(token, false);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
                    tlp.rightMargin = dp(5);
                    tb.setLayoutParams(tlp);
                    tb.setPadding(dp(8), 0, dp(8), 0);
                    tb.setTextSize(8.8f);
                    tb.setOnClickListener(v -> {
                        int start = Math.max(0, et.getSelectionStart());
                        int end = Math.max(start, et.getSelectionEnd());
                        if (start > et.getText().length()) start = et.getText().length();
                        if (end > et.getText().length()) end = et.getText().length();
                        et.getText().replace(start, end, token);
                        et.requestFocus();
                        et.setSelection(Math.min(et.getText().length(), start + token.length()));
                    });
                    vrow.addView(tb);
                }
                hsv.addView(vrow);
                colInspector.addView(hsv);
            }
        } else if (CustomWidgetSpec.TYPE_ART.equals(b.type)) {
            LinearLayout artRow = new LinearLayout(this);
            artRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams alrp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alrp.topMargin = dp(8);
            artRow.setLayoutParams(alrp);

            TextView info = new TextView(this);
            info.setTypeface(Typeface.MONOSPACE);
            info.setTextSize(9.5f);
            info.setTextColor(0xFFA1A1AA);
            info.setText("ART " + artDims(b.paramA));
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            artRow.addView(info);

            TextView editBtn = makeChip("EDIT IN ART TAB ->", true);
            LinearLayout.LayoutParams eblp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            editBtn.setLayoutParams(eblp);
            editBtn.setPadding(dp(10), 0, dp(10), 0);
            editBtn.setOnClickListener(v -> requestMode(MODE_ART));
            artRow.addView(editBtn);
            colInspector.addView(artRow);
        } else if (CustomWidgetSpec.TYPE_BAR.equals(b.type)) {
            LinearLayout mRow = new LinearLayout(this);
            mRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = dp(8);
            mRow.setLayoutParams(mlp);
            for (final String metric : CustomWidgetSpec.BAR_METRICS) {
                TextView mb = makeFlexChip(metric, metric.equalsIgnoreCase(b.paramA));
                mb.setOnClickListener(v -> {
                    if (metric.equalsIgnoreCase(b.paramA)) return;
                    beforeSpecEdit(null, false);
                    b.paramA = metric;
                    onBlockEdited();
                });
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
                sb.setOnClickListener(v -> {
                    if ((b.paramB % 3) == stVal) return;
                    beforeSpecEdit(null, false);
                    b.paramB = stVal;
                    onBlockEdited();
                });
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
                sb.setOnClickListener(v -> {
                    if ((b.paramB % 3) == srcVal) return;
                    beforeSpecEdit(null, false);
                    b.paramB = srcVal;
                    onBlockEdited();
                });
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
            bBlk.setOnClickListener(v -> {
                if ((b.paramB & 1) == 0) return;
                beforeSpecEdit(null, false);
                b.paramB = (b.paramB & ~1);
                onBlockEdited();
            });
            bMon.setOnClickListener(v -> {
                if ((b.paramB & 1) != 0) return;
                beforeSpecEdit(null, false);
                b.paramB = (b.paramB | 1);
                onBlockEdited();
            });
            bDat.setOnClickListener(v -> {
                beforeSpecEdit(null, false);
                b.paramB = (b.paramB ^ 2);
                onBlockEdited();
            });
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
                cb.setOnClickListener(v -> {
                    if ((b.paramB % 4) == si) return;
                    beforeSpecEdit(null, false);
                    b.paramB = si;
                    onBlockEdited();
                });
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
            bYr.setOnClickListener(v -> {
                if ("YEAR".equalsIgnoreCase(b.paramA)) return;
                beforeSpecEdit(null, false);
                b.paramA = "YEAR";
                onBlockEdited();
            });
            bDy.setOnClickListener(v -> {
                if ("DAY".equalsIgnoreCase(b.paramA)) return;
                beforeSpecEdit(null, false);
                b.paramA = "DAY";
                onBlockEdited();
            });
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
                ab.setOnClickListener(v -> {
                    if ((Math.abs(b.paramB) % opts.length) == vIdx) return;
                    beforeSpecEdit(null, false);
                    b.paramB = vIdx;
                    onBlockEdited();
                });
                aRow.addView(ab);
            }
            colInspector.addView(aRow);
        }

        // Duplicate / Remove row
        LinearLayout rFoot = new LinearLayout(this);
        rFoot.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rflp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rflp.topMargin = dp(8);
        rFoot.setLayoutParams(rflp);
        TextView btnDup = makeFlexChip("+ DUPLICATE", false);
        TextView btnRem = makeFlexChip("REMOVE BLOCK", false);
        btnDup.setOnClickListener(v -> {
            if (spec.blocks.size() < CustomWidgetSpec.MAX_BLOCKS) {
                beforeSpecEdit(null, false);
                spec.blocks.add(selectedIdx + 1, b.copy());
                selectedIdx++;
                onBlockEdited();
            } else {
                Toast.makeText(this, "Max " + CustomWidgetSpec.MAX_BLOCKS + " blocks", Toast.LENGTH_SHORT).show();
            }
        });
        btnRem.setOnClickListener(v -> {
            beforeSpecEdit(null, false);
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
        scheduleAutosave();
    }

    // ----- ASCII art editor ------------------------------------------------

    private CustomWidgetSpec.Block getSelectedArtBlock() {
        if (artSelectedIdx < 0 || artSelectedIdx >= spec.blocks.size()) return null;
        CustomWidgetSpec.Block b = spec.blocks.get(artSelectedIdx);
        return CustomWidgetSpec.TYPE_ART.equals(b.type) ? b : null;
    }

    private void clampSelectionAfterSpecReplace() {
        if (spec.blocks.isEmpty()) {
            selectedIdx = -1;
        } else if (selectedIdx < 0 || selectedIdx >= spec.blocks.size()) {
            selectedIdx = Math.min(Math.max(0, selectedIdx), spec.blocks.size() - 1);
        }
        validateArtSelection();
    }

    private void validateArtSelection() {
        if (artSelectedIdx < 0 || artSelectedIdx >= spec.blocks.size()
                || !CustomWidgetSpec.TYPE_ART.equals(spec.blocks.get(artSelectedIdx).type)) {
            artSelectedIdx = -1;
            for (int i = 0; i < spec.blocks.size(); i++) {
                if (CustomWidgetSpec.TYPE_ART.equals(spec.blocks.get(i).type)) {
                    artSelectedIdx = i;
                    break;
                }
            }
        }
    }

    private void ensureArtSelection() {
        if (selectedIdx >= 0 && selectedIdx < spec.blocks.size()
                && CustomWidgetSpec.TYPE_ART.equals(spec.blocks.get(selectedIdx).type)) {
            artSelectedIdx = selectedIdx;
            return;
        }
        if (getSelectedArtBlock() == null) {
            validateArtSelection();
        }
    }

    private static String artDims(String art) {
        if (art == null || art.trim().isEmpty()) return "0×0";
        String[] lines = art.split("\\r?\\n", -1);
        int rows = lines.length;
        while (rows > 1 && lines[rows - 1].trim().isEmpty()) rows--;
        int cols = 0;
        for (int i = 0; i < rows; i++) cols = Math.max(cols, lines[i].length());
        return cols + "×" + rows;
    }

    private void syncArtUi() {
        ensureArtSelection();
        buildArtBlockChips();
        buildArtGridRow();
        buildArtPalette();
        final CustomWidgetSpec.Block b = getSelectedArtBlock();
        boolean enabled = b != null;
        artView.setEnabled(enabled);
        artView.setAlpha(enabled ? 1f : 0.4f);
        if (enabled) {
            artView.setArt(b.paramA);
            setArtRawText(b.paramA);
        } else {
            artView.clear();
            setArtRawText("");
        }
        updateArtHint();
    }

    private void updateArtHint() {
        final CustomWidgetSpec.Block b = getSelectedArtBlock();
        if (b == null) {
            tvArtHint.setText("No ART blocks in this widget. Tap + ART BLOCK to create one.");
            artView.setAlpha(0.4f);
            artView.setEnabled(false);
            return;
        }
        artView.setEnabled(true);
        artView.setAlpha(1f);
        tvArtHint.setText("#" + (artSelectedIdx + 1) + " ART · " + artView.getCols() + "×" + artView.getRows()
                + " · touch/drag on canvas to draw with selected brush");
    }

    private void buildArtBlockChips() {
        rowArtBlocks.removeAllViews();
        for (int i = 0; i < spec.blocks.size(); i++) {
            CustomWidgetSpec.Block b = spec.blocks.get(i);
            if (!CustomWidgetSpec.TYPE_ART.equals(b.type)) continue;
            final int idx = i;
            TextView chip = makeChip("#" + (i + 1) + " ART " + artDims(b.paramA), i == artSelectedIdx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            lp.rightMargin = dp(5);
            chip.setLayoutParams(lp);
            chip.setPadding(dp(10), 0, dp(10), 0);
            chip.setOnClickListener(v -> {
                artSelectedIdx = idx;
                selectedIdx = idx;
                syncArtUi();
            });
            rowArtBlocks.addView(chip);
        }
        TextView add = makeChip("+ ART BLOCK", false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        add.setLayoutParams(alp);
        add.setPadding(dp(10), 0, dp(10), 0);
        add.setOnClickListener(v -> createArtBlock());
        rowArtBlocks.addView(add);
    }

    private void createArtBlock() {
        if (spec.blocks.size() >= CustomWidgetSpec.MAX_BLOCKS) {
            Toast.makeText(this, "Max " + CustomWidgetSpec.MAX_BLOCKS + " blocks", Toast.LENGTH_SHORT).show();
            return;
        }
        beforeSpecEdit(null, false);
        spec.blocks.add(CustomWidgetSpec.makeDefaultBlock(CustomWidgetSpec.TYPE_ART));
        selectedIdx = spec.blocks.size() - 1;
        artSelectedIdx = selectedIdx;
        rebuildAll();
        syncArtUi();
        refreshPreview();
        scheduleAutosave();
    }

    private void buildArtGridRow() {
        rowArtGrid.removeAllViews();
        final String[] labels = { "-COL", "+COL", "-ROW", "+ROW", "CLEAR" };
        for (int i = 0; i < labels.length; i++) {
            final int action = i;
            TextView chip = makeFlexChip(labels[i], false);
            chip.setOnClickListener(v -> onArtGridAction(action));
            rowArtGrid.addView(chip);
        }
    }

    private void onArtGridAction(int action) {
        final CustomWidgetSpec.Block b = getSelectedArtBlock();
        if (b == null) return;
        int cols = artView.getCols();
        int rows = artView.getRows();
        int newCols = cols;
        int newRows = rows;
        if (action == 0) newCols = cols - 1;
        else if (action == 1) newCols = cols + 1;
        else if (action == 2) newRows = rows - 1;
        else if (action == 3) newRows = rows + 1;
        else if (action == 4) {
            beforeSpecEdit(null, false);
            artView.clear();
            b.paramA = artView.getArt();
            setArtRawText(b.paramA);
            buildBlockStack();
            updateArtHint();
            buildArtBlockChips();
            schedulePreviewDebounced();
            scheduleAutosave();
            return;
        }
        newCols = Math.max(AsciiArtView.MIN_COLS, Math.min(AsciiArtView.MAX_COLS, newCols));
        newRows = Math.max(AsciiArtView.MIN_ROWS, Math.min(AsciiArtView.MAX_ROWS, newRows));
        if (newCols == cols && newRows == rows) return;
        beforeSpecEdit(null, false);
        artView.setGridSize(newCols, newRows);
        b.paramA = artView.getArt();
        setArtRawText(b.paramA);
        buildArtBlockChips();
        buildBlockStack();
        updateArtHint();
        schedulePreviewDebounced();
        scheduleAutosave();
    }

    private void buildArtPalette() {
        rowArtPalette.removeAllViews();
        char brush = artView.getBrush();
        for (int i = 0; i < ART_PALETTE_CHARS.length(); i++) {
            final char ch = ART_PALETTE_CHARS.charAt(i);
            String label = ch == ' ' ? "SPC" : String.valueOf(ch);
            TextView chip = makeChip(label, ch == brush);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            lp.rightMargin = dp(4);
            chip.setLayoutParams(lp);
            chip.setPadding(dp(8), 0, dp(8), 0);
            chip.setTextSize(10f);
            chip.setOnClickListener(v -> {
                artView.setBrush(ch);
                updateArtBrushLabel();
                buildArtPalette();
            });
            rowArtPalette.addView(chip);
        }
        updateArtBrushLabel();
    }

    private void updateArtBrushLabel() {
        char brush = artView.getBrush();
        String label = brush == ' ' ? "SPACE (ERASE)" : String.valueOf(brush);
        tvArtBrush.setText("BRUSH: " + label);
    }

    private void setArtRawText(String text) {
        syncingArt = true;
        if (!etArtRaw.getText().toString().equals(text)) {
            etArtRaw.setText(text == null ? "" : text);
        }
        syncingArt = false;
    }

    // ----- Preview & misc --------------------------------------------------

    private void schedulePreviewDebounced() {
        ui.removeCallbacks(previewDebounceRunnable);
        ui.postDelayed(previewDebounceRunnable, PREVIEW_DEBOUNCE_MS);
    }

    private void refreshPreview() {
        refreshPreviewFrame(hasAnimatedBlocks() ? previewAnimTick : -1);
    }

    private void refreshPreviewFrame(int frameIdx) {
        if (exec.isShutdown()) return;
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
