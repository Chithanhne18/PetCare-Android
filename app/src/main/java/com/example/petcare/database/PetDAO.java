package com.example.petcare.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.petcare.model.Pet;
import com.example.petcare.model.PetGuide;
import com.example.petcare.util.DateStatusHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO thao tác với bảng pets và pet_guides qua ContentValues và Cursor.
 */
public class PetDAO {
    private final PetDatabaseHelper dbHelper;

    public PetDAO(Context context) {
        this.dbHelper = new PetDatabaseHelper(context.getApplicationContext());
    }

    public List<Pet> getAllPets(int userId) {
        List<Pet> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_PETS
                            + " WHERE " + PetDatabaseHelper.COL_PET_USER_ID + "=?"
                            + " ORDER BY " + PetDatabaseHelper.COL_PET_CARED + " ASC, "
                            + PetDatabaseHelper.COL_PET_ID + " DESC",
                    new String[]{String.valueOf(userId)}
            );
            while (cursor.moveToNext()) {
                list.add(readPet(cursor));
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return list;
    }

    public List<Pet> searchPets(int userId, String keyword) {
        List<Pet> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            String likeArg = "%" + keyword.trim() + "%";
            cursor = db.rawQuery(
                    "SELECT * FROM " + PetDatabaseHelper.TABLE_PETS
                            + " WHERE " + PetDatabaseHelper.COL_PET_USER_ID + "=? AND ("
                            + PetDatabaseHelper.COL_PET_NAME + " LIKE ? OR "
                            + PetDatabaseHelper.COL_PET_BREED + " LIKE ?)"
                            + " ORDER BY " + PetDatabaseHelper.COL_PET_CARED + " ASC, "
                            + PetDatabaseHelper.COL_PET_ID + " DESC",
                    new String[]{String.valueOf(userId), likeArg, likeArg}
            );
            while (cursor.moveToNext()) {
                list.add(readPet(cursor));
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return list;
    }

    public long insertPet(Pet pet) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(PetDatabaseHelper.TABLE_PETS, null, toContentValues(pet));
    }

