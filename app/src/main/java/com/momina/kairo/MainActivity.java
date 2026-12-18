package com.momina.kairo;

import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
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
    View heroCard, chipScroll;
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
        } catch (Exception e) {
            toast("Could not open selected image");
        }
    });
    ActivityResultLauncher<Void> camera = registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::snap);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            setContentView(R.layout.activity_main);
            prefs = getSharedPreferences("kairo", MODE_PRIVATE);
            dao = KairoDatabase.getInstance(this).animeDao();

            title = findViewById(R.id.title);
            search = findViewById(R.id.search);
            action = findViewById(R.id.action);
            chipScroll = findViewById(R.id.chipScroll);
            heroCard = findViewById(R.id.heroCard);
            heroImg = findViewById(R.id.heroImg);
            heroTitle = findViewById(R.id.heroTitle);
            heroGenres = findViewById(R.id.heroGenres);

            View btnBot = findViewById(R.id.btnOpenBot);
            if (btnBot != null) {
                btnBot.setOnClickListener(v -> startActivity(new Intent(this, BotActivity.class)));
            }

            View btnHero = findViewById(R.id.btnHeroWatch);
            if (btnHero != null) {
                btnHero.setOnClickListener(v -> {
                    if (featuredAnime != null) open(featuredAnime);
                });
            }

            @SuppressWarnings("unchecked")
            AdapterView<BaseAdapter> list = findViewById(R.id.list);
            adapter = new BaseAdapter() {
                public int getCount() {
                    return items.size();
                }

                public Object getItem(int i) {
                    return items.get(i);
                }

                public long getItemId(int i) {
                    return i;
                }

                public View getView(int i, View v, ViewGroup parent) {
                    if (v == null) v = getLayoutInflater().inflate(R.layout.item, parent, false);
                    JSONObject a = items.get(i);

                    TextView tvTxt = v.findViewById(R.id.txt);
                    if (tvTxt != null) tvTxt.setText(a.optString("title"));

                    TextView tvSub = v.findViewById(R.id.subTxt);
                    if (tvSub != null) tvSub.setText(a.optString("info"));

                    TextView badge = v.findViewById(R.id.badge);
                    if (badge != null) {
                        if (a.has("match") && a.optInt("match") > 0) {
                            badge.setText(a.optInt("match") + "% Match");
                        } else {
                            badge.setText("Rating " + a.optString("score", "HD"));
                        }
                    }

                    String banner = a.optString("banner", a.optString("img"));
                    String poster = a.optString("img");

                    ImageView mainImg = v.findViewById(R.id.img);
                    if (mainImg != null) {
                        Glide.with(MainActivity.this).load(banner).placeholder(R.drawable.fg).into(mainImg);
                    }

                    ImageView avatarImg = v.findViewById(R.id.avatarImg);
                    if (avatarImg != null) {
                        Glide.with(MainActivity.this).load(poster).placeholder(R.drawable.fg).into(avatarImg);
                    }
                    return v;
                }
            };
            list.setAdapter(adapter);
            list.setOnItemClickListener((p, v, i, id) -> open(items.get(i)));

            ViewGroup genreRow = findViewById(R.id.genreRow);
            if (genreRow != null) {
                for (int i = 0; i < genreRow.getChildCount(); i++) {
                    int idx = i;
                    View child = genreRow.getChildAt(i);
                    if (child instanceof TextView) {
                        TextView chip = (TextView) child;
                        chip.setOnClickListener(v -> {
                            highlightChips(genreRow, idx);
                            String tag = String.valueOf(chip.getTag());
                            if ("top".equals(tag)) load(null, null, "TRENDING", true);
                            else if ("airing".equals(tag)) load(null, null, "AIRING", false);
                            else load(null, chip.getText().toString(), "SCORE", false);
                        });
                    }
                }
            }

            ViewGroup nav = findViewById(R.id.nav);
            if (nav != null) {
                for (int i = 0; i < nav.getChildCount(); i++) {
                    int n = i;
                    nav.getChildAt(i).setOnClickListener(v -> show(n));
                }
            }

            if (search != null) {
                search.setOnEditorActionListener((v, a, e) -> {
                    String q = search.getText().toString().trim();
                    if (!q.isEmpty()) load(q, null, "SCORE", false);
                    return true;
                });
            }

            show(0);
        } catch (Exception e) {
            new AlertDialog.Builder(this)
                    .setTitle("Startup Error")
                    .setMessage(e.toString())
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    void highlightChips(ViewGroup row, int activeIndex) {
        if (row == null) return;
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (child instanceof TextView) {
                TextView c = (TextView) child;
                if (i == activeIndex) {
                    c.setBackgroundResource(R.drawable.badge_rating);
                    c.setTextColor(Color.WHITE);
                } else {
                    c.setBackgroundResource(R.drawable.bg);
                    c.setTextColor(Color.parseColor("#C5C5D2"));
                }
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (dao == null) return;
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
        ViewGroup nav = findViewById(R.id.nav);
        if (nav != null) {
            for (int i = 0; i < nav.getChildCount(); i++) {
                View child = nav.getChildAt(i);
                if (child instanceof TextView) {
                    ((TextView) child).setTextColor(i == t ? Color.parseColor("#BB86FC") : Color.parseColor("#C5C5D2"));
                }
            }
        }

        request++;
        items.clear();
        adapter.notifyDataSetChanged();
        if (title != null)
            title.setText(new String[]{"KAIRO", "For You", "Snap to Anime", "Watchlist & History", "Profile"}[t]);
        if (search != null) search.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        if (chipScroll != null) chipScroll.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        if (heroCard != null) heroCard.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        if (action != null) action.setVisibility(t == 2 || t == 3 ? View.VISIBLE : View.GONE);

        if (t == 0) {
            highlightChips(findViewById(R.id.genreRow), 0);
            load(null, null, "TRENDING", true);
        }
        if (t == 1) {
            if (dao.getFavorites().isEmpty() && dao.getHistory().isEmpty()) {
                toast("Watch or favorite a series first to personalize your Cosine Similarity feed.");
                load(null, null, "SCORE", false);
            } else {
                load(null, null, "SCORE", true);
            }
        }
        if (t == 2 && action != null) {
            action.setText("Upload Screenshot or Capture Frame");
            action.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setItems(new String[]{"Gallery", "Camera"}, (d, i) -> {
                        if (i == 0) gallery.launch("image/*");
                        else camera.launch(null);
                    }).show());
        }
        if (t == 3 && action != null) {
            action.setText("Clear Watch History");
            action.setOnClickListener(v -> {
                dao.clearHistory();
                show(3);
            });
            Map<String, JSONObject> all = new LinkedHashMap<>();
            for (JSONObject a : dbToJson(dao.getHistory())) all.put(a.optString("id"), a);
            for (JSONObject a : dbToJson(dao.getFavorites())) all.put(a.optString("id"), a);
            items.addAll(all.values());
        }
        adapter.notifyDataSetChanged();
    }

    static JSONObject make(String... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i < kv.length; i += 2) o.put(kv[i], kv[i + 1]);
        } catch (JSONException ignored) {
        }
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
        } finally {
            c.disconnect();
        }
    }

    void load(String searchQuery, String genreFilter, String sortMode, boolean applyCosine) {
        int mine = ++request;
        io.execute(() -> {
            try {
                List found = AnimeNetwork.fetchAnime(searchQuery, genreFilter, sortMode);
                runOnUiThread(() -> {
                    if (mine != request) return;
                    items.clear();
                    List liked = dbToJson(dao.getFavorites());
                    liked.addAll(dbToJson(dao.getHistory()));
                    if (applyCosine && !liked.isEmpty()) {
                        items.addAll(Recommender.rank(liked, found));
                    } else {
                        items.addAll(found);
                    }
                    if (!items.isEmpty() && tab == 0 && heroTitle != null && heroGenres != null && heroImg != null) {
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
                try (OutputStream out = c.getOutputStream()) {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
                }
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
            } catch (Exception e) {
                toast("No match found. Try a clearer anime screenshot.");
            }
        });
    }

    void toast(String s) {
        runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show());
    }
}