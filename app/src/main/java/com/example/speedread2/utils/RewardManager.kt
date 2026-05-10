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

        const val REWARD_POEM = 15
        const val REWARD_STORY = 30
        const val REWARD_FABLE = 45
        const val XP_READING = 20
        const val XP_TEST = 30
        const val XP_TONGUE_TWISTER = 10
        const val LEVEL_UP_COIN_BONUS = 50
    }

    fun calculateTestReward(errors: Int): Int {
        return when (errors) {
            0 -> 10
            1 -> 5
            else -> 0
        }
    }

    fun calculateTongueTwisterReward(difficulty: Int): Int {
        return when (difficulty) {
            1 -> 3
            2 -> 6
            else -> 10
        }
    }

    fun calculateLiteratureReward(type: String?): Int {
        return when (type?.lowercase()) {
            "стихи", "стихотворение" -> REWARD_POEM
            "рассказ", "рассказы" -> REWARD_STORY
            "басня", "басни" -> REWARD_FABLE
            else -> 20
        }
    }

    suspend fun grantCoins(userId: Int, coins: Int): Int = withContext(Dispatchers.IO) {
        if (coins <= 0) return@withContext 0
        val user = userDao.getUserById(userId) ?: return@withContext 0
        val newBalance = user.coins + coins
        userDao.updateCoins(userId, newBalance)
        return@withContext newBalance
    }

    /**
     * 🔥 ИСПРАВЛЕНО: награда за уровень выдаётся ТОЛЬКО при достижении 2, 5, 10 уровня
     */
    suspend fun grantExperience(userId: Int, xp: Int): Pair<Int, Boolean> = withContext(Dispatchers.IO) {
        val user = userDao.getUserById(userId) ?: return@withContext 0 to false

        var newExp = user.experience + xp
        var newLevel = user.level
        var leveledUp = false
        var levelReached = user.level  // запоминаем старый уровень

        var xpToNextLevel = newLevel * 100
        while (newExp >= xpToNextLevel) {
            newLevel++
            newExp -= xpToNextLevel
            leveledUp = true
            xpToNextLevel = newLevel * 100
        }

        if (leveledUp) {
            userDao.updateLevel(userId, newLevel)

            // 🔥 Награда за уровень ТОЛЬКО за 2, 5, 10 уровень
            if (newLevel == 2 || newLevel == 5 || newLevel == 10) {
                val currentUserCoins = userDao.getUserById(userId)?.coins ?: 0
                userDao.updateCoins(userId, currentUserCoins + LEVEL_UP_COIN_BONUS)
                Log.d("RewardManager", "🏆 Бонус за достижение $newLevel уровня: +$LEVEL_UP_COIN_BONUS монет")
            }
        }

        userDao.updateExperience(userId, newExp)
        return@withContext newExp to leveledUp
    }
}