package com.quizarena.game.repository;

import com.quizarena.game.model.GameQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GameQuestionRepository extends JpaRepository<GameQuestion, String> {
    List<GameQuestion> findBySession_IdOrderBySequenceNumberAsc(String sessionId);

    Optional<GameQuestion> findBySession_IdAndSequenceNumber(String sessionId, int sequenceNumber);
}
