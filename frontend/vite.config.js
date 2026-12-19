import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发时前端 5174，/auth 和 /workorders 代理到后端 8081
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5174,
    proxy: {
      '/auth': { target: 'http://localhost:8081', changeOrigin: true },
      '/workorders': { target: 'http://localhost:8081', changeOrigin: true }
    }
  }
})
