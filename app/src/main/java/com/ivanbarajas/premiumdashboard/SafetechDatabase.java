package com.ivanbarajas.premiumdashboard;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

class SafetechDatabase extends SQLiteOpenHelper {
    SafetechDatabase(Context context) {
        super(context, "safetech_local.db", null, 3);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createUsers(db);
        createAttendance(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createAttendance(db);
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE users ADD COLUMN face_embedding TEXT");
        }
    }

    private void createUsers(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "name TEXT NOT NULL,"
                + "document TEXT NOT NULL,"
                + "phone TEXT,"
                + "email TEXT,"
                + "role TEXT,"
                + "photo_uri TEXT,"
                + "face_embedding TEXT,"
                + "fingerprint_status TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL DEFAULT (strftime('%s','now'))"
                + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_users_document ON users(document)");
    }

    private void createAttendance(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS attendance ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "type TEXT NOT NULL,"
                + "verified_by TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),"
                + "FOREIGN KEY(user_id) REFERENCES users(id)"
                + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_attendance_user_created ON attendance(user_id, created_at)");
    }
}
