package com.example.speedread2.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.speedread2.database.entities.Question;

import java.util.List;

@Dao
public interface QuestionDao {
    @Insert
    long insertQuestion(Question question);

    @Insert
    void insertQuestions(List<Question> questions);

    @Query("SELECT * FROM questions WHERE text_id = :textId")
    List<Question> getQuestionsByTextId(int textId);

    @Query("SELECT * FROM questions WHERE literature_id = :litId")
    List<Question> getQuestionsByLiteratureId(int litId);

    @Query("SELECT * FROM questions WHERE text_id = :textId")
    List<Question> getAllQuestionsByTextId(int textId);
}
