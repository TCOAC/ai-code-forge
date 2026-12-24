import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  define: {
    'import.meta.env.VITE_WORKFLOW_ENABLED': JSON.stringify(
      process.env.VITE_WORKFLOW_ENABLED ?? (process.env.FORGE_USER_TARGET ? 'false' : 'true'),
    ),
  },
  plugins: [vue(), process.env.VUE_DEVTOOLS === '1' && vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    host: '127.0.0.1',
    port: 5174,
    strictPort: true,
    proxy: {
      '/api/user/': {
        target:
          process.env.FORGE_USER_TARGET || process.env.FORGE_API_TARGET || 'http://127.0.0.1:8124',
        changeOrigin: true,
      },
      '/api': {
        target: process.env.FORGE_API_TARGET || 'http://127.0.0.1:8124',
        changeOrigin: true,
        secure: false,
      },
    },
  },
})
