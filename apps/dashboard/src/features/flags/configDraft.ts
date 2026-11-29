import type { Condition, FlagConfig, Operator, Rule, UpdateConfigBody } from "./flagsApi";

/**
 * The editor works on a Draft: simple pieces a person can edit.
 * toDraft and toRequest convert to and from the API shape.
 *
 * A rule the editor cannot show (a split with conditions, nested AND/OR) is kept as "custom":
 * it is shown read-only and sent back unchanged, so saving never loses it.
 */
export type ConditionRow = { name: string; op: Operator; value: string };
export type DraftRule =
  | { kind: "targeting"; conditions: ConditionRow[]; variant: string }
  | { kind: "custom"; raw: Rule };

export type Draft = {
  enabled: boolean;
  defaultVariant: string;
  offVariant: string;
  rules: DraftRule[];
  rolloutVariant: string; // the variant that the rollout slider hands out
  rolloutPercent: number; // 0 = no rollout rule
  allowList: Record<string, string>;
};

export const OPERATORS: { op: Operator; label: string }[] = [
  { op: "EQ", label: "is" },
  { op: "NEQ", label: "is not" },
  { op: "IN", label: "is one of" },
  { op: "NOT_IN", label: "is not one of" },
  { op: "CONTAINS", label: "contains" },
  { op: "GT", label: "greater than" },
  { op: "LT", label: "less than" },
];

const isList = (op: Operator) => op === "IN" || op === "NOT_IN";

function toRow(c: Condition): ConditionRow | null {
  if (c.type !== "attribute" || !c.name || !c.op) return null;
  const value = Array.isArray(c.value) ? c.value.join(", ") : String(c.value ?? "");
  return { name: c.name, op: c.op, value };
}

/** One attribute, or an AND of attributes. Anything else returns null. */
function toRows(c: Condition): ConditionRow[] | null {
  if (c.type === "attribute") {
    const row = toRow(c);
    return row && [row];
  }
  if (c.type === "all" && c.children?.length) {
    const rows = c.children.map(toRow);
    return rows.every((r) => r !== null) ? (rows as ConditionRow[]) : null;
  }
  return null;
}

/** The rollout rule: "everyone", split between the rollout variant (first) and the rest. */
function asRollout(rule: Rule | undefined): { variant: string; percent: number } | null {
  const split = rule?.serve.split;
  const everyone = rule?.when.type === "all" && !rule.when.children?.length;
  return everyone && split?.length === 2 ? { variant: split[0].variant, percent: split[0].percent } : null;
}

export function toDraft(config: FlagConfig, variants: string[]): Draft {
  const rules = config.rules ?? [];
  const rollout = asRollout(rules[rules.length - 1]);
  const editable = rollout ? rules.slice(0, -1) : rules;
  return {
    enabled: config.enabled,
    defaultVariant: config.defaultVariant,
    offVariant: config.offVariant,
    allowList: config.allowList ?? {},
    // the variant to roll out is the "on" side: anything that is not the off variant
    rolloutVariant: rollout?.variant ?? variants.find((v) => v !== config.offVariant) ?? config.defaultVariant,
    rolloutPercent: rollout?.percent ?? 0,
    rules: editable.map((rule): DraftRule => {
      const rows = toRows(rule.when);
      return rows && rule.serve.variant ? { kind: "targeting", conditions: rows, variant: rule.serve.variant } : { kind: "custom", raw: rule };
    }),
  };
}

/** Returns an error text for the first problem, or null when the draft can be saved. */
export function validate(draft: Draft): string | null {
  for (const [i, rule] of draft.rules.entries()) {
    if (rule.kind === "custom") continue;
    if (rule.conditions.length === 0) return `Rule ${i + 1} needs at least one condition.`;
    if (rule.conditions.some((c) => !c.name.trim() || !c.value.trim())) return `Rule ${i + 1} has an empty attribute or value.`;
  }
  if (draft.rolloutPercent > 0 && draft.rolloutVariant === draft.defaultVariant) return `Everyone outside the rollout keeps the default variant. To roll out "${draft.rolloutVariant}", set the default variant to something else (for example "${draft.offVariant}").`;
  return null;
}

export function toRequest(draft: Draft): UpdateConfigBody {
  const rules: Rule[] = draft.rules.map((rule) =>
    rule.kind === "custom"
      ? rule.raw
      : {
          when: {
            type: "all",
            children: rule.conditions.map((c) => ({
              type: "attribute",
              name: c.name.trim(),
              op: c.op,
              value: isList(c.op) ? c.value.split(",").map((v) => v.trim()).filter(Boolean) : c.value.trim(),
            })),
          },
          serve: { variant: rule.variant },
        },
  );
  if (draft.rolloutPercent > 0) {
    // The rollout variant comes first. Raising the percent only adds new users and never moves existing ones.
    rules.push({
      when: { type: "all", children: [] },
      serve: {
        split: [
          { variant: draft.rolloutVariant, percent: draft.rolloutPercent },
          { variant: draft.defaultVariant, percent: 100 - draft.rolloutPercent },
        ],
      },
    });
  }
  return {
    enabled: draft.enabled,
    defaultVariant: draft.defaultVariant,
    offVariant: draft.offVariant,
    allowList: draft.allowList,
    rules,
  };
}
