package com.quizarena.game.client;

import com.fasterxml.jackson.annotation.JsonProperty;

public record QuizAnswerOptionResponse(
        @JsonProperty("option_id") String optionId,
        String text,
        @JsonProperty("is_correct") boolean correct) {
}
