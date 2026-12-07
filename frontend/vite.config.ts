import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    // Vite blocks unknown host names. .ts.net: Tailscale MagicDNS (needs --host). .app.github.dev: Codespaces forwarded ports.
    allowedHosts: ['.ts.net', '.app.github.dev'],
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
