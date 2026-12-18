package com.quizarena.game.events;

import com.quizarena.game.model.GameStatus;
import com.quizarena.game.repository.GameSessionRepository;
import com.quizarena.game.service.GameSessionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class DeadlineWorker {
    private static final Logger LOG = Logger.getLogger(DeadlineWorker.class.getName());
    private final GameSessionRepository sessions;
    private final GameSessionService games;

    public DeadlineWorker(GameSessionRepository sessions, GameSessionService games) {
        this.sessions = sessions;
        this.games = games;
    }

    @Scheduled(fixedDelay = 500)
    public void expire() {
        for (var session : sessions.findByStatus(GameStatus.QUESTION_ACTIVE)) {
            try {
                games.get(session.getId());
            } catch (RuntimeException exception) {
                LOG.log(Level.WARNING, "Deadline processing failed for " + session.getId(), exception);
            }
        }
    }
}
