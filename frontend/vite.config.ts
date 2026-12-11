import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('node_modules')) return

          if (id.includes('/@stomp/stompjs/') || id.includes('/sockjs-client/')) {
            return 'realtime'
          }

          if (id.includes('/@element-plus/icons-vue/')) {
            return 'element-icons'
          }

          if (id.includes('/element-plus/') || id.includes('/@element-plus/')) {
            return 'element-plus'
          }

          if (id.includes('/pinia/') || id.includes('/axios/') || id.includes('/dayjs/')) {
            return 'data-vendor'
          }

          if (id.includes('/vue-router/')) {
            return 'router'
          }

          if (id.includes('/vue-i18n/')) {
            return 'i18n'
          }

          if (id.includes('/@vue/') || id.includes('/vue/')) {
            return 'vue-vendor'
          }

          return 'vendor'
        }
      }
    }
  },
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: true,
        ws: true
      }
    }
  }
})
