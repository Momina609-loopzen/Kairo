package com.momina.kairo;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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

        if (animeId == null) animeId = "0";
        if (animeTitle == null) animeTitle = "Anime Series";
        if (genres == null) genres = "Action • Fantasy";
        if (synopsis == null || synopsis.isEmpty()) synopsis = "Watch full HD episodes and explore series details on Kairo.";
        if (info == null) info = "HD • Subtitled";

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B0C10"));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        // 1. Hero Banner Header
        FrameLayout hero = new FrameLayout(this);
        ImageView banner = new ImageView(this);
        banner.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Glide.with(this).load(img).placeholder(R.drawable.fg).into(banner);
        hero.addView(banner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 580));

        View scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#330B0C10"), Color.parseColor("#FF0B0C10")}));
        hero.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 580));

        TextView btnBack = new TextView(this);
        btnBack.setText("← Back");
        btnBack.setTextColor(Color.WHITE);
        btnBack.setTextSize(13f);
        btnBack.setTypeface(Typeface.DEFAULT_BOLD);
        btnBack.setPadding(32, 16, 32, 16);
        btnBack.setBackground(roundBox("#CC161822", "#3A3D52", 40f));
        btnBack.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams backLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        backLp.setMargins(36, 44, 0, 0);
        hero.addView(btnBack, backLp);
        root.addView(hero);

        // 2. Content Body
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(44, 0, 44, 60);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(animeTitle);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(23f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(tvTitle);

        TextView tvMeta = new TextView(this);
        tvMeta.setText(info);
        tvMeta.setTextColor(Color.parseColor("#9E9EB3"));
        tvMeta.setTextSize(13f);
        tvMeta.setPadding(0, 10, 0, 18);
        body.addView(tvMeta);

        TextView tvGenres = new TextView(this);
        tvGenres.setText(genres);
        tvGenres.setTextColor(Color.parseColor("#BB86FC"));
        tvGenres.setTextSize(12.5f);
        tvGenres.setTypeface(Typeface.DEFAULT_BOLD);
        tvGenres.setPadding(24, 10, 24, 10);
        tvGenres.setBackground(roundBox("#1E1B2E", "#7C4DFF", 20f));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gLp.setMargins(0, 0, 0, 28);
        body.addView(tvGenres, gLp);

        // Action Row (Watch + Save)
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setWeightSum(2f);

        TextView btnStream = makeButton("Watch Ep 1", "#7C4DFF", null, "#FFFFFF");
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sLp.setMargins(0, 0, 12, 0);
        actionRow.addView(btnStream, sLp);

        TextView btnFav = makeButton("Add to My List", "#1A1C29", "#343850", "#FFFFFF");
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fLp.setMargins(12, 0, 0, 0);
        actionRow.addView(btnFav, fLp);
        body.addView(actionRow);

        // Offline Download Button
        TextView btnDownload = makeButton("Download Episode Offline", "#161822", "#7C4DFF", "#BB86FC");
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlLp.setMargins(0, 20, 0, 32);
        body.addView(btnDownload, dlLp);

        // Synopsis
        body.addView(sectionHeader("Storyline"));
        TextView tvSynopsis = new TextView(this);
        tvSynopsis.setText(synopsis);
        tvSynopsis.setTextColor(Color.parseColor("#B8B8C7"));
        tvSynopsis.setTextSize(13.5f);
        tvSynopsis.setLineSpacing(6f, 1.15f);
        tvSynopsis.setPadding(0, 12, 0, 34);
        body.addView(tvSynopsis);

        // Episodes Section
        body.addView(sectionHeader("Episodes"));
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setPadding(0, 16, 0, 16);
        batchTabsRow = new LinearLayout(this);
        batchTabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabScroll.addView(batchTabsRow);
        body.addView(tabScroll);

        episodesContainer = new LinearLayout(this);
        episodesContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(episodesContainer);

        // Comments Section
        TextView commHeader = sectionHeader("Community Comments");
        commHeader.setPadding(0, 34, 0, 14);
        body.addView(commHeader);

        commentsContainer = new LinearLayout(this);
        commentsContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(commentsContainer);

        EditText commentInput = new EditText(this);
        commentInput.setHint("Write a review or comment...");
        commentInput.setHintTextColor(Color.parseColor("#7A7A8C"));
        commentInput.setTextColor(Color.WHITE);
        commentInput.setTextSize(13.5f);
        commentInput.setPadding(32, 26, 32, 26);
        commentInput.setBackground(roundBox("#161822", "#2C2F45", 24f));
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.setMargins(0, 16, 0, 16);
        body.addView(commentInput, inLp);

        TextView btnPost = makeButton("Post Comment", "#7C4DFF", null, "#FFFFFF");
        body.addView(btnPost);

        root.addView(body);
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

        btnDownload.setOnClickListener(v ->
                DownloadHelper.startDownload(this, animeTitle, img));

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
