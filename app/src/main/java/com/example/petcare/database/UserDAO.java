package com.example.petcare.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.petcare.model.User;
import com.example.petcare.util.PasswordUtils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * DAO quản lý bảng users: đăng ký, kiểm tra trùng tên và xác thực đăng nhập bằng SHA-256.
 */
public class UserDAO {

    private final PetDatabaseHelper dbHelper;

    public UserDAO(Context context) {
        this.dbHelper = new PetDatabaseHelper(context.getApplicationContext());
    }

    public boolean isUsernameExists(String username) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT 1 FROM " + PetDatabaseHelper.TABLE_USERS
                            + " WHERE LOWER(" + PetDatabaseHelper.COL_USER_USERNAME + ")=LOWER(?) LIMIT 1",
                    new String[]{username.trim()}
            );
            return cursor.moveToFirst();
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public long registerUser(String username, String plainPassword, String fullName) {
        String cleanUser = username.trim().toLowerCase(Locale.ROOT);
        if (isUsernameExists(cleanUser)) {
            return -2L; // Trùng tên đăng nhập
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_USER_USERNAME, cleanUser);
        values.put(PetDatabaseHelper.COL_USER_PASSWORD_HASH, PasswordUtils.hashPassword(plainPassword));
        values.put(PetDatabaseHelper.COL_USER_FULL_NAME, fullName.trim());
        values.put(PetDatabaseHelper.COL_USER_CREATED_AT,
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date()));
        return db.insert(PetDatabaseHelper.TABLE_USERS, null, values);
    }

    public User authenticate(String username, String plainPassword) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_USERS
                            + " WHERE LOWER(" + PetDatabaseHelper.COL_USER_USERNAME + ")=LOWER(?) LIMIT 1",
                    new String[]{username.trim()}
            );
            if (cursor.moveToFirst()) {
                String storedHash = cursor.getString(
                        cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_PASSWORD_HASH));
                if (PasswordUtils.verifyPassword(plainPassword, storedHash)) {
                    return readUser(cursor);
                }
            }
            return null;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public User getUserById(int userId) {
        if (userId <= 0) return null;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_USERS
                            + " WHERE " + PetDatabaseHelper.COL_USER_ID + "=? LIMIT 1",
                    new String[]{String.valueOf(userId)}
            );
            if (cursor.moveToFirst()) {
                return readUser(cursor);
            }
            return null;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private User readUser(Cursor cursor) {
        return new User(
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_USERNAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_FULL_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_CREATED_AT))
        );
    }
}
