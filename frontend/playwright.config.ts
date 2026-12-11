import { defineConfig } from '@playwright/test'

/**
 * End-to-End-Tests gegen Backend (Port 8080) und Vite-Dev-Server (Port 5173).
 * Das Backend muss laufen (lokal oder in CI). Den Frontend-Server startet Playwright.
 */
export default defineConfig({
  testDir: './e2e',
  timeout: 60_000,
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'off',
    locale: 'de-DE',
  },
  webServer: {
    command: 'pnpm dev --strictPort',
    url: 'http://localhost:5173',
    reuseExistingServer: true,
  },
})
