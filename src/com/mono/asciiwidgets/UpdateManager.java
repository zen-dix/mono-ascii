package com.mono.asciiwidgets;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class UpdateManager {

    public static final String REPO = "sajfullaevamir83-del/mono-ascii";
    private static final String RELEASES_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";

    public static final class ReleaseInfo {
        public final boolean ok;
        public final boolean hasUpdate;
        public final String currentVersion;
        public final String latestTag;
        public final String apkUrl;
        public final String apkName;
        public final long apkSize;
        public final String htmlUrl;
        public final String releaseNotes;
        public final String error;

        ReleaseInfo(boolean ok, boolean hasUpdate, String currentVersion, String latestTag,
                    String apkUrl, String apkName, long apkSize, String htmlUrl,
                    String releaseNotes, String error) {
            this.ok = ok;
            this.hasUpdate = hasUpdate;
            this.currentVersion = currentVersion;
            this.latestTag = latestTag;
            this.apkUrl = apkUrl;
            this.apkName = apkName;
            this.apkSize = apkSize;
            this.htmlUrl = htmlUrl;
            this.releaseNotes = releaseNotes == null ? "" : releaseNotes;
            this.error = error;
        }
    }

    public static String getCurrentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "2.6";
        } catch (Throwable t) {
            return "2.6";
        }
    }

    public static ReleaseInfo checkLatest(Context ctx) {
        String cur = getCurrentVersion(ctx);
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(RELEASES_API).openConnection();
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(9000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "MonoAsciiWidgets/" + cur);
            int code = conn.getResponseCode();
            if (code == 404) {
                return new ReleaseInfo(true, false, cur, cur, "", "", 0L, RELEASES_PAGE, "", "No GitHub releases yet");
            }
            if (code < 200 || code >= 300) {
                return new ReleaseInfo(false, false, cur, cur, "", "", 0L, RELEASES_PAGE, "", "HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            JSONObject rel = new JSONObject(sb.toString());
            String tag = rel.optString("tag_name", "").trim();
            String htmlUrl = rel.optString("html_url", RELEASES_PAGE);
            String notes = rel.optString("body", "").trim();
            String apkUrl = "";
            String apkName = "mono-ascii-widgets-" + (tag.isEmpty() ? "latest" : tag) + ".apk";
            long apkSize = 0L;

            JSONArray assets = rel.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    String name = a.optString("name", "");
                    if (name.toLowerCase().endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url", "");
                        apkName = name;
                        apkSize = a.optLong("size", 0L);
                        break;
                    }
                }
            }
            boolean newer = isNewerVersion(tag, cur) && (!apkUrl.isEmpty() || !htmlUrl.isEmpty());
            return new ReleaseInfo(true, newer, cur, tag.isEmpty() ? cur : tag, apkUrl, apkName, apkSize, htmlUrl, notes, "");
        } catch (Throwable t) {
            return new ReleaseInfo(false, false, cur, cur, "", "", 0L, RELEASES_PAGE, "",
                    t.getMessage() != null ? t.getMessage() : "Network error");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean isNewerVersion(String remoteTag, String localVer) {
        int[] r = parseSemver(remoteTag);
        int[] l = parseSemver(localVer);
        for (int i = 0; i < 3; i++) {
            if (r[i] > l[i]) return true;
            if (r[i] < l[i]) return false;
        }
        return false;
    }

    private static int[] parseSemver(String raw) {
        int[] out = { 0, 0, 0 };
        if (raw == null) return out;
        String clean = raw.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        int dash = clean.indexOf('-');
        if (dash > 0) clean = clean.substring(0, dash);
        String[] parts = clean.split("\\.");
        for (int i = 0; i < 3 && i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (Throwable ignored) {}
        }
        return out;
    }

    public static void openUpdateScreen(Context ctx, ReleaseInfo info) {
        if (ctx == null || info == null) return;
        try {
            Intent i = new Intent(ctx, UpdateActivity.class);
            if (!(ctx instanceof android.app.Activity)) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            i.putExtra(UpdateActivity.EXTRA_CUR_VER, info.currentVersion);
            i.putExtra(UpdateActivity.EXTRA_NEW_TAG, info.latestTag);
            i.putExtra(UpdateActivity.EXTRA_APK_URL, info.apkUrl);
            i.putExtra(UpdateActivity.EXTRA_APK_NAME, info.apkName);
            i.putExtra(UpdateActivity.EXTRA_APK_SIZE, info.apkSize);
            i.putExtra(UpdateActivity.EXTRA_HTML_URL, info.htmlUrl);
            i.putExtra(UpdateActivity.EXTRA_NOTES, info.releaseNotes);
            ctx.startActivity(i);
        } catch (Throwable t) {
            openReleaseInBrowser(ctx, info);
        }
    }

    public static void openReleaseInBrowser(Context ctx, ReleaseInfo info) {
        try {
            String target = RELEASES_PAGE;
            if (info != null) {
                if (info.apkUrl != null && info.apkUrl.startsWith("https://")) {
                    target = info.apkUrl;
                } else if (info.htmlUrl != null && info.htmlUrl.startsWith("https://")) {
                    target = info.htmlUrl;
                }
            }
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(target));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {}
    }
}
