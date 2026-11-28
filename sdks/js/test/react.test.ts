import { createElement } from "react";
import { renderToString } from "react-dom/server";
import { describe, expect, it, vi } from "vitest";
import { init } from "../src/client";
import { ShipSafeProvider, useFlag } from "../src/react";

function clientWithCachedFlag(variantEnabled: boolean) {
  const cached = { version: 3, flags: [{ key: "new-checkout", enabled: variantEnabled, defaultVariant: "on", offVariant: "off", salt: "s", allowList: {}, rules: [], version: 1 }] };
  return init({
    apiKey: "ss_testkey123456",
    baseUrl: "http://api",
    user: { id: "u1" },
    mode: "polling",
    fetch: vi.fn(async () => { throw new Error("offline"); }) as unknown as typeof fetch,
    storage: { getItem: () => JSON.stringify(cached), setItem: () => undefined },
  });
}

function Checkout() {
  return createElement("span", null, useFlag("new-checkout") === "on" ? "new checkout" : "old checkout");
}

describe("useFlag", () => {
  it("renders the variant for the flag", () => {
    const html = renderToString(createElement(ShipSafeProvider, { client: clientWithCachedFlag(true) }, createElement(Checkout)));
    expect(html).toContain("new checkout");
  });

  it("renders the off variant when the flag is off", () => {
    const html = renderToString(createElement(ShipSafeProvider, { client: clientWithCachedFlag(false) }, createElement(Checkout)));
    expect(html).toContain("old checkout");
  });

  it("explains the mistake when there is no provider", () => {
    expect(() => renderToString(createElement(Checkout))).toThrow("ShipSafeProvider");
  });
});
