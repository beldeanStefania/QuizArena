package com.quizarena.quiz.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AnswerOptionDto {
    private String text;

    @JsonProperty("is_correct")
    private boolean isCorrect;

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
