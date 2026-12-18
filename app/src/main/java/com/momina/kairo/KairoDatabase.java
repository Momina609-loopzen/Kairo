package com.momina.kairo;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {AnimeEntity.class, CommentEntity.class}, version = 2, exportSchema = false)
public abstract class KairoDatabase extends RoomDatabase {
    private static volatile KairoDatabase INSTANCE;

    public abstract AnimeDao animeDao();
    public abstract CommentDao commentDao();

    public static KairoDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (KairoDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            KairoDatabase.class,
                            "kairo_db"
                    ).fallbackToDestructiveMigration().allowMainThreadQueries().build();
                }
            }
        }
        return INSTANCE;
    }
}
