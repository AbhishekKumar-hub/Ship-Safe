import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// The SDK is used from its source, so there is no build step to forget.
// "dedupe" makes sure the SDK and the app share one copy of React (two copies break hooks).
export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: [
      { find: "@shipsafe/sdk/react", replacement: new URL("../../sdks/js/src/react.ts", import.meta.url).pathname },
      { find: "@shipsafe/sdk", replacement: new URL("../../sdks/js/src/index.ts", import.meta.url).pathname },
    ],
    dedupe: ["react", "react-dom"],
  },
  server: { port: 5174 },
});
