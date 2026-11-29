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
Java 21 · Spring Boot 4 · Spring Cloud Gateway · Spring AI · Kafka · Redis · MySQL · MongoDB ·
React · Redux Toolkit · Tailwind · TypeScript SDK · Docker · Prometheus · Grafana · k6 · GitHub Actions

## How to run locally
You need Docker, Java 21, Maven and Node 20.

```bash
# 1. Databases, Redis, Kafka, Mailpit, Prometheus, Grafana
docker compose up -d

# 2. Build and install the Java modules once
mvn -q install -DskipTests

# 3. Backend: two terminals
mvn -pl services/core-service spring-boot:run -Dspring-boot.run.profiles=local   # port 8081
mvn -pl services/gateway spring-boot:run -Dspring-boot.run.profiles=local        # port 8080

# 4. Dashboard (port 5173)
cd apps/dashboard
nvm use 20
npm install
npm run dev
```

Open http://localhost:5173 and sign in with any email. The one-time code arrives in Mailpit at http://localhost:8025.
The `local` profile has a throwaway JWT secret. Never use it outside your machine.
Redis is on port 6380 on the host. Swagger is at http://localhost:8081/swagger-ui.html.

### Try the live page (demo store)
The demo store in `apps/demo-store` shows a flag changing live when you flip it in the dashboard.
1. In the dashboard, create a flag with the key `new-checkout`.
2. Create an API key for an environment. There is no page for this yet, so use Swagger (http://localhost:8081/swagger-ui.html):
   `POST /v1/auth/otp/verify` gives an access token. Press Authorize and paste it. Then call
   `GET /v1/orgs/{orgId}/projects` for the environment ids, and `POST /v1/orgs/{orgId}/environments/{envId}/api-keys`.
   Copy the `key` (it is shown once).
3. `cd apps/demo-store && cp .env.example .env.local`, paste the key, then `npm install && npm run dev`.
4. Open http://localhost:5174 next to the dashboard. Use the same environment tab, switch **Enabled** on and press Save.

## Performance
Real before / after numbers: [docs/PERFORMANCE.md](docs/PERFORMANCE.md).

## Design decisions
[docs/adr/](docs/adr/) · Problems solved: [docs/CHALLENGES.md](docs/CHALLENGES.md)
