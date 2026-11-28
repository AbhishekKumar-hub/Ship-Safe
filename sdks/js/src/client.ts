import { evaluate } from "./evaluator";
import type { SdkConfig, User } from "./types";

export interface InitOptions {
  /** Environment API key, starts with ss_ */
  apiKey: string;
  /** Where the API is, for example http://localhost:8080 (the gateway) */
  baseUrl: string;
  user: User;
  /** "stream" = live updates over SSE (default). "polling" = ask again every pollIntervalMs. */
  mode?: "stream" | "polling";
  pollIntervalMs?: number;
  /** How many events go in one request. 1 = one request per event. */
  eventBatchSize?: number;
  /** Events are also sent after this many ms even if the batch is not full. */
  eventFlushIntervalMs?: number;
  /** Used when a flag is unknown (never loaded, or not in the config). */
  defaults?: Record<string, string>;
  /** For tests or special environments. */
  fetch?: typeof fetch;
  EventSource?: typeof EventSource;
  storage?: Pick<Storage, "getItem" | "setItem">;
}

interface TrackedEvent {
  id: string;
  name: string;
  userId: string;
  timestamp: string;
  properties?: Record<string, unknown>;
}

const MAX_QUEUED_EVENTS = 1000;
const RECONNECT_BASE_MS = 1000;
const RECONNECT_MAX_MS = 30_000;

export class ShipSafeClient {
  /** Resolves after the first load attempt, whether it worked or not. Never rejects. */
  readonly ready: Promise<void>;

  private readonly options: Required<Pick<InitOptions, "apiKey" | "baseUrl" | "mode" | "pollIntervalMs" | "eventBatchSize" | "eventFlushIntervalMs">> & InitOptions;
  private readonly fetchFn: typeof fetch;
  private readonly storage: Pick<Storage, "getItem" | "setItem">;
  private readonly storageKey: string;
  private config: SdkConfig | null = null;
  private user: User;
  private readonly listeners = new Set<() => void>();

  private eventSource: EventSource | null = null;
  private reconnectAttempts = 0;
  private reconnectTimer: ReturnType<typeof setTimeout> | undefined;
  private pollTimer: ReturnType<typeof setInterval> | undefined;
  private closed = false;

  private queue: TrackedEvent[] = [];
  private flushTimer: ReturnType<typeof setTimeout> | undefined;

  constructor(options: InitOptions) {
    this.options = {
      mode: "stream",
      pollIntervalMs: 5000,
      eventBatchSize: 20,
      eventFlushIntervalMs: 5000,
      ...options,
    };
    this.user = options.user;
    this.fetchFn = options.fetch ?? ((input, init) => globalThis.fetch(input, init));
    this.storage = options.storage ?? defaultStorage();
    this.storageKey = `shipsafe:config:${options.apiKey.slice(0, 12)}`;
    this.config = this.loadCachedConfig(); // flags work before the first network call
    this.ready = this.start();
  }

  /** The variant this user gets for the flag. Falls back to defaults[key], then to `fallback`. */
  getVariant(key: string, fallback = "off"): string {
    const flag = this.config?.flags.find((f) => f.key === key);
    if (!flag) return this.options.defaults?.[key] ?? fallback;
    return evaluate(flag, this.user).variant;
  }

  /** For boolean flags: true when the variant is "on". */
  isOn(key: string): boolean {
    return this.getVariant(key) === "on";
  }

  /** Switch to another user, for example after login. */
  setUser(user: User): void {
    this.user = user;
    this.notify();
  }

