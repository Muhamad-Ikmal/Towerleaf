package com.towerleaf.garden;

import static com.towerleaf.garden.Garden.*;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Demo and personal gardens have different databases. Each harvest is atomic. */
final class GardenStore extends SQLiteOpenHelper {
    private final boolean demo;

    GardenStore(Context ctx, boolean demo) {
        super(ctx, demo ? "sample.db" : "garden.db", null, 3);
        this.demo = demo;
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createPlans(db);
        if (oldVersion < 3) {
            try (Cursor c = db.rawQuery("SELECT * FROM crops LIMIT 0", null)) {
                if (c.getColumnIndex("snapshot") == -1)
                    db.execSQL("ALTER TABLE crops ADD COLUMN snapshot TEXT");
                if (c.getColumnIndex("custom") == -1)
                    db.execSQL("ALTER TABLE crops ADD COLUMN custom INTEGER DEFAULT 0");
            }
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE towers(id INTEGER PRIMARY KEY,name TEXT UNIQUE COLLATE"
                        + " NOCASE,capacity INTEGER CHECK(capacity BETWEEN 1 AND 999),art"
                        + " INTEGER,waterTime TEXT,cool TEXT,warm TEXT,hot TEXT,product TEXT,dose"
                        + " TEXT,feedTime TEXT,intervalDays INTEGER,firstFeed TEXT,waterDone"
                        + " TEXT,feedDone TEXT)");
        db.execSQL(
                "CREATE TABLE crops(id INTEGER PRIMARY KEY,tower INTEGER REFERENCES towers(id) ON"
                    + " DELETE CASCADE,name TEXT,amount INTEGER CHECK(amount>0),planted TEXT,target"
                    + " TEXT,snapshot TEXT,custom INTEGER DEFAULT 0)");
        db.execSQL(
                "CREATE TABLE harvests(id INTEGER PRIMARY KEY,towerName TEXT,crop TEXT,amount"
                        + " INTEGER,planted TEXT,harvested TEXT)");
        createPlans(db);
        if (demo) seed(db);
    }

    private void createPlans(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE pumps(tower INTEGER PRIMARY KEY REFERENCES towers(id) ON DELETE"
                        + " CASCADE, data TEXT NOT NULL)");
        db.execSQL(
                "CREATE TABLE pots(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT UNIQUE COLLATE"
                        + " NOCASE,data TEXT NOT NULL)");
    }

    void savePlan(long id, PumpPlan plan) {
        writePlan(getWritableDatabase(), id, plan);
    }

    private void writePlan(SQLiteDatabase db, long id, PumpPlan plan) {
        plan.validate();
        ContentValues row = new ContentValues();
        row.put("tower", id);
        row.put("data", plan.encode());
        db.replaceOrThrow("pumps", null, row);
    }

    PumpPlan pump(long id) {
        try (Cursor r =
                getReadableDatabase().rawQuery("SELECT data FROM pumps WHERE tower=?", arg(id))) {
            return PumpPlan.read(r.moveToFirst() ? r.getString(0) : null);
        }
    }

    List<Pot> pots() {
        List<Pot> out = new ArrayList<>();
        try (Cursor r =
                getReadableDatabase().rawQuery("SELECT id,data FROM pots ORDER BY id DESC", null)) {
            while (r.moveToNext()) out.add(Pot.read(r.getLong(0), r.getString(1)));
        }
        return out;
    }

    void savePot(Pot p) {
        writePot(getWritableDatabase(), p);
    }

    private void writePot(SQLiteDatabase db, Pot p) {
        if (p.name.trim().isEmpty() || p.plant.trim().isEmpty())
            throw new IllegalArgumentException(Lang.t("Enter a pot name and a plant."));
        if (p.planted.isAfter(LocalDate.now())
                || p.check.isBefore(p.planted)
                || p.harvest != null && p.harvest.isBefore(p.planted)
                || p.lastWater != null && p.lastWater.isBefore(p.planted)
                || !p.food.isEmpty() && p.feed.isBefore(p.planted))
            throw new IllegalArgumentException(Lang.t("Check the planting and care dates."));
        ContentValues v = new ContentValues();
        v.put("name", p.name);
        v.put("data", p.encode());
        try {
            if (p.id == 0) p.id = db.insertOrThrow("pots", null, v);
            else if (db.update("pots", v, "id=?", arg(p.id)) != 1)
                throw new IllegalArgumentException(Lang.t("Reopen this pot."));
        } catch (android.database.sqlite.SQLiteConstraintException duplicate) {
            throw new IllegalArgumentException(Lang.t("Choose a different pot name."));
        }
    }

    void finishPot(Pot p, boolean record) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (db.delete("pots", "id=?", arg(p.id)) == 1 && record) {
                ContentValues v = new ContentValues();
                v.put("towerName", "Pot · " + p.name);
                v.put("crop", p.plant);
                v.put("amount", 1);
                v.put("planted", p.planted.toString());
                v.put("harvested", LocalDate.now().toString());
                db.insertOrThrow("harvests", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void seed(SQLiteDatabase db) {
        LocalDate day = LocalDate.now();
        String[] names = {"Butterhead", "Sweet basil", "Red oak lettuce"};
        int[] count = {18, 24, 12}, days = {6, 12, 0}, ages = {24, 8, 35};
        Pot basil = new Pot();
        basil.name = "Kitchen window";
        basil.plant = "Sweet basil";
        basil.location = "Indoors";
        basil.size = "16 cm";
        basil.soil = "Potting mix";
        basil.planted = day.minusDays(16);
        basil.watered(day);
        basil.harvest = day.plusDays(10);
        basil.notes = "Turn towards the light.";
        writePot(db, basil);
        Pot chilli = new Pot();
        chilli.name = "Balcony";
        chilli.plant = "Chilli pepper";
        chilli.size = "25 cm";
        chilli.soil = "Potting mix";
        chilli.checkDays = 2;
        chilli.planted = day.minusDays(38);
        chilli.watered(day.minusDays(2));
        chilli.harvest = day.plusDays(34);
        chilli.food = "Sample pot fertiliser";
        chilli.feed = day;
        writePot(db, chilli);
        for (int i = 0; i < 3; i++) {
            Tower t = new Tower(0, "Tower 0" + (i + 1), 24, i);
            t.waterTime = new String[] {"07:30", "08:00", "09:00"}[i];
            t.cool = "0.7";
            t.warm = "1";
            t.hot = "1.5";
            t.product = "Sample nutrient A + B";
            t.dose = "5 mL each (demo)";
            t.firstFeed = day.plusDays(i == 1 ? 0 : 3);
            if (i == 0) t.waterDone = day;
            t.id = db.insertOrThrow("towers", null, values(t));
            PumpPlan demoPlan = new PumpPlan();
            demoPlan.preset(i == 0 ? 0 : i == 1 ? 2 : 1);
            demoPlan.enabled = true;
            demoPlan.watts = 25;
            if (i == 1) demoPlan.started = day.minusDays(8);
            writePlan(db, t.id, demoPlan);
            db.insertOrThrow(
                    "crops",
                    null,
                    values(
                            t.id,
                            new Crop(
                                    0,
                                    names[i],
                                    count[i],
                                    day.minusDays(ages[i]),
                                    day.plusDays(days[i]))));
        }
    }

    void resetDemo() {
        if (!demo) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("towers", null, null);
            db.delete("harvests", null, null);
            db.delete("pots", null, null);
            seed(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private ContentValues values(Tower t) {
        ContentValues v = new ContentValues();
        v.put("name", t.name);
        v.put("capacity", t.capacity);
        v.put("art", t.art);
        v.put("waterTime", t.waterTime);
        v.put("cool", t.cool);
        v.put("warm", t.warm);
        v.put("hot", t.hot);
        v.put("product", t.product);
        v.put("dose", t.dose);
        v.put("feedTime", t.feedTime);
        v.put("intervalDays", t.interval);
        v.put("firstFeed", t.firstFeed.toString());
        v.put("waterDone", t.waterDone == null ? null : t.waterDone.toString());
        v.put("feedDone", t.feedDone == null ? null : t.feedDone.toString());
        return v;
    }

    private ContentValues values(long tower, Crop c) {
        ContentValues v = new ContentValues();
        v.put("name", c.name);
        v.put("amount", c.count);
        v.put("tower", tower);
        v.put("planted", c.planted.toString());
        v.put("target", c.target == null ? null : c.target.toString());
        v.put("snapshot", c.snapshot);
        v.put("custom", c.custom ? 1 : 0);
        return v;
    }

    private String[] arg(long id) {
        return new String[] {Long.toString(id)};
    }

    void save(Tower t) {
        if (t.capacity < t.used())
            throw new IllegalArgumentException(Lang.t("Capacity must cover all existing plants."));
        SQLiteDatabase db = getWritableDatabase();
        if (t.id == 0) t.id = db.insertOrThrow("towers", null, values(t));
        else db.update("towers", values(t), "id=?", arg(t.id));
    }

    void saveCrop(Tower t, Crop c) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try (Cursor cur =
                db.rawQuery(
                        "SELECT capacity-COALESCE((SELECT SUM(amount) FROM crops WHERE"
                                + " tower=towers.id AND id<>?),0) FROM towers WHERE id=?",
                        new String[] {"" + c.id, "" + t.id})) {
            if (!cur.moveToFirst() || c.count > cur.getInt(0))
                throw new IllegalArgumentException(Lang.t("Not enough slots."));
            if (c.id == 0) db.insertOrThrow("crops", null, values(t.id, c));
            else
                db.update(
                        "crops",
                        values(t.id, c),
                        "id=? AND tower=?",
                        new String[] {"" + c.id, "" + t.id});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void deleteEmpty(Tower t) {
        getWritableDatabase()
                .delete(
                        "towers",
                        "id=? AND NOT EXISTS (SELECT 1 FROM crops WHERE tower=towers.id)",
                        arg(t.id));
    }

    void finish(Tower t, Crop selected, boolean record) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Crop c : t.crops) {
                if (selected != null && selected.id != c.id) continue;
                if (db.delete("crops", "id=? AND tower=?", new String[] {"" + c.id, "" + t.id})
                        != 1)
                    throw new IllegalArgumentException(
                            Lang.t("Plant list changed. Reopen this tower."));
                if (record) {
                    ContentValues v = new ContentValues();
                    v.put("towerName", t.name);
                    v.put("crop", c.name);
                    v.put("amount", c.count);
                    v.put("planted", c.planted.toString());
                    v.put("harvested", LocalDate.now().toString());
                    db.insertOrThrow("harvests", null, v);
                }
            }
            if (selected == null || t.crops.size() == 1)
                db.execSQL(
                        "UPDATE towers SET waterDone=NULL,feedDone=NULL,firstFeed=? WHERE id=?",
                        new Object[] {t.nextFeed().toString(), t.id});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<Tower> towers() {
        List<Tower> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor r = db.rawQuery("SELECT * FROM towers ORDER BY id", null)) {
            while (r.moveToNext()) {
                Tower t = new Tower(r.getLong(0), r.getString(1), r.getInt(2), r.getInt(3));
                t.waterTime = r.getString(4);
                t.cool = r.getString(5);
                t.warm = r.getString(6);
                t.hot = r.getString(7);
                t.product = r.getString(8);
                t.dose = r.getString(9);
                t.feedTime = r.getString(10);
                t.interval = r.getInt(11);
                t.firstFeed = LocalDate.parse(r.getString(12));
                if (!r.isNull(13)) t.waterDone = LocalDate.parse(r.getString(13));
                if (!r.isNull(14)) t.feedDone = LocalDate.parse(r.getString(14));
                try (Cursor c =
                        db.rawQuery(
                                "SELECT id,name,amount,planted,target,snapshot,custom FROM crops"
                                        + " WHERE tower=? ORDER BY target IS NULL,target",
                                arg(t.id))) {
                    while (c.moveToNext()) {
                        Crop crop =
                                new Crop(
                                        c.getLong(0),
                                        c.getString(1),
                                        c.getInt(2),
                                        LocalDate.parse(c.getString(3)),
                                        c.isNull(4) ? null : LocalDate.parse(c.getString(4)));
                        crop.snapshot = c.getString(5);
                        crop.custom = c.getInt(6) != 0;
                        t.crops.add(crop);
                    }
                }
                out.add(t);
            }
        }
        return out;
    }

    List<String[]> history() {
        List<String[]> entries = new ArrayList<>();
        try (Cursor r =
                getReadableDatabase()
                        .rawQuery(
                                "SELECT crop,amount,towerName,harvested FROM harvests ORDER BY id"
                                        + " DESC",
                                null)) {
            while (r.moveToNext())
                entries.add(
                        new String[] {
                            r.getString(0), r.getString(1), r.getString(2), r.getString(3)
                        });
        }
        return entries;
    }
}
