package com.quizarena.game.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "player_answer", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"game_question_id", "game_participant_id"})
})
public class PlayerAnswer {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_question_id", nullable = false)
    private GameQuestion gameQuestion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_participant_id", nullable = false)
    private GameParticipant participant;

    @Column(name = "selected_option_id", nullable = false)
    private String selectedOptionId;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    protected PlayerAnswer() {
    }

    public PlayerAnswer(GameQuestion gameQuestion, GameParticipant participant,
                        String selectedOptionId, Instant submittedAt) {
        this.id = UUID.randomUUID().toString();
        this.gameQuestion = gameQuestion;
        this.participant = participant;
        this.selectedOptionId = selectedOptionId;
        this.submittedAt = submittedAt;
    }

    public GameQuestion getGameQuestion() {
        return gameQuestion;
    }

    public GameParticipant getParticipant() {
        return participant;
    }

    public String getSelectedOptionId() {
        return selectedOptionId;
    }
}
