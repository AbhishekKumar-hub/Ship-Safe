import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { fakeApi, json, renderApp } from "@/test-utils";
import FlagsPage from "./FlagsPage";

const routes = [{ path: "/orgs/:orgId/projects/:projectId/flags", element: <FlagsPage /> }];
const URL_ = "/orgs/1/projects/2/flags";
const flag = (id: number, key: string, name: string) => ({ id, projectId: 2, key, name, variants: ["off", "on"] });
const org = (role: string) => json([{ id: 1, name: "Acme", role }]);
const projects = () => json([{ id: 2, name: "Shop", key: "shop", environments: [] }]);

afterEach(() => vi.unstubAllGlobals());

it("lists flags and searches by name or key after a 300 ms pause", async () => {
  fakeApi({
    "GET /v1/orgs": () => org("OWNER"),
    "GET /v1/orgs/1/projects": projects,
    "GET /v1/orgs/1/projects/2/flags": () => json([flag(1, "new-checkout", "New checkout"), flag(2, "dark-mode", "Dark mode")]),
  });
  renderApp(routes, URL_);

  expect(await screen.findByText("New checkout")).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText("Search flags"), "dark");
  expect(screen.getByText("New checkout")).toBeInTheDocument(); // not filtered yet: still inside the debounce
  await waitFor(() => expect(screen.queryByText("New checkout")).not.toBeInTheDocument());
  expect(screen.getByText("Dark mode")).toBeInTheDocument();

  await userEvent.clear(screen.getByLabelText("Search flags"));
  await userEvent.type(screen.getByLabelText("Search flags"), "zzz");
  expect(await screen.findByText('No flag matches "zzz".')).toBeInTheDocument();
});

it("shows an empty state with the next step", async () => {
  fakeApi({
    "GET /v1/orgs": () => org("OWNER"),
    "GET /v1/orgs/1/projects": projects,
    "GET /v1/orgs/1/projects/2/flags": () => json([]),
  });
  renderApp(routes, URL_);
  expect(await screen.findByText(/No flags yet/)).toBeInTheDocument();
});

it("shows an error with a retry button that loads the list", async () => {
  let fail = true;
  fakeApi({
    "GET /v1/orgs": () => org("OWNER"),
    "GET /v1/orgs/1/projects": projects,
    "GET /v1/orgs/1/projects/2/flags": () => (fail ? json({ code: "INTERNAL_ERROR" }, 500) : json([flag(1, "a-flag", "A flag")])),
  });
  renderApp(routes, URL_);
  expect(await screen.findByText("Could not load the flags.")).toBeInTheDocument();
  fail = false;
  await userEvent.click(screen.getByRole("button", { name: "Retry" }));
  expect(await screen.findByText("A flag")).toBeInTheDocument();
});

it("hides New flag from a viewer", async () => {
  fakeApi({
    "GET /v1/orgs": () => org("VIEWER"),
    "GET /v1/orgs/1/projects": projects,
    "GET /v1/orgs/1/projects/2/flags": () => json([]),
  });
  renderApp(routes, URL_);
  await screen.findByText(/No flags yet/);
  expect(screen.queryByRole("button", { name: "New flag" })).not.toBeInTheDocument();
});

it("creates a flag: the key follows the name, and the request has the right body", async () => {
  const calls = fakeApi({
    "GET /v1/orgs": () => org("DEVELOPER"),
    "GET /v1/orgs/1/projects": projects,
    "GET /v1/orgs/1/projects/2/flags": () => json([]),
    "POST /v1/orgs/1/projects/2/flags": () => json(flag(9, "new-checkout", "New checkout"), 201),
  });
  renderApp(routes, URL_);
  await userEvent.click(await screen.findByRole("button", { name: "New flag" }));
  const dialog = await screen.findByRole("dialog");

  await userEvent.type(within(dialog).getByLabelText("Name"), "New Checkout");
  expect(within(dialog).getByLabelText("Key")).toHaveValue("new-checkout");
  await userEvent.click(within(dialog).getByRole("button", { name: "Create flag" }));

  await waitFor(() => expect(calls.some((c) => c.method === "POST")).toBe(true));
  const post = calls.find((c) => c.method === "POST")!;
  expect(await post.json()).toEqual({ key: "new-checkout", name: "New Checkout" });
  expect(post.headers.get("Authorization")).toBe("Bearer test-token");
  await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
});

it("rejects a single variant before calling the server", async () => {
  const calls = fakeApi({
    "GET /v1/orgs": () => org("OWNER"),
    "GET /v1/orgs/1/projects": projects,
    "GET /v1/orgs/1/projects/2/flags": () => json([]),
  });
  renderApp(routes, URL_);
  await userEvent.click(await screen.findByRole("button", { name: "New flag" }));
  const dialog = await screen.findByRole("dialog");
  await userEvent.type(within(dialog).getByLabelText("Name"), "Solo");
  await userEvent.type(within(dialog).getByLabelText(/Variants/), "only");
  await userEvent.click(within(dialog).getByRole("button", { name: "Create flag" }));
  expect(await within(dialog).findByText(/at least two variants/)).toBeInTheDocument();
  expect(calls.some((c) => c.method === "POST")).toBe(false);
});
