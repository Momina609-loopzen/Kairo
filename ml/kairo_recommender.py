import json
import requests
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

# 1. Fetch Anime Metadata from Jikan API
url = "https://jikan.moe"
response = requests.get(url).json()
anime_list = response.get("data", [])

documents = []
titles = []

for anime in anime_list:
    title = anime.get("title", "")
    synopsis = anime.get("synopsis") or ""
    genres = " ".join([g["name"] for g in anime.get("genres", [])])
    themes = " ".join([t["name"] for t in anime.get("themes", [])])
    combined_features = f"{genres} {genres} {themes} {synopsis}"
    titles.append(title)
    documents.append(combined_features)

# 2. Build TF-IDF Matrix & Compute Cosine Similarity
vectorizer = TfidfVectorizer(stop_words="english", max_features=500)
tfidf_matrix = vectorizer.fit_transform(documents)
similarity_matrix = cosine_similarity(tfidf_matrix, tfidf_matrix)

# 3. Export Vocabulary & Weights for Android Java Integration
export_data = {
    "vocabulary": vectorizer.vocabulary_,
    "idf": vectorizer.idf_.tolist(),
    "titles": titles
}

with open("kairo_tfidf_model.json", "w", encoding="utf-8") as f:
    json.dump(export_data, f, indent=2)

print("Kairo TF-IDF & Cosine Similarity Model Exported Successfully!")
