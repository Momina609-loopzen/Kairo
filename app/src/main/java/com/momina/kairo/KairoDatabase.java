package com.momina.kairo;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {AnimeEntity.class}, version = 1, exportSchema = false)
public abstract class KairoDatabase extends RoomDatabase {
    private static volatile KairoDatabase INSTANCE;

    public abstract AnimeDao animeDao();

    public static KairoDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (KairoDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            KairoDatabase.class,
                            "kairo_db"
                    ).allowMainThreadQueries().build();
                }
            }
        }
        return INSTANCE;
    }
}
