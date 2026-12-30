package com.towerleaf.garden;

import static com.towerleaf.garden.Garden.*;

import android.database.sqlite.SQLiteDatabase;

/** Each planting keeps a copy. Only an explicit update changes existing schedules. */
final class LinkedPlants {
    int towers, pots, protectedCount;

    void visit(GardenStore db, Plant changed, boolean apply) {
        SQLiteDatabase sql = db.getWritableDatabase();
        if (apply) sql.beginTransaction();
        try {
            for (Tower t : db.towers()) {
                boolean found = false;
                for (Crop c : t.crops) {
                    if (c.snapshot == null) continue;
                    Plant old = Plant.decode(c.snapshot);
                    if (old.id != changed.id) continue;
                    found = true;
                    if (c.custom || old.plan.stage != changed.plan.stage) {
                        protectedCount++;
                        continue;
                    }
                    if (apply) {
                        c.name = changed.name;
                        c.snapshot = changed.encode();
                        c.target = changed.plan.first(c.planted);
                        db.saveCrop(t, c);
                    }
                }
                if (found) towers++;
            }
            for (Pot p : db.pots()) {
                if (p.profile == null || p.profile.id != changed.id) continue;
                pots++;
                if (p.profile.plan.stage != changed.plan.stage) {
                    protectedCount++;
                    continue;
                }
                if (apply) {
                    p.apply(changed, p.planted);
                    db.savePot(p);
                }
            }
            if (apply) sql.setTransactionSuccessful();
        } finally {
            if (apply) sql.endTransaction();
        }
    }
}
