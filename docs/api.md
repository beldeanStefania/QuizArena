# REST and event contracts

Public API base: `http://localhost:8080/api`. Every call requires
`Authorization: Bearer <Keycloak access token>`. Requests and responses use JSON.
The gateway preserves upstream status codes. Invalid input returns 400, unauthenticated
requests 401, denied access 403, missing resources 404, illegal game transitions 409.
Identity is taken from the token subject, never a caller-provided `owner_id`, `host_id`
or `player_id`.

| Method | Path after `/api` | Purpose |
|---|---|---|
| GET | `/quizzes` | List quizzes (metadata; not answer keys) |
| GET | `/quizzes/{id}` | Quiz metadata |
| POST | `/quizzes` | Host creates own quiz |
| PUT | `/quizzes/{id}` | Owner updates own quiz |
| DELETE | `/quizzes/{id}` | Owner removes source quiz/questions/options |
| POST | `/quizzes/{id}/questions` | Owner adds a question and four options atomically |
| POST | `/games` | Host creates a room from any quiz with at least one question; saves immutable snapshots and returns 201 |
| GET | `/games/rooms/{code}` | Resolve room code; only lobby metadata is public to authenticated users |
| POST | `/games/rooms/{code}/participants` | Join lobby |
| POST | `/games/{id}/participants` | Join lobby by game ID |
| GET | `/games/{id}` | Host/member gets authoritative game state |
| POST | `/games/{id}/start` | Host starts first question |
| POST | `/games/{id}/answers` | Member submits current-question answer once |
| POST | `/games/{id}/advance` | Host shows leaderboard or continues/finishes |
| GET | `/notifications/games/{id}/events` | Host/member authenticated SSE stream |
| GET | `/analytics/games/{id}` | Host/member event counts |
| GET | `/analytics/games/{id}/report` | Host/member Lambda report; 202 pending, 200 ready, 503 failed |

Create quiz:

```json
{"title":"Web basics","description":"A short demo","status":"DRAFT"}
```

Add a question:

```json
{
  "text":"Which protocol encrypts web traffic?",
  "options":[
    {"text":"HTTP","is_correct":false},
    {"text":"HTTPS","is_correct":true},
    {"text":"FTP","is_correct":false},
    {"text":"SMTP","is_correct":false}
  ]
}
```

Create room: `{"quiz_id":"<uuid>","question_duration_seconds":20}`.
Duration must be between 5 and 600 seconds. Join: `{"display_name":"Alice"}`.
Answer: `{"answer_option_id":"<option uuid>"}`.
Start/advance require no body. A player must join before the host can start.
Correct option IDs are omitted from game state while a question is active.

SSE uses named `connected`, `heartbeat`, and `game` events. A `game` event contains:

```json
{
  "eventId":"<uuid>",
  "type":"QuestionStarted",
  "gameId":"<uuid>",
  "data":{"game_id":"<uuid>","status":"QUESTION_ACTIVE"}
}
```

`data` is the current public game view; fetch `/games/{id}` to reconcile. The actual
view includes room/quiz/host IDs, current question/options/deadline when relevant, and
participants. Correct IDs and scores are revealed only at their intended lifecycle stage.
Bearer tokens are sent in headers, never query strings. The browser uses fetch streaming,
not native `EventSource`, to allow the Authorization header.

Internal endpoints are not routed by the gateway and require `X-Internal-Service-Token`:
`GET /internal/quizzes/{id}/questions` (includes answer keys),
`GET /internal/games/{id}/membership?userId=...`.
Never expose internal container ports publicly.

Kafka topic `arena.events` carries the same event envelope. Lifecycle event types:
`GameCreated`, `PlayerJoined`, `QuestionStarted`, `QuestionClosed`, `QuestionScored`,
`GameAdvanced`, `GameFinished`. `AnswerAccepted` contains only answer/player/question
identifiers, not public quiz answer keys. All events are keyed by game ID.
RabbitMQ `arena.scores` carries `ScoreQuestion` with a `questionId`; `arena.notifications`
carries lifecycle events for live delivery. Scoring one point per correct answer is
authoritative in the Game Service, not in analytics or the browser.
