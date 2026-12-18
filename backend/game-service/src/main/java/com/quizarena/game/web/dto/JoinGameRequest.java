package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record JoinGameRequest(
        @JsonProperty("player_id") String playerId,
        @JsonProperty("display_name") String displayName) {
}
