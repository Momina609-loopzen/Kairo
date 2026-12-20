package com.momina.kairo;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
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

        animeId = getIntent().getStringExtra("id");
        animeTitle = getIntent().getStringExtra("title");
        String img = getIntent().getStringExtra("img");
        String genres = getIntent().getStringExtra("genres");
        String synopsis = getIntent().getStringExtra("synopsis");
        String info = getIntent().getStringExtra("info");

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0F1016"));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(42, 42, 42, 48);

        // Poster Card
        FrameLayout posterBox = new FrameLayout(this);
        posterBox.setBackground(roundBox("#1A1C29", "#2F324A", 36f));
        posterBox.setClipToOutline(true);
        ImageView poster = new ImageView(this);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        posterBox.addView(poster, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 580));
        root.addView(posterBox);
        Glide.with(this).load(img).into(poster);

        // Title & Metadata
        TextView tvTitle = new TextView(this);
        tvTitle.setText(animeTitle);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(22f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setPadding(0, 32, 0, 10);
        root.addView(tvTitle);

        TextView tvMeta = new TextView(this);
        tvMeta.setText(info);
        tvMeta.setTextColor(Color.parseColor("#BB86FC"));
        tvMeta.setTextSize(13f);
        tvMeta.setTypeface(Typeface.DEFAULT_BOLD);
        tvMeta.setPadding(0, 0, 0, 32);
        root.addView(tvMeta);

        // Action Buttons Row ("Watch Ep 1" & "Add to My List")
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnStream = makeButton("Watch Ep 1", "#7C4DFF", null, "#FFFFFF");
        TextView btnFav = makeButton("Add to My List", "#1E2030", null, "#FFFFFF");

        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1Lp.setMargins(0, 0, 12, 0);
        btnRow.addView(btnStream, b1Lp);

        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b2Lp.setMargins(12, 0, 0, 0);
        btnRow.addView(btnFav, b2Lp);
        root.addView(btnRow);

        TextView btnDownload = makeButton("Download Episode Offline", "#1E2030", "#2F324A", "#E2E2EC");
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlLp.setMargins(0, 22, 0, 36);
        root.addView(btnDownload, dlLp);

        // Synopsis
        root.addView(sectionHeader("Synopsis"));

        TextView tvSynopsis = new TextView(this);
        tvSynopsis.setText(synopsis == null || synopsis.isEmpty() ? "No synopsis available." : synopsis);
        tvSynopsis.setTextColor(Color.parseColor("#B8B8C7"));
        tvSynopsis.setTextSize(14f);
        tvSynopsis.setLineSpacing(10f, 1.0f);
        tvSynopsis.setPadding(0, 12, 0, 36);
        root.addView(tvSynopsis);

        // Episodes Section with Batch Tabs
        root.addView(sectionHeader("Episodes"));

        HorizontalScrollView batchScroll = new HorizontalScrollView(this);
        batchScroll.setHorizontalScrollBarEnabled(false);
        batchScroll.setPadding(0, 16, 0, 20);
        batchTabsRow = new LinearLayout(this);
        batchTabsRow.setOrientation(LinearLayout.HORIZONTAL);
        batchScroll.addView(batchTabsRow);
        root.addView(batchScroll);

        episodesContainer = new LinearLayout(this);
        episodesContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(episodesContainer);
        // Comments Section
        TextView lblComm = sectionHeader("Community Comments");
        lblComm.setPadding(0, 32, 0, 16);
        root.addView(lblComm);

        LinearLayout commentInputRow = new LinearLayout(this);
        commentInputRow.setOrientation(LinearLayout.HORIZONTAL);
        commentInputRow.setGravity(Gravity.CENTER_VERTICAL);

        EditText commentInput = new EditText(this);
        commentInput.setHint("Write a comment...");
        commentInput.setHintTextColor(Color.parseColor("#8E8EA0"));
        commentInput.setTextColor(Color.WHITE);
        commentInput.setTextSize(14f);
        commentInput.setPadding(32, 24, 32, 24);
        commentInput.setBackground(roundBox("#1A1C29", "#2C2F45", 24f));
        LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ciLp.setMargins(0, 0, 16, 0);
        commentInputRow.addView(commentInput, ciLp);

        TextView btnPost = makeButton("Post", "#7C4DFF", null, "#FFFFFF");
        commentInputRow.addView(btnPost);
        root.addView(commentInputRow);

        commentsContainer = new LinearLayout(this);
        commentsContainer.setOrientation(LinearLayout.VERTICAL);
        commentsContainer.setPadding(0, 20, 0, 0);
        root.addView(commentsContainer);

        scroll.addView(root);
        setContentView(scroll);

        // Database & Click Logic
        KairoDatabase db = KairoDatabase.getInstance(this);
        AnimeDao dao = db.animeDao();
        commentDao = db.commentDao();

        AnimeEntity existing = dao.getById(animeId);
        final boolean[] isFav = {existing != null && existing.isFavorite};

        AnimeEntity record = existing != null ? existing : new AnimeEntity(animeId, animeTitle, img, genres, synopsis, info);
        record.isWatched = true;
        record.timestamp = System.currentTimeMillis();
        dao.upsert(record);

        String intentUri = getIntent().getStringExtra("uri");
        if (intentUri != null && !intentUri.isEmpty()) {
            videoToPlay = intentUri;
        } else if (existing != null && existing.videoUri != null && !existing.videoUri.isEmpty()) {
            videoToPlay = existing.videoUri;
        } else {
            videoToPlay = "yt:VQGCKyvzIM4";
        }

        btnFav.setText(isFav[0] ? "Saved in List" : "Add to My List");
        btnFav.setOnClickListener(v -> {
            isFav[0] = !isFav[0];
            record.isFavorite = isFav[0];
            record.timestamp = System.currentTimeMillis();
            dao.upsert(record);
            btnFav.setText(isFav[0] ? "Saved in List" : "Add to My List");
            Toast.makeText(this, isFav[0] ? "Added to My List" : "Removed from My List", Toast.LENGTH_SHORT).show();
        });

        btnStream.setOnClickListener(v ->
                startActivity(new Intent(this, PlayerActivity.class)
                        .putExtra("uri", videoToPlay)
                        .putExtra("title", animeTitle)));

        btnDownload.setOnClickListener(v -> {
            String[] reliableStreams = {
                    "https://googleapis.com",
                    "https://googleapis.com",
                    "https://googleapis.com"
            };
            int pick = Math.abs((animeId != null ? animeId.hashCode() : 0)) % reliableStreams.length;
            DownloadHelper.startDownload(this, animeTitle, reliableStreams[pick]);
        });


        String userName = getSharedPreferences("kairo_auth", MODE_PRIVATE).getString("user_name", "Member");
        btnPost.setOnClickListener(v -> {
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

    private TextView sectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(16f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private TextView makeButton(String text, String bgHex, String strokeHex, String textHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(textHex));
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setPadding(36, 28, 36, 28);
        tv.setBackground(roundBox(bgHex, strokeHex, 28f));
        return tv;
    }

    private GradientDrawable roundBox(String fillHex, String strokeHex, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(fillHex));
        d.setCornerRadius(radius);
        if (strokeHex != null) d.setStroke(2, Color.parseColor(strokeHex));
        return d;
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
                    fetched.add("Episode " + i + " - " + animeTitle);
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
            tab.setPadding(30, 14, 30, 14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 16, 0);
            tab.setOnClickListener(v -> showEpisodePage(pageIdx));
            batchTabsRow.addView(tab, lp);
        }
    }

    void showEpisodePage(int pageIdx) {
        for (int i = 0; i < batchTabsRow.getChildCount(); i++) {
            TextView t = (TextView) batchTabsRow.getChildAt(i);
            if (i == pageIdx) {
                t.setBackground(roundBox("#1E1B2E", "#7C4DFF", 20f));
                t.setTextColor(Color.WHITE);
            } else {
                t.setBackground(roundBox("#1A1C29", "#2C2F45", 20f));
                t.setTextColor(Color.parseColor("#C5C5D2"));
            }
        }
        episodesContainer.removeAllViews();
        int pageSize = 8;
        int start = pageIdx * pageSize;
        int end = Math.min(start + pageSize, allEpisodes.size());
        for (int i = start; i < end; i++) {
            addCardRow(episodesContainer, "▶  " + allEpisodes.get(i), true);
        }
    }

    void addCardRow(LinearLayout parent, String text, boolean clickable) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#E2E2EC"));
        tv.setTextSize(13.5f);
        tv.setMaxLines(2);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(34, 24, 34, 24);
        tv.setBackground(roundBox("#1A1C29", "#7C4DFF", 24f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 14);
        if (clickable) {
            tv.setOnClickListener(v ->
                    startActivity(new Intent(this, PlayerActivity.class)
                            .putExtra("uri", videoToPlay)
                            .putExtra("title", text)));
        }
        parent.addView(tv, lp);
    }
}
