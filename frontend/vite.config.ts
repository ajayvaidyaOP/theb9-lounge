import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';

// THE B9 LOUNGE — Vite configuration
// Dev server proxies /api and /ws to the Spring Boot backend so the browser only
// ever talks to the same origin (works behind preview proxies and in production).
export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  server: {
    host: '0.0.0.0',
    port: 5173,
    strictPort: false,
    allowedHosts: true,
    proxy: {
      '/api': {
        target: process.env.VITE_BACKEND_URL || 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
      '/ws': {
        target: process.env.VITE_BACKEND_URL || 'http://127.0.0.1:8080',
        ws: true,
        changeOrigin: true,
      },
    },
  },
  preview: {
    host: '0.0.0.0',
    port: 4173,
    allowedHosts: true,
  },
});
