package com.example.petcare.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.petcare.model.ChatMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO lưu bền vững lịch sử trò chuyện Trợ lý AI riêng theo từng user_id trong SQLite.
 * Không bị mất tin nhắn khi thoát màn hình, mở Camera, xoay màn hình hay tắt app.
 */
public class ChatMessageDAO {

    private final PetDatabaseHelper dbHelper;

    public ChatMessageDAO(Context context) {
        this.dbHelper = new PetDatabaseHelper(context.getApplicationContext());
    }

    public List<ChatMessage> getMessagesForUser(int userId) {
        List<ChatMessage> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_CHAT
                            + " WHERE " + PetDatabaseHelper.COL_CHAT_USER_ID + "=?"
                            + " ORDER BY " + PetDatabaseHelper.COL_CHAT_ID + " ASC",
                    new String[]{String.valueOf(userId)}
            );
            while (cursor.moveToNext()) {
                int type = cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_CHAT_TYPE));
                String text = cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_CHAT_TEXT));
                String time = cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_CHAT_TIME));
                boolean isError = cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_CHAT_IS_ERROR)) == 1;
                String img = cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_CHAT_IMAGE));
                ChatMessage msg = new ChatMessage(type, text, time, isError, (img == null || img.isEmpty()) ? null : img);
                msg.animated = true;
                list.add(msg);
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return list;
    }

    public long insertMessage(int userId, ChatMessage msg) {
        if (msg.type == ChatMessage.TYPE_TYPING || msg.isWelcome) {
            return -1;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_CHAT_USER_ID, userId);
        values.put(PetDatabaseHelper.COL_CHAT_TYPE, msg.type);
        values.put(PetDatabaseHelper.COL_CHAT_TEXT, msg.text);
        values.put(PetDatabaseHelper.COL_CHAT_TIME, msg.time);
        values.put(PetDatabaseHelper.COL_CHAT_IS_ERROR, msg.isError ? 1 : 0);
        values.put(PetDatabaseHelper.COL_CHAT_IMAGE, msg.imagePath == null ? "" : msg.imagePath);
        return db.insert(PetDatabaseHelper.TABLE_CHAT, null, values);
    }

    public void deleteLastErrorForUser(int userId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.execSQL(
                "DELETE FROM " + PetDatabaseHelper.TABLE_CHAT
                        + " WHERE " + PetDatabaseHelper.COL_CHAT_ID + " IN ("
                        + "SELECT " + PetDatabaseHelper.COL_CHAT_ID + " FROM " + PetDatabaseHelper.TABLE_CHAT
                        + " WHERE " + PetDatabaseHelper.COL_CHAT_USER_ID + "=? AND " + PetDatabaseHelper.COL_CHAT_IS_ERROR + "=1"
                        + " ORDER BY " + PetDatabaseHelper.COL_CHAT_ID + " DESC LIMIT 1)",
                new Object[]{userId}
        );
    }

    public void clearMessagesForUser(int userId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(
                PetDatabaseHelper.TABLE_CHAT,
                PetDatabaseHelper.COL_CHAT_USER_ID + "=?",
                new String[]{String.valueOf(userId)}
        );
    }
}
