package com.example.speedread2.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.speedread2.dao.AchievementDao;
import com.example.speedread2.dao.AnswerDao;
import com.example.speedread2.dao.CategoryDao;
import com.example.speedread2.dao.LiteratureDao;
import com.example.speedread2.dao.QuestionDao;
import com.example.speedread2.dao.ShopDao;
import com.example.speedread2.dao.ShopItemDao;
import com.example.speedread2.dao.TextDao;
import com.example.speedread2.dao.TongueTwisterDao;
import com.example.speedread2.dao.UserDao;
import com.example.speedread2.dao.UserStatsDao;
import com.example.speedread2.database.entities.Achievement;
import com.example.speedread2.database.entities.Answer;
import com.example.speedread2.database.entities.Category;
import com.example.speedread2.database.entities.Literature;
import com.example.speedread2.database.entities.Question;
import com.example.speedread2.database.entities.ShopItem;
import com.example.speedread2.database.entities.Text;
import com.example.speedread2.database.entities.TongueTwister;
import com.example.speedread2.database.entities.User;
import com.example.speedread2.database.entities.UserAchievement;
import com.example.speedread2.database.entities.UserStats;
import com.example.speedread2.database.entities.UserOwnedItem;

@Database(
    entities = {
            User.class,
            Category.class,
            Text.class,
            TongueTwister.class,
            ShopItem.class,
            UserStats.class,
            Question.class,
            Answer.class,
            Literature.class,
            Achievement.class,
            UserAchievement.class,
            UserOwnedItem.class
    },
    version = 18,
    exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {
    private static AppDatabase instance;

    public abstract UserDao userDao();
    public abstract CategoryDao categoryDao();
    public abstract TextDao textDao();
    public abstract TongueTwisterDao tongueTwisterDao();
    public abstract ShopItemDao shopItemDao();
    public abstract ShopDao shopDao();
    public abstract UserStatsDao userStatsDao();
    public abstract QuestionDao questionDao();
    public abstract AnswerDao answerDao();
    public abstract LiteratureDao literatureDao();
    public abstract AchievementDao achievementDao();

    public static synchronized AppDatabase getInstance(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(
                context.getApplicationContext(),
                AppDatabase.class,
                "speedread_database"
            )
            .fallbackToDestructiveMigration()
            .allowMainThreadQueries()
            .build();
        }
        return instance;
    }
}