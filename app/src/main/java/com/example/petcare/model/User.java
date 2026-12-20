package com.example.petcare.model;

import java.io.Serializable;

/**
 * Tài khoản chủ nuôi thú cưng lưu trong bảng users (SQLite).
 */
public class User implements Serializable {
    private int id;
    private String username;
    private String fullName;
    private String createdAt;

    public User() {
    }

    public User(int id, String username, String fullName, String createdAt) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
