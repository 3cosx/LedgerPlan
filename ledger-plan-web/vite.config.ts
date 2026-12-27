import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', 'LEDGERPLAN_')
  return {
    plugins: [react()],
    server: {
      proxy: {
        '^/api/': {
          target: env.LEDGERPLAN_GATEWAY_URL || 'http://127.0.0.1:4080',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
        },
      },
    },
  }
})
