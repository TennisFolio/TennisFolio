/* eslint-disable no-undef */
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import path from 'path';
import homepageHtml from './plugins/homepageHtml.js';

// https://vite.dev/config/
export default defineConfig({
  plugins: [homepageHtml(), react(), tailwindcss()],
  define: {
    global: 'globalThis',
  },
  resolve: {
    alias: {
      process: 'process/browser',
      buffer: 'buffer',
      '@': path.resolve(__dirname, 'src'), // @ → src 폴더
    },
  },
  optimizeDeps: {
    include: ['@stomp/stompjs', 'sockjs-client'],
  },
});
