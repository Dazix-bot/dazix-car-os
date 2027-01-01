package com.dazix.caros;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Current conditions from Open-Meteo (free for non-commercial use, CC BY 4.0). */
final class WeatherManager {
    static final class Report {
        String temperature;   // null unless real data was received
        String condition;
        String place;
        int icon = R.drawable.ic_w_cloud;
    }

    static final class Place {
        String label;
        double lat, lon;
    }

    interface Listener {
        void onWeather(Report report);
    }

    interface PlaceListener {
        void onPlaces(List<Place> places, String error);
    }

    private static final long FRESH_MS = 20 * 60 * 1000;
    private static final ExecutorService NET = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Report cached;
    private static long cachedAt;
    private static boolean busy;

    static void reset() {
        cached = null;
    }

    static final String[] LOCATION_PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION};

    static boolean hasLocationPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static Report message(String condition, String place) {
        Report r = new Report();
        r.condition = condition;
        r.place = place;
        return r;
    }

    static void refresh(Context context, Listener listener) {
        Context c = context.getApplicationContext();
        int mode = Prefs.get(c).getInt(Prefs.WEATHER_MODE, 0);
        if (mode == 0) {
            listener.onWeather(message("Weather not set up", "Tap to choose a location"));
            return;
        }
        if (cached != null && SystemClock.elapsedRealtime() - cachedAt < FRESH_MS) {
            listener.onWeather(cached);
            return;
        }
        if (busy) {
            listener.onWeather(message("Loading weather…", "Tap to refresh"));
            return;
        }
        if (mode == 1) {
            float lat = Prefs.get(c).getFloat(Prefs.WEATHER_LAT, 0);
            float lon = Prefs.get(c).getFloat(Prefs.WEATHER_LON, 0);
            fetch(lat, lon, Prefs.get(c).getString(Prefs.WEATHER_NAME, ""), listener);
            return;
        }
        if (!hasLocationPermission(c)) {
            listener.onWeather(message("Location permission needed", "Tap to allow"));
            return;
        }
        locate(c, listener);
    }

    @SuppressWarnings("MissingPermission")
    private static void locate(Context c, Listener listener) {
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        String provider = null;
        try {
            for (String p : lm.getProviders(true)) {
                if (!p.equals(LocationManager.PASSIVE_PROVIDER)
                        && (provider == null || p.equals(LocationManager.NETWORK_PROVIDER))) {
                    provider = p;
                }
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null && System.currentTimeMillis() - best.getTime() < 60 * 60 * 1000) {
                fetch(best.getLatitude(), best.getLongitude(), "Current location", listener);
                return;
            }
            if (provider == null) {
                listener.onWeather(message("Location unavailable", "Turn on GPS or set a city"));
                return;
            }
            busy = true;
            listener.onWeather(message("Finding location…", ""));
            final boolean[] done = {false};
            LocationListener once = new LocationListener() {
                @Override
                public void onLocationChanged(Location l) {
                    if (done[0]) return;
                    done[0] = true;
                    busy = false;
                    fetch(l.getLatitude(), l.getLongitude(), "Current location", listener);
                }

                @Override
                public void onStatusChanged(String p, int status, Bundle extras) {
                }

                @Override
                public void onProviderEnabled(String p) {
                }

                @Override
                public void onProviderDisabled(String p) {
                }
            };
            lm.requestSingleUpdate(provider, once, Looper.getMainLooper());
            MAIN.postDelayed(() -> {
                if (done[0]) return;
                done[0] = true;
                busy = false;
                lm.removeUpdates(once);
                listener.onWeather(message("No location fix", "Tap to retry or set a city"));
            }, 30000);
        } catch (RuntimeException e) {
            busy = false;
            listener.onWeather(message("Location unavailable", "Set a city instead"));
        }
    }

    private static void fetch(double lat, double lon, String place, Listener listener) {
        busy = true;
        listener.onWeather(message("Loading weather…", place));
        NET.execute(() -> {
            Report r;
            boolean ok = false;
            try {
                JSONObject now = new JSONObject(get(String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                                + "&current=temperature_2m,weather_code,is_day", lat, lon)))
                        .getJSONObject("current");
                r = new Report();
                r.temperature = Math.round(now.getDouble("temperature_2m")) + "°C";
                describe(r, now.getInt("weather_code"), now.optInt("is_day", 1) == 1);
                r.place = place + " · Open-Meteo";
                ok = true;
            } catch (IOException e) {
                r = message("No connection to weather service", "Tap to retry");
            } catch (JSONException e) {
                r = message("Weather service error", "Tap to retry");
            }
            final Report result = r;
            final boolean success = ok;
            MAIN.post(() -> {
                busy = false;
                if (success) {
                    cached = result;
                    cachedAt = SystemClock.elapsedRealtime();
                }
                listener.onWeather(result);
            });
        });
    }

    static void search(String query, PlaceListener listener) {
        NET.execute(() -> {
            List<Place> out = new ArrayList<>();
            String error = null;
            try {
                JSONArray results = new JSONObject(get(
                        "https://geocoding-api.open-meteo.com/v1/search?count=8&name="
                                + URLEncoder.encode(query, "UTF-8"))).optJSONArray("results");
                for (int i = 0; results != null && i < results.length(); i++) {
                    JSONObject o = results.getJSONObject(i);
                    Place p = new Place();
                    p.label = o.getString("name") + ", " + o.optString("admin1", "")
                            + " " + o.optString("country", "");
                    p.lat = o.getDouble("latitude");
                    p.lon = o.getDouble("longitude");
                    out.add(p);
                }
                if (out.isEmpty()) error = "No place found with that name";
            } catch (IOException e) {
                error = "No internet connection";
            } catch (JSONException e) {
                error = "Weather service error";
            }
            final String message = error;
            MAIN.post(() -> listener.onPlaces(out, message));
        });
    }

    private static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
                StringBuilder b = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) b.append(line);
                return b.toString();
            }
        } finally {
            c.disconnect();
        }
    }

    /** WMO weather codes, as documented by Open-Meteo. */
    private static void describe(Report r, int code, boolean day) {
        if (code == 0) {
            r.condition = "Clear";
            r.icon = day ? R.drawable.ic_w_sun : R.drawable.ic_w_moon;
        } else if (code <= 3) {
            r.condition = code == 3 ? "Overcast" : "Partly cloudy";
        } else if (code <= 48) {
            r.condition = "Fog";
            r.icon = R.drawable.ic_w_fog;
        } else if (code <= 67) {
            r.condition = code <= 57 ? "Drizzle" : "Rain";
            r.icon = R.drawable.ic_w_rain;
        } else if (code <= 77) {
            r.condition = "Snow";
            r.icon = R.drawable.ic_w_snow;
        } else if (code <= 82) {
            r.condition = "Rain showers";
            r.icon = R.drawable.ic_w_rain;
        } else if (code <= 86) {
            r.condition = "Snow showers";
            r.icon = R.drawable.ic_w_snow;
        } else {
            r.condition = "Thunderstorm";
            r.icon = R.drawable.ic_w_storm;
        }
    }
}
