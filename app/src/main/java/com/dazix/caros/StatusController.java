package com.dazix.caros;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import android.widget.ImageView;
import android.widget.TextView;

/** Wi-Fi, Bluetooth and internet indicators from public Android APIs. */
final class StatusController {
    private final Activity activity;
    private boolean registered;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            update();
        }
    };

    StatusController(Activity activity) {
        this.activity = activity;
    }

    void bind() {
        activity.findViewById(R.id.status_wifi).setOnClickListener(v -> AppManager.safeStart(
                activity, new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)));
        activity.findViewById(R.id.status_bt).setOnClickListener(
                v -> AppManager.launchRole(activity, ShortcutRole.BLUETOOTH));
    }

    void start() {
        IntentFilter f = new IntentFilter();
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        activity.registerReceiver(receiver, f);
        registered = true;
        update();
    }

    void stop() {
        if (registered) activity.unregisterReceiver(receiver);
        registered = false;
    }

    private void update() {
        int off = activity.getColor(R.color.divider);
        int on = activity.getColor(R.color.text_primary);
        int linked = activity.getColor(R.color.accent);
        int wifiColor = off, btColor = off;
        boolean online = false;
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) activity.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo active = cm.getActiveNetworkInfo();
            online = active != null && active.isConnected();
            WifiManager wifi = (WifiManager) activity.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wifi != null && wifi.isWifiEnabled()) {
                boolean joined = online && active.getType() == ConnectivityManager.TYPE_WIFI;
                wifiColor = joined ? linked : on;
            }
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            if (bt != null && bt.isEnabled()) {
                boolean connected =
                        bt.getProfileConnectionState(BluetoothProfile.A2DP)
                                == BluetoothProfile.STATE_CONNECTED
                        || bt.getProfileConnectionState(BluetoothProfile.HEADSET)
                                == BluetoothProfile.STATE_CONNECTED;
                btColor = connected ? linked : on;
            }
        } catch (RuntimeException ignored) {
            // Some firmware blocks these queries; the icons then stay dimmed.
        }
        ((ImageView) activity.findViewById(R.id.status_wifi)).setColorFilter(wifiColor);
        ((ImageView) activity.findViewById(R.id.status_bt)).setColorFilter(btColor);
        ((TextView) activity.findViewById(R.id.status_net)).setText(online ? "ONLINE" : "OFFLINE");
    }
}
