package com.dazix.caros;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.format.DateFormat;

/** All user settings, in one place. */
final class Prefs {
    static final String CLOCK = "clock";            // 0 system, 1 12h, 2 24h
    static final String WALLPAPER = "wallpaper";    // 0..2 presets, 3 custom image
    static final String SHOW_WEATHER = "show_weather";
    static final String SHOW_MUSIC = "show_music";
    static final String SHOW_SHORTCUTS = "show_shortcuts";
    static final String FULLSCREEN = "fullscreen";
    static final String WEATHER_MODE = "weather_mode"; // 0 not set, 1 city, 2 device location
    static final String WEATHER_LAT = "weather_lat";
    static final String WEATHER_LON = "weather_lon";
    static final String WEATHER_NAME = "weather_name";

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("dazix", Context.MODE_PRIVATE);
    }

    static boolean is24h(Context c) {
        int mode = get(c).getInt(CLOCK, 0);
        return mode == 0 ? DateFormat.is24HourFormat(c) : mode == 2;
    }
}
