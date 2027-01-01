package com.dazix.caros;

import android.content.ComponentName;
import android.graphics.Bitmap;

final class AppEntry {
    final String label;
    final ComponentName component;
    final Bitmap icon;
    final boolean system;

    AppEntry(String label, ComponentName component, Bitmap icon, boolean system) {
        this.label = label;
        this.component = component;
        this.icon = icon;
        this.system = system;
    }
}
