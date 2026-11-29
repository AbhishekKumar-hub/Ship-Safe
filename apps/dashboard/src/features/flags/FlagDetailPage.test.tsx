import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { fakeApi, json, renderApp } from "@/test-utils";
import FlagDetailPage from "./FlagDetailPage";

const routes = [{ path: "/orgs/:orgId/projects/:projectId/flags/:flagId", element: <FlagDetailPage /> }];
const URL_ = "/orgs/1/projects/2/flags/9";
const config = (id: number, envId: number, over: object = {}) => ({
  id, environmentId: envId, enabled: false, defaultVariant: "off", offVariant: "off", allowList: {}, rules: [], version: 0, updatedAt: "", ...over,
});
const envs = [{ id: 10, name: "development" }, { id: 11, name: "staging" }, { id: 12, name: "production" }];

function world(role = "OWNER", configs = [config(100, 10), config(101, 11), config(102, 12)], extra: Record<string, () => Response> = {}) {
  return fakeApi({
    "GET /v1/orgs": () => json([{ id: 1, name: "Acme", role }]),
    "GET /v1/orgs/1/projects": () => json([{ id: 2, name: "Shop", key: "shop", environments: envs }]),
    "GET /v1/orgs/1/projects/2/flags": () => json([{ id: 9, projectId: 2, key: "new-checkout", name: "New checkout", variants: ["off", "on"] }]),
    "GET /v1/orgs/1/flags/9/configs": () => json(configs),
    ...extra,
  });
}

afterEach(() => vi.unstubAllGlobals());

it("shows one tab per environment and each tab has its own settings", async () => {
  world("OWNER", [config(100, 10), config(101, 11, { enabled: true }), config(102, 12)]);
  renderApp(routes, URL_);
  expect(await screen.findByRole("tab", { name: "development" })).toBeInTheDocument();
  expect(screen.getByRole("tab", { name: "staging" })).toBeInTheDocument();
  expect(screen.getByRole("tab", { name: "production" })).toBeInTheDocument();
  expect(screen.getByRole("switch", { name: "Enabled" })).not.toBeChecked();
  await userEvent.click(screen.getByRole("tab", { name: "staging" }));
  expect(screen.getByRole("switch", { name: "Enabled" })).toBeChecked();
});

