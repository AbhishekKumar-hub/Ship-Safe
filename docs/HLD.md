# ShipSafe — High-Level Design (Phase 1)

ShipSafe lets teams release features slowly, test them, and turn them off in about a second.
Phase 1 has 3 Spring Boot apps behind Nginx, 4 data stores and a TypeScript SDK.

## Architecture

```mermaid
flowchart TB
    subgraph Clients
        D["Dashboard - React"]
        S["Customer apps - SDK"]
        M["AI coding tools - MCP"]
    end
    N["Nginx - HTTPS"]
    G["API Gateway<br/>JWT check, rate limit, /v1, trace ID"]
    C["core-service<br/>auth, flags, rules, SSE, audit, outbox, AI, MCP"]
    E["events-service<br/>ingest, rollups, results, guardrail"]
    MY[("MySQL")]
    R[("Redis<br/>cache, pub/sub, OTP, idempotency")]
    K[("Kafka<br/>flag.changed, sdk.events, guardrail.breached")]
    MO[("MongoDB<br/>events, rollups, incident reports")]
    L["LLM<br/>Ollama local, Gemini free tier"]
    P["Prometheus + Grafana"]
    D --> N
    S --> N
    M --> N
    N --> G
    G --> C
    G --> E
    C --> MY
    C <--> R
    E <--> R
    C <--> K
    E <--> K
    E --> MO
    C --> L
    C -.-> P
    E -.-> P
```

## What each part does
- **Nginx**: HTTPS, serves the React build, forwards API calls, keeps SSE connections open (`proxy_buffering off`).
- **API gateway**: routing, JWT check, rate limit per API key (Redis token bucket), `/v1` versioning, trace ID on every request.
- **core-service**: auth (email OTP + JWT), orgs, projects, environments, API keys, flags, rules, kill switch,
  SDK config API (Redis cache + ETag), live updates over SSE (Redis pub/sub across instances), audit log,
  transactional outbox, alerts, AI features, MCP server.
- **events-service**: idempotent event ingest, Kafka producer and consumer, MongoDB raw events and rollups,
  experiment results (two-proportion z-test), guardrail job (ShedLock) that publishes `guardrail.breached`.
- **SDK** (TypeScript + React hook): loads config once, keeps it in memory, gets live changes over SSE,
  decides flags locally, batches events.

## Why these choices
| Choice | Why | Not chosen |
|---|---|---|
| SSE for live updates | One-way server → app, plain HTTP, auto reconnect | WebSocket (two-way not needed) |
| Kafka for events | Durable, replayable, several consumers | RabbitMQ (deletes after read) |
| Redis pub/sub for fan-out | Instant, light; missed messages covered by version catch-up | Kafka broadcast per pod |
| MySQL + MongoDB | Configs need transactions; events are huge and append-only | One database for both |
| Hash bucketing | Same user → same variant on every server | Random numbers |

## Main flow: how the SDK decides what a user sees

```mermaid
flowchart TD
    A["isOn new-checkout for user"] --> B{"Flag in memory?"}
    B -- no --> X1["Return default value"]
    B -- yes --> C{"Enabled in this env?"}
    C -- no --> X2["Return off"]
    C -- yes --> D{"User in allow list?"}
    D -- yes --> X3["Return listed variant"]
    D -- no --> E{"A rule matches?"}
    E -- no --> X4["Return default value"]
    E -- "yes, first match wins" --> F["bucket = murmur3 of key + salt + userId, mod 10000"]
    F --> G["Pick the variant whose range holds the bucket"]
    G --> H["Return variant and queue an exposure event"]
```

Detailed sequences, data model and classes: [LLD.md](LLD.md).
