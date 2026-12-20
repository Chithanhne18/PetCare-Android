package com.example.petcare.util;

import android.app.Activity;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.petcare.R;

/**
 * Hỗ trợ Edge-to-Edge trên Android 15/16/17 (targetSdk 37).
 */
public class InsetsHelper {

    public static void applyRootInsets(Activity activity, int rootViewId, boolean tintPrimaryBackground) {
        View root = activity.findViewById(rootViewId);
        if (root == null) return;
        if (tintPrimaryBackground) {
            root.setBackgroundColor(ContextCompat.getColor(activity, R.color.primary_dark));
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    /**
     * Hỗ trợ Edge-to-Edge kèm nâng giao diện mượt khi bàn phím ảo mở (màn hình Chat AI, Đăng ký).
     */
    public static void applyRootInsetsWithIme(Activity activity, int rootViewId, boolean tintPrimaryBackground) {
        View root = activity.findViewById(rootViewId);
        if (root == null) return;
        if (tintPrimaryBackground) {
            root.setBackgroundColor(ContextCompat.getColor(activity, R.color.primary_dark));
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(systemBars.bottom, ime.bottom);
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, bottom);
            return insets;
        });
    }
}
