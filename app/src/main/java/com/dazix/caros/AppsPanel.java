package com.dazix.caros;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The app drawer: grid, search, frequently used and refresh. */
final class AppsPanel {
    private final BaseActivity activity;
    private final View root;
    private final EditText search;
    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private boolean frequent;

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View view, ViewGroup parent) {
            if (view == null) {
                view = activity.getLayoutInflater().inflate(R.layout.item_app, parent, false);
            }
            AppEntry app = shown.get(position);
            ((ImageView) view.findViewById(R.id.app_icon)).setImageBitmap(app.icon);
            ((TextView) view.findViewById(R.id.app_label)).setText(app.label);
            return view;
        }
    };

    AppsPanel(BaseActivity activity, View root) {
        this.activity = activity;
        this.root = root;
        search = root.findViewById(R.id.app_search);
        GridView grid = root.findViewById(R.id.app_grid);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, position, id) ->
                AppManager.launch(activity, shown.get(position).component));
        grid.setOnItemLongClickListener((p, v, position, id) -> {
            options(shown.get(position));
            return true;
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        root.findViewById(R.id.app_all).setOnClickListener(v -> mode(false));
        root.findViewById(R.id.app_frequent).setOnClickListener(v -> mode(true));
        root.findViewById(R.id.app_refresh).setOnClickListener(v -> {
            AppManager.invalidate();
            reload();
        });
        mode(false);
    }

    private void mode(boolean useFrequent) {
        frequent = useFrequent;
        root.findViewById(R.id.app_all).setSelected(!frequent);
        root.findViewById(R.id.app_frequent).setSelected(frequent);
        filter();
    }

    void reload() {
        AppManager.load(activity, apps -> {
            all.clear();
            all.addAll(apps);
            filter();
        });
    }

    private void filter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        for (AppEntry app : all) {
            if (frequent && AppManager.launches(activity, app.component) == 0) continue;
            if (app.label.toLowerCase(Locale.getDefault()).contains(q)) shown.add(app);
        }
        if (frequent) {
            Collections.sort(shown, (a, b) -> AppManager.launches(activity, b.component)
                    - AppManager.launches(activity, a.component));
        }
        adapter.notifyDataSetChanged();
        BaseActivity.visible(root.findViewById(R.id.app_empty), shown.isEmpty() && !all.isEmpty());
    }

    private void options(AppEntry app) {
        ShortcutRole[] roles = ShortcutRole.values();
        String[] items = new String[roles.length + 1];
        for (int i = 0; i < roles.length; i++) items[i] = "Use as " + roles[i].title + " shortcut";
        items[roles.length] = "App info";
        new AlertDialog.Builder(activity)
                .setTitle(app.label)
                .setItems(items, (d, which) -> {
                    if (which < roles.length) {
                        AppManager.assign(activity, roles[which], app.component);
                    } else {
                        AppManager.safeStart(activity, new Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", app.component.getPackageName(), null)));
                    }
                })
                .show();
    }
}
