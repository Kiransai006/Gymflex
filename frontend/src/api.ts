import type { User } from "./types";

export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) { super(message); }
}

// The access token lives only in memory, so injected scripts cannot read it from storage.
let accessToken: string | null = null;
let refreshing: Promise<User | null> | null = null;
let onSessionLost: () => void = () => {};

export const setSessionLostHandler = (handler: () => void) => { onSessionLost = handler; };
export const setAccessToken = (token: string | null) => { accessToken = token; };

/** Single-flight: two parallel refreshes would look like token theft to the server and end the session. */
export function refreshSession(): Promise<User | null> {
  refreshing ??= (async () => {
    try {
      const res = await fetch("/api/auth/refresh", { method: "POST", headers: { "X-Requested-With": "gymflex" } });
      if (!res.ok) { accessToken = null; return null; }
      const body = await res.json();
      accessToken = body.accessToken;
      return body.user as User;
    } catch {
      return null;
    } finally {
      queueMicrotask(() => { refreshing = null; });
    }
  })();
  return refreshing;
}

export async function api<T>(path: string, options: { method?: string; body?: unknown; key?: string } = {}): Promise<T> {
  const send = () => {
    const headers: Record<string, string> = { "X-Requested-With": "gymflex" };
    // Never attach a token to these: an expired one would make the server reject login or logout.
    const anonymous = /^\/api\/auth\/(login|register|refresh|logout)$/.test(path);
    if (accessToken && !anonymous) headers.Authorization = `Bearer ${accessToken}`;
    if (options.body !== undefined) headers["Content-Type"] = "application/json";
    if (options.key) headers["Idempotency-Key"] = options.key;
    return fetch(path, {
      method: options.method ?? "GET", headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  };
  let res: Response;
  try {
    res = await send();
    if (res.status === 401 && accessToken && !path.startsWith("/api/auth/")) {
      if (await refreshSession()) res = await send();
      else onSessionLost();
    }
  } catch {
    throw new ApiError(0, "NETWORK", "Cannot reach GymFlex. Check your connection and try again.");
  }
  if (!res.ok) {
    const problem = await res.json().catch(() => ({}));
    const fallback = res.status === 429 ? "Too many requests. Wait a moment." : "The request failed.";
    throw new ApiError(res.status, problem.code ?? "ERROR", problem.detail ?? fallback);
  }
  return (res.status === 204 ? undefined : await res.json()) as T;
}
