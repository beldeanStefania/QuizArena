package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SubmitAnswerRequest(
        @JsonProperty("player_id") String playerId,
        @JsonProperty("answer_option_id") String answerOptionId) {
}
