import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, it, vi } from "vitest";
import { fakeApi, json, renderApp } from "@/test-utils";
import HomeRedirect from "./HomeRedirect";

const routes = [
  { path: "/", element: <HomeRedirect /> },
  { path: "/orgs/:orgId", element: <HomeRedirect /> },
  { path: "/orgs/:orgId/projects/:projectId/flags", element: <p>flags page</p> },
];

afterEach(() => vi.unstubAllGlobals());

it("walks a new account through organization, then project, then to the flags", async () => {
  let orgs: unknown[] = [];
  let projects: unknown[] = [];
  const calls = fakeApi({
    "GET /v1/orgs": () => json(orgs),
    "POST /v1/orgs": () => { orgs = [{ id: 1, name: "Acme", role: "OWNER" }]; return json(orgs[0], 201); },
    "GET /v1/orgs/1/projects": () => json(projects),
    "POST /v1/orgs/1/projects": () => { projects = [{ id: 5, name: "My Shop", key: "my-shop", environments: [] }]; return json(projects[0], 201); },
  });
  const { router } = renderApp(routes, "/");

  await userEvent.type(await screen.findByLabelText("Organization name"), "Acme");
  await userEvent.click(screen.getByRole("button", { name: "Create organization" }));
  await userEvent.type(await screen.findByLabelText("Project name"), "My Shop");
  await userEvent.click(screen.getByRole("button", { name: "Create project" }));

  expect(await screen.findByText("flags page")).toBeInTheDocument();
  expect(router.state.location.pathname).toBe("/orgs/1/projects/5/flags");
  const projectPost = calls.find((c) => c.method === "POST" && c.url.endsWith("/projects"))!;
  expect(await projectPost.json()).toEqual({ name: "My Shop", key: "my-shop" });
});

it("goes straight to the first project of the chosen organization", async () => {
  fakeApi({
    "GET /v1/orgs": () => json([{ id: 1, name: "A", role: "OWNER" }, { id: 7, name: "B", role: "OWNER" }]),
    "GET /v1/orgs/7/projects": () => json([{ id: 3, name: "P", key: "p", environments: [] }]),
  });
  const { router } = renderApp(routes, "/orgs/7");
  await waitFor(() => expect(router.state.location.pathname).toBe("/orgs/7/projects/3/flags"));
});

it("shows an error with retry when the workspace cannot load", async () => {
  fakeApi({ "GET /v1/orgs": () => json({ code: "INTERNAL_ERROR" }, 500) });
  renderApp(routes, "/");
  expect(await screen.findByText("Could not load your workspace")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Retry" })).toBeInTheDocument();
});
