import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Provider } from "react-redux";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { configureStore } from "@reduxjs/toolkit";
import { api } from "@/app/api";
import authReducer from "./authSlice";
import LoginPage from "./LoginPage";

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

function setup(fetchMock: ReturnType<typeof vi.fn>) {
  vi.stubGlobal("fetch", fetchMock);
  const store = configureStore({
    reducer: { auth: authReducer, [api.reducerPath]: api.reducer },
    middleware: (d) => d().concat(api.middleware),
  });
  render(<Provider store={store}><LoginPage /></Provider>);
  return store;
}

beforeEach(() => vi.restoreAllMocks());
afterEach(() => vi.unstubAllGlobals());

it("rejects an invalid email without calling the server", async () => {
  const fetchMock = vi.fn();
  setup(fetchMock);
  await userEvent.type(screen.getByLabelText("Email"), "not-an-email");
  await userEvent.click(screen.getByRole("button", { name: "Send code" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Enter a valid email");
  expect(fetchMock).not.toHaveBeenCalled();
});

it("sends the code, then signs in with the 6 digits and keeps the token in memory", async () => {
  const fetchMock = vi.fn()
    .mockResolvedValueOnce(new Response(null, { status: 202 }))
    .mockResolvedValueOnce(json({ accessToken: "tok-1", expiresInSeconds: 900 }));
  const store = setup(fetchMock);

  await userEvent.type(screen.getByLabelText("Email"), "a@x.com");
  await userEvent.click(screen.getByRole("button", { name: "Send code" }));
  expect(await screen.findByText(/We sent a 6-digit code to a@x.com/)).toBeInTheDocument();

  await userEvent.keyboard("123456"); // the OTP input has focus; it submits when the 6th digit is typed
  await waitFor(() => expect(store.getState().auth).toEqual({ status: "signedIn", accessToken: "tok-1" }));

  const [verifyReq] = fetchMock.mock.calls[1] as [Request];
  expect(verifyReq.url).toContain("/v1/auth/otp/verify");
  expect(verifyReq.credentials).toBe("include");
  expect(await verifyReq.clone().json()).toEqual({ email: "a@x.com", code: "123456" });
  expect(localStorage.length).toBe(0);
});

it("shows a clear message for a wrong code and stays signed out", async () => {
  const fetchMock = vi.fn()
    .mockResolvedValueOnce(new Response(null, { status: 202 }))
    .mockResolvedValueOnce(json({ code: "UNAUTHORIZED" }, 401));
  const store = setup(fetchMock);

  await userEvent.type(screen.getByLabelText("Email"), "a@x.com");
  await userEvent.click(screen.getByRole("button", { name: "Send code" }));
  await screen.findByText(/We sent a 6-digit code/);
  await userEvent.keyboard("000000");

  expect(await screen.findByRole("alert")).toHaveTextContent("wrong or expired");
  expect(store.getState().auth.accessToken).toBeNull();
});

it("tells the user when too many codes were requested", async () => {
  setup(vi.fn().mockResolvedValue(json({ code: "RATE_LIMITED" }, 429)));
  await userEvent.type(screen.getByLabelText("Email"), "a@x.com");
  await userEvent.click(screen.getByRole("button", { name: "Send code" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Too many codes");
});