    public int updatePet(Pet pet) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            int rows = db.update(
                    PetDatabaseHelper.TABLE_PETS,
                    toContentValues(pet),
                    PetDatabaseHelper.COL_PET_ID + "=?",
                    new String[]{String.valueOf(pet.getId())}
            );
            // Đồng bộ tên thú cưng hiển thị trong bảng lịch chăm sóc
            ContentValues schValues = new ContentValues();
            schValues.put(PetDatabaseHelper.COL_SCH_PET_NAME, pet.getName());
            db.update(
                    PetDatabaseHelper.TABLE_SCHEDULES,
                    schValues,
                    PetDatabaseHelper.COL_SCH_PET_ID + "=?",
                    new String[]{String.valueOf(pet.getId())}
            );
            db.setTransactionSuccessful();
            return rows;
        } finally {
            db.endTransaction();
        }
    }

    public int updateCareStatus(int petId, boolean caredToday) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_PET_CARED, caredToday ? 1 : 0);
        values.put(PetDatabaseHelper.COL_PET_LAST_CARED_DATE, caredToday ? DateStatusHelper.todayFormatted() : "");
        return db.update(
                PetDatabaseHelper.TABLE_PETS,
                values,
                PetDatabaseHelper.COL_PET_ID + "=?",
                new String[]{String.valueOf(petId)}
        );
    }

    public int deletePet(int petId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.delete(
                PetDatabaseHelper.TABLE_PETS,
                PetDatabaseHelper.COL_PET_ID + "=?",
                new String[]{String.valueOf(petId)}
        );
    }

    public int countPets(int userId) {
        return countQuery(
                "SELECT COUNT(*) FROM " + PetDatabaseHelper.TABLE_PETS
                        + " WHERE " + PetDatabaseHelper.COL_PET_USER_ID + "=?",
                new String[]{String.valueOf(userId)}
        );
    }

    public int countUncaredPets(int userId) {
        String today = DateStatusHelper.todayFormatted();
        return countQuery(
                "SELECT COUNT(*) FROM " + PetDatabaseHelper.TABLE_PETS
                        + " WHERE " + PetDatabaseHelper.COL_PET_USER_ID + "=? AND NOT ("
                        + PetDatabaseHelper.COL_PET_CARED + "=1 AND "
                        + PetDatabaseHelper.COL_PET_LAST_CARED_DATE + "=?)",
                new String[]{String.valueOf(userId), today}
        );
    }

    public int countCaredPets(int userId) {
        String today = DateStatusHelper.todayFormatted();
        return countQuery(
                "SELECT COUNT(*) FROM " + PetDatabaseHelper.TABLE_PETS
                        + " WHERE " + PetDatabaseHelper.COL_PET_USER_ID + "=? AND "
                        + PetDatabaseHelper.COL_PET_CARED + "=1 AND "
                        + PetDatabaseHelper.COL_PET_LAST_CARED_DATE + "=?",
                new String[]{String.valueOf(userId), today}
        );
    }

    public List<PetGuide> getAllGuides() {
        List<PetGuide> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery("SELECT * FROM " + PetDatabaseHelper.TABLE_GUIDES + " ORDER BY id ASC", null);
            while (cursor.moveToNext()) {
                list.add(new PetGuide(
                        cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_BREED)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_SPECIES)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_IMAGE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_DIET)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_GROOMING)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_ISSUES)),
                        cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_GUIDE_URL))
                ));
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return list;
    }

    private int countQuery(String sql, String[] args) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor = db.rawQuery(sql, args);
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private Pet readPet(Cursor cursor) {
        int bdIdx = cursor.getColumnIndex(PetDatabaseHelper.COL_PET_BIRTH_DATE);
        String birthDate = (bdIdx >= 0 && !cursor.isNull(bdIdx)) ? cursor.getString(bdIdx) : "";
        int lcdIdx = cursor.getColumnIndex(PetDatabaseHelper.COL_PET_LAST_CARED_DATE);
        String lastCaredDate = (lcdIdx >= 0 && !cursor.isNull(lcdIdx)) ? cursor.getString(lcdIdx) : "";
        int rawCared = cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_CARED));
        // Tự động đặt lại trạng thái chưa chăm khi bước sang ngày mới (không cần cron)
        String today = DateStatusHelper.todayFormatted();
        int effectiveCared = (rawCared == 1 && today.equals(lastCaredDate)) ? 1 : 0;
        return new Pet(
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_ID)),
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_USER_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_SPECIES)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_BREED)),
                cursor.getInt(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_AGE)),
                birthDate,
                cursor.getDouble(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_WEIGHT)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_IMAGE)),
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_TASK)),
                effectiveCared,
                effectiveCared == 1 ? lastCaredDate : "",
                cursor.getString(cursor.getColumnIndexOrThrow(PetDatabaseHelper.COL_PET_NOTE))
        );
    }

    private ContentValues toContentValues(Pet pet) {
        ContentValues values = new ContentValues();
        values.put(PetDatabaseHelper.COL_PET_USER_ID, pet.getUserId());
        values.put(PetDatabaseHelper.COL_PET_NAME, pet.getName());
        values.put(PetDatabaseHelper.COL_PET_SPECIES, pet.getSpecies());
        values.put(PetDatabaseHelper.COL_PET_BREED, pet.getBreed());
        values.put(PetDatabaseHelper.COL_PET_AGE, pet.getAgeMonths());
        values.put(PetDatabaseHelper.COL_PET_BIRTH_DATE, pet.getBirthDate());
        values.put(PetDatabaseHelper.COL_PET_WEIGHT, pet.getWeightKg());
        values.put(PetDatabaseHelper.COL_PET_IMAGE, pet.getImagePath());
        values.put(PetDatabaseHelper.COL_PET_TASK, pet.getNextCareTask());
        values.put(PetDatabaseHelper.COL_PET_CARED, pet.getIsCaredToday());
        values.put(PetDatabaseHelper.COL_PET_LAST_CARED_DATE,
                pet.isCaredToday() ? DateStatusHelper.todayFormatted() : "");
        values.put(PetDatabaseHelper.COL_PET_NOTE, pet.getNote());
        return values;
    }
}
