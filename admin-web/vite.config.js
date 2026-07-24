import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  test: {
    environment: 'node',
    restoreMocks: true,
  },
  server: {
    host: true,
    port: 5173,
    strictPort: true,
  },
})
