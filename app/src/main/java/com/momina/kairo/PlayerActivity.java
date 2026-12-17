package com.momina.kairo;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player;
    private String uri;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        uri = getIntent().getStringExtra("uri");
        player = new ExoPlayer.Builder(this).build();
        PlayerView view = new PlayerView(this);
        view.setBackgroundColor(0xFF000000);
        view.setPlayer(player);
        setContentView(view);
        player.setMediaItem(MediaItem.fromUri(uri));
        player.prepare();
        player.seekTo(getSharedPreferences("kairo", MODE_PRIVATE).getLong("pos" + uri, 0));
        player.play();
    }

    @Override protected void onStop() {
        super.onStop();
        long pos = player.getCurrentPosition() >= player.getDuration() - 3000 ? 0 : player.getCurrentPosition();
        getSharedPreferences("kairo", MODE_PRIVATE).edit().putLong("pos" + uri, pos).apply();
        player.pause();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        player.release();
    }
}
