package com.momina.kairo;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import org.json.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class BotActivity extends AppCompatActivity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final List<JSONObject> messages = new ArrayList<>();
    BaseAdapter adapter;
    EditText input;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bot);

        input = findViewById(R.id.botInput);
        MaterialButton send = findViewById(R.id.btnSendBot);
        ListView list = findViewById(R.id.chatList);

        adapter = new BaseAdapter() {
            public int getCount() { return messages.size(); }
            public Object getItem(int i) { return messages.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                LinearLayout box = new LinearLayout(BotActivity.this);
                box.setOrientation(LinearLayout.VERTICAL);
                JSONObject m = messages.get(i);
                boolean isUser = m.optBoolean("user");
                box.setGravity(isUser ? Gravity.END : Gravity.START);

                TextView tv = new TextView(BotActivity.this);
                tv.setText(m.optString("text"));
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(13.5f);
                tv.setPadding(34, 24, 34, 24);
                tv.setBackgroundResource(R.drawable.bg);
                if (isUser) tv.getBackground().setTint(Color.parseColor("#7C4DFF"));
                else tv.getBackground().setTint(Color.parseColor("#181A24"));

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(isUser ? 90 : 0, 4, isUser ? 0 : 90, 4);
                box.addView(tv, lp);
                return box;
            }
        };
        list.setAdapter(adapter);

        list.setOnItemClickListener((p, v, i, id) -> {
            JSONObject anime = messages.get(i).optJSONObject("anime");
            if (anime == null) return;
            Intent intent = new Intent(this, DetailActivity.class);
            intent.putExtra("id", anime.optString("id"));
            intent.putExtra("title", anime.optString("title"));
            intent.putExtra("img", anime.optString("img"));
            intent.putExtra("genres", anime.optString("genres"));
            intent.putExtra("synopsis", anime.optString("synopsis"));
            intent.putExtra("info", anime.optString("info"));
            startActivity(intent);
        });

        ViewGroup chips = findViewById(R.id.botChips);
        String[] cleanLabels = {"Best Action Anime", "Emotional Drama", "Top Comedy", "Short 12-Episode Series"};
        for (int i = 0; i < chips.getChildCount(); i++) {
            TextView chip = (TextView) chips.getChildAt(i);
            if (i < cleanLabels.length) chip.setText(cleanLabels[i]);
            chip.setOnClickListener(v -> askBot(chip.getText().toString()));
        }

        send.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (!q.isEmpty()) {
                input.setText("");
                askBot(q);
            }
        });

        addMsg(false, "Hello! I am Kairo AI Assistant.\nAsk me for anime recommendations by genre, mood, or title, and I will fetch live series from the catalog for you.", null);
    }

    void addMsg(boolean user, String text, JSONObject anime) {
        runOnUiThread(() -> {
            JSONObject o = MainActivity.make("text", text);
            try {
                o.put("user", user);
                if (anime != null) o.put("anime", anime);
            } catch (JSONException ignored) {}
            messages.add(o);
            adapter.notifyDataSetChanged();
        });
    }

    void askBot(String query) {
        addMsg(true, query, null);
        String lower = query.toLowerCase(Locale.ROOT);
        String base = "https://" + "api.jikan.moe/v4/";

        if (lower.contains("snap") || lower.contains("screenshot") || lower.contains("image")) {
            addMsg(false, "To identify an anime from a screenshot, open the Snap tab in the bottom navigation bar and upload an image from your gallery or camera.", null);
            return;
        }

        String url;
        if (lower.contains("action")) url = base + "anime?genres=1&order_by=score&sort=desc&sfw=true&limit=4";
        else if (lower.contains("sad") || lower.contains("emotional") || lower.contains("drama")) url = base + "anime?genres=8&order_by=score&sort=desc&sfw=true&limit=4";
        else if (lower.contains("comedy") || lower.contains("funny")) url = base + "anime?genres=4&order_by=score&sort=desc&sfw=true&limit=4";
        else if (lower.contains("romance") || lower.contains("love")) url = base + "anime?genres=22&order_by=score&sort=desc&sfw=true&limit=4";
        else if (lower.contains("fantasy")) url = base + "anime?genres=10&order_by=score&sort=desc&sfw=true&limit=4";
        else if (lower.contains("short") || lower.contains("12")) url = base + "top/anime?filter=bypopularity&sfw=true&limit=4";
        else url = base + "anime?q=" + Uri.encode(query) + "&sfw=true&limit=4";

        io.execute(() -> {
            try {
                JSONArray data = new JSONObject(MainActivity.read((HttpURLConnection) new URL(url).openConnection())).getJSONArray("data");
                if (data.length() == 0) {
                    addMsg(false, "No matching anime found for that query. Try another title or genre such as Action, Fantasy, or Romance.", null);
                    return;
                }
                addMsg(false, "Here are the top recommended anime series for you. Tap any card below to view details and stream:", null);
                for (int i = 0; i < Math.min(data.length(), 4); i++) {
                    JSONObject d = data.getJSONObject(i);
                    StringBuilder g = new StringBuilder();
                    JSONArray genres = d.getJSONArray("genres");
                    for (int j = 0; j < genres.length(); j++) g.append(genres.getJSONObject(j).getString("name")).append("  ");
                    String score = d.isNull("score") ? "N/A" : d.getString("score");
                    String info = "Rating: " + score + "  |  " + g.toString().trim();
                    JSONObject anime = MainActivity.make(
                            "id", d.getString("mal_id"),
                            "title", d.getString("title"),
                            "img", d.getJSONObject("images").getJSONObject("jpg").getString("large_image_url"),
                            "genres", g.toString(),
                            "synopsis", d.isNull("synopsis") ? "" : d.getString("synopsis"),
                            "info", info,
                            "score", score
                    );
                    addMsg(false, d.getString("title") + "\n" + info + "\nTap to open series", anime);
                }
            } catch (Exception e) {
                addMsg(false, "Unable to reach the anime catalog right now. Please try again in a moment.", null);
            }
        });
    }
}
