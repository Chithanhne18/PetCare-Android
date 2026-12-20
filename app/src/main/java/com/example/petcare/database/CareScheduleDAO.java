package com.example.petcare.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.petcare.model.CareSchedule;
import com.example.petcare.util.DateStatusHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * DAO quản lý bảng care_schedules (Lịch chăm sóc định kỳ và Sổ tiêm chủng).
 */
public class CareScheduleDAO {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_TODAY = 1;
    public static final int FILTER_OVERDUE = 2;
    public static final int FILTER_DONE = 3;

    private final PetDatabaseHelper dbHelper;

    public CareScheduleDAO(Context context) {
        this.dbHelper = new PetDatabaseHelper(context.getApplicationContext());
    }

    public List<CareSchedule> getSchedules(int userId, int filterMode) {
        List<CareSchedule> all = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT s.* FROM " + PetDatabaseHelper.TABLE_SCHEDULES + " s"
                            + " INNER JOIN " + PetDatabaseHelper.TABLE_PETS + " p"
                            + " ON s." + PetDatabaseHelper.COL_SCH_PET_ID + " = p." + PetDatabaseHelper.COL_PET_ID
                            + " WHERE p." + PetDatabaseHelper.COL_PET_USER_ID + "=?"
                            + " ORDER BY s." + PetDatabaseHelper.COL_SCH_ID + " DESC",
                    new String[]{String.valueOf(userId)}
            );
            while (cursor.moveToNext()) {
                CareSchedule item = readSchedule(cursor);
                int status = DateStatusHelper.getStatusCode(item.getDueDate(), item.isDone());
                if (filterMode == FILTER_ALL
                        || (filterMode == FILTER_TODAY && status == DateStatusHelper.STATUS_TODAY)
                        || (filterMode == FILTER_OVERDUE && status == DateStatusHelper.STATUS_OVERDUE)
                        || (filterMode == FILTER_DONE && status == DateStatusHelper.STATUS_DONE)) {
                    all.add(item);
                }
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }

        // Sắp xếp ưu tiên: Quá hạn -> Hôm nay -> Sắp tới -> Đã xong
        Collections.sort(all, Comparator
                .comparingInt((CareSchedule s) -> DateStatusHelper.getSortPriority(s.getDueDate(), s.isDone()))
                .thenComparing(s -> s.isImportant() ? 0 : 1)
                .thenComparingLong(s -> DateStatusHelper.parseDateMillis(s.getDueDate())));
        return all;
    }

    public long insertSchedule(CareSchedule schedule) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(PetDatabaseHelper.TABLE_SCHEDULES, null, toContentValues(schedule));
    }

    public int updateSchedule(CareSchedule schedule) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.update(
                PetDatabaseHelper.TABLE_SCHEDULES,
                toContentValues(schedule),
                PetDatabaseHelper.COL_SCH_ID + "=?",
                new String[]{String.valueOf(schedule.getId())}
        );
    }

    public int updateDoneStatus(int id, boolean done) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_SCH_DONE, done ? 1 : 0);
        return db.update(
                PetDatabaseHelper.TABLE_SCHEDULES,
                values,
                PetDatabaseHelper.COL_SCH_ID + "=?",
                new String[]{String.valueOf(id)}
        );
    }

    public int deleteSchedule(int id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.delete(
                PetDatabaseHelper.TABLE_SCHEDULES,
                PetDatabaseHelper.COL_SCH_ID + "=?",
                new String[]{String.valueOf(id)}
        );
    }

    public int countPendingSchedules(int userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT COUNT(*) FROM " + PetDatabaseHelper.TABLE_SCHEDULES + " s"
                            + " INNER JOIN " + PetDatabaseHelper.TABLE_PETS + " p"
                            + " ON s." + PetDatabaseHelper.COL_SCH_PET_ID + " = p." + PetDatabaseHelper.COL_PET_ID
                            + " WHERE p." + PetDatabaseHelper.COL_PET_USER_ID + "=? AND s." + PetDatabaseHelper.COL_SCH_DONE + "=0",
                    new String[]{String.valueOf(userId)}
            );
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public int countDoneSchedules(int userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT COUNT(*) FROM " + PetDatabaseHelper.TABLE_SCHEDULES + " s"
                            + " INNER JOIN " + PetDatabaseHelper.TABLE_PETS + " p"
                            + " ON s." + PetDatabaseHelper.COL_SCH_PET_ID + " = p." + PetDatabaseHelper.COL_PET_ID
                            + " WHERE p." + PetDatabaseHelper.COL_PET_USER_ID + "=? AND s." + PetDatabaseHelper.COL_SCH_DONE + "=1",
                    new String[]{String.valueOf(userId)}
            );
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private CareSchedule readSchedule(Cursor cursor) {
        return new CareSchedule(
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_ID)),
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_PET_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_PET_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_CATEGORY)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_TITLE)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_DATE)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_TIME)),
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_IMPORTANT)),
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_DONE)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_SCH_NOTE))
        );
    }

    private ContentValues toContentValues(CareSchedule schedule) {
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_SCH_PET_ID, schedule.getPetId());
        values.put(PetDatabaseHelper.COL_SCH_PET_NAME, schedule.getPetName());
        values.put(PetDatabaseHelper.COL_SCH_CATEGORY, schedule.getCategory());
        values.put(PetDatabaseHelper.COL_SCH_TITLE, schedule.getTitle());
        values.put(PetDatabaseHelper.COL_SCH_DATE, schedule.getDueDate());
        values.put(PetDatabaseHelper.COL_SCH_TIME, schedule.getDueTime());
        values.put(PetDatabaseHelper.COL_SCH_IMPORTANT, schedule.getIsImportant());
        values.put(PetDatabaseHelper.COL_SCH_DONE, schedule.getIsDone());
        values.put(PetDatabaseHelper.COL_SCH_NOTE, schedule.getNote());
        return values;
    }
}
