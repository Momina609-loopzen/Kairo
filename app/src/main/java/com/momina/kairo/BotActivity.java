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

        if (lower.contains("snap") || lower.contains("screenshot") || lower.contains("image")) {
            addMsg(false, "Open the Snap tab in the bottom navigation bar to upload a screenshot or take a photo to identify any anime scene.", null);
            return;
        }

        String genre = null;
        String search = null;
        if (lower.contains("action")) genre = "Action";
        else if (lower.contains("drama") || lower.contains("emotional") || lower.contains("sad")) genre = "Drama";
        else if (lower.contains("comedy") || lower.contains("funny")) genre = "Comedy";
        else if (lower.contains("romance") || lower.contains("love")) genre = "Romance";
        else if (lower.contains("fantasy")) genre = "Fantasy";
        else if (!lower.contains("short") && !lower.contains("12")) search = query;

        String finalSearch = search;
        String finalGenre = genre;
        io.execute(() -> {
            try {
                List<JSONObject> found = AnimeNetwork.fetchAnime(finalSearch, finalGenre, "SCORE");
                if (found.isEmpty()) {
                    addMsg(false, "No matching anime found. Try asking for Action, Fantasy, Romance, or a specific title.", null);
                    return;
                }
                addMsg(false, "Here are the top recommended series for you. Tap any card below to view details and stream:", null);
                for (int i = 0; i < Math.min(found.size(), 4); i++) {
                    JSONObject a = found.get(i);
                    addMsg(false, a.optString("title") + "\n" + a.optString("info") + "\nTap to open series", a);
                }
            } catch (Exception e) {
                addMsg(false, "Unable to connect right now. Please try again.", null);
            }
        });
    }
