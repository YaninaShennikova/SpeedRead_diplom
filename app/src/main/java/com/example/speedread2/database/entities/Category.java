package com.example.speedread2.database.entities;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "categories")
public class Category {
    @PrimaryKey(autoGenerate = true)
    public int id = 0;

    @ColumnInfo(name = "name")
    public String name;

    @ColumnInfo(name = "description")
    public String description;

    @ColumnInfo(name = "icon_res")
    public int iconRes;

    @ColumnInfo(name = "required_level", defaultValue = "1")
    public int requiredLevel = 1;

    @ColumnInfo(name = "unlock_price", defaultValue = "0")
    public int unlockPrice = 0;

    @ColumnInfo(name = "is_purchased", defaultValue = "0")
    public boolean isPurchased = false;

    // Пустой конструктор для Room
    public Category() {
    }

    @Ignore
    public Category(String name, String description, int iconRes) {
        this.name = name;
        this.description = description;
        this.iconRes = iconRes;
    }

    @Ignore
    public Category(String name, String description, int iconRes, int requiredLevel, int unlockPrice) {
        this.name = name;
        this.description = description;
        this.iconRes = iconRes;
        this.requiredLevel = requiredLevel;
        this.unlockPrice = unlockPrice;
    }

    // Геттеры
    public int getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getIconRes() { return iconRes; }
    public int getRequiredLevel() { return requiredLevel; }
    public int getUnlockPrice() { return unlockPrice; }
    public boolean isPurchased() { return isPurchased; }
    
    public void setPurchased(boolean purchased) { isPurchased = purchased; }
}