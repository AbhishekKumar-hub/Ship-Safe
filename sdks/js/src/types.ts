/** Shapes of the JSON that core-service sends (GET /v1/sdk/config and the SSE "config" event). */

export type Operator = "EQ" | "NEQ" | "IN" | "NOT_IN" | "CONTAINS" | "GT" | "LT";

export interface Condition {
  type: "attribute" | "all" | "any";
  name?: string;
  op?: Operator;
  value?: unknown;
  children?: Condition[];
}

export interface Allocation {
  variant: string;
  percent: number;
}

/** A rule serves one fixed variant, or a percentage split. */
export interface Serve {
  variant?: string;
  split?: Allocation[];
}

export interface Rule {
  when: Condition;
  serve: Serve;
}

export interface FlagConfig {
  key: string;
  enabled: boolean;
  defaultVariant: string;
  offVariant: string;
  salt: string;
  allowList?: Record<string, string>;
  rules?: Rule[];
  version: number;
}

export interface SdkConfig {
  version: number;
  flags: FlagConfig[];
}

export type Reason = "FLAG_OFF" | "ALLOW_LIST" | "RULE_MATCH" | "DEFAULT";

export interface EvalResult {
  variant: string;
  reason: Reason;
  ruleIndex: number;
}

export interface User {
  id: string;
  attributes?: Record<string, unknown>;
}
