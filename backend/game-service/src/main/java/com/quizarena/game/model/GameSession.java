package com.quizarena.game.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_session", uniqueConstraints = @UniqueConstraint(columnNames = "room_code"))
public class GameSession {
    @Id
    private String id;

    @Column(name = "room_code", nullable = false, unique = true, length = 8)
    private String roomCode;

    @Column(name = "quiz_id", nullable = false)
    private String quizId;

    @Column(name = "host_id", nullable = false)
    private String hostId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private GameStatus status;

    @Column(name = "current_question_index")
    private Integer currentQuestionIndex;

    @Column(name = "question_deadline")
    private Instant questionDeadline;

    @Column(name = "question_duration_seconds", nullable = false)
    private int questionDurationSeconds;

    @Version
    private long version;

    protected GameSession() {
    }

    public GameSession(String quizId, String hostId, String roomCode, int questionDurationSeconds) {
        this.id = UUID.randomUUID().toString();
        this.quizId = quizId;
        this.hostId = hostId;
        this.roomCode = roomCode;
        this.status = GameStatus.LOBBY;
        this.questionDurationSeconds = questionDurationSeconds;
    }

    public String getId() {
        return id;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public String getQuizId() {
        return quizId;
    }

    public String getHostId() {
        return hostId;
    }

    public GameStatus getStatus() {
        return status;
    }

    public Integer getCurrentQuestionIndex() {
        return currentQuestionIndex;
    }

    public Instant getQuestionDeadline() {
        return questionDeadline;
    }

    public int getQuestionDurationSeconds() {
        return questionDurationSeconds;
    }

    public void startFirstQuestion(Instant now) {
        currentQuestionIndex = 0;
        activateQuestion(now);
    }

    public void activateNextQuestion(Instant now) {
        currentQuestionIndex++;
        activateQuestion(now);
    }

    public void closeQuestion() {
        status = GameStatus.QUESTION_CLOSED;
    }

    public void showLeaderboard() {
        status = GameStatus.LEADERBOARD;
    }

    public void finish() {
        status = GameStatus.FINISHED;
        questionDeadline = null;
    }

    private void activateQuestion(Instant now) {
        status = GameStatus.QUESTION_ACTIVE;
        questionDeadline = now.plusSeconds(questionDurationSeconds);
    }
}
