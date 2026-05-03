package com.example.speedread2.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.speedread2.R;
import com.example.speedread2.database.AchievementInitializer;
import com.example.speedread2.database.AppDatabase;
import com.example.speedread2.database.DatabaseInitializer;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "SplashActivity";
    private static final int MIN_SPLASH_DURATION = 4000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Ждем, пока View будет готова, чтобы получить её размеры, 
        // или просто используем системные метрики для создания фона
        setupTiledBackground();

        long startTime = System.currentTimeMillis();
        ExecutorService executor = Executors.newSingleThreadExecutor();

        executor.execute(() -> {
            try {
                Log.d(TAG, "Starting database initialization...");
                AppDatabase.getInstance(this);
                DatabaseInitializer.initializeDatabase(this);
                // В executor.execute блоке, после DatabaseInitializer.initializeDatabase(this);
                AchievementInitializer.initAchievements(this);
                Log.d(TAG, "Database initialization completed.");
            } catch (Exception e) {
                Log.e(TAG, "Critical init error", e);
            } finally {
                long elapsedTime = System.currentTimeMillis() - startTime;
                long remainingTime = Math.max(0, MIN_SPLASH_DURATION - elapsedTime);
                new Handler(Looper.getMainLooper()).postDelayed(this::navigateToNextScreen, remainingTime);
            }
        });
    }

    private void setupTiledBackground() {
        final View patternView = findViewById(R.id.ivBackgroundPattern);
        if (patternView == null) return;

        Drawable drawable = ContextCompat.getDrawable(this, R.drawable.bg_pattern_tile);
        if (drawable == null) return;

        // Увеличим размер одного квадрата паттерна до 150dp для лучшей видимости
        int size = (int) (getResources().getDisplayMetrics().density * 150);
        
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, size, size);
        drawable.draw(canvas);

        BitmapDrawable tiledDrawable = new BitmapDrawable(getResources(), bitmap);
        // Ключевой момент: устанавливаем REPEAT для обеих осей
        tiledDrawable.setTileModeX(Shader.TileMode.REPEAT);
        tiledDrawable.setTileModeY(Shader.TileMode.REPEAT);

        patternView.setBackground(tiledDrawable);
    }

    private void navigateToNextScreen() {
        if (isFinishing()) return;
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
