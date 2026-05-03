package com.example.speedread2.database.entities;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "achievements")
public class Achievement {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private String title;
    private String description;
    private int requiredLevel;
    private String iconKey;
    private int rewardCoins;

    // Конструктор
    public Achievement(String title, String description, int requiredLevel, String iconKey, int rewardCoins) {
        this.title = title;
        this.description = description;
        this.requiredLevel = requiredLevel;
        this.iconKey = iconKey;
        this.rewardCoins = rewardCoins;
    }

    // Геттеры и сеттеры
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getRequiredLevel() { return requiredLevel; }
    public void setRequiredLevel(int requiredLevel) { this.requiredLevel = requiredLevel; }
    public String getIconKey() { return iconKey; }
    public void setIconKey(String iconKey) { this.iconKey = iconKey; }
    public int getRewardCoins() { return rewardCoins; }
    public void setRewardCoins(int rewardCoins) { this.rewardCoins = rewardCoins; }
}