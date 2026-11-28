import { createContext, createElement, useContext, useSyncExternalStore, type ReactNode } from "react";
import type { ShipSafeClient } from "./client";

const ClientContext = createContext<ShipSafeClient | null>(null);

/** Put this once near the top of your app: <ShipSafeProvider client={init({...})}>. */
export function ShipSafeProvider(props: { client: ShipSafeClient; children?: ReactNode }) {
  return createElement(ClientContext.Provider, { value: props.client }, props.children);
}

/** The variant of a flag. Re-renders the component when the flag changes live. For boolean flags: useFlag("x") === "on". */
export function useFlag(key: string, fallback = "off"): string {
  const client = useContext(ClientContext);
  if (!client) throw new Error("useFlag must be used inside <ShipSafeProvider>");
  const read = () => client.getVariant(key, fallback);
  return useSyncExternalStore(client.subscribe, read, read);
}
