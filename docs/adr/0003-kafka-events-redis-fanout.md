# 0003. Kafka for events, Redis pub/sub for live fan-out

- **Status:** accepted
- **Date:** 2026-11-26

## Context
Two different messaging needs: (a) high-volume SDK events and system events that must never be lost and are read by several consumers; (b) "tell every SSE instance that a flag changed" right now.

## Options
1. Kafka for both — durable, but each SSE instance needs its own consumer group; heavier for a simple broadcast.
2. Redis pub/sub for both — light, but messages are lost if nobody is listening; not acceptable for events.
3. Kafka for events + Redis pub/sub for fan-out.

## Decision
Option 3. Kafka topics: `sdk.events`, `flag.changed` (via transactional outbox), `guardrail.breached`.
Redis pub/sub channel `flags:{envId}` for instant fan-out; a missed message is covered by version numbers and `Last-Event-ID` catch-up.

## Consequences
Two messaging tools to run and explain, each used for what it is best at.
