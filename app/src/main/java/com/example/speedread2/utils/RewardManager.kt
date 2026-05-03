package com.example.speedread2.utils

import android.util.Log
import com.example.speedread2.dao.UserDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RewardManager(private val userDao: UserDao) {

    companion object {
        @Volatile
        private var INSTANCE: RewardManager? = null

        @JvmStatic
        fun getInstance(userDao: UserDao): RewardManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RewardManager(userDao).also { INSTANCE = it }
            }
        }

        // Награды за литературу
        const val REWARD_POEM = 15     // Стихи
        const val REWARD_STORY = 30    // Рассказ
        const val REWARD_FABLE = 45    // Басня
        
        // Опыт за действия
        const val XP_READING = 20
        const val XP_TEST = 30
        const val XP_TONGUE_TWISTER = 10
        
        // Бонус за уровень
        const val LEVEL_UP_COIN_BONUS = 50
    }

    /**
     * Расчет монет за тест.
     * 0 ошибок -> 10 монет
     * 1 ошибка -> 5 монет
     * >1 ошибки -> 0 монет
     */
    fun calculateTestReward(errors: Int): Int {
        return when (errors) {
            0 -> 10
            1 -> 5
            else -> 0
        }
    }

    /**
     * Расчет монет за скороговорку.
     * Легкая (1) -> 3 монеты
     * Средняя (2) -> 6 монет
     * Сложная (3+) -> 10 монет
     */
    fun calculateTongueTwisterReward(difficulty: Int): Int {
        return when (difficulty) {
            1 -> 3
            2 -> 6
            else -> 10
        }
    }

    /**
     * Расчет монет за чтение литературы.
     */
    fun calculateLiteratureReward(type: String?): Int {
        return when (type?.lowercase()) {
            "стихи", "стихотворение" -> REWARD_POEM
            "рассказ", "рассказы" -> REWARD_STORY
            "басня", "басни" -> REWARD_FABLE
            else -> 20 // По умолчанию
        }
    }

    /**
     * Начисляет монеты пользователю.
     */
    suspend fun grantCoins(userId: Int, coins: Int): Int = withContext(Dispatchers.IO) {
        if (coins <= 0) return@withContext 0
        val user = userDao.getUserById(userId) ?: return@withContext 0
        val newBalance = user.coins + coins
        userDao.updateCoins(userId, newBalance)
        return@withContext newBalance
    }
    
    /**
     * Начисляет опыт и обрабатывает повышение уровня.
     * Возвращает пару (новый опыт, произошло ли повышение уровня).
     */
    suspend fun grantExperience(userId: Int, xp: Int): Pair<Int, Boolean> = withContext(Dispatchers.IO) {
        val user = userDao.getUserById(userId) ?: return@withContext 0 to false
        
        var newExp = user.experience + xp
        var newLevel = user.level
        var leveledUp = false
        
        // Допустим, каждый уровень требует (level * 100) опыта
        var xpToNextLevel = newLevel * 100
        while (newExp >= xpToNextLevel) {
            newLevel++
            newExp -= xpToNextLevel
            leveledUp = true
            xpToNextLevel = newLevel * 100
            
            // Награда за повышение уровня
            val currentUserCoins = userDao.getUserById(userId)?.coins ?: 0
            userDao.updateCoins(userId, currentUserCoins + LEVEL_UP_COIN_BONUS)
        }
        
        if (leveledUp) {
            userDao.updateLevel(userId, newLevel)
        }
        
        userDao.updateExperience(userId, newExp)
        return@withContext newExp to leveledUp
    }
}
