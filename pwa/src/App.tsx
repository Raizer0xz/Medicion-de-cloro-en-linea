import { useEffect, useState } from 'react'

type Point = { id: number; granjaId: number; nombre: string; codigo: string; ubicacion?: string; densidad: string; galpon: string; tipo: string; criticoBajo?: number; normalBajo?: number; normalAlto?: number; criticoAlto?: number; nivelActual?: number }
type Measurement = { id: number; puntoId: number; nivelCloroMgL: number; fechaHora: string }
type Alert = { id: number; puntoId: number; puntoNombre: string; nivelCloro: number; estado: string; fechaHora: string; atendida: boolean; tieneAccion: boolean }
type Farm = { id: number; nombre: string }
type User = { id: number; nombre: string; correo: string; direccion: string; rol: string; granjasIds: number[] }
type Session = { token: string; usuario: User }
type OfflineMeasurement = { localId: string; ownerId: number; payload: { puntoId: number; nivelCloroMgL: number; fechaHora: string }; createdAt: string }
type CachedSnapshot = { points: Point[]; measurements: Measurement[]; alerts: Alert[] }
type AuthMode = 'login' | 'register' | 'recover'
const API = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'
const DB_NAME = 'medicion-cloro-offline'

function openOfflineDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const opening = indexedDB.open(DB_NAME, 2)
    opening.onupgradeneeded = () => {
      if (!opening.result.objectStoreNames.contains('pending-measurements')) opening.result.createObjectStore('pending-measurements', { keyPath: 'localId' })
      if (!opening.result.objectStoreNames.contains('api-cache')) opening.result.createObjectStore('api-cache')
    }
    opening.onsuccess = () => resolve(opening.result)
    opening.onerror = () => reject(opening.error)
  })
}

async function saveSnapshot(userId: number, snapshot: CachedSnapshot): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('api-cache', 'readwrite')
    transaction.objectStore('api-cache').put(snapshot, String(userId))
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onerror = () => { db.close(); reject(transaction.error) }
  })
}

async function readSnapshot(userId: number): Promise<CachedSnapshot | undefined> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const request = db.transaction('api-cache').objectStore('api-cache').get(String(userId))
    request.onsuccess = () => { db.close(); resolve(request.result as CachedSnapshot | undefined) }
    request.onerror = () => { db.close(); reject(request.error) }
  })
}

async function pendingMeasurements(ownerId: number): Promise<OfflineMeasurement[]> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const request = db.transaction('pending-measurements').objectStore('pending-measurements').getAll()
    request.onsuccess = () => { db.close(); resolve((request.result as OfflineMeasurement[]).filter(item => item.ownerId === ownerId)) }
    request.onerror = () => { db.close(); reject(request.error) }
  })
}

async function savePending(item: OfflineMeasurement): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('pending-measurements', 'readwrite')
    transaction.objectStore('pending-measurements').put(item)
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onerror = () => { db.close(); reject(transaction.error) }
  })
}

async function removePending(localId: string): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('pending-measurements', 'readwrite')
    transaction.objectStore('pending-measurements').delete(localId)
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onerror = () => { db.close(); reject(transaction.error) }
  })
}

