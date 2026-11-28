import type { Condition, EvalResult, FlagConfig, Operator, Serve, User } from "./types";

/**
 * Port of libs/evaluator-java. It must give the same answers as the Java code:
 * the tests read the same bucketing-vectors.csv that the Java tests use.
 */

const BUCKETS = 10_000;

/** MurmurHash3 x86 32-bit of the UTF-8 bytes of the text, seed 0. Returns an unsigned number. */
export function murmur3(text: string): number {
  const data = new TextEncoder().encode(text);
  const c1 = 0xcc9e2d51;
  const c2 = 0x1b873593;
  let h = 0;
  const blocks = data.length >> 2;

  for (let i = 0; i < blocks; i++) {
    let k = data[i * 4]! | (data[i * 4 + 1]! << 8) | (data[i * 4 + 2]! << 16) | (data[i * 4 + 3]! << 24);
    k = Math.imul(k, c1);
    k = (k << 15) | (k >>> 17);
    k = Math.imul(k, c2);
    h ^= k;
    h = (h << 13) | (h >>> 19);
    h = (Math.imul(h, 5) + 0xe6546b64) | 0;
  }

  const tail = blocks * 4;
  const rest = data.length & 3;
  if (rest > 0) {
    let k = 0;
    if (rest === 3) k ^= data[tail + 2]! << 16;
    if (rest >= 2) k ^= data[tail + 1]! << 8;
    k ^= data[tail]!;
    k = Math.imul(k, c1);
    k = (k << 15) | (k >>> 17);
    k = Math.imul(k, c2);
    h ^= k;
  }

  h ^= data.length;
  h ^= h >>> 16;
  h = Math.imul(h, 0x85ebca6b);
  h ^= h >>> 13;
  h = Math.imul(h, 0xc2b2ae35);
  h ^= h >>> 16;
  return h >>> 0;
}

/** A fixed bucket 0..9999 for this flag, salt and user. */
export function bucket(flagKey: string, salt: string, userId: string): number {
  return murmur3(`${flagKey}:${salt}:${userId}`) % BUCKETS;
}

function sameText(actual: unknown, expected: unknown): boolean {
  return expected != null && String(actual) === String(expected);
}

function toNumber(value: unknown): number {
  const text = String(value).trim();
  return text === "" ? NaN : Number(text); // NaN makes both GT and LT false
}

/** A missing attribute never matches, not even NEQ or NOT_IN. */
function testOperator(op: Operator, actual: unknown, expected: unknown): boolean {
  if (actual == null) return false;
  switch (op) {
    case "EQ":
      return sameText(actual, expected);
    case "NEQ":
      return !sameText(actual, expected);
    case "IN":
      return Array.isArray(expected) && expected.some((v) => sameText(actual, v));
    case "NOT_IN":
      return Array.isArray(expected) && !expected.some((v) => sameText(actual, v));
    case "CONTAINS":
      return String(actual).includes(String(expected));
    case "GT":
      return toNumber(actual) > toNumber(expected);
    case "LT":
      return toNumber(actual) < toNumber(expected);
    default:
      return false;
  }
}

export function matches(condition: Condition, attributes: Record<string, unknown>): boolean {
  switch (condition.type) {
    case "attribute":
      return testOperator(condition.op as Operator, attributes[condition.name ?? ""], condition.value);
    case "all":
      return (condition.children ?? []).every((c) => matches(c, attributes));
    case "any":
      return (condition.children ?? []).some((c) => matches(c, attributes));
    default:
      return false;
  }
}

/** Fixed variant, or a percentage split by bucket. Order never changes, so raising a % only adds users. */
function pick(serve: Serve, bucketNumber: number): string {
  if (serve.variant != null) return serve.variant;
  const split = serve.split ?? [];
  let upper = 0;
  for (const a of split) {
    upper += a.percent * 100; // percent -> buckets out of 10000
    if (bucketNumber < upper) return a.variant;
  }
  return split[split.length - 1]?.variant ?? "";
}

/** Order: flag off -> allow list -> first matching rule -> default. Same as FlagEvaluator in Java. */
export function evaluate(flag: FlagConfig, user: User): EvalResult {
  if (!flag.enabled) return { variant: flag.offVariant, reason: "FLAG_OFF", ruleIndex: -1 };

  const listed = flag.allowList?.[user.id];
  if (listed != null) return { variant: listed, reason: "ALLOW_LIST", ruleIndex: -1 };

  const rules = flag.rules ?? [];
  for (let i = 0; i < rules.length; i++) {
    const rule = rules[i]!;
    if (matches(rule.when, user.attributes ?? {})) {
      return {
        variant: pick(rule.serve, bucket(flag.key, flag.salt, user.id)),
        reason: "RULE_MATCH",
        ruleIndex: i,
      };
    }
  }
  return { variant: flag.defaultVariant, reason: "DEFAULT", ruleIndex: -1 };
}
