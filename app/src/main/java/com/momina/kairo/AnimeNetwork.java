package com.momina.kairo;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class AnimeNetwork {
    private static final String ANILIST_URL = "https://anilist.co";

    private static String postGraphQL(String gql) throws Exception {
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

        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    public static List<JSONObject> fetchAnime(String search, String genre, String sort) throws Exception {
        StringBuilder args = new StringBuilder("type: ANIME, isAdult: false");
        if (search != null && !search.isEmpty()) args.append(", search: \"").append(search.replace("\"", "")).append("\"");
        if (genre != null && !genre.isEmpty()) args.append(", genre: \"").append(genre.replace("\"", "")).append("\"");
        if ("AIRING".equals(sort)) args.append(", status: RELEASING, sort: POPULARITY_DESC");
        else if ("SCORE".equals(sort)) args.append(", sort: SCORE_DESC");
        else args.append(", sort: TRENDING_DESC");

        String gql = "query { Page(page: 1, perPage: 20) { media(" + args + ") { " +
                "id title { romaji english } coverImage { extraLarge large } bannerImage " +
                "averageScore episodes season seasonYear status genres description(asHtml: false) } } }";

        JSONArray media = new JSONObject(postGraphQL(gql)).getJSONObject("data").getJSONObject("Page").getJSONArray("media");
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
            String season = m.isNull("season") ? "Season 1" : m.getString("season") + " " + m.optInt("seasonYear", 2024);

            JSONArray gArr = m.getJSONArray("genres");
            StringBuilder gStr = new StringBuilder();
            for (int j = 0; j < gArr.length(); j++) {
                if (j > 0) gStr.append(" • ");
                gStr.append(gArr.getString(j));
            }
            String desc = m.isNull("description") ? "" : m.getString("description").replaceAll("<[^>]*>", "");
            out.add(MainActivity.make(String.valueOf(m.getInt("id")), title, poster, banner, score,
                    season + " • " + eps + " Eps", gStr.toString(), desc, season, String.valueOf(eps),
                    m.optString("status", "FINISHED"), "", "", "", "", "", "", ""));
        }
        return out;
    }

    public static List<JSONObject> fetchCharacters(int page) throws Exception {
        String gql = "query { Page(page: " + page + ", perPage: 21) { characters(sort: FAVOURITES_DESC) { " +
                "id name { full } image { large } description media(perPage: 1) { nodes { title { english romaji } } } } } }";
        JSONArray chars = new JSONObject(postGraphQL(gql)).getJSONObject("data").getJSONObject("Page").getJSONArray("characters");
        List<JSONObject> out = new ArrayList<>();
        for (int i = 0; i < chars.length(); i++) {
            JSONObject c = chars.getJSONObject(i);
            JSONObject obj = new JSONObject();
            obj.put("id", String.valueOf(c.optInt("id")));
            obj.put("char_name", c.getJSONObject("name").optString("full", "Character"));
            obj.put("img", c.getJSONObject("image").optString("large", ""));
            obj.put("desc", c.optString("description", "").replaceAll("<[^>]*>", ""));
            JSONArray nodes = c.getJSONObject("media").getJSONArray("nodes");
            String series = nodes.length() > 0 ? (!nodes.getJSONObject(0).getJSONObject("title").isNull("english")
                                                  ? nodes.getJSONObject(0).getJSONObject("title").getString("english")
                                                  : nodes.getJSONObject(0).getJSONObject("title").optString("romaji", "Anime")) : "Anime";
            obj.put("series", series);
            out.add(obj);
        }
        return out;
    }

    public static List<JSONObject> fetchSeriesEpisodes(String animeId, String animeTitle) throws Exception {
        List<JSONObject> list = new ArrayList<>();
        int idNum = 0;
        try { idNum = Integer.parseInt(animeId); } catch (Exception ignored) {}
        if (idNum <= 0) return list;

        String gql = "query { Media(id: " + idNum + ", type: ANIME) { episodes bannerImage coverImage { extraLarge } streamingEpisodes { title thumbnail url site } } }";
        JSONObject media = new JSONObject(postGraphQL(gql)).getJSONObject("data").getJSONObject("Media");
        String fallbackImg = !media.isNull("bannerImage") ? media.getString("bannerImage") : media.getJSONObject("coverImage").optString("extraLarge", "");

        JSONArray streams = media.optJSONArray("streamingEpisodes");
        if (streams != null && streams.length() > 0) {
            for (int i = 0; i < streams.length(); i++) {
                JSONObject epObj = streams.getJSONObject(i);
                JSONObject item = new JSONObject();
                item.put("ep", String.valueOf(i + 1));
                item.put("title", epObj.optString("title", animeTitle + " - Episode " + (i + 1)));
                item.put("thumbnail", epObj.optString("thumbnail", fallbackImg));
                item.put("img", epObj.optString("thumbnail", fallbackImg));
                item.put("url", epObj.optString("url", ""));
                item.put("site", epObj.optString("site", "Stream"));
                list.add(item);
            }
        } else {
            int total = Math.min(Math.max(media.optInt("episodes", 12), 1), 24);
            for (int i = 1; i <= total; i++) {
                JSONObject item = new JSONObject();
                item.put("ep", String.valueOf(i));
                item.put("title", animeTitle + " - Episode " + i);
                item.put("thumbnail", fallbackImg);
                item.put("img", fallbackImg);
                item.put("url", "");
                item.put("site", "HD");
                list.add(item);
            }
        }
        return list;
    }
}
