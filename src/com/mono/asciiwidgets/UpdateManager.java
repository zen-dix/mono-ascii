package com.mono.asciiwidgets;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Environment;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class UpdateManager {

    public static final String REPO = "zen-dix/mono-ascii";
    private static final String RELEASES_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";

    public static final class ReleaseInfo {
        public final boolean ok;
        public final boolean hasUpdate;
        public final String currentVersion;
        public final String latestTag;
        public final String apkUrl;
        public final String apkName;
        public final String htmlUrl;
        public final String error;

        ReleaseInfo(boolean ok, boolean hasUpdate, String currentVersion, String latestTag,
                    String apkUrl, String apkName, String htmlUrl, String error) {
            this.ok = ok;
            this.hasUpdate = hasUpdate;
            this.currentVersion = currentVersion;
            this.latestTag = latestTag;
            this.apkUrl = apkUrl;
            this.apkName = apkName;
            this.htmlUrl = htmlUrl;
            this.error = error;
        }
    }

    public static String getCurrentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.3.0";
        } catch (Throwable t) {
            return "1.3.0";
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
                return new ReleaseInfo(true, false, cur, cur, "", "", RELEASES_PAGE, "No GitHub releases yet");
            }
            if (code < 200 || code >= 300) {
                return new ReleaseInfo(false, false, cur, cur, "", "", RELEASES_PAGE, "HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            JSONObject rel = new JSONObject(sb.toString());
            String tag = rel.optString("tag_name", "").trim();
            String htmlUrl = rel.optString("html_url", RELEASES_PAGE);
            String apkUrl = "";
            String apkName = "mono-ascii-widgets-" + (tag.isEmpty() ? "latest" : tag) + ".apk";

            JSONArray assets = rel.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    String name = a.optString("name", "");
                    if (name.toLowerCase().endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url", "");
                        apkName = name;
                        break;
                    }
                }
            }
            boolean newer = isNewerVersion(tag, cur) && !apkUrl.isEmpty();
            return new ReleaseInfo(true, newer, cur, tag.isEmpty() ? cur : tag, apkUrl, apkName, htmlUrl, "");
        } catch (Throwable t) {
            return new ReleaseInfo(false, false, cur, cur, "", "", RELEASES_PAGE,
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

    public static boolean enqueueDownload(Context ctx, ReleaseInfo info) {
        try {
            DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null && info.apkUrl != null && !info.apkUrl.isEmpty()) {
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(info.apkUrl));
                req.setTitle("MONO//ASCII " + info.latestTag);
                req.setDescription("Downloading release APK from GitHub...");
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setMimeType("application/vnd.android.package-archive");
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, info.apkName);
                dm.enqueue(req);
                return true;
            }
        } catch (Throwable ignored) {}

        // Fallback to system browser if DownloadManager restricted
        try {
            String url = (info.apkUrl != null && !info.apkUrl.isEmpty()) ? info.apkUrl : info.htmlUrl;
            Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            browser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(browser);
            return true;
        } catch (Throwable ignored) {}
        return false;
    }
}
