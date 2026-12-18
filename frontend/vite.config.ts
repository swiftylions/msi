import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    VitePWA({
      // A new deploy replaces the cached app the next time it is opened.
      registerType: 'autoUpdate',
      includeAssets: ['icons/apple-touch-icon.png'],
      manifest: {
        name: 'مدرسه موسیقی ایران',
        short_name: 'مدرسه موسیقی',
        description: 'دوره‌های آموزشی موسیقی و صدا',
        lang: 'fa',
        dir: 'rtl',
        start_url: '/',
        scope: '/',
        display: 'standalone',
        background_color: '#121816',
        theme_color: '#41534e',
        icons: [
          { src: 'icons/icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icons/icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icons/maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        // Only the app's own files are kept offline. Everything under /api (money, wallet, signed video
        // links, sessions) and every video file always goes to the network.
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/api\//, /^\/actuator\//, /^\/v3\//, /^\/swagger-ui/],
        globPatterns: ['**/*.{js,css,html,woff,woff2,png,svg,ico}'],
        runtimeCaching: [{ urlPattern: ({ url }) => url.pathname.startsWith('/api/'), handler: 'NetworkOnly' }],
      },
    }),
  ],
  server: {
    proxy: {
      '/actuator': 'http://127.0.0.1:8080',
      '/api': 'http://127.0.0.1:8080',
      // API description and Swagger UI (staff only, signed in through the site)
      '/v3': 'http://127.0.0.1:8080',
      '/swagger-ui': 'http://127.0.0.1:8080',
    },
  },
})
