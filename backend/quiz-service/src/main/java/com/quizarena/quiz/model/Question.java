package com.quizarena.quiz.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.util.UUID;

@Entity
public class Question {
    @Id
    private String id;

    @Column(columnDefinition = "text")
    private String text;

    @JsonProperty("quiz_id")
    @Column(name = "quiz_id", nullable = false)
    private String quizId;

    protected Question() {
    }

    public Question(String text, String quizId) {
        this.id = UUID.randomUUID().toString();
        this.text = text;
        this.quizId = quizId;
    }


    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getQuizId() {
        return quizId;
    }

    public void setQuizId(String quizId) {
        this.quizId = quizId;
    }
}
