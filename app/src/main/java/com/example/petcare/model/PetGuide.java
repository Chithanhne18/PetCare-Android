package com.example.petcare.model;

import java.io.Serializable;

/**
 * Thực thể cẩm nang 8 giống chó mèo cảnh phổ biến lưu trong bảng pet_guides (SQLite).
 */
public class PetGuide implements Serializable {
    private int id;
    private String breedName;
    private String species;
    private String imageRes;
    private String dietGuide;
    private String groomingGuide;
    private String commonIssues;
    private String guideUrl;

    public PetGuide(int id, String breedName, String species, String imageRes,
                    String dietGuide, String groomingGuide, String commonIssues, String guideUrl) {
        this.id = id;
        this.breedName = breedName;
        this.species = species;
        this.imageRes = imageRes;
        this.dietGuide = dietGuide;
        this.groomingGuide = groomingGuide;
        this.commonIssues = commonIssues;
        this.guideUrl = guideUrl;
    }

    public int getId() { return id; }
    public String getBreedName() { return breedName; }
    public String getSpecies() { return species; }
    public String getImageRes() { return imageRes; }
    public String getDietGuide() { return dietGuide; }
    public String getGroomingGuide() { return groomingGuide; }
    public String getCommonIssues() { return commonIssues; }
    public String getGuideUrl() { return guideUrl; }
}
