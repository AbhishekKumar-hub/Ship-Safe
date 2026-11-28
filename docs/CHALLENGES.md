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
