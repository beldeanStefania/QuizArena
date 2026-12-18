package com.quizarena.game.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@Entity
@Table(name = "game_participant", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"game_session_id", "player_id"})
})
public class GameParticipant {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_session_id", nullable = false)
    private GameSession session;

    @Column(name = "player_id", nullable = false)
    private String playerId;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(nullable = false)
    private int score;

    protected GameParticipant() {
    }

    public GameParticipant(GameSession session, String playerId, String displayName) {
        this.id = UUID.randomUUID().toString();
        this.session = session;
        this.playerId = playerId;
        this.displayName = displayName;
    }

    public String getId() {
        return id;
    }

    public GameSession getSession() {
        return session;
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getScore() {
        return score;
    }

    public void addPoint() {
        score++;
    }
}
