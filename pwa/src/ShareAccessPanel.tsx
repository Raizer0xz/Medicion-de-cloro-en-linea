import { useState } from 'react'

export default function ShareAccessPanel() {
  const accessUrl = import.meta.env.VITE_ACCESS_URL || `${window.location.origin}/`
  const [message, setMessage] = useState('')

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(accessUrl)
      setMessage('Enlace copiado. Puedes pegarlo en Safari, Mensajes o WhatsApp.')
    } catch {
      setMessage('Copia este enlace manualmente: ' + accessUrl)
    }
  }

  const whatsapp = `https://wa.me/?text=${encodeURIComponent(`Medición de Cloro en Línea: ${accessUrl}`)}`
  return <details className="connection-sharing" id="compartir-acceso">
    <summary>Compartir acceso / Configuración de conexión</summary>
    <div className="connection-sharing-content">
      <p className="muted">El enlace usa el nombre local estable del computador. Al cambiar entre Wi-Fi y el hotspot del iPhone, el servidor actualiza la IP anunciada; no se recompila la aplicación.</p>
      <label>Enlace de acceso<input readOnly value={accessUrl} onFocus={event => event.currentTarget.select()} /></label>
      <div className="form-actions">
        <button type="button" className="secondary-button" onClick={() => void copyLink()}>Copiar enlace</button>
        <a className="primary-button secondary-button" href={accessUrl} target="_blank" rel="noreferrer">Abrir aplicación directamente</a>
        <a className="primary-button secondary-button" href={whatsapp} target="_blank" rel="noreferrer">Compartir por WhatsApp</a>
        <a className="text-button" href="/cloro-wifi-qr.svg" download="medicion-cloro-acceso-qr.svg">Descargar QR</a>
      </div>
      <img className="connection-sharing-qr" src="/cloro-wifi-qr.svg" alt="Código QR del enlace estable de acceso" />
      <p className="muted small-copy">WhatsApp abre un mensaje preparado; tú eliges el chat y confirmas el envío. El QR se guarda en este dispositivo y no hace falta usar otro teléfono para abrir la aplicación.</p>
      {message && <p className="feedback success" role="status">{message}</p>}
    </div>
  </details>
}
