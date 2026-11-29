import { afterEach, expect, it, vi } from "vitest";
import { refreshAccessToken } from "./api";

afterEach(() => vi.unstubAllGlobals());

it("shares one refresh request between callers, because the refresh token works only once", async () => {
  const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ accessToken: "new" }), { status: 200 }));
  vi.stubGlobal("fetch", fetchMock);

  const [a, b, c] = await Promise.all([refreshAccessToken(), refreshAccessToken(), refreshAccessToken()]);

  expect([a, b, c]).toEqual(["new", "new", "new"]);
  expect(fetchMock).toHaveBeenCalledTimes(1);
  expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: "POST", credentials: "include" });
});

it("returns null when there is no valid cookie, and can refresh again afterwards", async () => {
  const fetchMock = vi.fn()
    .mockResolvedValueOnce(new Response(null, { status: 401 }))
    .mockResolvedValueOnce(new Response(JSON.stringify({ accessToken: "ok" }), { status: 200 }));
  vi.stubGlobal("fetch", fetchMock);

  expect(await refreshAccessToken()).toBeNull();
  expect(await refreshAccessToken()).toBe("ok");
});
