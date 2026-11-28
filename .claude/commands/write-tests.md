---
description: Write focused tests for a class or feature
argument-hint: <class or feature name>
---
Write tests for: $ARGUMENTS

- Test behaviour, not private details. Name tests like `returns409WhenVersionIsStale`.
- Cover: happy path, edge cases, failure cases. For rules and bucketing, include large-sample tests (e.g. 1 million users).
- Java: JUnit 5 + Mockito; plain unit tests unless a real database is truly needed.
- TypeScript: Vitest.
- Keep each test short and readable. Run them and report results.
