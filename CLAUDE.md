# ShipSafe — instructions for Claude Code

Read this file fully before doing any work in this repo.

## What we are building
ShipSafe is a feature flag and A/B experimentation SaaS (like LaunchDarkly / Statsig).
Teams release features to a few users first, test which version wins, and turn a feature off
in about a second. A guardrail turns a flag off on its own when errors spike, and an AI agent explains why.

This is a resume project for SDE-1 interviews at top product companies. The owner (Abhishek) must be able
to explain every line, so clarity matters more than cleverness.

## Who you are working with
- Abhishek: full-stack ASDE (React, Redux, Node, Redis, Nginx at work), learning Spring Boot depth.
- Explain in clean, simple English. No heavy jargon. Short sentences.
- After each feature, say in 3-5 lines what was built, why, and one trade-off.

## Hard rules
1. **Zero cost.** Every tool, library and service must be free from development to deployment.
   Never add a paid service or API. Free choices are listed in `docs/FREE-STACK.md`.
2. **Stay in scope.** Today's tasks are in `docs/PLAN.md`. Do not add features that are not there.
   If something extra seems useful, write it under "Ideas" in `docs/PLAN.md` instead of building it.
3. **Simple, human-sized code.** Few files, clear names, no clever abstractions, no dead code,
   no giant generated files. Prefer 50 readable lines over 20 smart ones.
   Size budget: the smallest set of files that delivers the feature. Dashboard = 7 pages (see the
   react-dashboard-conventions skill). Never paste in a whole UI template; copy only the blocks needed.
4. **Honest numbers only.** Never write a performance number that was not measured.
   Every optimization gets an on/off switch so both versions can be measured (see the measure-performance skill).
5. **Small commits.** One logical change per commit, message in the form `area: what changed`
   (for example `core: add optimistic locking to flag config`). Never commit secrets.
6. **Tests for the hard parts.** Auth, rule evaluation, bucketing, optimistic locking, idempotency,
   guardrail, statistics. Run them before saying a task is done.
7. **Ask before big changes.** New service, new database, new dependency outside the stack below,
   or changing an API contract: ask first.
8. **Never delete user files or force-push.**

## Architecture (Phase 1)
```
dashboard (React) ─┐
demo-store (React) ┼─> Nginx ─> gateway (8080) ─┬─> core-service (8081): auth, orgs, flags, rules,
Claude Code (MCP) ─┘                            │      SSE live updates, audit, outbox, AI, MCP
                                                └─> events-service (8083): event ingest, Kafka consumer,
                                                       rollups, experiment results, guardrail job
Data: MySQL (core), MongoDB (events, incident reports), Redis (cache, OTP, idempotency,
      rate limit, pub/sub, ShedLock), Kafka (flag.changed, sdk.events, guardrail.breached)
Monitoring: Actuator -> Prometheus (9090) -> Grafana (3000)
```
Full design: `docs/HLD.md` and `docs/LLD.md`.

## Tech stack (do not add others without asking)
- Java 21, Spring Boot 4 (latest 4.x; 3.5 is end-of-life), Spring Web, Spring Security (JWT), Spring Data JPA + Hibernate, Flyway,
  Spring Data MongoDB, Spring Kafka, Spring Data Redis, Spring Cloud Gateway, ShedLock,
  springdoc OpenAPI, Actuator + Micrometer, Spring AI 2.x (needs Boot 4; Ollama locally, Gemini free tier when deployed).
  Spring Boot 4 uses Jackson 3 and modular starters: check current docs, do not copy Boot 3 snippets blindly.
- React 18 + Vite, Redux Toolkit + RTK Query, React Router, Tailwind CSS + shadcn/ui, Recharts,
  react-hook-form + zod.
- SDK: TypeScript, `EventSource` for SSE.
- MySQL 8, MongoDB 7, Redis 7, Kafka (KRaft, no ZooKeeper), Mailpit for local email.
- Tests: JUnit 5, Mockito, Vitest. Load tests: k6.
- Build: Maven multi-module, Docker Compose, GitHub Actions.

## Repo layout
```
libs/evaluator-java/      rule engine + bucketer (pure Java, no Spring)
services/gateway/         Spring Cloud Gateway
services/core-service/    main API
services/events-service/  events, experiments, guardrail
sdks/js/                  TypeScript SDK + React hook
apps/dashboard/           React admin app
apps/demo-store/          small shop that uses the SDK
load-tests/               k6 scripts
docs/                     plan, design, performance, challenges, interview notes, ADRs
```
Inside a Spring service, package by feature: `auth/`, `org/`, `project/`, `flag/`, `experiment/`,
`audit/`, `outbox/`, `notify/`, `ai/`, `common/`. Each feature has controller, service, repository,
entity, dto. See the spring-service-conventions skill.

## Ports
gateway 8080 · core-service 8081 · events-service 8083 · dashboard 5173 · demo-store 5174 ·
MySQL 3306 · MongoDB 27017 · Redis 6380 (container 6379) · Kafka 9092 · Prometheus 9090 · Grafana 3001 ·
Mailpit 8025 · Ollama 11434

## Commands (fill in as modules appear)
- Start infra: `docker compose up -d`
- Build all Java: `mvn -q clean verify`
- Test one service: `mvn -q -pl services/core-service -am verify` (`-am` also builds the libs it needs)
- Run one service: `mvn -q install -DskipTests` once (installs the libs), then `mvn -pl services/core-service spring-boot:run`
- Dashboard: `cd apps/dashboard && npm run dev`
- SDK tests: `cd sdks/js && npm test`
- Load test: `k6 run load-tests/<script>.js`

## Machine
All builds, tests and Docker run on Abhishek's Mac (the Claude cloud workspace cannot reach Maven Central).
Abhishek's Mac is an Apple Silicon M1 (ARM). The deploy server (Oracle Always Free) is also ARM.
Use Docker images that support arm64.

## How each session works
1. Start with `/start-day` — read `docs/PLAN.md`, check what exists, list today's tasks.
2. Build one task at a time. After each task: run tests, show a short summary, suggest a commit.
3. Hard bug or design choice? Add it with `/challenge` (goes to `docs/CHALLENGES.md`)
   or `/adr` (goes to `docs/adr/`).
4. End with `/end-day` — tick tasks in `docs/PLAN.md`, add interview Q&A, list what is left.

## Writing docs
Docs are for Abhishek and for interviewers reading the repo. Simple English, short sections,
real numbers only, Mermaid for diagrams (GitHub renders it).
