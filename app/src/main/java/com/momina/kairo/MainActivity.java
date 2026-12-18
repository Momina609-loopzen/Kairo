package com.momina.kairo;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends AppCompatActivity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final List<JSONObject> items = new ArrayList<>();
    BaseAdapter adapter;
    SharedPreferences prefs;
    AnimeDao dao;

    TextView title, heroTitle, heroGenres;
    ImageView heroImg;
    FrameLayout heroCard;
    HorizontalScrollView chipScroll;
    LinearLayout genreRow, navRow;
    EditText search;
    Button action;
    JSONObject featuredAnime;
    int tab = 0, request = 0;

    ActivityResultLauncher<String> gallery = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null) return;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            snap(BitmapFactory.decodeStream(in, null, o));
        } catch (Exception e) { toast("Could not open selected image"); }
    });
    ActivityResultLauncher<Void> camera = registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::snap);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("kairo", MODE_PRIVATE);
        dao = KairoDatabase.getInstance(this).animeDao();

        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0C10"));
        root.setOrientation(LinearLayout.VERTICAL);

        // 1. Top Header Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(44, 36, 44, 20);

        title = new TextView(this);
        title.setText("KAIRO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.06f);
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnBot = new TextView(this);
        btnBot.setText("AI Assistant");
        btnBot.setTextColor(Color.parseColor("#BB86FC"));
        btnBot.setTextSize(12f);
        btnBot.setTypeface(Typeface.DEFAULT_BOLD);
        btnBot.setPadding(34, 18, 34, 18);
        btnBot.setBackground(roundBox("#161822", "#7C4DFF", 20f));
        btnBot.setOnClickListener(v -> startActivity(new Intent(this, BotActivity.class)));
        topBar.addView(btnBot);
        root.addView(topBar);

        // 2. Search Bar
        search = new EditText(this);
        search.setHint("Search anime titles, series, movies...");
        search.setHintTextColor(Color.parseColor("#7A7A8C"));
        search.setTextColor(Color.WHITE);
        search.setTextSize(13.5f);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(38, 26, 38, 26);
        search.setBackground(roundBox("#161822", "#26293A", 24f));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.setMargins(44, 0, 44, 22);
        search.setOnEditorActionListener((v, a, e) -> {
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) load(q, null, "SCORE", false);
            return true;
        });
        root.addView(search, searchLp);

        // 3. Genre Chips
        chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setPadding(44, 0, 44, 24);
        genreRow = new LinearLayout(this);
        genreRow.setOrientation(LinearLayout.HORIZONTAL);

        String[] chipNames = {"Trending", "Top Airing", "Action", "Fantasy", "Romance", "Sci-Fi"};
        for (int i = 0; i < chipNames.length; i++) {
            int idx = i;
            String name = chipNames[i];
            TextView chip = new TextView(this);
            chip.setText(name);
            chip.setTextSize(12f);
            chip.setPadding(34, 16, 34, 16);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, 20, 0);
            chip.setOnClickListener(v -> {
                highlightChips(idx);
                if (idx == 0) load(null, null, "TRENDING", true);
                else if (idx == 1) load(null, null, "AIRING", false);
                else load(null, name, "SCORE", false);
            });
            genreRow.addView(chip, cLp);
        }
        chipScroll.addView(genreRow);
        root.addView(chipScroll);

        // 4. Featured Hero Banner
        heroCard = new FrameLayout(this);
        heroCard.setBackground(roundBox("#161822", "#26293A", 28f));
        heroCard.setClipToOutline(true);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 460);
        heroLp.setMargins(44, 0, 44, 26);

        heroImg = new ImageView(this);
        heroImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroCard.addView(heroImg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(Color.parseColor("#880B0C10"));
        heroCard.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout heroOverlay = new LinearLayout(this);
        heroOverlay.setOrientation(LinearLayout.VERTICAL);
        heroOverlay.setPadding(36, 36, 36, 36);
        FrameLayout.LayoutParams ovLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);

        TextView lblFeat = new TextView(this);
        lblFeat.setText("FEATURED SERIES");
        lblFeat.setTextColor(Color.parseColor("#BB86FC"));
        lblFeat.setTextSize(10f);
        lblFeat.setTypeface(Typeface.DEFAULT_BOLD);
        heroOverlay.addView(lblFeat);

        heroTitle = new TextView(this);
        heroTitle.setText("Loading Featured Series...");
        heroTitle.setTextColor(Color.WHITE);
        heroTitle.setTextSize(18f);
        heroTitle.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitle.setMaxLines(1);
        heroTitle.setEllipsize(TextUtils.TruncateAt.END);
        heroOverlay.addView(heroTitle);

        heroGenres = new TextView(this);
        heroGenres.setTextColor(Color.parseColor("#D0D0DC"));
        heroGenres.setTextSize(11.5f);
        heroGenres.setMaxLines(1);
        heroGenres.setEllipsize(TextUtils.TruncateAt.END);
        heroOverlay.addView(heroGenres);

        TextView btnWatch = new TextView(this);
        btnWatch.setText("Start Watching");
        btnWatch.setTextColor(Color.WHITE);
        btnWatch.setTextSize(12f);
        btnWatch.setTypeface(Typeface.DEFAULT_BOLD);
        btnWatch.setPadding(34, 18, 34, 18);
        btnWatch.setBackground(roundBox("#7C4DFF", null, 20f));
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wLp.setMargins(0, 18, 0, 0);
        btnWatch.setOnClickListener(v -> {
            if (featuredAnime != null) open(featuredAnime);
        });
        heroOverlay.addView(btnWatch, wLp);
        heroCard.addView(heroOverlay, ovLp);
        root.addView(heroCard, heroLp);
        // 5. Action Button
        action = new Button(this);
        action.setAllCaps(false);
        action.setTextColor(Color.WHITE);
        action.setTextSize(13.5f);
        action.setTypeface(Typeface.DEFAULT_BOLD);
        action.setBackground(roundBox("#7C4DFF", null, 24f));
        action.setVisibility(View.GONE);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.setMargins(44, 0, 44, 22);
        root.addView(action, actLp);

        // 6. YouTube-Style Feed ListView
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(28);
        list.setPadding(44, 0, 44, 24);
        list.setClipToPadding(false);
        list.setVerticalScrollBarEnabled(false);

        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);

                JSONObject a = items.get(i);

                FrameLayout thumbBox = new FrameLayout(MainActivity.this);
                thumbBox.setBackground(roundBox("#161822", "#26293A", 28f));
                thumbBox.setClipToOutline(true);

                ImageView thumb = new ImageView(MainActivity.this);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumbBox.addView(thumb, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 480));

                TextView badge = new TextView(MainActivity.this);
                if (a.has("match") && a.optInt("match") > 0) {
                    badge.setText(a.optInt("match") + "% Match");
                } else {
                    badge.setText("Rating " + a.optString("score", "HD"));
                }
                badge.setTextColor(Color.WHITE);
                badge.setTextSize(11f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setPadding(22, 10, 22, 10);
                badge.setBackground(roundBox("#CC0B0C10", "#7C4DFF", 16f));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
                bLp.setMargins(0, 0, 22, 22);
                thumbBox.addView(badge, bLp);
                card.addView(thumbBox);

                LinearLayout infoRow = new LinearLayout(MainActivity.this);
                infoRow.setOrientation(LinearLayout.HORIZONTAL);
                infoRow.setGravity(Gravity.CENTER_VERTICAL);
                infoRow.setPadding(4, 20, 4, 8);

                ImageView avatar = new ImageView(MainActivity.this);
                avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                avatar.setBackground(roundBox("#161822", null, 50f));
                avatar.setClipToOutline(true);
                infoRow.addView(avatar, new LinearLayout.LayoutParams(96, 96));

                LinearLayout textCol = new LinearLayout(MainActivity.this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setPadding(26, 0, 0, 0);

                TextView tvTitle = new TextView(MainActivity.this);
                tvTitle.setText(a.optString("title"));
                tvTitle.setTextColor(Color.parseColor("#F2F2F7"));
                tvTitle.setTextSize(14.5f);
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                tvTitle.setMaxLines(2);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                textCol.addView(tvTitle);

                TextView tvSub = new TextView(MainActivity.this);
                tvSub.setText(a.optString("info"));
                tvSub.setTextColor(Color.parseColor("#8E8EA0"));
                tvSub.setTextSize(12f);
                tvSub.setMaxLines(1);
                tvSub.setEllipsize(TextUtils.TruncateAt.END);
                tvSub.setPadding(0, 6, 0, 0);
                textCol.addView(tvSub);

                infoRow.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(infoRow);

                String banner = a.optString("banner", a.optString("img"));
                String poster = a.optString("img");
                Glide.with(MainActivity.this).load(banner).into(thumb);
                Glide.with(MainActivity.this).load(poster).into(avatar);

                return card;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, i, id) -> open(items.get(i)));
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 7. Clean Bottom Navigation Bar
        navRow = new LinearLayout(this);
        navRow.setBackgroundColor(Color.parseColor("#13151E"));
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setPadding(0, 24, 0, 24);

        List<String> navLabels = Arrays.asList("Home", "For You", "Snap", "Library", "Profile");
        for (int i = 0; i < navLabels.size(); i++) {
            int n = i;
            TextView navItem = new TextView(this);
            navItem.setText(navLabels.get(i));
            navItem.setGravity(Gravity.CENTER);
            navItem.setTextSize(12.5f);
            navItem.setTypeface(Typeface.DEFAULT_BOLD);
            navItem.setOnClickListener(v -> show(n));
            navRow.addView(navItem, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(navRow);

        setContentView(root);
        show(0);
    }

    private GradientDrawable roundBox(String fillHex, String strokeHex, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(fillHex));
        d.setCornerRadius(radius);
        if (strokeHex != null) d.setStroke(2, Color.parseColor(strokeHex));
        return d;
    }

    void highlightChips(int activeIndex) {
        for (int i = 0; i < genreRow.getChildCount(); i++) {
            TextView c = (TextView) genreRow.getChildAt(i);
            if (i == activeIndex) {
                c.setBackground(roundBox("#1E1B2E", "#7C4DFF", 20f));
                c.setTextColor(Color.WHITE);
            } else {
                c.setBackground(roundBox("#161822", "#26293A", 20f));
                c.setTextColor(Color.parseColor("#C5C5D2"));
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tab == 0) load(null, null, "TRENDING", true);
        else if (tab == 3) show(3);
    }

    List<JSONObject> dbToJson(List<AnimeEntity> entities) {
        List<JSONObject> out = new ArrayList<>();
        for (AnimeEntity e : entities) {
            out.add(make("id", e.id, "title", e.title, "img", e.img, "banner", e.img, "genres", e.genres, "synopsis", e.synopsis, "info", e.info, "score", "Saved"));
        }
        return out;
    }

    void show(int t) {
        if (t == 4) {
            startActivity(new Intent(this, ProfileActivity.class));
            return;
        }
        tab = t;
        for (int i = 0; i < navRow.getChildCount(); i++) {
            TextView item = (TextView) navRow.getChildAt(i);
            item.setTextColor(i == t ? Color.parseColor("#BB86FC") : Color.parseColor("#9E9EB3"));
        }

        request++;
        items.clear();
        adapter.notifyDataSetChanged();
        List<String> tabTitles = Arrays.asList("KAIRO", "For You", "Snap to Anime", "Library & History", "Profile");
        title.setText(tabTitles.get(t));
        search.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        chipScroll.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        heroCard.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        action.setVisibility(t == 2 || t == 3 ? View.VISIBLE : View.GONE);

        if (t == 0) {
            highlightChips(0);
            load(null, null, "TRENDING", true);
        }
        if (t == 1) {
            if (dao.getFavorites().isEmpty() && dao.getHistory().isEmpty()) {
                toast("Watch or save a series first to personalize your Cosine Similarity feed.");
                load(null, null, "SCORE", false);
            } else {
                load(null, null, "SCORE", true);
            }
        }
        if (t == 2) {
            action.setText("Upload Screenshot or Capture Frame");
            action.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setItems(new String[]{"Gallery", "Camera"}, (d, i) -> {
                        if (i == 0) gallery.launch("image/*");
                        else camera.launch(null);
                    }).show());
        }
        if (t == 3) {
            action.setText("Clear Watch History");
            action.setOnClickListener(v -> { dao.clearHistory(); show(3); });
            Map<String, JSONObject> all = new LinkedHashMap<>();
            for (JSONObject a : dbToJson(dao.getHistory())) all.put(a.optString("id"), a);
            for (JSONObject a : dbToJson(dao.getFavorites())) all.put(a.optString("id"), a);
            items.addAll(all.values());
        }
        adapter.notifyDataSetChanged();
    }

    static JSONObject make(String... kv) {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) o.put(kv[i], kv[i + 1]); } catch (JSONException ignored) { }
        return o;
    }
    static String read(HttpURLConnection c) throws IOException {
        c.setRequestProperty("User-Agent", "KairoAnimeApp/1.0 (Android)");
        c.setRequestProperty("Accept", "application/json");
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    void load(String searchQuery, String genreFilter, String sortMode, boolean applyCosine) {
        int mine = ++request;
        io.execute(() -> {
            try {
                List<JSONObject> found = AnimeNetwork.fetchAnime(searchQuery, genreFilter, sortMode);
                runOnUiThread(() -> {
                    if (mine != request) return;
                    items.clear();
                    List<JSONObject> liked = dbToJson(dao.getFavorites());
                    liked.addAll(dbToJson(dao.getHistory()));

                    if (applyCosine && !liked.isEmpty()) {
                        items.addAll(Recommender.rank(liked, found));
                    } else {
                        items.addAll(found);
                    }

                    if (!items.isEmpty() && tab == 0) {
                        featuredAnime = items.get(0);
                        heroTitle.setText(featuredAnime.optString("title"));
                        heroGenres.setText(featuredAnime.optString("info"));
                        String bannerUrl = featuredAnime.optString("banner", featuredAnime.optString("img"));
                        Glide.with(MainActivity.this).load(bannerUrl).into(heroImg);
                    }
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) {
                toast("Unable to load catalog. Please check your connection.");
            }
        });
    }

    void open(JSONObject a) {
        if (a.has("uri")) {
            startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", a.optString("uri")));
            return;
        }
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra("id", a.optString("id"));
        intent.putExtra("title", a.optString("title"));
        intent.putExtra("img", a.optString("img"));
        intent.putExtra("genres", a.optString("genres"));
        intent.putExtra("synopsis", a.optString("synopsis"));
        intent.putExtra("info", a.optString("info"));
        startActivity(intent);
    }

    void snap(Bitmap bmp) {
        if (bmp == null) return;
        toast("Scanning anime frame...");
        int mine = ++request;
        io.execute(() -> {
            try {
                String traceUrl = "https://" + "api.trace.moe/search?anilistInfo";
                HttpURLConnection c = (HttpURLConnection) new URL(traceUrl).openConnection();
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "image/jpeg");
                try (OutputStream out = c.getOutputStream()) { bmp.compress(Bitmap.CompressFormat.JPEG, 85, out); }
                JSONObject r = new JSONObject(read(c)).getJSONArray("result").getJSONObject(0);
                JSONObject t = r.getJSONObject("anilist").getJSONObject("title");
                int sec = r.optInt("from");
                long sim = Math.round(r.getDouble("similarity") * 100);
                String info = "Episode " + r.optString("episode", "?") + " at " + sec / 60 + ":" + String.format(Locale.ROOT, "%02d", sec % 60)
                        + "  |  " + sim + "% Match";
                JSONObject found = make("title", t.optString("romaji"), "img", r.optString("image"), "banner", r.optString("image"), "info", info,
                        "score", sim + "%", "synopsis", "Identified via trace.moe visual recognition engine.", "genres", "Anime Scene");
                found.put("id", "trace-" + t.optString("romaji"));
                runOnUiThread(() -> {
                    if (mine != request) return;
                    items.clear();
                    items.add(found);
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) { toast("No match found. Try a clearer anime screenshot."); }
        });
    }

    void toast(String s) { runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show()); }
}
