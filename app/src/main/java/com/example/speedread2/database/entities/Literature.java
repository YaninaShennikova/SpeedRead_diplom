package com.example.speedread2.database.entities;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "literature")
public class Literature {
    @PrimaryKey(autoGenerate = true)
    public int id = 0;

    @ColumnInfo(name = "type") // "Стихи", "Басни", "Рассказы"
    public String type;

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "content")
    public String content;

    @ColumnInfo(name = "author")
    public String author;

    public Literature() {}

    public Literature(String type, String title, String content, String author) {
        this.type = type;
        this.title = title;
        this.content = content;
        this.author = author;
    }
}
