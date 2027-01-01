package com.dazix.caros;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Finds installed apps, launches them and resolves the six named shortcuts. */
final class AppManager {
    interface Listener {
        void onApps(List<AppEntry> apps);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static List<AppEntry> cache;

    static void invalidate() {
        cache = null;
    }

    static void load(Context context, Listener listener) {
        if (cache != null) {
            listener.onApps(cache);
            return;
        }
        final Context c = context.getApplicationContext();
        WORKER.execute(() -> {
            final List<AppEntry> result = query(c);
            MAIN.post(() -> {
                cache = result;
                listener.onApps(result);
            });
        });
    }

    private static List<AppEntry> query(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<AppEntry> out = new ArrayList<>();
        try {
            for (ResolveInfo info : pm.queryIntentActivities(main, 0)) {
                String pkg = info.activityInfo.packageName;
                if (pkg.equals(c.getPackageName())) continue;
                boolean system = (info.activityInfo.applicationInfo.flags
                        & ApplicationInfo.FLAG_SYSTEM) != 0;
                out.add(new AppEntry(String.valueOf(info.loadLabel(pm)),
                        new ComponentName(pkg, info.activityInfo.name),
                        bitmap(info.loadIcon(pm)), system));
            }
        } catch (RuntimeException | OutOfMemoryError ignored) {
            // Keep whatever was collected.
        }
        final Collator collator = Collator.getInstance();
        Collections.sort(out, (a, b) -> collator.compare(a.label, b.label));
        return out;
    }

    /** Icons are redrawn small so large APK artwork does not stay in memory. */
    private static Bitmap bitmap(Drawable d) {
        Bitmap b = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 72, 72);
        d.draw(new Canvas(b));
        return b;
    }

    static int launches(Context c, ComponentName name) {
        return Prefs.get(c).getInt("count_" + name.flattenToString(), 0);
    }

    static boolean launch(Context c, ComponentName name) {
        Intent i = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        boolean ok = safeStart(c, i);
        if (ok) {
            Prefs.get(c).edit()
                    .putInt("count_" + name.flattenToString(), launches(c, name) + 1).apply();
        }
        return ok;
    }

    static boolean safeStart(Context c, Intent intent) {
        try {
            c.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(c, "Not available on this unit", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    static String assigned(Context c, ShortcutRole role) {
        return Prefs.get(c).getString("role_" + role.name(), null);
    }

    static void assign(Context c, ShortcutRole role, ComponentName name) {
        Prefs.get(c).edit().putString("role_" + role.name(),
                name == null ? null : name.flattenToString()).apply();
    }

    private static boolean installed(Context c, ComponentName name) {
        try {
            return c.getPackageManager().getActivityInfo(name, 0).enabled;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** User's choice first, then standard intents, then a match on the app's visible name. */
    static void launchRole(Context c, ShortcutRole role) {
        String saved = assigned(c, role);
        if (saved != null) {
            ComponentName name = ComponentName.unflattenFromString(saved);
            if (name != null && installed(c, name)) {
                launch(c, name);
                return;
            }
        }
        switch (role) {
            case MAPS:
                NavigationManager.openMaps(c);
                return;
            case SETTINGS:
                safeStart(c, new Intent(android.provider.Settings.ACTION_SETTINGS));
                return;
            default:
                load(c, apps -> {
                    AppEntry match = guess(apps, role);
                    if (match != null) {
                        launch(c, match.component);
                    } else if (role == ShortcutRole.BLUETOOTH) {
                        safeStart(c, new Intent(
                                android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
                    } else {
                        choose(c, role, null);
                    }
                });
        }
    }

    private static AppEntry guess(List<AppEntry> apps, ShortcutRole role) {
        String pattern;
        switch (role) {
            case BLUETOOTH: pattern = ".*(bluetooth|\\bbt\\b).*"; break;
            case MUSIC: pattern = ".*music.*"; break;
            case RADIO: pattern = ".*(radio|\\bfm\\b).*"; break;
            case FILES: pattern = ".*(file|explorer).*"; break;
            default: return null;
        }
        AppEntry fallback = null;
        for (AppEntry app : apps) {
            if (!app.label.toLowerCase(Locale.ROOT).matches(pattern)) continue;
            if (app.system) return app;   // factory app wins over a downloaded one
            if (fallback == null) fallback = app;
        }
        return fallback;
    }

    /** Lets the user pick which installed app a shortcut opens. */
    static void choose(Context activity, ShortcutRole role, Runnable done) {
        load(activity, apps -> {
            String[] labels = new String[apps.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = apps.get(i).label;
            try {
                new AlertDialog.Builder(activity)
                        .setTitle("Choose app for " + role.title)
                        .setItems(labels, (d, which) -> {
                            assign(activity, role, apps.get(which).component);
                            if (done != null) done.run();
                        })
                        .setNeutralButton("Automatic", (d, which) -> {
                            assign(activity, role, null);
                            if (done != null) done.run();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            } catch (RuntimeException ignored) {
                // The screen was closed while the app list was loading.
            }
        });
    }
}
