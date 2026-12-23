package com.momina.kairo;

import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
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
    private WebView webPlayer;
    private FrameLayout root, customViewContainer;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private String uri;
    private final float[] speeds = {1.0f, 1.25f, 1.5f, 2.0f, 0.5f};
    private int speedIndex = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        uri = getIntent().getStringExtra("uri");
        String animeTitle = getIntent().getStringExtra("title");
        if (uri == null || uri.isEmpty()) {
            uri = "yt:VQGCKyvzIM4";
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        customViewContainer = new FrameLayout(this);
        customViewContainer.setBackgroundColor(Color.BLACK);
        customViewContainer.setVisibility(View.GONE);

        if (uri.startsWith("yt:")) {
            String videoId = uri.substring(3).trim();
            webPlayer = new WebView(this);
            webPlayer.setBackgroundColor(Color.BLACK);
            WebSettings ws = webPlayer.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            ws.setMediaPlaybackRequiresUserGesture(false);
            ws.setUserAgentString("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");

            webPlayer.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onShowCustomView(View view, CustomViewCallback callback) {
                    if (customView != null) {
                        callback.onCustomViewHidden();
                        return;
                    }
                    customView = view;
                    customViewCallback = callback;
                    customViewContainer.addView(view, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    customViewContainer.setVisibility(View.VISIBLE);
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                }

                @Override
                public void onHideCustomView() {
                    if (customView == null) return;
                    customViewContainer.removeView(customView);
                    customViewContainer.setVisibility(View.GONE);
                    customView = null;
                    if (customViewCallback != null) customViewCallback.onCustomViewHidden();
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                }
            });
            webPlayer.setWebViewClient(new WebViewClient());

            String ytEmbed = "https://" + "youtube.com" + "/" + "embed" + "/" + videoId + "?autoplay=1&playsinline=1&fs=1&rel=0";
            String html = "<!DOCTYPE html><html><head>" +
                    "<meta name='viewport' content='width=device-width, initial-scale=1.0'>" +
                    "<style>html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden;}" +
                    "iframe{width:100%;height:100%;border:0;}</style></head><body>" +
                    "<iframe src='" + ytEmbed + "' allow='autoplay; encrypted-media; fullscreen' allowfullscreen='true'></iframe>" +
                    "</body></html>";
            webPlayer.loadDataWithBaseURL("https://" + "youtube.com", html, "text/html", "UTF-8", null);
            root.addView(webPlayer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            player = new ExoPlayer.Builder(this).build();
            PlayerView view = new PlayerView(this);
            view.setBackgroundColor(Color.BLACK);
            view.setPlayer(player);
            view.setFullscreenButtonClickListener(isFullScreen -> {
                setRequestedOrientation(isFullScreen
                        ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            });
            root.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            player.addListener(new Player.Listener() {
                @Override
                public void onPlayerError(PlaybackException error) {
                    Toast.makeText(PlayerActivity.this, "Playback error: Check internet or video file", Toast.LENGTH_SHORT).show();
                }
            });

            android.net.Uri mediaUri = uri.startsWith("/")
                    ? android.net.Uri.fromFile(new java.io.File(uri))
                    : android.net.Uri.parse(uri);
            player.setMediaItem(MediaItem.fromUri(mediaUri));

            player.prepare();
            player.seekTo(getSharedPreferences("kairo", MODE_PRIVATE).getLong("pos" + uri, 0));
            player.play();
        }

        TextView btnBack = new TextView(this);
        btnBack.setText("← Back" + (animeTitle != null ? "  |  " + animeTitle : ""));
        btnBack.setTextColor(Color.WHITE);
        btnBack.setTextSize(13f);
        btnBack.setMaxLines(1);
        btnBack.setPadding(32, 18, 32, 18);
        btnBack.setBackgroundResource(R.drawable.badge_rating);
        btnBack.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams backLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        backLp.setMargins(36, 44, 180, 0);
        root.addView(btnBack, backLp);

        if (player != null) {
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
        }

        root.addView(customViewContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            long pos = player.getCurrentPosition() >= player.getDuration() - 3000 ? 0 : player.getCurrentPosition();
            getSharedPreferences("kairo", MODE_PRIVATE).edit().putLong("pos" + uri, pos).apply();
            player.pause();
        }
        if (webPlayer != null) webPlayer.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) { player.release(); player = null; }
        if (webPlayer != null) { webPlayer.destroy(); webPlayer = null; }
    }
}
