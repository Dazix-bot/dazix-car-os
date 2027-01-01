package com.dazix.caros;

enum ShortcutRole {
    MAPS("Maps", R.drawable.ic_map),
    BLUETOOTH("Bluetooth", R.drawable.ic_bluetooth),
    MUSIC("Music", R.drawable.ic_music),
    RADIO("Radio", R.drawable.ic_radio),
    SETTINGS("Settings", R.drawable.ic_settings),
    FILES("File Manager", R.drawable.ic_folder);

    final String title;
    final int icon;

    ShortcutRole(String title, int icon) {
        this.title = title;
        this.icon = icon;
    }
}
