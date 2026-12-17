package com.momina.kairo;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "anime_records")
public class AnimeEntity {
    @PrimaryKey
    @NonNull
    public String id;
    public String title;
    public String img;
    public String genres;
    public String synopsis;
    public String info;
    public boolean isFavorite;
    public boolean isWatched;
    public String videoUri;
    public long timestamp;

    public AnimeEntity(@NonNull String id, String title, String img, String genres, String synopsis, String info) {
        this.id = id;
        this.title = title;
        this.img = img;
        this.genres = genres;
        this.synopsis = synopsis;
        this.info = info;
        this.timestamp = System.currentTimeMillis();
    }
}
