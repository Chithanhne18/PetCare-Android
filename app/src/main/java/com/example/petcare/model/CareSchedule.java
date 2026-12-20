package com.example.petcare.model;

import java.io.Serializable;

/**
 * Thực thể lịch chăm sóc định kỳ và sổ tiêm chủng lưu trong bảng care_schedules (SQLite).
 */
public class CareSchedule implements Serializable {
    private int id;
    private int petId;
    private String petName;
    private String category;    // Cho ăn, Tắm rửa, Vệ sinh tai, Cắt móng, Tẩy giun, Tiêm phòng, Cân nặng
    private String title;
    private String dueDate;     // dd/MM/yyyy
    private String dueTime;     // HH:mm
    private int isImportant;    // 1 = Quan trọng (ToggleButton), 0 = Bình thường
    private int isDone;         // 1 = Đã hoàn thành, 0 = Chưa xong
    private int repeatDays;     // 0 = Không lặp, 1 = Hàng ngày, 7 = Hàng tuần, 30 = Hàng tháng
    private String note;

    public CareSchedule() {
    }

    public CareSchedule(int id, int petId, String petName, String category, String title,
                        String dueDate, String dueTime, int isImportant, int isDone, String note) {
        this(id, petId, petName, category, title, dueDate, dueTime, isImportant, isDone, 0, note);
    }

    public CareSchedule(int id, int petId, String petName, String category, String title,
                        String dueDate, String dueTime, int isImportant, int isDone, int repeatDays, String note) {
        this.id = id;
        this.petId = petId;
        this.petName = petName;
        this.category = category;
        this.title = title;
        this.dueDate = dueDate;
        this.dueTime = dueTime;
        this.isImportant = isImportant;
        this.isDone = isDone;
        this.repeatDays = Math.max(0, repeatDays);
        this.note = note;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getPetId() { return petId; }
    public void setPetId(int petId) { this.petId = petId; }

    public String getPetName() { return petName; }
    public void setPetName(String petName) { this.petName = petName; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDueDate() { return dueDate; }
    public void setDueDate(String dueDate) { this.dueDate = dueDate; }

    public String getDueTime() { return dueTime; }
    public void setDueTime(String dueTime) { this.dueTime = dueTime; }

    public int getIsImportant() { return isImportant; }
    public void setIsImportant(int isImportant) { this.isImportant = isImportant; }

    public boolean isImportant() { return isImportant == 1; }

    public int getIsDone() { return isDone; }
    public void setIsDone(int isDone) { this.isDone = isDone; }

    public boolean isDone() { return isDone == 1; }

    public int getRepeatDays() { return repeatDays; }
    public void setRepeatDays(int repeatDays) { this.repeatDays = Math.max(0, repeatDays); }

    public String getRepeatLabel() {
        if (repeatDays == 1) return "Hàng ngày";
        if (repeatDays == 7) return "Hàng tuần";
        if (repeatDays == 30) return "Hàng tháng";
        return "";
    }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
