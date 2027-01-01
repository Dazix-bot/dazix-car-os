package com.dazix.caros;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;

import java.util.List;

/** Reads the real media session; never invents track details. */
final class MusicController {
    interface Listener {
        void onMusicChanged();
    }

    private final Context context;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaSessionManager manager;
    private MediaController active;
    private boolean listening;
    private Bitmap art;

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            listener.onMusicChanged();
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            readArt(metadata);
            listener.onMusicChanged();
        }

        @Override
        public void onSessionDestroyed() {
            refresh();
        }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions =
            controllers -> pick(controllers);

    MusicController(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    private ComponentName component() {
        return new ComponentName(context, MediaListenerService.class);
    }

    boolean hasAccess() {
        String enabled = Settings.Secure.getString(context.getContentResolver(),
                "enabled_notification_listeners");
        return enabled != null && enabled.contains(component().flattenToString());
    }

    void start() {
        if (hasAccess()) {
            try {
                manager = (MediaSessionManager)
                        context.getSystemService(Context.MEDIA_SESSION_SERVICE);
                manager.addOnActiveSessionsChangedListener(sessions, component(), handler);
                listening = true;
            } catch (RuntimeException e) {
                listening = false;
            }
        }
        refresh();
    }

    void stop() {
        if (listening) manager.removeOnActiveSessionsChangedListener(sessions);
        listening = false;
        if (active != null) active.unregisterCallback(callback);
        active = null;
        art = null;
    }

    private void refresh() {
        List<MediaController> list = null;
        if (listening) {
            try {
                list = manager.getActiveSessions(component());
            } catch (SecurityException ignored) {
                // Access was withdrawn.
            }
        }
        pick(list);
    }

    private void pick(List<MediaController> list) {
        MediaController next = null;
        if (list != null) {
            for (MediaController c : list) {
                PlaybackState s = c.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) {
                    next = c;
                    break;
                }
            }
            if (next == null && !list.isEmpty()) next = list.get(0);
        }
        if (active != null) active.unregisterCallback(callback);
        active = next;
        art = null;
        if (active != null) {
            active.registerCallback(callback, handler);
            readArt(active.getMetadata());
        }
        listener.onMusicChanged();
    }

    private void readArt(MediaMetadata m) {
        art = null;
        if (m == null) return;
        Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (b != null && Math.max(b.getWidth(), b.getHeight()) > 360) {
            float s = 360f / Math.max(b.getWidth(), b.getHeight());
            b = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * s)),
                    Math.max(1, Math.round(b.getHeight() * s)), true);
        }
        art = b;
    }

    private String text(String key) {
        MediaMetadata m = active == null ? null : active.getMetadata();
        CharSequence v = m == null ? null : m.getText(key);
        return v == null || v.length() == 0 ? null : v.toString();
    }

    String title() {
        return text(MediaMetadata.METADATA_KEY_TITLE);
    }

    String artist() {
        String a = text(MediaMetadata.METADATA_KEY_ARTIST);
        return a != null ? a : text(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
    }

    Bitmap art() {
        return art;
    }

    boolean isPlaying() {
        PlaybackState s = active == null ? null : active.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    /** Milliseconds, or 0 when the player does not say. */
    long duration() {
        MediaMetadata m = active == null ? null : active.getMetadata();
        return m == null ? 0 : Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
    }

    long position() {
        PlaybackState s = active == null ? null : active.getPlaybackState();
        if (s == null || s.getPosition() < 0) return -1;
        long p = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING && s.getLastPositionUpdateTime() > 0) {
            p += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                    * s.getPlaybackSpeed());
        }
        return p;
    }

    void previous() {
        if (active != null) active.getTransportControls().skipToPrevious();
        else key(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
    }

    void next() {
        if (active != null) active.getTransportControls().skipToNext();
        else key(KeyEvent.KEYCODE_MEDIA_NEXT);
    }

    void playPause() {
        if (active == null) key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        else if (isPlaying()) active.getTransportControls().pause();
        else active.getTransportControls().play();
    }

    /** Standard media button, for players when session access is off. */
    private void key(int code) {
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    void openPlayer() {
        Intent i = active == null ? null
                : context.getPackageManager().getLaunchIntentForPackage(active.getPackageName());
        if (i != null) AppManager.safeStart(context, i);
        else AppManager.launchRole(context, ShortcutRole.MUSIC);
    }

    /** False if the firmware has removed the notification access screen. */
    static boolean requestAccess(Context c) {
        return AppManager.safeStart(c,
                new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
    }
}
