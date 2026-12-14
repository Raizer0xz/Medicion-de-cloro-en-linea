import React from 'react'
import { createRoot } from 'react-dom/client'
import { registerSW } from 'virtual:pwa-register'
import App from './App'
import './style.css'

createRoot(document.getElementById('root')!).render(<React.StrictMode><App /></React.StrictMode>)

const applyServiceWorkerUpdate = registerSW({
  immediate: true,
  onNeedRefresh() {
    window.dispatchEvent(new Event('cloro-update-available'))
  },
  onRegisterError(error) {
    console.error('No se pudo actualizar el Service Worker de la PWA.', error)
  },
})

window.addEventListener('cloro-apply-update', () => {
  void applyServiceWorkerUpdate(true)
})
