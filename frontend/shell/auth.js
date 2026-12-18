const issuer = `${location.origin}/auth/realms/quizarena`;
const clientId = "quizarena-web";
const redirectUri = `${location.origin}/`;
let tokens;
let refresh;

function base64url(bytes) {
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function claims(token) {
  const encoded = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
  return JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(encoded), c => c.charCodeAt(0))));
}

async function exchange(parameters) {
  const response = await fetch(`${issuer}/protocol/openid-connect/token`, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ client_id: clientId, ...parameters }),
  });
  if (!response.ok) throw new Error("Session expired or login failed. Please sign in again.");
  tokens = await response.json();
  return tokens;
}

export async function initialize() {
  const query = new URLSearchParams(location.search);
  if (query.has("error")) {
    history.replaceState({}, "", "/");
    throw new Error("Sign-in was cancelled or rejected.");
  }
  if (query.has("code")) {
    const stored = JSON.parse(sessionStorage.getItem("arena-pkce") || "null");
    sessionStorage.removeItem("arena-pkce");
    history.replaceState({}, "", "/");
    if (!stored || query.get("state") !== stored.state) throw new Error("Invalid login state.");
    await exchange({
      grant_type: "authorization_code", code: query.get("code"),
      redirect_uri: redirectUri, code_verifier: stored.verifier,
    });
  }
  return tokens ? claims(tokens.access_token) : null;
}

export async function login() {
  const verifier = base64url(crypto.getRandomValues(new Uint8Array(48)));
  const state = base64url(crypto.getRandomValues(new Uint8Array(24)));
  const challenge = base64url(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier))));
  sessionStorage.setItem("arena-pkce", JSON.stringify({ verifier, state }));
  location.assign(`${issuer}/protocol/openid-connect/auth?${new URLSearchParams({
    client_id: clientId, redirect_uri: redirectUri, response_type: "code",
    scope: "openid profile", code_challenge_method: "S256", code_challenge: challenge, state,
  })}`);
}

export async function accessToken() {
  if (!tokens) throw new Error("Please sign in.");
  if (claims(tokens.access_token).exp * 1000 < Date.now() + 30_000) {
    if (!refresh) {
      refresh = exchange({ grant_type: "refresh_token", refresh_token: tokens.refresh_token })
        .finally(() => { refresh = null; });
    }
    await refresh;
  }
  return tokens.access_token;
}

export function logout() {
  sessionStorage.removeItem("arena-game");
  const idToken = tokens?.id_token;
  tokens = null;
  location.assign(`${issuer}/protocol/openid-connect/logout?${new URLSearchParams({
    client_id: clientId, post_logout_redirect_uri: redirectUri,
    ...(idToken ? { id_token_hint: idToken } : {}),
  })}`);
}
