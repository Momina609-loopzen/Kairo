package com.momina.kairo;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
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

    TextView title;
    HorizontalScrollView chipScroll;
    LinearLayout genreRow, navRow, searchBox;
    GridView grid;

    EditText search;
    Button action;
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

        // 1. Compact YouTube-Style Top Bar (Logo + KAIRO | Gemini AI Icon + Search Icon)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(36, 26, 36, 16);

        ImageView appLogo = new ImageView(this);
        appLogo.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(76, 76);
        logoLp.setMargins(0, 0, 20, 0);
        topBar.addView(appLogo, logoLp);

        title = new TextView(this);
        title.setText("KAIRO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.05f);
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Gemini-style 4-point Sparkle Icon Button
        ImageView btnBot = new ImageView(this);
        btnBot.setImageDrawable(drawVectorIcon("gemini", Color.parseColor("#BB86FC")));
        btnBot.setPadding(20, 20, 20, 20);
        btnBot.setBackground(roundBox("#161822", "#2A2D3E", 50f));
        LinearLayout.LayoutParams botLp = new LinearLayout.LayoutParams(88, 88);
        botLp.setMargins(0, 0, 20, 0);
        btnBot.setOnClickListener(v -> startActivity(new Intent(this, BotActivity.class)));
        topBar.addView(btnBot, botLp);

        // Compact Search Icon Button
        ImageView btnSearchToggle = new ImageView(this);
        btnSearchToggle.setImageDrawable(drawVectorIcon("search", Color.WHITE));
        btnSearchToggle.setPadding(20, 20, 20, 20);
        btnSearchToggle.setBackground(roundBox("#161822", "#2A2D3E", 50f));
        btnSearchToggle.setOnClickListener(v -> {
            if (searchBox.getVisibility() == View.VISIBLE) {
                searchBox.setVisibility(View.GONE);
                search.setText("");
            } else {
                searchBox.setVisibility(View.VISIBLE);
                search.requestFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        topBar.addView(btnSearchToggle, new LinearLayout.LayoutParams(88, 88));
        root.addView(topBar);

        // 2. Collapsible Search Bar (Hidden until Search icon is tapped)
        searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setPadding(36, 0, 36, 16);
        searchBox.setVisibility(View.GONE);

        search = new EditText(this);
        search.setHint("Search anime series, movies...");
        search.setHintTextColor(Color.parseColor("#7A7A8C"));
        search.setTextColor(Color.WHITE);
        search.setTextSize(13.5f);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(34, 22, 34, 22);
        search.setBackground(roundBox("#161822", "#7C4DFF", 22f));
        search.setOnEditorActionListener((v, a, e) -> {
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) load(q, null, "POPULAR", false);
            return true;
        });
        searchBox.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(searchBox);

        // 3. Sleek YouTube-Style Pill Category Chips
        chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setPadding(36, 0, 36, 18);
        genreRow = new LinearLayout(this);
        genreRow.setOrientation(LinearLayout.HORIZONTAL);

        List<String> chipNames = Arrays.asList("All", "Trending", "Action", "Fantasy", "Romance", "Sci-Fi", "Adventure");
        for (int i = 0; i < chipNames.size(); i++) {
            int idx = i;
            String name = chipNames.get(i);
            TextView chip = new TextView(this);
            chip.setText(name);
            chip.setTextSize(12f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(30, 13, 30, 13);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, 16, 0);
            chip.setOnClickListener(v -> {
                highlightChips(idx);
                if (idx == 0) load(null, null, "POPULAR", true);
                else if (idx == 1) load(null, null, "AIRING", false);
                else load(null, name, "POPULAR", false);
            });
            genreRow.addView(chip, cLp);
        }
        chipScroll.addView(genreRow);
        root.addView(chipScroll);
        // 4. Action Button (Snap & Library tabs)
        action = new Button(this);
        action.setAllCaps(false);
        action.setTextColor(Color.WHITE);
        action.setTextSize(13.5f);
        action.setTypeface(Typeface.DEFAULT_BOLD);
        action.setBackground(roundBox("#7C4DFF", null, 24f));
        action.setVisibility(View.GONE);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.setMargins(36, 0, 36, 18);
        root.addView(action, actLp);

        // 5. Dynamic Feed (1-Column YouTube Style on Home, 2-Column Poster Grid on For You)
        grid = new GridView(this);
        grid.setNumColumns(1);
        grid.setHorizontalSpacing(24);
        grid.setVerticalSpacing(28);
        grid.setPadding(36, 0, 36, 20);
        grid.setClipToPadding(false);
        grid.setVerticalScrollBarEnabled(false);

        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                JSONObject a = items.get(i);

                // 2-Column Vertical Poster Card for "For You" (tab == 1)
                if (tab == 1) {
                    LinearLayout card = new LinearLayout(MainActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackground(roundBox("#161822", "#26293A", 24f));
                    card.setClipToOutline(true);

                    FrameLayout posterBox = new FrameLayout(MainActivity.this);
                    ImageView poster = new ImageView(MainActivity.this);
                    poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    posterBox.addView(poster, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, 460));

                    TextView badge = new TextView(MainActivity.this);
                    int matchScore = a.optInt("match", 0);
                    badge.setText(matchScore > 0 ? matchScore + "% Match" : "AI Pick");
                    badge.setTextColor(Color.WHITE);
                    badge.setTextSize(11f);
                    badge.setTypeface(Typeface.DEFAULT_BOLD);
                    badge.setPadding(18, 8, 18, 8);
                    badge.setBackground(roundBox("#D90B0C10", "#7C4DFF", 14f));
                    FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
                    bLp.setMargins(0, 16, 16, 0);
                    posterBox.addView(badge, bLp);
                    card.addView(posterBox);

                    LinearLayout meta = new LinearLayout(MainActivity.this);
                    meta.setOrientation(LinearLayout.VERTICAL);
                    meta.setPadding(22, 18, 22, 22);

                    TextView tvTitle = new TextView(MainActivity.this);
                    tvTitle.setText(a.optString("title"));
                    tvTitle.setTextColor(Color.WHITE);
                    tvTitle.setTextSize(13.5f);
                    tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                    tvTitle.setMaxLines(1);
                    tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                    meta.addView(tvTitle);

                    TextView tvGenres = new TextView(MainActivity.this);
                    tvGenres.setText(a.optString("genres", "Recommended"));
                    tvGenres.setTextColor(Color.parseColor("#BB86FC"));
                    tvGenres.setTextSize(11f);
                    tvGenres.setMaxLines(1);
                    tvGenres.setEllipsize(TextUtils.TruncateAt.END);
                    tvGenres.setPadding(0, 6, 0, 0);
                    meta.addView(tvGenres);

                    card.addView(meta);
                    Glide.with(MainActivity.this).load(a.optString("img")).into(poster);
                    return card;
                }

                // 1-Column YouTube-Style Widescreen Card for Home & Other Tabs
                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);

                FrameLayout thumbBox = new FrameLayout(MainActivity.this);
                thumbBox.setBackground(roundBox("#161822", "#222536", 24f));
                thumbBox.setClipToOutline(true);

                ImageView thumb = new ImageView(MainActivity.this);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumbBox.addView(thumb, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 460));

                TextView badge = new TextView(MainActivity.this);
                badge.setText(a.optString("score", "HD"));
                badge.setTextColor(Color.WHITE);
                badge.setTextSize(11f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setPadding(20, 8, 20, 8);
                badge.setBackground(roundBox("#CC0B0C10", "#7C4DFF", 14f));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
                bLp.setMargins(0, 0, 20, 20);
                thumbBox.addView(badge, bLp);
                card.addView(thumbBox);

                LinearLayout infoRow = new LinearLayout(MainActivity.this);
                infoRow.setOrientation(LinearLayout.HORIZONTAL);
                infoRow.setGravity(Gravity.CENTER_VERTICAL);
                infoRow.setPadding(4, 18, 4, 6);

                ImageView avatar = new ImageView(MainActivity.this);
                avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                avatar.setBackground(roundBox("#161822", null, 48f));
                avatar.setClipToOutline(true);
                infoRow.addView(avatar, new LinearLayout.LayoutParams(92, 92));

                LinearLayout textCol = new LinearLayout(MainActivity.this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setPadding(24, 0, 16, 0);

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
                tvSub.setPadding(0, 5, 0, 0);
                textCol.addView(tvSub);

                infoRow.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                if (!a.has("uri")) {
                    String id = a.optString("id");
                    AnimeEntity ex = dao.getById(id);
                    boolean saved = ex != null && ex.isFavorite;
                    ImageView btnSave = new ImageView(MainActivity.this);
                    btnSave.setImageDrawable(drawVectorIcon("bookmark", saved ? Color.parseColor("#BB86FC") : Color.parseColor("#8E8EA0")));
                    btnSave.setPadding(16, 16, 16, 16);
                    btnSave.setOnClickListener(view -> {
                        AnimeEntity cur = dao.getById(id);
                        boolean nowFav = !(cur != null && cur.isFavorite);
                        AnimeEntity rec = cur != null ? cur : new AnimeEntity(id, a.optString("title"),
                                a.optString("img"), a.optString("genres"), a.optString("synopsis"), a.optString("info"));
                        rec.isFavorite = nowFav;
                        rec.timestamp = System.currentTimeMillis();
                        dao.upsert(rec);
                        btnSave.setImageDrawable(drawVectorIcon("bookmark", nowFav ? Color.parseColor("#BB86FC") : Color.parseColor("#8E8EA0")));
                        toast(nowFav ? "Saved to Library" : "Removed from Library");
                    });
                    infoRow.addView(btnSave, new LinearLayout.LayoutParams(76, 76));
                }

                card.addView(infoRow);

                String banner = a.optString("banner", a.optString("img"));
                String poster = a.optString("img");
                Glide.with(MainActivity.this).load(banner).into(thumb);
                Glide.with(MainActivity.this).load(poster).into(avatar);

                return card;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> open(items.get(i)));
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 6. Clean Bottom Navigation Bar
        navRow = new LinearLayout(this);
        navRow.setBackgroundColor(Color.parseColor("#13151E"));
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setPadding(0, 22, 0, 22);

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

    private Drawable drawVectorIcon(String type, int color) {
        int size = 64;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);

        if ("gemini".equals(type)) {
            p.setStyle(Paint.Style.FILL);
            Path star = new Path();
            star.moveTo(32, 6);
            star.quadTo(32, 32, 58, 32);
            star.quadTo(32, 32, 32, 58);
            star.quadTo(32, 32, 6, 32);
            star.quadTo(32, 32, 32, 6);
            star.close();
            c.drawPath(star, p);
        } else if ("search".equals(type)) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawCircle(28, 28, 16, p);
            c.drawLine(40, 40, 54, 54, p);
        } else {
            p.setStyle(Paint.Style.FILL);
            Path bm = new Path();
            bm.moveTo(18, 10);
            bm.lineTo(46, 10);
            bm.lineTo(46, 54);
            bm.lineTo(32, 42);
            bm.lineTo(18, 54);
            bm.close();
            c.drawPath(bm, p);
        }
        return new BitmapDrawable(getResources(), bmp);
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
                c.setBackground(roundBox("#FFFFFF", null, 20f));
                c.setTextColor(Color.parseColor("#0B0C10"));
            } else {
                c.setBackground(roundBox("#1A1C26", null, 20f));
                c.setTextColor(Color.parseColor("#E2E2EC"));
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tab == 0) load(null, null, "POPULAR", true);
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
        if (grid != null) {
            grid.setNumColumns(t == 1 ? 2 : 1);
        }
        for (int i = 0; i < navRow.getChildCount(); i++) {
            TextView item = (TextView) navRow.getChildAt(i);
            item.setTextColor(i == t ? Color.parseColor("#BB86FC") : Color.parseColor("#9E9EB3"));
        }

        request++;
        items.clear();
        adapter.notifyDataSetChanged();
        List<String> tabTitles = Arrays.asList("KAIRO", "For You", "Snap to Anime", "Library & History", "Profile");
        title.setText(tabTitles.get(t));
        searchBox.setVisibility(View.GONE);
        chipScroll.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        action.setVisibility(t == 2 || t == 3 ? View.VISIBLE : View.GONE);

        if (t == 0) {
            highlightChips(0);
            load(null, null, "POPULAR", true);
        }
        if (t == 1) {
            List<JSONObject> liked = dbToJson(dao.getFavorites());
            liked.addAll(dbToJson(dao.getHistory()));
            if (liked.isEmpty()) {
                toast("Watch or save a series first to personalize your Cosine Similarity feed.");
                load(null, null, "SCORE", false);
            } else {
                String topGenre = liked.get(0).optString("genres").split("\\s+")[0];
                load(null, topGenre.isEmpty() ? null : topGenre, "SCORE", true);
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
        String apiSort = "POPULAR".equals(sortMode) ? "SCORE" : sortMode;
        io.execute(() -> {
            try {
                List<JSONObject> found = AnimeNetwork.fetchAnime(searchQuery, genreFilter, apiSort);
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
