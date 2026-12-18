package com.quizarena.quiz.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AnswerOptionSnapshotDto {
    @JsonProperty("option_id")
    private final String optionId;
    private final String text;
    @JsonProperty("is_correct")
    private final boolean correct;

    public AnswerOptionSnapshotDto(String optionId, String text, boolean correct) {
        this.optionId = optionId;
        this.text = text;
        this.correct = correct;
    }

    public String getOptionId() {
        return optionId;
    }

    public String getText() {
        return text;
    }

    public boolean isCorrect() {
        return correct;
    }
}
