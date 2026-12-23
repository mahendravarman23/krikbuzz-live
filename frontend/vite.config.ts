import fs from 'node:fs';
import path from 'node:path';
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import type { Plugin } from 'vite';

function pwaServiceWorkerPlugin(): Plugin {
  return {
    name: 'krikbuzz-pwa-sw-manifest',
    apply: 'build',
    closeBundle() {
      const distDir = path.resolve(__dirname, 'dist');
      const swPath = path.join(distDir, 'sw.js');
      if (!fs.existsSync(swPath)) {
        return;
      }

      const precacheAssets = new Set<string>([
        '/',
        '/index.html',
        '/manifest.webmanifest',
        '/favicon.svg',
        '/favicon.ico',
        '/icon-192.svg',
        '/icon-512.svg',
      ]);

      const assetsDir = path.join(distDir, 'assets');
      if (fs.existsSync(assetsDir)) {
        for (const file of fs.readdirSync(assetsDir)) {
          if (file.endsWith('.js') || file.endsWith('.css')) {
            precacheAssets.add(`/assets/${file}`);
          }
        }
      }

      const cacheVersion = `v-${Date.now()}`;
      const raw = fs.readFileSync(swPath, 'utf8');
      const updated = raw
        .replaceAll('__CACHE_VERSION__', cacheVersion)
        .replaceAll(
          '__PRECACHE_ASSETS__',
          JSON.stringify(Array.from(precacheAssets)),
        );
      fs.writeFileSync(swPath, updated, 'utf8');
    },
  };
}

export default defineConfig({
  plugins: [react(), tailwindcss(), pwaServiceWorkerPlugin()],
  server: {
    port: 5173,
    strictPort: true,
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
    globals: true,
  },
});
