import { expect, it } from "vitest";
import { toDraft, toRequest, validate } from "./configDraft";
import type { FlagConfig, Rule } from "./flagsApi";

const base: FlagConfig = { id: 1, environmentId: 1, enabled: true, defaultVariant: "off", offVariant: "off", rules: [], version: 3, updatedAt: "" };
const variants = ["off", "on"];
const premium: Rule = {
  when: { type: "all", children: [{ type: "attribute", name: "plan", op: "EQ", value: "premium" }] },
  serve: { variant: "on" },
};
const rollout = (percent: number): Rule => ({
  when: { type: "all", children: [] },
  serve: { split: [{ variant: "on", percent }, { variant: "off", percent: 100 - percent }] },
});

it("reads a targeting rule and the rollout rule into editor pieces", () => {
  const draft = toDraft({ ...base, rules: [premium, rollout(20)] }, variants);
  expect(draft.rules).toEqual([{ kind: "targeting", conditions: [{ name: "plan", op: "EQ", value: "premium" }], variant: "on" }]);
  expect(draft.rolloutPercent).toBe(20);
  expect(draft.rolloutVariant).toBe("on");
});

it("with no rollout rule, the slider is at 0 and rolls out the on side, not the off variant", () => {
  const draft = toDraft(base, variants);
  expect(draft.rolloutPercent).toBe(0);
  expect(draft.rolloutVariant).toBe("on");
  // a new flag from the server has default "on" and off "off": still roll out "on"
  expect(toDraft({ ...base, defaultVariant: "on" }, variants).rolloutVariant).toBe("on");
});

it("saving an unchanged draft sends the same rules back (round trip)", () => {
  const config = { ...base, rules: [premium, rollout(35)] };
  expect(toRequest(toDraft(config, variants)).rules).toEqual(config.rules);
});

it("puts the rollout variant first, so raising the percent never takes a variant away from a user", () => {
  const draft = { ...toDraft(base, variants), rolloutPercent: 10 };
  expect(toRequest(draft).rules).toEqual([rollout(10)]);
});

it("rollout 0 sends no rollout rule", () => {
  const draft = toDraft({ ...base, rules: [premium, rollout(20)] }, variants);
  expect(toRequest({ ...draft, rolloutPercent: 0 }).rules).toEqual([premium]);
});

it("keeps a rule it cannot edit, unchanged, and shows it as custom", () => {
  const custom: Rule = {
    when: { type: "any", children: [{ type: "attribute", name: "country", op: "EQ", value: "IN" }, { type: "attribute", name: "plan", op: "EQ", value: "pro" }] },
    serve: { variant: "on" },
  };
  const splitWithCondition: Rule = { when: premium.when, serve: { split: [{ variant: "on", percent: 20 }, { variant: "off", percent: 80 }] } };
  const draft = toDraft({ ...base, rules: [custom, splitWithCondition] }, variants);
  expect(draft.rules.map((r) => r.kind)).toEqual(["custom", "custom"]);
  expect(toRequest(draft).rules).toEqual([custom, splitWithCondition]);
});

it("turns 'is one of' into a list and trims values", () => {
  const draft = toDraft(base, variants);
  draft.rules = [{ kind: "targeting", variant: "on", conditions: [{ name: " country ", op: "IN", value: "IN, US ,, UK" }] }];
  expect(toRequest(draft).rules?.[0].when.children?.[0]).toEqual({ type: "attribute", name: "country", op: "IN", value: ["IN", "US", "UK"] });
  expect(toDraft({ ...base, rules: toRequest(draft).rules }, variants).rules[0]).toMatchObject({ conditions: [{ value: "IN, US, UK" }] });
});

it("rejects empty conditions and a rollout variant equal to the default", () => {
  const draft = toDraft(base, variants);
  expect(validate(draft)).toBeNull();
  expect(validate({ ...draft, rules: [{ kind: "targeting", variant: "on", conditions: [] }] })).toMatch(/at least one condition/);
  expect(validate({ ...draft, rules: [{ kind: "targeting", variant: "on", conditions: [{ name: "plan", op: "EQ", value: " " }] }] })).toMatch(/empty/);
  expect(validate({ ...draft, rolloutPercent: 10, rolloutVariant: "off" })).toMatch(/set the default variant to something else/);
});
