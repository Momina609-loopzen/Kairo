package com.momina.kairo;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface CommentDao {
    @Insert
    void insertComment(CommentEntity comment);

    @Query("SELECT * FROM comments WHERE animeId = :animeId ORDER BY id DESC")
    List<CommentEntity> getComments(String animeId);

    @Query("SELECT DISTINCT animeId FROM comments ORDER BY id DESC")
    List<String> getCommentedAnimeIds();

    @Query("DELETE FROM comments WHERE id = :id")
    void deleteComment(int id);
}
