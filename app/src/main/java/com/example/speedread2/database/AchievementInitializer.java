package com.example.speedread2.database;

import android.content.Context;
import com.example.speedread2.database.entities.Achievement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AchievementInitializer {

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    public static void initAchievements(Context context) {
        executor.execute(() -> {
            AppDatabase db = AppDatabase.getInstance(context);
            if (db.achievementDao().getAllAchievements().isEmpty()) {
                db.achievementDao().insertAchievement(new Achievement("Новичок", "Достигнут 2 уровень", 2, "level_2", 50));
                db.achievementDao().insertAchievement(new Achievement("Читатель", "Достигнут 5 уровень", 5, "level_5", 100));
                db.achievementDao().insertAchievement(new Achievement("Профи", "Достигнут 10 уровень", 10, "level_10", 200));
                db.achievementDao().insertAchievement(new Achievement("Скорость", "Прочитано 110 слов/мин", 7, "speed_demon", 150));
                db.achievementDao().insertAchievement(new Achievement("Книжный червь", "Прочитано 30 текстов", 1, "bookworm", 150));
                db.achievementDao().insertAchievement(new Achievement("Супер внимательный", "Правильно пройдено 3 теста", 1, "attentive", 100));
            }
        });
    }
}