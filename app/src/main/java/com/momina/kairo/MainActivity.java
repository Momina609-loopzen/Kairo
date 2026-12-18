package com.momina.kairo;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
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
    static final String API = "https://" + "api.jikan.moe/v4/";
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
        } catch (Exception e) { toast("Could not open selected image"); }
    });
    ActivityResultLauncher<Void> camera = registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::snap);
    ActivityResultLauncher<String[]> videoPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
        if (uri == null) return;
        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Set<String> set = videos();
        set.add(uri.toString());
        prefs.edit().putStringSet("videos", set).apply();
        show(4);
    });

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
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

        findViewById(R.id.btnOpenBot).setOnClickListener(v ->
                startActivity(new Intent(this, BotActivity.class)));

        findViewById(R.id.btnHeroWatch).setOnClickListener(v -> {
            if (featuredAnime != null) open(featuredAnime);
        });

        GridView list = findViewById(R.id.list);
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                if (v == null) v = getLayoutInflater().inflate(R.layout.item, parent, false);
                JSONObject a = items.get(i);
                ((TextView) v.findViewById(R.id.txt)).setText(a.optString("title"));
                TextView badge = v.findViewById(R.id.badge);
                if (a.has("match")) badge.setText(a.optInt("match") + "% Match");
                else badge.setText("Rating " + a.optString("score", "HD"));
                Glide.with(MainActivity.this).load(a.optString("img")).placeholder(R.drawable.fg).into((ImageView) v.findViewById(R.id.img));
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, i, id) -> open(items.get(i)));
        list.setOnItemLongClickListener((p, v, i, id) -> {
            if (tab != 4) return false;
            Set<String> set = videos();
            set.remove(items.get(i).optString("uri"));
            prefs.edit().putStringSet("videos", set).apply();
            show(4);
            return true;
        });

        ViewGroup genreRow = findViewById(R.id.genreRow);
        for (int i = 0; i < genreRow.getChildCount(); i++) {
            TextView chip = (TextView) genreRow.getChildAt(i);
            chip.setOnClickListener(v -> {
                String tag = String.valueOf(chip.getTag());
                if ("top".equals(tag)) load(API + "top/anime?sfw=true", false);
                else if ("airing".equals(tag)) load(API + "top/anime?filter=airing&sfw=true", false);
                else load(API + "anime?genres=" + tag + "&order_by=popularity&sfw=true", false);
            });
        }

        ViewGroup nav = findViewById(R.id.nav);
        for (int i = 0; i < nav.getChildCount(); i++) { int n = i; nav.getChildAt(i).setOnClickListener(v -> show(n)); }
        search.setOnEditorActionListener((v, a, e) -> {
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) load(API + "anime?sfw=true&q=" + Uri.encode(q), false);
            return true;
        });
        show(0);
    }

    @Override protected void onResume() {
        super.onResume();
        if (tab == 3) show(3);
    }

    List<JSONObject> dbToJson(List<AnimeEntity> entities) {
        List<JSONObject> out = new ArrayList<>();
        for (AnimeEntity e : entities) {
            out.add(make("id", e.id, "title", e.title, "img", e.img, "genres", e.genres, "synopsis", e.synopsis, "info", e.info, "score", "Saved"));
        }
        return out;
    }

    void show(int t) {
        tab = t;
        request++;
        items.clear();
        adapter.notifyDataSetChanged();
        title.setText(new String[]{"KAIRO", "For You", "Snap to Anime", "My List & History", "Offline Videos"}[t]);
        search.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        chipScroll.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        heroCard.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        action.setVisibility(t >= 2 ? View.VISIBLE : View.GONE);
        if (t == 0) load(API + "top/anime?sfw=true", false);
        if (t == 1) {
            if (dao.getFavorites().isEmpty() && dao.getHistory().isEmpty()) toast("Open or favorite a series first to generate AI recommendations.");
            else load(API + "top/anime?sfw=true", true);
        }
        if (t == 2) {
            action.setText("Upload Screenshot or Capture Frame");
            action.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setItems(new String[]{"Gallery", "Camera"}, (d, i) -> { if (i == 0) gallery.launch("image/*"); else camera.launch(null); }).show());
        }
        if (t == 3) {
            action.setText("Clear Watch History");
            action.setOnClickListener(v -> { dao.clearHistory(); show(3); });
            Map<String, JSONObject> all = new LinkedHashMap<>();
            for (JSONObject a : dbToJson(dao.getHistory())) all.put(a.optString("id"), a);
            for (JSONObject a : dbToJson(dao.getFavorites())) all.put(a.optString("id"), a);
            items.addAll(all.values());
        }
        if (t == 4) {
            action.setText("Import Downloaded Video");
            action.setOnClickListener(v -> videoPicker.launch(new String[]{"video/*"}));
            int n = 1;
            for (String u : videos()) items.add(make("uri", u, "title", "Offline Episode " + n++, "img", u, "score", "MP4", "info", "Saved Locally"));
        }
        adapter.notifyDataSetChanged();
    }

    Set<String> videos() { return new HashSet<>(prefs.getStringSet("videos", new HashSet<>())); }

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

    void load(String url, boolean recommend) {
        int mine = ++request;
        io.execute(() -> {
            try {
                JSONArray data = new JSONObject(read((HttpURLConnection) new URL(url).openConnection())).getJSONArray("data");
                List<JSONObject> found = new ArrayList<>();
                for (int i = 0; i < data.length(); i++) {
                    JSONObject d = data.getJSONObject(i);
                    StringBuilder g = new StringBuilder();
                    JSONArray genres = d.getJSONArray("genres");
                    for (int j = 0; j < genres.length(); j++) g.append(genres.getJSONObject(j).getString("name")).append("  ");
                    String score = d.isNull("score") ? "N/A" : d.getString("score");
                    JSONObject jpg = d.getJSONObject("images").getJSONObject("jpg");
                    String imgUrl = jpg.has("large_image_url") ? jpg.getString("large_image_url") : jpg.getString("image_url");
                    found.add(make("id", d.getString("mal_id"), "title", d.getString("title"),
                            "img", imgUrl,
                            "genres", g.toString().trim(), "synopsis", d.isNull("synopsis") ? "" : d.getString("synopsis"),
                            "score", score, "info", "Rating: " + score + "  |  " + g.toString().trim()));
                }
                runOnUiThread(() -> {
                    if (mine != request) return;
                    items.clear();
                    if (recommend) {
                        List liked = dbToJson(dao.getFavorites());
                        liked.addAll(dbToJson(dao.getHistory()));
                        items.addAll(Recommender.rank(liked, found));
                    } else {
                        items.addAll(found);
                        if (!found.isEmpty() && tab == 0) {
                            featuredAnime = found.get(0);
                            heroTitle.setText(featuredAnime.optString("title"));
                            heroGenres.setText(featuredAnime.optString("info"));
                            Glide.with(MainActivity.this).load(featuredAnime.optString("img")).into(heroImg);
                        }
                    }
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) { toast("Unable to fetch anime catalog. Retrying connection..."); }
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
                JSONObject found = make("title", t.optString("romaji"), "img", r.optString("image"), "info", info,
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