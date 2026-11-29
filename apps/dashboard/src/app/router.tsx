import { lazy, Suspense } from "react";
import { createBrowserRouter, Navigate } from "react-router-dom";
import { useSelector } from "react-redux";
import { Skeleton } from "@/components/ui/skeleton";
import AppLayout from "./AppLayout";
import type { RootState } from "./store";

const LoginPage = lazy(() => import("@/features/auth/LoginPage"));
const FlagsPage = lazy(() => import("@/features/flags/FlagsPage"));
const FlagDetailPage = lazy(() => import("@/features/flags/FlagDetailPage"));
const HomeRedirect = lazy(() => import("@/features/flags/HomeRedirect"));

function LoginRoute() {
  const status = useSelector((s: RootState) => s.auth.status);
  if (status === "unknown") return <Skeleton className="m-6 h-10 w-64" />;
  if (status === "signedIn") return <Navigate to="/" replace />;
  return <LoginPage />;
}

const loading = <Skeleton className="m-6 h-10 w-64" />;

export const router = createBrowserRouter([
  { path: "/login", element: <Suspense fallback={loading}><LoginRoute /></Suspense> },
  {
    element: <AppLayout />,
    children: [
      { path: "/", element: <Suspense fallback={loading}><HomeRedirect /></Suspense> },
      { path: "/orgs/:orgId", element: <Suspense fallback={loading}><HomeRedirect /></Suspense> },
      { path: "/orgs/:orgId/projects/:projectId/flags", element: <Suspense fallback={loading}><FlagsPage /></Suspense> },
      { path: "/orgs/:orgId/projects/:projectId/flags/:flagId", element: <Suspense fallback={loading}><FlagDetailPage /></Suspense> },
    ],
  },
]);
