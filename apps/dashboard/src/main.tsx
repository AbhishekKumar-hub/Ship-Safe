import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { Provider } from "react-redux";
import { RouterProvider } from "react-router-dom";
import { Toaster } from "@/components/ui/sonner";
import { refreshAccessToken } from "@/app/api";
import { ErrorBoundary } from "@/app/ErrorBoundary";
import { router } from "@/app/router";
import { store } from "@/app/store";
import { signedOut, tokenSet } from "@/features/auth/authSlice";
import "./index.css";

// Try to restore the session from the refresh cookie once, before the first render.
// (Outside React on purpose: StrictMode runs effects twice, and a refresh token works only once.)
refreshAccessToken().then((token) => store.dispatch(token ? tokenSet(token) : signedOut()));

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <ErrorBoundary>
      <Provider store={store}>
        <RouterProvider router={router} />
        <Toaster />
      </Provider>
    </ErrorBoundary>
  </StrictMode>,
);
