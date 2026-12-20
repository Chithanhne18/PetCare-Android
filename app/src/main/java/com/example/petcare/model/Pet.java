package com.example.petcare.model;

import java.io.Serializable;

/**
 * Thực thể thú cưng lưu trong bảng pets (SQLite).
 * Cài đặt Serializable để truyền đối tượng qua Explicit Intent.
 */
public class Pet implements Serializable {
    private int id;
    private int userId;
    private String name;
    private String species;
    private String breed;
    private int ageMonths;
    private double weightKg;
    private String imagePath;     // Tên drawable mặc định (pet_poodle) hoặc đường dẫn ảnh trong Internal Storage
    private String nextCareTask;
    private int isCaredToday;     // 1 = Đã chăm sóc hôm nay, 0 = Chưa
    private String note;

    public Pet() {
    }

    public Pet(int id, String name, String species, String breed, int ageMonths,
               double weightKg, String imagePath, String nextCareTask, int isCaredToday, String note) {
        this(id, 1, name, species, breed, ageMonths, weightKg, imagePath, nextCareTask, isCaredToday, note);
    }

    public Pet(int id, int userId, String name, String species, String breed, int ageMonths,
               double weightKg, String imagePath, String nextCareTask, int isCaredToday, String note) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.species = species;
        this.breed = breed;
        this.ageMonths = ageMonths;
        this.weightKg = weightKg;
        this.imagePath = imagePath;
        this.nextCareTask = nextCareTask;
        this.isCaredToday = isCaredToday;
        this.note = note;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSpecies() { return species; }
    public void setSpecies(String species) { this.species = species; }

    public String getBreed() { return breed; }
    public void setBreed(String breed) { this.breed = breed; }

    public int getAgeMonths() { return ageMonths; }
    public void setAgeMonths(int ageMonths) { this.ageMonths = ageMonths; }

    public double getWeightKg() { return weightKg; }
    public void setWeightKg(double weightKg) { this.weightKg = weightKg; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public String getNextCareTask() { return nextCareTask; }
    public void setNextCareTask(String nextCareTask) { this.nextCareTask = nextCareTask; }

    public int getIsCaredToday() { return isCaredToday; }
    public void setIsCaredToday(int isCaredToday) { this.isCaredToday = isCaredToday; }

    public boolean isCaredToday() { return isCaredToday == 1; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
