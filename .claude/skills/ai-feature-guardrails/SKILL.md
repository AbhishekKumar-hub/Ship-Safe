---
name: ai-feature-guardrails
description: Rules for building ShipSafe AI features with Spring AI - free models, grounding, validation, agent loop limits, prompt files and evals. Use whenever creating or changing anything under the ai/ package or MCP tools.
---
# AI feature rules (ShipSafe)

## Core rule
**Code does the facts and the math. AI does the language and the reasoning.** AI never changes production data on its own.

## Models (free only)
- Local: Ollama (`qwen2.5:7b`, or `llama3.2:3b` on smaller machines).
- Deployed demo: Gemini API free tier. Backup: Groq free tier.
- All calls go through one Spring AI `ChatClient` bean, so switching models is a config change.
- Free-tier data may be used by the provider: send only demo data, never real personal data.

## Features in Phase 1
1. **English → targeting rule**: structured output into a Java record; `RuleValidator` checks the schema,
   that every attribute and flag key exists, and the percentages add up. One retry on invalid output.
   Result is a **preview**; the user clicks save.
2. **Experiment explainer**: receives numbers already computed by code (rates, uplift, p-value, SRM).
   It may not invent or recalculate numbers.
3. **Incident agent**: tool calling with `flagHistory`, `errorRates`, `auditLog`, `recentChanges`.
   Limits: max 6 steps, 60 s timeout, stop if the same tool is called twice with the same input.
   Final report JSON: cause, evidence (each tied to a tool result), confidence, next step.
   After the report, code checks that flag names exist and numbers match tool results.
4. **MCP server**: tools `list_flags`, `toggle_flag`, `get_experiment_results`, using a scoped API key.

## Prompts
- Stored in `src/main/resources/prompts/<name>.v<N>.md`, loaded by `PromptRepository`.
- Never edit a prompt in place once used in an eval; create `v<N+1>`.

## Reliability and cost
- Resilience4j-style timeout + fallback: if the LLM fails, the product still works and the UI shows "AI unavailable".
- Log tokens and latency per call (Micrometer metrics) for the AI section of PERFORMANCE.md.

## Evals
- `ai-evals/rule-eval.json`: 30 English prompts with the expected rule JSON.
- An eval runner prints exact-match accuracy %. Record the result and prompt version in `docs/PERFORMANCE.md`.
