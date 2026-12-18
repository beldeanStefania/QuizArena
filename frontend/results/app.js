export async function mount(root, ctx) {
  const { api, escape: e, showError } = ctx;
  root.innerHTML = `<section><h2>Post-game report</h2><form id="lookup">
    <label>Game ID<input name="game" required value="${e(ctx.gameId() || "")}"></label>
    <button>Load report</button></form></section><div id="report"></div>`;
  let active = true;
  let gameId = ctx.gameId();
  let timer;
  async function load() {
    if (!gameId || !active) return;
    clearTimeout(timer);
    try {
      const [report, stats] = await Promise.all([
        api(`analytics/games/${encodeURIComponent(gameId)}/report`),
        api(`analytics/games/${encodeURIComponent(gameId)}`),
      ]);
      if (!active) return;
      root.querySelector("#report").innerHTML = `<section>
        ${report.leaderboard ? `<h3>Room ${e(report.room_code)}</h3>
          <p>${report.player_count} players · ${report.question_count} questions</p>
          <table><thead><tr><th>Rank</th><th>Player</th><th>Score</th></tr></thead><tbody>
          ${report.leaderboard.map(player => `<tr><td>${player.rank}</td><td>${e(player.display_name)}</td><td>${player.score}</td></tr>`).join("")}
          </tbody></table><p class="muted">${e(report.generated_by)}</p><button id="download">Download JSON report</button>`
          : `<p role="status">${e(report.status)}${report.error ? `: ${e(report.error)}` : ""}</p>`}
        <h3>Kafka event analytics</h3><ul>${stats.events.map(event => `<li>${e(event.type)}: ${event.count}</li>`).join("")}</ul></section>`;
      const download = root.querySelector("#download");
      if (download) download.onclick = () => {
        const url = URL.createObjectURL(new Blob([JSON.stringify(report, null, 2)], { type: "application/json" }));
        const link = document.createElement("a");
        link.href = url; link.download = `quizarena-${gameId}.json`; link.click();
        URL.revokeObjectURL(url);
      };
      if (!report.leaderboard) timer = setTimeout(load, 3000);
    } catch (problem) { if (active) showError(problem); }
  }
  root.querySelector("#lookup").onsubmit = event => {
    event.preventDefault();
    gameId = new FormData(event.target).get("game").trim();
    load();
  };
  await load();
  return () => { active = false; clearTimeout(timer); };
}
