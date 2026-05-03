package com.example.speedread2.dao

import androidx.room.*
import com.example.speedread2.database.entities.ShopItem
import com.example.speedread2.database.entities.UserOwnedItem
import kotlinx.coroutines.flow.Flow

@Dao
interface ShopDao {
    @Query("""
        SELECT s.*, 
        (EXISTS(SELECT 1 FROM user_owned_items uoi WHERE uoi.itemId = s.id AND uoi.userId = :userId) OR s.is_default = 1) as isOwned
        FROM shop_items s WHERE s.type = :type
    """)
    fun getShopItemsWithStatus(userId: Int, type: String): Flow<List<ShopItemWithStatus>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOwnedItem(ownedItem: UserOwnedItem)

    @Query("SELECT * FROM shop_items WHERE id = :id")
    suspend fun getItemById(id: Int): ShopItem?

    @Query("SELECT * FROM shop_items WHERE id = :id")
    fun getItemByIdFlow(id: Int): Flow<ShopItem?>
}

data class ShopItemWithStatus(
    @Embedded val item: ShopItem,
    val isOwned: Boolean
)
