import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { VitePWA } from 'vite-plugin-pwa'
import { readFileSync } from 'node:fs'

const pfxPath = process.env.DEV_HTTPS_PFX_PATH
const pfxPassphrase = process.env.DEV_HTTPS_PASSPHRASE
const lanHost = process.env.PWA_LAN_HOST ?? '127.0.0.1'
const https = pfxPath && pfxPassphrase
  ? { pfx: readFileSync(pfxPath), passphrase: pfxPassphrase }
  : undefined

export default defineConfig({
  plugins: [react(), VitePWA({ registerType: 'autoUpdate', manifest: { name: 'Medición de cloro en línea', short_name: 'Cloro', theme_color: '#087f75', background_color: '#f5f8f7', display: 'standalone', start_url: '/', icons: [{ src: '/icon-192.png', sizes: '192x192', type: 'image/png', purpose: 'any maskable' }, { src: '/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'any maskable' }] }, workbox: { navigateFallback: '/index.html' } })],
  server: { host: lanHost, port: 5173, strictPort: true, https },
  preview: { host: lanHost, port: 4173, strictPort: true, https },
})
