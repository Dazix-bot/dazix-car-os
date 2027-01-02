package com.dazix.caros;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** The HOME activity. Four pages share one status bar and dock. */
public class MainActivity extends BaseActivity {
    static final String EXTRA_TAB = "tab";

    private final View[] pages = new View[4];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private DashboardPanel dashboard;
    private AppsPanel apps;
    private MusicController music;
    private MusicView card;
    private MusicView player;
    private int tab = TAB_HOME;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            card.progress();
            player.progress();
            if (music.isPlaying()) handler.postDelayed(this, 1000);
        }
    };

    private final Runnable weatherTick = new Runnable() {
        @Override
        public void run() {
            dashboard.weather();
            handler.postDelayed(this, 30 * 60 * 1000);
        }
    };

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            AppManager.invalidate();
            apps.reload();
            navigationList();
        }
    };

    private static boolean welcomeShown = false;
    private static long lastPausedTime = 0;
    private static long lastHeartbeat = System.currentTimeMillis();
    private final Runnable heartbeatRunnable = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            if (now - lastHeartbeat > 15000) {
                lastHeartbeat = now;
                startActivity(new Intent(MainActivity.this, WelcomeActivity.class));
                finish();
                return;
            }
            lastHeartbeat = now;
            handler.postDelayed(this, 3000);
        }
    };
    private static long screenOffTime = 0;
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                screenOffTime = System.currentTimeMillis();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                if (screenOffTime > 0 && (System.currentTimeMillis() - screenOffTime) > 30000) {
                    screenOffTime = 0;
                    startActivity(new Intent(MainActivity.this, WelcomeActivity.class));
                    finish();
                }
            }
        }
    };
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!welcomeShown) { welcomeShown = true;
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        IntentFilter sf = new IntentFilter();
        sf.addAction(Intent.ACTION_SCREEN_OFF);
        sf.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screenReceiver, sf);
        bindChrome();
        pages[TAB_HOME] = findViewById(R.id.panel_home);
        pages[TAB_MUSIC] = findViewById(R.id.panel_music);
        pages[TAB_NAV] = findViewById(R.id.panel_nav);
        pages[TAB_APPS] = findViewById(R.id.panel_apps);

        music = new MusicController(this, this::renderMusic);
        card = new MusicView(pages[TAB_HOME].findViewById(R.id.music_card), music);
        player = new MusicView(pages[TAB_MUSIC], music);
        dashboard = new DashboardPanel(this, pages[TAB_HOME]);
        apps = new AppsPanel(this, pages[TAB_APPS]);
        findViewById(R.id.nav_maps).setOnClickListener(
                v -> AppManager.launchRole(this, ShortcutRole.MAPS));

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(packages, f);

        apps.reload();
        navigationList();
        show(getIntent().getIntExtra(EXTRA_TAB,
                state == null ? TAB_HOME : state.getInt(EXTRA_TAB, TAB_HOME)));
    }

    @Override
    protected void onPause() {
        super.onPause();
        lastPausedTime = System.currentTimeMillis();
    }


    @Override
    protected void onDestroy() {
        try { unregisterReceiver(packages); } catch (IllegalArgumentException ignored) {}
        try { unregisterReceiver(screenReceiver); } catch (IllegalArgumentException ignored) {}
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(EXTRA_TAB, tab);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        show(intent.getIntExtra(EXTRA_TAB, TAB_HOME));
    }

    @Override
    protected void onStart() {
        super.onStart();
        music.start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lastPausedTime > 0 && (System.currentTimeMillis() - lastPausedTime) > 30000) {
            lastPausedTime = 0;
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }
        dashboard.resume();
        lastHeartbeat = System.currentTimeMillis();
        handler.removeCallbacks(heartbeatRunnable);
        handler.postDelayed(heartbeatRunnable, 3000);
        renderMusic();
        handler.removeCallbacks(weatherTick);
        handler.postDelayed(weatherTick, 30 * 60 * 1000);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(weatherTick);
        music.stop();
        super.onStop();
    }

    private void renderMusic() {
        if (card == null || player == null) return;
        card.render();
        player.render();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == DashboardPanel.REQUEST_LOCATION) dashboard.weather();
    }

    @Override
    void onDock(int target) {
        if (target == TAB_SETTINGS) {
            startActivity(new Intent(this, SettingsActivity.class));
        } else {
            show(target);
        }
    }

    private void show(int target) {
        if (target < 0 || target >= pages.length) target = TAB_HOME;
        boolean changed = target != tab;
        tab = target;
        for (int i = 0; i < pages.length; i++) visible(pages[i], i == tab);
        if (changed) {
            pages[tab].setAlpha(0f);
            pages[tab].animate().alpha(1f).setDuration(120);
        }
        selectDock(tab);
        if (tab != TAB_APPS) {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(pages[TAB_APPS].getWindowToken(), 0);
        }
    }

    private void navigationList() {
        LinearLayout list = findViewById(R.id.nav_list);
        list.removeAllViews();
        List<NavigationManager.NavApp> found = NavigationManager.find(this);
        if (found.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(R.string.no_nav);
            none.setTextColor(getColor(R.color.text_secondary));
            list.addView(none);
        }
        for (NavigationManager.NavApp app : found) {
            View row = getLayoutInflater().inflate(R.layout.item_row, list, false);
            ((TextView) row.findViewById(R.id.row_title)).setText(app.label);
            ((TextView) row.findViewById(R.id.row_summary)).setText("Open");
            row.setOnClickListener(v -> AppManager.launch(this, app.component));
            list.addView(row);
        }
    }

    /** Home has nowhere to go back to. */
    @Override
    public void onBackPressed() {
        if (tab != TAB_HOME) show(TAB_HOME);
    }
}
