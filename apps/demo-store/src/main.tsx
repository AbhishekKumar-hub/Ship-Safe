import { init } from "@shipsafe/sdk";
import { ShipSafeProvider } from "@shipsafe/sdk/react";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { App } from "./App";
import "./style.css";

const apiKey = import.meta.env.VITE_SHIPSAFE_KEY as string | undefined;
const baseUrl = (import.meta.env.VITE_SHIPSAFE_URL as string | undefined) ?? "http://localhost:8080";

// One client for the whole page, created outside React (StrictMode runs effects twice).
const client = apiKey && !apiKey.includes("paste_your_key")
  ? init({ apiKey, baseUrl, user: { id: "user-1" }, mode: "stream" })
  : null;

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    {client ? <ShipSafeProvider client={client}><App client={client} /></ShipSafeProvider> : <App client={null} />}
  </StrictMode>,
);
