package com.mono.asciiwidgets;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NetClient {

    public static final class GhDay {
        public final String date;
        public final int count;
        public final int level; // 0..4
        public GhDay(String date, int count, int level) {
            this.date = date;
            this.count = count;
            this.level = Math.max(0, Math.min(4, level));
        }
    }

    public static final class GhData {
        public final String username;
        public final int total;
        public final int todayCount;
        public final int currentStreak;
        public final int longestStreak;
        public final boolean isDemo;
        public final List<GhDay> days; // chronological, up to ~371 days

        public GhData(String username, int total, int todayCount, int currentStreak,
                      int longestStreak, boolean isDemo, List<GhDay> days) {
            this.username = username;
            this.total = total;
            this.todayCount = todayCount;
            this.currentStreak = currentStreak;
            this.longestStreak = longestStreak;
            this.isDemo = isDemo;
            this.days = days;
        }
    }

    public static final class WeatherData {
        public final String city;
        public final double tempC;
        public final double feelsC;
        public final double windKmh;
        public final int humidity;
        public final int code;
        public final boolean isDay;
        public final double minC;
        public final double maxC;
        public final float[] next12hC;
        public final boolean isDemo;

        public WeatherData(String city, double tempC, double feelsC, double windKmh, int humidity,
                           int code, boolean isDay, double minC, double maxC, float[] next12hC, boolean isDemo) {
            this.city = city;
            this.tempC = tempC;
            this.feelsC = feelsC;
            this.windKmh = windKmh;
            this.humidity = humidity;
            this.code = code;
            this.isDay = isDay;
            this.minC = minC;
            this.maxC = maxC;
            this.next12hC = next12hC;
            this.isDemo = isDemo;
        }
    }

    public static final class CityResult {
        public final String displayName;
        public final String shortName;
        public final double lat;
        public final double lon;
        public CityResult(String displayName, String shortName, double lat, double lon) {
            this.displayName = displayName;
            this.shortName = shortName;
            this.lat = lat;
            this.lon = lon;
        }
        @Override public String toString() { return displayName; }
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(9000);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "MonoAsciiWidgets/1.0 (Android)");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new RuntimeException("HTTP " + code);
        }
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    public static boolean fetchGithubContributions(Context ctx, String username) {
        String user = (username == null || username.trim().isEmpty()) ? Prefs.getGithubUser(ctx) : username.trim();
        try {
            String encoded = URLEncoder.encode(user, "UTF-8");
            String body = httpGet("https://github-contributions-api.jogruber.de/v4/" + encoded + "?y=last");
            JSONObject raw = new JSONObject(body);
            JSONArray arr = raw.getJSONArray("contributions");
            List<GhDay> list = new ArrayList<>();
            int total = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                int c = o.optInt("count", 0);
                int lvl = o.optInt("level", 0);
                String dt = o.optString("date", "");
                list.add(new GhDay(dt, c, lvl));
                total += c;
            }
            JSONObject totals = raw.optJSONObject("total");
            if (totals != null && totals.has("lastYear")) {
                total = totals.optInt("lastYear", total);
            }
            if (!list.isEmpty()) {
                saveNormalizedGithub(ctx, user, total, list);
                return true;
            }
        } catch (Exception ignored) {
            // Fall back to direct GitHub contributions HTML fragment
        }

        try {
            String encoded = URLEncoder.encode(user, "UTF-8");
            String html = httpGet("https://github.com/users/" + encoded + "/contributions");
            Pattern p = Pattern.compile("data-date=\"(\\d{4}-\\d{2}-\\d{2})\"[^>]*data-level=\"(\\d)\"");
            Matcher m = p.matcher(html);
            List<GhDay> list = new ArrayList<>();
            while (m.find()) {
                String dt = m.group(1);
                int lvl = Integer.parseInt(m.group(2));
                int estCount = lvl == 0 ? 0 : (lvl == 1 ? 2 : (lvl == 2 ? 5 : (lvl == 3 ? 9 : 14)));
                list.add(new GhDay(dt, estCount, lvl));
            }
            Collections.sort(list, Comparator.comparing(d -> d.date));
            int total = 0;
            Matcher tm = Pattern.compile("([\\d,]+)\\s+contributions?\\s+in\\s+the\\s+last\\s+year", Pattern.CASE_INSENSITIVE).matcher(html);
            if (tm.find()) {
                total = Integer.parseInt(tm.group(1).replace(",", ""));
            } else {
                for (GhDay d : list) total += d.count;
            }
            if (!list.isEmpty()) {
                saveNormalizedGithub(ctx, user, total, list);
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static void saveNormalizedGithub(Context ctx, String user, int total, List<GhDay> days) throws Exception {
        String todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().getTime());
        int todayCount = 0;
        int curStreak = 0;
        int bestStreak = 0;
        int run = 0;
        for (int i = 0; i < days.size(); i++) {
            GhDay d = days.get(i);
            if (d.date.equals(todayStr)) todayCount = d.count;
            if (d.level > 0 || d.count > 0) {
                run++;
                if (run > bestStreak) bestStreak = run;
            } else {
                run = 0;
            }
        }
        // Current streak from end (allow today being 0 if yesterday was active)
        int idx = days.size() - 1;
        if (idx >= 0 && days.get(idx).date.equals(todayStr) && days.get(idx).level == 0 && days.get(idx).count == 0) {
            idx--;
        }
        while (idx >= 0 && (days.get(idx).level > 0 || days.get(idx).count > 0)) {
            curStreak++;
            idx--;
        }

        JSONObject obj = new JSONObject();
        obj.put("user", user);
        obj.put("total", total);
        obj.put("today", todayCount);
        obj.put("streak", curStreak);
        obj.put("longest", bestStreak);
        JSONArray arr = new JSONArray();
        int start = Math.max(0, days.size() - 371);
        for (int i = start; i < days.size(); i++) {
            GhDay d = days.get(i);
            JSONObject o = new JSONObject();
            o.put("d", d.date);
            o.put("c", d.count);
            o.put("l", d.level);
            arr.put(o);
        }
        obj.put("days", arr);
        Prefs.setGithubCache(ctx, obj.toString());
    }

    public static GhData loadGithub(Context ctx) {
        String user = Prefs.getGithubUser(ctx);
        String cached = Prefs.getGithubCache(ctx);
        if (cached != null) {
            try {
                JSONObject obj = new JSONObject(cached);
                if (user.equalsIgnoreCase(obj.optString("user", ""))) {
                    JSONArray arr = obj.getJSONArray("days");
                    List<GhDay> days = new ArrayList<>(arr.length());
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        days.add(new GhDay(o.optString("d"), o.optInt("c"), o.optInt("l")));
                    }
                    return new GhData(
                            obj.optString("user", user),
                            obj.optInt("total", 0),
                            obj.optInt("today", 0),
                            obj.optInt("streak", 0),
                            obj.optInt("longest", 0),
                            false,
                            days
                    );
                }
            } catch (Exception ignored) {
            }
        }
        // Deterministic clean monochrome placeholder pattern until online sync runs
        List<GhDay> demo = new ArrayList<>(364);
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -363);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        int total = 0;
        for (int i = 0; i < 364; i++) {
            int hash = (i * 37 + user.hashCode()) & 0x7FFFFFFF;
            int lvl = (hash % 11 == 0) ? 4 : (hash % 5 == 0 ? 3 : (hash % 3 == 0 ? 2 : (hash % 2 == 0 ? 1 : 0)));
            int cnt = lvl == 0 ? 0 : lvl * 2 + (hash % 3);
            total += cnt;
            demo.add(new GhDay(sdf.format(cal.getTime()), cnt, lvl));
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        return new GhData(user, total, 4, 7, 19, true, demo);
    }

    public static boolean fetchWeather(Context ctx) {
        double lat = Prefs.getWeatherLat(ctx);
        double lon = Prefs.getWeatherLon(ctx);
        String city = Prefs.getWeatherCity(ctx);
        try {
            String url = String.format(Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                    + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m"
                    + "&hourly=temperature_2m&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=2",
                    lat, lon);
            String body = httpGet(url);
            JSONObject raw = new JSONObject(body);
            JSONObject cur = raw.getJSONObject("current");
            JSONObject daily = raw.getJSONObject("daily");
            JSONObject hourly = raw.getJSONObject("hourly");

            double temp = cur.getDouble("temperature_2m");
            double feels = cur.getDouble("apparent_temperature");
            double wind = cur.getDouble("wind_speed_10m");
            int hum = cur.getInt("relative_humidity_2m");
            int code = cur.getInt("weather_code");
            boolean isDay = cur.optInt("is_day", 1) == 1;
            double minC = daily.getJSONArray("temperature_2m_min").getDouble(0);
            double maxC = daily.getJSONArray("temperature_2m_max").getDouble(0);

            String curTime = cur.optString("time", "");
            JSONArray hTimes = hourly.getJSONArray("time");
            JSONArray hTemps = hourly.getJSONArray("temperature_2m");
            int startIdx = 0;
            if (curTime.length() >= 13) {
                String prefix = curTime.substring(0, 13);
                for (int i = 0; i < hTimes.length(); i++) {
                    if (hTimes.getString(i).startsWith(prefix)) {
                        startIdx = i;
                        break;
                    }
                }
            }
            JSONArray next12 = new JSONArray();
            for (int i = 0; i < 12; i++) {
                int idx = Math.min(hTemps.length() - 1, startIdx + i);
                next12.put(hTemps.getDouble(idx));
            }

            JSONObject out = new JSONObject();
            out.put("city", city);
            out.put("temp", temp);
            out.put("feels", feels);
            out.put("wind", wind);
            out.put("hum", hum);
            out.put("code", code);
            out.put("day", isDay);
            out.put("min", minC);
            out.put("max", maxC);
            out.put("h12", next12);
            Prefs.setWeatherCache(ctx, out.toString());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static WeatherData loadWeather(Context ctx) {
        String city = Prefs.getWeatherCity(ctx);
        String cached = Prefs.getWeatherCache(ctx);
        if (cached != null) {
            try {
                JSONObject o = new JSONObject(cached);
                JSONArray arr = o.getJSONArray("h12");
                float[] h12 = new float[arr.length()];
                for (int i = 0; i < arr.length(); i++) {
                    h12[i] = (float) arr.getDouble(i);
                }
                return new WeatherData(
                        o.optString("city", city),
                        o.optDouble("temp", 12.0),
                        o.optDouble("feels", 10.0),
                        o.optDouble("wind", 11.0),
                        o.optInt("hum", 62),
                        o.optInt("code", 2),
                        o.optBoolean("day", true),
                        o.optDouble("min", 8.0),
                        o.optDouble("max", 16.0),
                        h12,
                        false
                );
            } catch (Exception ignored) {
            }
        }
        return new WeatherData(
                city, 14.0, 12.5, 13.0, 58, 2, true, 9.0, 17.0,
                new float[] { 14f, 15f, 16f, 17f, 16f, 14f, 12f, 11f, 10f, 9f, 10f, 12f },
                true
        );
    }

    public static List<CityResult> searchCities(String query) {
        List<CityResult> out = new ArrayList<>();
        try {
            String q = URLEncoder.encode(query.trim(), "UTF-8");
            String body = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=" + q + "&count=6&language=en&format=json");
            JSONObject raw = new JSONObject(body);
            JSONArray results = raw.optJSONArray("results");
            if (results != null) {
                for (int i = 0; i < results.length(); i++) {
                    JSONObject r = results.getJSONObject(i);
                    String name = r.optString("name");
                    String admin = r.optString("admin1", "");
                    String country = r.optString("country_code", "");
                    String disp = name + (admin.isEmpty() ? "" : ", " + admin) + (country.isEmpty() ? "" : " [" + country + "]");
                    out.add(new CityResult(disp, name, r.getDouble("latitude"), r.getDouble("longitude")));
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
