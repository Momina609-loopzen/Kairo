package com.momina.kairo;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "comments")
public class CommentEntity {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public String animeId;
    public String username;
    public String commentText;
    public long createdAt;

    public CommentEntity(String animeId, String username, String commentText) {
        this.animeId = animeId;
        this.username = username;
        this.commentText = commentText;
        this.createdAt = System.currentTimeMillis();
    }
}
