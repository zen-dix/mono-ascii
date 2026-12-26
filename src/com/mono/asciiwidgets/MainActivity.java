package com.mono.asciiwidgets;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_PICK_PHOTO_BASE = 1020;
    private static final int REQ_PICK_VIDEO_BASE = 1030;

    private static final int CAT_ALL    = 0;
    private static final int CAT_STUDIO = 1;
    private static final int CAT_SYSTEM = 2;
    private static final int CAT_MOTION = 3;
    private static final int CAT_PETS   = 4;
    private static final int CAT_XMAS   = 5;
    private static final int CAT_INFO   = 6;
    private static final String[] CAT_LABELS = {
        "ALL", "STUDIO & MEDIA", "SYSTEM & CLI", "AUDIO & VFX", "PETS & FUN", "HOLIDAY", "INFO & DAILY"
    };
    private static final String[] CAT_SHORT = {
        "ALL", "STUDIO", "SYSTEM", "VFX & AUDIO", "PETS & FUN", "HOLIDAY", "INFO & DAILY"
    };
    private static final String[] CAT_SUBS = {
        "Browse all 52 widgets",
        "Custom · Photo · Video",
        "Fastfetch · Btop · Logs",
        "Lavat · Pipes · Aquarium",
        "Coder · Neko · Bonsai",
        "Tree · Snowman · Lights",
        "Clock · Weather · GitHub"
    };

    private static final int SORT_CATEGORY = 0;
    private static final int SORT_ALPHA    = 1;
    private static final int SORT_SIZE     = 2;
    private static final String[] SORT_LABELS = { "GROUPED", "A-Z", "SIZE" };

    private final ExecutorService exec = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private ScrollView mainScroll;
    private TextView tvStatus;
    private TextView btnToggleSetup;
    private TextView btnCatBack;
    private LinearLayout settingsPanel;
    private LinearLayout catHubContainer;
    private LinearLayout catHubGrid;
    private LinearLayout catDetailContainer;
    private LinearLayout rowThemePills;
    private LinearLayout rowAccentPills;
    private LinearLayout rowM3Pills;
    private LinearLayout rowStylePills;
    private LinearLayout rowCatTabs;
    private LinearLayout galleryContainer;
    private LinearLayout wxResultsContainer;
    private View viewAccentSwatch;
    private EditText etAccentHex;
    private EditText etWidgetSearch;
    private TextView tvGalleryHdr;
    private TextView btnWidgetSort;
    private SeekBar seekAccentHue;
    private SeekBar seekAccentVal;
    private EditText etGithubUser;
    private EditText etWeatherCity;
    private EditText etHabits;
    private EditText etCdTitle;
    private EditText etCdDate;
    private EditText etCounterLabel;
    private EditText etNotes;
    private EditText etFastfetchHost;
    private TextView btnWxUnit;
    private LinearLayout rowDistroPills;
    private TextView btnScanlines;
    private TextView btnCleanMode;
    private TextView btnAliveMode;
    private TextView btnCavaFft;
    private TextView btnCheckUpdate;
    private UpdateManager.ReleaseInfo pendingRelease;
    private boolean updateScreenShown = false;
    private boolean needsGalleryRefreshOnResume = false;
    private boolean syncingSliders = false;
    private boolean setupOpen = false;
    private boolean browsingCategory = false;
    private int galleryGeneration = 0;
    private int selectedCategory = CAT_ALL;
    private int gallerySortMode = SORT_CATEGORY;
    private List<PreviewItem> cachedGalleryItems = Collections.emptyList();
    private int activeWorldSlot = 0;
    private boolean worldPickerOpen = false;
    private int activeCryptoSlot = 0;
    private boolean cryptoPickerOpen = false;
    private ImageView cryptoMiniPreviewIv;
    private TextView cryptoMiniSubTv;
    private ImageView photoAsciiPreviewIv;
    private Runnable photoSlotRebuild;

    private static final String[] TZ_CYCLE = {
        "UTC", "Europe/London", "Europe/Moscow", "America/New_York", "Asia/Tokyo", "Asia/Dubai"
    };

    private static final int[] ACCENT_PRESETS = {
        0, 0xFF4ADE80, 0xFF22D3EE, 0xFFF43F5E, 0xFFA78BFA, 0xFFFBBF24, 0xFFFF6B00, 0xFF38BDF8
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mainScroll = findViewById(R.id.main_scroll);
        tvStatus = findViewById(R.id.tv_status);
        btnToggleSetup = findViewById(R.id.btn_toggle_setup);
        btnCatBack = findViewById(R.id.btn_cat_back);
        settingsPanel = findViewById(R.id.settings_panel);
        catHubContainer = findViewById(R.id.cat_hub_container);
        catHubGrid = findViewById(R.id.cat_hub_grid);
        catDetailContainer = findViewById(R.id.cat_detail_container);
        rowThemePills = findViewById(R.id.row_theme_pills);
        rowAccentPills = findViewById(R.id.row_accent_pills);
        rowM3Pills = findViewById(R.id.row_m3_pills);
        rowStylePills = findViewById(R.id.row_style_pills);
        rowDistroPills = findViewById(R.id.row_distro_pills);
        rowCatTabs = findViewById(R.id.row_cat_tabs);
        galleryContainer = findViewById(R.id.gallery_container);
        wxResultsContainer = findViewById(R.id.wx_results_container);
        viewAccentSwatch = findViewById(R.id.view_accent_swatch);
        etAccentHex = findViewById(R.id.et_accent_hex);
        etWidgetSearch = findViewById(R.id.et_widget_search);
        tvGalleryHdr = findViewById(R.id.tv_gallery_hdr);
        btnWidgetSort = findViewById(R.id.btn_widget_sort);
        seekAccentHue = findViewById(R.id.seek_accent_hue);
        seekAccentVal = findViewById(R.id.seek_accent_val);
        etGithubUser = findViewById(R.id.et_github_user);
        etWeatherCity = findViewById(R.id.et_weather_city);
        etHabits = findViewById(R.id.et_habits);
        etCdTitle = findViewById(R.id.et_cd_title);
        etCdDate = findViewById(R.id.et_cd_date);
        etCounterLabel = findViewById(R.id.et_counter_label);
        etNotes = findViewById(R.id.et_notes);
        etFastfetchHost = findViewById(R.id.et_ff_handle);
        btnWxUnit = findViewById(R.id.btn_wx_unit);
        btnScanlines = findViewById(R.id.btn_scanlines);
        btnCleanMode = findViewById(R.id.btn_clean_mode);
        btnAliveMode = findViewById(R.id.btn_alive_mode);
        btnCavaFft = findViewById(R.id.btn_cava_fft);
        btnCheckUpdate = findViewById(R.id.btn_check_update);

        loadFields();
        buildOptionPills();
        wireActions();
        renderGallery();
        checkForUpdates(true);
        startCavaIfPinned();

        if (Prefs.getGithubLastSync(this) == 0L || Prefs.getWeatherLastSync(this) == 0L
                || Prefs.getCryptoLastSync(this) == 0L) {
            tvStatus.setText("INITIAL SYNC // GH + WX + MKT...");
            exec.execute(() -> {
                if (Prefs.getGithubLastSync(this) == 0L) {
                    NetClient.fetchGithubContributions(this, Prefs.getGithubUser(this));
                }
                if (Prefs.getWeatherLastSync(this) == 0L) {
                    NetClient.fetchWeather(this);
                }
                if (Prefs.getCryptoLastSync(this) == 0L) {
                    NetClient.fetchCrypto(this);
                }
                ui.post(() -> {
                    tvStatus.setText("WIDGET STUDIO v" + UpdateManager.getCurrentVersion(this) + " · SYNCED");
                    renderGallery();
                    WidgetUpdater.refreshAll(this, false);
                });
            });
        }
    }

    private void startCavaIfPinned() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] cavaIds = mgr.getAppWidgetIds(new ComponentName(this, NowPlayingWidgetProvider.class));
            int[] lnIds = mgr.getAppWidgetIds(new ComponentName(this, LightningWidgetProvider.class));
            if ((cavaIds != null && cavaIds.length > 0) || (lnIds != null && lnIds.length > 0)) {
                android.content.Intent svc = new android.content.Intent(this, CavaService.class);
                svc.setAction(CavaService.ACTION_START);
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
                else startService(svc);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateToggleLabels();
        if (needsGalleryRefreshOnResume) {
            needsGalleryRefreshOnResume = false;
            renderGallery();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (requestCode >= REQ_PICK_PHOTO_BASE && requestCode < REQ_PICK_PHOTO_BASE + Prefs.PHOTO_SLOT_COUNT) {
            final int slot = requestCode - REQ_PICK_PHOTO_BASE;
            Prefs.setPhotoActiveSlot(this, slot);
            tvStatus.setText("IMPORTING GALLERY PIC #" + (slot + 1) + "...");
            exec.execute(() -> {
                boolean ok = PhotoProcessor.importFromUri(this, uri, slot);
                Bitmap preview = ok ? PhotoAsciiWidgetProvider.renderSlot(this, slot, 165, 165, -1) : null;
                if (preview != null) AsciiDraw.applyScanlines(this, preview);
                ui.post(() -> {
                    if (ok) {
                        tvStatus.setText("PHOTO #" + (slot + 1) + " READY");
                        if (photoSlotRebuild != null) photoSlotRebuild.run();
                        if (photoAsciiPreviewIv != null) photoAsciiPreviewIv.setImageBitmap(preview);
                        else renderGallery();
                        WidgetUpdater.refreshAll(this, false);
                    } else {
                        tvStatus.setText("PHOTO IMPORT FAILED");
                        Toast.makeText(this, "Could not decode selected image", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        } else if (requestCode >= REQ_PICK_VIDEO_BASE && requestCode < REQ_PICK_VIDEO_BASE + Prefs.PHOTO_SLOT_COUNT) {
            final int slot = requestCode - REQ_PICK_VIDEO_BASE;
            Prefs.setPhotoActiveSlot(this, slot);
            tvStatus.setText("EXTRACTING VIDEO FRAMES FOR #" + (slot + 1) + "...");
            exec.execute(() -> {
                int frames = PhotoProcessor.importVideoFromUri(this, uri, slot);
                Bitmap preview = frames > 0 ? PhotoAsciiWidgetProvider.renderSlot(this, slot, 165, 165, 0) : null;
                if (preview != null) AsciiDraw.applyScanlines(this, preview);
                ui.post(() -> {
                    if (frames > 0) {
                        tvStatus.setText("VIDEO #" + (slot + 1) + " READY (" + frames + " FRAMES)");
                        if (photoSlotRebuild != null) photoSlotRebuild.run();
                        if (photoAsciiPreviewIv != null) photoAsciiPreviewIv.setImageBitmap(preview);
                        else renderGallery();
                        WidgetUpdater.refreshAll(this, false);
                    } else {
                        tvStatus.setText("VIDEO IMPORT FAILED");
                        Toast.makeText(this, "Could not extract video frames", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1001) {
            updateToggleLabels();
            startCavaIfPinned();
        }
    }

    private void loadFields() {
        etGithubUser.setText(Prefs.getGithubUser(this));
        etWeatherCity.setText(Prefs.getWeatherCity(this));
        String[] h = Prefs.getHabitNames(this);
        etHabits.setText(h[0] + ", " + h[1] + ", " + h[2] + ", " + h[3]);
        etCdTitle.setText(Prefs.getCountdownTitle(this));
        etCdDate.setText(Prefs.getCountdownDate(this));
        etCounterLabel.setText(Prefs.getCounterLabel(this));
        etNotes.setText(Prefs.getNotesText(this));
        etFastfetchHost.setText(Prefs.getFastfetchHost(this));
        updateAccentControls();
        updateToggleLabels();
    }

    private void updateAccentControls() {
        ThemePalette pal = ThemePalette.resolve(this);
        int acc = ThemePalette.getEffectiveAccentRaw(this, pal.isLight);
        boolean isM3 = (Prefs.getAccentSource(this) == Prefs.ACCENT_SRC_M3);
        viewAccentSwatch.setBackgroundColor(acc == 0 ? 0xFFFAFAFA : acc);
        etAccentHex.setText(acc == 0 ? "MONO"
                : (isM3 ? String.format(Locale.US, "M3 #%06X", acc & 0x00FFFFFF)
                        : String.format(Locale.US, "#%06X", acc & 0x00FFFFFF)));
        if (acc != 0) {
            float[] hsv = new float[3];
            Color.colorToHSV(acc, hsv);
            syncingSliders = true;
            seekAccentHue.setProgress(Math.round(hsv[0]));
            seekAccentVal.setProgress(Math.max(15, Math.min(100, Math.round(hsv[2] * 100f))));
            syncingSliders = false;
        }
        applyAccentChrome();
        updateToggleLabels();
    }

    private void applyAccentChrome() {
        ThemePalette pal = ThemePalette.resolve(this);
        int bg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int fg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        int[] btnIds = { R.id.btn_sync_all, R.id.btn_accent_hex, R.id.btn_save_misc, R.id.btn_open_builder };
        for (int id : btnIds) {
            View v = findViewById(id);
            if (v instanceof TextView) {
                v.setBackgroundColor(bg);
                ((TextView) v).setTextColor(fg);
            }
        }
        tvStatus.setTextColor(pal.hasAccent ? pal.accent : 0xFFA1A1AA);
    }

    private void updateToggleLabels() {
        ThemePalette pal = ThemePalette.resolve(this);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;

        btnWxUnit.setText(Prefs.isFahrenheit(this) ? "°F" : "°C");
        boolean crt = Prefs.isScanlines(this);
        btnScanlines.setText("CRT: " + (crt ? "ON" : "OFF"));
        btnScanlines.setBackgroundColor(crt ? onBg : 0xFF1A1A1E);
        btnScanlines.setTextColor(crt ? onFg : 0xFFFAFAFA);

        boolean clean = Prefs.isCleanArt(this);
        btnCleanMode.setText("CLEAN: " + (clean ? "ON" : "OFF"));
        btnCleanMode.setBackgroundColor(clean ? onBg : 0xFF1A1A1E);
        btnCleanMode.setTextColor(clean ? onFg : 0xFFFAFAFA);

        boolean alive = Prefs.isMicroAnimEnabled(this);
        btnAliveMode.setText("ALIVE: " + (alive ? "ON" : "OFF"));
        btnAliveMode.setBackgroundColor(alive ? onBg : 0xFF1A1A1E);
        btnAliveMode.setTextColor(alive ? onFg : 0xFFFAFAFA);

        boolean fftOk = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        btnCavaFft.setText(fftOk ? "CAVA: FFT" : "CAVA: GRANT");
        btnCavaFft.setBackgroundColor(fftOk ? onBg : 0xFF1A1A1E);
        btnCavaFft.setTextColor(fftOk ? onFg : 0xFFFAFAFA);

        if (pendingRelease != null && pendingRelease.hasUpdate) {
            btnCheckUpdate.setText("↓ " + pendingRelease.latestTag);
            btnCheckUpdate.setBackgroundColor(onBg);
            btnCheckUpdate.setTextColor(onFg);
        } else {
            btnCheckUpdate.setText("↻ v" + UpdateManager.getCurrentVersion(this));
            btnCheckUpdate.setBackgroundColor(0xFF1A1A1E);
            btnCheckUpdate.setTextColor(0xFFFAFAFA);
        }
    }

    private void buildOptionPills() {
        rowThemePills.removeAllViews();
        String[] themes = { "AUTO", "OLED", "PAPER", "GLASS" };
        int curTheme = Prefs.getTheme(this);
        for (int i = 0; i < themes.length; i++) {
            final int idx = i;
            rowThemePills.addView(makePill(themes[i], i == curTheme, v -> {
                Prefs.setTheme(this, idx);
                updateAccentControls();
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
            }));
        }

        rowAccentPills.removeAllViews();
        boolean isM3 = (Prefs.getAccentSource(this) == Prefs.ACCENT_SRC_M3);
        int curAcc = Prefs.getAccentColor(this);
        for (int i = 0; i < ACCENT_PRESETS.length; i++) {
            final int preset = ACCENT_PRESETS[i];
            boolean sel = (!isM3 && preset == curAcc);
            TextView sw = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            sw.setLayoutParams(lp);
            sw.setGravity(Gravity.CENTER);
            sw.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            sw.setTextSize(8.5f);
            if (preset == 0) {
                sw.setText("MONO");
                sw.setBackgroundColor(sel ? 0xFFFAFAFA : 0xFF1A1A1E);
                sw.setTextColor(sel ? 0xFF09090B : 0xFFA1A1AA);
            } else {
                sw.setText(sel ? "*" : " ");
                sw.setBackgroundColor(preset);
                sw.setTextColor(0xFF09090B);
            }
            sw.setOnClickListener(v -> {
                Prefs.setAccentColor(this, preset);
                updateAccentControls();
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
            });
            rowAccentPills.addView(sw);
        }

        rowM3Pills.removeAllViews();
        ThemePalette palNow = ThemePalette.resolve(this);
        int m3Slot = Prefs.getAccentM3Slot(this);
        boolean a12 = (android.os.Build.VERSION.SDK_INT >= 31);
        final String[] m3Labels = a12
                ? new String[] { "M3 A1", "M3 A2", "M3 A3" }
                : new String[] { "M3 A1*", "M3 A2*", "M3 A3*" };
        for (int i = 0; i < 3; i++) {
            final int slot = i;
            int dynCol = ThemePalette.getMaterial3Color(this, slot, palNow.isLight);
            boolean sel = (isM3 && m3Slot == slot);
            TextView pill = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            pill.setLayoutParams(lp);
            pill.setGravity(Gravity.CENTER);
            pill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            pill.setTextSize(9f);
            pill.setText((sel ? "* " : "") + m3Labels[slot]);
            pill.setBackgroundColor(sel ? dynCol : 0xFF1A1A1E);
            pill.setTextColor(sel ? 0xFF09090B : dynCol);
            pill.setOnClickListener(v -> {
                Prefs.setAccentMaterial3(this, slot);
                updateAccentControls();
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
                tvStatus.setText("ACCENT // MATERIAL 3 (" + m3Labels[slot] + ")");
            });
            rowM3Pills.addView(pill);
        }

        rowStylePills.removeAllViews();
        String[] styles = { "░▒▓█ SHADE", ".:+*# ASCII", "·∘○● DOTS" };
        int curStyle = Prefs.getAsciiStyle(this);
        for (int i = 0; i < styles.length; i++) {
            final int idx = i;
            rowStylePills.addView(makePill(styles[i], i == curStyle, v -> {
                Prefs.setAsciiStyle(this, idx);
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
            }));
        }

        rowDistroPills.removeAllViews();
        final String[] shortDistros = { "AND", "ARCH", "NIX", "VOID", "GENT", "UBU", "DEB" };
        int curDistro = Math.abs(Prefs.getDistroLogo(this)) % FastfetchWidgetProvider.DISTRO_NAMES.length;
        for (int i = 0; i < FastfetchWidgetProvider.DISTRO_NAMES.length; i++) {
            final int idx = i;
            String lbl = (i < shortDistros.length) ? shortDistros[i] : FastfetchWidgetProvider.DISTRO_NAMES[i];
            TextView pill = makePill(lbl, i == curDistro, v -> {
                Prefs.setDistroLogo(this, idx);
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
            });
            pill.setTextSize(8.5f);
            rowDistroPills.addView(pill);
        }
    }

    private TextView makePill(String label, boolean active, View.OnClickListener click) {
        ThemePalette pal = ThemePalette.resolve(this);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, dp(36), 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(10.5f);
        tv.setText(label);
        tv.setBackgroundColor(active ? onBg : 0xFF1A1A1E);
        tv.setTextColor(active ? onFg : 0xFFA1A1AA);
        tv.setOnClickListener(click);
        return tv;
    }

    private void wireActions() {
        findViewById(R.id.btn_sync_all).setOnClickListener(v -> {
            tvStatus.setText("SYNCING GH + WX + MKT...");
            exec.execute(() -> {
                boolean ghOk = NetClient.fetchGithubContributions(this, Prefs.getGithubUser(this));
                boolean wxOk = NetClient.fetchWeather(this);
                boolean mkOk = NetClient.fetchCrypto(this);
                ui.post(() -> {
                    tvStatus.setText("SYNC: GH=" + (ghOk ? "OK" : "CACHED")
                            + " · WX=" + (wxOk ? "OK" : "CACHED")
                            + " · MKT=" + (mkOk ? "OK" : "CACHED"));
                    renderGallery();
                    WidgetUpdater.refreshAll(this, false);
                });
            });
        });

        findViewById(R.id.btn_gh_sync).setOnClickListener(v -> {
            String u = etGithubUser.getText().toString().trim();
            if (u.isEmpty()) return;
            Prefs.setGithubUser(this, u);
            tvStatus.setText("FETCHING GH // @" + u + "...");
            exec.execute(() -> {
                boolean ok = NetClient.fetchGithubContributions(this, u);
                ui.post(() -> {
                    tvStatus.setText(ok ? "GH SYNCED: @" + u : "GH FETCH FAILED (CHECK NET/USER)");
                    renderGallery();
                    WidgetUpdater.refreshAll(this, false);
                });
            });
        });

        findViewById(R.id.btn_wx_search).setOnClickListener(v -> {
            String q = etWeatherCity.getText().toString().trim();
            if (q.isEmpty()) return;
            tvStatus.setText("SEARCHING CITY: " + q + "...");
            exec.execute(() -> {
                List<NetClient.CityResult> res = NetClient.searchCities(q);
                ui.post(() -> {
                    wxResultsContainer.removeAllViews();
                    if (res.isEmpty()) {
                        tvStatus.setText("NO CITY FOUND");
                        return;
                    }
                    tvStatus.setText("SELECT CITY BELOW:");
                    for (NetClient.CityResult cr : res) {
                        TextView item = new TextView(this);
                        item.setTypeface(Typeface.MONOSPACE);
                        item.setTextSize(12f);
                        item.setTextColor(0xFFFAFAFA);
                        item.setBackgroundColor(0xFF1A1A1E);
                        item.setPadding(dp(12), dp(10), dp(12), dp(10));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        lp.setMargins(0, dp(4), 0, 0);
                        item.setLayoutParams(lp);
                        item.setText("> " + cr.displayName);
                        item.setOnClickListener(c -> {
                            wxResultsContainer.removeAllViews();
                            etWeatherCity.setText(cr.shortName);
                            Prefs.setWeatherLocation(this, cr.shortName, cr.lat, cr.lon);
                            tvStatus.setText("FETCHING WEATHER: " + cr.shortName);
                            exec.execute(() -> {
                                boolean ok = NetClient.fetchWeather(this);
                                ui.post(() -> {
                                    tvStatus.setText(ok ? "WEATHER UPDATED: " + cr.shortName : "WEATHER FETCH FAILED");
                                    renderGallery();
                                    WidgetUpdater.refreshAll(this, false);
                                });
                            });
                        });
                        wxResultsContainer.addView(item);
                    }
                });
            });
        });

        btnWxUnit.setOnClickListener(v -> {
            Prefs.setFahrenheit(this, !Prefs.isFahrenheit(this));
            updateToggleLabels();
            renderGallery();
            WidgetUpdater.refreshAll(this, false);
        });

        btnScanlines.setOnClickListener(v -> {
            Prefs.setScanlines(this, !Prefs.isScanlines(this));
            updateToggleLabels();
            renderGallery();
            WidgetUpdater.refreshAll(this, false);
        });

        btnCleanMode.setOnClickListener(v -> {
            Prefs.setCleanArt(this, !Prefs.isCleanArt(this));
            updateToggleLabels();
            renderGallery();
            WidgetUpdater.refreshAll(this, false);
        });

        btnAliveMode.setOnClickListener(v -> {
            Prefs.setMicroAnimEnabled(this, !Prefs.isMicroAnimEnabled(this));
            updateToggleLabels();
            WidgetUpdater.refreshAll(this, false);
        });

        findViewById(R.id.btn_accent_hex).setOnClickListener(v -> {
            String raw = etAccentHex.getText().toString().trim().toUpperCase(Locale.US);
            if (raw.isEmpty() || "MONO".equals(raw) || "NONE".equals(raw) || "OFF".equals(raw)) {
                Prefs.setAccentColor(this, 0);
                updateAccentControls();
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
                tvStatus.setText("ACCENT // PURE MONO");
                return;
            }
            if (!raw.startsWith("#")) raw = "#" + raw;
            try {
                int parsed = Color.parseColor(raw);
                Prefs.setAccentColor(this, parsed);
                updateAccentControls();
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(this, false);
                tvStatus.setText("ACCENT // " + String.format(Locale.US, "#%06X", parsed & 0x00FFFFFF));
            } catch (IllegalArgumentException e) {
                Toast.makeText(this, "Invalid hex (use #RRGGBB or MONO)", Toast.LENGTH_SHORT).show();
            }
        });

        SeekBar.OnSeekBarChangeListener accentSeek = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser || syncingSliders) return;
                float hue = seekAccentHue.getProgress();
                float val = Math.max(20, seekAccentVal.getProgress()) / 100f;
                int rgb = Color.HSVToColor(new float[] { hue, 0.85f, val });
                Prefs.setAccentColor(MainActivity.this, rgb);
                viewAccentSwatch.setBackgroundColor(rgb);
                etAccentHex.setText(String.format(Locale.US, "#%06X", rgb & 0x00FFFFFF));
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                applyAccentChrome();
                updateToggleLabels();
                buildOptionPills();
                renderGallery();
                WidgetUpdater.refreshAll(MainActivity.this, false);
            }
        };
        seekAccentHue.setOnSeekBarChangeListener(accentSeek);
        seekAccentVal.setOnSeekBarChangeListener(accentSeek);

        btnCavaFft.setOnClickListener(v -> {
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] { android.Manifest.permission.RECORD_AUDIO }, 1001);
            } else {
                android.content.Intent svc = new android.content.Intent(this, CavaService.class);
                svc.setAction(CavaService.ACTION_START);
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
                else startService(svc);
                Toast.makeText(this, "CAVA FFT Engine Active (~22 FPS)", Toast.LENGTH_SHORT).show();
            }
        });

        btnCheckUpdate.setOnClickListener(v -> {
            if (pendingRelease != null && pendingRelease.hasUpdate) {
                UpdateManager.openUpdateScreen(this, pendingRelease);
            } else {
                checkForUpdates(false);
            }
        });

        findViewById(R.id.btn_open_builder).setOnClickListener(v -> {
            needsGalleryRefreshOnResume = true;
            startActivity(new Intent(this, WidgetBuilderActivity.class));
        });

        findViewById(R.id.btn_save_misc).setOnClickListener(v -> {
            String rawHabits = etHabits.getText().toString();
            String[] parts = rawHabits.split(",");
            if (parts.length > 0) Prefs.setHabitNames(this, parts);
            Prefs.setCountdown(this, etCdTitle.getText().toString(), etCdDate.getText().toString().trim());
            Prefs.setCounterLabel(this, etCounterLabel.getText().toString());
            Prefs.setNotesText(this, etNotes.getText().toString());
            Prefs.setFastfetchHost(this, etFastfetchHost.getText().toString());
            tvStatus.setText("SETTINGS & NOTES UPDATED");
            renderGallery();
            WidgetUpdater.refreshAll(this, false);
        });

        if (btnToggleSetup != null) {
            btnToggleSetup.setOnClickListener(v -> toggleSetupPanel(!setupOpen));
        }

        if (btnCatBack != null) {
            btnCatBack.setOnClickListener(v -> showCategoryHub());
        }

        if (btnWidgetSort != null) {
            btnWidgetSort.setText(SORT_LABELS[gallerySortMode]);
            btnWidgetSort.setOnClickListener(v -> {
                gallerySortMode = (gallerySortMode + 1) % SORT_LABELS.length;
                btnWidgetSort.setText(SORT_LABELS[gallerySortMode]);
                applyGalleryFilter();
            });
        }

        if (etWidgetSearch != null) {
            etWidgetSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) { applyGalleryFilter(); }
            });
        }

        buildCategoryHub();
        buildCategoryTabs();
        applyGalleryFilter();
    }

    @Override
    public void onBackPressed() {
        if (setupOpen) {
            toggleSetupPanel(false);
            return;
        }
        String query = etWidgetSearch != null ? etWidgetSearch.getText().toString().trim() : "";
        if (!query.isEmpty() || browsingCategory) {
            showCategoryHub();
            return;
        }
        super.onBackPressed();
    }

    private void toggleSetupPanel(boolean open) {
        setupOpen = open;
        if (settingsPanel != null) {
            settingsPanel.setVisibility(open ? View.VISIBLE : View.GONE);
        }
        if (btnToggleSetup != null) {
            ThemePalette pal = ThemePalette.resolve(this);
            if (open) {
                btnToggleSetup.setBackgroundColor(pal.hasAccent ? pal.accent : 0xFFFAFAFA);
                btnToggleSetup.setTextColor(pal.hasAccent ? pal.accentTextOn : 0xFF09090B);
                btnToggleSetup.setText("CLOSE");
            } else {
                btnToggleSetup.setBackgroundResource(R.drawable.card_mono);
                btnToggleSetup.setTextColor(0xFFFAFAFA);
                btnToggleSetup.setText("SETUP");
            }
        }
        if (open && mainScroll != null) {
            mainScroll.post(() -> mainScroll.smoothScrollTo(0, 0));
        }
    }

    private void openCategory(int cat) {
        selectedCategory = cat;
        browsingCategory = true;
        buildCategoryTabs();
        applyGalleryFilter();
        if (mainScroll != null) {
            mainScroll.post(() -> mainScroll.scrollTo(0, 0));
        }
    }

    private void showCategoryHub() {
        browsingCategory = false;
        selectedCategory = CAT_ALL;
        if (etWidgetSearch != null && etWidgetSearch.getText().length() > 0) {
            etWidgetSearch.setText("");
        }
        buildCategoryHub();
        applyGalleryFilter();
        if (mainScroll != null) {
            mainScroll.post(() -> mainScroll.scrollTo(0, 0));
        }
    }

    private void checkForUpdates(final boolean silent) {
        if (!silent) tvStatus.setText("CHECKING GITHUB RELEASES...");
        exec.execute(() -> {
            UpdateManager.ReleaseInfo info = UpdateManager.checkLatest(this);
            ui.post(() -> {
                pendingRelease = info;
                updateToggleLabels();
                if (info.hasUpdate) {
                    tvStatus.setText("UPDATE AVAILABLE: " + info.latestTag);
                    if (!silent || !updateScreenShown) {
                        updateScreenShown = true;
                        UpdateManager.openUpdateScreen(this, info);
                    }
                } else if (!silent) {
                    tvStatus.setText(info.ok
                            ? ("UP TO DATE: v" + info.currentVersion)
                            : ("UPDATE CHECK: " + info.error));
                }
            });
        });
    }

    private static final class PreviewItem {
        final String title;
        final String sub;
        final Class<?> cls;
        final Bitmap bmp;
        final int dpW;
        final int dpH;
        final int category;
        final int sizeRank;
        PreviewItem(String title, String sub, Class<?> cls, Bitmap bmp, int dpW, int dpH,
                    int category, int sizeRank) {
            this.title = title;
            this.sub = sub;
            this.cls = cls;
            this.bmp = bmp;
            this.dpW = dpW;
            this.dpH = dpH;
            this.category = category;
            this.sizeRank = sizeRank;
        }
    }

    private void renderGallery() {
        final int gen = ++galleryGeneration;
        exec.execute(() -> {
            List<PreviewItem> items = new ArrayList<>(52);
            items.add(new PreviewItem("CUSTOM TUI WIDGET [CONSTRUCTOR · 4×2]", "BLOCKS + ANIM CMATRIX / CAVA / WAVE / STARS", CustomWidgetProvider.class,
                    CustomWidgetProvider.render(this, 320, 150), 320, 150, CAT_STUDIO, 3));
            items.add(new PreviewItem("PHOTO & VIDEO -> ASCII [2×2 / 4×2]", "4 SLOTS · GALLERY PIC OR VIDEO · CLEAN NO-FX DEFAULT", PhotoAsciiWidgetProvider.class,
                    PhotoAsciiWidgetProvider.render(this, 165, 165), 165, 165, CAT_STUDIO, 2));
            items.add(new PreviewItem("LAVAT 1:1 LAMP [2×1 -> 4×3 · ANIM]", "ANGELJUMBO/LAVAT PORT · HALF-BLOCK · -g / -F (TAP)", LavatWidgetProvider.class,
                    LavatWidgetProvider.render(this, 175, 72), 175, 72, CAT_MOTION, 1));
            items.add(new PreviewItem("ASCIIQUARIUM [2×1 -> 4×3 · ANIM]", "FISH · BUBBLES · KELP · OCEAN / ABYSS / CORAL (TAP)", AsciiquariumWidgetProvider.class,
                    AsciiquariumWidgetProvider.render(this, 175, 72), 175, 72, CAT_MOTION, 1));
            items.add(new PreviewItem("PIPES.SH [2×1 -> 4×3 · ANIM]", "GLOWING PIPES · MULTI / ACCENT / DOUBLE (TAP)", PipesWidgetProvider.class,
                    PipesWidgetProvider.render(this, 175, 72), 175, 72, CAT_MOTION, 1));
            items.add(new PreviewItem("SL STEAM TRAIN [2×1 -> 4×3 · ANIM]", "UNIX SL · MONO EXP / LINUX FRT / NIGHT RUN (TAP)", SlTrainWidgetProvider.class,
                    SlTrainWidgetProvider.render(this, 175, 72), 175, 72, CAT_MOTION, 1));
            items.add(new PreviewItem("WAVE // PERLIN 3D TERRAIN [4×2 · ANIM]", "HEIGHT MATRIX (.:-=+*#%@) · RIPPLES / SWELL (TAP)", RippleTerrainWidgetProvider.class,
                    RippleTerrainWidgetProvider.render(this, 320, 140), 320, 140, CAT_MOTION, 3));
            items.add(new PreviewItem("HOLIDAY GARLAND [4×1 · ANIM]", "CHASE / TWINKLE / PULSE · TAP TO CYCLE", XmasGarlandWidgetProvider.class,
                    XmasGarlandWidgetProvider.render(this, 320, 74), 320, 74, CAT_XMAS, 1));
            items.add(new PreviewItem("HOLIDAY TREE [2×2 · ANIM]", "TWINKLING PINE + STAR + GIFTS & SNOW (TAP)", XmasTreeWidgetProvider.class,
                    XmasTreeWidgetProvider.render(this, 165, 165), 165, 165, CAT_XMAS, 2));
            items.add(new PreviewItem("FROST SNOWMAN [2×2 · ANIM]", "WAVING SNOWMAN IN TOP HAT & SCARF (TAP)", SnowmanWidgetProvider.class,
                    SnowmanWidgetProvider.render(this, 165, 165), 165, 165, CAT_XMAS, 2));
            items.add(new PreviewItem("SNOWBALL FIGHT [4×2 · ANIM]", "DUEL & SPLAT-AT-YOU THROWING ANIM (TAP)", SnowballWidgetProvider.class,
                    SnowballWidgetProvider.render(this, 320, 140), 320, 140, CAT_XMAS, 3));
            items.add(new PreviewItem("TUI SYSTEM LOGS [4×2 · LIVE]", "DMESG -W / JOURNALCTL · BAT · NET · RAM", SystemLogsWidgetProvider.class,
                    SystemLogsWidgetProvider.render(this, 320, 142), 320, 142, CAT_SYSTEM, 3));
            items.add(new PreviewItem("ASCII CODER PET [2×2 · ANIM]", "TYPES CODE · SIPS COFFEE · SLEEPS zZz <20% BAT", CoderPetWidgetProvider.class,
                    CoderPetWidgetProvider.render(this, 165, 165), 165, 165, CAT_PETS, 2));
            items.add(new PreviewItem("RETRO CRT TV // 90s-00s [2×2 · ANIM]", "LT-99 TUBE · STATIC / TEST / VHS / TXT / DVD (TAP)", RetroTvWidgetProvider.class,
                    RetroTvWidgetProvider.render(this, 165, 165), 165, 165, CAT_MOTION, 2));
            items.add(new PreviewItem("ASCII PET // NEKO [2×2 · ANIM]", "TAMAGOTCHI CYBER-CAT · TAP FEED OR PLAY", PetWidgetProvider.class,
                    PetWidgetProvider.render(this, 165, 165), 165, 165, CAT_PETS, 2));
            items.add(new PreviewItem("COZY HEARTH // SCENES [2×2 · ANIM]", "FIREPLACE · RAIN · WARP STARS (ACCENT/MONO)", HearthWidgetProvider.class,
                    HearthWidgetProvider.render(this, 165, 165), 165, 165, CAT_MOTION, 2));
            items.add(new PreviewItem("DISK & RAM GAUGE [2×2 / 4×2]", "/DATA STORAGE · RAM · ZRAM/SWAP (TAP MODE)", StorageWidgetProvider.class,
                    StorageWidgetProvider.render(this, 165, 165), 165, 165, CAT_SYSTEM, 2));
            items.add(new PreviewItem("CHRONO // STOPWATCH [2×2 · LIVE]", "HARDWARE SECONDS CHRONOMETER · START/RST", ChronoWidgetProvider.class,
                    ChronoWidgetProvider.render(this, 165, 165), 165, 165, CAT_SYSTEM, 2));
            items.add(new PreviewItem("SINGULARITY // BLACK HOLE [2×2 · ANIM]", "GARGANTUA ACCRETION DISK · MONO/ACCENT", BlackHoleWidgetProvider.class,
                    BlackHoleWidgetProvider.render(this, 165, 165), 165, 165, CAT_MOTION, 2));
            items.add(new PreviewItem("CMATRIX // DIGITAL RAIN [2×2 · ANIM]", "TERMINAL DIGITAL RAIN · MONO/ACCENT", CmatrixWidgetProvider.class,
                    CmatrixWidgetProvider.render(this, 165, 165), 165, 165, CAT_MOTION, 2));
            items.add(new PreviewItem("GOTHIC ASCII EYE [2×2 · ANIM]", "EXCEPTERR/ASCIIEYE PORT · MONO/ACCENT", AsciiEyeWidgetProvider.class,
                    AsciiEyeWidgetProvider.render(this, 165, 165), 165, 165, CAT_MOTION, 2));
            items.add(new PreviewItem("LIGHTNING STRING [4×2 · ANIM]", "ALWAYS-VIBRATING ELECTRIC ARC · AUDIO REACTIVE", LightningWidgetProvider.class,
                    LightningWidgetProvider.render(this, 320, 120), 320, 120, CAT_MOTION, 3));
            items.add(new PreviewItem("ASCII DONUT & 3D [2×2 · ANIM]", "DONUT.C · CUBE · PYRAMID (TAP TO SWAP)", Ascii3dWidgetProvider.class,
                    Ascii3dWidgetProvider.render(this, 165, 165), 165, 165, CAT_MOTION, 2));
            items.add(new PreviewItem("MINI FASTFETCH [4×2 / 4×3]", "7 DISTROS · STORAGE · RAM · BATTERY · SWATCHES", FastfetchWidgetProvider.class,
                    FastfetchWidgetProvider.render(this, 320, 164), 320, 164, CAT_SYSTEM, 3));
            items.add(new PreviewItem("CRYPTO MINI [2×1]", formatCryptoSubtitle(), CryptoCompactWidgetProvider.class,
                    CryptoRenderer.render(this, 175, 72, true), 175, 72, CAT_INFO, 1));
            items.add(new PreviewItem("CRYPTO TICKER [4×2]", formatCryptoSubtitle(), CryptoWidgetProvider.class,
                    CryptoRenderer.render(this, 320, 134, false), 320, 134, CAT_INFO, 3));
            items.add(new PreviewItem("BTOP // HTOP MONITOR [4×2 / 2×2]", "TAP TO CYCLE: CORES · PROCS · BATTERY mA", BtopWidgetProvider.class,
                    BtopWidgetProvider.render(this, 320, 148, false), 320, 148, CAT_SYSTEM, 3));
            items.add(new PreviewItem("ANIME DANCE [2×2 · ANIMATED]", "IDOL · DIVA · MAID · KITSUNE · NEKO (TAP)", AnimeDanceWidgetProvider.class,
                    AnimeDanceWidgetProvider.render(this, 165, 155), 165, 155, CAT_PETS, 2));
            items.add(new PreviewItem("MEME CATS [2×2 · ANIMATED]", "OIIA · MAXWELL · POP CAT · BONGO (TAP)", MemeCatWidgetProvider.class,
                    MemeCatWidgetProvider.render(this, 165, 155), 165, 155, CAT_PETS, 2));
            items.add(new PreviewItem("DISTRO LOGO [2×2]", "TAP WIDGET FOR FASTFETCH COLOR / MONO", DistroLogoWidgetProvider.class,
                    DistroLogoWidgetProvider.render(this, 165, 155), 165, 155, CAT_SYSTEM, 2));
            items.add(new PreviewItem("ASCII BONSAI [2×2 · ANIMATED]", "SWAYING LEAVES · TAP FOR SAKURA COLOR / MONO", BonsaiWidgetProvider.class,
                    BonsaiWidgetProvider.render(this, 165, 165), 165, 165, CAT_PETS, 2));
            items.add(new PreviewItem("CAVA VISUALIZER [4×2 / 2×1]", "ALWAYS-ON ASCII CAVA · TAP TO CYCLE STYLE", NowPlayingWidgetProvider.class,
                    NowPlayingWidgetProvider.render(this, 320, 120), 320, 120, CAT_MOTION, 3));
            items.add(new PreviewItem("NETSTAT & PING [4×2 / 2×2]", "LOCAL IP · VPN/PROXY · TAP PING 1.1.1.1", NetstatWidgetProvider.class,
                    NetstatWidgetProvider.render(this, 320, 138), 320, 138, CAT_SYSTEM, 3));
            items.add(new PreviewItem("ACTION TOGGLE [2×2]", "INTERACTIVE [ON/OFF] TORCH / WI-FI / TERMUX", ToggleWidgetProvider.class,
                    ToggleWidgetProvider.render(this, 170, 158), 170, 158, CAT_SYSTEM, 2));
            items.add(new PreviewItem("GAME OF LIFE [2×2]", "CONWAY ASCII CELLULAR AUTOMATON", LifeWidgetProvider.class,
                    LifeWidgetProvider.render(this, 170, 162), 170, 162, CAT_MOTION, 2));
            items.add(new PreviewItem("ENTROPY & DICE [2×2]", "INTERACTIVE D20 / COIN / HEX32", RngWidgetProvider.class,
                    RngWidgetProvider.render(this, 170, 158), 170, 158, CAT_INFO, 2));
            items.add(new PreviewItem("SYSTEM TELEMETRY 5× [4×2 / 2×2]", "BAT · RAM · DISK · CPU · VOLUME (RESIZABLE)", SystemWidgetProvider.class,
                    SystemWidgetProvider.render(this, 320, 160), 320, 160, CAT_SYSTEM, 3));
            items.add(new PreviewItem("WEATHER MINI [2×1]", "COMPACT ASCII WEATHER PILL", WeatherMiniWidgetProvider.class,
                    WeatherMiniWidgetProvider.render(this, 175, 72), 175, 72, CAT_INFO, 1));
            items.add(new PreviewItem("WEATHER FULL [4×2 / 2×2]", "OPEN-METEO ASCII ART & 12H SPARKLINE", WeatherWidgetProvider.class,
                    WeatherWidgetProvider.render(this, 320, 134), 320, 134, CAT_INFO, 3));
            items.add(new PreviewItem("GITHUB COMPACT [2×1]", "14-WEEK STREAK & COMMITS", GithubCompactWidgetProvider.class,
                    GithubRenderer.render(this, 175, 72, GithubRenderer.MODE_COMPACT), 175, 72, CAT_INFO, 1));
            items.add(new PreviewItem("GITHUB MEDIUM [4×2]", "28-WEEK CALENDAR + STATS", GithubMediumWidgetProvider.class,
                    GithubRenderer.render(this, 320, 136, GithubRenderer.MODE_MEDIUM), 320, 136, CAT_INFO, 3));
            items.add(new PreviewItem("GITHUB FULL YEAR [4×3]", "52-WEEK HEATMAP + MONTHLY CADENCE", GithubLargeWidgetProvider.class,
                    GithubRenderer.render(this, 320, 212, GithubRenderer.MODE_LARGE), 320, 212, CAT_INFO, 4));
            items.add(new PreviewItem("CHRONOS CLOCK [4×2]", "LIVE MONO TIME + DAY/YEAR/ALARM", ClockWidgetProvider.class,
                    ClockWidgetProvider.render(this, 320, 128, true), 320, 128, CAT_INFO, 3));
            items.add(new PreviewItem("WORLD ZONES [4×2 / 2×2]", formatZonesSubtitle(), WorldClockWidgetProvider.class,
                    WorldClockWidgetProvider.render(this, 320, 126), 320, 126, CAT_INFO, 3));
            items.add(new PreviewItem("YEAR DOT-MATRIX [4×2 / 2×2]", "365-DAY MINIMALIST MATRIX GRID", YearDotsWidgetProvider.class,
                    YearDotsWidgetProvider.render(this, 320, 138), 320, 138, CAT_INFO, 3));
            items.add(new PreviewItem("MOON & SOLAR [2×2 / 4×2]", "SHADED ASCII LUNAR PHASE + CYCLE", AstroWidgetProvider.class,
                    AstroWidgetProvider.render(this, 175, 162), 175, 162, CAT_INFO, 2));
            items.add(new PreviewItem("FOCUS POMODORO [2×2]", "INTERACTIVE 25/50/05M TIMER", FocusWidgetProvider.class,
                    FocusWidgetProvider.render(this, 170, 165), 170, 165, CAT_INFO, 2));
            items.add(new PreviewItem("TALLY COUNTER [2×2]", "INTERACTIVE - / 0 / +1 COUNTER", CounterWidgetProvider.class,
                    CounterWidgetProvider.render(this, 170, 162), 170, 162, CAT_INFO, 2));
            items.add(new PreviewItem("HABIT MATRIX [4×2]", "TAP WIDGET ROWS TO CHECK TODAY", HabitWidgetProvider.class,
                    HabitWidgetProvider.render(this, 320, 148), 320, 148, CAT_INFO, 3));
            items.add(new PreviewItem("CALENDAR & COUNTDOWN [4×2 / 2×2]", "MONTHLY ASCII GRID + EVENT T-MINUS", CalendarWidgetProvider.class,
                    CalendarWidgetProvider.render(this, 320, 148), 320, 148, CAT_INFO, 3));
            items.add(new PreviewItem("TERMINAL NOTES [4×2]", "NUMBERED SCRATCHPAD LINES", NoteWidgetProvider.class,
                    NoteWidgetProvider.render(this, 320, 136), 320, 136, CAT_INFO, 3));
            items.add(new PreviewItem("DEV & STOIC QUOTES [4×2]", "TAP [NEXT ->] TO CYCLE QUOTES", QuoteWidgetProvider.class,
                    QuoteWidgetProvider.render(this, 320, 126), 320, 126, CAT_INFO, 3));

            for (PreviewItem it : items) {
                AsciiDraw.applyScanlines(this, it.bmp);
            }

            ui.post(() -> {
                if (gen != galleryGeneration || isFinishing()) return;
                cachedGalleryItems = items;
                buildCategoryHub();
                buildCategoryTabs();
                applyGalleryFilter();
            });
        });
    }

    private void buildCategoryHub() {
        if (catHubGrid == null) return;
        catHubGrid.removeAllViews();

        ThemePalette pal = ThemePalette.resolve(this);
        int acc = pal.hasAccent ? pal.accent : 0xFFFAFAFA;

        int[] counts = new int[CAT_LABELS.length];
        counts[CAT_ALL] = cachedGalleryItems.size();
        for (PreviewItem it : cachedGalleryItems) {
            if (it.category >= 0 && it.category < counts.length) counts[it.category]++;
        }

        // 2-column minimalist grid of the 6 widget categories (CAT_STUDIO..CAT_INFO)
        int[] cats = { CAT_STUDIO, CAT_SYSTEM, CAT_MOTION, CAT_PETS, CAT_XMAS, CAT_INFO };
        for (int i = 0; i < cats.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(8);
            row.setLayoutParams(rlp);

            row.addView(makeCategoryTile(cats[i], i + 1, counts[cats[i]], acc, true));
            if (i + 1 < cats.length) {
                row.addView(makeCategoryTile(cats[i + 1], i + 2, counts[cats[i + 1]], acc, false));
            }
            catHubGrid.addView(row);
        }

        // Compact full-width "ALL WIDGETS" row at bottom of grid
        LinearLayout allRow = new LinearLayout(this);
        allRow.setOrientation(LinearLayout.HORIZONTAL);
        allRow.setGravity(Gravity.CENTER_VERTICAL);
        allRow.setBackgroundResource(R.drawable.card_mono);
        allRow.setPadding(dp(14), dp(13), dp(14), dp(13));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.bottomMargin = dp(2);
        allRow.setLayoutParams(alp);

        TextView tvAll = new TextView(this);
        tvAll.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvAll.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvAll.setTextSize(10.5f);
        tvAll.setTextColor(0xFFE4E4E7);
        tvAll.setText("ALL WIDGETS");
        allRow.addView(tvAll);

        TextView tvAllCnt = new TextView(this);
        tvAllCnt.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvAllCnt.setTextSize(10f);
        tvAllCnt.setTextColor(acc);
        String allTxt = cachedGalleryItems.isEmpty() ? "->" : ("[" + counts[CAT_ALL] + "] ->");
        tvAllCnt.setText(allTxt);
        allRow.addView(tvAllCnt);

        allRow.setOnClickListener(v -> openCategory(CAT_ALL));
        catHubGrid.addView(allRow);
    }

    private View makeCategoryTile(final int cat, int num, int count, int accColor, boolean leftCol) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackgroundResource(R.drawable.card_mono);
        tile.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (leftCol) lp.rightMargin = dp(4);
        else lp.leftMargin = dp(4);
        tile.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvNum = new TextView(this);
        tvNum.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvNum.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvNum.setTextSize(9.2f);
        tvNum.setTextColor(0xFF71717A);
        tvNum.setText(String.format(Locale.US, "%02d", num));
        top.addView(tvNum);

        TextView tvCnt = new TextView(this);
        tvCnt.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCnt.setTextSize(9.4f);
        tvCnt.setTextColor(accColor);
        tvCnt.setText(cachedGalleryItems.isEmpty() ? "->" : ("[" + count + "] ->"));
        top.addView(tvCnt);
        tile.addView(top);

        TextView tvName = new TextView(this);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(12);
        tvName.setLayoutParams(nlp);
        tvName.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvName.setTextSize(11.6f);
        tvName.setTextColor(0xFFFAFAFA);
        tvName.setSingleLine(true);
        tvName.setText(CAT_SHORT[cat]);
        tile.addView(tvName);

        TextView tvSub = new TextView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(3);
        tvSub.setLayoutParams(slp);
        tvSub.setTypeface(Typeface.MONOSPACE);
        tvSub.setTextSize(8.4f);
        tvSub.setTextColor(0xFF71717A);
        tvSub.setSingleLine(true);
        tvSub.setText(CAT_SUBS[cat]);
        tile.addView(tvSub);

        tile.setOnClickListener(v -> openCategory(cat));
        return tile;
    }

    private void buildCategoryTabs() {
        if (rowCatTabs == null) return;
        rowCatTabs.removeAllViews();
        ThemePalette pal = ThemePalette.resolve(this);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;

        int[] counts = new int[CAT_LABELS.length];
        counts[CAT_ALL] = cachedGalleryItems.size();
        for (PreviewItem it : cachedGalleryItems) {
            if (it.category >= 0 && it.category < counts.length) counts[it.category]++;
        }

        for (int i = 0; i < CAT_LABELS.length; i++) {
            final int cat = i;
            boolean active = selectedCategory == cat;
            TextView pill = new TextView(this);
            pill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            pill.setTextSize(8.8f);
            String suffix = cachedGalleryItems.isEmpty() ? "" : (" " + counts[i]);
            pill.setText(CAT_SHORT[i] + suffix);
            pill.setPadding(dp(9), dp(6), dp(9), dp(6));
            pill.setBackgroundColor(active ? onBg : 0xFF141418);
            pill.setTextColor(active ? onFg : 0xFFA1A1AA);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(6), 0);
            pill.setLayoutParams(lp);
            pill.setOnClickListener(v -> openCategory(cat));
            rowCatTabs.addView(pill);
        }
    }

    private void applyGalleryFilter() {
        if (galleryContainer == null) return;
        String query = etWidgetSearch != null
                ? etWidgetSearch.getText().toString().trim().toLowerCase(Locale.US)
                : "";

        boolean showHub = query.isEmpty() && !browsingCategory;
        if (catHubContainer != null) {
            catHubContainer.setVisibility(showHub ? View.VISIBLE : View.GONE);
        }
        if (catDetailContainer != null) {
            catDetailContainer.setVisibility(showHub ? View.GONE : View.VISIBLE);
        }

        photoAsciiPreviewIv = null;
        photoSlotRebuild = null;
        cryptoMiniPreviewIv = null;
        cryptoMiniSubTv = null;
        galleryContainer.removeAllViews();

        if (showHub) {
            return;
        }

        boolean globalSearch = !query.isEmpty() && !browsingCategory;
        int activeCat = globalSearch ? CAT_ALL : selectedCategory;

        List<PreviewItem> filtered = new ArrayList<>();
        for (PreviewItem it : cachedGalleryItems) {
            if (activeCat != CAT_ALL && it.category != activeCat) continue;
            if (!query.isEmpty()) {
                String hay = (it.title + " " + it.sub + " " + CAT_LABELS[it.category]).toLowerCase(Locale.US);
                if (!hay.contains(query)) continue;
            }
            filtered.add(it);
        }

        if (gallerySortMode == SORT_CATEGORY) {
            Collections.sort(filtered, (a, b) -> Integer.compare(a.category, b.category));
        } else if (gallerySortMode == SORT_ALPHA) {
            Collections.sort(filtered, (a, b) -> a.title.compareToIgnoreCase(b.title));
        } else if (gallerySortMode == SORT_SIZE) {
            Collections.sort(filtered, (a, b) -> {
                int c = Integer.compare(a.sizeRank, b.sizeRank);
                return c != 0 ? c : a.title.compareToIgnoreCase(b.title);
            });
        }

        if (tvGalleryHdr != null) {
            if (globalSearch) {
                tvGalleryHdr.setText("SEARCH · " + filtered.size());
            } else {
                tvGalleryHdr.setText(CAT_SHORT[activeCat] + " · " + filtered.size());
            }
        }

        if (filtered.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setTypeface(Typeface.MONOSPACE);
            empty.setTextSize(10.5f);
            empty.setTextColor(0xFF71717A);
            empty.setPadding(dp(4), dp(14), dp(4), dp(14));
            empty.setText(cachedGalleryItems.isEmpty()
                    ? "// LOADING PREVIEWS..."
                    : ("// NO MATCHING WIDGETS FOR \"" + query + "\""));
            galleryContainer.addView(empty);
            return;
        }

        int lastCat = -1;
        for (PreviewItem it : filtered) {
            if (gallerySortMode == SORT_CATEGORY && activeCat == CAT_ALL && it.category != lastCat) {
                lastCat = it.category;
                addCategoryHeader(CAT_LABELS[lastCat]);
            }
            addPreviewCard(it.title, it.sub, it.cls, it.bmp, it.dpW, it.dpH);
        }
    }

    private void addCategoryHeader(String label) {
        ThemePalette pal = ThemePalette.resolve(this);
        TextView hdr = new TextView(this);
        hdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hdr.setTextSize(9.8f);
        hdr.setTextColor(pal.hasAccent ? pal.accent : 0xFFA1A1AA);
        hdr.setText("// [ " + label + " ] -------------------------");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(6), dp(2), dp(8));
        hdr.setLayoutParams(lp);
        galleryContainer.addView(hdr);
    }

    private String formatZonesSubtitle() {
        String[] z = Prefs.getWorldZones(this);
        return z[0] + " · " + z[1] + " · " + z[2] + " · " + z[3];
    }

    private void addPreviewCard(String title, String sub, final Class<?> providerCls,
                                Bitmap previewBmp, int previewDpW, int previewDpH) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card_mono);
        card.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(clp);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvT = new TextView(this);
        tvT.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvT.setTextSize(11.5f);
        tvT.setTextColor(0xFFFAFAFA);
        tvT.setText(title);
        titles.addView(tvT);

        TextView tvS = new TextView(this);
        tvS.setTypeface(Typeface.MONOSPACE);
        tvS.setTextSize(9.5f);
        tvS.setTextColor(0xFF71717A);
        tvS.setText(sub);
        titles.addView(tvS);

        header.addView(titles);

        ThemePalette pal = ThemePalette.resolve(this);
        TextView pinBtn = new TextView(this);
        pinBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        pinBtn.setTextSize(10f);
        pinBtn.setBackgroundColor(pal.hasAccent ? pal.accent : 0xFFFAFAFA);
        pinBtn.setTextColor(pal.hasAccent ? pal.accentTextOn : 0xFF09090B);
        pinBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
        pinBtn.setText("+ PIN");
        pinBtn.setOnClickListener(v -> pinWidget(providerCls));
        header.addView(pinBtn);

        card.addView(header);

        ImageView iv = new ImageView(this);
        iv.setImageBitmap(previewBmp);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setAdjustViewBounds(true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                previewDpW < 220 ? dp(previewDpW) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(10);
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        iv.setLayoutParams(ilp);
        card.addView(iv);

        if (providerCls == CustomWidgetProvider.class) {
            attachInlineCustomControls(card);
        } else if (providerCls == PhotoAsciiWidgetProvider.class) {
            photoAsciiPreviewIv = iv;
            attachInlinePhotoAsciiControls(card, iv);
        } else if (providerCls == ClockWidgetProvider.class) {
            attachInlineClockControls(card, iv);
        } else if (providerCls == WorldClockWidgetProvider.class) {
            attachInlineWorldControls(card, iv, tvS);
        } else if (providerCls == CryptoCompactWidgetProvider.class) {
            cryptoMiniPreviewIv = iv;
            cryptoMiniSubTv = tvS;
        } else if (providerCls == CryptoWidgetProvider.class) {
            attachInlineCryptoControls(card, iv, tvS);
        }

        galleryContainer.addView(card);
    }

    private void launchGalleryPicker(int slot, boolean isVideo) {
        int s = Math.abs(slot) % Prefs.PHOTO_SLOT_COUNT;
        int reqCode = (isVideo ? REQ_PICK_VIDEO_BASE : REQ_PICK_PHOTO_BASE) + s;
        String mime = isVideo ? "video/*" : "image/*";
        Uri mediaUri = isVideo
                ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        try {
            // Direct Gallery app intent rather than File Manager
            Intent galleryPick = new Intent(Intent.ACTION_PICK, mediaUri);
            galleryPick.setType(mime);
            if (galleryPick.resolveActivity(getPackageManager()) != null) {
                startActivityForResult(galleryPick, reqCode);
                return;
            }
        } catch (Throwable ignored) {}

        try {
            Intent photoPicker = new Intent("android.provider.action.PICK_IMAGES");
            photoPicker.setType(mime);
            if (photoPicker.resolveActivity(getPackageManager()) != null) {
                startActivityForResult(photoPicker, reqCode);
                return;
            }
        } catch (Throwable ignored) {}

        try {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType(mime);
            fallback.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(fallback, reqCode);
        } catch (Throwable t) {
            Toast.makeText(this, "No gallery app available", Toast.LENGTH_SHORT).show();
        }
    }

    private void attachInlineCustomControls(LinearLayout card) {
        TextView btnEdit = makeInlineBtn("EDIT IN WIDGET CONSTRUCTOR ->", true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        lp.topMargin = dp(8);
        btnEdit.setLayoutParams(lp);
        btnEdit.setOnClickListener(v -> {
            needsGalleryRefreshOnResume = true;
            startActivity(new Intent(this, WidgetBuilderActivity.class));
        });
        card.addView(btnEdit);
    }

    private void attachInlinePhotoAsciiControls(LinearLayout card, ImageView previewIv) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(8);
        wrap.setLayoutParams(wlp);

        LinearLayout rSlots = new LinearLayout(this);
        rSlots.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r1lp.topMargin = dp(5);
        r1.setLayoutParams(r1lp);
        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = dp(5);
        r2.setLayoutParams(r2lp);
        LinearLayout r3 = new LinearLayout(this);
        r3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r3lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r3lp.topMargin = dp(5);
        r3.setLayoutParams(r3lp);

        wrap.addView(rSlots);
        wrap.addView(r1);
        wrap.addView(r2);
        wrap.addView(r3);

        Runnable refresh = () -> exec.execute(() -> {
            int slot = Prefs.getPhotoActiveSlot(this);
            int frameIdx = PhotoProcessor.isVideoSlot(this, slot) ? 0 : -1;
            Bitmap b = PhotoAsciiWidgetProvider.renderSlot(this, slot, 165, 165, frameIdx);
            AsciiDraw.applyScanlines(this, b);
            ui.post(() -> previewIv.setImageBitmap(b));
            WidgetUpdater.refreshAll(this, false);
        });

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            rSlots.removeAllViews();
            r1.removeAllViews();
            r2.removeAllViews();
            r3.removeAllViews();

            int activeSlot = Prefs.getPhotoActiveSlot(this);
            for (int i = 0; i < Prefs.PHOTO_SLOT_COUNT; i++) {
                final int sIdx = i;
                boolean isVid = PhotoProcessor.isVideoSlot(this, sIdx);
                boolean has = PhotoProcessor.hasCustomPhoto(this, sIdx);
                String lbl = isVid ? ("V#" + (sIdx + 1)) : ("#" + (sIdx + 1) + (has ? "*" : ""));
                TextView sb = makeInlineBtn(lbl, sIdx == activeSlot);
                sb.setTextSize(8.5f);
                sb.setOnClickListener(v -> {
                    Prefs.setPhotoActiveSlot(this, sIdx);
                    rebuild[0].run();
                    refresh.run();
                });
                rSlots.addView(sb);
            }

            boolean hasCustom = PhotoProcessor.hasCustomPhoto(this, activeSlot);
            TextView bPickPhoto = makeInlineBtn("+ PHOTO", true);
            bPickPhoto.setTextSize(8.4f);
            bPickPhoto.setOnClickListener(v -> launchGalleryPicker(activeSlot, false));
            TextView bPickVideo = makeInlineBtn("+ VIDEO", true);
            bPickVideo.setTextSize(8.4f);
            bPickVideo.setOnClickListener(v -> launchGalleryPicker(activeSlot, true));
            TextView bReset = makeInlineBtn(hasCustom ? "CLEAR" : "DEMO", !hasCustom);
            bReset.setTextSize(8.4f);
            bReset.setOnClickListener(v -> {
                PhotoProcessor.clearPhoto(this, activeSlot);
                rebuild[0].run();
                refresh.run();
            });
            r1.addView(bPickPhoto);
            r1.addView(bPickVideo);
            r1.addView(bReset);

            int mode = Prefs.getPhotoAsciiMode(this);
            String[] mLbls = { "1:1 COLOR", "MONO", "ACCENT" };
            for (int i = 0; i < 3; i++) {
                final int mVal = i;
                TextView mb = makeInlineBtn(mLbls[i], mode == mVal);
                mb.setTextSize(8.4f);
                mb.setOnClickListener(v -> {
                    Prefs.setPhotoAsciiMode(this, mVal);
                    rebuild[0].run();
                    refresh.run();
                });
                r2.addView(mb);
            }

            int dens = Prefs.getPhotoAsciiDensity(this);
            int ctr = Prefs.getPhotoAsciiContrast(this);
            int fx = Prefs.getPhotoAsciiFx(this);
            String[] dLbls = { "DENS:STD", "DENS:HI", "DENS:MAX" };
            String[] cLbls = { "CTR:NRM", "CTR:HI", "CTR:BST" };
            TextView bd = makeInlineBtn(dLbls[dens], false);
            bd.setTextSize(8.1f);
            bd.setOnClickListener(v -> {
                Prefs.setPhotoAsciiDensity(this, (dens + 1) % 3);
                rebuild[0].run();
                refresh.run();
            });
            TextView bc = makeInlineBtn(cLbls[ctr], false);
            bc.setTextSize(8.1f);
            bc.setOnClickListener(v -> {
                Prefs.setPhotoAsciiContrast(this, (ctr + 1) % 3);
                rebuild[0].run();
                refresh.run();
            });
            TextView bfx = makeInlineBtn(fx == Prefs.PHOTO_FX_STARS ? "FX:STARS" : "FX:NONE", fx == Prefs.PHOTO_FX_STARS);
            bfx.setTextSize(8.1f);
            bfx.setOnClickListener(v -> {
                Prefs.setPhotoAsciiFx(this, fx == Prefs.PHOTO_FX_NONE ? Prefs.PHOTO_FX_STARS : Prefs.PHOTO_FX_NONE);
                rebuild[0].run();
                refresh.run();
            });
            r3.addView(bd);
            r3.addView(bc);
            r3.addView(bfx);
        };
        photoSlotRebuild = rebuild[0];
        rebuild[0].run();
        card.addView(wrap);
    }

    private void attachInlineClockControls(LinearLayout card, ImageView previewIv) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(8);
        bar.setLayoutParams(blp);

        TextView btnFmt = makeInlineBtn("", false);
        TextView btnTz2 = makeInlineBtn("", false);
        Runnable syncLabels = () -> {
            btnFmt.setText("FORMAT: " + (Prefs.isClock24h(this) ? "24H" : "12H"));
            String tz = Prefs.getClockTz2(this);
            String shortTz = tz.contains("/") ? tz.substring(tz.indexOf('/') + 1).toUpperCase(Locale.US) : tz;
            btnTz2.setText("TZ2: " + shortTz);
        };
        syncLabels.run();

        Runnable refreshClock = () -> exec.execute(() -> {
            Bitmap b = ClockWidgetProvider.render(this, 320, 128, true);
            AsciiDraw.applyScanlines(this, b);
            ui.post(() -> previewIv.setImageBitmap(b));
            WidgetUpdater.refreshAll(this, false);
        });

        btnFmt.setOnClickListener(v -> {
            Prefs.setClock24h(this, !Prefs.isClock24h(this));
            syncLabels.run();
            refreshClock.run();
        });
        btnTz2.setOnClickListener(v -> {
            String cur = Prefs.getClockTz2(this);
            int idx = 0;
            for (int i = 0; i < TZ_CYCLE.length; i++) {
                if (TZ_CYCLE[i].equals(cur)) { idx = i; break; }
            }
            Prefs.setClockTz2(this, TZ_CYCLE[(idx + 1) % TZ_CYCLE.length]);
            syncLabels.run();
            refreshClock.run();
        });

        bar.addView(btnFmt);
        bar.addView(btnTz2);
        card.addView(bar);
    }

    private void attachInlineWorldControls(LinearLayout card, ImageView previewIv, TextView subTv) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(8);
        wrap.setLayoutParams(wlp);

        LinearLayout slotBar = new LinearLayout(this);
        slotBar.setOrientation(LinearLayout.HORIZONTAL);
        wrap.addView(slotBar);

        LinearLayout catalogBox = new LinearLayout(this);
        catalogBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(6);
        catalogBox.setLayoutParams(clp);
        catalogBox.setVisibility(worldPickerOpen ? View.VISIBLE : View.GONE);
        wrap.addView(catalogBox);

        Runnable refreshWorld = () -> exec.execute(() -> {
            Bitmap b = WorldClockWidgetProvider.render(this, 320, 126);
            AsciiDraw.applyScanlines(this, b);
            ui.post(() -> {
                previewIv.setImageBitmap(b);
                subTv.setText(formatZonesSubtitle());
            });
            WidgetUpdater.refreshAll(this, false);
        });

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            ThemePalette pal = ThemePalette.resolve(this);
            int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
            int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
            String[] curZones = Prefs.getWorldZones(this);

            slotBar.removeAllViews();
            for (int i = 0; i < 4; i++) {
                final int slot = i;
                boolean editing = worldPickerOpen && (slot == activeWorldSlot);
                TextView sb = makeInlineBtn((i + 1) + ":" + curZones[i], editing);
                sb.setTextSize(8.5f);
                sb.setOnClickListener(v -> {
                    activeWorldSlot = slot;
                    worldPickerOpen = true;
                    catalogBox.setVisibility(View.VISIBLE);
                    rebuild[0].run();
                });
                slotBar.addView(sb);
            }

            TextView btnToggleOpen = makeInlineBtn(worldPickerOpen ? "DONE" : "CITIES", worldPickerOpen);
            btnToggleOpen.setTextSize(8.5f);
            btnToggleOpen.setOnClickListener(v -> {
                worldPickerOpen = !worldPickerOpen;
                catalogBox.setVisibility(worldPickerOpen ? View.VISIBLE : View.GONE);
                rebuild[0].run();
            });
            slotBar.addView(btnToggleOpen);

            catalogBox.removeAllViews();
            if (worldPickerOpen) {
                TextView hint = new TextView(this);
                hint.setTypeface(Typeface.MONOSPACE);
                hint.setTextSize(8.5f);
                hint.setTextColor(pal.inkSecondary);
                hint.setText("TAP CITY FOR SLOT #" + (activeWorldSlot + 1) + " (" + curZones[activeWorldSlot] + "):");
                hint.setPadding(dp(2), dp(2), dp(2), dp(4));
                catalogBox.addView(hint);

                String[][] cat = WorldClockWidgetProvider.CITY_CATALOG;
                int cols = 4;
                for (int r = 0; r < cat.length; r += cols) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = dp(4);
                    row.setLayoutParams(rlp);
                    for (int col = 0; col < cols; col++) {
                        int idx = r + col;
                        if (idx >= cat.length) {
                            View spacer = new View(this);
                            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, dp(28), 1f));
                            row.addView(spacer);
                            continue;
                        }
                        final String code = cat[idx][0];
                        boolean inUse = false;
                        for (String z : curZones) {
                            if (z.equals(code)) { inUse = true; break; }
                        }
                        TextView cb = makeInlineBtn(code, inUse);
                        cb.setTextSize(8.8f);
                        cb.setBackgroundColor(inUse ? onBg : 0xFF1A1A1E);
                        cb.setTextColor(inUse ? onFg : 0xFFD4D4D8);
                        cb.setOnClickListener(v -> {
                            String[] next = Prefs.getWorldZones(this);
                            next[activeWorldSlot] = code;
                            Prefs.setWorldZones(this, next);
                            activeWorldSlot = (activeWorldSlot + 1) % 4;
                            rebuild[0].run();
                            refreshWorld.run();
                        });
                        row.addView(cb);
                    }
                    catalogBox.addView(row);
                }

                TextView btn24h = makeInlineBtn("TIME FORMAT: " + (Prefs.isClock24h(this) ? "24H" : "12H"), false);
                btn24h.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(30)));
                btn24h.setOnClickListener(v -> {
                    Prefs.setClock24h(this, !Prefs.isClock24h(this));
                    rebuild[0].run();
                    refreshWorld.run();
                });
                catalogBox.addView(btn24h);
            }
        };
        rebuild[0].run();
        card.addView(wrap);
    }

    private String formatCryptoSubtitle() {
        String[] s = Prefs.getCryptoSlots(this);
        String q = Prefs.getCryptoQuoteCurrency(this);
        return s[0] + " · " + s[1] + " · " + s[2] + " · " + s[3] + " (" + q + ")";
    }

    private void attachInlineCryptoControls(LinearLayout card, ImageView previewIv, TextView subTv) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(8);
        wrap.setLayoutParams(wlp);

        LinearLayout slotBar = new LinearLayout(this);
        slotBar.setOrientation(LinearLayout.HORIZONTAL);
        wrap.addView(slotBar);

        LinearLayout catalogBox = new LinearLayout(this);
        catalogBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(6);
        catalogBox.setLayoutParams(clp);
        catalogBox.setVisibility(cryptoPickerOpen ? View.VISIBLE : View.GONE);
        wrap.addView(catalogBox);

        final int myGen = galleryGeneration;
        Runnable refreshCrypto = () -> exec.execute(() -> {
            Bitmap bFull = CryptoRenderer.render(this, 320, 134, false);
            Bitmap bMini = CryptoRenderer.render(this, 175, 72, true);
            AsciiDraw.applyScanlines(this, bFull);
            AsciiDraw.applyScanlines(this, bMini);
            String sub = formatCryptoSubtitle();
            ui.post(() -> {
                if (myGen == galleryGeneration) {
                    previewIv.setImageBitmap(bFull);
                    subTv.setText(sub);
                    if (cryptoMiniPreviewIv != null) cryptoMiniPreviewIv.setImageBitmap(bMini);
                    if (cryptoMiniSubTv != null) cryptoMiniSubTv.setText(sub);
                }
            });
            WidgetUpdater.refreshAll(this, false);
            if (NetClient.fetchCrypto(this)) {
                Bitmap bFullLive = CryptoRenderer.render(this, 320, 134, false);
                Bitmap bMiniLive = CryptoRenderer.render(this, 175, 72, true);
                AsciiDraw.applyScanlines(this, bFullLive);
                AsciiDraw.applyScanlines(this, bMiniLive);
                ui.post(() -> {
                    if (myGen == galleryGeneration) {
                        previewIv.setImageBitmap(bFullLive);
                        if (cryptoMiniPreviewIv != null) cryptoMiniPreviewIv.setImageBitmap(bMiniLive);
                    }
                });
                WidgetUpdater.refreshAll(this, false);
            }
        });

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            ThemePalette pal = ThemePalette.resolve(this);
            int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
            int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
            String[] curSlots = Prefs.getCryptoSlots(this);
            String curQuote = Prefs.getCryptoQuoteCurrency(this);

            slotBar.removeAllViews();
            for (int i = 0; i < 4; i++) {
                final int slot = i;
                boolean editing = cryptoPickerOpen && (slot == activeCryptoSlot);
                String lbl = curSlots[i].length() > 7 ? curSlots[i].substring(0, 7) : curSlots[i];
                TextView sb = makeInlineBtn((i + 1) + ":" + lbl, editing);
                sb.setTextSize(8.0f);
                sb.setOnClickListener(v -> {
                    activeCryptoSlot = slot;
                    cryptoPickerOpen = true;
                    catalogBox.setVisibility(View.VISIBLE);
                    rebuild[0].run();
                });
                slotBar.addView(sb);
            }

            TextView btnToggleOpen = makeInlineBtn(cryptoPickerOpen ? "DONE" : "CURRENCIES", cryptoPickerOpen);
            btnToggleOpen.setTextSize(7.8f);
            btnToggleOpen.setOnClickListener(v -> {
                cryptoPickerOpen = !cryptoPickerOpen;
                catalogBox.setVisibility(cryptoPickerOpen ? View.VISIBLE : View.GONE);
                rebuild[0].run();
            });
            slotBar.addView(btnToggleOpen);

            catalogBox.removeAllViews();
            if (cryptoPickerOpen) {
                TextView hint = new TextView(this);
                hint.setTypeface(Typeface.MONOSPACE);
                hint.setTextSize(8.5f);
                hint.setTextColor(pal.inkSecondary);
                hint.setText("TAP ASSET FOR SLOT #" + (activeCryptoSlot + 1) + " (" + curSlots[activeCryptoSlot] + "):");
                hint.setPadding(dp(2), dp(2), dp(2), dp(4));
                catalogBox.addView(hint);

                NetClient.CurrencyDef[] cat = NetClient.CURRENCY_CATALOG;
                int cols = 4;
                for (int r = 0; r < cat.length; r += cols) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = dp(4);
                    row.setLayoutParams(rlp);
                    for (int col = 0; col < cols; col++) {
                        int idx = r + col;
                        if (idx >= cat.length) {
                            View spacer = new View(this);
                            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, dp(28), 1f));
                            row.addView(spacer);
                            continue;
                        }
                        final String code = cat[idx].code;
                        boolean inUse = false;
                        for (String z : curSlots) {
                            if (z.equalsIgnoreCase(code)) { inUse = true; break; }
                        }
                        TextView cb = makeInlineBtn(code, inUse);
                        cb.setTextSize(8.2f);
                        cb.setBackgroundColor(inUse ? onBg : 0xFF1A1A1E);
                        cb.setTextColor(inUse ? onFg : 0xFFD4D4D8);
                        cb.setOnClickListener(v -> {
                            String[] next = Prefs.getCryptoSlots(this);
                            next[activeCryptoSlot] = code;
                            Prefs.setCryptoSlots(this, next);
                            NetClient.invalidateCryptoCache();
                            activeCryptoSlot = (activeCryptoSlot + 1) % 4;
                            rebuild[0].run();
                            refreshCrypto.run();
                        });
                        row.addView(cb);
                    }
                    catalogBox.addView(row);
                }

                // Crypto quote currency bar (USD / RUB / EUR) + manual SYNC
                LinearLayout quoteRow = new LinearLayout(this);
                quoteRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                qlp.topMargin = dp(2);
                quoteRow.setLayoutParams(qlp);
                String[] quotes = { "USD", "RUB", "EUR" };
                String[] quoteTags = { "CRYPTO: $", "CRYPTO: ₽", "CRYPTO: €" };
                for (int q = 0; q < quotes.length; q++) {
                    final String qCode = quotes[q];
                    boolean activeQ = qCode.equalsIgnoreCase(curQuote);
                    TextView qb = makeInlineBtn(quoteTags[q], activeQ);
                    qb.setTextSize(8.2f);
                    qb.setOnClickListener(v -> {
                        Prefs.setCryptoQuoteCurrency(this, qCode);
                        NetClient.invalidateCryptoCache();
                        rebuild[0].run();
                        refreshCrypto.run();
                    });
                    quoteRow.addView(qb);
                }
                TextView btnSync = makeInlineBtn("SYNC", false);
                btnSync.setTextSize(8.2f);
                btnSync.setOnClickListener(v -> {
                    NetClient.invalidateCryptoCache();
                    refreshCrypto.run();
                    Toast.makeText(this, "Syncing rates...", Toast.LENGTH_SHORT).show();
                });
                quoteRow.addView(btnSync);
                catalogBox.addView(quoteRow);
            }
        };
        rebuild[0].run();
        card.addView(wrap);
    }

    private TextView makeInlineBtn(String text, boolean active) {
        ThemePalette pal = ThemePalette.resolve(this);
        int onBg = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int onFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setTextSize(9.2f);
        tv.setText(text);
        tv.setBackgroundColor(active ? onBg : 0xFF1A1A1E);
        tv.setTextColor(active ? onFg : 0xFFD4D4D8);
        return tv;
    }

    private void pinWidget(Class<?> providerCls) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
                ComponentName cn = new ComponentName(this, providerCls);
                boolean sent = mgr.requestPinAppWidget(cn, null, null);
                if (!sent) {
                    Toast.makeText(this, "Hold Home Screen -> Widgets -> MONO//ASCII", Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "Hold Home Screen -> Widgets -> MONO//ASCII", Toast.LENGTH_LONG).show();
            }
        } catch (Throwable ignored) {
            Toast.makeText(this, "Hold Home Screen -> Widgets -> MONO//ASCII", Toast.LENGTH_LONG).show();
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
