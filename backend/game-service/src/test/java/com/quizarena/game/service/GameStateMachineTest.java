package com.quizarena.game.service;

import com.quizarena.game.model.GameSession;
import com.quizarena.game.model.GameStatus;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class GameStateMachineTest {
    private final GameStateMachine machine = new GameStateMachine();
    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void completesTwoQuestionsWithoutSkippingTheLeaderboard() {
        GameSession game = new GameSession("quiz", "host", "ROOM1234", 5);
        machine.transition(game, GameStateMachine.Event.START, 2, now);
        assertEquals(GameStatus.QUESTION_ACTIVE, game.getStatus());
        assertEquals(now.plusSeconds(5), game.getQuestionDeadline());
        assertThrows(IllegalStateException.class, () ->
                machine.transition(game, GameStateMachine.Event.CONTINUE, 2, now));
        assertThrows(IllegalStateException.class, () ->
                machine.transition(game, GameStateMachine.Event.DEADLINE_REACHED, 2, now.plusSeconds(4)));
        machine.transition(game, GameStateMachine.Event.DEADLINE_REACHED, 2, now.plusSeconds(5));
        machine.transition(game, GameStateMachine.Event.SHOW_LEADERBOARD, 2, now.plusSeconds(5));
        machine.transition(game, GameStateMachine.Event.CONTINUE, 2, now.plusSeconds(6));
        assertEquals(1, game.getCurrentQuestionIndex());
        machine.transition(game, GameStateMachine.Event.DEADLINE_REACHED, 2, now.plusSeconds(11));
        machine.transition(game, GameStateMachine.Event.SHOW_LEADERBOARD, 2, now.plusSeconds(11));
        machine.transition(game, GameStateMachine.Event.CONTINUE, 2, now.plusSeconds(12));
        assertEquals(GameStatus.FINISHED, game.getStatus());
        assertNull(game.getQuestionDeadline());
    }

    @Test
    void rejectsStartingAnEmptyGameOrStartingTwice() {
        GameSession game = new GameSession("quiz", "host", "ROOM1234", 5);
        assertThrows(IllegalStateException.class, () ->
                machine.transition(game, GameStateMachine.Event.START, 0, now));
        machine.transition(game, GameStateMachine.Event.START, 1, now);
        assertThrows(IllegalStateException.class, () ->
                machine.transition(game, GameStateMachine.Event.START, 1, now));
    }
}
