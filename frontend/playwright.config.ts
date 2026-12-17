import { defineConfig } from "@playwright/test";

// UI tests against a stubbed API. They do not replace scripts/smoke-test.sh against the real stack.
export default defineConfig({
  testDir: "./e2e",
  use: { baseURL: "http://localhost:3000", screenshot: "only-on-failure" },
  webServer: { command: "npm run build && npm run preview", url: "http://localhost:3000", reuseExistingServer: true, timeout: 120_000 },
});
