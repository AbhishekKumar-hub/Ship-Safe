import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { init, type InitOptions } from "../src/client";
import type { FlagConfig, SdkConfig } from "../src/types";

class FakeEventSource {
  static instances: FakeEventSource[] = [];
  closed = false;
  private handlers = new Map<string, Array<(e: unknown) => void>>();
  constructor(public url: string) {
    FakeEventSource.instances.push(this);
  }
  addEventListener(type: string, fn: (e: unknown) => void) {
    this.handlers.set(type, [...(this.handlers.get(type) ?? []), fn]);
  }
  close() {
    this.closed = true;
  }
  emit(type: string, data?: unknown) {
    (this.handlers.get(type) ?? []).forEach((fn) => fn({ data }));
  }
}

const flag = (overrides: Partial<FlagConfig> = {}): FlagConfig => ({
  key: "new-checkout", enabled: true, defaultVariant: "on", offVariant: "off", salt: "a91f", allowList: {}, rules: [], version: 1, ...overrides,
});
const config = (version: number, flags: FlagConfig[] = [flag()]): SdkConfig => ({ version, flags });
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status });

function memoryStorage(initial: Record<string, string> = {}) {
  const data = new Map(Object.entries(initial));
  return { getItem: (k: string) => data.get(k) ?? null, setItem: (k: string, v: string) => void data.set(k, v), data };
}

function options(overrides: Partial<InitOptions> = {}): InitOptions {
  return {
    apiKey: "ss_testkey123456",
    baseUrl: "http://api",
    user: { id: "user-1" },
    fetch: vi.fn(async () => json(config(1))) as unknown as typeof fetch,
    EventSource: FakeEventSource as unknown as typeof EventSource,
    storage: memoryStorage(),
    ...overrides,
  };
}

beforeEach(() => {
  FakeEventSource.instances = [];
  vi.useFakeTimers();
});
afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe("loading flags", () => {
  it("loads the config with the API key and decides locally afterwards", async () => {
    const opts = options();
    const client = init(opts);
    await client.ready;

    expect(opts.fetch).toHaveBeenCalledTimes(1);
    const [url, request] = (opts.fetch as ReturnType<typeof vi.fn>).mock.calls[0]!;
    expect(url).toBe("http://api/v1/sdk/config");
    expect((request as RequestInit).headers).toMatchObject({ "X-API-Key": "ss_testkey123456" });
    expect(client.getVariant("new-checkout")).toBe("on");
    expect(client.isOn("new-checkout")).toBe(true);
    expect(opts.fetch).toHaveBeenCalledTimes(1); // isOn and getVariant did not call the network
  });

  it("unknown flag gives the default, then the fallback", async () => {
    const client = init(options({ defaults: { "other-flag": "blue" } }));
    await client.ready;

    expect(client.getVariant("other-flag")).toBe("blue");
    expect(client.getVariant("missing")).toBe("off");
    expect(client.getVariant("missing", "control")).toBe("control");
    expect(client.isOn("missing")).toBe(false);
  });

  it("setUser changes the answer and tells listeners", async () => {
    const withRule = flag({ rules: [{ when: { type: "attribute", name: "plan", op: "EQ", value: "premium" }, serve: { variant: "on" } }], defaultVariant: "off" });
    const client = init(options({ fetch: vi.fn(async () => json(config(1, [withRule]))) as unknown as typeof fetch }));
    await client.ready;
    const listener = vi.fn();
    client.subscribe(listener);
    expect(client.isOn("new-checkout")).toBe(false);

    client.setUser({ id: "user-2", attributes: { plan: "premium" } });

    expect(client.isOn("new-checkout")).toBe(true);
    expect(listener).toHaveBeenCalledTimes(1);
  });
});

describe("offline fallback", () => {
  it("uses the config saved last time when the network fails", async () => {
    const storage = memoryStorage({ "shipsafe:config:ss_testkey12": JSON.stringify(config(5)) });
    const client = init(options({ storage, fetch: vi.fn(async () => { throw new Error("offline"); }) as unknown as typeof fetch }));

    expect(client.isOn("new-checkout")).toBe(true); // works even before the first network answer
    await expect(client.ready).resolves.toBeUndefined(); // ready never rejects
    expect(client.isOn("new-checkout")).toBe(true);
  });

  it("with no network and nothing saved, flags use defaults", async () => {
    const client = init(options({ defaults: { "new-checkout": "off" }, fetch: vi.fn(async () => { throw new Error("offline"); }) as unknown as typeof fetch }));
    await client.ready;

    expect(client.isOn("new-checkout")).toBe(false);
  });

  it("saves every new config so it survives a reload", async () => {
    const storage = memoryStorage();
    const client = init(options({ storage }));
    await client.ready;

    expect(JSON.parse(storage.data.get("shipsafe:config:ss_testkey12")!).version).toBe(1);
  });

  it("a server error keeps the old config", async () => {
    const storage = memoryStorage({ "shipsafe:config:ss_testkey12": JSON.stringify(config(5)) });
    const client = init(options({ storage, fetch: vi.fn(async () => json({}, 500)) as unknown as typeof fetch }));
    await client.ready;

    expect(client.isOn("new-checkout")).toBe(true);
  });
});

