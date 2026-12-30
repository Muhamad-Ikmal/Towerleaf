package com.towerleaf.garden;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;

import java.util.*;

/** Independent of the demo garden and the user's towers. One record per botanical ID. */
final class PlantLibrary extends SQLiteOpenHelper {
    PlantLibrary(Context context) {
        super(context, "plants.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE saved (id INTEGER PRIMARY KEY, data TEXT NOT NULL, updated INTEGER"
                        + " NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {}

    void save(Plant p) {
        ContentValues v = new ContentValues();
        v.put("id", p.id);
        v.put("data", p.encode());
        v.put("updated", System.currentTimeMillis());
        getWritableDatabase().replaceOrThrow("saved", null, v);
    }

    List<Plant> list() {
        List<Plant> plants = new ArrayList<>();
        try (Cursor rows =
                getReadableDatabase()
                        .rawQuery("SELECT data FROM saved ORDER BY updated DESC, id DESC", null)) {
            while (rows.moveToNext()) plants.add(Plant.decode(rows.getString(0)));
        }
        return plants;
    }

    void remove(long id) {
        getWritableDatabase().delete("saved", "id=?", new String[] {Long.toString(id)});
    }
}
