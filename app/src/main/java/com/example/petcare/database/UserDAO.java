package com.example.petcare.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.petcare.model.User;
import com.example.petcare.util.PasswordUtils;

import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * DAO quản lý bảng users: đăng ký, cập nhật email/số điện thoại và xác thực SHA-256.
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

    public long registerUser(String username, String plainPassword, String fullName, String email, String phone) {
        String cleanUser = username.trim().toLowerCase(Locale.ROOT);
        if (isUsernameExists(cleanUser)) {
            return -2L; // Trùng tên đăng nhập
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_USER_USERNAME, cleanUser);
        values.put(PetDatabaseHelper.COL_USER_PASSWORD_HASH, PasswordUtils.hashPassword(plainPassword));
        values.put(PetDatabaseHelper.COL_USER_FULL_NAME, fullName.trim());
        values.put(PetDatabaseHelper.COL_USER_EMAIL, email == null ? "" : email.trim());
        values.put(PetDatabaseHelper.COL_USER_PHONE, phone == null ? "" : phone.trim());
        values.put(PetDatabaseHelper.COL_USER_CREATED_AT,
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date()));
        return db.insert(PetDatabaseHelper.TABLE_USERS, null, values);
    }

    public int updateProfile(int userId, String fullName, String email, String phone) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_USER_FULL_NAME, fullName.trim());
        values.put(PetDatabaseHelper.COL_USER_EMAIL, email == null ? "" : email.trim());
        values.put(PetDatabaseHelper.COL_USER_PHONE, phone == null ? "" : phone.trim());
        return db.update(
                PetDatabaseHelper.TABLE_USERS,
                values,
                PetDatabaseHelper.COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)}
        );
    }

    public int updateAvatar(int userId, String avatarPath) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_USER_AVATAR, avatarPath == null ? "" : avatarPath.trim());
        return db.update(
                PetDatabaseHelper.TABLE_USERS,
                values,
                PetDatabaseHelper.COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)}
        );
    }

    public User verifyRecoveryEmail(String username, String email) {
        if (username == null || email == null) return null;
        String cleanUser = username.trim();
        String cleanEmail = email.trim();
        if (cleanUser.isEmpty() || cleanEmail.isEmpty()) return null;

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_USERS
                            + " WHERE LOWER(" + PetDatabaseHelper.COL_USER_USERNAME + ")=LOWER(?)"
                            + " AND TRIM(IFNULL(" + PetDatabaseHelper.COL_USER_EMAIL + ",'')) != ''"
                            + " AND LOWER(TRIM(" + PetDatabaseHelper.COL_USER_EMAIL + "))=LOWER(?)"
                            + " LIMIT 1",
                    new String[]{cleanUser, cleanEmail}
            );
            return cursor.moveToFirst() ? readUser(cursor) : null;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public User verifyRecoveryInfo(String username, String emailOrPhone) {
        if (username == null || emailOrPhone == null) return null;
        String cleanUser = username.trim();
        String cleanContact = emailOrPhone.trim();
        if (cleanUser.isEmpty() || cleanContact.isEmpty()) return null;

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_USERS
                            + " WHERE LOWER(" + PetDatabaseHelper.COL_USER_USERNAME + ")=LOWER(?)"
                            + " AND ((TRIM(IFNULL(" + PetDatabaseHelper.COL_USER_EMAIL + ",'')) != ''"
                            + " AND LOWER(TRIM(" + PetDatabaseHelper.COL_USER_EMAIL + "))=LOWER(?))"
                            + " OR (TRIM(IFNULL(" + PetDatabaseHelper.COL_USER_PHONE + ",'')) != ''"
                            + " AND TRIM(" + PetDatabaseHelper.COL_USER_PHONE + ")=?))"
                            + " LIMIT 1",
                    new String[]{cleanUser, cleanContact, cleanContact}
            );
            return cursor.moveToFirst() ? readUser(cursor) : null;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public int updatePassword(int userId, String newPlainPassword) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_USER_PASSWORD_HASH, PasswordUtils.hashPassword(newPlainPassword));
        return db.update(
                PetDatabaseHelper.TABLE_USERS,
                values,
                PetDatabaseHelper.COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)}
        );
    }

    public String resetToTemporaryPassword(int userId) {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        String tempPassword = sb.toString();
        updatePassword(userId, tempPassword);
        return tempPassword;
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
        int emailIdx = cursor.getColumnIndex(PetDatabaseHelper.COL_USER_EMAIL);
        int phoneIdx = cursor.getColumnIndex(PetDatabaseHelper.COL_USER_PHONE);
        int avatarIdx = cursor.getColumnIndex(PetDatabaseHelper.COL_USER_AVATAR);
        String email = (emailIdx >= 0 && !cursor.isNull(emailIdx)) ? cursor.getString(emailIdx) : "";
        String phone = (phoneIdx >= 0 && !cursor.isNull(phoneIdx)) ? cursor.getString(phoneIdx) : "";
        String avatar = (avatarIdx >= 0 && !cursor.isNull(avatarIdx)) ? cursor.getString(avatarIdx) : "";
        return new User(
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_USERNAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_FULL_NAME)),
                email,
                phone,
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_USER_CREATED_AT)),
                avatar
        );
    }
}
