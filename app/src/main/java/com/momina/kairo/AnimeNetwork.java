package com.momina.kairo;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class AnimeNetwork {
    private static final String ANILIST_URL = "https://anilist.co";
    private static SharedPreferences cachePrefs;

    public static void initCache(Context ctx) {
        if (cachePrefs == null && ctx != null) {
            cachePrefs = ctx.getApplicationContext().getSharedPreferences("kairo_offline_cache", Context.MODE_PRIVATE);
        }
    }

    private static String postGraphQL(String gql) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("query", gql);

        HttpURLConnection c = (HttpURLConnection) new URL(ANILIST_URL).openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Accept", "application/json");
        c.setConnectTimeout(7000);
        c.setReadTimeout(9000);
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

    public static List<JSONObject> fetchAnime(String search, String genre, String sort) {
        String cacheKey = "anime_" + (search == null ? "" : search) + "_" + (genre == null ? "" : genre) + "_" + sort;
        try {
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
            JSONArray toCache = new JSONArray();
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
                JSONObject item = MainActivity.make(String.valueOf(m.getInt("id")), title, poster, banner, score,
                        season + " • " + eps + " Eps", gStr.toString(), desc, season, String.valueOf(eps),
                        m.optString("status", "FINISHED"), "", "", "", "", "", "", "");
                out.add(item);
                toCache.put(item);
            }
            if (!out.isEmpty()) {
                if (cachePrefs != null) cachePrefs.edit().putString(cacheKey, toCache.toString()).apply();
                return out;
            }
        } catch (Exception ignored) { }

        if (cachePrefs != null && cachePrefs.contains(cacheKey)) {
            try {
                JSONArray cached = new JSONArray(cachePrefs.getString(cacheKey, "[]"));
                List<JSONObject> out = new ArrayList<>();
                for (int i = 0; i < cached.length(); i++) out.add(cached.getJSONObject(i));
                if (!out.isEmpty()) return out;
            } catch (Exception ignored) { }
        }
        return getOfflineAnime(search, genre);
    }
    private static List<JSONObject> getOfflineAnime(String search, String genre) {
        List<JSONObject> catalog = Arrays.asList(
                MainActivity.make("101922", "Demon Slayer: Kimetsu no Yaiba", "", "", "8.9", "Offline • 26 Eps",
                        "Action • Fantasy • Adventure", "Tanjiro sets out to become a demon slayer to avenge his family and cure his sister Nezuko.",
                        "SPRING 2019", "26", "FINISHED", "", "96", "", "", "", "", ""),
                MainActivity.make("113415", "Jujutsu Kaisen", "", "", "8.8", "Offline • 24 Eps",
                        "Action • Fantasy • Supernatural", "Yuji Itadori swallows a cursed talisman and enters a world of jujutsu sorcerers and curses.",
                        "FALL 2020", "24", "FINISHED", "", "94", "", "", "", "", ""),
                MainActivity.make("16498", "Attack on Titan", "", "", "9.1", "Offline • 25 Eps",
                        "Action • Drama • Fantasy", "Humanity fights for survival behind giant walls against man-eating Titans.",
                        "SPRING 2013", "25", "FINISHED", "", "92", "", "", "", "", ""),
                MainActivity.make("140960", "SPY x FAMILY", "", "", "8.7", "Offline • 25 Eps",
                        "Action • Comedy • Slice of Life", "A spy, an assassin, and a telepath form a fake family while hiding their true identities.",
                        "SPRING 2022", "25", "FINISHED", "", "90", "", "", "", "", ""),
                MainActivity.make("1535", "Death Note", "", "", "8.8", "Offline • 37 Eps",
                        "Mystery • Psychological • Sci-Fi", "A high school student discovers a supernatural notebook capable of killing anyone whose name is written in it.",
                        "FALL 2006", "37", "FINISHED", "", "89", "", "", "", "", ""),
                MainActivity.make("20", "Naruto", "", "", "8.4", "Offline • 220 Eps",
                        "Action • Adventure • Fantasy", "Young ninja Naruto Uzumaki seeks recognition and dreams of becoming the Hokage of his village.",
                        "FALL 2002", "220", "FINISHED", "", "87", "", "", "", "", ""),
                MainActivity.make("21", "One Piece", "", "", "9.0", "Offline • 1000+ Eps",
                        "Action • Adventure • Comedy", "Monkey D. Luffy sails the Grand Line with his crew in search of the legendary treasure One Piece.",
                        "FALL 1999", "1000", "RELEASING", "", "86", "", "", "", "", ""),
                MainActivity.make("154587", "Frieren: Beyond Journey's End", "", "", "9.2", "Offline • 28 Eps",
                        "Adventure • Drama • Fantasy", "An elven mage reflects on friendship and mortality after the defeat of the Demon King.",
                        "FALL 2023", "28", "FINISHED", "", "95", "", "", "", "", "")
        );

        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject item : catalog) {
            boolean matchSearch = search == null || search.isEmpty()
                    || item.optString("title").toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT));
            boolean matchGenre = genre == null || genre.isEmpty()
                    || item.optString("genres").toLowerCase(Locale.ROOT).contains(genre.toLowerCase(Locale.ROOT));
            if (matchSearch && matchGenre) filtered.add(item);
        }
        return filtered.isEmpty() ? catalog : filtered;
    }

    public static String[] resolveCharacterByAnilistId(int anilistId) {
        try {
            String gql = "query { Media(id: " + anilistId + ", type: ANIME) { " +
                    "title { english romaji } characters(sort: FAVOURITES_DESC, perPage: 1) { nodes { name { full } } } } }";
            JSONObject media = new JSONObject(postGraphQL(gql)).getJSONObject("data").getJSONObject("Media");
            JSONObject t = media.getJSONObject("title");
            String series = !t.isNull("english") ? t.getString("english") : t.optString("romaji", "Unknown Series");
            JSONArray nodes = media.getJSONObject("characters").getJSONArray("nodes");
            String charName = nodes.length() > 0 ? nodes.getJSONObject(0).getJSONObject("name").optString("full", "Lead Character") : "Lead Character";
            return new String[]{charName, series};
        } catch (Exception e) {
            return null;
        }
    }

    public static List<JSONObject> fetchCharacters(int page) {
        String cacheKey = "chars_page_" + page;
        try {
            String gql = "query { Page(page: " + page + ", perPage: 21) { characters(sort: FAVOURITES_DESC) { " +
                    "id name { full } image { large } description media(perPage: 1) { nodes { title { english romaji } } } } } }";
            JSONArray chars = new JSONObject(postGraphQL(gql)).getJSONObject("data").getJSONObject("Page").getJSONArray("characters");
            List<JSONObject> out = new ArrayList<>();
            JSONArray toCache = new JSONArray();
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
                toCache.put(obj);
            }
            if (!out.isEmpty()) {
                if (cachePrefs != null) cachePrefs.edit().putString(cacheKey, toCache.toString()).apply();
                return out;
            }
        } catch (Exception ignored) { }

        if (cachePrefs != null && cachePrefs.contains(cacheKey)) {
            try {
                JSONArray cached = new JSONArray(cachePrefs.getString(cacheKey, "[]"));
                List<JSONObject> out = new ArrayList<>();
                for (int i = 0; i < cached.length(); i++) out.add(cached.getJSONObject(i));
                if (!out.isEmpty()) return out;
            } catch (Exception ignored) { }
        }

        List<JSONObject> offlineChars = new ArrayList<>();
        String[][] fallback = {
                {"Satoru Gojo", "Jujutsu Kaisen", "The strongest jujutsu sorcerer and teacher at Tokyo Jujutsu High."},
                {"Tanjiro Kamado", "Demon Slayer", "Kind-hearted demon slayer with a heightened sense of smell."},
                {"Levi Ackerman", "Attack on Titan", "Captain of the Special Operations Squad, humanity's strongest soldier."},
                {"Anya Forger", "SPY x FAMILY", "A cheerful young telepath adopted by Loid and Yor Forger."},
                {"Naruto Uzumaki", "Naruto", "Hero of the Hidden Leaf Village and Seventh Hokage."},
                {"Monkey D. Luffy", "One Piece", "Captain of the Straw Hat Pirates aiming to become King of the Pirates."},
                {"Frieren", "Frieren: Beyond Journey's End", "An elven mage who traveled with the Hero's Party."},
                {"L Lawliet", "Death Note", "World-renowned detective investigating the Kira case."},
                {"Itachi Uchiha", "Naruto Shippuden", "Prodigy of the Uchiha clan who protected Konoha from the shadows."}
        };
        for (int i = 0; i < fallback.length; i++) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", "c" + page + "_" + i);
                obj.put("char_name", fallback[i][0]);
                obj.put("series", fallback[i][1]);
                obj.put("desc", fallback[i][2]);
                obj.put("img", "");
                offlineChars.add(obj);
            } catch (Exception ignored) { }
        }
        return offlineChars;
    }

    public static List<String> fetchSeriesEpisodes(String animeId, String animeTitle) {
        List<String> list = new ArrayList<>();
        try {
            int idNum = Integer.parseInt(animeId);
            if (idNum > 0) {
                String gql = "query { Media(id: " + idNum + ", type: ANIME) { episodes streamingEpisodes { title } } }";
                JSONObject media = new JSONObject(postGraphQL(gql)).getJSONObject("data").getJSONObject("Media");
                JSONArray streams = media.optJSONArray("streamingEpisodes");
                if (streams != null && streams.length() > 0) {
                    for (int i = 0; i < streams.length(); i++) {
                        list.add(streams.getJSONObject(i).optString("title", "Episode " + (i + 1)));
                    }
                    return list;
                }
            }
        } catch (Exception ignored) { }

        for (int i = 1; i <= 12; i++) {
            list.add("Episode " + i + " - " + animeTitle);
        }
        return list;
    }
}
