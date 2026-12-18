package com.quizarena.analytics;

import com.quizarena.platform.Json;
import com.quizarena.platform.Membership;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
public class AnalyticsController {
    private final JdbcTemplate jdbc;
    private final Membership membership = new Membership();

    public AnalyticsController(JdbcTemplate jdbc, AnalyticsStore store) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/analytics/games/{gameId}")
    public Map<String, Object> stats(@PathVariable String gameId, Principal user) {
        membership.require(gameId, user.getName());
        List<Map<String, Object>> counts = jdbc.queryForList(
                "SELECT type, COUNT(*) AS count FROM consumed_event WHERE game_id = ? GROUP BY type", gameId);
        return Map.of("game_id", gameId, "events", counts);
    }

    @GetMapping("/api/analytics/games/{gameId}/report")
    public ResponseEntity<?> report(@PathVariable String gameId, Principal user) {
        membership.require(gameId, user.getName());
        var rows = jdbc.queryForList("SELECT report, attempts, error FROM game_report WHERE game_id = ?", gameId);
        if (rows.isEmpty()) {
            return ResponseEntity.accepted().body(Map.of("status", "WAITING_FOR_GAME_FINISH"));
        }
        var row = rows.getFirst();
        if (row.get("report") != null) {
            return ResponseEntity.ok(Json.read(row.get("report").toString()));
        }
        boolean failed = ((Number) row.get("attempts")).intValue() >= 5;
        return ResponseEntity.status(failed ? 503 : 202).body(Map.of(
                "status", failed ? "FAILED" : "GENERATING",
                "attempts", row.get("attempts"),
                "error", row.get("error") == null ? "" : row.get("error")));
    }
}
