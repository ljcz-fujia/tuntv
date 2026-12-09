package com.fongmi.android.tv.line;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.db.dao.LineStatDao;

/**
 * Line statistics live in their own database so the main config/history database
 * is never migrated for this feature.
 */
@Database(entities = {LineStat.class}, version = 1, exportSchema = false)
public abstract class LineStatDatabase extends RoomDatabase {

    private static final String NAME = "line_stats";
    private static volatile LineStatDatabase instance;

    public static synchronized LineStatDatabase get() {
        if (instance == null) instance = create();
        return instance;
    }

    private static LineStatDatabase create() {
        return Room.databaseBuilder(App.get(), LineStatDatabase.class, NAME)
                .fallbackToDestructiveMigration(true)
                .allowMainThreadQueries()
                .build();
    }

    public abstract LineStatDao getLineStatDao();
}
