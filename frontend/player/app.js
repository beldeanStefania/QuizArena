export async function mount(root, ctx) {
  const { api, escape: e, showError } = ctx;
  root.innerHTML = `<section><h2>Join the arena</h2><form id="join">
    <label>Room code<input name="code" required maxlength="8" autocomplete="off"></label>
    <label>Display name<input name="name" required maxlength="60"></label>
    <button>Join game</button></form></section><div id="game"></div>`;
  let gameId;
  let submittedQuestion;
  let stopLive = () => {};
  let disposed = false;

  async function render() {
    const game = await api(`games/${gameId}`);
    if (disposed) return;
    const question = game.current_question;
    const submitted = submittedQuestion === question?.question_id;
    root.querySelector("#game").innerHTML = `<section>
      <div class="row"><h2>Room ${e(game.room_code)}</h2><span>${e(game.status)}</span></div>
      ${question ? `<h3>${e(question.text)}</h3><p class="timer" data-deadline="${e(game.question_deadline || "")}"></p>
        <div class="grid options">${question.options.map(option => `<button data-option="${e(option.option_id)}"
          class="${question.correct_option_ids?.includes(option.option_id) ? "correct" : ""}"
          ${game.status !== "QUESTION_ACTIVE" || submitted ? "disabled" : ""}>${e(option.text)}</button>`).join("")}</div>
        <p>${submitted ? "Answer submitted. Waiting for the next question." : ""}</p>`
        : "<p>Waiting for the host to start...</p>"}
      <h3>Players${game.status === "LEADERBOARD" || game.status === "FINISHED" ? " / leaderboard" : ""}</h3>
      <ol>${game.participants.map(player => `<li>${e(player.display_name)}${player.score != null ? ` — ${player.score} points` : ""}</li>`).join("")}</ol>
      ${game.status === "FINISHED" ? '<button id="report">View post-game report</button>' : ""}</section>`;
    root.querySelectorAll("[data-option]").forEach(button => {
      button.onclick = async () => {
        root.querySelectorAll("[data-option]").forEach(option => { option.disabled = true; });
        try {
          await api(`games/${gameId}/answers`, { method: "POST", body: { answer_option_id: button.dataset.option } });
          submittedQuestion = question.question_id;
          await render();
        } catch (problem) { showError(problem); await render(); }
      };
    });
    const report = root.querySelector("#report");
    if (report) report.onclick = () => ctx.navigate("results");
  }
  root.querySelector("#join").onsubmit = async event => {
    event.preventDefault();
    const form = new FormData(event.target);
    try {
      const game = await api(`games/rooms/${encodeURIComponent(form.get("code").trim())}/participants`, {
        method: "POST", body: { display_name: form.get("name") },
      });
      gameId = game.game_id;
      ctx.rememberGame(gameId);
      stopLive();
      stopLive = ctx.live(gameId, render);
      await render();
    } catch (problem) { showError(problem); }
  };
  const timer = setInterval(() => {
    const clock = root.querySelector("[data-deadline]");
    if (clock?.dataset.deadline) clock.textContent = `${Math.max(0, Math.ceil((Date.parse(clock.dataset.deadline) - Date.now()) / 1000))}s remaining`;
  }, 250);
  if (ctx.gameId()) {
    gameId = ctx.gameId();
    try {
      await render();
      stopLive = ctx.live(gameId, render);
    } catch (problem) { showError(problem); }
  }
  return () => { disposed = true; stopLive(); clearInterval(timer); };
}
