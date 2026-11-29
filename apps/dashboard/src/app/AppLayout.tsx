import { Navigate, Outlet } from "react-router-dom";
import { useSelector } from "react-redux";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useLogoutMutation, useMeQuery } from "@/features/auth/authApi";
import type { RootState } from "./store";

/** Guards every page after login and draws the top bar. */
export default function AppLayout() {
  const status = useSelector((s: RootState) => s.auth.status);
  const signedIn = status === "signedIn";
  const { data: me } = useMeQuery(undefined, { skip: !signedIn });
  const [logout] = useLogoutMutation();

  if (status === "unknown") return <Skeleton className="m-6 h-10 w-64" />;
  if (!signedIn) return <Navigate to="/login" replace />;

  return (
    <div className="min-h-screen">
      <header className="flex h-14 items-center justify-between border-b px-6">
        <span className="font-semibold">ShipSafe</span>
        <div className="flex items-center gap-3 text-sm text-muted-foreground">
          <span>{me?.email}</span>
          <Button variant="outline" size="sm" onClick={() => logout()}>Sign out</Button>
        </div>
      </header>
      <main className="p-6"><Outlet /></main>
    </div>
  );
}
