import { configureStore } from "@reduxjs/toolkit";
import { render } from "@testing-library/react";
import { Provider } from "react-redux";
import { createMemoryRouter, RouterProvider, type RouteObject } from "react-router-dom";
import { vi } from "vitest";
import { api } from "@/app/api";
import authReducer, { tokenSet } from "@/features/auth/authSlice";

type Handler = (req: Request) => Response | Promise<Response>;

export function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

/** A fake API. Keys look like "GET /v1/orgs". A request with no handler fails the test loudly. */
export function fakeApi(handlers: Record<string, Handler>) {
  const calls: Request[] = [];
  vi.stubGlobal("fetch", async (req: Request) => {
    calls.push(req.clone());
    const handler = handlers[`${req.method} ${new URL(req.url).pathname}`];
    if (!handler) throw new Error(`No fake handler for ${req.method} ${req.url}`);
    return handler(req);
  });
  return calls;
}

export function renderApp(routes: RouteObject[], at: string) {
  const store = configureStore({
    reducer: { auth: authReducer, [api.reducerPath]: api.reducer },
    middleware: (d) => d().concat(api.middleware),
  });
  store.dispatch(tokenSet("test-token"));
  const router = createMemoryRouter(routes, { initialEntries: [at] });
  render(<Provider store={store}><RouterProvider router={router} /></Provider>);
  return { store, router };
}
