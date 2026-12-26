package si.jorgex.home;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import org.json.JSONException;
import org.json.JSONObject;

/** The weather right now in the place of config/place.txt, from open-meteo.com. It only asks while somebody shows it. */
final class Weather {
    interface Listener { void changed(Weather now); }

    private static final long EVERY = 30 * 60_000, RETRY = 60_000, STALE = 3 * 60 * 60_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Listener> LISTENERS = new ArrayList<>();
    private static final Runnable CHECK = Weather::check;
    private static Weather last;
    private static String place;
    private static boolean asking;

    final int degrees, symbol, label;
    private final long at = SystemClock.elapsedRealtime();

    private Weather(double temperature, int code, boolean day) {
        degrees = (int) Math.round(temperature);
        // Codes of the World Meteorological Organization.
        if (code <= 1) { label = day ? R.string.sunny : R.string.clear; symbol = day ? R.drawable.sun : R.drawable.moon; }
        else if (code == 2) { label = R.string.partly_cloudy; symbol = day ? R.drawable.partly : R.drawable.cloud; }
        else if (code == 3) { label = R.string.cloudy; symbol = R.drawable.cloud; }
        else if (code <= 48) { label = R.string.fog; symbol = R.drawable.fog; }
        else if (code <= 57) { label = R.string.drizzle; symbol = R.drawable.rain; }
        else if (code <= 67) { label = R.string.rain; symbol = R.drawable.rain; }
        else if (code <= 77) { label = R.string.snow; symbol = R.drawable.snow; }
        else if (code <= 82) { label = R.string.showers; symbol = R.drawable.rain; }
        else if (code <= 86) { label = R.string.snow; symbol = R.drawable.snow; }
        else { label = R.string.storm; symbol = R.drawable.storm; }
    }

    /** Tells the listener what is known, null if nothing, and again each time it changes. */
    static void watch(Context context, Listener listener) {
        if (place == null) place = place(context);
        if (place.isEmpty()) return;
        LISTENERS.add(listener);
        check();
        listener.changed(last);
    }

    static void unwatch(Listener listener) {
        LISTENERS.remove(listener);
        if (LISTENERS.isEmpty()) MAIN.removeCallbacks(CHECK);
    }

    /** Empty if there is no place, and then nothing is ever asked. */
    private static String place(Context context) {
        List<String> lines = Config.lines(context, "place.txt");
        if (lines.isEmpty()) return "";
        try {
            String[] at = lines.get(0).split(",");
            if (at.length != 2) throw new IllegalArgumentException(); // 51,48, 0,00 would be somewhere else
            return "latitude=" + Double.parseDouble(at[0]) + "&longitude=" + Double.parseDouble(at[1]);
        } catch (RuntimeException wrong) {
            Log.w("tv-home", "place.txt is not \"latitude, longitude\"");
            return "";
        }
    }

    private static void check() {
        MAIN.removeCallbacks(CHECK);
        long age = last == null ? Long.MAX_VALUE : SystemClock.elapsedRealtime() - last.at;
        if (last != null && age > STALE) { last = null; tell(); }
        if (age < EVERY) { MAIN.postDelayed(CHECK, EVERY - age); return; }
        if (asking) return;
        asking = true;
        new Thread(() -> {
            Weather now = ask();
            MAIN.post(() -> {
                asking = false;
                if (now != null) { last = now; tell(); }
                if (!LISTENERS.isEmpty()) MAIN.postDelayed(CHECK, now == null ? RETRY : EVERY);
            });
        }).start();
    }

    private static void tell() {
        for (Listener listener : new ArrayList<>(LISTENERS)) listener.changed(last);
    }

    private static Weather ask() {
        HttpURLConnection line = null;
        try {
            line = (HttpURLConnection) new URL("https://api.open-meteo.com/v1/forecast?" + place
                    + "&current=temperature_2m,weather_code,is_day").openConnection();
            line.setRequestProperty("User-Agent", "tv-home");
            line.setConnectTimeout(10_000);
            line.setReadTimeout(10_000);
            try (InputStream in = line.getInputStream(); Scanner text = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                JSONObject now = new JSONObject(text.next()).getJSONObject("current");
                return new Weather(now.getDouble("temperature_2m"), now.getInt("weather_code"), now.getInt("is_day") == 1);
            }
        } catch (IOException | JSONException | RuntimeException error) {
            Log.w("tv-home", "No weather", error);
            return null;
        } finally {
            if (line != null) line.disconnect();
        }
    }
}
