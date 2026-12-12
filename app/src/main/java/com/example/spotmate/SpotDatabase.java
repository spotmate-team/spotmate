package com.example.spotmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

// 스팟과 반응을 휴대폰 내부 SQLite에 저장
public class SpotDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "spotmate_local.db";
    private static final int DB_VERSION = 1;
    private final Context context;

    public SpotDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.context = context.getApplicationContext();
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE spots (id INTEGER PRIMARY KEY AUTOINCREMENT, author TEXT NOT NULL, place TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, created_at INTEGER NOT NULL, media_path TEXT NOT NULL, media_type TEXT NOT NULL, comment TEXT, mood TEXT, tags TEXT)");
        db.execSQL("CREATE TABLE reactions (id INTEGER PRIMARY KEY AUTOINCREMENT, spot_id INTEGER NOT NULL, reaction_type TEXT NOT NULL, UNIQUE(spot_id, reaction_type), FOREIGN KEY(spot_id) REFERENCES spots(id) ON DELETE CASCADE)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 현재 버전에서는 업그레이드할 스키마가 없음
    }

    public long addSpot(Spot spot) {
        ContentValues values = new ContentValues();
        values.put("author", spot.authorName);
        values.put("place", spot.placeName);
        values.put("latitude", spot.latitude);
        values.put("longitude", spot.longitude);
        values.put("created_at", spot.createdAt);
        values.put("media_path", spot.mediaPath);
        values.put("media_type", spot.mediaType);
        values.put("comment", spot.comment);
        values.put("mood", spot.mood);
        values.put("tags", spot.tags);
        return getWritableDatabase().insert("spots", null, values);
    }

    public List<Spot> getActiveSpots() {
        deleteExpiredSpots();
        List<Spot> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("spots", null, null, null, null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                result.add(new Spot(c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("author")),
                        c.getString(c.getColumnIndexOrThrow("place")),
                        c.getDouble(c.getColumnIndexOrThrow("latitude")),
                        c.getDouble(c.getColumnIndexOrThrow("longitude")),
                        c.getLong(c.getColumnIndexOrThrow("created_at")),
                        c.getString(c.getColumnIndexOrThrow("media_path")),
                        c.getString(c.getColumnIndexOrThrow("media_type")),
                        c.getString(c.getColumnIndexOrThrow("comment")),
                        c.getString(c.getColumnIndexOrThrow("mood")),
                        c.getString(c.getColumnIndexOrThrow("tags"))));
            }
        }
        return result;
    }

    public Spot getSpot(long id) {
        try (Cursor c = getReadableDatabase().query("spots", null, "id=?", new String[]{String.valueOf(id)}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            return new Spot(c.getLong(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("author")),
                    c.getString(c.getColumnIndexOrThrow("place")),
                    c.getDouble(c.getColumnIndexOrThrow("latitude")),
                    c.getDouble(c.getColumnIndexOrThrow("longitude")),
                    c.getLong(c.getColumnIndexOrThrow("created_at")),
                    c.getString(c.getColumnIndexOrThrow("media_path")),
                    c.getString(c.getColumnIndexOrThrow("media_type")),
                    c.getString(c.getColumnIndexOrThrow("comment")),
                    c.getString(c.getColumnIndexOrThrow("mood")),
                    c.getString(c.getColumnIndexOrThrow("tags")));
        }
    }

    public boolean toggleReaction(long spotId, String type) {
        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.query("reactions", new String[]{"id"}, "spot_id=? AND reaction_type=?",
                new String[]{String.valueOf(spotId), type}, null, null, null)) {
            if (c.moveToFirst()) {
                db.delete("reactions", "spot_id=? AND reaction_type=?", new String[]{String.valueOf(spotId), type});
                return false;
            }
        }
        ContentValues values = new ContentValues();
        values.put("spot_id", spotId);
        values.put("reaction_type", type);
        db.insert("reactions", null, values);
        return true;
    }

    public boolean hasReaction(long spotId, String type) {
        try (Cursor c = getReadableDatabase().query("reactions", new String[]{"id"}, "spot_id=? AND reaction_type=?",
                new String[]{String.valueOf(spotId), type}, null, null, null)) {
            return c.moveToFirst();
        }
    }

    private void deleteExpiredSpots() {
        long cutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L;
        List<String> oldMedia = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("spots", new String[]{"media_path"}, "created_at<=?", new String[]{String.valueOf(cutoff)}, null, null, null)) {
            while (c.moveToNext()) oldMedia.add(c.getString(0));
        }
        getWritableDatabase().delete("spots", "created_at<=?", new String[]{String.valueOf(cutoff)});
        for (String path : oldMedia) {
            if (path != null) {
                File file = new File(path);
                if (file.exists()) file.delete();
            }
        }
    }
}
