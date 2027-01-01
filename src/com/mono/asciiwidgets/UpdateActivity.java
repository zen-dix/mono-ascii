package com.mono.asciiwidgets;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import java.util.Locale;

/**
 * Full-screen terminal OTA update prompt displayed automatically when a newer
 * release exists on GitHub Releases (sajfullaevamir83-del/mono-ascii).
 */
public class UpdateActivity extends Activity {

    public static final String EXTRA_CUR_VER = "cur_ver";
    public static final String EXTRA_NEW_TAG = "new_tag";
    public static final String EXTRA_APK_URL = "apk_url";
    public static final String EXTRA_APK_NAME = "apk_name";
    public static final String EXTRA_APK_SIZE = "apk_size";
    public static final String EXTRA_HTML_URL = "html_url";
    public static final String EXTRA_NOTES = "notes";

    private static final String BANNER =
            " _   _ ____  ____    _  _____ _____\n"
          + "| | | |  _ \\|  _ \\  / \\|_   _| ____|\n"
          + "| | | | |_) | | | |/ _ \\ | | |  _|\n"
          + "| |_| |  __/| |_| / ___ \\| | | |___\n"
          + " \\___/|_|   |____/_/   \\_\\_| |_____|";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_update);

        View root = findViewById(R.id.update_root);
        ThemePalette pal = ThemePalette.resolve(this);
        root.setBackgroundColor(pal.bg);

        Intent in = getIntent();
        String curVer = in.getStringExtra(EXTRA_CUR_VER);
        String newTag = in.getStringExtra(EXTRA_NEW_TAG);
        String apkUrl = in.getStringExtra(EXTRA_APK_URL);
        String apkName = in.getStringExtra(EXTRA_APK_NAME);
        long apkSize = in.getLongExtra(EXTRA_APK_SIZE, 0L);
        String htmlUrl = in.getStringExtra(EXTRA_HTML_URL);
        String notes = in.getStringExtra(EXTRA_NOTES);

        if (curVer == null || curVer.isEmpty()) curVer = UpdateManager.getCurrentVersion(this);
        if (newTag == null || newTag.isEmpty()) newTag = "LATEST";
        if (apkName == null || apkName.isEmpty()) apkName = "mono-ascii-widgets-" + newTag + ".apk";

        TextView tvTop = findViewById(R.id.upd_top_tag);
        TextView tvBanner = findViewById(R.id.upd_ascii_banner);
        TextView tvVer = findViewById(R.id.upd_ver_line);
        TextView tvFile = findViewById(R.id.upd_file_info);
        TextView tvNotes = findViewById(R.id.upd_notes);
        TextView btnInstall = findViewById(R.id.btn_upd_install);
        TextView btnRel = findViewById(R.id.btn_upd_releases);
        TextView btnLater = findViewById(R.id.btn_upd_later);
        tvVer.setTextColor(pal.inkPrimary);
        tvFile.setTextColor(pal.inkSecondary);
        tvNotes.setTextColor(pal.inkSecondary);

        int accent = pal.hasAccent ? pal.accent : 0xFFFAFAFA;
        int accentFg = pal.hasAccent ? pal.accentTextOn : 0xFF09090B;

        tvTop.setTextColor(accent);
        tvBanner.setText(BANNER);
        tvBanner.setTextColor(accent);
        tvVer.setText("v" + curVer + "  ───>  " + newTag);

        String sizeTxt = apkSize > 0 ? String.format(Locale.US, " · %.0f KB", apkSize / 1024.0) : "";
        tvFile.setText("PKG: " + apkName + sizeTxt);

        tvNotes.setText((notes != null && !notes.trim().isEmpty())
                ? notes.trim()
                : "> New MONO//ASCII release (" + newTag + ") is ready.\n"
                  + "> Tap DOWNLOAD & INSTALL below to fetch the signed APK cleanly.");

        btnInstall.setBackgroundColor(accent);
        btnInstall.setTextColor(accentFg);

        final String directTarget = (apkUrl != null && apkUrl.startsWith("https://"))
                ? apkUrl
                : ((htmlUrl != null && htmlUrl.startsWith("https://")) ? htmlUrl : UpdateManager.RELEASES_PAGE);
        final String relTarget = (htmlUrl != null && htmlUrl.startsWith("https://"))
                ? htmlUrl : UpdateManager.RELEASES_PAGE;

        btnInstall.setOnClickListener(v -> {
            openUrl(directTarget);
            finish();
        });
        btnRel.setOnClickListener(v -> openUrl(relTarget));
        btnLater.setOnClickListener(v -> finish());
    }

    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) {}
    }
}
