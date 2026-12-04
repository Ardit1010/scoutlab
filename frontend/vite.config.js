import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En dev, les appels /api sont rediriges vers le backend Spring Boot (port 8080)
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
