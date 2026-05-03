package com.example.speedread2.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.speedread2.database.entities.Literature;

import java.util.List;

@Dao
public interface LiteratureDao {
    @Insert
    long insert(Literature literature);

    @Query("SELECT * FROM literature")
    List<Literature> getAll();

    @Query("SELECT * FROM literature WHERE type = :type")
    List<Literature> getByType(String type);

    @Query("SELECT * FROM literature WHERE id = :id LIMIT 1")
    Literature getById(int id);
}
