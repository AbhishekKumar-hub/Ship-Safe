# 0002. Use hash bucketing (not random) to assign variants

- **Status:** accepted
- **Date:** 2026-11-26

## Context
A user must see the same variant on every server and every visit, and raising a rollout from 10% to 20% must not remove users who already had the feature.

## Options
1. Random number per request — different result each time. Rejected.
2. Store each user's variant in a database — consistent, but a DB call per check and huge storage.
3. Hash bucketing: `murmur3(flagKey + salt + userId) % 10000` — same input, same bucket, no storage.

## Decision
Hash bucketing. A user is in the rollout if their bucket is below the percentage, so raising the % only adds users.

## Consequences
Changing the salt reshuffles everyone, so the salt is fixed per flag. Proven by a 1-million-user test for stability and even split.
