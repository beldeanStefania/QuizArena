package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ParticipantView(
        @JsonProperty("participant_id") String participantId,
        @JsonProperty("player_id") String playerId,
        @JsonProperty("display_name") String displayName,
        Integer score) {
}
