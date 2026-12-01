import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    // 页面在 5173，后端在 8080：把 /api 开头的请求转交给 Spring Boot。
    // 这样浏览器只跟 Vite 打交道，不会有跨域问题；后端 context-path 本身就是 /api。
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
