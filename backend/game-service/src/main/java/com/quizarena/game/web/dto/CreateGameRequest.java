package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateGameRequest(
        @JsonProperty("quiz_id") String quizId,
        @JsonProperty("host_id") String hostId,
        @JsonProperty("question_duration_seconds") Integer questionDurationSeconds) {
}
