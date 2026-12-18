package com.quizarena.analytics;

import com.quizarena.platform.Event;
import com.quizarena.platform.Json;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class AnalyticsStore {
    private final JdbcTemplate jdbc;

    public AnalyticsStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS consumed_event (
                    event_id VARCHAR(64) PRIMARY KEY,
                    game_id VARCHAR(64) NOT NULL,
                    type VARCHAR(64) NOT NULL,
                    payload TEXT NOT NULL
                )
                """);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS game_report (
                    game_id VARCHAR(64) PRIMARY KEY,
                    summary TEXT NOT NULL,
                    report TEXT,
                    attempts INTEGER NOT NULL DEFAULT 0,
                    error TEXT
                )
                """);
    }

    public void accept(Event event) {
        int inserted = jdbc.update("""
                INSERT INTO consumed_event(event_id, game_id, type, payload) VALUES (?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """, event.eventId(), event.gameId(), event.type(), Json.write(event));
        if (inserted > 0 && event.type().equals("GameFinished")) {
            jdbc.update("INSERT INTO game_report(game_id, summary) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    event.gameId(), Json.write(event.data()));
        }
    }
}
