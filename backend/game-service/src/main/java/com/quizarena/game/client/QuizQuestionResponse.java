package com.quizarena.game.client;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record QuizQuestionResponse(
        @JsonProperty("question_id") String questionId,
        String text,
        List<QuizAnswerOptionResponse> options) {
}
