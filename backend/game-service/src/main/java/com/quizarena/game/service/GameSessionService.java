package com.quizarena.game.service;

import com.quizarena.game.events.Outbox;
import com.quizarena.platform.Event;
import com.quizarena.platform.Rabbit;
import com.quizarena.game.client.QuizAnswerOptionResponse;
import com.quizarena.game.client.QuizQuestionResponse;
import com.quizarena.game.client.QuizServiceClient;
import com.quizarena.game.model.GameParticipant;
import com.quizarena.game.model.GameQuestion;
import com.quizarena.game.model.GameSession;
import com.quizarena.game.model.GameStatus;
import com.quizarena.game.model.PlayerAnswer;
import com.quizarena.game.repository.GameParticipantRepository;
import com.quizarena.game.repository.GameQuestionRepository;
import com.quizarena.game.repository.GameSessionRepository;
import com.quizarena.game.repository.PlayerAnswerRepository;
import com.quizarena.game.web.dto.CreateGameRequest;
import com.quizarena.game.web.dto.GameView;
import com.quizarena.game.web.dto.JoinGameRequest;
import com.quizarena.game.web.dto.OptionView;
import com.quizarena.game.web.dto.ParticipantView;
import com.quizarena.game.web.dto.QuestionView;
import com.quizarena.game.web.dto.SubmitAnswerRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class GameSessionService {
    private static final int DEFAULT_QUESTION_DURATION_SECONDS = 20;
    private static final int MAX_QUESTION_DURATION_SECONDS = 600;

    private final GameSessionRepository sessionRepository;
    private final GameQuestionRepository questionRepository;
    private final GameParticipantRepository participantRepository;
    private final PlayerAnswerRepository answerRepository;
    private final QuizServiceClient quizServiceClient;
    private final GameStateMachine stateMachine;
    private final Outbox outbox;

    public GameSessionService(GameSessionRepository sessionRepository,
                              GameQuestionRepository questionRepository,
                              GameParticipantRepository participantRepository,
                              PlayerAnswerRepository answerRepository,
                              QuizServiceClient quizServiceClient,
                              GameStateMachine stateMachine, Outbox outbox) {
        this.sessionRepository = sessionRepository;
        this.questionRepository = questionRepository;
        this.participantRepository = participantRepository;
        this.answerRepository = answerRepository;
        this.quizServiceClient = quizServiceClient;
        this.stateMachine = stateMachine;
        this.outbox = outbox;
    }

    @Transactional
    public GameView create(CreateGameRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }
        requireText(request.quizId(), "quiz_id");
        requireText(request.hostId(), "host_id");
        int duration = request.questionDurationSeconds() == null
                ? DEFAULT_QUESTION_DURATION_SECONDS
                : request.questionDurationSeconds();
        if (duration < 5 || duration > MAX_QUESTION_DURATION_SECONDS) {
            throw badRequest("question_duration_seconds must be between 5 and 600");
        }

        List<QuizQuestionResponse> sourceQuestions =
                quizServiceClient.getQuestionSnapshots(request.quizId());
        if (sourceQuestions.isEmpty()) {
            throw badRequest("The quiz must contain at least one question");
        }
        sourceQuestions.forEach(this::validateQuestion);

        String roomCode = newRoomCode();
        GameSession session = sessionRepository.save(new GameSession(
                request.quizId(), request.hostId(), roomCode, duration));

        List<GameQuestion> snapshots = new ArrayList<>();
        for (int i = 0; i < sourceQuestions.size(); i++) {
            snapshots.add(new GameQuestion(session, i, toSnapshot(sourceQuestions.get(i))));
        }
        questionRepository.saveAll(snapshots);
        changed(session, "GameCreated");
        return toView(session);
    }

    @Transactional
    public GameView get(String gameId) {
        GameSession session = lockSession(gameId);
        if (closeQuestionIfExpired(session, Instant.now())) {
            changed(session, "QuestionClosed");
        }
        return toView(session);
    }

    @Transactional
    public GameView getByRoomCode(String roomCode) {
        GameSession session = sessionRepository.findByRoomCode(normalizeRoomCode(roomCode))
                .orElseThrow(() -> notFound("Game room not found"));
        return get(session.getId());
    }

    @Transactional
    public GameView join(String gameId, JoinGameRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }
        requireText(request.playerId(), "player_id");
        requireText(request.displayName(), "display_name");
        GameSession session = lockSession(gameId);
        requireStatus(session, GameStatus.LOBBY);
        if (participantRepository.findBySession_IdAndPlayerId(gameId, request.playerId()).isPresent()) {
            throw conflict("This player has already joined the game");
        }

        participantRepository.save(new GameParticipant(session, request.playerId(), request.displayName()));
        changed(session, "PlayerJoined");
        return toView(session);
    }

    @Transactional
    public GameView start(String gameId, String hostId) {
        GameSession session = lockSession(gameId);
        requireHost(session, hostId);
        List<GameQuestion> questions = questionsFor(session);
        if (participantRepository.countBySession_Id(gameId) == 0) {
            throw conflict("At least one player must join before the game starts");
        }
        transition(session, GameStateMachine.Event.START, questions.size(), Instant.now());
        changed(session, "QuestionStarted");
        return toView(session);
    }

    @Transactional
    public GameView submitAnswer(String gameId, SubmitAnswerRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }
        requireText(request.playerId(), "player_id");
        requireText(request.answerOptionId(), "answer_option_id");
        GameSession session = lockSession(gameId);
        if (session.getQuestionDeadline() != null
                && !Instant.now().isBefore(session.getQuestionDeadline())) {
            throw conflict("The answer deadline has passed");
        }
        requireStatus(session, GameStatus.QUESTION_ACTIVE);

        GameParticipant participant = participantRepository
                .findBySession_IdAndPlayerId(gameId, request.playerId())
                .orElseThrow(() -> badRequest("Player has not joined this game"));
        GameQuestion question = currentQuestion(session);
        if (answerRepository.findByGameQuestion_IdAndParticipant_Id(
                question.getId(), participant.getId()).isPresent()) {
            throw conflict("This player has already answered the current question");
        }
        if (!containsOption(question, request.answerOptionId())) {
            throw badRequest("The selected answer option does not belong to the current question");
        }

        answerRepository.save(new PlayerAnswer(question, participant, request.answerOptionId(), Instant.now()));
        outbox.add("kafka", Event.of("AnswerAccepted", gameId, Map.of(
                "playerId", request.playerId(), "questionId", question.getId(),
                "selectedOptionId", request.answerOptionId())));
        return toView(session);
    }

    @Transactional
    public GameView advance(String gameId, String hostId) {
        GameSession session = lockSession(gameId);
        requireHost(session, hostId);
        if (closeQuestionIfExpired(session, Instant.now())) {
            changed(session, "QuestionClosed");
        }
        List<GameQuestion> questions = questionsFor(session);

        if (session.getStatus() == GameStatus.QUESTION_CLOSED && !currentQuestion(session).isScored()) {
            throw conflict("Scoring is still in progress; try again shortly");
        }
        GameStateMachine.Event event = switch (session.getStatus()) {
            case QUESTION_CLOSED -> GameStateMachine.Event.SHOW_LEADERBOARD;
            case LEADERBOARD -> GameStateMachine.Event.CONTINUE;
            default -> throw conflict("The game cannot be advanced from " + session.getStatus());
        };
        transition(session, event, questions.size(), Instant.now());
        changed(session, session.getStatus() == GameStatus.FINISHED ? "GameFinished" : "GameAdvanced");
        return toView(session);
    }

    private boolean closeQuestionIfExpired(GameSession session, Instant now) {
        if (session.getStatus() == GameStatus.QUESTION_ACTIVE
                && session.getQuestionDeadline() != null
                && !now.isBefore(session.getQuestionDeadline())) {
            List<GameQuestion> questions = questionsFor(session);
            transition(session, GameStateMachine.Event.DEADLINE_REACHED, questions.size(), now);
            outbox.add(Rabbit.SCORES, Event.of("ScoreQuestion", session.getId(),
                    Map.of("questionId", currentQuestion(session).getId())));
            return true;
        }
        return false;
    }

    @Transactional
    public void scoreQuestion(String gameId, String questionId) {
        GameSession session = lockSession(gameId);
        GameQuestion question = questionRepository.findById(questionId)
                .orElseThrow(() -> new IllegalArgumentException("Question not found"));
        if (!question.getSession().getId().equals(gameId)) {
            throw new IllegalArgumentException("Question belongs to a different game");
        }
        if (question.isScored()) {
            return;
        }
        if (question.getSequenceNumber() != session.getCurrentQuestionIndex()
                || session.getStatus() != GameStatus.QUESTION_CLOSED) {
            throw new IllegalStateException("Question is not ready for scoring");
        }
        List<String> correctOptionIds = correctOptionIds(question);
        for (PlayerAnswer answer : answerRepository.findByGameQuestion_Id(question.getId())) {
            if (correctOptionIds.contains(answer.getSelectedOptionId())) {
                answer.getParticipant().addPoint();
            }
        }
        question.markScored();
        changed(session, "QuestionScored");
    }

    @Transactional(readOnly = true)
    public void requireMember(String gameId, String userId) {
        GameSession session = sessionRepository.findById(gameId)
                .orElseThrow(() -> notFound("Game not found"));
        if (!session.getHostId().equals(userId)
                && participantRepository.findBySession_IdAndPlayerId(gameId, userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Join this game first");
        }
    }

    private void changed(GameSession session, String type) {
        Event event = Event.of(type, session.getId(), toView(session));
        outbox.add("kafka", event);
        outbox.add(Rabbit.NOTIFICATIONS, event);
    }

    private void transition(GameSession session, GameStateMachine.Event event,
                            int questionCount, Instant now) {
        try {
            stateMachine.transition(session, event, questionCount, now);
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage());
        }
    }

    private GameSession lockSession(String gameId) {
        return sessionRepository.findByIdForUpdate(gameId)
                .orElseThrow(() -> notFound("Game not found: " + gameId));
    }

    private List<GameQuestion> questionsFor(GameSession session) {
        return questionRepository.findBySession_IdOrderBySequenceNumberAsc(session.getId());
    }

    private GameQuestion currentQuestion(GameSession session) {
        if (session.getCurrentQuestionIndex() == null) {
            throw conflict("The game has not started");
        }
        return questionRepository.findBySession_IdAndSequenceNumber(
                        session.getId(), session.getCurrentQuestionIndex())
                .orElseThrow(() -> new IllegalStateException("Current game question is missing"));
    }

    private GameView toView(GameSession session) {
        boolean revealAnswers = session.getStatus() == GameStatus.QUESTION_CLOSED
                || session.getStatus() == GameStatus.LEADERBOARD
                || session.getStatus() == GameStatus.FINISHED;
        boolean revealScores = session.getStatus() == GameStatus.LEADERBOARD
                || session.getStatus() == GameStatus.FINISHED;

        QuestionView currentQuestionView = null;
        if (session.getCurrentQuestionIndex() != null) {
            currentQuestionView = toQuestionView(currentQuestion(session), revealAnswers);
        }

        List<ParticipantView> participants = participantRepository
                .findBySession_IdOrderByScoreDescDisplayNameAsc(session.getId())
                .stream()
                .map(participant -> new ParticipantView(
                        participant.getId(),
                        participant.getPlayerId(),
                        participant.getDisplayName(),
                        revealScores ? participant.getScore() : null))
                .toList();

        return new GameView(
                session.getId(),
                session.getRoomCode(),
                session.getQuizId(),
                session.getHostId(),
                session.getStatus(),
                session.getCurrentQuestionIndex(),
                session.getQuestionDeadline() == null ? null : session.getQuestionDeadline().toString(),
                currentQuestionView,
                participants);
    }

    private QuestionView toQuestionView(GameQuestion question, boolean revealAnswers) {
        Map<String, Object> snapshot = question.getSnapshot();
        List<Map<?, ?>> options = snapshotOptions(question);
        List<OptionView> optionViews = options.stream()
                .map(option -> new OptionView(
                        (String) option.get("id"),
                        (String) option.get("text")))
                .toList();
        List<String> correctOptionIds = revealAnswers
                ? correctOptionIds(question)
                : null;
        return new QuestionView(
                (String) snapshot.get("source_question_id"),
                (String) snapshot.get("text"),
                optionViews,
                correctOptionIds);
    }

    private List<String> correctOptionIds(GameQuestion question) {
        return snapshotOptions(question).stream()
                .filter(option -> Boolean.TRUE.equals(option.get("is_correct")))
                .map(option -> (String) option.get("id"))
                .toList();
    }

    private boolean containsOption(GameQuestion question, String optionId) {
        return snapshotOptions(question).stream()
                .anyMatch(option -> optionId.equals(option.get("id")));
    }

    private List<Map<?, ?>> snapshotOptions(GameQuestion question) {
        Object value = question.getSnapshot().get("options");
        if (!(value instanceof List<?> options)) {
            throw new IllegalStateException("Game question snapshot has invalid options");
        }
        List<Map<?, ?>> result = new ArrayList<>();
        for (Object option : options) {
            if (option instanceof Map<?, ?> optionMap) {
                result.add(optionMap);
            }
        }
        return result;
    }

    private Map<String, Object> toSnapshot(QuizQuestionResponse question) {
        List<Map<String, Object>> options = question.options().stream()
                .map(option -> {
                    Map<String, Object> snapshotOption = new LinkedHashMap<>();
                    snapshotOption.put("id", option.optionId());
                    snapshotOption.put("text", option.text());
                    snapshotOption.put("is_correct", option.correct());
                    return snapshotOption;
                })
                .toList();

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("source_question_id", question.questionId());
        snapshot.put("text", question.text());
        snapshot.put("options", options);
        return snapshot;
    }

    private void validateQuestion(QuizQuestionResponse question) {
        if (question == null || isBlank(question.questionId()) || isBlank(question.text())
                || question.options() == null || question.options().size() != 4) {
            throw badRequest("Every quiz question must have text and exactly four answer options");
        }
        if (question.options().stream().anyMatch(option -> option == null
                || isBlank(option.optionId()) || isBlank(option.text()))) {
            throw badRequest("Every answer option must have an ID and text");
        }
        if (question.options().stream().filter(QuizAnswerOptionResponse::correct).count() != 1) {
            throw badRequest("Every quiz question must have exactly one correct answer");
        }
    }

    private String newRoomCode() {
        String roomCode;
        do {
            roomCode = UUID.randomUUID().toString().replace("-", "")
                    .substring(0, 8).toUpperCase(Locale.ROOT);
        } while (sessionRepository.existsByRoomCode(roomCode));
        return roomCode;
    }

    private String normalizeRoomCode(String roomCode) {
        requireText(roomCode, "room_code");
        return roomCode.toUpperCase(Locale.ROOT);
    }

    private void requireHost(GameSession session, String hostId) {
        requireText(hostId, "host_id");
        if (!session.getHostId().equals(hostId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the game host can do this");
        }
    }

    private void requireStatus(GameSession session, GameStatus expected) {
        if (session.getStatus() != expected) {
            throw conflict("Expected game status " + expected + " but was " + session.getStatus());
        }
    }

    private void requireText(String value, String field) {
        if (isBlank(value)) {
            throw badRequest(field + " must not be blank");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
