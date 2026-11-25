import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 通道 1：前端 5170 代理到后端 8080（端口与仓库均由 queue.py 输出）
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5170,
    strictPort: true,
    host: '127.0.0.1',
    proxy: {
      '/api': { target: 'http://127.0.0.1:8080', changeOrigin: true },
      '/uploads': { target: 'http://127.0.0.1:8080', changeOrigin: true }
    }
  },
  build: { outDir: 'dist', chunkSizeWarningLimit: 1600 }
})
