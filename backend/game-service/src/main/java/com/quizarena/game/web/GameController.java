package com.quizarena.game.web;

import com.quizarena.game.service.GameSessionService;
import com.quizarena.game.web.dto.CreateGameRequest;
import com.quizarena.game.web.dto.GameView;
import com.quizarena.game.web.dto.HostActionRequest;
import com.quizarena.game.web.dto.JoinGameRequest;
import com.quizarena.game.web.dto.SubmitAnswerRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.security.Principal;

@RestController
public class GameController {
    private final GameSessionService gameSessionService;

    public GameController(GameSessionService gameSessionService) {
        this.gameSessionService = gameSessionService;
    }

    @PostMapping("/api/games")
    @ResponseStatus(HttpStatus.CREATED)
    public GameView create(@RequestBody CreateGameRequest request, Principal user) {
        return gameSessionService.create(new CreateGameRequest(
                request.quizId(), user.getName(), request.questionDurationSeconds()));
    }

    @GetMapping("/api/games/{gameId}")
    public GameView get(@PathVariable("gameId") String gameId, Principal user) {
        gameSessionService.requireMember(gameId, user.getName());
        return gameSessionService.get(gameId);
    }

    @GetMapping("/api/games/rooms/{roomCode}")
    public GameView getByRoomCode(@PathVariable("roomCode") String roomCode, Principal user) {
        GameView game = gameSessionService.getByRoomCode(roomCode);
        if (game.status() != com.quizarena.game.model.GameStatus.LOBBY) {
            gameSessionService.requireMember(game.gameId(), user.getName());
        }
        return game;
    }

    @PostMapping("/api/games/{gameId}/participants")
    public GameView join(@PathVariable("gameId") String gameId, @RequestBody JoinGameRequest request, Principal user) {
        return gameSessionService.join(gameId, new JoinGameRequest(user.getName(), request.displayName()));
    }

    @PostMapping("/api/games/rooms/{roomCode}/participants")
    public GameView joinByRoomCode(@PathVariable("roomCode") String roomCode,
                                   @RequestBody JoinGameRequest request, Principal user) {
        GameView game = gameSessionService.getByRoomCode(roomCode);
        return gameSessionService.join(game.gameId(), new JoinGameRequest(user.getName(), request.displayName()));
    }

    @PostMapping("/api/games/{gameId}/start")
    public GameView start(@PathVariable("gameId") String gameId, Principal user) {
        return gameSessionService.start(gameId, user.getName());
    }

    @PostMapping("/api/games/{gameId}/answers")
    public GameView submitAnswer(@PathVariable("gameId") String gameId, @RequestBody SubmitAnswerRequest request, Principal user) {
        return gameSessionService.submitAnswer(gameId,
                new SubmitAnswerRequest(user.getName(), request.answerOptionId()));
    }

    @PostMapping("/api/games/{gameId}/advance")
    public GameView advance(@PathVariable("gameId") String gameId, Principal user) {
        return gameSessionService.advance(gameId, user.getName());
    }
}
