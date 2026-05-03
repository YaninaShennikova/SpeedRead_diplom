package com.example.speedread2.utils;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;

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
        int drawableRes = theme.getImageRes();
        boolean isDark = theme.isDark();

        Window window = activity.getWindow();
        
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

        updateTextColors(rootView, isDark, activity);
    }

    private static void updateTextColors(View view, boolean isDarkBackground, Activity activity) {
        if (view == null) return;

        if (view instanceof ViewGroup) {
            String className = view.getClass().getName();
            // Не трогаем содержимое карточек и чипов, так как там цвета задаются программно или через стили
            if (className.contains("CardView") || className.contains("MaterialCardView")) {
                return;
            }
            
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                updateTextColors(group.getChildAt(i), isDarkBackground, activity);
            }
        } else if (view instanceof TextView) {
            TextView textView = (TextView) view;
            
            // Если это TextView внутри чипа (у них обычно есть drawableStart), 
            // и это не основной заголовок, то не меняем цвет принудительно, 
            // чтобы не испортить иконки и программную раскраску.
            if (textView.getId() == R.id.chipEasy || textView.getId() == R.id.chipMedium || 
                textView.getId() == R.id.chipHard || textView.getId() == R.id.chipAll || 
                textView.getId() == R.id.tvDifficulty) {
                return;
            }

            int textColor = isDarkBackground ? Color.WHITE : ContextCompat.getColor(activity, R.color.text_primary);
            textView.setTextColor(textColor);
        }
    }
}
