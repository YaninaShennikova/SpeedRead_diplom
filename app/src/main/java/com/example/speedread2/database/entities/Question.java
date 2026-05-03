package com.example.speedread2.database.entities;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "questions",
    foreignKeys = {
        @ForeignKey(
            entity = Text.class,
            parentColumns = "id",
            childColumns = "text_id",
            onDelete = ForeignKey.CASCADE
        ),
        @ForeignKey(
            entity = Literature.class,
            parentColumns = "id",
            childColumns = "literature_id",
            onDelete = ForeignKey.CASCADE
        )
    },
    indices = {
        @Index(value = {"text_id"}, unique = false),
        @Index(value = {"literature_id"}, unique = false)
    }
)
public class Question {
    @PrimaryKey(autoGenerate = true)
    public int id = 0;

    @ColumnInfo(name = "text_id")
    public Integer textId;

    @ColumnInfo(name = "literature_id")
    public Integer literatureId;

    @ColumnInfo(name = "question_text")
    public String questionText;

    @ColumnInfo(name = "correct_answer")
    public String correctAnswer;

    @ColumnInfo(name = "option1")
    public String option1;

    @ColumnInfo(name = "option2")
    public String option2;

    @ColumnInfo(name = "option3")
    public String option3;

    // Пустой конструктор для Room
    public Question() {
    }

    @Ignore
    public Question(Integer textId, Integer literatureId, String questionText, String correctAnswer, 
                   String option1, String option2, String option3) {
        this.textId = textId;
        this.literatureId = literatureId;
        this.questionText = questionText;
        this.correctAnswer = correctAnswer;
        this.option1 = option1;
        this.option2 = option2;
        this.option3 = option3;
    }

    @Ignore
    public Question(Integer textId, String questionText, String correctAnswer, 
                   String option1, String option2, String option3) {
        this.textId = textId;
        this.literatureId = null;
        this.questionText = questionText;
        this.correctAnswer = correctAnswer;
        this.option1 = option1;
        this.option2 = option2;
        this.option3 = option3;
    }

    // Геттеры и сеттеры
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Integer getTextId() { return textId; }
    public void setTextId(Integer textId) { this.textId = textId; }
    public Integer getLiteratureId() { return literatureId; }
    public void setLiteratureId(Integer literatureId) { this.literatureId = literatureId; }
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public String getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(String correctAnswer) { this.correctAnswer = correctAnswer; }
    public String getOption1() { return option1; }
    public void setOption1(String option1) { this.option1 = option1; }
    public String getOption2() { return option2; }
    public void setOption2(String option2) { this.option2 = option2; }
    public String getOption3() { return option3; }
    public void setOption3(String option3) { this.option3 = option3; }
}
