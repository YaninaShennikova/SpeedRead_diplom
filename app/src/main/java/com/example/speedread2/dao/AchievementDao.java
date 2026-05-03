package com.example.speedread2.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import com.example.speedread2.database.entities.Achievement;
import com.example.speedread2.database.entities.UserAchievement;
import java.util.List;

@Dao
public interface AchievementDao {
    @Insert
    void insertAchievement(Achievement achievement);

    @Insert
    void insertUserAchievement(UserAchievement userAchievement);

    @Query("SELECT * FROM achievements ORDER BY requiredLevel ASC")
    List<Achievement> getAllAchievements();

    @Query("SELECT a.* FROM achievements a " +
            "INNER JOIN user_achievements ua ON a.id = ua.achievementId " +
            "WHERE ua.userId = :userId")
    List<Achievement> getUnlockedAchievementsForUser(int userId);

    @Query("SELECT a.* FROM achievements a " +
            "WHERE a.requiredLevel <= :userLevel AND a.id NOT IN " +
            "(SELECT achievementId FROM user_achievements WHERE userId = :userId)")
    List<Achievement> getNewlyUnlockedAchievements(int userId, int userLevel);

    @Query("SELECT EXISTS(SELECT 1 FROM user_achievements WHERE userId = :userId AND achievementId = :achievementId)")
    boolean isAchievementUnlocked(int userId, int achievementId);

    @Query("SELECT * FROM achievements WHERE id NOT IN (SELECT achievementId FROM user_achievements WHERE userId = :userId)")
    List<Achievement> getLockedAchievementsForUser(int userId);

    // 👇 НОВЫЙ МЕТОД (нужен для поиска достижения по ключу/иконке)
    @Query("SELECT * FROM achievements WHERE iconKey = :key LIMIT 1")
    Achievement getAchievementByKey(String key);
}