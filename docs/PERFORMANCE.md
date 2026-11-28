# Performance

Every number here was measured on this repo. Nothing is estimated.

**Test machine:** Apple M1 Mac, Docker Desktop, all services local. Tool: k6. Each run repeated 3 times, median shown.
Every optimization has an on/off switch, so both versions are measured on the same machine with the same load.

## Planned comparisons (Phase 1)
| # | Comparison | Switch | Before | After | Change |
|---|---|---|---|---|---|
| 1 | Config API: cache off vs on (p95) | `shipsafe.perf.config-cache-enabled` | _ | _ | _ |
| 2 | Updates: 5 s polling vs SSE (requests/min) | SDK `mode` | _ | _ | _ |
| 3 | Events: batch 1 vs 100 (events/s) | SDK `batchSize` | _ | _ | _ |
| 4 | Flag check: remote call vs in-memory (time per check) | — | _ | _ | _ |
| 5 | Dashboard Lighthouse score | lazy routes, virtual list | _ | _ | _ |
| 6 | AI English → rule accuracy (30 cases) | prompt version | _ | _ | _ |

## Entries
<!-- Add one entry per comparison using the template in .claude/skills/measure-performance/SKILL.md -->
