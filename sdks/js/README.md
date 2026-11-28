# @shipsafe/sdk

Feature flags for browsers (built for bundlers such as Vite). Flags are decided in memory, so `isOn` never calls the network.

```ts
import { init } from "@shipsafe/sdk";

const client = init({ apiKey: "ss_...", baseUrl: "http://localhost:8080", user: { id: "user-42", attributes: { plan: "premium" } } });
await client.ready;                       // first load done (or failed: cached flags are used)
client.isOn("new-checkout");              // true when the variant is "on"
client.getVariant("pricing", "control");  // any variant, with a fallback
client.track("purchase", { amount: 30 }); // batched and sent to /v1/sdk/events
```

React: wrap the app in `<ShipSafeProvider client={client}>`, then `useFlag("new-checkout") === "on"` (from `@shipsafe/sdk/react`).

| Option | Default | Meaning |
|---|---|---|
| `mode` | `"stream"` | `"stream"` = live updates (SSE). `"polling"` = ask again every `pollIntervalMs` |
| `pollIntervalMs` | 5000 | polling interval |
| `eventBatchSize` | 20 | events per request (1 = one request per event) |
| `eventFlushIntervalMs` | 5000 | send a half-full batch after this long |
| `defaults` | none | variant to use for a flag that is unknown |

The last config is saved in `localStorage`, so flags still work offline. If the stream drops, the SDK reconnects with exponential backoff (1 s up to 30 s, with jitter) and asks only for changes since its last version.

`bucket()` must give the same number as `libs/evaluator-java`. `test/evaluator.test.ts` reads `libs/evaluator-java/src/test/resources/bucketing-vectors.csv`, the same file the Java tests use.

Run the tests: `npm test`.
