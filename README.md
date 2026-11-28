# ShipSafe

**Feature flag and A/B experimentation platform with live rollouts, auto-rollback and AI release safety.**

> Status: in development (Phase 1). Demo link, numbers and screenshots will be added when Phase 1 ships.

## What it does
- Release a feature to 1% → 10% → 100% of users without redeploying
- Run A/B tests and see the winner with real statistics
- Kill switch: turn a feature off in about a second
- Guardrail: turns a flag off on its own when errors spike, then an AI agent explains why

## Architecture
See [docs/HLD.md](docs/HLD.md).

## Tech
Java 21 · Spring Boot 3 · Spring Cloud Gateway · Spring AI · Kafka · Redis · MySQL · MongoDB ·
React · Redux Toolkit · Tailwind · TypeScript SDK · Docker · Prometheus · Grafana · k6 · GitHub Actions

## Run locally
Coming soon (one command: `docker compose up`).

## Performance
Real before / after numbers: [docs/PERFORMANCE.md](docs/PERFORMANCE.md).

## Design decisions
[docs/adr/](docs/adr/) · Problems solved: [docs/CHALLENGES.md](docs/CHALLENGES.md)