describe("polling mode", () => {
  it("asks again every interval with If-None-Match, and a 304 changes nothing", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(json(config(1)))
      .mockResolvedValueOnce(new Response(null, { status: 304 }))
      .mockResolvedValueOnce(json(config(2, [flag({ enabled: false })])));
    const client = init(options({ mode: "polling", pollIntervalMs: 5000, fetch: fetchMock as unknown as typeof fetch }));
    await client.ready;
    expect(FakeEventSource.instances).toHaveLength(0); // polling mode never opens a stream

    await vi.advanceTimersByTimeAsync(5000);
    expect((fetchMock.mock.calls[1]![1] as RequestInit).headers).toMatchObject({ "If-None-Match": '"1"' });
    expect(client.isOn("new-checkout")).toBe(true);

    await vi.advanceTimersByTimeAsync(5000);
    expect(client.getVariant("new-checkout")).toBe("off"); // flag switched off
    client.close();
  });

  it("falls back to polling when the environment has no EventSource", async () => {
    const fetchMock = vi.fn(async () => json(config(1)));
    const client = init(options({ EventSource: undefined, fetch: fetchMock as unknown as typeof fetch }));
    vi.stubGlobal("EventSource", undefined);
    await client.ready;

    await vi.advanceTimersByTimeAsync(5000);
    expect(fetchMock.mock.calls.length).toBeGreaterThanOrEqual(2);
    client.close();
    vi.unstubAllGlobals();
  });
});

describe("stream mode", () => {
  it("opens the stream with the key and the version it already has", async () => {
    const client = init(options());
    await client.ready;

    expect(FakeEventSource.instances).toHaveLength(1);
    expect(FakeEventSource.instances[0]!.url).toBe("http://api/v1/sdk/stream?apiKey=ss_testkey123456&since=1");
    client.close();
  });

  it("applies a pushed config, tells listeners, and ignores an older one", async () => {
    const client = init(options());
    await client.ready;
    const listener = vi.fn();
    client.subscribe(listener);
    const source = FakeEventSource.instances[0]!;

    source.emit("config", JSON.stringify(config(2, [flag({ enabled: false })])));
    expect(client.getVariant("new-checkout")).toBe("off");
    expect(listener).toHaveBeenCalledTimes(1);

    source.emit("config", JSON.stringify(config(1))); // arrives late: older than what we have
    source.emit("config", JSON.stringify(config(2))); // same version
    expect(client.getVariant("new-checkout")).toBe("off");
    expect(listener).toHaveBeenCalledTimes(1);
    client.close();
  });

  it("reconnects after an error with growing, jittered delays and starts again from since=version", async () => {
    vi.spyOn(Math, "random").mockReturnValue(1); // worst case: the full ceiling
    const client = init(options());
    await client.ready;

    FakeEventSource.instances[0]!.emit("error");
    expect(FakeEventSource.instances[0]!.closed).toBe(true);
    await vi.advanceTimersByTimeAsync(999);
    expect(FakeEventSource.instances).toHaveLength(1); // first retry ceiling is 1000 ms
    await vi.advanceTimersByTimeAsync(1);
    expect(FakeEventSource.instances).toHaveLength(2);
    expect(FakeEventSource.instances[1]!.url).toContain("since=1");

    FakeEventSource.instances[1]!.emit("error"); // second failure in a row: ceiling 2000 ms
    await vi.advanceTimersByTimeAsync(1999);
    expect(FakeEventSource.instances).toHaveLength(2);
    await vi.advanceTimersByTimeAsync(1);
    expect(FakeEventSource.instances).toHaveLength(3);
    client.close();
  });

  it("jitter spreads the retries: with random 0 the retry is immediate", async () => {
    vi.spyOn(Math, "random").mockReturnValue(0);
    const client = init(options());
    await client.ready;

    FakeEventSource.instances[0]!.emit("error");
    await vi.advanceTimersByTimeAsync(0);

    expect(FakeEventSource.instances).toHaveLength(2);
    client.close();
  });

  it("a successful open resets the backoff, and the delay never passes 30 seconds", async () => {
    vi.spyOn(Math, "random").mockReturnValue(1);
    const client = init(options());
    await client.ready;
    for (let i = 0; i < 8; i++) { // 1, 2, 4, 8, 16, 30, 30, 30 seconds
      FakeEventSource.instances.at(-1)!.emit("error");
      await vi.advanceTimersByTimeAsync(30_000);
    }
    expect(FakeEventSource.instances).toHaveLength(9);

    FakeEventSource.instances.at(-1)!.emit("open");
    FakeEventSource.instances.at(-1)!.emit("error");
    await vi.advanceTimersByTimeAsync(1000); // back to the 1 second ceiling
    expect(FakeEventSource.instances).toHaveLength(10);
    client.close();
  });

  it("close stops reconnecting", async () => {
    const client = init(options());
    await client.ready;
    const source = FakeEventSource.instances[0]!;

    client.close();
    source.emit("error");
    await vi.advanceTimersByTimeAsync(60_000);

    expect(FakeEventSource.instances).toHaveLength(1);
    expect(source.closed).toBe(true);
  });
});

