package com.example.smartbudget;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * External web service (Stage 3): exchange rates from ExchangeRate-API (open endpoint,
 * no API key, attribution required): https://open.er-api.com/v6/latest/SAR
 *
 * Error handling: no internet / slow response / invalid data / HTTP error  ->  the last
 * rates saved in SQLite are shown (status CACHED), or NONE if there is nothing saved yet.
 */
public class RatesService {

    public static final int LIVE = 0;
    public static final int CACHED = 1;
    public static final int NONE = 2;

    private static final String URL_SAR = "https://open.er-api.com/v6/latest/SAR";
    private static final String[] CODES = {"USD", "EUR", "GBP", "AED"};

    public interface Callback {
        void onResult(Map<String, Double> rates, int status, String updated);
    }

    private static boolean isOnline(Context c) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return false;
        }
        Network network = cm.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    public static void fetch(Context context, final Callback callback) {
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());

        new Thread(new Runnable() {
            @Override
            public void run() {
                Map<String, Double> live = null;
                String stamp = "";

                if (isOnline(app)) {
                    HttpURLConnection conn = null;
                    try {
                        conn = (HttpURLConnection) new URL(URL_SAR).openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(8000);
                        conn.setRequestMethod("GET");
                        if (conn.getResponseCode() == 200) {
                            BufferedReader reader = new BufferedReader(
                                    new InputStreamReader(conn.getInputStream()));
                            StringBuilder sb = new StringBuilder();
                            String line;
                            while ((line = reader.readLine()) != null) {
                                sb.append(line);
                            }
                            reader.close();

                            JSONObject json = new JSONObject(sb.toString());
                            if ("success".equals(json.optString("result"))) {
                                JSONObject all = json.has("rates")
                                        ? json.getJSONObject("rates")
                                        : json.getJSONObject("conversion_rates");
                                LinkedHashMap<String, Double> map = new LinkedHashMap<>();
                                for (String code : CODES) {
                                    if (all.has(code)) {
                                        map.put(code, all.getDouble(code));
                                    }
                                }
                                if (!map.isEmpty()) {
                                    live = map;
                                    stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                                            .format(new Date());
                                    DBHelper.get(app).saveRates(map, stamp);
                                }
                            }
                        }
                    } catch (Exception e) {
                        live = null;   // slow response, invalid JSON, network error...
                    } finally {
                        if (conn != null) {
                            conn.disconnect();
                        }
                    }
                }

                final Map<String, Double> result;
                final int status;
                final String when;
                if (live != null) {
                    result = live;
                    status = LIVE;
                    when = stamp;
                } else {
                    Map<String, Double> cached = DBHelper.get(app).loadRates();
                    result = cached;
                    status = cached.isEmpty() ? NONE : CACHED;
                    when = DBHelper.get(app).loadRatesUpdated();
                }
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResult(result, status, when);
                    }
                });
            }
        }).start();
    }
}
