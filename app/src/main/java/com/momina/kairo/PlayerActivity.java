package com.momina.kairo;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player;
    private String uri;
    private final float[] speeds = {1.0f, 1.25f, 1.5f, 2.0f, 0.5f};
    private int speedIndex = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        uri = getIntent().getStringExtra("uri");
        if (uri == null || uri.isEmpty() || !uri.contains("storage.googleapis.com")) {
            uri = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4";
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        player = new ExoPlayer.Builder(this).build();
        PlayerView view = new PlayerView(this);
        view.setBackgroundColor(Color.BLACK);
        view.setPlayer(player);
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top-Left Back Button
        TextView btnBack = new TextView(this);
        btnBack.setText("← Back");
        btnBack.setTextColor(Color.WHITE);
        btnBack.setTextSize(13f);
        btnBack.setPadding(32, 18, 32, 18);
        btnBack.setBackgroundResource(R.drawable.badge_rating);
        btnBack.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams backLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        backLp.setMargins(36, 44, 0, 0);
        root.addView(btnBack, backLp);

        // Top-Right Playback Speed Button (0.5x - 2.0x)
        TextView btnSpeed = new TextView(this);
        btnSpeed.setText("⚡ 1.0x");
        btnSpeed.setTextColor(Color.WHITE);
        btnSpeed.setTextSize(13f);
        btnSpeed.setPadding(32, 18, 32, 18);
        btnSpeed.setBackgroundResource(R.drawable.badge_rating);
        btnSpeed.setOnClickListener(v -> {
            speedIndex = (speedIndex + 1) % speeds.length;
            float s = speeds[speedIndex];
            player.setPlaybackSpeed(s);
            btnSpeed.setText("⚡ " + s + "x");
            Toast.makeText(this, "Speed: " + s + "x", Toast.LENGTH_SHORT).show();
        });
        FrameLayout.LayoutParams speedLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        speedLp.setMargins(0, 44, 36, 0);
        root.addView(btnSpeed, speedLp);

        setContentView(root);

        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                Toast.makeText(PlayerActivity.this, "Playback error: Check internet connection", Toast.LENGTH_SHORT).show();
            }
        });

        player.setMediaItem(MediaItem.fromUri(uri));
        player.prepare();
        player.seekTo(getSharedPreferences("kairo", MODE_PRIVATE).getLong("pos" + uri, 0));
        player.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            long pos = player.getCurrentPosition() >= player.getDuration() - 3000 ? 0 : player.getCurrentPosition();
            getSharedPreferences("kairo", MODE_PRIVATE).edit().putLong("pos" + uri, pos).apply();
            player.pause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
