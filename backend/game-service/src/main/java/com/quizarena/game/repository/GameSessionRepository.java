package com.quizarena.game.repository;

import com.quizarena.game.model.GameSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface GameSessionRepository extends JpaRepository<GameSession, String> {
    java.util.List<GameSession> findByStatus(com.quizarena.game.model.GameStatus status);
    boolean existsByRoomCode(String roomCode);
    Optional<GameSession> findByRoomCode(String roomCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from GameSession session where session.id = :id")
    Optional<GameSession> findByIdForUpdate(@Param("id") String id);
}