export default function App() {
  const [session, setSession] = useState<Session | null>(() => {
    const stored = sessionStorage.getItem('session')
    return stored ? JSON.parse(stored) as Session : null
  })
  const [authMode, setAuthMode] = useState<AuthMode>('login')
  const [farms, setFarms] = useState<Farm[]>([])
  const [points, setPoints] = useState<Point[]>([])
  const [measurements, setMeasurements] = useState<Measurement[]>([])
  const [alerts, setAlerts] = useState<Alert[]>([])
  const [profile, setProfile] = useState<User | null>(null)
  const [pending, setPending] = useState<OfflineMeasurement[]>([])
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [editing, setEditing] = useState<Measurement | null>(null)
  const [editingPoint, setEditingPoint] = useState<Point | null>(null)
  const [photoUrl, setPhotoUrl] = useState('')

  async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const response = await fetch(`${API}${path}`, {
      ...init,
      headers: {
        'Content-Type': 'application/json',
        ...(session ? { Authorization: `Bearer ${session.token}` } : {}),
        ...init.headers,
      },
    })
    if (!response.ok) {
      if (response.status === 401 && session) {
        sessionStorage.removeItem('session')
        setSession(null)
      }
      throw new Error(response.status === 401 ? 'La sesión venció o las credenciales son incorrectas.' :
        response.status === 403 ? 'Tu rol no tiene permiso para esta operación.' : `La solicitud falló (${response.status}).`)
    }
    return response.status === 204 ? undefined as T : await response.json() as T
  }

  async function load() {
    if (!session) return
    try {
      const [nextPoints, nextMeasurements, nextAlerts, nextProfile, queued] = await Promise.all([
        request<Point[]>('/api/v1/puntos'), request<Measurement[]>('/api/v1/mediciones'),
        request<Alert[]>('/api/v1/alertas'), request<User>('/api/v1/usuarios/perfil'), pendingMeasurements(session.usuario.id),
      ])
      setPoints(nextPoints); setMeasurements(nextMeasurements); setAlerts(nextAlerts); setProfile(nextProfile); setPending(queued)
      await saveSnapshot(session.usuario.id, { points: nextPoints, measurements: nextMeasurements, alerts: nextAlerts })
      setError('')
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'No se pudo actualizar la información.')
      const cached = await readSnapshot(session.usuario.id)
      if (cached) {
        const data = cached
        setPoints(data.points); setMeasurements(data.measurements); setAlerts(data.alerts)
      }
      try { setPending(await pendingMeasurements(session.usuario.id)) } catch { setPending([]) }
    }
  }

  useEffect(() => {
    void (async () => { try { setFarms(await request<Farm[]>('/api/v1/auth/granjas')) } catch { /* network message appears on submit */ } })()
  }, [])
  useEffect(() => { void load() }, [session])

  async function submitAuth(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError(''); setMessage('')
    const data = new FormData(event.currentTarget)
    try {
      if (authMode === 'recover') {
        await request('/api/v1/auth/recuperar-clave', { method: 'POST', body: JSON.stringify({ correo: data.get('correo'), codigo: data.get('codigo'), claveNueva: data.get('claveNueva') }) })
        setAuthMode('login'); setMessage('Contraseña actualizada. Ya puedes iniciar sesión.')
      } else {
        const register = authMode === 'register'
        const body = register
          ? { nombre: data.get('nombre'), correo: data.get('correo'), direccion: data.get('direccion'), clave: data.get('clave'), rol: data.get('rol'), granjasIds: data.getAll('granjasIds').map(Number) }
          : { correo: data.get('correo'), clave: data.get('clave') }
        const result = await request<Session>(register ? '/api/v1/auth/registro' : '/api/v1/auth/login', { method: 'POST', body: JSON.stringify(body) })
        sessionStorage.setItem('session', JSON.stringify(result)); setSession(result)
      }
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo completar la solicitud.') }
    finally { setBusy(false) }
  }

  async function saveMeasurement(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError(''); setMessage('')
    const form = event.currentTarget
    const data = new FormData(form)
    const payload = { puntoId: Number(data.get('puntoId')), nivelCloroMgL: Number(data.get('nivel')), fechaHora: new Date().toISOString().slice(0, 19) }
    try {
      if (editing) await request(`/api/v1/mediciones/${editing.id}`, { method: 'PUT', body: JSON.stringify(payload) })
      else await request('/api/v1/mediciones', { method: 'POST', headers: { 'Idempotency-Key': crypto.randomUUID() }, body: JSON.stringify(payload) })
      form.reset(); setEditing(null); setMessage(editing ? 'Medición actualizada.' : 'Medición guardada.'); await load()
    } catch (cause) {
      if (!editing && (!navigator.onLine || cause instanceof TypeError)) {
        const item: OfflineMeasurement = { localId: crypto.randomUUID(), ownerId: session?.usuario.id ?? 0, payload, createdAt: new Date().toISOString() }
        await savePending(item); setPending(current => [...current, item]); form.reset(); setMessage('Medición guardada localmente. Se sincronizará cuando haya conexión.')
      } else setError(cause instanceof Error ? cause.message : 'No se pudo guardar la medición.')
    } finally { setBusy(false) }
  }

  async function syncPending() {
    if (!session || !navigator.onLine) return
    setBusy(true)
    try {
      const queued = await pendingMeasurements(session.usuario.id)
      for (const item of queued) {
        await request('/api/v1/mediciones', { method: 'POST', headers: { 'Idempotency-Key': item.localId }, body: JSON.stringify(item.payload) })
        await removePending(item.localId)
      }
      setPending(await pendingMeasurements(session.usuario.id)); setMessage('Sincronización completada.'); await load()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'La sincronización quedó pendiente.') }
    finally { setBusy(false) }
  }

  useEffect(() => { const onOnline = () => { void syncPending() }; window.addEventListener('online', onOnline); return () => window.removeEventListener('online', onOnline) }, [session])

  async function deleteMeasurement(id: number) {
    try { await request(`/api/v1/mediciones/${id}`, { method: 'DELETE' }); setMessage('Medición eliminada.'); await load() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo eliminar la medición.') }
  }

  async function closeAlert(id: number) {
    try { await request(`/api/v1/alertas/${id}/cerrar`, { method: 'PUT' }); setMessage('Alerta cerrada.'); await load() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo cerrar la alerta.') }
  }

  async function addCorrectiveAction(id: number) {
    const descripcion = window.prompt('Describe la acción correctiva aplicada (máximo 1000 caracteres).')
    if (!descripcion?.trim()) return
    try {
      await request(`/api/v1/alertas/${id}/acciones`, { method: 'POST', body: JSON.stringify({ descripcion: descripcion.trim(), clientRequestId: crypto.randomUUID() }) })
      setMessage('Acción correctiva registrada.'); await load()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo registrar la acción.') }
  }

  async function enableNotifications() {
    if (!('Notification' in window)) { setError('Este navegador no ofrece notificaciones web.'); return }
    const permission = await Notification.requestPermission()
    if (permission === 'granted') {
      const openAlerts = alerts.filter(alert => !alert.atendida).length
      if (openAlerts) new Notification('Alertas de cloro', { body: `Hay ${openAlerts} alertas abiertas.` })
      else setMessage('No hay alertas abiertas.')
    } else setError('No se autorizó el permiso de notificaciones.')
  }

  async function saveProfile(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault(); const data = new FormData(event.currentTarget)
    try { setProfile(await request<User>('/api/v1/usuarios/perfil', { method: 'PUT', body: JSON.stringify({ nombre: data.get('nombre'), direccion: data.get('direccion') }) })); setMessage('Perfil actualizado.') }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo guardar el perfil.') }
  }

  async function savePoint(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault(); const data = new FormData(event.currentTarget)
    const body = { granjaId: Number(data.get('granjaId')), nombre: String(data.get('nombre')), ubicacion: String(data.get('ubicacion')), densidad: String(data.get('densidad')), codigo: String(data.get('codigo')), galpon: String(data.get('galpon')), tipo: String(data.get('tipo')), criticoBajo: Number(data.get('criticoBajo')), normalBajo: Number(data.get('normalBajo')), normalAlto: Number(data.get('normalAlto')), criticoAlto: Number(data.get('criticoAlto')) }
    try {
      if (editingPoint) await request(`/api/v1/puntos/${editingPoint.id}`, { method: 'PUT', body: JSON.stringify(body) })
      else await request('/api/v1/puntos', { method: 'POST', body: JSON.stringify(body) })
      setEditingPoint(null); setMessage(editingPoint ? 'Punto actualizado.' : 'Punto creado.'); await load()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo guardar el punto.') }
  }

  async function deletePoint(id: number) {
    if (!window.confirm('¿Eliminar este punto de medición?')) return
    try { await request(`/api/v1/puntos/${id}`, { method: 'DELETE' }); setMessage('Punto eliminado.'); await load() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo eliminar el punto.') }
  }

  if (!session) return <main className="auth">
    <div className="brand"><span className="drop">◈</span><p>CONTROL DE CALIDAD</p><h1>Medición de<br />cloro en línea</h1><small>Monitoreo claro para cada punto.</small></div>
    <form className="card" onSubmit={submitAuth}>
      <nav className="tabs"><button type="button" className={authMode === 'login' ? 'selected' : 'quiet'} onClick={() => setAuthMode('login')}>Entrar</button><button type="button" className={authMode === 'register' ? 'selected' : 'quiet'} onClick={() => setAuthMode('register')}>Registro</button><button type="button" className={authMode === 'recover' ? 'selected' : 'quiet'} onClick={() => setAuthMode('recover')}>Recuperar</button></nav>
      <h2>{authMode === 'login' ? 'Iniciar sesión' : authMode === 'register' ? 'Crear cuenta' : 'Recuperar contraseña'}</h2>
      {authMode === 'register' && <><label>Nombre<input name="nombre" maxLength={120} required /></label><label>Dirección<input name="direccion" maxLength={180} required /></label></>}
      <label>Correo<input name="correo" type="email" autoComplete="username" maxLength={180} required /></label>
      {authMode === 'register' && <><label>Contraseña<input name="clave" type="password" minLength={8} maxLength={72} autoComplete="new-password" required /></label><label>Rol<select name="rol"><option value="OPERARIO">Operario</option><option value="AUDITOR">Auditor</option></select></label><label>Granja<select name="granjasIds" required>{farms.map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}</select></label></>}
      {authMode === 'login' && <label>Contraseña<input name="clave" type="password" autoComplete="current-password" required /></label>}
      {authMode === 'recover' && <><label>Código de recuperación<input name="codigo" pattern="[A-Za-z0-9_-]{32}" required /></label><label>Nueva contraseña<input name="claveNueva" type="password" minLength={8} maxLength={72} required /></label><p className="muted">Solicita un código de un solo uso al administrador autorizado.</p></>}
      {error && <p className="error">{error}</p>}{message && <p className="success">{message}</p>}<button disabled={busy}>{busy ? 'Procesando…' : authMode === 'login' ? 'Continuar' : authMode === 'register' ? 'Crear cuenta' : 'Actualizar contraseña'}</button>
    </form>
  </main>

  return <main className="shell">
    <header><div><p className="eyebrow">MEDICIÓN DE CLORO</p><h1>Hola, {(profile?.nombre ?? session.usuario.nombre).split(' ')[0]}</h1></div><button className="quiet" onClick={() => { sessionStorage.removeItem('session'); setSession(null) }}>Salir</button></header>
    {error && <p className="error notice">{error}</p>}{message && <p className="success notice">{message}</p>}
    <section className="summary"><div><span>Puntos</span><strong>{points.length}</strong></div><div><span>Lecturas</span><strong>{measurements.length}</strong></div><div><span>Alertas abiertas</span><strong>{alerts.filter(alert => !alert.atendida).length}</strong></div></section>
    {pending.length > 0 && <section className="card sync"><span>{pending.length} lecturas pendientes</span><button disabled={busy} onClick={() => void syncPending()}>Sincronizar</button></section>}
    {session.usuario.rol === 'JEFATURA' && <section className="card"><h2>Administrar puntos</h2><form key={editingPoint?.id ?? 'new-point'} onSubmit={savePoint}><label>Granja<select name="granjaId" defaultValue={editingPoint?.granjaId ?? farms[0]?.id} required>{farms.map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}</select></label><label>Nombre<input name="nombre" maxLength={100} defaultValue={editingPoint?.nombre} required /></label><label>Código<input name="codigo" maxLength={30} defaultValue={editingPoint?.codigo} required /></label><label>Ubicación<input name="ubicacion" maxLength={150} defaultValue={editingPoint?.ubicacion} /></label><label>Densidad<input name="densidad" maxLength={50} defaultValue={editingPoint?.densidad ?? 'Media'} required /></label><label>Galpón<input name="galpon" maxLength={100} defaultValue={editingPoint?.galpon} required /></label><label>Tipo<input name="tipo" maxLength={50} defaultValue={editingPoint?.tipo} required /></label><div className="thresholds"><label>Crítico bajo<input name="criticoBajo" type="number" min="0" step="0.001" defaultValue={editingPoint?.criticoBajo ?? 0} /></label><label>Normal bajo<input name="normalBajo" type="number" min="0" step="0.001" defaultValue={editingPoint?.normalBajo ?? 1} /></label><label>Normal alto<input name="normalAlto" type="number" min="0" step="0.001" defaultValue={editingPoint?.normalAlto ?? 3} /></label><label>Crítico alto<input name="criticoAlto" type="number" min="0" step="0.001" defaultValue={editingPoint?.criticoAlto ?? 4} /></label></div><button>{editingPoint ? 'Actualizar punto' : 'Crear punto'}</button>{editingPoint && <button type="button" className="quiet" onClick={() => setEditingPoint(null)}>Cancelar</button>}</form>{points.map(point => <article className="row" key={point.id}><div><strong>{point.codigo} · {point.nombre}</strong><small>{point.galpon} · {point.tipo}</small></div><button className="quiet" onClick={() => setEditingPoint(point)}>Editar</button><button className="quiet" onClick={() => void deletePoint(point.id)}>Eliminar</button></article>)}</section>}
    <section className="card"><h2>{editing ? 'Editar medición' : 'Nueva medición'}</h2><form key={editing?.id ?? 'new'} onSubmit={saveMeasurement}><label>Punto<select name="puntoId" required defaultValue={editing?.puntoId}>{points.map(point => <option key={point.id} value={point.id}>{point.codigo} · {point.nombre}</option>)}</select></label><label>Cloro (mg/L)<input name="nivel" type="number" min="0" max="20" step="0.001" defaultValue={editing?.nivelCloroMgL} required /></label><button disabled={busy || points.length === 0}>Guardar medición</button>{editing && <button type="button" className="quiet" onClick={() => setEditing(null)}>Cancelar edición</button>}</form></section>
    <section className="card"><div className="section-head"><h2>Historial</h2><button className="quiet" onClick={() => void load()}>Actualizar</button></div>{measurements.slice(0, 40).map(item => <article className="row" key={item.id}><div><strong>{points.find(point => point.id === item.puntoId)?.codigo ?? `Punto ${item.puntoId}`}</strong><small>{item.fechaHora ? new Date(item.fechaHora).toLocaleString('es-CL') : 'Sin fecha'}</small></div><b>{Number(item.nivelCloroMgL).toFixed(3)} mg/L</b>{['OPERARIO','SUPERVISOR','JEFATURA'].includes(session.usuario.rol) && <button className="quiet" onClick={() => setEditing(item)}>Editar</button>}{session.usuario.rol === 'JEFATURA' && <button className="quiet" onClick={() => void deleteMeasurement(item.id)}>Eliminar</button>}</article>)}</section>
    <section className="card"><div className="section-head"><h2>Alertas</h2><button className="quiet" onClick={() => void enableNotifications()}>Activar avisos</button></div>{alerts.length === 0 && <p className="muted">Sin alertas para mostrar.</p>}{alerts.map(alert => <article className="row" key={alert.id}><div><strong>{alert.puntoNombre} · {alert.estado}</strong><small>{Number(alert.nivelCloro).toFixed(3)} mg/L · {new Date(alert.fechaHora).toLocaleString('es-CL')}</small></div>{!alert.tieneAccion && ['SUPERVISOR','JEFATURA'].includes(session.usuario.rol) && <button className="quiet" onClick={() => void addCorrectiveAction(alert.id)}>Registrar acción</button>}{!alert.atendida && ['SUPERVISOR','JEFATURA'].includes(session.usuario.rol) && <button className="quiet" onClick={() => void closeAlert(alert.id)}>Cerrar</button>}</article>)}</section>
    <section className="card"><h2>Perfil</h2><form key={profile ? `${profile.nombre}-${profile.direccion}` : 'profile-loading'} onSubmit={saveProfile}><label>Nombre<input name="nombre" defaultValue={profile?.nombre ?? session.usuario.nombre} maxLength={120} required /></label><label>Correo<input value={profile?.correo ?? session.usuario.correo} readOnly /></label><label>Dirección<input name="direccion" defaultValue={profile?.direccion ?? ''} maxLength={180} required /></label><button>Guardar perfil</button></form></section>
    <section className="card"><h2>Cámara y galería</h2><label>Tomar foto o elegir desde Fotos<input type="file" accept="image/*" capture="environment" onChange={event => { const file=event.target.files?.[0];if(photoUrl)URL.revokeObjectURL(photoUrl);setPhotoUrl(file?URL.createObjectURL(file):'') }} /></label>{photoUrl && <img className="photo" src={photoUrl} alt="Vista previa local" />}<p className="muted">La fotografía se conserva en esta vista del dispositivo. El backend actual no tiene una ruta de carga.</p></section>
    <section className="card"><h2>Clima de la granja</h2><Weather /></section>
    <p className="muted foot">Rol {session.usuario.rol}. Las lecturas pendientes permanecen en IndexedDB. El historial en caché es de solo lectura sin conexión.</p>
  </main>
}

function Weather() {
  const saved = localStorage.getItem('weather-coordinates')
  const coords = saved ? JSON.parse(saved) as { lat: number; lon: number } : { lat: -33.45, lon: -70.66 }
  const [result, setResult] = useState('Consulta temperatura, humedad y precipitación actuales.')
  async function lookup(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault(); const form = new FormData(event.currentTarget)
    const lat = Number(form.get('lat')); const lon = Number(form.get('lon'))
    if (!Number.isFinite(lat) || !Number.isFinite(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180) { setResult('Coordenadas inválidas.'); return }
    localStorage.setItem('weather-coordinates', JSON.stringify({ lat, lon }))
    try {
      const response = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}&current=temperature_2m,relative_humidity_2m,precipitation`)
      if (!response.ok) throw new Error()
      const data = await response.json() as { current: { temperature_2m: number; relative_humidity_2m: number; precipitation: number } }
      setResult(`${data.current.temperature_2m} °C · ${data.current.relative_humidity_2m}% humedad · ${data.current.precipitation} mm precipitación`)
    } catch { setResult('No fue posible consultar Open-Meteo. Comprueba la conexión.') }
  }
  return <form onSubmit={lookup}><label>Latitud<input name="lat" type="number" min="-90" max="90" step="any" defaultValue={coords.lat} required /></label><label>Longitud<input name="lon" type="number" min="-180" max="180" step="any" defaultValue={coords.lon} required /></label><button>Consultar clima</button><p className="muted">{result}</p></form>
}
