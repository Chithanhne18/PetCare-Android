package com.example.petcare.model;

import java.io.Serializable;

/**
 * Tài khoản chủ nuôi thú cưng lưu trong bảng users (SQLite).
 */
public class User implements Serializable {
    private int id;
    private String username;
    private String fullName;
    private String email;
    private String phone;
    private String createdAt;
    private String avatarPath;

    public User() {
    }

    public User(int id, String username, String fullName, String email, String phone, String createdAt) {
        this(id, username, fullName, email, phone, createdAt, "");
    }

    public User(int id, String username, String fullName, String email, String phone, String createdAt, String avatarPath) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.email = email == null ? "" : email;
        this.phone = phone == null ? "" : phone;
        this.createdAt = createdAt;
        this.avatarPath = avatarPath == null ? "" : avatarPath;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getAvatarPath() { return avatarPath; }
    public void setAvatarPath(String avatarPath) { this.avatarPath = avatarPath == null ? "" : avatarPath; }
}
