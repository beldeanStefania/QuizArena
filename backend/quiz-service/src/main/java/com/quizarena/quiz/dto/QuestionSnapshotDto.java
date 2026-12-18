package com.quizarena.quiz.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class QuestionSnapshotDto {
    @JsonProperty("question_id")
    private final String questionId;
    private final String text;
    private final List<AnswerOptionSnapshotDto> options;

    public QuestionSnapshotDto(String questionId, String text, List<AnswerOptionSnapshotDto> options) {
        this.questionId = questionId;
        this.text = text;
        this.options = options;
    }

    public String getQuestionId() {
        return questionId;
    }

    public String getText() {
        return text;
    }

    public List<AnswerOptionSnapshotDto> getOptions() {
        return options;
    }
}
