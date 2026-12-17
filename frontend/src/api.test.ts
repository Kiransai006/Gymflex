import { afterEach, describe, expect, it, vi } from "vitest";
import { api, ApiError, setAccessToken } from "./api";

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });

describe("api client", () => {
  afterEach(() => { vi.unstubAllGlobals(); setAccessToken(null); });

  it("refreshes only once when parallel requests get 401", async () => {
    setAccessToken("old");
    let refreshes = 0;
    vi.stubGlobal("fetch", vi.fn(async (url: string, init: RequestInit) => {
      if (url === "/api/auth/refresh") { refreshes++; return json(200, { accessToken: "new", user: {} }); }
      const auth = (init.headers as Record<string, string>).Authorization;
      return auth === "Bearer new" ? json(200, { ok: true }) : json(401, {});
    }));
    await Promise.all([api("/api/bookings"), api("/api/bookings")]);
    expect(refreshes).toBe(1);
  });

  it("sends the idempotency key and surfaces problem details", async () => {
    const fetchMock = vi.fn(async (_url: string, _init: RequestInit) => json(409, { code: "SLOT_FULL", detail: "Full" }));
    vi.stubGlobal("fetch", fetchMock);
    await expect(api("/api/bookings", { method: "POST", body: {}, key: "abc12345" }))
      .rejects.toEqual(expect.objectContaining<Partial<ApiError>>({ code: "SLOT_FULL", status: 409 }));
    expect((fetchMock.mock.calls[0][1].headers as Record<string, string>)["Idempotency-Key"]).toBe("abc12345");
  });
});
