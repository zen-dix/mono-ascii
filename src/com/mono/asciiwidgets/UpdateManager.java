package com.mono.asciiwidgets;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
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
        public final long apkSize;
        public final String htmlUrl;
        public final String error;

        ReleaseInfo(boolean ok, boolean hasUpdate, String currentVersion, String latestTag,
                    String apkUrl, String apkName, long apkSize, String htmlUrl, String error) {
            this.ok = ok;
            this.hasUpdate = hasUpdate;
            this.currentVersion = currentVersion;
            this.latestTag = latestTag;
            this.apkUrl = apkUrl;
            this.apkName = apkName;
            this.apkSize = apkSize;
            this.htmlUrl = htmlUrl;
            this.error = error;
        }
    }

    public interface DownloadCallback {
        void onProgress(int pct);
        void onComplete(File apkFile);
        void onError(String message);
    }

    public static String getCurrentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.7.0";
        } catch (Throwable t) {
            return "1.7.0";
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
                return new ReleaseInfo(true, false, cur, cur, "", "", 0L, RELEASES_PAGE, "No GitHub releases yet");
            }
            if (code < 200 || code >= 300) {
                return new ReleaseInfo(false, false, cur, cur, "", "", 0L, RELEASES_PAGE, "HTTP " + code);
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
            boolean newer = isNewerVersion(tag, cur) && !apkUrl.isEmpty();
            return new ReleaseInfo(true, newer, cur, tag.isEmpty() ? cur : tag, apkUrl, apkName, apkSize, htmlUrl, "");
        } catch (Throwable t) {
            return new ReleaseInfo(false, false, cur, cur, "", "", 0L, RELEASES_PAGE,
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

    public static boolean canInstallPackages(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return ctx.getPackageManager().canRequestPackageInstalls();
            } catch (Throwable ignored) {}
        }
        return true;
    }

    public static void openInstallSettings(Activity act) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName()));
                act.startActivity(i);
            } catch (Throwable ignored) {}
        }
    }

    public static void downloadApk(Context ctx, ReleaseInfo info, DownloadCallback cb) {
        HttpURLConnection conn = null;
        try {
            String curUrl = info.apkUrl;
            for (int hop = 0; hop < 6; hop++) {
                conn = (HttpURLConnection) new URL(curUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "MonoAsciiWidgets");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null || loc.isEmpty()) break;
                    curUrl = loc;
                    continue;
                }
                break;
            }
            if (conn == null || conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) {
                cb.onError("HTTP " + (conn != null ? conn.getResponseCode() : -1));
                return;
            }
            long total = conn.getContentLengthLong();
            if (total <= 0) total = info.apkSize;

            File dir = new File(ctx.getFilesDir(), "updates");
            if (!dir.exists()) dir.mkdirs();
            File tmp = new File(dir, "mono-ascii-update.apk.tmp");
            File out = new File(dir, "mono-ascii-update.apk");

            try (InputStream in = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(tmp)) {
                byte[] buf = new byte[16384];
                long read = 0L;
                int n;
                int lastPct = -1;
                while ((n = in.read(buf)) != -1) {
                    fos.write(buf, 0, n);
                    read += n;
                    if (total > 0) {
                        int pct = (int) Math.min(100L, (read * 100L) / total);
                        if (pct != lastPct) {
                            lastPct = pct;
                            cb.onProgress(pct);
                        }
                    }
                }
            }
            if (out.exists()) out.delete();
            if (!tmp.renameTo(out)) {
                cb.onError("Save failed");
                return;
            }
            cb.onComplete(out);
        } catch (Throwable t) {
            cb.onError(t.getMessage() != null ? t.getMessage() : "Download error");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void promptInstall(Context ctx, File apkFile) {
        try {
            Uri uri = Uri.parse("content://" + ApkFileProvider.AUTHORITY + "/" + apkFile.getName());
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {}
    }
}
