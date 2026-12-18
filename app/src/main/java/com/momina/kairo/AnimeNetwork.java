package com.momina.kairo;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class AnimeNetwork {
    private static final String ANILIST_URL = "https://" + "graphql.anilist.co";

    public static List<JSONObject> fetchAnime(String search, String genre, String sort) throws Exception {
        StringBuilder args = new StringBuilder("type: ANIME, isAdult: false");
        if (search != null && !search.isEmpty()) {
            args.append(", search: \"").append(search.replace("\"", "")).append("\"");
        }
        if (genre != null && !genre.isEmpty()) {
            args.append(", genre: \"").append(genre.replace("\"", "")).append("\"");
        }
        if ("AIRING".equals(sort)) {
            args.append(", status: RELEASING, sort: POPULARITY_DESC");
        } else if ("SCORE".equals(sort)) {
            args.append(", sort: SCORE_DESC");
        } else {
            args.append(", sort: TRENDING_DESC");
        }

        String gql = "query { Page(page: 1, perPage: 20) { media(" + args + ") { " +
                "id title { romaji english } coverImage { extraLarge large } bannerImage " +
                "averageScore episodes genres description(asHtml: false) } } }";

        JSONObject payload = new JSONObject();
        payload.put("query", gql);

        HttpURLConnection c = (HttpURLConnection) new URL(ANILIST_URL).openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Accept", "application/json");
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setDoOutput(true);

        try (OutputStream os = c.getOutputStream()) {
            os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
        }

        String raw;
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            raw = out.toString("UTF-8");
        } finally {
            c.disconnect();
        }

        JSONArray media = new JSONObject(raw)
                .getJSONObject("data")
                .getJSONObject("Page")
                .getJSONArray("media");

        List<JSONObject> out = new ArrayList<>();
        for (int i = 0; i < media.length(); i++) {
            JSONObject m = media.getJSONObject(i);
            JSONObject t = m.getJSONObject("title");
            String title = !t.isNull("english") ? t.getString("english") : t.optString("romaji", "Anime");

            JSONObject cover = m.getJSONObject("coverImage");
            String poster = !cover.isNull("extraLarge") ? cover.getString("extraLarge") : cover.optString("large", "");
            String banner = !m.isNull("bannerImage") ? m.getString("bannerImage") : poster;

            int rawScore = m.optInt("averageScore", 0);
            String score = rawScore > 0 ? String.format(Locale.ROOT, "%.1f", rawScore / 10.0) : "8.5";
            int eps = m.optInt("episodes", 12);

            JSONArray gArr = m.getJSONArray("genres");
            StringBuilder gStr = new StringBuilder();
            for (int j = 0; j < gArr.length(); j++) {
                gStr.append(gArr.getString(j)).append("  ");
            }

            String desc = m.isNull("description") ? "" : m.getString("description").replaceAll("<[^>]*>", "");
            String info = "Rating: " + score + "  |  " + eps + " Episodes  |  " + gStr.toString().trim();

            out.add(MainActivity.make(
                    "id", String.valueOf(m.getInt("id")),
                    "title", title,
                    "img", poster,
                    "banner", banner,
                    "genres", gStr.toString().trim(),
                    "synopsis", desc,
                    "score", score,
                    "info", info
            ));
        }
        return out;
    }
}
