package com.dazix.caros;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends BaseActivity {
    private static final int PICK_IMAGE = 1;
    private static final String[] CLOCKS = {"Follow system", "12-hour", "24-hour"};
    private static final String[] WEATHER = {"Not set up", "City", "Device location"};
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);
        bindChrome();
        selectDock(TAB_SETTINGS);
        list = findViewById(R.id.settings_list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    @Override
    void onDock(int tab) {
        if (tab == TAB_SETTINGS) return;
        startActivity(new Intent(this, MainActivity.class)
                .putExtra(MainActivity.EXTRA_TAB, tab)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private void build() {
        SharedPreferences p = Prefs.get(this);
        list.removeAllViews();

        header("APPEARANCE");
        int wall = p.getInt(Prefs.WALLPAPER, 0);
        row("Wallpaper", wall == Wallpaper.CUSTOM ? "Your picture" : Wallpaper.NAMES[wall],
                v -> wallpaper());
        row("Clock format", CLOCKS[p.getInt(Prefs.CLOCK, 0)], v -> pick("Clock format", CLOCKS,
                i -> p.edit().putInt(Prefs.CLOCK, i).apply()));
        row("Theme", getString(R.string.edition), v -> info("Theme",
                "Black #080810, neon pink #FF2D95, soft pink #FF69B4, purple #B026FF.\n"
                        + "Lightweight gradients only, no blur or video."));

        header("DASHBOARD");
        toggle("Weather card", Prefs.SHOW_WEATHER);
        row("Weather location", WEATHER[p.getInt(Prefs.WEATHER_MODE, 0)]
                + (p.getInt(Prefs.WEATHER_MODE, 0) == 1
                ? ": " + p.getString(Prefs.WEATHER_NAME, "") : ""), v -> weather());
        toggle("Music card", Prefs.SHOW_MUSIC);
        toggle("App shortcuts", Prefs.SHOW_SHORTCUTS);
        toggle("Full screen (hide Android top bar)", Prefs.FULLSCREEN);

        header("SHORTCUTS");
        for (ShortcutRole role : ShortcutRole.values()) {
            String saved = AppManager.assigned(this, role);
            ComponentName name = saved == null ? null : ComponentName.unflattenFromString(saved);
            row(role.title + " shortcut", name == null ? "Automatic" : name.getPackageName(),
                    v -> AppManager.choose(this, role, this::build));
        }

        header("SYSTEM");
        row("Brightness", "Open Android display settings",
                v -> AppManager.safeStart(this, new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        row("Android settings", "Wi-Fi, Bluetooth, sound and more",
                v -> AppManager.safeStart(this, new Intent(Settings.ACTION_SETTINGS)));
        row("Song information access",
                new MusicController(this, () -> { }).hasAccess() ? "Allowed"
                        : "Off. Tap to allow notification access",
                v -> {
                    if (!MusicController.requestAccess(this)) {
                        info("Screen missing on this firmware",
                                "See the README for the ADB command.");
                    }
                });
        row("Default Home app", "Choose DAZIX CAR OS or go back to the original",
                v -> homeSettings());
        row("Open original launcher", "Opens the factory Home screen now",
                v -> originalLauncher());

        header("DAZIX CAR OS");
        row("About", "Version 1.0.0", v -> info("DAZIX CAR OS",
                "Futuristic Premium Pink edition, version 1.0.0.\n"
                        + "Weather data by Open-Meteo.com (CC BY 4.0).\n"
                        + "Does not modify firmware or vehicle services."));
        row("Restart launcher", "Reloads DAZIX CAR OS", v -> restart());
    }

    private void header(String text) {
        TextView t = new TextView(this, null, 0, R.style.Label);
        t.setText(text);
        t.setPadding(8, 14, 0, 6);
        list.addView(t);
    }

    private void row(String title, String summary, View.OnClickListener click) {
        View row = getLayoutInflater().inflate(R.layout.item_row, list, false);
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        ((TextView) row.findViewById(R.id.row_summary)).setText(summary);
        row.setOnClickListener(click);
        list.addView(row);
    }

    private void toggle(String title, String key) {
        boolean on = Prefs.get(this).getBoolean(key, true);
        row(title, on ? "On" : "Off", v -> {
            Prefs.get(this).edit().putBoolean(key, !on).apply();
            if (key.equals(Prefs.FULLSCREEN)) recreate();
            else build();
        });
    }

    private interface Choice {
        void chosen(int index);
    }

    private void pick(String title, String[] items, Choice choice) {
        new AlertDialog.Builder(this).setTitle(title).setItems(items, (d, i) -> {
            choice.chosen(i);
            recreate();
        }).show();
    }

    private void info(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton("OK", null).show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void wallpaper() {
        String[] items = {Wallpaper.NAMES[0], Wallpaper.NAMES[1], Wallpaper.NAMES[2],
                "Choose a picture…"};
        new AlertDialog.Builder(this).setTitle("Wallpaper").setItems(items, (d, i) -> {
            if (i == Wallpaper.CUSTOM) {
                Intent open = new Intent(Intent.ACTION_GET_CONTENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                try {
                    startActivityForResult(open, PICK_IMAGE);
                } catch (RuntimeException e) {
                    toast("No picture picker on this unit. Install a file manager.");
                }
            } else {
                Prefs.get(this).edit().putInt(Prefs.WALLPAPER, i).apply();
                recreate();
            }
        }).show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_IMAGE || result != RESULT_OK || data == null
                || data.getData() == null) return;
        if (Wallpaper.save(this, data.getData())) {
            Prefs.get(this).edit().putInt(Prefs.WALLPAPER, Wallpaper.CUSTOM).apply();
            recreate();
        } else {
            toast("That picture could not be read");
        }
    }

    private void weather() {
        String[] items = {"Turn off weather data", "Search for a city", "Use device location"};
        new AlertDialog.Builder(this).setTitle("Weather location").setItems(items, (d, i) -> {
            if (i == 1) {
                askCity();
                return;
            }
            Prefs.get(this).edit().putInt(Prefs.WEATHER_MODE, i == 2 ? 2 : 0).apply();
            WeatherManager.reset();
            if (i == 2 && !WeatherManager.hasLocationPermission(this)) {
                requestPermissions(WeatherManager.LOCATION_PERMISSIONS,
                        DashboardPanel.REQUEST_LOCATION);
            }
            build();
        }).show();
    }

    private void askCity() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("City name");
        new AlertDialog.Builder(this).setTitle("Search for a city").setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Search", (d, w) -> {
                    String q = input.getText().toString().trim();
                    if (q.length() < 2) return;
                    WeatherManager.search(q, this::showPlaces);
                }).show();
    }

    private void showPlaces(List<WeatherManager.Place> places, String error) {
        if (isFinishing() || isDestroyed()) return;
        if (error != null) {
            toast(error);
            return;
        }
        String[] labels = new String[places.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = places.get(i).label;
        new AlertDialog.Builder(this).setTitle("Choose a place").setItems(labels, (d, i) -> {
            WeatherManager.Place place = places.get(i);
            Prefs.get(this).edit()
                    .putInt(Prefs.WEATHER_MODE, 1)
                    .putFloat(Prefs.WEATHER_LAT, (float) place.lat)
                    .putFloat(Prefs.WEATHER_LON, (float) place.lon)
                    .putString(Prefs.WEATHER_NAME, place.label)
                    .apply();
            WeatherManager.reset();
            build();
        }).show();
    }

    private void homeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException e) {
            AppManager.safeStart(this, new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void originalLauncher() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        List<ResolveInfo> others = new ArrayList<>();
        for (ResolveInfo r : getPackageManager().queryIntentActivities(home, 0)) {
            String pkg = r.activityInfo.packageName;
            if (!pkg.equals(getPackageName()) && !pkg.equals("com.android.settings")) {
                others.add(r);
            }
        }
        if (others.isEmpty()) {
            toast("No other launcher was found");
            return;
        }
        String[] labels = new String[others.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = String.valueOf(others.get(i).loadLabel(getPackageManager()));
        }
        new AlertDialog.Builder(this).setTitle("Open launcher").setItems(labels, (d, i) ->
                AppManager.safeStart(this, new Intent(home)
                        .setClassName(others.get(i).activityInfo.packageName,
                                others.get(i).activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))).show();
    }

    private void restart() {
        AppManager.invalidate();
        WeatherManager.reset();
        startActivity(Intent.makeRestartActivityTask(
                new ComponentName(this, MainActivity.class)));
    }
}