  /** Called whenever the config changes. Returns a function that stops listening. (Used by useFlag.) */
  subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  };

  /** Queue a custom event. It is sent when the batch is full or after eventFlushIntervalMs. */
  track(name: string, properties?: Record<string, unknown>): void {
    this.queue.push({ id: newId(), name, userId: this.user.id, timestamp: new Date().toISOString(), properties });
    if (this.queue.length > MAX_QUEUED_EVENTS) this.queue.shift(); // offline for long: drop the oldest
    if (this.queue.length >= this.options.eventBatchSize) {
      void this.flush();
    } else if (!this.flushTimer) {
      this.flushTimer = setTimeout(() => void this.flush(), this.options.eventFlushIntervalMs);
    }
  }

  /** Sends queued events in chunks of eventBatchSize. A failed chunk goes back to the queue for the next try. */
  async flush(): Promise<void> {
    clearTimeout(this.flushTimer);
    this.flushTimer = undefined;
    while (this.queue.length > 0) {
      const batch = this.queue.splice(0, this.options.eventBatchSize);
      try {
        const res = await this.fetchFn(`${this.options.baseUrl}/v1/sdk/events`, {
          method: "POST",
          headers: { "Content-Type": "application/json", "X-API-Key": this.options.apiKey },
          body: JSON.stringify({ events: batch }),
        });
        if (!res.ok) throw new Error(`events: HTTP ${res.status}`);
      } catch {
        this.queue = [...batch, ...this.queue].slice(-MAX_QUEUED_EVENTS);
        return;
      }
    }
  }

  /** Stops the stream, the polling and the timers. Tries once to send the remaining events. */
  close(): void {
    this.closed = true;
    this.eventSource?.close();
    this.eventSource = null;
    clearTimeout(this.reconnectTimer);
    clearInterval(this.pollTimer);
    void this.flush();
  }

  private async start(): Promise<void> {
    await this.fetchConfig().catch(() => undefined); // offline: keep the cached config
    if (this.closed) return;
    const EventSourceImpl = this.options.EventSource ?? globalThis.EventSource;
    if (this.options.mode === "stream" && EventSourceImpl) {
      this.connect(EventSourceImpl);
    } else {
      this.pollTimer = setInterval(() => void this.fetchConfig().catch(() => undefined), this.options.pollIntervalMs);
    }
  }

  /** Asks for the config. If we already have a version, a 304 means "nothing changed". */
  private async fetchConfig(): Promise<void> {
    const headers: Record<string, string> = { "X-API-Key": this.options.apiKey };
    if (this.config) headers["If-None-Match"] = `"${this.config.version}"`;
    const res = await this.fetchFn(`${this.options.baseUrl}/v1/sdk/config`, { headers });
    if (res.status === 304) return;
    if (!res.ok) throw new Error(`config: HTTP ${res.status}`);
    this.applyConfig((await res.json()) as SdkConfig);
  }

  private connect(EventSourceImpl: typeof EventSource): void {
    const since = this.config ? `&since=${this.config.version}` : "";
    const url = `${this.options.baseUrl}/v1/sdk/stream?apiKey=${encodeURIComponent(this.options.apiKey)}${since}`;
    const source = new EventSourceImpl(url);
    this.eventSource = source;
    source.addEventListener("open", () => {
      this.reconnectAttempts = 0;
    });
    source.addEventListener("config", (event) => {
      this.applyConfig(JSON.parse((event as MessageEvent<string>).data) as SdkConfig);
    });
    source.addEventListener("error", () => {
      // Close and retry ourselves, so we control the delay (the browser's own retry is a fixed delay).
      source.close();
      if (!this.closed) this.scheduleReconnect(EventSourceImpl);
    });
  }

  /** Exponential backoff with full jitter: many SDKs that lost the server together do not come back together. */
  private scheduleReconnect(EventSourceImpl: typeof EventSource): void {
    const ceiling = Math.min(RECONNECT_MAX_MS, RECONNECT_BASE_MS * 2 ** this.reconnectAttempts);
    this.reconnectAttempts++;
    this.reconnectTimer = setTimeout(() => this.connect(EventSourceImpl), Math.random() * ceiling);
  }

  /** Ignores a config that is not newer than ours (events can arrive out of order right after connecting). */
  private applyConfig(next: SdkConfig): void {
    if (this.config && next.version <= this.config.version) return;
    this.config = next;
    try {
      this.storage.setItem(this.storageKey, JSON.stringify(next));
    } catch {
      // storage full or blocked: not a problem, the config is still in memory
    }
    this.notify();
  }

  private loadCachedConfig(): SdkConfig | null {
    try {
      const text = this.storage.getItem(this.storageKey);
      return text ? (JSON.parse(text) as SdkConfig) : null;
    } catch {
      return null;
    }
  }

  private notify(): void {
    this.listeners.forEach((listener) => listener());
  }
}

/** Creates the client and starts loading. Call once, for example at app start. */
export function init(options: InitOptions): ShipSafeClient {
  return new ShipSafeClient(options);
}

function defaultStorage(): Pick<Storage, "getItem" | "setItem"> {
  try {
    if (typeof localStorage !== "undefined") return localStorage;
  } catch {
    // access to localStorage can throw (blocked cookies)
  }
  const memory = new Map<string, string>();
  return { getItem: (k) => memory.get(k) ?? null, setItem: (k, v) => void memory.set(k, v) };
}

function newId(): string {
  return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}
