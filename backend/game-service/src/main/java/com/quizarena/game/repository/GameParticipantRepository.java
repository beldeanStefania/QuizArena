package com.quizarena.game.repository;

import com.quizarena.game.model.GameParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GameParticipantRepository extends JpaRepository<GameParticipant, String> {
    List<GameParticipant> findBySession_IdOrderByScoreDescDisplayNameAsc(String sessionId);

    Optional<GameParticipant> findBySession_IdAndPlayerId(String sessionId, String playerId);

    long countBySession_Id(String sessionId);
}
