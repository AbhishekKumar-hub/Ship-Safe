---
name: react-dashboard-conventions
description: UI and frontend rules for the ShipSafe dashboard and demo store - look and feel, components, state, data fetching and performance. Use whenever creating or changing code in apps/ or the React hook in sdks/js.
---
# React conventions (ShipSafe)

## Look and feel
- Clean, professional, neutral. Think Linear / Vercel / Stripe dashboards.
- Colours: slate / zinc greys, one blue accent, green for "on", red for "off" / errors. **No purple gradients, no glowing effects, no emoji.**
- Components: shadcn/ui (Radix) + Tailwind. Use the existing components before writing new ones.
- Framer Motion only for small transitions (page fade, panel slide). Nothing that delays the user.
- Every page has: loading state (skeleton), empty state (one line + action), error state (message + retry).
- Accessible: labels on inputs, keyboard focus visible, colour is never the only signal.

## Structure
```
apps/dashboard/src/
  app/          store, router, providers
  features/     auth/, flags/, experiments/, audit/, incidents/, settings/  (page + components + api slice per feature)
  components/   shared UI
  lib/          helpers (format, http)
```

## State and data
- Server data: RTK Query (one api slice per feature, tags for cache invalidation).
- UI state only in Redux slices; form state in react-hook-form + zod.
- Never store tokens in localStorage in the dashboard; keep the access token in memory and refresh with the httpOnly cookie.

## Performance rules (they become resume numbers)
- Lazy-load every route (`React.lazy` + `Suspense`).
- Debounce search inputs (300 ms).
- Virtualize long lists (flags list).
- Keep bundle small: no heavy chart or date libraries beyond Recharts.
- Error boundary at the app root with a friendly fallback page.

## Demo store
Small and plain: product list, product page, checkout. Uses `@shipsafe/sdk` `useFlag("new-checkout")`.
Has a visible "inject errors" switch used in the demo.

## UI references (all free)
- **shadcn/ui Blocks** (ui.shadcn.com/blocks) and **shadcn Charts** (ui.shadcn.com/charts, built on Recharts):
  copy only the blocks we need: sidebar layout, login, data table, chart card.
- **shadcn-admin** (github.com/satnaing/shadcn-admin, MIT): look at its layout for the sidebar, tables and settings pages.
  Do NOT clone it: it uses TanStack Router and has far more pages than we need.
- **GrowthBook / Unleash** (open-source feature flag tools): look at their flag detail and experiment pages
  only to see what information a flag product shows. Never copy their code or branding.
- Avoid Dribbble-style and AI-generated templates (purple gradients, glow, heavy animation).

## Page budget (Phase 1: 7 pages, no more)
| Page | Built from |
|---|---|
| Login (email + OTP) | shadcn login block |
| Flags list | sidebar layout + data table block |
| Flag detail (env tabs, rules, rollout slider, kill switch, AI rule box) | tabs, card, slider, switch, form |
| Experiment results (+ AI summary) | chart card (shadcn Charts) + table |
| Incident reports | table + card |
| Audit log | data table |
| Settings (members, API keys) | tabs + table + dialog |
