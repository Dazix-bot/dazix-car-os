package com.dazix.caros;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextClock;

/** Shared behaviour: screen scaling, full screen, wallpaper, status bar and dock. */
abstract class BaseActivity extends Activity {
    static final int TAB_HOME = 0, TAB_MUSIC = 1, TAB_NAV = 2, TAB_APPS = 3, TAB_SETTINGS = 4;
    private static final int[] DOCK = {R.id.dock_home, R.id.dock_music, R.id.dock_nav,
            R.id.dock_apps, R.id.dock_settings};
    private StatusController status;

    /** Makes the screen exactly 1024dp wide, whatever density the firmware reports. */
    @Override
    protected void attachBaseContext(Context base) {
        DisplayMetrics real = base.getResources().getDisplayMetrics();
        int width = Math.max(real.widthPixels, real.heightPixels);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.densityDpi = Math.round(160f * width / 1024f);
        config.fontScale = 1f;
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        status = new StatusController(this);
    }

    /** Call after setContentView. */
    void bindChrome() {
        status.bind();
        for (int i = 0; i < DOCK.length; i++) {
            final int tab = i;
            findViewById(DOCK[i]).setOnClickListener(v -> onDock(tab));
        }
    }

    abstract void onDock(int tab);

    void selectDock(int tab) {
        for (int i = 0; i < DOCK.length; i++) findViewById(DOCK[i]).setSelected(i == tab);
    }

    @Override
    protected void onStart() {
        super.onStart();
        status.start();
    }

    @Override
    protected void onStop() {
        status.stop();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Only the top bar is hidden. The navigation bar holds the unit's own buttons.
        if (Prefs.get(this).getBoolean(Prefs.FULLSCREEN, true)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
        Wallpaper.apply(this, findViewById(R.id.root));
        clock((TextClock) findViewById(R.id.status_time), Prefs.is24h(this) ? "HH:mm" : "h:mm a");
        clock((TextClock) findViewById(R.id.status_date), "EEE, d MMM");
    }

    static void clock(TextClock view, CharSequence format) {
        view.setFormat12Hour(format);
        view.setFormat24Hour(format);
    }

    static void visible(View v, boolean show) {
        v.setVisibility(show ? View.VISIBLE : View.GONE);
    }
}
