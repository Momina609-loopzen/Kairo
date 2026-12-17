# Kairo – AI-Powered Personalized Anime Streaming & Discovery Android App

**Kairo** is an AI-powered Android application built with **Java, XML, and Python** that combines machine learning, computer vision, and modern Android media streaming.

## Key Features
- **Splash & Home Discovery:** Trending and popular anime powered by the Jikan REST API with live title search.
- **Snap-to-Anime (Computer Vision):** Identify any anime title, episode, and timestamp from a screenshot or camera photo via the `trace.moe` API.
- **AI For You Recommendations:** Content-based filtering using **TF-IDF and Cosine Similarity** (`Recommender.java` + Python Scikit-learn script in `ml/kairo_recommender.py`).
- **In-App Streaming & Offline Downloads:** Built with **AndroidX Media3 ExoPlayer** and Android **DownloadManager**.
- **Room Database Persistence:** Offline storage for Favorites, Watch History, and playback tracking.
