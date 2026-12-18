package com.quizarena.game.service;

import com.quizarena.game.model.GameSession;
import com.quizarena.game.model.GameStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class GameStateMachine {
    public void transition(GameSession session, Event event, int questionCount, Instant now) {
        GameStatus status = session.getStatus();
        switch (event) {
            case START -> {
                require(status == GameStatus.LOBBY, "Only a lobby game can be started");
                require(questionCount > 0, "A game needs at least one question");
                session.startFirstQuestion(now);
            }
            case DEADLINE_REACHED -> {
                require(status == GameStatus.QUESTION_ACTIVE, "There is no active question");
                require(session.getQuestionDeadline() != null
                                && !now.isBefore(session.getQuestionDeadline()),
                        "The active question deadline has not expired");
                session.closeQuestion();
            }
            case SHOW_LEADERBOARD -> {
                require(status == GameStatus.QUESTION_CLOSED,
                        "Close the active question before showing the leaderboard");
                session.showLeaderboard();
            }
            case CONTINUE -> {
                require(status == GameStatus.LEADERBOARD,
                        "Show the leaderboard before continuing");
                if (session.getCurrentQuestionIndex() + 1 < questionCount) {
                    session.activateNextQuestion(now);
                } else {
                    session.finish();
                }
            }
        }
    }

    public enum Event {
        START,
        DEADLINE_REACHED,
        SHOW_LEADERBOARD,
        CONTINUE
    }

    private void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
