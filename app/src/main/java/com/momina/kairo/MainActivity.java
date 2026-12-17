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
    static final String API = "https://api.jikan.moe/v4/";
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final List<JSONObject> items = new ArrayList<>();
    BaseAdapter adapter;
    SharedPreferences prefs;
    TextView title;
    EditText search;
    Button action;
    int tab = 0, request = 0;

    ActivityResultLauncher<String> gallery = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null) return;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            snap(BitmapFactory.decodeStream(in, null, o));
        } catch (Exception e) { toast("Could not open that image"); }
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
        title = findViewById(R.id.title);
        search = findViewById(R.id.search);
        action = findViewById(R.id.action);
        ListView list = findViewById(R.id.list);
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                if (v == null) v = getLayoutInflater().inflate(R.layout.item, parent, false);
                JSONObject a = items.get(i);
                String info = a.has("match") ? a.optInt("match") + "% match" : a.optString("info");
                ((TextView) v.findViewById(R.id.txt)).setText(a.optString("title") + "\n" + info);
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
        ViewGroup nav = findViewById(R.id.nav);
        for (int i = 0; i < nav.getChildCount(); i++) { int n = i; nav.getChildAt(i).setOnClickListener(v -> show(n)); }
        search.setOnEditorActionListener((v, a, e) -> {
            String q = search.getText().toString().trim();
            if (!q.isEmpty()) load(API + "anime?sfw=true&q=" + Uri.encode(q), false);
            return true;
        });
        show(0);
    }

    void show(int t) {
        tab = t;
        request++;
        items.clear();
        adapter.notifyDataSetChanged();
        title.setText(new String[]{"Kairo", "For You", "Snap to Anime", "Favorites & History", "My Videos"}[t]);
        search.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        action.setVisibility(t >= 2 ? View.VISIBLE : View.GONE);
        if (t == 0) load(API + "top/anime?filter=bypopularity&sfw=true", false);
        if (t == 1) {
            if (saved("fav").isEmpty() && saved("hist").isEmpty()) toast("Open or favorite some anime first");
            else load(API + "top/anime?sfw=true", true);
        }
        if (t == 2) {
            action.setText("Choose a screenshot or take a photo");
            action.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setItems(new String[]{"Gallery", "Camera"}, (d, i) -> { if (i == 0) gallery.launch("image/*"); else camera.launch(null); }).show());
        }
        if (t == 3) {
            action.setText("Clear watch history");
            action.setOnClickListener(v -> { prefs.edit().remove("hist").apply(); show(3); });
            Map<String, JSONObject> all = new LinkedHashMap<>();
            for (JSONObject a : saved("hist")) all.put(a.optString("id"), a);
            for (JSONObject a : saved("fav")) all.put(a.optString("id"), a);
            items.addAll(all.values());
        }
        if (t == 4) {
            action.setText("Add a downloaded video");
            action.setOnClickListener(v -> videoPicker.launch(new String[]{"video/*"}));
            int n = 1;
            for (String u : videos()) items.add(make("uri", u, "title", "Video " + n++, "img", u, "info", "Offline. Long press to remove."));
        }
        adapter.notifyDataSetChanged();
    }

    Set<String> videos() { return new HashSet<>(prefs.getStringSet("videos", new HashSet<>())); }

    static JSONObject make(String... kv) {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) o.put(kv[i], kv[i + 1]); } catch (JSONException ignored) { }
        return o;
    }

    List<JSONObject> saved(String key) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i));
        } catch (JSONException ignored) { }
        return out;
    }

    /** Adds the anime to a saved list, or removes it when add is false. */
    void store(String key, JSONObject anime, boolean add) {
        List<JSONObject> l = saved(key);
        l.removeIf(x -> x.optString("id").equals(anime.optString("id")));
        if (add) l.add(0, anime);
        prefs.edit().putString(key, new JSONArray(l).toString()).apply();
    }

    static String read(HttpURLConnection c) throws IOException {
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
                    for (int j = 0; j < genres.length(); j++) g.append(genres.getJSONObject(j).getString("name")).append(' ');
                    found.add(make("id", d.getString("mal_id"), "title", d.getString("title"),
                        "img", d.getJSONObject("images").getJSONObject("jpg").getString("image_url"),
                        "genres", g.toString(), "synopsis", d.isNull("synopsis") ? "" : d.getString("synopsis"),
                        "info", "Rating " + (d.isNull("score") ? "N/A" : d.getString("score")) + "\n" + g));
                }
                runOnUiThread(() -> {
                    if (mine != request) return;
                    items.clear();
                    if (recommend) {
                        List<JSONObject> liked = saved("fav");
                        liked.addAll(saved("hist"));
                        items.addAll(Recommender.rank(liked, found));
                    } else items.addAll(found);
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) { toast("Could not load. Check internet and try again."); }
        });
    }

    void open(JSONObject a) {
        if (a.has("uri")) {
            startActivity(new Intent(this, PlayerActivity.class).putExtra("uri", a.optString("uri")));
            return;
        }
        store("hist", a, true);
        boolean fav = saved("fav").stream().anyMatch(x -> x.optString("id").equals(a.optString("id")));
        new AlertDialog.Builder(this).setTitle(a.optString("title"))
            .setMessage(a.optString("genres") + "\n\n" + a.optString("synopsis"))
            .setPositiveButton("Find episodes", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://www.youtube.com/results?search_query=" + Uri.encode(a.optString("title") + " official episodes Muse Asia Ani-One")))))
            .setNegativeButton(fav ? "Remove favorite" : "Add favorite", (d, w) -> { store("fav", a, !fav); if (tab == 3) show(3); })
            .setNeutralButton("Close", null).show();
    }

    void snap(Bitmap bmp) {
        if (bmp == null) return;
        toast("Searching...");
        int mine = ++request;
        io.execute(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://api.trace.moe/search?anilistInfo").openConnection();
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "image/jpeg");
                try (OutputStream out = c.getOutputStream()) { bmp.compress(Bitmap.CompressFormat.JPEG, 85, out); }
                JSONObject r = new JSONObject(read(c)).getJSONArray("result").getJSONObject(0);
                JSONObject t = r.getJSONObject("anilist").getJSONObject("title");
                int sec = r.optInt("from");
                String info = "Episode " + r.optString("episode", "?") + " at " + sec / 60 + ":" + String.format(Locale.ROOT, "%02d", sec % 60)
                    + "\nSimilarity " + Math.round(r.getDouble("similarity") * 100) + "%";
                JSONObject found = make("title", t.optString("romaji"), "img", r.optString("image"), "info", info);
                found.put("id", "trace-" + t.optString("romaji"));
                runOnUiThread(() -> {
                    if (mine != request) return;
                    items.clear();
                    items.add(found);
                    adapter.notifyDataSetChanged();
                });
            } catch (Exception e) { toast("No result. Try a clearer anime screenshot."); }
        });
    }

    void toast(String s) { runOnUiThread(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show()); }
}
