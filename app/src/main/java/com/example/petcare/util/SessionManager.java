package com.example.petcare.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Lưu phiên đăng nhập và khu vực thời tiết mặc định bằng SharedPreferences.
 */
public class SessionManager {
    public static final String PREF_NAME = "login_check";
    public static final String KEY_LOGIN = "login";
    public static final String KEY_USER_ID = "user_id";
    public static final String KEY_USERNAME = "username";
    public static final String KEY_FULL_NAME = "full_name";
    public static final String KEY_EMAIL = "email";
    public static final String KEY_PHONE = "phone";
    public static final String KEY_DEFAULT_CITY = "default_city";
    public static final String KEY_DEFAULT_LAT = "default_lat";
    public static final String KEY_DEFAULT_LON = "default_lon";

    private final SharedPreferences sharedPreferences;

    public SessionManager(Context context) {
        this.sharedPreferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveLoginSession(int userId, String username, String fullName,
                                 String email, String phone, boolean remember) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_LOGIN, remember ? "true" : "false");
        editor.putInt(KEY_USER_ID, userId);
        editor.putString(KEY_USERNAME, username);
        editor.putString(KEY_FULL_NAME, fullName);
        editor.putString(KEY_EMAIL, email == null ? "" : email);
        editor.putString(KEY_PHONE, phone == null ? "" : phone);
        editor.apply();
    }

    public void updateProfileCache(String fullName, String email, String phone) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_FULL_NAME, fullName);
        editor.putString(KEY_EMAIL, email == null ? "" : email);
        editor.putString(KEY_PHONE, phone == null ? "" : phone);
        editor.apply();
    }

    public boolean isLoggedInRemembered() {
        return "true".equals(sharedPreferences.getString(KEY_LOGIN, "")) && getUserId() > 0;
    }

    public int getUserId() {
        return sharedPreferences.getInt(KEY_USER_ID, -1);
    }

    public String getUsername() {
        String name = sharedPreferences.getString(KEY_USERNAME, "demo");
        return (name == null || name.trim().isEmpty()) ? "demo" : name;
    }

    public String getFullName() {
        String full = sharedPreferences.getString(KEY_FULL_NAME, "");
        return (full == null || full.trim().isEmpty()) ? getUsername() : full;
    }

    public String getEmail() {
        String e = sharedPreferences.getString(KEY_EMAIL, "");
        return e == null ? "" : e;
    }

    public String getPhone() {
        String p = sharedPreferences.getString(KEY_PHONE, "");
        return p == null ? "" : p;
    }

    public void saveDefaultLocation(String displayName, double lat, double lon) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_DEFAULT_CITY, displayName.trim());
        editor.putString(KEY_DEFAULT_LAT, String.valueOf(lat));
        editor.putString(KEY_DEFAULT_LON, String.valueOf(lon));
        editor.apply();
    }

    public String getDefaultCity() {
        String city = sharedPreferences.getString(KEY_DEFAULT_CITY, "Thành phố Hồ Chí Minh");
        return (city == null || city.trim().isEmpty()) ? "Thành phố Hồ Chí Minh" : city;
    }

    public boolean hasSavedCoordinates() {
        return sharedPreferences.contains(KEY_DEFAULT_LAT) && sharedPreferences.contains(KEY_DEFAULT_LON);
    }

    public double getDefaultLat() {
        try {
            return Double.parseDouble(sharedPreferences.getString(KEY_DEFAULT_LAT, "10.7769"));
        } catch (NumberFormatException e) {
            return 10.7769;
        }
    }

    public double getDefaultLon() {
        try {
            return Double.parseDouble(sharedPreferences.getString(KEY_DEFAULT_LON, "106.7009"));
        } catch (NumberFormatException e) {
            return 106.7009;
        }
    }

    public void clearSession() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.remove(KEY_LOGIN);
        editor.remove(KEY_USER_ID);
        editor.remove(KEY_USERNAME);
        editor.remove(KEY_FULL_NAME);
        editor.remove(KEY_EMAIL);
        editor.remove(KEY_PHONE);
        editor.commit();
    }
}
