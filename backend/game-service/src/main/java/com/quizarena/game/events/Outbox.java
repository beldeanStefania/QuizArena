package com.quizarena.game.events;

import com.quizarena.platform.Event;
import com.quizarena.platform.Json;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;

@Component
public class Outbox {
    private final JdbcTemplate jdbc;

    public Outbox(DataSource dataSource) {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS arena_outbox (
                    id BIGSERIAL PRIMARY KEY,
                    destination VARCHAR(32) NOT NULL,
                    message TEXT NOT NULL
                )
                """);
    }

    public void add(String destination, Event event) {
        jdbc.update("INSERT INTO arena_outbox(destination, message) VALUES (?, ?)",
                destination, Json.write(event));
    }
}
