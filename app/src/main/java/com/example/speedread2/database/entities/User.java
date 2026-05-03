package com.example.speedread2.database.entities;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "users")
public class User {
    @PrimaryKey(autoGenerate = true)
    public int id = 0;

    @ColumnInfo(name = "username")
    public String username;

    @ColumnInfo(name = "level", defaultValue = "1")
    public int level = 1;

    @ColumnInfo(name = "experience", defaultValue = "0")
    public int experience = 0;

    @ColumnInfo(name = "coins", defaultValue = "100")
    public int coins = 100;

    @ColumnInfo(name = "selected_avatar", defaultValue = "stickman_face")
    public String selectedAvatar = "stickman_face";

    @ColumnInfo(name = "selected_theme_id", defaultValue = "1")
    public int selectedThemeId = 1;

    public User() {
    }

    @Ignore
    public User(String username) {
        this.username = username;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getExperience() { return experience; }
    public void setExperience(int experience) { this.experience = experience; }
    public int getCoins() { return coins; }
    public void setCoins(int coins) { this.coins = coins; }
    public String getSelectedAvatar() { return selectedAvatar; }
    public void setSelectedAvatar(String selectedAvatar) { this.selectedAvatar = selectedAvatar; }
    public int getSelectedThemeId() { return selectedThemeId; }
    public void setSelectedThemeId(int selectedThemeId) { this.selectedThemeId = selectedThemeId; }
}