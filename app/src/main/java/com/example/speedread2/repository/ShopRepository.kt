package com.example.speedread2.repository

import androidx.room.withTransaction
import com.example.speedread2.data.SettingsManager
import com.example.speedread2.database.AppDatabase
import com.example.speedread2.database.entities.UserOwnedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ShopRepository(
    private val db: AppDatabase,
    private val settingsManager: SettingsManager
) {

    fun getItems(userId: Int, type: String) =
        db.shopDao().getShopItemsWithStatus(userId, type)
    
    fun getUserFlow(userId: Int) = db.userDao().getUserByIdFlow(userId)

    suspend fun purchaseItem(userId: Int, itemId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        val user = db.userDao().getUserById(userId) ?: return@withContext Result.failure(Exception("Пользователь не найден"))
        val item = db.shopDao().getItemById(itemId) ?: return@withContext Result.failure(Exception("Товар не найден"))

        if (user.coins < item.price) return@withContext Result.failure(Exception("Недостаточно монет (нужно ${item.price}, у вас ${user.coins})"))

        try {
            db.withTransaction {
                db.userDao().updateCoins(userId, user.coins - item.price)
                db.shopDao().insertOwnedItem(UserOwnedItem(userId, itemId))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun selectAvatar(userId: Int, avatarKey: String) {
        withContext(Dispatchers.IO) {
            db.userDao().updateSelectedAvatar(userId, avatarKey)
            settingsManager.setSelectedAvatar(avatarKey)
        }
    }

    suspend fun selectTheme(userId: Int, themeId: Int) {
        withContext(Dispatchers.IO) {
            db.userDao().updateSelectedTheme(userId, themeId)
            settingsManager.setSelectedTheme(themeId)
        }
    }
    
    suspend fun getThemeById(id: Int) = withContext(Dispatchers.IO) {
        db.shopDao().getItemById(id)
    }
}
