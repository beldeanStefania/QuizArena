package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OptionView(
        @JsonProperty("option_id") String optionId,
        String text) {
}
