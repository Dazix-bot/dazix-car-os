package com.dazix.caros;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

public class HomeInterceptorService extends AccessibilityService {

    private static final String[] STOCK_LAUNCHERS = {
            "com.nwd.launcher",
            "com.android.launcher3",
            "com.tw.carinfotainment",
            "com.ts.MainUI"
    };

    private long lastRedirectTime = 0;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkgName = event.getPackageName();
        if (pkgName == null) return;

        String currentPkg = pkgName.toString();
        if (currentPkg.equals(getPackageName())) return;

        for (String stock : STOCK_LAUNCHERS) {
            if (currentPkg.equals(stock)) {
                long now = System.currentTimeMillis();
                if (now - lastRedirectTime > 800) {
                    lastRedirectTime = now;
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                }
                break;
            }
        }
    }

    @Override
    public void onInterrupt() {}
}
