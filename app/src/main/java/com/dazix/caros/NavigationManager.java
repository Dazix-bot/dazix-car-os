package com.dazix.caros;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Hands navigation to installed apps. There is no built-in map engine. */
final class NavigationManager {
    private static final String GOOGLE_MAPS = "com.google.android.apps.maps";

    static final class NavApp {
        final String label;
        final ComponentName component;

        NavApp(String label, ComponentName component) {
            this.label = label;
            this.component = component;
        }
    }

    /** Apps that declare they can open a geo: location. */
    static List<NavApp> find(Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, NavApp> found = new LinkedHashMap<>();
        Intent geo = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
        for (ResolveInfo r : pm.queryIntentActivities(geo, 0)) {
            String pkg = r.activityInfo.packageName;
            Intent open = pm.getLaunchIntentForPackage(pkg);
            if (open != null && open.getComponent() != null) {
                String label = String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm));
                found.put(pkg, new NavApp(label, open.getComponent()));
            }
        }
        return new ArrayList<>(found.values());
    }

    static void openMaps(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent maps = pm.getLaunchIntentForPackage(GOOGLE_MAPS);
        if (maps != null) {
            AppManager.safeStart(c, maps);
            return;
        }
        List<NavApp> apps = find(c);
        if (!apps.isEmpty()) {
            AppManager.launch(c, apps.get(0).component);
        } else {
            AppManager.safeStart(c, new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")));
        }
    }
}
