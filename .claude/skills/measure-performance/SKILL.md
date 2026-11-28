---
name: measure-performance
description: The honest way to measure, optimize and record performance in ShipSafe - on/off switches, k6 load tests, what to report and the PERFORMANCE.md format. Use whenever adding an optimization or writing any performance number.
---
# Measuring performance honestly

## The rule
Never write a number that was not measured on this repo. A small real gain is better than a big fake one.

## Method
1. **Build both versions behind a switch.** Example: `shipsafe.perf.config-cache-enabled=true|false`,
   SDK `mode: "sse" | "polling"`, SDK `batchSize: 1 | 100`.
2. **Fix the setup:** same machine (Abhishek's M1 Mac, Docker), same data size, same virtual users, same duration.
3. **Warm up** the JVM for 30 seconds before measuring.
4. **Run each version 3 times**, use the median.
5. **Report p50 / p95 / p99** (not averages), requests per second, error rate, and supporting counts
   (DB queries, Redis hits, events written).
6. **Record** in `docs/PERFORMANCE.md` with the template below, plus a Grafana screenshot if useful.

## Phase 1 comparisons
| # | Comparison | Switch | Main metric |
|---|---|---|---|
| 1 | Config API cache off vs on | `shipsafe.perf.config-cache-enabled` | p95 latency, DB queries per request |
| 2 | Polling every 5 s vs SSE | SDK `mode` | requests per minute, time for a change to reach the app |
| 3 | Event batch size 1 vs 100 | SDK `batchSize` | events per second, DB writes |
| 4 | Remote flag check vs in-memory SDK | k6 calling `/v1/evaluate` vs SDK benchmark | time per check |

## k6 script shape
```javascript
import http from 'k6/http';
import { check } from 'k6';
export const options = { vus: 50, duration: '60s' };
export default function () {
  const res = http.get(`${__ENV.BASE_URL}/v1/sdk/config`, { headers: { 'X-Api-Key': __ENV.API_KEY } });
  check(res, { 'status 200 or 304': (r) => r.status === 200 || r.status === 304 });
}
```
Run: `k6 run -e BASE_URL=http://localhost:8080 -e API_KEY=... load-tests/config-api.js`

## PERFORMANCE.md entry template
```markdown
### <Name of optimization>
- Test: k6, <VUs> virtual users, <duration>, <data size>, M1 Mac + Docker
- Before (<switch off>): p50 __ ms, p95 __ ms, p99 __ ms, __ req/s, errors __%
- After (<switch on>):  p50 __ ms, p95 __ ms, p99 __ ms, __ req/s, errors __%
- Change: <what changed, one line>
- Why it is faster: <one or two lines>
- Trade-off: <what we gave up and how we handle it>
```

## Resume line shape
"Cut <metric> by X% (<before> → <after>) by <change>, measured with k6 at <load>."
