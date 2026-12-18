package com.quizarena.game.repository;

import com.quizarena.game.model.PlayerAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlayerAnswerRepository extends JpaRepository<PlayerAnswer, String> {
    List<PlayerAnswer> findByGameQuestion_Id(String gameQuestionId);

    Optional<PlayerAnswer> findByGameQuestion_IdAndParticipant_Id(String gameQuestionId, String participantId);
}
