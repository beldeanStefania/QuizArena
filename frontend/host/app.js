export async function mount(root, ctx) {
  const { api, escape: e, showError } = ctx;
  if (!ctx.user.realm_access?.roles?.includes("host")) {
    root.textContent = "A host account is required to create quizzes.";
    return;
  }
  root.innerHTML = `<h2>Host workspace</h2><div class="grid">
    <section><h3>Create a quiz</h3><form id="quiz-form">
      <label>Title<input name="title" required maxlength="200"></label>
      <label>Description<textarea name="description" maxlength="2000"></textarea></label>
      <button>Create quiz</button></form></section>
    <section><h3>All quizzes</h3><label>Quiz<select id="quizzes"></select></label>
      <button id="open-room" disabled>Open room</button>
      <label>Question duration (seconds)<input id="duration" type="number" min="5" max="600" value="20"></label>
      <p id="quiz-status" role="status"></p></section></div>
    <section><h3>Add a question to the selected quiz</h3>
      <p id="question-hint" class="muted" hidden></p><form id="question-form" hidden>
      <label>Question<input name="text" required maxlength="2000"></label>
      <div class="grid">${[0, 1, 2, 3].map(i => `<label>Option ${i + 1}
        <input name="option${i}" required maxlength="500">
        <input type="radio" name="correct" value="${i}" ${i === 0 ? "checked" : ""}> Correct answer</label>`).join("")}</div>
      <button>Add question</button></form></section><div id="room"></div>`;
  const select = root.querySelector("#quizzes");
  const status = root.querySelector("#quiz-status");
  const openRoom = root.querySelector("#open-room");
  const questionForm = root.querySelector("#question-form");
  const questionHint = root.querySelector("#question-hint");
  let quizzesById = new Map();
  let stopLive = () => {};
  let gameId;
  let disposed = false;

  const isOwner = quiz => Boolean(quiz && quiz.owner_id === ctx.user.sub);

  function updateQuizActions() {
    const quiz = quizzesById.get(select.value);
    const canEdit = isOwner(quiz);
    openRoom.disabled = !quiz;
    questionForm.hidden = !canEdit;
    questionHint.hidden = canEdit;
    questionHint.textContent = quiz
      ? "You can host this quiz, but only its owner can add questions."
      : "Create a quiz before adding questions.";
  }

  async function loadQuizzes(selected) {
    const quizzes = (await api("quizzes")).sort((a, b) => a.title.localeCompare(b.title) || a.id.localeCompare(b.id));
    quizzesById = new Map(quizzes.map(quiz => [quiz.id, quiz]));
    const titleCounts = new Map();
    for (const { title } of quizzes) titleCounts.set(title, (titleCounts.get(title) || 0) + 1);
    select.innerHTML = quizzes.map(({ id, title }) => {
      const label = titleCounts.get(title) > 1 ? `${title} (${id.slice(0, 8)})` : title;
      return `<option value="${e(id)}">${e(label)}</option>`;
    }).join("");
    if (quizzesById.has(selected)) select.value = selected;
    updateQuizActions();
  }
  select.onchange = () => {
    status.textContent = "";
    updateQuizActions();
  };
  root.querySelector("#quiz-form").onsubmit = async event => {
    event.preventDefault();
    const form = new FormData(event.target);
    try {
      const quiz = await api("quizzes", { method: "POST", body: {
        title: form.get("title"), description: form.get("description"), status: "DRAFT",
      } });
      await loadQuizzes(quiz.id);
      status.textContent = "Quiz created. Add at least one question before opening a room.";
      event.target.reset();
    } catch (problem) { showError(problem); }
  };
  questionForm.onsubmit = async event => {
    event.preventDefault();
    const form = new FormData(event.target);
    const quiz = quizzesById.get(select.value);
    try {
      if (!isOwner(quiz)) throw new Error("Select a quiz you own before adding questions.");
      await api(`quizzes/${quiz.id}/questions`, { method: "POST", body: {
        text: form.get("text"),
        options: [0, 1, 2, 3].map(i => ({ text: form.get(`option${i}`), is_correct: Number(form.get("correct")) === i })),
      } });
      event.target.reset();
      if (select.value === quiz.id) status.textContent = "Question added with four answer options.";
    } catch (problem) { showError(problem); }
  };

  async function renderRoom() {
    const game = await api(`games/${gameId}`);
    if (disposed) return;
    root.querySelector("#room").innerHTML = `<section><h3>Game room</h3>
      <div class="room-code">${e(game.room_code)}</div><p>Status: ${e(game.status)}</p>
      ${game.current_question ? `<h3>${e(game.current_question.text)}</h3>` : ""}
      <p class="timer" data-deadline="${e(game.question_deadline || "")}"></p>
      <ul>${game.participants.map(player => `<li>${e(player.display_name)}${player.score != null ? ` — ${player.score} points` : ""}</li>`).join("")}</ul>
      <button id="action" ${["QUESTION_ACTIVE", "FINISHED"].includes(game.status) ? "disabled" : ""}>
        ${game.status === "LOBBY" ? "Start game" : game.status === "QUESTION_CLOSED" ? "Show leaderboard" : "Next question / finish"}
      </button>
      ${game.status === "FINISHED" ? '<button id="results">View report</button>' : ""}</section>`;
    root.querySelector("#action").onclick = async () => {
      try {
        await api(`games/${gameId}/${game.status === "LOBBY" ? "start" : "advance"}`, { method: "POST" });
        await renderRoom();
      } catch (problem) { showError(problem); }
    };
    const results = root.querySelector("#results");
    if (results) results.onclick = () => ctx.navigate("results");
  }
  openRoom.onclick = async () => {
    try {
      const game = await api("games", { method: "POST", body: {
        quiz_id: select.value, question_duration_seconds: Number(root.querySelector("#duration").value),
      } });
      gameId = game.game_id;
      ctx.rememberGame(gameId);
      stopLive();
      stopLive = ctx.live(gameId, renderRoom);
      await renderRoom();
    } catch (problem) { showError(problem); }
  };
  const timer = setInterval(() => {
    const clock = root.querySelector("[data-deadline]");
    if (clock?.dataset.deadline) clock.textContent = `Time remaining: ${Math.max(0, Math.ceil((Date.parse(clock.dataset.deadline) - Date.now()) / 1000))}s`;
  }, 250);
  await loadQuizzes();
  if (ctx.gameId()) {
    gameId = ctx.gameId();
    try {
      const game = await api(`games/${gameId}`);
      if (game.host_id === ctx.user.sub) {
        stopLive = ctx.live(gameId, renderRoom);
        await renderRoom();
      }
    } catch (problem) { showError(problem); }
  }
  return () => { disposed = true; stopLive(); clearInterval(timer); };
}
