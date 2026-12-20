package com.momina.kairo;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class AnimeNetwork {
    private static final String ANILIST_URL = "https://" + "graphql.anilist.co";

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
                "averageScore episodes season seasonYear status genres description(asHtml: false) } } }";

        JSONArray media = new JSONObject(postGraphQL(gql))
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
            String season = m.isNull("season") ? "Season 1" : m.getString("season") + " " + m.optInt("seasonYear", 2024);

            JSONArray gArr = m.getJSONArray("genres");
            StringBuilder gStr = new StringBuilder();
            for (int j = 0; j < gArr.length(); j++) {
                gStr.append(gArr.getString(j)).append("  ");
            }

            String desc = m.isNull("description") ? "" : m.getString("description").replaceAll("<[^>]*>", "");
            String info = "Rating " + score + "  |  " + eps + " Episodes  |  " + season;

            out.add(MainActivity.make(
                    "id", String.valueOf(m.getInt("id")),
                    "title", title,
                    "img", poster,
                    "banner", banner,
                    "genres", gStr.toString().trim(),
                    "synopsis", desc,
                    "score", score,
                    "episodes", String.valueOf(eps),
                    "info", info
            ));
        }
        return out;
    }

    public static List<String> fetchSeriesEpisodes(String animeId, String fallbackTitle) throws Exception {
        int id = Integer.parseInt(animeId);
        String gql = "query { Media(id: " + id + ", type: ANIME) { " +
                "episodes status streamingEpisodes { title } " +
                "relations { edges { relationType node { title { romaji english } episodes format } } } } }";

        JSONObject media = new JSONObject(postGraphQL(gql))
                .getJSONObject("data")
                .getJSONObject("Media");

        List<String> episodesList = new ArrayList<>();
        JSONArray streamEps = media.optJSONArray("streamingEpisodes");
        if (streamEps != null && streamEps.length() > 0) {
            int limit = Math.min(streamEps.length(), 24);
            for (int i = 0; i < limit; i++) {
                String epTitle = streamEps.getJSONObject(i).optString("title", "Episode " + (i + 1));
                episodesList.add("Watch  |  " + epTitle);
            }
            return episodesList;
        }

        int totalEps = media.optInt("episodes", 12);
        if (totalEps <= 0) totalEps = 12;
        int showCount = Math.min(totalEps, 24);
        for (int i = 1; i <= showCount; i++) {
            episodesList.add("Watch  |  Episode " + i + " - " + fallbackTitle);
        }
        return episodesList;
    }
    public static List<JSONObject> fetchCharacters(int page) throws Exception {
        String gql = "query { Page(page: " + page + ", perPage: 16) { characters(sort: FAVOURITES_DESC) { " +
                "id name { full } image { large } description(asHtml: false) " +
                "media(sort: POPULARITY_DESC, perPage: 1) { nodes { title { english romaji } } } } } }";

        JSONArray chars = new JSONObject(postGraphQL(gql))
                .getJSONObject("data")
                .getJSONObject("Page")
                .getJSONArray("characters");

        List<JSONObject> out = new ArrayList<>();
        for (int i = 0; i < chars.length(); i++) {
            JSONObject c = chars.getJSONObject(i);
            String name = c.getJSONObject("name").optString("full", "Character");
            String img = c.getJSONObject("image").optString("large", "");
            String bio = c.isNull("description") ? "Popular anime character." : c.getString("description").replaceAll("<[^>]*>", "");
            if (bio.length() > 260) bio = bio.substring(0, 260) + "...";

            String series = "Popular Series";
            JSONArray nodes = c.getJSONObject("media").optJSONArray("nodes");
            if (nodes != null && nodes.length() > 0) {
                JSONObject t = nodes.getJSONObject(0).getJSONObject("title");
                series = !t.isNull("english") ? t.getString("english") : t.optString("romaji", "Anime Series");
            }

            out.add(MainActivity.make(
                    "char_name", name,
                    "series", series,
                    "img", img,
                    "bio", bio
            ));
        }
        return out;
    }

    public static String fetchLeadCharacterForMedia(int mediaId) throws Exception {
        String gql = "query { Media(id: " + mediaId + ", type: ANIME) { " +
                "characters(sort: ROLE, perPage: 1) { nodes { name { full } } } } }";
        JSONArray nodes = new JSONObject(postGraphQL(gql))
                .getJSONObject("data")
                .getJSONObject("Media")
                .getJSONObject("characters")
                .getJSONArray("nodes");
        if (nodes.length() > 0) {
            return nodes.getJSONObject(0).getJSONObject("name").optString("full", "");
        }
        return "";
    }


}
