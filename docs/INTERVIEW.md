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

## Behavioural stories
- A hard bug I fixed: (from CHALLENGES.md)
- A trade-off I made: (from docs/adr)
- Something I would do differently: 
