# Interview notes

Written in simple English so each answer can be spoken in 30-60 seconds.

## 2-minute pitch (draft — rewrite in your own words after Phase 1)
ShipSafe is a feature flag and A/B testing platform, like a small LaunchDarkly or Statsig.
Teams release a feature to a few users first, measure which version wins, and turn it off in about a second
without redeploying. I built it with Spring Boot services, Kafka, Redis, MySQL, MongoDB, a React dashboard
and a TypeScript SDK. The hard parts were consistent bucketing so a user always sees the same version,
pushing live updates to every app over SSE, an event pipeline that never loses or double-counts events,
and a guardrail that rolls a flag back on its own when errors spike. On top of that, an AI agent investigates
each rollback and writes the root cause. I measured every optimization before and after with k6.
<!-- add real numbers here after Day 5 -->

## Questions by feature
<!-- the interview-prep skill adds questions here after each session -->

### Day 1 — Email OTP login with JWT (core-service `auth/`)
**What it is:** login by a 6-digit code sent to your email, then a short-lived access token (JWT) and a refresh token.
**Why it exists:** no passwords to store or leak, and no extra service to pay for (Mailpit locally).

**Q: Why store the OTP and refresh token as hashes?**
A database or Redis leak should not give an attacker working secrets. `OtpService` keeps only the SHA-256 of the code in Redis for 5 minutes. `RefreshToken` keeps only the hash in MySQL. When the user sends the token we hash it and compare. Trade-off: SHA-256 is fine for long random tokens, but a 6-digit code has only 1 million values. So the real protection for the OTP is the attempt limit (5 wrong guesses) and the 5-minute life, not the hash.

**Q: How do you stop someone guessing the OTP?**
Two Redis counters in `OtpService`: at most 3 codes per email per 10 minutes, and at most 5 wrong guesses per code. After that the API returns 429. A correct code is deleted right away so it works once. Trade-off: an attacker can lock a victim out of login for a few minutes by spamming wrong guesses.

**Q: What is refresh token rotation?**
Each refresh token works once. `AuthService.refresh` marks the old one revoked and gives a new pair. If someone steals a token and the real user also uses it, one of them gets 401, so theft shows up. Trade-off: we do not yet revoke the whole chain when an old token is reused. Also, an access token cannot be revoked before it expires (15 minutes).

**Q: Why are roles not inside the JWT?**
A user can be OWNER in one organization and VIEWER in another. So the token carries only the user id, and `OrgAccess.requireRole` checks the role per organization on every call. Trade-off: one extra database lookup per request. A role change takes effect immediately, which is a benefit.

### Day 1 — Organizations, roles, tenant isolation (`org/`, `common/TenantFilter`)
**What it is:** every user can create organizations, and has one role per organization (OWNER, ADMIN, DEVELOPER, VIEWER). One organization can never see another's data.
**Why it exists:** ShipSafe is multi-tenant SaaS. A leak between customers would be the worst possible bug.

**Q: How do you make sure one tenant cannot read another's data?**
Three layers. First, `OrgAccess.requireRole` checks the caller is a member before anything else (403 if not). Second, every lookup uses `findByIdAndOrgId`. Third, a Hibernate filter (`TenantEntity`) adds `org_id = ?` to every query, even one that forgot it. `TenantIsolationTest` proves a user from org B gets 403 on org A, and 404 when they use org A's environment id inside their own org.

**Q: Why did you not rely on the Hibernate filter alone?**
I tested it and found filters apply to queries, not to `findById` (load by primary key). `TenantFilterTest.findByIdIsNotCoveredByTheFilter` shows this. So the filter is a safety net, and the explicit `orgId` in every lookup is the main wall. Alternative: database row-level security, but MySQL does not have it.

**Q: Why do you return 403 for a non-member, not 404?**
It is simple and clear for the dashboard. The downside: it confirms that an organization id exists. For environments and API keys from another org we return 404, because there the caller is already a member and the id simply does not belong to their org.

### Day 1 — API keys and invites
**What it is:** SDK keys per environment, and email invites that add a member with a role.
**Why it exists:** apps need a key to read flags, and teams need to add people safely.

**Q: How do you store API keys?**
The full key (`ss_...`, 24 random bytes) is shown once. We store its SHA-256 hash and a 10-character prefix for the UI. Like a GitHub token: if you lose it, you create a new one. Trade-off: support cannot recover a lost key.

**Q: What stops someone using an invite meant for another person?**
`InviteService.accept` checks that the logged-in user's email matches the invited email, that the invite is not used or expired (7 days), and that the user is not already a member. The invite code is emailed, and only its hash is stored. Trade-off: the code is pasted by hand until the dashboard has an invite link. You cannot invite as OWNER.

### Day 1 — Flags, per-environment configs and optimistic locking (`flag/`)
**What it is:** a flag has variants and one config per environment (development, staging, production), each with rules and an allow list.
**Why it exists:** teams roll out to production carefully but test freely in development, and two admins may edit at the same time.

**Q: Two admins edit the same flag at the same time. What happens?**
Each `FlagConfig` has a version number (`@Version`). The client sends the version it last read in the `If-Match` header. `FlagService.updateConfig` compares it and returns 409 if it is stale, so nobody silently overwrites someone else's change. If two saves happen in the same instant, Hibernate's version check catches the second one and we map that to 409 too. Trade-off: the user must reload and redo their change. We chose that over last-write-wins, which loses work without telling anyone.

**Q: How do you validate rules?**
`RuleConverter` turns the JSON rule into the evaluator library's `Condition` and `RolloutStrategy` objects. Building them is the validation: the library rejects splits that do not add up to 100, and we reject unknown variants and bad conditions. Bad rules return 400 and nothing is saved. Trade-off: the JSON shape is our own format, so the JS SDK will need the same format.

**Q: Why store rules as JSON text and not in tables?**
Rules are a tree (AND/OR of conditions) that is always read and written as a whole. JSON text keeps one row per config and is simple. Trade-off: MySQL cannot query inside the rules efficiently, which is fine because we never search by rule content.

### Day 1 — Evaluator library and bucketing (`libs/evaluator-java`)
**What it is:** pure Java code that decides which variant a user gets.
**Why it exists:** the same logic must run in the server and in the SDK, and it must be fast and easy to test.

**Q: How do you make sure the same user always gets the same variant?**
`Bucketer` hashes the flag key, the flag's salt and the user id with MurmurHash into a bucket from 0 to 9999. The same inputs always give the same bucket, on any server. The salt is fixed when the flag is created and never changes. `BucketerTest` checks shared test vectors, and 1 million users split within half a percent of the target.

**Q: What happens to existing users when you raise a rollout from 20% to 30%?**
Nobody loses the new feature. The treatment variant owns buckets 0 to 1999, and raising it to 30% only adds buckets 2000 to 2999. `raisingRolloutNeverRemovesExistingUsers` tests this. Trade-off: the variant order in a split must never be reordered, or buckets move.


## Behavioural stories
- A hard bug I fixed: (from CHALLENGES.md)
- A trade-off I made: (from docs/adr)
- Something I would do differently: 
