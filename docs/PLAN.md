# ShipSafe build plan

Full blueprint (features, diagrams, interview notes): https://claude.ai/artifact/Wc84BsEeJAXHarux8nyjMX

Each day = one 3-hour Claude session. Tick tasks as they finish. If a day runs over, drop its "cut first" item.

## Phase 1 — complete project (Fri 27 Nov – Tue 1 Dec 2026)

### Day 1: foundation + core API

Done in prep (Sat 28 Nov): Maven parent, `docker-compose.yml`, Prometheus + Grafana config, CI file (move `infra/github-ci.yml` to `.github/workflows/ci.yml`), `libs/evaluator-java` with 11 tests (verified with plain javac; run `mvn verify` on the Mac to confirm).

- [x] Monorepo folders, Maven parent `pom.xml`, `docker-compose.yml` (MySQL, Redis, Kafka, MongoDB, Mailpit, Prometheus, Grafana)
- [x] GitHub Actions: build + test on every push
- [x] core-service: email OTP, JWT access + refresh, roles; organizations, projects with 3 environments, invites, API keys
- [x] Flags + variants + configs CRUD with `@Version` + 409; tenant filter (the `@Audited` audit log moved to Carry over)
- [x] `libs/evaluator-java`: rule tree, operators, MurmurHash bucketer; tests for 1 million users and for raising the %

Done when: in Swagger you can log in and create a flag with a rule, and tests prove bucketing is stable. **Cut first:** invites.

### Day 2, Sat 28 Nov: delivery + SDK + gateway + dashboard v1
- [ ] SDK config API: Redis cache (switchable) + ETag / 304; kill switch
- [ ] SSE in core-service + Redis pub/sub + version catch-up + heartbeat
- [ ] TS SDK: `init`, `isOn`, `getVariant`, `useFlag`, `track`; offline fallback; reconnect with backoff; polling mode and batch-size setting for comparisons
- [ ] Gateway: routes, JWT check, Redis rate limiter, trace ID
- [ ] Dashboard v1: login, flags list (debounced search, lazy routes), flag detail (rules editor, rollout slider, environment tabs, kill switch)

Done when: flipping a flag in the dashboard changes a test page live, through the gateway. **Cut first:** environment tabs polish.

### Day 3, Sun 29 Nov: events + experiments + guardrail + demo store
- [ ] (moved from Day 1) `@Audited` audit log with before/after JSON: aspect + `audit_log` table, same transaction as the config save; about 40 min
- [ ] events-service: idempotent `POST /v1/sdk/events` → Kafka → MongoDB raw events (bulk insert) + minute and hourly rollups
- [ ] Outbox relay → Kafka `flag.changed`
- [ ] Experiment results API (z-test, 95% CI) + results page
- [ ] Guardrail job (ShedLock) → `guardrail.breached` → core-service kills the flag + email
- [ ] Demo store using the SDK + "inject errors" switch

Done when: the full demo runs locally, except AI. **Cut first:** hourly rollups.

### Day 4, Mon 30 Nov: AI + MCP + dashboard finish
- [ ] Spring AI with Ollama locally and a Gemini free-tier profile; prompts in versioned files
- [ ] English → rule: structured output + `RuleValidator` + preview in the UI
- [ ] Experiment explainer on the results page
- [ ] Incident agent: 4 tools, max 6 steps, 60 s timeout; report saved, emailed and shown in the dashboard
- [ ] MCP server with 3 tools, tested from Claude Code
- [ ] 30-case eval for English → rule → accuracy %
- [ ] Dashboard: audit page, incident reports page, settings (members, API keys)

Done when: the demo includes AI rule writing and an AI incident report. **Cut first:** MCP server.

### Day 5, Tue 1 Dec: measure, deploy, ship
- [ ] k6 + Grafana, four before / after comparisons → `docs/PERFORMANCE.md`
  1. Config API: cache off vs on
  2. Updates: 5 s polling vs SSE
  3. Events: batch size 1 vs 100
  4. Flag check: remote API call vs in-memory SDK
- [ ] Lighthouse score; AI eval accuracy recorded
- [ ] Deploy: Oracle Always Free VM (Docker Compose + Nginx + Let's Encrypt on DuckDNS); Vercel Hobby for both React apps
- [ ] Deploy detail: the dashboard is on Vercel and the API is on another domain. Add a Vercel rewrite (`/api/*` to the backend) so the refresh cookie stays first-party. Then set `shipsafe.jwt.cookie-secure=true`, and move the gateway CORS and cookie path to match the `/api` prefix. Not built yet.
- [ ] README: pitch, architecture, numbers, setup; record the demo video
- [ ] Resume bullets from real numbers only

Done when: the demo checklist below passes on the live URL. **Cut first:** demo GIF.

### Phase 1 demo checklist (live)
- [ ] Log in with email OTP
- [ ] AI writes a rule from "20% of premium users in India"; preview; save
- [ ] Flag on → demo store changes without reload
- [ ] Same user keeps the same variant after refresh and in another browser
- [ ] Experiment results with uplift, p-value, AI summary
- [ ] Inject errors → guardrail turns the flag off → alert email → AI incident report
- [ ] Audit log shows the rollback by "system"
- [ ] Grafana shows live traffic

## Carry over
- [ ] From Day 1: check the "done when" by hand in Swagger (log in with OTP, create a flag with a rule). Tests cover it through MockMvc, but we did not click through Swagger.
- [ ] Confirm the GitHub Actions run is green on the first push (MySQL and Redis service containers are untested on GitHub).
- [ ] Point `JAVA_HOME` at a Java 21 JDK (Maven on the Mac runs Java 27; the code compiles for 21).

## Ideas (not now)
- Change a member's role and remove a member (not in the plan; invites only add members).
- Edit a flag's name or variants after creation.
- Resend or replace a pending invite for the same email.
- Rate limit on invite creation.

## Phase 2 — industry add-ons (weekends, 19 Dec – 10 Jan)
- [ ] Sat 19 Dec: split SSE into stream-service; scaling test with 3 pods
- [ ] Sun 20 Dec: Testcontainers integration tests + SonarCloud quality gate
- [ ] Sat 26 Dec: Java SDK
- [ ] Sun 27 Dec: client-safe SDK mode
- [ ] Sat 2 Jan: prod approvals; segments
- [ ] Sun 3 Jan: scheduled rollouts; SRM check; minimum sample size
- [ ] Sat 9 Jan: Google OAuth; Slack alerts
- [ ] Sun 10 Jan: Python LangGraph incident agent + RAG

## Phase 3 — easy integration for any company (weekends, 16 Jan – 14 Feb)
- [ ] Sat 16 Jan: OpenFeature provider (JS)
- [ ] Sun 17 Jan: OpenFeature provider (Java)
- [ ] Sat 23 Jan: relay proxy container
- [ ] Sun 24 Jan: signed outgoing webhooks
- [ ] Sat 30 Jan: public REST API with access tokens + docs
- [ ] Sun 31 Jan: Helm chart on a local kind cluster
- [ ] Sat 6 Feb: OIDC single sign-on
- [ ] Sun 7 Feb: flag import; Slack slash commands
- [ ] Sat 13 Feb: Claude Code plugin; docs site; outside app test (under 15 min)
- [ ] Sun 14 Feb: final polish, demo video v2, blog post
