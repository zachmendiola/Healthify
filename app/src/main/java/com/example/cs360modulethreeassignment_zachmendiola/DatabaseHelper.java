package com.example.cs360modulethreeassignment_zachmendiola;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;

public class DatabaseHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "users.db";
    public static final int DB_VERSION = 2;
    public static final String USER_TABLE = "users";
    public static final String COL_USER_ID = "id";
    public static final String COL_USERNAME = "email";
    public static final String COL_PASSWORD = "password";
    public static final String EVENT_TABLE = "event_table";
    public static final String COL_ID = "ID";
    public static final String COL_EVENT_USER_ID = "user_id";
    public static final String COL_EVENT_NAME = "weight";
    public static final String COL_EVENT_DATE = "event_date";

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true); // FK constraints
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // User table creation + upgrade
        db.execSQL("CREATE TABLE " + USER_TABLE + " (" +
                COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_USERNAME + " TEXT NOT NULL UNIQUE COLLATE NOCASE CHECK (length(" + COL_USERNAME + ") > 0), " +
                COL_PASSWORD + " TEXT NOT NULL CHECK (length(" + COL_PASSWORD + ") >= 8))");

        // Event table creation + upgrade
        db.execSQL("CREATE TABLE " + EVENT_TABLE + " (" +
                COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_EVENT_USER_ID + " INTEGER NOT NULL REFERENCES " + USER_TABLE + "(" + COL_USER_ID + ") ON DELETE CASCADE, " +
                COL_EVENT_NAME + " REAL NOT NULL CHECK (" + COL_EVENT_NAME + " > 0 AND " + COL_EVENT_NAME + " <= 1000), " +
                COL_EVENT_DATE + " TEXT NOT NULL CHECK (date(" + COL_EVENT_DATE + ") IS NOT NULL AND date(" + COL_EVENT_DATE + ") = " + COL_EVENT_DATE + "))");

        db.execSQL("CREATE INDEX idx_event_user ON " + EVENT_TABLE + "(" + COL_EVENT_USER_ID + ")");
        db.execSQL("CREATE INDEX idx_event_user_date ON " + EVENT_TABLE + "(" + COL_EVENT_USER_ID + ", " + COL_EVENT_DATE + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + EVENT_TABLE);
        db.execSQL("DROP TABLE IF EXISTS " + USER_TABLE);
        onCreate(db);
    }

    public boolean registerUser(String email, String password) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USERNAME, email);
        values.put(COL_PASSWORD, password);
        long result = db.insert(USER_TABLE, null, values);
        return result != -1;
    }

    // Check if user exists with email and password
    public boolean checkUser(String email, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT 1 FROM " + USER_TABLE +
                " WHERE " + COL_USERNAME + " = ? AND " + COL_PASSWORD + " = ?", new String[]{email, password})) {
            return cursor.getCount() > 0;
        }
    }


    public boolean userExists(String email) {
        return getUserId(email) != -1;
    }

    // Get user id by email
    public long getUserId(String email) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT " + COL_USER_ID + " FROM " + USER_TABLE +
                " WHERE " + COL_USERNAME + " = ?", new String[]{email})) {
            return cursor.moveToFirst() ? cursor.getLong(0) : -1;
        }
    }

    // Insert weight entry for a user
    public boolean insertEvent(long userId, double weight, String date) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_EVENT_USER_ID, userId);
        cv.put(COL_EVENT_NAME, weight);
        cv.put(COL_EVENT_DATE, date);
        long result = db.insert(EVENT_TABLE, null, cv);
        return result != -1;
    }

    // Get all entries for a user, ordering by date
    public Cursor getAllEvents(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT " + COL_ID + ", " + COL_EVENT_NAME + ", strftime('%m/%d/%Y', " + COL_EVENT_DATE + ")" +
                " FROM " + EVENT_TABLE +
                " WHERE " + COL_EVENT_USER_ID + " = ?" +
                " ORDER BY " + COL_EVENT_DATE + ", " + COL_ID, new String[]{String.valueOf(userId)});
    }

    // Get all entries for a user between two dates, ordering by date
    public Cursor getEventsBetween(long userId, String from, String to) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT " + COL_ID + ", " + COL_EVENT_NAME + ", strftime('%m/%d/%Y', " + COL_EVENT_DATE + ")" +
                " FROM " + EVENT_TABLE +
                " WHERE " + COL_EVENT_USER_ID + " = ? AND " + COL_EVENT_DATE + " BETWEEN ? AND ?" +
                " ORDER BY " + COL_EVENT_DATE + ", " + COL_ID, new String[]{String.valueOf(userId), from, to});
    }

    // Get stats for a user between two dates
    public double[] getStatsBetween(long userId, String from, String to) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT COUNT(*), AVG(" + COL_EVENT_NAME + "), MIN(" + COL_EVENT_NAME + "), MAX(" + COL_EVENT_NAME + ")" +
                " FROM " + EVENT_TABLE +
                " WHERE " + COL_EVENT_USER_ID + " = ? AND " + COL_EVENT_DATE + " BETWEEN ? AND ?",
                new String[]{String.valueOf(userId), from, to})) {
            cursor.moveToFirst();
            return new double[]{cursor.getLong(0), cursor.getDouble(1), cursor.getDouble(2), cursor.getDouble(3)};
        }
    }

    // Delete a weight entry for a user
    public boolean deleteEvent(long userId, int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(EVENT_TABLE, COL_ID + "=? AND " + COL_EVENT_USER_ID + "=?",
                new String[]{String.valueOf(id), String.valueOf(userId)});
        return rows > 0;
    }

    // Update a weight entry for a user
    public boolean updateEvent(long userId, int id, double weight, String date) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_EVENT_NAME, weight);
        cv.put(COL_EVENT_DATE, date);
        int result = db.update(EVENT_TABLE, cv, COL_ID + "=? AND " + COL_EVENT_USER_ID + "=?",
                new String[]{String.valueOf(id), String.valueOf(userId)});
        return result > 0;
    }
}
