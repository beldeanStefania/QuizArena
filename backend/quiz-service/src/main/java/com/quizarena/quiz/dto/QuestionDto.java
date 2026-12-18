package com.quizarena.quiz.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class QuestionDto {
    private String text;

    private List<AnswerOptionDto> options;

    public List<AnswerOptionDto> getOptions() {
        return options;
    }

    public void setOptions(List<AnswerOptionDto> options) {
        this.options = options;
    }

    @JsonProperty("quiz_id")
    private String quizId;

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
