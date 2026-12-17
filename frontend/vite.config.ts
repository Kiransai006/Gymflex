/// <reference types="vitest/config" />
import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  // Same-origin /api in development, so the SameSite=Strict refresh cookie works without CORS.
  server: { port: 3000, proxy: { "/api": process.env.GATEWAY_URL ?? "http://localhost:8080" } },
  preview: { port: 3000 },
  test: { include: ["src/**/*.test.ts"] },
});
