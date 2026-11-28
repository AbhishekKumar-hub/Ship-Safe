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
