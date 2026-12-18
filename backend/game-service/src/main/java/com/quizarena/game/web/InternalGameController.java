package com.quizarena.game.web;

import com.quizarena.game.service.GameSessionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class InternalGameController {
    private final GameSessionService games;

    public InternalGameController(GameSessionService games) {
        this.games = games;
    }

    @GetMapping("/internal/games/{gameId}/membership")
    public Map<String, Boolean> membership(@PathVariable String gameId, @RequestParam String userId) {
        games.requireMember(gameId, userId);
        return Map.of("member", true);
    }
}
