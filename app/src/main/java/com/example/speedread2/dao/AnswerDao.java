package com.example.speedread2.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.speedread2.database.entities.Answer;

import java.util.List;

@Dao
public interface AnswerDao {
    @Insert
    void insertAnswer(Answer answer);

    @Insert
    void insertAnswers(List<Answer> answers);

    @Query("SELECT * FROM answers WHERE question_id = :questionId")
    List<Answer> getAnswersByQuestionId(int questionId);
}
