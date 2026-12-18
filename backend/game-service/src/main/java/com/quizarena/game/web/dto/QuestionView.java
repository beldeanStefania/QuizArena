package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionView(
        @JsonProperty("question_id") String questionId,
        String text,
        List<OptionView> options,
        @JsonProperty("correct_option_ids") List<String> correctOptionIds) {
}
