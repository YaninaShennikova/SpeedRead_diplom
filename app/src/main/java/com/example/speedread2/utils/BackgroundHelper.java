package com.example.speedread2.utils;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.core.content.ContextCompat;

import com.example.speedread2.R;
import com.example.speedread2.ui.theme.ThemeManager;
import com.example.speedread2.ui.theme.ThemeState;

public final class BackgroundHelper {
    private static final String TAG = "BackgroundHelper";

    private BackgroundHelper() {
    }

    public static void applyBackground(Activity activity) {
        if (activity == null) return;

        try {
            ThemeManager.INSTANCE.init(activity);
        } catch (Exception e) {
            Log.e(TAG, "ThemeManager init error", e);
        }

        ThemeState theme = ThemeManager.INSTANCE.getCurrentTheme().getValue();
        int drawableRes = theme != null ? theme.getImageRes() : 0;
        boolean isDark = theme != null && theme.isDark();

        Window window = activity.getWindow();

        // Применяем фон только к окну и корневому контейнеру
        if (drawableRes != 0) {
            window.setBackgroundDrawableResource(drawableRes);
        } else {
            window.setBackgroundDrawable(new ColorDrawable(ContextCompat.getColor(activity, R.color.background)));
        }

        View rootView = activity.findViewById(android.R.id.content);
        if (rootView instanceof ViewGroup) {
            ViewGroup contentGroup = (ViewGroup) rootView;
            if (contentGroup.getChildCount() > 0) {
                View actualLayout = contentGroup.getChildAt(0);
                if (drawableRes != 0) {
                    actualLayout.setBackgroundResource(drawableRes);
                } else {
                    actualLayout.setBackgroundColor(ContextCompat.getColor(activity, R.color.background));
                }
            }
        }

        // 🔥 БОЛЬШЕ НЕТ РЕКУРСИВНОГО ОБХОДА ВСЕХ VIEW — ТОРМОЗА УШЛИ!
    }
}