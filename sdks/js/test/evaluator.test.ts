import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { bucket, evaluate, matches } from "../src/evaluator";
import type { Condition, FlagConfig } from "../src/types";

// The same file the Java tests (BucketerTest) read, so Java and JS always agree on buckets.
const vectorsFile = new URL("../../../libs/evaluator-java/src/test/resources/bucketing-vectors.csv", import.meta.url);

describe("bucketing", () => {
  const lines = readFileSync(vectorsFile, "utf8").split("\n").slice(1).filter((l: string) => l.trim() !== "");

  it("reads the shared vectors file", () => {
    expect(lines.length).toBeGreaterThanOrEqual(25);
  });

  it.each(lines.map((l: string): [string] => [l]))("gives the same bucket as Java: %s", (line: string) => {
    const [flagKey, salt, userId, expected] = line.split(",");
    expect(bucket(flagKey!, salt!, userId!)).toBe(Number(expected));
  });

  it("same user always gets the same bucket", () => {
    expect(bucket("f", "s", "user-1")).toBe(bucket("f", "s", "user-1"));
  });

  it("splits one million users within half a percent of the target", () => {
    let treatment = 0;
    for (let i = 0; i < 1_000_000; i++) {
      if (bucket("new-checkout", "a91f", `user-${i}`) < 2000) treatment++; // 20%
    }
    expect(Math.abs(treatment / 1_000_000 - 0.2)).toBeLessThan(0.005);
  });

  it("raising the rollout from 20% to 30% never removes a user who already had it", () => {
    for (let i = 0; i < 100_000; i++) {
      const b = bucket("new-checkout", "a91f", `user-${i}`);
      if (b < 2000) expect(b < 3000).toBe(true);
    }
  });
});

describe("evaluate (mirrors FlagEvaluatorTest in Java)", () => {
  // country IN [IN, US] AND plan = premium -> treatment
  const premiumInIndiaOrUs = {
    when: {
      type: "all",
      children: [
        { type: "attribute", name: "country", op: "IN", value: ["IN", "US"] },
        { type: "attribute", name: "plan", op: "EQ", value: "premium" },
      ],
    } as Condition,
    serve: { variant: "treatment" },
  };
  const flag = (enabled: boolean): FlagConfig => ({
    key: "new-checkout",
    enabled,
    defaultVariant: "control",
    offVariant: "control",
    salt: "a91f",
    allowList: { "qa-1": "treatment" },
    rules: [premiumInIndiaOrUs],
    version: 1,
  });
  const user = (id: string, country: string, plan: string) => ({ id, attributes: { country, plan } });

  it("matching user gets the rule variant", () => {
    expect(evaluate(flag(true), user("u1", "IN", "premium"))).toEqual({ variant: "treatment", reason: "RULE_MATCH", ruleIndex: 0 });
  });

  it("non-matching user gets the default", () => {
    expect(evaluate(flag(true), user("u2", "IN", "free")).reason).toBe("DEFAULT");
    expect(evaluate(flag(true), user("u2", "IN", "free")).variant).toBe("control");
  });

  it("allow list wins before rules", () => {
    expect(evaluate(flag(true), { id: "qa-1" })).toEqual({ variant: "treatment", reason: "ALLOW_LIST", ruleIndex: -1 });
  });

  it("disabled flag always returns the off variant", () => {
    expect(evaluate(flag(false), user("qa-1", "IN", "premium"))).toEqual({ variant: "control", reason: "FLAG_OFF", ruleIndex: -1 });
  });

  it("a percentage split uses the bucket: 20% treatment owns buckets 0..1999", () => {
    const split: FlagConfig = {
      ...flag(true),
      allowList: {},
      rules: [{ when: { type: "all", children: [] }, serve: { split: [{ variant: "treatment", percent: 20 }, { variant: "control", percent: 80 }] } }],
    };
    for (let i = 0; i < 200; i++) {
      const expected = bucket("new-checkout", "a91f", `user-${i}`) < 2000 ? "treatment" : "control";
      expect(evaluate(split, { id: `user-${i}` }).variant).toBe(expected);
    }
  });
});

describe("conditions and operators (mirror the Java tests)", () => {
  const attr = (name: string, op: Condition["op"], value: unknown): Condition => ({ type: "attribute", name, op, value });

  it("any matches when one child matches", () => {
    const indiaOrBeta: Condition = { type: "any", children: [attr("country", "EQ", "IN"), attr("beta", "EQ", true)] };
    expect(matches(indiaOrBeta, { country: "US", beta: "true" })).toBe(true);
    expect(matches(indiaOrBeta, { country: "US" })).toBe(false);
  });

  it("handles numbers, text and missing values", () => {
    expect(matches(attr("n", "GT", 5), { n: "7" })).toBe(true);
    expect(matches(attr("n", "LT", "5"), { n: 3 })).toBe(true);
    expect(matches(attr("n", "GT", 5), { n: "abc" })).toBe(false);
    expect(matches(attr("c", "NOT_IN", ["IN", "US"]), { c: "FR" })).toBe(true);
    expect(matches(attr("email", "CONTAINS", "@prism.com"), { email: "abhishek@prism.com" })).toBe(true);
    expect(matches(attr("plan", "EQ", "premium"), {})).toBe(false);
    expect(matches(attr("plan", "NEQ", "premium"), {})).toBe(false); // missing attribute never matches
  });

  it("an empty all matches everyone and an unknown type matches no one", () => {
    expect(matches({ type: "all", children: [] }, {})).toBe(true);
    expect(matches({ type: "nope" } as unknown as Condition, {})).toBe(false);
  });
});
