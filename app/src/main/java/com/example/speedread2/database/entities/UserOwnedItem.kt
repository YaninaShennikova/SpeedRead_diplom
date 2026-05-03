package com.example.speedread2.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import com.example.speedread2.database.entities.User
import com.example.speedread2.database.entities.ShopItem

@Entity(
    tableName = "user_owned_items",
    primaryKeys = ["userId", "itemId"],
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ShopItem::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class UserOwnedItem(
    val userId: Int,
    val itemId: Int,
    @ColumnInfo(name = "purchase_date") val purchaseDate: Long = System.currentTimeMillis()
)