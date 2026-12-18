package com.momina.kairo;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class DetailActivity extends AppCompatActivity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final List<String> allEpisodes = new ArrayList<>();
    LinearLayout episodesContainer, commentsContainer, batchTabsRow;
    CommentDao commentDao;
    String animeId, animeTitle, videoToPlay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        animeId = getIntent().getStringExtra("id");
        animeTitle = getIntent().getStringExtra("title");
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
        batchTabsRow = findViewById(R.id.batchTabsRow);
        episodesContainer = findViewById(R.id.episodesContainer);
        commentsContainer = findViewById(R.id.commentsContainer);
        EditText commentInput = findViewById(R.id.commentInput);
        MaterialButton btnPostComment = findViewById(R.id.btnPostComment);

        tvTitle.setText(animeTitle);
        tvMeta.setText(info);
        tvSynopsis.setText(synopsis == null || synopsis.isEmpty() ? "No synopsis available for this series." : synopsis);
        Glide.with(this).load(img).placeholder(R.drawable.fg).into(poster);

        KairoDatabase db = KairoDatabase.getInstance(this);
        AnimeDao dao = db.animeDao();
        commentDao = db.commentDao();

        AnimeEntity existing = dao.getById(animeId);
        final boolean[] isFav = {existing != null && existing.isFavorite};

        AnimeEntity record = existing != null ? existing : new AnimeEntity(animeId, animeTitle, img, genres, synopsis, info);
        record.isWatched = true;
        record.timestamp = System.currentTimeMillis();
        dao.upsert(record);

        btnStream.setText("Watch Ep 1");
        btnDownload.setText("Download Episode Offline");
        btnFav.setText(isFav[0] ? "Saved in List" : "Add to My List");

        btnFav.setOnClickListener(v -> {
            isFav[0] = !isFav[0];
            record.isFavorite = isFav[0];
            record.timestamp = System.currentTimeMillis();
            dao.upsert(record);
            btnFav.setText(isFav[0] ? "Saved in List" : "Add to My List");
            Toast.makeText(this, isFav[0] ? "Added to My List" : "Removed from My List", Toast.LENGTH_SHORT).show();
        });

        videoToPlay = "https://" + "https://googleapis.com" + "/gtv-videos-bucket/sample/ForBiggerBlazes.mp4";

        btnStream.setOnClickListener(v ->
                startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", videoToPlay)));

        btnDownload.setOnClickListener(v ->
                DownloadHelper.startDownload(this, animeTitle, videoToPlay));

        String userName = getSharedPreferences("kairo_auth", MODE_PRIVATE).getString("user_name", "Member");
        btnPostComment.setOnClickListener(v -> {
            String text = commentInput.getText().toString().trim();
            if (!text.isEmpty()) {
                commentDao.insertComment(new CommentEntity(animeId, userName, text));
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
            addCardRow(commentsContainer, "No comments yet. Share your review below.", false);
            return;
        }
        for (CommentEntity c : list) {
            addCardRow(commentsContainer, c.username + "\n" + c.commentText, false);
        }
    }

    void loadEpisodes() {
        addCardRow(episodesContainer, "Loading episodes...", false);
        io.execute(() -> {
            List<String> fetched;
            try {
                fetched = AnimeNetwork.fetchSeriesEpisodes(animeId, animeTitle);
            } catch (Exception e) {
                fetched = new ArrayList<>();
                for (int i = 1; i <= 12; i++) {
                    fetched.add("Watch  |  Episode " + i + " - " + animeTitle);
                }
            }
            List<String> finalList = fetched;
            runOnUiThread(() -> {
                allEpisodes.clear();
                allEpisodes.addAll(finalList);
                buildBatchTabs();
                showEpisodePage(0);
            });
        });
    }

    void buildBatchTabs() {
        batchTabsRow.removeAllViews();
        int total = allEpisodes.size();
        int pageSize = 8;
        int pages = (int) Math.ceil(total / (double) pageSize);
        for (int p = 0; p < pages; p++) {
            int pageIdx = p;
            int start = p * pageSize + 1;
            int end = Math.min((p + 1) * pageSize, total);
            TextView tab = new TextView(this);
            tab.setText("Ep " + start + " - " + end);
            tab.setTextSize(12f);
            tab.setTypeface(Typeface.DEFAULT_BOLD);
            tab.setPadding(32, 16, 32, 16);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 18, 0);
            tab.setOnClickListener(v -> showEpisodePage(pageIdx));
            batchTabsRow.addView(tab, lp);
        }
    }

    void showEpisodePage(int pageIdx) {
        for (int i = 0; i < batchTabsRow.getChildCount(); i++) {
            TextView t = (TextView) batchTabsRow.getChildAt(i);
            if (i == pageIdx) {
                t.setBackgroundResource(R.drawable.badge_rating);
                t.setTextColor(Color.WHITE);
            } else {
                t.setBackgroundResource(R.drawable.bg);
                t.setTextColor(Color.parseColor("#C5C5D2"));
            }
        }
        episodesContainer.removeAllViews();
        int pageSize = 8;
        int start = pageIdx * pageSize;
        int end = Math.min(start + pageSize, allEpisodes.size());
        for (int i = start; i < end; i++) {
            addCardRow(episodesContainer, allEpisodes.get(i), true);
        }
    }

    void addCardRow(LinearLayout parent, String text, boolean clickable) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#E2E2EC"));
        tv.setTextSize(13.5f);
        tv.setPadding(34, 26, 34, 26);
        tv.setBackgroundResource(R.drawable.bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 12);
        if (clickable) {
            tv.setOnClickListener(v ->
                    startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", videoToPlay)));
        }
        parent.addView(tv, lp);
    }
}
