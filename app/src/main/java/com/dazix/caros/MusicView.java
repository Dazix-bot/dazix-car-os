package com.dazix.caros;

import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Locale;

/** Binds one music panel (dashboard card or full page) to the controller. */
final class MusicView {
    private final View root;
    private final MusicController music;

    MusicView(View root, MusicController music) {
        this.root = root;
        this.music = music;
        root.findViewById(R.id.music_prev).setOnClickListener(v -> music.previous());
        root.findViewById(R.id.music_play).setOnClickListener(v -> music.playPause());
        root.findViewById(R.id.music_next).setOnClickListener(v -> music.next());
        root.findViewById(R.id.music_art).setOnClickListener(v -> music.openPlayer());
        root.findViewById(R.id.music_action).setOnClickListener(v -> {
            if (music.hasAccess() || !MusicController.requestAccess(root.getContext())) {
                music.openPlayer();
            }
        });
    }

    void render() {
        String title = music.title();
        String artist = music.artist();
        boolean access = music.hasAccess();
        text(R.id.music_title, title != null ? title : "No track information");
        text(R.id.music_artist, artist != null ? artist
                : title != null ? "" : access ? "Start a player to see it here"
                : "Allow access to show the song");
        ((TextView) root.findViewById(R.id.music_action))
                .setText(access ? "OPEN MUSIC APP" : "SHOW SONG INFO");

        ImageView art = root.findViewById(R.id.music_art);
        if (music.art() != null) {
            art.setImageBitmap(music.art());
            art.clearColorFilter();
        } else {
            art.setImageResource(R.drawable.ic_music);
            art.setColorFilter(root.getContext().getColor(R.color.divider));
        }
        ((ImageButton) root.findViewById(R.id.music_play))
                .setImageResource(music.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        progress();
    }

    void progress() {
        long total = music.duration();
        long now = music.position();
        boolean known = total > 0 && now >= 0;
        ProgressBar bar = root.findViewById(R.id.music_progress);
        bar.setVisibility(known ? View.VISIBLE : View.INVISIBLE);
        if (known) bar.setProgress((int) (Math.min(now, total) * 1000 / total));
        TextView time = root.findViewById(R.id.music_time);
        if (time != null) time.setText(known ? mmss(Math.min(now, total)) + " / " + mmss(total) : "");
    }

    private void text(int id, String value) {
        ((TextView) root.findViewById(id)).setText(value);
    }

    private static String mmss(long ms) {
        return String.format(Locale.US, "%d:%02d", ms / 60000, ms / 1000 % 60);
    }
}
