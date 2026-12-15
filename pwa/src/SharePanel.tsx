import { useEffect, useState } from 'react'

export type ShareItem = { key: string; label: string; text: string }
type Recipient = { id: number; nombre: string; correo?: string | null; whatsapp?: string | null; recibeMediciones: boolean; recibeInformes: boolean; recibeAlertas: boolean; correoHabilitado: boolean; whatsappHabilitado: boolean }

export default function SharePanel({ items, photos, apiBase, token }: { items: ShareItem[]; photos: File[]; apiBase: string; token: string }) {
  const [category, setCategory] = useState<'text' | 'photo' | 'pdf'>('text')
  const [selectedKey, setSelectedKey] = useState('')
  const [photoIndex, setPhotoIndex] = useState(0)
  const [pdf, setPdf] = useState<File | null>(null)
  const [channel, setChannel] = useState<'email' | 'whatsapp'>('email')
  const [recipient, setRecipient] = useState('')
  const [confirmedKey, setConfirmedKey] = useState('')
  const [feedback, setFeedback] = useState('')
  const [contacts, setContacts] = useState<Recipient[]>([])
  const [contactDraft, setContactDraft] = useState({ nombre: '', correo: '', whatsapp: '', recibeMediciones: true, recibeInformes: true, recibeAlertas: false, correoHabilitado: false, whatsappHabilitado: false })
  const [editingContactId, setEditingContactId] = useState<number | null>(null)
  const [selectedContactId, setSelectedContactId] = useState('')

  async function loadContacts() {
    try {
      const response = await fetch(`${apiBase}/api/v1/usuarios/perfil/destinatarios`, { headers: { Authorization: `Bearer ${token}` }, cache: 'no-store' })
      if (!response.ok) throw new Error('No se pudo cargar la lista privada de destinatarios.')
      setContacts(await response.json() as Recipient[])
    } catch (error) { setFeedback(error instanceof Error ? error.message : 'No se pudo cargar la lista de destinatarios.') }
  }

  useEffect(() => { void loadContacts() }, [apiBase, token])

  async function saveContact(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = { ...contactDraft, nombre: contactDraft.nombre.trim(), correo: contactDraft.correo.trim() || null, whatsapp: contactDraft.whatsapp.trim() || null }
    if (!body.nombre || (!body.correo && !body.whatsapp)) { setFeedback('Ingresa un nombre y al menos un correo o teléfono.'); return }
    try {
      const response = await fetch(`${apiBase}/api/v1/usuarios/perfil/destinatarios${editingContactId ? `/${editingContactId}` : ''}`, {
        method: editingContactId ? 'PUT' : 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }, body: JSON.stringify(body),
      })
      if (!response.ok) throw new Error('Revisa el correo, el número internacional y las preferencias de aviso.')
      const saved = await response.json() as Recipient
      setContacts(current => editingContactId ? current.map(item => item.id === saved.id ? saved : item) : [...current, saved].sort((a,b) => a.nombre.localeCompare(b.nombre)))
      setEditingContactId(null)
      setContactDraft({ nombre: '', correo: '', whatsapp: '', recibeMediciones: true, recibeInformes: true, recibeAlertas: false, correoHabilitado: false, whatsappHabilitado: false })
      setFeedback('Destinatario guardado en tu cuenta. El envío sigue siendo manual.')
    } catch (error) { setFeedback(error instanceof Error ? error.message : 'No se pudo guardar el destinatario.') }
  }

  async function removeContact(contact: Recipient) {
    if (!window.confirm(`¿Quitar a ${contact.nombre} de tu lista? Esto no envía ni elimina informes.`)) return
    try {
      const response = await fetch(`${apiBase}/api/v1/usuarios/perfil/destinatarios/${contact.id}`, { method: 'DELETE', headers: { Authorization: `Bearer ${token}` } })
      if (!response.ok) throw new Error('No se pudo eliminar el destinatario.')
      setContacts(current => current.filter(item => item.id !== contact.id))
      if (selectedContactId === String(contact.id)) setSelectedContactId('')
      setFeedback('Destinatario eliminado de tu lista.')
    } catch (error) { setFeedback(error instanceof Error ? error.message : 'No se pudo eliminar el destinatario.') }
  }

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
      <details className="recipient-directory"><summary>Mis destinatarios autorizados ({contacts.length})</summary>
        <form className="form-grid" onSubmit={event => void saveContact(event)}>
          <label>Nombre<input value={contactDraft.nombre} maxLength={120} required onChange={event => setContactDraft(current => ({ ...current, nombre: event.target.value }))}/></label>
          <label>Correo<input type="email" value={contactDraft.correo} maxLength={180} placeholder="persona@empresa.cl" onChange={event => setContactDraft(current => ({ ...current, correo: event.target.value, correoHabilitado: Boolean(event.target.value) }))}/></label>
          <label>WhatsApp con código de país<input type="tel" value={contactDraft.whatsapp} maxLength={16} placeholder="+569…" onChange={event => setContactDraft(current => ({ ...current, whatsapp: event.target.value, whatsappHabilitado: Boolean(event.target.value) }))}/></label>
          <fieldset className="recipient-options"><legend>Preferencias de información</legend>
            {(['recibeMediciones','recibeInformes','recibeAlertas'] as const).map((key,index) => <label key={key}><input type="checkbox" checked={contactDraft[key]} onChange={event => setContactDraft(current => ({ ...current, [key]: event.target.checked }))}/>{['Mediciones','Informes PDF','Alertas'][index]}</label>)}
          </fieldset>
          <p className="muted small-copy">La lista es privada de tu usuario. Los avisos por correo/WhatsApp se abren manualmente; aquí no se envían automáticamente.</p>
          <fieldset className="recipient-options"><legend>Canales para compartir manualmente</legend><label><input type="checkbox" checked={contactDraft.correoHabilitado} disabled={!contactDraft.correo} onChange={event => setContactDraft(current => ({ ...current, correoHabilitado: event.target.checked }))}/>Correo</label><label><input type="checkbox" checked={contactDraft.whatsappHabilitado} disabled={!contactDraft.whatsapp} onChange={event => setContactDraft(current => ({ ...current, whatsappHabilitado: event.target.checked }))}/>WhatsApp</label></fieldset>
          <div className="form-actions"><button className="secondary-button">{editingContactId ? 'Guardar cambios' : 'Agregar destinatario'}</button>{editingContactId && <button type="button" className="quiet-button" onClick={() => { setEditingContactId(null); setContactDraft({ nombre: '', correo: '', whatsapp: '', recibeMediciones: true, recibeInformes: true, recibeAlertas: false, correoHabilitado: false, whatsappHabilitado: false }) }}>Cancelar</button>}</div>
        </form>
        {contacts.map(contact => <article className="recipient-row" key={contact.id}><div><strong>{contact.nombre}</strong><small>{contact.correo ?? ''}{contact.whatsapp ? ` · ${contact.whatsapp}` : ''}</small><small>{[contact.recibeMediciones && 'mediciones',contact.recibeInformes && 'informes',contact.recibeAlertas && 'alertas'].filter(Boolean).join(' · ')}</small></div><div className="form-actions"><button type="button" className="text-button" onClick={() => { setSelectedContactId(String(contact.id)); setRecipient(channel === 'email' ? (contact.correo ?? '') : (contact.whatsapp ?? '')); setConfirmedKey('') }}>Usar</button><button type="button" className="text-button" onClick={() => { setEditingContactId(contact.id); setContactDraft({ nombre: contact.nombre, correo: contact.correo ?? '', whatsapp: contact.whatsapp ?? '', recibeMediciones: contact.recibeMediciones, recibeInformes: contact.recibeInformes, recibeAlertas: contact.recibeAlertas, correoHabilitado: contact.correoHabilitado, whatsappHabilitado: contact.whatsappHabilitado }) }}>Editar</button><button type="button" className="danger-button" onClick={() => void removeContact(contact)}>Eliminar</button></div></article>)}
      </details>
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
      <label>Aplicación<select value={channel} onChange={event => { setChannel(event.target.value as typeof channel); setRecipient(''); setSelectedContactId(''); setConfirmedKey('') }}>
        <option value="email">Correo electrónico</option><option value="whatsapp">WhatsApp</option>
      </select></label>
      {contacts.some(contact => channel === 'email' ? contact.correoHabilitado && contact.correo : contact.whatsappHabilitado && contact.whatsapp) && <label>Destinatario guardado<select value={selectedContactId} onChange={event => { const contact = contacts.find(item => String(item.id) === event.target.value); setSelectedContactId(event.target.value); setRecipient(contact ? (channel === 'email' ? (contact.correo ?? '') : (contact.whatsapp ?? '')) : ''); setConfirmedKey('') }}><option value="">Ingresar manualmente</option>{contacts.filter(contact => channel === 'email' ? contact.correoHabilitado && contact.correo : contact.whatsappHabilitado && contact.whatsapp).map(contact => <option key={contact.id} value={contact.id}>{contact.nombre}</option>)}</select></label>}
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
