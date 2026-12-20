# Kairo

**AI-Powered Personalized Anime Streaming and Discovery Android Application**

## Overview

**Kairo** is an AI-enabled Android application that unifies personalized anime discovery, screenshot scene recognition, in-app video streaming, and offline library management. Built natively in **Android Studio (Java and XML)**, the system integrates a content-based machine learning recommendation engine developed in **Python (Google Colab)** with computer vision scene lookup via the **trace.moe API** and adaptive playback via **AndroidX Media3 ExoPlayer**.

## Problem Statement

Conventional anime platforms often present three key limitations for viewers:

* **Generic Discovery:** Recommendation feeds frequently highlight broadly popular titles rather than adapting to an individual user's specific genre and thematic preferences.

* **Screenshot Identification Gap:** Users who encounter an anime screenshot or clip online have no built-in way to identify the series, episode number, and exact timestamp.

* **Fragmented Watch and Offline State:** Users need reliable, integrated tracking for favorites, watched episodes, playback resumption ("Continue Watching"), and offline downloads.

Kairo solves these challenges within a single Android application by combining intelligent recommendations, screenshot lookup, local Room persistence, and offline-capable media playback.

## Project Objectives

* Build a responsive Android client supporting search, genre/category exploration, and structured metadata retrieval from an online anime API.

* Enable reverse scene recognition from camera captures or gallery images using the `trace.moe` API.

* Develop a custom TF-IDF and Cosine Similarity recommendation model in Python (`Scikit-learn`) and execute on-device ranking in Java based on favorites, watch history, and preferred genres.

* Stream authorized episodes in-app via `AndroidX Media3 ExoPlayer` while persisting playback progress, watch history, and offline downloads using `Room Database` and `Android DownloadManager`.

## Key Features and Screens

| Screen | Functionality | 
| ----- | ----- | 
| **Splash / Home** | Logo intro, search bar, and curated Trending, Popular, Recently Added, and personalized sections. | 
| **Search & Discover** | Title search, genre/category browsing, and catalog views displaying posters, descriptions, and ratings. | 
| **Snap-to-Anime + Result** | Capture a photo (`CameraX`) or select an image (`Photo Picker`) to query `trace.moe`; displays series title, episode, timestamp, similarity score, and scene preview. | 
| **Anime Details** | Displays poster, synopsis, genres/themes, ratings, episode list, and favorite toggling. | 
| **Video Player** | Streams authorized episodes via `Media3 ExoPlayer` with play/pause, seeking, fullscreen mode, subtitles, next-episode playback, and progress tracking. | 
| **For You** | Presents ML-ranked recommendations generated from favorites, watch history, and preferred genres with match percentages. | 
| **Favorites / Watch History** | Manages saved favorites, watched episodes, and "Continue Watching" state backed by `Room Database`. | 
| **Downloads** | Handles authorized episode downloads via `DownloadManager`, local storage tracking, offline playback, and deletion. | 
| **Profile & Settings** | Configures preferred genres, personalization options, app settings, and watch history clearing. | 

## System Architecture

Kairo follows a layered mobile architecture separating the UI presentation layer, networking, on-device ML scoring, media playback, and local storage:

```
+-------------------------------------------------------------------+
|                        Presentation Layer                         |
|   Activities / Fragments / XML Layouts / Glide Image Loading      |
+-------------------------------------------------------------------+
         |                        |                        |
         v                        v                        v
+-----------------+    +--------------------+    +------------------+
|  Media & Camera |    |   ML & Personalize |    |   Network Layer  |
| - Media3 Player |    | - TF-IDF / Cosine  |    | - Retrofit 2     |
| - CameraX       |    |   Ranking Engine   |    | - Anime API      |
| - Photo Picker  |    | - Match Scoring    |    | - trace.moe API  |
+-----------------+    +--------------------+    +------------------+
         |                        |                        |
         +------------------------+------------------------+
                                  |
                                  v
+-------------------------------------------------------------------+
|                     Local Persistence & Storage                   |
|        Room Database (SQLite)  |  Android DownloadManager         |
+-------------------------------------------------------------------+

```

## AI and Machine Learning Pipeline

* **Computer Vision (Snap-to-Anime):** Selected images are sent over HTTPS using `Retrofit` to the `trace.moe` API, which matches the frame against indexed anime scenes and returns the series title, episode number, timestamp, similarity score, and preview without requiring custom image model training.

* **Custom Recommendation System:** Anime metadata (descriptions, genres, and themes) is collected through an anime API and processed in Python on Google Colab using `Scikit-learn` (**TF-IDF** vectorization and **Cosine Similarity**). Exported vectorizer and model components are integrated into Java and combined with user favorites, watch history, and preferred genres from `Room Database` to rank titles on the **For You** screen.

## Technology Stack

| Category | Technologies & Tools | 
| ----- | ----- | 
| **Mobile Development** | Android Studio, Java, XML, Glide, GitHub | 
| **Machine Learning** | Python, Google Colab, Scikit-learn (TF-IDF, Cosine Similarity) | 
| **APIs & Media** | Anime Metadata API, Retrofit, trace.moe API, CameraX, Android Photo Picker, Media3 ExoPlayer, Android DownloadManager | 
| **Local Storage** | Room Database | 

## Installation and Setup

1. Clone the repository:

   ```
   git clone https://github.com/<your-username>/Kairo.git
   
   ```

2. Open the project in **Android Studio** and allow Gradle to sync all dependencies (`Media3`, `Room`, `Retrofit`, `CameraX`, `Glide`).

3. Configure your anime metadata API base URL in the Retrofit client class and ensure `INTERNET` and `CAMERA` permissions are declared in `AndroidManifest.xml`.

4. Place the exported TF-IDF model assets in `app/src/main/assets/`.

5. Build and run the application on a physical Android device or emulator (API 24+).

## Development Methodology

1. Project setup in Android Studio and XML UI design across all nine screens.

2. Anime metadata API integration (`Retrofit`) and video streaming (`Media3 ExoPlayer`).

3. Screenshot recognition integration (`CameraX`, `Photo Picker`, `trace.moe` API).

4. Recommendation model development (TF-IDF and Cosine Similarity in Google Colab) and Java ranking integration.

5. `Room Database` persistence, offline downloads (`DownloadManager`), behavioral personalization, and end-to-end device testing.

## Content Compliance

Kairo is built strictly for academic and software engineering purposes. Only legally available media and authorized sources that explicitly permit streaming and downloading are used.
