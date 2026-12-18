package com.quizarena.game.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "game_question", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"game_session_id", "sequence_number"})
})
public class GameQuestion {
    @Id
    private String id;

    @Column(nullable = false)
    private boolean scored;

    public boolean isScored() {
        return scored;
    }

    public void markScored() {
        scored = true;
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_session_id", nullable = false)
    private GameSession session;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> snapshot;

    protected GameQuestion() {
    }

    public GameQuestion(GameSession session, int sequenceNumber, Map<String, Object> snapshot) {
        this.id = UUID.randomUUID().toString();
        this.session = session;
        this.sequenceNumber = sequenceNumber;
        this.snapshot = Map.copyOf(snapshot);
    }

    public String getId() {
        return id;
    }

    public GameSession getSession() {
        return session;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public Map<String, Object> getSnapshot() {
        return snapshot;
    }
}
