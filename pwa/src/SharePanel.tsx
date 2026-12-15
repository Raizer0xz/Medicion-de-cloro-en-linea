import { useState } from 'react'

export type ShareItem = { key: string; label: string; text: string }

export default function SharePanel({ items, photos }: { items: ShareItem[]; photos: File[] }) {
  const [category, setCategory] = useState<'text' | 'photo' | 'pdf'>('text')
  const [selectedKey, setSelectedKey] = useState('')
  const [photoIndex, setPhotoIndex] = useState(0)
  const [pdf, setPdf] = useState<File | null>(null)
  const [channel, setChannel] = useState<'email' | 'whatsapp'>('email')
  const [recipient, setRecipient] = useState('')
  const [confirmedKey, setConfirmedKey] = useState('')
  const [feedback, setFeedback] = useState('')

  const item = items.find(record => record.key === selectedKey) ?? items[0]
  const attachment = category === 'photo' ? photos[photoIndex] : category === 'pdf' ? pdf : undefined
  const preview = category === 'text' ? item?.text : attachment?.name
  const to = recipient.trim()
  const international = to.replace(/[ ()-]/g, '')
  const valid = channel === 'email'
    ? /^[a-z0-9.!#$%&'*+/=^_{}|~-]+@[a-z0-9.-]+\.[a-z]{2,}$/i.test(to)
    : /^\+[1-9]\d{7,14}$/.test(international)
  const currentKey = JSON.stringify([category, channel, to, preview, attachment?.lastModified])
  const ready = !!preview && valid && confirmedKey === currentKey
  const link = ready && category === 'text'
    ? channel === 'email'
      ? `mailto:${to.split('@').map(encodeURIComponent).join('@')}?subject=Medici%C3%B3n%20de%20cloro&body=${encodeURIComponent(preview)}`
      : `https://wa.me/${international.slice(1)}?text=${encodeURIComponent(preview)}`
    : ''

  async function shareAttachment() {
    if (!ready || !attachment) return
    if (navigator.canShare?.({ files: [attachment] })) {
      try {
        await navigator.share({ files: [attachment], title: attachment.name })
        setFeedback('Revisa la aplicación elegida para confirmar el envío.')
      } catch (error) {
        if (!(error instanceof DOMException && error.name === 'AbortError')) {
          setFeedback('No se pudo abrir la opción para compartir este archivo.')
        }
      }
      return
    }
    const url = URL.createObjectURL(attachment)
    const download = document.createElement('a')
    download.href = url
    download.download = attachment.name
    download.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    setFeedback('Archivo descargado. Adjunta el archivo en la aplicación de correo o WhatsApp.')
  }

  return <details className="form-grid" id="compartir-informacion">
    <summary>Enviar información</summary>
    <div className="form-grid">
      <label>Qué compartir<select value={category} onChange={event => setCategory(event.target.value as typeof category)}>
        <option value="text">Medición o alerta</option>
        <option value="photo">Fotografía local</option>
        <option value="pdf">Informe PDF</option>
      </select></label>
      {category === 'text' && <label>Registro<select value={item?.key ?? ''} onChange={event => setSelectedKey(event.target.value)}>
        {items.map(record => <option key={record.key} value={record.key}>{record.label}</option>)}
      </select></label>}
      {category === 'photo' && <label>Fotografía<select value={photos.length ? photoIndex : ''} onChange={event => setPhotoIndex(Number(event.target.value))}>
        {photos.map((photo, index) => <option key={index} value={index}>{photo.name}</option>)}
      </select></label>}
      {category === 'pdf' && <label>Informe autorizado<input type="file" accept="application/pdf,.pdf" onChange={event => {
        const file = event.target.files?.[0]
        setPdf(file?.type === 'application/pdf' || file?.name.toLowerCase().endsWith('.pdf') ? file : null)
      }} /></label>}
      <label>Aplicación<select value={channel} onChange={event => { setChannel(event.target.value as typeof channel); setRecipient('') }}>
        <option value="email">Correo electrónico</option><option value="whatsapp">WhatsApp</option>
      </select></label>
      <label>{channel === 'email' ? 'Correo del destinatario' : 'Número con código de país'}
        <input type={channel === 'email' ? 'email' : 'tel'} value={recipient} onChange={event => setRecipient(event.target.value)}
          placeholder={channel === 'email' ? 'persona@empresa.cl' : '+569…'} maxLength={180} />
      </label>
      <div className="full-field" aria-live="polite"><strong>Vista previa</strong><p>{preview || 'Selecciona información de la granja activa.'}</p></div>
      <label className="remember-email full-field"><input type="checkbox" checked={ready}
        disabled={!preview || !valid} onChange={event => setConfirmedKey(event.target.checked ? currentKey : '')} />
        Confirmo que el destinatario está autorizado.</label>
      <div className="form-actions">
        {link ? <a className="primary-button secondary-button" href={link} target={channel === 'whatsapp' ? '_blank' : undefined} rel="noreferrer">Abrir {channel === 'email' ? 'correo' : 'WhatsApp'}</a>
          : <button type="button" disabled={!ready || category === 'text'} onClick={() => void shareAttachment()}>Compartir archivo</button>}
      </div>
      {category !== 'text' && <p className="field-hint">Para adjuntar archivos, elige el canal y confirma el destinatario en la aplicación del teléfono.</p>}
      {feedback && <p className="field-hint" role="status">{feedback}</p>}
    </div>
  </details>
}
