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
                tv.setTextSize(14f);
                tv.setPadding(36, 26, 36, 26);
                tv.setBackgroundResource(R.drawable.bg);
                if (isUser) tv.getBackground().setTint(Color.parseColor("#7C4DFF"));
                else tv.getBackground().setTint(Color.parseColor("#1A1C29"));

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
        for (int i = 0; i < chips.getChildCount(); i++) {
            TextView chip = (TextView) chips.getChildAt(i);
            chip.setOnClickListener(v -> askBot(chip.getText().toString()));
        }

        send.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (!q.isEmpty()) {
                input.setText("");
                askBot(q);
            }
        });

        addMsg(false, "Hi! Main Kairo AI hoon 🤖\nMujh se kisi bhi mood, genre, ya anime ke baare mein poochein—main live recommendations la kar doonga!", null);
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

        if (lower.contains("snap") || lower.contains("screenshot") || lower.contains("photo")) {
            addMsg(false, "Kisi bhi anime scene ko pehchanne ke liye neeche navigation bar mein 'Snap' tab kholein aur gallery ya camera se screenshot upload karein!", null);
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
                    addMsg(false, "Mujhe is query par koi anime nahi mila. Koi aur genre ya naam try karein!", null);
                    return;
                }
                addMsg(false, "Yeh rahe aapke liye top AI picks (kisi bhi card par tap karke open karein):", null);
                for (int i = 0; i < Math.min(data.length(), 4); i++) {
                    JSONObject d = data.getJSONObject(i);
                    StringBuilder g = new StringBuilder();
                    JSONArray genres = d.getJSONArray("genres");
                    for (int j = 0; j < genres.length(); j++) g.append(genres.getJSONObject(j).getString("name")).append(' ');
                    String score = d.isNull("score") ? "N/A" : d.getString("score");
                    String info = "⭐ " + score + " • " + g;
                    JSONObject anime = MainActivity.make(
                            "id", d.getString("mal_id"),
                            "title", d.getString("title"),
                            "img", d.getJSONObject("images").getJSONObject("jpg").getString("image_url"),
                            "genres", g.toString(),
                            "synopsis", d.isNull("synopsis") ? "" : d.getString("synopsis"),
                            "info", info,
                            "score", score
                    );
                    addMsg(false, "🎬 " + d.getString("title") + "\n" + info + "\n👉 Tap to view & stream", anime);
                }
            } catch (Exception e) {
                addMsg(false, "Internet connection check karein aur dobara poochein!", null);
            }
        });
    }
}
