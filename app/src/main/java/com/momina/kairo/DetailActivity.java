package com.momina.kairo;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import org.json.*;
import java.net.*;
import java.util.List;
import java.util.concurrent.*;

public class DetailActivity extends AppCompatActivity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    LinearLayout episodesContainer, commentsContainer;
    CommentDao commentDao;
    String animeId, videoToPlay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        animeId = getIntent().getStringExtra("id");
        String title = getIntent().getStringExtra("title");
        String img = getIntent().getStringExtra("img");
        String genres = getIntent().getStringExtra("genres");
        String synopsis = getIntent().getStringExtra("synopsis");
        String info = getIntent().getStringExtra("info");

        ImageView poster = findViewById(R.id.detailPoster);
        TextView tvTitle = findViewById(R.id.detailTitle);
        TextView tvMeta = findViewById(R.id.detailMeta);
        TextView tvSynopsis = findViewById(R.id.detailSynopsis);
        MaterialButton btnStream = findViewById(R.id.btnStream);
        MaterialButton btnFav = findViewById(R.id.btnFav);
        MaterialButton btnDownload = findViewById(R.id.btnDownload);
        episodesContainer = findViewById(R.id.episodesContainer);
        commentsContainer = findViewById(R.id.commentsContainer);
        EditText commentInput = findViewById(R.id.commentInput);
        MaterialButton btnPostComment = findViewById(R.id.btnPostComment);

        tvTitle.setText(title);
        tvMeta.setText(info);
        tvSynopsis.setText(synopsis == null || synopsis.isEmpty() ? "No synopsis available." : synopsis);
        Glide.with(this).load(img).placeholder(R.drawable.fg).into(poster);

        KairoDatabase db = KairoDatabase.getInstance(this);
        AnimeDao dao = db.animeDao();
        commentDao = db.commentDao();

        AnimeEntity existing = dao.getById(animeId);
        final boolean[] isFav = {existing != null && existing.isFavorite};

        AnimeEntity record = existing != null ? existing : new AnimeEntity(animeId, title, img, genres, synopsis, info);
        record.isWatched = true;
        record.timestamp = System.currentTimeMillis();
        dao.upsert(record);

        btnFav.setText(isFav[0] ? "♥ Favorited" : "♡ Favorite");
        btnFav.setOnClickListener(v -> {
            isFav[0] = !isFav[0];
            record.isFavorite = isFav[0];
            record.timestamp = System.currentTimeMillis();
            dao.upsert(record);
            btnFav.setText(isFav[0] ? "♥ Favorited" : "♡ Favorite");
            Toast.makeText(this, isFav[0] ? "Added to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
        });

        videoToPlay = "https://" + "https://googleapis.com";

        btnStream.setOnClickListener(v ->
                startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", videoToPlay)));

        btnDownload.setOnClickListener(v ->
                DownloadHelper.startDownload(this, title, videoToPlay));

        btnPostComment.setOnClickListener(v -> {
            String text = commentInput.getText().toString().trim();
            if (!text.isEmpty()) {
                commentDao.insertComment(new CommentEntity(animeId, "Momina (You)", text));
                commentInput.setText("");
                refreshComments();
            }
        });

        refreshComments();
        loadEpisodes();
    }

    void refreshComments() {
        commentsContainer.removeAllViews();
        List<CommentEntity> list = commentDao.getComments(animeId);
        if (list.isEmpty()) {
            addCardRow(commentsContainer, "No comments yet. Be the first to share your thoughts!", false);
            return;
        }
        for (CommentEntity c : list) {
            addCardRow(commentsContainer, "👤 " + c.username + "\n" + c.commentText, false);
        }
    }

    void loadEpisodes() {
        addCardRow(episodesContainer, "Loading episodes...", false);
        String epUrl = "https://" + "api.jikan.moe/v4/anime/" + animeId + "/episodes";
        io.execute(() -> {
            try {
                JSONArray data = new JSONObject(MainActivity.read((HttpURLConnection) new URL(epUrl).openConnection())).getJSONArray("data");
                runOnUiThread(() -> {
                    episodesContainer.removeAllViews();
                    if (data.length() == 0) {
                        addCardRow(episodesContainer, "▶ Episode 1: Full Premiere", true);
                        return;
                    }
                    int max = Math.min(data.length(), 12);
                    for (int i = 0; i < max; i++) {
                        JSONObject ep = data.optJSONObject(i);
                        int num = ep != null ? ep.optInt("mal_id", i + 1) : (i + 1);
                        String epTitle = ep != null ? ep.optString("title", "Episode " + num) : ("Episode " + num);
                        addCardRow(episodesContainer, "▶ Episode " + num + " • " + epTitle, true);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    episodesContainer.removeAllViews();
                    addCardRow(episodesContainer, "▶ Episode 1: Pilot Episode", true);
                    addCardRow(episodesContainer, "▶ Episode 2: The Journey Begins", true);
                });
            }
        });
    }

    void addCardRow(LinearLayout parent, String text, boolean clickable) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#E2E2EC"));
        tv.setTextSize(13.5f);
        tv.setPadding(34, 28, 34, 28);
        tv.setBackgroundResource(R.drawable.bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 14);
        if (clickable) {
            tv.setOnClickListener(v ->
                    startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", videoToPlay)));
        }
        parent.addView(tv, lp);
    }
}
