package com.quizarena.quiz.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "answer_option")
public class AnswerOption {
    @Id
    private String id;

    @Column(columnDefinition = "text")
    private String text;

    @JsonProperty("question_id")
    @Column(name = "question_id", nullable = false)
    private String questionId;

    @JsonProperty("is_correct")
    @Column(name = "is_correct", nullable = false)
    private boolean isCorrect;

    protected AnswerOption() {
    }

    public AnswerOption(String text, boolean isCorrect, String questionId) {
        this.id = java.util.UUID.randomUUID().toString();
        this.text = text;
        this.isCorrect = isCorrect;
        this.questionId = questionId;
    }

    public String getQuestionId() {
        return questionId;
    }

    public void setQuestionId(String questionId) {
        this.questionId = questionId;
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

    public boolean isCorrect() {
        return isCorrect;
    }

    public void setCorrect(boolean correct) {
        isCorrect = correct;
    }
}
