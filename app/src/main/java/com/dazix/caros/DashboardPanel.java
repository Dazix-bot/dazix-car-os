package com.dazix.caros;

import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** Home page: clock, weather, music card and shortcuts. */
final class DashboardPanel {
    static final int REQUEST_LOCATION = 10;

    private final BaseActivity activity;
    private final View root;

    DashboardPanel(BaseActivity activity, View root) {
        this.activity = activity;
        this.root = root;
        root.findViewById(R.id.home_maps).setOnClickListener(
                v -> AppManager.launchRole(activity, ShortcutRole.MAPS));
        root.findViewById(R.id.weather_card).setOnClickListener(v -> onWeatherTap());
        buildShortcuts();
    }

    private void onWeatherTap() {
        int mode = Prefs.get(activity).getInt(Prefs.WEATHER_MODE, 0);
        if (mode == 0) {
            activity.onDock(BaseActivity.TAB_SETTINGS);
        } else if (mode == 2 && !WeatherManager.hasLocationPermission(activity)) {
            activity.requestPermissions(WeatherManager.LOCATION_PERMISSIONS, REQUEST_LOCATION);
        } else {
            WeatherManager.reset();
            weather();
        }
    }

    private void buildShortcuts() {
        LinearLayout column = root.findViewById(R.id.home_shortcuts);
        LinearLayout row = null;
        ShortcutRole[] roles = ShortcutRole.values();
        for (int i = 0; i < roles.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(activity);
                column.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
            }
            final ShortcutRole role = roles[i];
            TextView tile = new TextView(activity);
            tile.setText(role.title);
            tile.setTextColor(activity.getColor(R.color.text_primary));
            tile.setTextSize(13);
            tile.setGravity(Gravity.CENTER);
            tile.setBackgroundResource(R.drawable.btn_tile);
            tile.setPadding(4, 12, 4, 8);
            android.graphics.drawable.Drawable icon = activity.getDrawable(role.icon).mutate();
            icon.setTint(activity.getColor(R.color.accent));
            tile.setCompoundDrawablesWithIntrinsicBounds(null, icon, null, null);
            tile.setOnClickListener(v -> AppManager.launchRole(activity, role));
            tile.setOnLongClickListener(v -> {
                AppManager.choose(activity, role, null);
                return true;
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.setMargins(4, 4, 4, 4);
            row.addView(tile, p);
        }
    }

    void resume() {
        SharedPreferences prefs = Prefs.get(activity);
        boolean h24 = Prefs.is24h(activity);
        BaseActivity.clock((TextClock) root.findViewById(R.id.big_time), h24 ? "HH:mm" : "h:mm");
        BaseActivity.clock((TextClock) root.findViewById(R.id.big_ampm), "a");
        BaseActivity.clock((TextClock) root.findViewById(R.id.big_day), "EEEE");
        BaseActivity.clock((TextClock) root.findViewById(R.id.big_date), "d MMMM yyyy");
        BaseActivity.visible(root.findViewById(R.id.big_ampm), !h24);
        BaseActivity.visible(root.findViewById(R.id.weather_card),
                prefs.getBoolean(Prefs.SHOW_WEATHER, true));
        BaseActivity.visible(root.findViewById(R.id.music_card),
                prefs.getBoolean(Prefs.SHOW_MUSIC, true));
        BaseActivity.visible(root.findViewById(R.id.home_shortcuts),
                prefs.getBoolean(Prefs.SHOW_SHORTCUTS, true));
        weather();
    }

    void weather() {
        if (!Prefs.get(activity).getBoolean(Prefs.SHOW_WEATHER, true)) return;
        WeatherManager.refresh(activity, r -> {
            ((TextView) root.findViewById(R.id.weather_temp))
                    .setText(r.temperature == null ? "" : r.temperature);
            ((TextView) root.findViewById(R.id.weather_condition)).setText(r.condition);
            ((TextView) root.findViewById(R.id.weather_place)).setText(r.place);
            ((ImageView) root.findViewById(R.id.weather_icon)).setImageResource(r.icon);
        });
    }
}
