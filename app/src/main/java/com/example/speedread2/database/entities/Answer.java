package com.example.speedread2.database.entities;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "answers",
    foreignKeys = @ForeignKey(
        entity = Question.class,
        parentColumns = "id",
        childColumns = "question_id",
        onDelete = ForeignKey.CASCADE
    ),
    indices = {@Index("question_id")}
)
public class Answer {
    @PrimaryKey(autoGenerate = true)
    public int id = 0;

    @ColumnInfo(name = "question_id")
    public int questionId;

    @ColumnInfo(name = "answer_text")
    public String answerText;

    @ColumnInfo(name = "is_correct")
    public boolean isCorrect;

    public Answer() {
    }

    public Answer(int questionId, String answerText, boolean isCorrect) {
        this.questionId = questionId;
        this.answerText = answerText;
        this.isCorrect = isCorrect;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getQuestionId() { return questionId; }
    public void setQuestionId(int questionId) { this.questionId = questionId; }
    public String getAnswerText() { return answerText; }
    public void setAnswerText(String answerText) { this.answerText = answerText; }
    public boolean isCorrect() { return isCorrect; }
    public void setCorrect(boolean correct) { isCorrect = correct; }
}
