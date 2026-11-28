# 0001. Use SSE (not WebSocket or polling) for live flag updates

- **Status:** accepted
- **Date:** 2026-11-26

## Context
When a flag changes, every connected app should get the change within about a second. Updates only go from server to app.

## Options
1. Polling every few seconds — simple, but many wasted requests and slower updates.
2. WebSocket — two-way, but we do not need app → server messages; harder through proxies.
3. Server-Sent Events (SSE) — one-way over plain HTTP, built-in reconnect and `Last-Event-ID`.

## Decision
SSE. It matches the one-way need, works with normal HTTP infrastructure, and reconnect + catch-up are built in.

## Consequences
Long-lived connections need Nginx tuning (`proxy_buffering off`, long timeouts, heartbeat).
We keep a polling mode in the SDK only to measure the difference (see PERFORMANCE.md).