it("saves with the version in If-Match and the new settings in the body, then shows the new version's state", async () => {
  const calls = world("OWNER", undefined, {
    "PUT /v1/orgs/1/flags/9/configs/100": () => json(config(100, 10, { enabled: true, version: 1 })),
  });
  renderApp(routes, URL_);
  const save = await screen.findByRole("button", { name: "Save" });
  expect(save).toBeDisabled(); // nothing changed yet

  await userEvent.click(screen.getByRole("switch", { name: "Enabled" }));
  expect(screen.getByText("Unsaved changes")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Save" }));

  await waitFor(() => expect(calls.some((c) => c.method === "PUT")).toBe(true));
  const put = calls.find((c) => c.method === "PUT")!;
  expect(put.headers.get("If-Match")).toBe("0");
  expect(await put.json()).toEqual({ enabled: true, defaultVariant: "off", offVariant: "off", allowList: {}, rules: [] });
  await waitFor(() => expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument());
  expect(screen.getByRole("switch", { name: "Enabled" })).toBeChecked();
});

it("on a stale version (409) keeps the edits, says so, and Reload latest shows the other admin's version", async () => {
  // another admin saved first: the server is now at version 1 and has a rule
  const theirRule = { when: { type: "all", children: [{ type: "attribute", name: "country", op: "EQ", value: "IN" }] }, serve: { variant: "on" } };
  let serverConfigs = [config(100, 10), config(101, 11), config(102, 12)];
  world("OWNER", undefined, {
    "GET /v1/orgs/1/flags/9/configs": () => json(serverConfigs),
    "PUT /v1/orgs/1/flags/9/configs/100": () => {
      serverConfigs = [config(100, 10, { version: 1, rules: [theirRule] }), config(101, 11), config(102, 12)];
      return json({ code: "CONFLICT", message: "stale" }, 409);
    },
  });
  renderApp(routes, URL_);
  await userEvent.click(await screen.findByRole("switch", { name: "Enabled" }));
  await userEvent.click(screen.getByRole("button", { name: "Save" }));

  expect(await screen.findByText(/Someone else changed this flag/)).toBeInTheDocument();
  expect(screen.getByRole("switch", { name: "Enabled" })).toBeChecked(); // my edit is kept
  expect(screen.getByText("Unsaved changes")).toBeInTheDocument();
  expect(screen.queryByLabelText("Rule 1 attribute 1")).not.toBeInTheDocument(); // their rule is not shown yet

  await userEvent.click(screen.getByRole("button", { name: /Reload latest/ }));
  expect(await screen.findByLabelText("Rule 1 attribute 1")).toHaveValue("country"); // now it is
  expect(screen.getByRole("switch", { name: "Enabled" })).not.toBeChecked(); // my edit is dropped
  expect(screen.queryByText("Unsaved changes")).not.toBeInTheDocument();
});

it("kill switch asks first, then turns the flag off without a version", async () => {
  const calls = world("OWNER", [config(100, 10, { enabled: true, version: 4 }), config(101, 11), config(102, 12)], {
    "POST /v1/orgs/1/flags/9/configs/100/kill": () => json(config(100, 10, { enabled: false, version: 5 })),
  });
  renderApp(routes, URL_);
  await userEvent.click(await screen.findByRole("button", { name: "Kill switch" }));
  const dialog = await screen.findByRole("dialog");
  expect(calls.some((c) => c.method === "POST")).toBe(false); // nothing sent before the confirm
  await userEvent.click(within(dialog).getByRole("button", { name: "Turn off now" }));

  await waitFor(() => expect(screen.getByRole("switch", { name: "Enabled" })).not.toBeChecked());
  const kill = calls.find((c) => c.method === "POST")!;
  expect(kill.headers.get("If-Match")).toBeNull();
  expect(screen.getByRole("button", { name: "Kill switch" })).toBeDisabled(); // already off
});

it("the rollout slider changes the percent and saves it as a split rule", async () => {
  const calls = world("OWNER", undefined, { "PUT /v1/orgs/1/flags/9/configs/100": () => json(config(100, 10, { version: 1 })) });
  renderApp(routes, URL_);
  const slider = await screen.findByRole("slider", { name: "Rollout percent" });
  slider.focus();
  await userEvent.keyboard("{ArrowRight}{ArrowRight}{ArrowRight}");
  expect(screen.getByText("3%")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Save" }));
  await waitFor(() => expect(calls.some((c) => c.method === "PUT")).toBe(true));
  const body = await calls.find((c) => c.method === "PUT")!.json();
  expect(body.rules).toEqual([{
    when: { type: "all", children: [] },
    serve: { split: [{ variant: "on", percent: 3 }, { variant: "off", percent: 97 }] },
  }]);
});

it("on a new flag (the server starts it with default on), a rollout tells you to set the default first", async () => {
  const calls = world("OWNER", [config(100, 10, { defaultVariant: "on" }), config(101, 11), config(102, 12)]);
  renderApp(routes, URL_);
  const slider = await screen.findByRole("slider", { name: "Rollout percent" });
  slider.focus();
  await userEvent.keyboard("{ArrowRight}");
  await userEvent.click(screen.getByRole("button", { name: "Save" }));
  expect(await screen.findByText(/set the default variant to something else/)).toBeInTheDocument();
  expect(calls.some((c) => c.method === "PUT")).toBe(false);
});

it("adds a targeting rule, blocks an empty one, and sends a filled one", async () => {
  const calls = world("OWNER", undefined, { "PUT /v1/orgs/1/flags/9/configs/100": () => json(config(100, 10, { version: 1 })) });
  renderApp(routes, URL_);
  await userEvent.click(await screen.findByRole("button", { name: "Add rule" }));
  await userEvent.click(screen.getByRole("button", { name: "Save" }));
  expect(await screen.findByText(/empty attribute or value/)).toBeInTheDocument();
  expect(calls.some((c) => c.method === "PUT")).toBe(false);

  await userEvent.type(screen.getByLabelText("Rule 1 attribute 1"), "plan");
  await userEvent.type(screen.getByLabelText("Rule 1 value 1"), "premium");
  await userEvent.click(screen.getByRole("button", { name: "Save" }));
  await waitFor(() => expect(calls.some((c) => c.method === "PUT")).toBe(true));
  const body = await calls.find((c) => c.method === "PUT")!.json();
  expect(body.rules).toEqual([{
    when: { type: "all", children: [{ type: "attribute", name: "plan", op: "EQ", value: "premium" }] },
    serve: { variant: "on" },
  }]);
});

it("a viewer sees the settings but cannot change or save them", async () => {
  world("VIEWER");
  renderApp(routes, URL_);
  expect(await screen.findByRole("switch", { name: "Enabled" })).toBeDisabled();
  expect(screen.queryByRole("button", { name: "Save" })).not.toBeInTheDocument();
  expect(screen.queryByRole("button", { name: "Kill switch" })).not.toBeInTheDocument();
  expect(screen.queryByRole("button", { name: "Add rule" })).not.toBeInTheDocument();
});

it("shows an error with retry when the flag cannot be loaded", async () => {
  world("OWNER", undefined, { "GET /v1/orgs/1/flags/9/configs": () => json({ code: "INTERNAL_ERROR" }, 500) });
  renderApp(routes, URL_);
  expect(await screen.findByText("Could not load the flag.")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Retry" })).toBeInTheDocument();
});
