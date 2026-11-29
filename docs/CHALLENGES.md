# Challenges and how they were solved

Only real problems hit in this repo go here. Each one becomes an interview story.

## Format
### <Short title>
- **Situation:** what we were doing
- **Problem:** what went wrong (with the error or symptom)
- **Cause:** why it happened
- **Options considered:** 2-3 options
- **Fix:** what we chose and why
- **Proof:** the test or measurement that shows it works

## Entries
<!-- add entries below -->
### Hibernate tenant filter does not cover `findById`
- **Situation:** Adding a "tenant" filter so a query that forgets `org_id` still cannot read another organization's rows.
- **Problem:** `projects.findAll()` was filtered, but `projects.findById(otherOrgsId)` still returned the other org's project.
- **Cause:** Hibernate filters are added to queries only. Loading by primary key skips them.
- **Options considered:** (1) Trust the filter alone. (2) Ban `findById` on tenant tables and use `findByIdAndOrgId`. (3) Row-level security in the database (MySQL has none).
- **Fix:** Use both. The filter is a safety net for queries, and every lookup by id uses `findByIdAndOrgId`. OrgAccess switches the filter on only after it has checked the caller is a member.
- **Proof:** `TenantFilterTest.findByIdIsNotCoveredByTheFilter` shows the gap. `filterHidesOtherOrgsRowsEvenForAQueryThatForgotOrgId` and `orgAccessSwitchesTheFilterOnForTheCallersOrg` show the filter working.

### Malformed JSON returned 500
- **Situation:** Writing the flag API tests.
- **Problem:** A request body like `{not json` got `500 INTERNAL_ERROR` instead of 400.
- **Cause:** Our catch-all `@ExceptionHandler(Exception.class)` also caught Spring's own `HttpMessageNotReadableException`.
- **Options considered:** Remove the catch-all, or keep it and add explicit handlers.
- **Fix:** Keep it, add a handler for unreadable bodies, and pass through Spring errors that already carry a status (`ErrorResponse`).
- **Proof:** `FlagApiTest.missingOrMalformedInputGives400NotAServerError`.

### shadcn input lost its ref on React 18 (form always empty)
- **Situation:** Building the login form with react-hook-form and the shadcn `Input`.
- **Problem:** A valid email like `a@x.com` always failed with "Enter a valid email". The input showed the right text.
- **Cause:** The shadcn code is written for React 19, where `ref` is a normal prop. We use React 18, where a function component does not get `ref`. react-hook-form could not read the field, so it validated `undefined`.
- **Options considered:** (1) Move the dashboard to React 19. (2) Use `Controller` for every field. (3) Wrap `Input` in `forwardRef`.
- **Fix:** Option 3, in one file. CLAUDE.md pins React 18, so a version change needed a separate decision.
- **Proof:** `LoginPage.test.tsx` types a valid email and expects the code step. It failed before the fix and passes after.

### Refresh cookie scoped to one path, but logout needed the cookie
- **Situation:** Moving the refresh token from the JSON body to an httpOnly cookie with `Path=/v1/auth/refresh` (so only that endpoint receives it).
- **Problem:** A `POST /v1/auth/logout` would never receive the cookie, so the server could not revoke the token. Without a server logout, a page reload signed the user back in.
- **Cause:** Cookie paths match by prefix of the request URL, and `/v1/auth/logout` is not under `/v1/auth/refresh`.
- **Options considered:** (1) Widen the cookie to `/v1/auth`. (2) Logout only in the browser. (3) Use `DELETE /v1/auth/refresh`.
- **Fix:** Option 3. It keeps the narrow scope and revokes the token on the server.
- **Proof:** `RefreshCookieTest` (cookie flags, rotation, logout clears the cookie) and a live run: a copy of the cookie taken before logout got 401 after logout.

### Rollout slider would have given the wrong variant to new flags
- **Situation:** Checking the editor's requests against the real server.
- **Problem:** A new flag starts with `defaultVariant: "on"` and `offVariant: "off"`. The editor chose "the variant that is not the default" as the rollout variant, which is `off`. A 25% rollout would have handed `off` to 25% of users.
- **Cause:** Unit tests used a flag with default `off`, so they never showed it. Only the live check with a real flag did.
- **Options considered:** (1) Auto-change the default variant when the slider moves. (2) Pick the rollout variant as "not the off variant" and ask the user to set the default first.
- **Fix:** Option 2, with a clear message. No hidden changes to settings.
- **Proof:** `configDraft.test.ts` and a `FlagDetailPage` test that use the server's real defaults.


## Watch list (known traps in this kind of system; move to Entries only if we actually hit them)
- Same user getting different variants on different servers (bucketing)
- Raising rollout % reshuffling users
- Two admins editing the same flag at once
- SSE working locally but breaking behind Nginx (buffering, timeouts)
- SDK missing updates while offline
- Thundering herd when many SDKs reconnect at once
- Duplicate events from SDK retries
- Event lost between DB save and Kafka send
- Guardrail firing on tiny spikes
- AI inventing flag names or numbers
