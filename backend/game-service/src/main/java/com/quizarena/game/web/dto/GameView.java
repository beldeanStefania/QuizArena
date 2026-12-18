package com.quizarena.game.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.quizarena.game.model.GameStatus;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GameView(
        @JsonProperty("game_id") String gameId,
        @JsonProperty("room_code") String roomCode,
        @JsonProperty("quiz_id") String quizId,
        @JsonProperty("host_id") String hostId,
        GameStatus status,
        @JsonProperty("current_question_index") Integer currentQuestionIndex,
        @JsonProperty("question_deadline") String questionDeadline,
        @JsonProperty("current_question") QuestionView currentQuestion,
        List<ParticipantView> participants) {
}
