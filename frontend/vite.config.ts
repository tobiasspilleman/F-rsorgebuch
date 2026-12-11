/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { VitePWA } from 'vite-plugin-pwa'

const backend = 'http://localhost:8080'

export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    VitePWA({
      registerType: 'autoUpdate',
      manifest: {
        name: 'Fürsorgebuch',
        short_name: 'Fürsorgebuch',
        description: 'Gemeinsam verwalten. Alles belegt.',
        lang: 'de',
        theme_color: '#1f4d3a',
        background_color: '#fafaf9',
        display: 'standalone',
        icons: [{ src: '/icon.svg', sizes: 'any', type: 'image/svg+xml', purpose: 'any maskable' }],
      },
      workbox: {
        // Nur die App-Hülle cachen. API-Antworten enthalten personenbezogene Daten und werden nie gecacht.
        navigateFallbackDenylist: [/^\/api\//, /^\/webauthn\//, /^\/login\//],
        runtimeCaching: [],
      },
    }),
  ],
  server: {
    port: 5173,
    proxy: {
      '/api': backend,
      '/webauthn': backend,
      '/login/webauthn': backend,
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test-setup.ts'],
    include: ['src/**/*.test.{ts,tsx}'],
  },
})
