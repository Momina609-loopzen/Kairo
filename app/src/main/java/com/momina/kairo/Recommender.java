package com.momina.kairo;

import org.json.JSONObject;
import java.util.*;

/** Content-based filtering: TF-IDF vectors compared with cosine similarity. */
public class Recommender {
    static List<String> words(JSONObject a) {
        List<String> out = new ArrayList<>();
        String text = a.optString("genres") + " " + a.optString("genres") + " " + a.optString("synopsis");
        for (String w : text.toLowerCase(Locale.ROOT).split("[^a-z]+")) if (w.length() > 3) out.add(w);
        return out;
    }

    static Map<String, Double> vector(List<String> words, Map<String, Integer> df, int n) {
        Map<String, Double> v = new HashMap<>();
        for (String w : words) v.merge(w, Math.log((n + 1.0) / (df.getOrDefault(w, 0) + 1.0)) + 1, Double::sum);
        return v;
    }

    static double cosine(Map<String, Double> a, Map<String, Double> b) {
        double dot = 0, x = 0, y = 0;
        for (Map.Entry<String, Double> e : a.entrySet()) {
            dot += e.getValue() * b.getOrDefault(e.getKey(), 0.0);
            x += e.getValue() * e.getValue();
        }
        for (double d : b.values()) y += d * d;
        return x == 0 || y == 0 ? 0 : dot / Math.sqrt(x * y);
    }

    public static List<JSONObject> rank(List<JSONObject> liked, List<JSONObject> all) {
        Map<String, Integer> df = new HashMap<>();
        for (JSONObject a : all) for (String w : new HashSet<>(words(a))) df.merge(w, 1, Integer::sum);
        List<String> profile = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JSONObject a : liked) { profile.addAll(words(a)); seen.add(a.optString("id")); }
        Map<String, Double> me = vector(profile, df, all.size());
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject a : all) {
            if (seen.contains(a.optString("id"))) continue;
            try { a.put("match", Math.round(cosine(me, vector(words(a), df, all.size())) * 100)); } catch (Exception ignored) { }
            out.add(a);
        }
        out.sort((p, q) -> q.optInt("match") - p.optInt("match"));
        return out;
    }
}
