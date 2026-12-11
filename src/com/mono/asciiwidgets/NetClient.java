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

    private static final Object GH_LOCK = new Object();
    private static final Object WX_LOCK = new Object();
    private static final Object CRYPTO_LOCK = new Object();
    private static final long DEDUP_COOLDOWN_MS = 45_000L;

    private static volatile GhData memGhCache;
    private static volatile WeatherData memWxCache;
    private static volatile double memWxLat = Double.NaN;
    private static volatile double memWxLon = Double.NaN;
    private static volatile CryptoData memCryptoCache;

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
        public final List<GhDay> days;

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

    public static final class CoinQuote {
        public final String symbol;
        public final String unitPrefix;
        public final double price;
        public final double change24h;
        public final float[] spark24h;

        public CoinQuote(String symbol, String unitPrefix, double price, double change24h, float[] spark24h) {
            this.symbol = symbol;
            this.unitPrefix = unitPrefix;
            this.price = price;
            this.change24h = change24h;
            this.spark24h = spark24h;
        }
    }

    public static final class CryptoData {
        public final CoinQuote[] quotes; // 0=BTC, 1=TON, 2=ETH, 3=USD/RUB
        public final boolean isDemo;

        public CryptoData(CoinQuote[] quotes, boolean isDemo) {
            this.quotes = quotes;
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
        conn.setRequestProperty("User-Agent", "MonoAsciiWidgets/1.8 (Android)");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            conn.disconnect();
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
        synchronized (GH_LOCK) {
            GhData cached = memGhCache;
            if (cached != null && !cached.isDemo && user.equalsIgnoreCase(cached.username)
                    && (System.currentTimeMillis() - Prefs.getGithubLastSync(ctx)) < DEDUP_COOLDOWN_MS) {
                return true;
            }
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
            } catch (Exception ignored) {}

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
            } catch (Exception ignored) {}
            return false;
        }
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
        List<GhDay> trimmed = new ArrayList<>(days.size() - start);
        for (int i = start; i < days.size(); i++) {
            GhDay d = days.get(i);
            trimmed.add(d);
            JSONObject o = new JSONObject();
            o.put("d", d.date);
            o.put("c", d.count);
            o.put("l", d.level);
            arr.put(o);
        }
        obj.put("days", arr);
        Prefs.setGithubCache(ctx, obj.toString());
        memGhCache = new GhData(user, total, todayCount, curStreak, bestStreak, false, trimmed);
    }

    public static GhData loadGithub(Context ctx) {
        String user = Prefs.getGithubUser(ctx);
        GhData mem = memGhCache;
        if (mem != null && user.equalsIgnoreCase(mem.username)) {
            return mem;
        }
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
                    GhData parsed = new GhData(
                            obj.optString("user", user),
                            obj.optInt("total", 0),
                            obj.optInt("today", 0),
                            obj.optInt("streak", 0),
                            obj.optInt("longest", 0),
                            false,
                            days
                    );
                    memGhCache = parsed;
                    return parsed;
                }
            } catch (Exception ignored) {}
        }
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
        synchronized (WX_LOCK) {
            WeatherData mem = memWxCache;
            if (mem != null && !mem.isDemo
                    && Math.abs(memWxLat - lat) < 0.001 && Math.abs(memWxLon - lon) < 0.001
                    && (System.currentTimeMillis() - Prefs.getWeatherLastSync(ctx)) < DEDUP_COOLDOWN_MS) {
                return true;
            }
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
                float[] h12Arr = new float[12];
                for (int i = 0; i < 12; i++) {
                    int idx = Math.min(hTemps.length() - 1, startIdx + i);
                    double tv = hTemps.getDouble(idx);
                    next12.put(tv);
                    h12Arr[i] = (float) tv;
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
                memWxLat = lat;
                memWxLon = lon;
                memWxCache = new WeatherData(city, temp, feels, wind, hum, code, isDay, minC, maxC, h12Arr, false);
                return true;
            } catch (Exception ignored) {
                return false;
            }
        }
    }

    public static WeatherData loadWeather(Context ctx) {
        String city = Prefs.getWeatherCity(ctx);
        WeatherData mem = memWxCache;
        if (mem != null && city.equals(mem.city)) {
            return mem;
        }
        String cached = Prefs.getWeatherCache(ctx);
        if (cached != null) {
            try {
                JSONObject o = new JSONObject(cached);
                JSONArray arr = o.getJSONArray("h12");
                float[] h12 = new float[arr.length()];
                for (int i = 0; i < arr.length(); i++) {
                    h12[i] = (float) arr.getDouble(i);
                }
                WeatherData parsed = new WeatherData(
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
                memWxCache = parsed;
                return parsed;
            } catch (Exception ignored) {}
        }
        return new WeatherData(
                city, 14.0, 12.5, 13.0, 58, 2, true, 9.0, 17.0,
                new float[] { 14f, 15f, 16f, 17f, 16f, 14f, 12f, 11f, 10f, 9f, 10f, 12f },
                true
        );
    }

    public static boolean fetchCrypto(Context ctx) {
        synchronized (CRYPTO_LOCK) {
            CryptoData mem = memCryptoCache;
            if (mem != null && !mem.isDemo
                    && (System.currentTimeMillis() - Prefs.getCryptoLastSync(ctx)) < DEDUP_COOLDOWN_MS) {
                return true;
            }

            CoinQuote btc = null, ton = null, eth = null, rub = null;

            // 1. CoinGecko Markets (no API key): BTC, TON, ETH with 24h sparkline
            try {
                String body = httpGet("https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd"
                        + "&ids=bitcoin,the-open-network,ethereum&sparkline=true&price_change_percentage=24h");
                JSONArray arr = new JSONArray(body);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String id = o.optString("id", "");
                    double price = o.optDouble("current_price", 0.0);
                    double chg = o.optDouble("price_change_percentage_24h", 0.0);
                    float[] spark = extractTail24(o.optJSONObject("sparkline_in_7d"), price, chg);
                    if ("bitcoin".equals(id)) btc = new CoinQuote("BTC", "$", price, chg, spark);
                    else if ("the-open-network".equals(id)) ton = new CoinQuote("TON", "$", price, chg, spark);
                    else if ("ethereum".equals(id)) eth = new CoinQuote("ETH", "$", price, chg, spark);
                }
            } catch (Throwable ignored) {}

            // 2. Binance fallback for any missing crypto
            if (btc == null) btc = fetchBinanceCoin("BTCUSDT", "BTC", "$");
            if (ton == null) ton = fetchBinanceCoin("TONUSDT", "TON", "$");
            if (eth == null) eth = fetchBinanceCoin("ETHUSDT", "ETH", "$");

            // 3. USD/RUB via CoinGecko tether/rub (real 24h sparkline) -> fallback CBR / ExchangeRate
            try {
                String body = httpGet("https://api.coingecko.com/api/v3/coins/markets?vs_currency=rub"
                        + "&ids=tether&sparkline=true&price_change_percentage=24h");
                JSONArray arr = new JSONArray(body);
                if (arr.length() > 0) {
                    JSONObject o = arr.getJSONObject(0);
                    double price = o.optDouble("current_price", 0.0);
                    double chg = o.optDouble("price_change_percentage_24h", 0.0);
                    if (price > 10.0) {
                        float[] spark = extractTail24(o.optJSONObject("sparkline_in_7d"), price, chg);
                        rub = new CoinQuote("USD/RUB", "₽", price, chg, spark);
                    }
                }
            } catch (Throwable ignored) {}

            if (rub == null) {
                try {
                    String cbr = httpGet("https://www.cbr-xml-daily.ru/daily_json.js");
                    JSONObject usd = new JSONObject(cbr).getJSONObject("Valute").getJSONObject("USD");
                    double val = usd.getDouble("Value");
                    double prev = usd.optDouble("Previous", val);
                    double chg = prev > 0 ? ((val - prev) / prev * 100.0) : 0.0;
                    rub = new CoinQuote("USD/RUB", "₽", val, chg, buildLinearSpark(prev, val));
                } catch (Throwable ignored) {}
            }
            if (rub == null) {
                try {
                    String er = httpGet("https://open.er-api.com/v6/latest/USD");
                    double val = new JSONObject(er).getJSONObject("rates").getDouble("RUB");
                    rub = new CoinQuote("USD/RUB", "₽", val, 0.0, buildLinearSpark(val, val));
                } catch (Throwable ignored) {}
            }

            if (btc == null && ton == null && eth == null && rub == null) {
                return false;
            }

            CryptoData fallback = defaultCryptoDemo();
            CoinQuote[] out = new CoinQuote[] {
                btc != null ? btc : fallback.quotes[0],
                ton != null ? ton : fallback.quotes[1],
                eth != null ? eth : fallback.quotes[2],
                rub != null ? rub : fallback.quotes[3]
            };

            try {
                JSONArray saveArr = new JSONArray();
                for (CoinQuote q : out) {
                    JSONObject jo = new JSONObject();
                    jo.put("s", q.symbol);
                    jo.put("u", q.unitPrefix);
                    jo.put("p", q.price);
                    jo.put("c", q.change24h);
                    JSONArray sp = new JSONArray();
                    for (float v : q.spark24h) sp.put(v);
                    jo.put("sp", sp);
                    saveArr.put(jo);
                }
                Prefs.setCryptoCache(ctx, saveArr.toString());
                memCryptoCache = new CryptoData(out, false);
                return true;
            } catch (Throwable ignored) {}
            return false;
        }
    }

    private static CoinQuote fetchBinanceCoin(String pair, String symbol, String prefix) {
        try {
            String tJson = httpGet("https://api.binance.com/api/v3/ticker/24hr?symbol=" + pair);
            JSONObject t = new JSONObject(tJson);
            double price = Double.parseDouble(t.getString("lastPrice"));
            double chg = Double.parseDouble(t.getString("priceChangePercent"));
            float[] spark = null;
            try {
                String kJson = httpGet("https://api.binance.com/api/v3/klines?symbol=" + pair + "&interval=1h&limit=24");
                JSONArray kArr = new JSONArray(kJson);
                if (kArr.length() > 0) {
                    spark = new float[kArr.length()];
                    for (int i = 0; i < kArr.length(); i++) {
                        spark[i] = (float) Double.parseDouble(kArr.getJSONArray(i).getString(4));
                    }
                }
            } catch (Throwable ignored) {}
            if (spark == null) {
                double open = chg != -100.0 ? price / (1.0 + chg / 100.0) : price;
                spark = buildLinearSpark(open, price);
            }
            return new CoinQuote(symbol, prefix, price, chg, spark);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static float[] extractTail24(JSONObject sparkObj, double curPrice, double chg24h) {
        if (sparkObj != null) {
            JSONArray pArr = sparkObj.optJSONArray("price");
            if (pArr != null && pArr.length() >= 4) {
                int len = pArr.length();
                int take = Math.min(24, len);
                int start = len - take;
                float[] out = new float[take];
                for (int i = 0; i < take; i++) {
                    out[i] = (float) pArr.optDouble(start + i, curPrice);
                }
                return out;
            }
        }
        double open = chg24h > -99.0 ? curPrice / (1.0 + chg24h / 100.0) : curPrice;
        return buildLinearSpark(open, curPrice);
    }

    private static float[] buildLinearSpark(double start, double end) {
        float[] out = new float[24];
        for (int i = 0; i < 24; i++) {
            float t = i / 23f;
            float wave = (float) Math.sin(i * 0.7) * (float) (Math.abs(end - start) * 0.15 + end * 0.002);
            out[i] = (float) (start + (end - start) * t) + (i == 0 || i == 23 ? 0f : wave);
        }
        return out;
    }

    public static CryptoData loadCrypto(Context ctx) {
        CryptoData mem = memCryptoCache;
        if (mem != null) return mem;
        String cached = Prefs.getCryptoCache(ctx);
        if (cached != null) {
            try {
                JSONArray arr = new JSONArray(cached);
                if (arr.length() >= 4) {
                    CoinQuote[] quotes = new CoinQuote[4];
                    for (int i = 0; i < 4; i++) {
                        JSONObject jo = arr.getJSONObject(i);
                        JSONArray sp = jo.optJSONArray("sp");
                        float[] spark = new float[sp != null ? sp.length() : 0];
                        for (int k = 0; k < spark.length; k++) spark[k] = (float) sp.optDouble(k, 0.0);
                        quotes[i] = new CoinQuote(
                                jo.optString("s"),
                                jo.optString("u", "$"),
                                jo.optDouble("p", 0.0),
                                jo.optDouble("c", 0.0),
                                spark.length > 0 ? spark : new float[] { 1f, 1f }
                        );
                    }
                    CryptoData parsed = new CryptoData(quotes, false);
                    memCryptoCache = parsed;
                    return parsed;
                }
            } catch (Throwable ignored) {}
        }
        return defaultCryptoDemo();
    }

    private static CryptoData defaultCryptoDemo() {
        return new CryptoData(new CoinQuote[] {
            new CoinQuote("BTC", "$", 94280.0, 2.41, new float[] { 91200,91600,91400,92100,92800,92500,93100,93400,92900,93800,94100,94280 }),
            new CoinQuote("TON", "$", 5.42, 4.18, new float[] { 5.15f,5.19f,5.14f,5.22f,5.28f,5.31f,5.26f,5.35f,5.39f,5.37f,5.40f,5.42f }),
            new CoinQuote("ETH", "$", 3312.5, -0.84, new float[] { 3348,3340,3335,3328,3332,3319,3325,3310,3305,3318,3315,3312.5f }),
            new CoinQuote("USD/RUB", "₽", 99.45, 0.35, new float[] { 99.05f,99.10f,99.12f,99.08f,99.20f,99.25f,99.30f,99.28f,99.35f,99.40f,99.42f,99.45f })
        }, true);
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
        } catch (Exception ignored) {}
        return out;
    }
}