describe("track", () => {
  const eventCalls = (fetchMock: ReturnType<typeof vi.fn>) => fetchMock.mock.calls.filter((c) => String(c[0]).endsWith("/v1/sdk/events"));
  const bodyOf = (call: unknown[]) => JSON.parse((call[1] as RequestInit).body as string) as { events: Array<{ id: string; name: string; userId: string }> };

  function clientWith(eventBatchSize: number, eventsStatus = 200) {
    const fetchMock = vi.fn(async (url: string) => (String(url).endsWith("/events") ? new Response(null, { status: eventsStatus }) : json(config(1))));
    const client = init(options({ eventBatchSize, eventFlushIntervalMs: 5000, fetch: fetchMock as unknown as typeof fetch }));
    return { client, fetchMock };
  }

  it("sends one request when the batch is full", async () => {
    const { client, fetchMock } = clientWith(3);
    await client.ready;

    client.track("checkout_started");
    client.track("purchase", { amount: 10 });
    expect(eventCalls(fetchMock)).toHaveLength(0);
    client.track("page_view");
    await vi.advanceTimersByTimeAsync(0);

    expect(eventCalls(fetchMock)).toHaveLength(1);
    const body = bodyOf(eventCalls(fetchMock)[0]!);
    expect(body.events.map((e) => e.name)).toEqual(["checkout_started", "purchase", "page_view"]);
    expect(body.events[0]!.userId).toBe("user-1");
    expect(new Set(body.events.map((e) => e.id)).size).toBe(3); // every event has its own id
    expect(((eventCalls(fetchMock)[0]![1] as RequestInit).headers as Record<string, string>)["X-API-Key"]).toBe("ss_testkey123456");
    client.close();
  });

  it("batch size 1 sends one request per event", async () => {
    const { client, fetchMock } = clientWith(1);
    await client.ready;

    client.track("a");
    client.track("b");
    client.track("c");
    await vi.advanceTimersByTimeAsync(0);

    expect(eventCalls(fetchMock)).toHaveLength(3);
    client.close();
  });

  it("a half-full batch is sent after the flush interval", async () => {
    const { client, fetchMock } = clientWith(100);
    await client.ready;

    client.track("a");
    await vi.advanceTimersByTimeAsync(4999);
    expect(eventCalls(fetchMock)).toHaveLength(0);
    await vi.advanceTimersByTimeAsync(1);

    expect(eventCalls(fetchMock)).toHaveLength(1);
    client.close();
  });

  it("keeps events when the server fails and sends them again on the next flush", async () => {
    let eventsStatus = 503;
    const fetchMock = vi.fn(async (url: string) => (String(url).endsWith("/events") ? new Response(null, { status: eventsStatus }) : json(config(1))));
    const client = init(options({ eventBatchSize: 2, fetch: fetchMock as unknown as typeof fetch }));
    await client.ready;

    client.track("a");
    client.track("b");
    await vi.advanceTimersByTimeAsync(0);
    expect(eventCalls(fetchMock)).toHaveLength(1); // failed

    eventsStatus = 200;
    await client.flush();

    expect(eventCalls(fetchMock)).toHaveLength(2);
    expect(bodyOf(eventCalls(fetchMock)[1]!).events.map((e) => e.name)).toEqual(["a", "b"]);
    client.close();
  });
});
