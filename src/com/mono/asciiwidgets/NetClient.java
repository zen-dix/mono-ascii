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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static volatile String memCryptoSig = "";

    public static void invalidateCryptoCache() {
        memCryptoCache = null;
        memCryptoSig = "";
    }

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

    public static final class CurrencyDef {
        public final String code;
        public final String label;
        public final boolean isCrypto;
        public final String cgId;
        public final String binancePair;
        public final String fiatBase;
        public final String fiatQuote;
        public final String prefix;
        public final double demoPrice;
        public final double demoChg;

        CurrencyDef(String code, String label, boolean isCrypto, String cgId, String binancePair,
                    String fiatBase, String fiatQuote, String prefix, double demoPrice, double demoChg) {
            this.code = code;
            this.label = label;
            this.isCrypto = isCrypto;
            this.cgId = cgId;
            this.binancePair = binancePair;
            this.fiatBase = fiatBase;
            this.fiatQuote = fiatQuote;
            this.prefix = prefix;
            this.demoPrice = demoPrice;
            this.demoChg = demoChg;
        }
    }

    public static final CurrencyDef[] CURRENCY_CATALOG = new CurrencyDef[] {
        // Cryptocurrencies (11)
        new CurrencyDef("BTC",     "Bitcoin",            true,  "bitcoin",          "BTCUSDT",  "",    "",    "$", 94280.0,  2.41),
        new CurrencyDef("ETH",     "Ethereum",           true,  "ethereum",         "ETHUSDT",  "",    "",    "$", 3312.5,  -0.84),
        new CurrencyDef("TON",     "Toncoin",            true,  "the-open-network", "TONUSDT",  "",    "",    "$", 5.42,     4.18),
        new CurrencyDef("SOL",     "Solana",             true,  "solana",           "SOLUSDT",  "",    "",    "$", 188.4,    3.15),
        new CurrencyDef("BNB",     "BNB",                true,  "binancecoin",      "BNBUSDT",  "",    "",    "$", 652.0,    1.20),
        new CurrencyDef("XRP",     "Ripple",             true,  "ripple",           "XRPUSDT",  "",    "",    "$", 2.38,    -1.12),
        new CurrencyDef("DOGE",    "Dogecoin",           true,  "dogecoin",         "DOGEUSDT", "",    "",    "$", 0.342,    5.40),
        new CurrencyDef("TRX",     "TRON",               true,  "tron",             "TRXUSDT",  "",    "",    "$", 0.248,    0.95),
        new CurrencyDef("LTC",     "Litecoin",           true,  "litecoin",         "LTCUSDT",  "",    "",    "$", 108.5,   -0.45),
        new CurrencyDef("NOT",     "Notcoin",            true,  "notcoin",          "NOTUSDT",  "",    "",    "$", 0.0068,   6.10),
        new CurrencyDef("USDT",    "Tether USD",         true,  "tether",           "",         "",    "",    "$", 1.00,     0.01),
        // Fiat pairs (15)
        new CurrencyDef("USD/RUB", "US Dollar / RUB",    false, "", "", "USD", "RUB", "₽", 99.45,  0.35),
        new CurrencyDef("EUR/RUB", "Euro / RUB",         false, "", "", "EUR", "RUB", "₽", 105.80, 0.22),
        new CurrencyDef("CNY/RUB", "Chinese Yuan / RUB", false, "", "", "CNY", "RUB", "₽", 13.72, -0.18),
        new CurrencyDef("GBP/RUB", "British Pound / RUB",false, "", "", "GBP", "RUB", "₽", 126.40, 0.41),
        new CurrencyDef("TRY/RUB", "Turkish Lira / RUB", false, "", "", "TRY", "RUB", "₽", 2.84,  -0.25),
        new CurrencyDef("KZT/RUB", "Kazakh Tenge / RUB", false, "", "", "KZT", "RUB", "₽", 0.198,  0.10),
        new CurrencyDef("BYN/RUB", "Belarus Ruble / RUB",false, "", "", "BYN", "RUB", "₽", 30.35,  0.12),
        new CurrencyDef("AED/RUB", "UAE Dirham / RUB",   false, "", "", "AED", "RUB", "₽", 27.08,  0.34),
        new CurrencyDef("EUR/USD", "Euro / USD",         false, "", "", "EUR", "USD", "$", 1.064, -0.15),
        new CurrencyDef("GBP/USD", "British Pound / USD",false, "", "", "GBP", "USD", "$", 1.271,  0.28),
        new CurrencyDef("USD/JPY", "USD / Japanese Yen", false, "", "", "USD", "JPY", "¥", 152.4,  0.52),
        new CurrencyDef("USD/CNY", "USD / Chinese Yuan", false, "", "", "USD", "CNY", "¥", 7.25,  -0.09),
        new CurrencyDef("USD/KZT", "USD / Kazakh Tenge", false, "", "", "USD", "KZT", "₸", 502.3,  0.40),
        new CurrencyDef("USD/TRY", "USD / Turkish Lira", false, "", "", "USD", "TRY", "₺", 35.02,  0.19),
        new CurrencyDef("USD/UAH", "USD / Hryvnia",      false, "", "", "USD", "UAH", "₴", 41.45,  0.08)
    };

    public static CurrencyDef findCurrencyDef(String code) {
        if (code != null) {
            for (CurrencyDef d : CURRENCY_CATALOG) {
                if (d.code.equalsIgnoreCase(code.trim())) return d;
            }
        }
        return CURRENCY_CATALOG[0];
    }

    private static String cryptoSignature(String[] slots, String qCur) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i > 0) sb.append(',');
            sb.append(i < slots.length ? slots[i] : CURRENCY_CATALOG[i].code);
        }
        sb.append('|').append(qCur);
        return sb.toString();
    }

    private static String quotePrefix(String qCur) {
        if ("RUB".equalsIgnoreCase(qCur)) return "₽";
        if ("EUR".equalsIgnoreCase(qCur)) return "€";
        return "$";
    }

    public static boolean fetchCrypto(Context ctx) {
        synchronized (CRYPTO_LOCK) {
            String[] slots = Prefs.getCryptoSlots(ctx);
            String qCur = Prefs.getCryptoQuoteCurrency(ctx);
            String sig = cryptoSignature(slots, qCur);

            CryptoData mem = memCryptoCache;
            if (mem != null && !mem.isDemo && sig.equals(memCryptoSig)
                    && (System.currentTimeMillis() - Prefs.getCryptoLastSync(ctx)) < DEDUP_COOLDOWN_MS) {
                return true;
            }

            CurrencyDef[] defs = new CurrencyDef[4];
            List<String> cgIds = new ArrayList<>();
            boolean needFiat = false;
            boolean needCbr = false;
            boolean needEr = false;
            boolean hasCrypto = false;
            for (int i = 0; i < 4; i++) {
                defs[i] = findCurrencyDef(i < slots.length ? slots[i] : CURRENCY_CATALOG[i].code);
                if (defs[i].isCrypto) {
                    hasCrypto = true;
                    if (!defs[i].cgId.isEmpty() && !cgIds.contains(defs[i].cgId)) {
                        cgIds.add(defs[i].cgId);
                    }
                } else {
                    needFiat = true;
                    if ("RUB".equals(defs[i].fiatQuote)) needCbr = true;
                    else needEr = true;
                }
            }
            if (hasCrypto && !"USD".equalsIgnoreCase(qCur)) {
                needEr = true;
                if ("RUB".equalsIgnoreCase(qCur)) needCbr = true;
            }

            String qLower = qCur.toLowerCase(Locale.US);
            String qPrefix = quotePrefix(qCur);
            Map<String, CoinQuote> fetched = new HashMap<>();

            // 1. CoinGecko Markets batch for all selected crypto slots
            if (!cgIds.isEmpty()) {
                try {
                    StringBuilder idParam = new StringBuilder();
                    for (int i = 0; i < cgIds.size(); i++) {
                        if (i > 0) idParam.append(',');
                        idParam.append(cgIds.get(i));
                    }
                    String body = httpGet("https://api.coingecko.com/api/v3/coins/markets?vs_currency="
                            + URLEncoder.encode(qLower, "UTF-8")
                            + "&ids=" + idParam
                            + "&sparkline=true&price_change_percentage=24h");
                    JSONArray arr = new JSONArray(body);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        String id = o.optString("id", "");
                        double price = o.optDouble("current_price", 0.0);
                        double chg = o.optDouble("price_change_percentage_24h", 0.0);
                        float[] spark = extractTail24(o.optJSONObject("sparkline_in_7d"), price, chg);
                        for (CurrencyDef d : defs) {
                            if (d.isCrypto && d.cgId.equals(id) && !fetched.containsKey(d.code)) {
                                fetched.put(d.code, new CoinQuote(d.code, qPrefix, price, chg, spark));
                            }
                        }
                    }
                } catch (Throwable ignored) {}
            }

            // 2. CBR daily_json.js for */RUB fiat pairs and USD->RUB conversion
            JSONObject cbrValute = null;
            if (needCbr) {
                try {
                    String cbr = httpGet("https://www.cbr-xml-daily.ru/daily_json.js");
                    cbrValute = new JSONObject(cbr).optJSONObject("Valute");
                } catch (Throwable ignored) {}
            }
            if (cbrValute != null && needFiat) {
                for (CurrencyDef d : defs) {
                    if (!d.isCrypto && "RUB".equals(d.fiatQuote) && !fetched.containsKey(d.code)) {
                        JSONObject v = cbrValute.optJSONObject(d.fiatBase);
                        if (v != null) {
                            double nom = Math.max(1.0, v.optDouble("Nominal", 1.0));
                            double val = v.optDouble("Value", 0.0) / nom;
                            double prev = v.optDouble("Previous", v.optDouble("Value", 0.0)) / nom;
                            if (val > 0.0) {
                                double chg = prev > 0.0 ? ((val - prev) / prev * 100.0) : 0.0;
                                fetched.put(d.code, new CoinQuote(d.code, d.prefix, val, chg, buildLinearSpark(prev, val)));
                            }
                        }
                    }
                }
            }

            // 3. Open ER API (USD-based rates) for cross pairs, CBR fallback, and crypto quote factor
            JSONObject erRates = null;
            boolean stillMissingFiat = false;
            for (CurrencyDef d : defs) {
                if (!d.isCrypto && !fetched.containsKey(d.code)) {
                    stillMissingFiat = true;
                    break;
                }
            }
            if (needEr || stillMissingFiat) {
                try {
                    String er = httpGet("https://open.er-api.com/v6/latest/USD");
                    erRates = new JSONObject(er).optJSONObject("rates");
                } catch (Throwable ignored) {}
            }

            double usdToQuote = 1.0;
            if ("RUB".equalsIgnoreCase(qCur)) {
                if (cbrValute != null && cbrValute.has("USD")) {
                    JSONObject u = cbrValute.optJSONObject("USD");
                    if (u != null && u.optDouble("Value", 0.0) > 0.0) {
                        usdToQuote = u.optDouble("Value") / Math.max(1.0, u.optDouble("Nominal", 1.0));
                    }
                } else if (erRates != null && erRates.optDouble("RUB", 0.0) > 0.0) {
                    usdToQuote = erRates.optDouble("RUB");
                } else {
                    usdToQuote = 99.45;
                }
            } else if ("EUR".equalsIgnoreCase(qCur)) {
                if (erRates != null && erRates.optDouble("EUR", 0.0) > 0.0) {
                    usdToQuote = erRates.optDouble("EUR");
                } else {
                    usdToQuote = 0.94;
                }
            }

            if (erRates != null) {
                for (CurrencyDef d : defs) {
                    if (!d.isCrypto && !fetched.containsKey(d.code)) {
                        double rBase = "USD".equals(d.fiatBase) ? 1.0 : erRates.optDouble(d.fiatBase, 0.0);
                        double rQuote = "USD".equals(d.fiatQuote) ? 1.0 : erRates.optDouble(d.fiatQuote, 0.0);
                        if (rBase > 0.0 && rQuote > 0.0) {
                            double val = rQuote / rBase;
                            fetched.put(d.code, new CoinQuote(d.code, d.prefix, val, 0.0, buildLinearSpark(val, val)));
                        }
                    }
                }
            }

            // 4. Binance fallback for any missing crypto slot (converted to qCur)
            for (CurrencyDef d : defs) {
                if (d.isCrypto && !fetched.containsKey(d.code)) {
                    if ("USDT".equals(d.code)) {
                        fetched.put(d.code, new CoinQuote("USDT", qPrefix, usdToQuote, 0.01,
                                buildLinearSpark(usdToQuote, usdToQuote)));
                    } else if (!d.binancePair.isEmpty()) {
                        CoinQuote b = fetchBinanceCoin(d.binancePair, d.code, qPrefix);
                        if (b != null) {
                            if (usdToQuote != 1.0) {
                                float[] scaled = new float[b.spark24h.length];
                                for (int k = 0; k < scaled.length; k++) {
                                    scaled[k] = (float) (b.spark24h[k] * usdToQuote);
                                }
                                b = new CoinQuote(b.symbol, qPrefix, b.price * usdToQuote, b.change24h, scaled);
                            }
                            fetched.put(d.code, b);
                        }
                    }
                }
            }

            if (fetched.isEmpty()) {
                return false;
            }

            CryptoData fallback = buildDemoCryptoFor(defs, qCur, usdToQuote);
            CoinQuote[] out = new CoinQuote[4];
            for (int i = 0; i < 4; i++) {
                CoinQuote q = fetched.get(defs[i].code);
                out[i] = q != null ? q : fallback.quotes[i];
            }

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
                JSONObject root = new JSONObject();
                root.put("sig", sig);
                root.put("items", saveArr);
                Prefs.setCryptoCache(ctx, root.toString());
                memCryptoSig = sig;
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
        String[] slots = Prefs.getCryptoSlots(ctx);
        String qCur = Prefs.getCryptoQuoteCurrency(ctx);
        String sig = cryptoSignature(slots, qCur);

        CryptoData mem = memCryptoCache;
        if (mem != null && sig.equals(memCryptoSig)) return mem;

        String cached = Prefs.getCryptoCache(ctx);
        if (cached != null) {
            try {
                if (cached.trim().startsWith("{")) {
                    JSONObject root = new JSONObject(cached);
                    if (sig.equals(root.optString("sig", ""))) {
                        JSONArray arr = root.optJSONArray("items");
                        if (arr != null && arr.length() >= 4) {
                            CryptoData parsed = parseCryptoArray(arr);
                            memCryptoSig = sig;
                            memCryptoCache = parsed;
                            return parsed;
                        }
                    }
                } else if ("BTC,TON,ETH,USD/RUB|USD".equals(sig)) {
                    JSONArray arr = new JSONArray(cached);
                    if (arr.length() >= 4) {
                        CryptoData parsed = parseCryptoArray(arr);
                        memCryptoSig = sig;
                        memCryptoCache = parsed;
                        return parsed;
                    }
                }
            } catch (Throwable ignored) {}
        }

        CurrencyDef[] defs = new CurrencyDef[4];
        for (int i = 0; i < 4; i++) {
            defs[i] = findCurrencyDef(i < slots.length ? slots[i] : CURRENCY_CATALOG[i].code);
        }
        double mult = "RUB".equalsIgnoreCase(qCur) ? 99.45 : ("EUR".equalsIgnoreCase(qCur) ? 0.94 : 1.0);
        return buildDemoCryptoFor(defs, qCur, mult);
    }

    private static CryptoData parseCryptoArray(JSONArray arr) throws Exception {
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
        return new CryptoData(quotes, false);
    }

    private static CryptoData buildDemoCryptoFor(CurrencyDef[] defs, String qCur, double usdToQuote) {
        String qPrefix = quotePrefix(qCur);
        CoinQuote[] out = new CoinQuote[4];
        for (int i = 0; i < 4; i++) {
            CurrencyDef d = defs[i];
            double p = d.isCrypto ? d.demoPrice * usdToQuote : d.demoPrice;
            String u = d.isCrypto ? qPrefix : d.prefix;
            double open = d.demoChg > -99.0 ? p / (1.0 + d.demoChg / 100.0) : p;
            out[i] = new CoinQuote(d.code, u, p, d.demoChg, buildLinearSpark(open, p));
        }
        return new CryptoData(out, true);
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
