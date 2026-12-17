package com.momina.kairo;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface AnimeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(AnimeEntity anime);

    @Query("SELECT * FROM anime_records WHERE id = :id LIMIT 1")
    AnimeEntity getById(String id);

    @Query("SELECT * FROM anime_records WHERE isFavorite = 1 ORDER BY timestamp DESC")
    List<AnimeEntity> getFavorites();

    @Query("SELECT * FROM anime_records WHERE isWatched = 1 ORDER BY timestamp DESC")
    List<AnimeEntity> getHistory();

    @Query("UPDATE anime_records SET isWatched = 0")
    void clearHistory();
}
