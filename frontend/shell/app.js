import { initialize, login, logout, accessToken } from "./auth.js";

const root = document.querySelector("#app");
const error = document.querySelector("#error");
let unmount = () => {};
let remotes;
let user;
let navigation = 0;

function showError(problem) {
  error.textContent = problem.message || String(problem);
  error.hidden = false;
}

async function api(path, options = {}) {
  const response = await fetch(`/api/${path}`, {
    ...options,
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${await accessToken()}` },
    ...(options.body ? { body: JSON.stringify(options.body) } : {}),
  });
  const text = await response.text();
  const body = text ? JSON.parse(text) : null;
  if (!response.ok) throw new Error(body?.detail || body?.error || `Request failed (${response.status})`);
  return body;
}

function live(gameId, update) {
  const abort = new AbortController();
  let stopped = false;
  const task = async () => {
    while (!stopped) {
      try {
        const response = await fetch(`/api/notifications/games/${encodeURIComponent(gameId)}/events`, {
          headers: { Authorization: `Bearer ${await accessToken()}` },
          signal: abort.signal,
        });
        if (!response.ok) throw new Error(`Live connection failed (${response.status})`);
        // Subscribe first, then reconcile: updates missed while offline are recovered from PostgreSQL.
        await update();
        const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
        let pending = "";
        while (!stopped) {
          const { value, done } = await reader.read();
          if (done) break;
          pending += value;
          let index;
          while ((index = pending.indexOf("\n\n")) !== -1) {
            const event = pending.slice(0, index);
            pending = pending.slice(index + 2);
            if (event.startsWith("event:game") || event.startsWith("event: game")) await update();
          }
        }
      } catch (problem) {
        if (!stopped) showError(problem);
      }
      if (!stopped) await new Promise(resolve => setTimeout(resolve, 1500));
    }
  };
  task();
  return () => { stopped = true; abort.abort(); };
}

async function navigate(name) {
  if (!user || !Object.hasOwn(remotes, name)) return;
  const current = ++navigation;
  unmount();
  unmount = () => {};
  error.hidden = true;
  const target = document.createElement("div");
  root.replaceChildren(target);
  try {
    const remote = await import(remotes[name]);
    const cleanup = await remote.mount(target, {
      api, live, user, showError, navigate,
      gameId: () => sessionStorage.getItem("arena-game"),
      rememberGame: id => sessionStorage.setItem("arena-game", id),
      // Text escaping is shared by contract; remote applications never interpolate raw user input.
      escape: value => String(value ?? "").replace(/[&<>"']/g, c => ({
        "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
      })[c]),
    }) || (() => {});
    if (current === navigation) unmount = cleanup;
    else cleanup();
  } catch (problem) {
    if (current === navigation) showError(problem);
  }
}

document.querySelectorAll("[data-app]").forEach(button => {
  button.onclick = () => navigate(button.dataset.app);
});
try {
  remotes = await (await fetch("/remotes.json")).json();
  user = await initialize();
  const account = document.querySelector("#account");
  if (!user) {
    root.innerHTML = `<section class="hero"><p class="eyebrow">KNOWLEDGE MEETS COMPETITION</p>
      <h1>One room.<br>Everyone plays.</h1><p>Create a quiz, invite your friends, and climb the live leaderboard.</p>
      <button id="login">Sign in to play</button>
      <p class="muted">Demo accounts: host, player1, player2. See the README for local passwords.</p></section>`;
    document.querySelector("#login").onclick = () => login().catch(showError);
  } else {
    const name = document.createElement("span");
    name.textContent = user.preferred_username;
    const button = document.createElement("button");
    button.textContent = "Sign out";
    button.onclick = logout;
    account.append(name, button);
    await navigate(user.realm_access?.roles?.includes("host") ? "host" : "player");
  }
} catch (problem) {
  showError(problem);
  root.innerHTML = '<button id="retry">Sign in again</button>';
  document.querySelector("#retry").onclick = () => login().catch(showError);
}
