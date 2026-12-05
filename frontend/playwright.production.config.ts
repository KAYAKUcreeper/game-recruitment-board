import { defineConfig } from "@playwright/test";

// Run against the local production image and dedicated contract DB, without Vite.
export default defineConfig({
  testDir: "./tests",
  workers: 1,
  timeout: 60000,
  globalSetup: "./tests/production-ready.ts",
  use: {
    baseURL: "http://localhost:18080",
    trace: "off",
    screenshot: "only-on-failure",
  },
});
