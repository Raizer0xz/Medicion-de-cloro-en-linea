import { useEffect, useMemo, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { Bell, ClipboardPlus, History, Home, MapPinned, Moon, Sun, UserRound, LocateFixed, CircleAlert, CircleCheck, RefreshCw, WifiOff } from 'lucide-react'
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from 'react-leaflet'
import 'leaflet/dist/leaflet.css'
import packageInfo from '../package.json'
import DateRangeFilters from './DateRangeFilters'
import { measurementPayload, requiresReview, sendMeasurement } from './measurements'
import type { Measurement, OfflineMeasurement } from './measurements'
import SharePanel from './SharePanel'
import ShareAccessPanel from './ShareAccessPanel'
import RevisionHistory from './RevisionHistory'

type Point = { id: number; granjaId: number; nombre: string; codigo: string; ubicacion?: string; densidad: string; galpon: string; tipo: string; criticoBajo?: number; normalBajo?: number; normalAlto?: number; criticoAlto?: number; nivelActual?: number }
type Alert = { id: number; puntoId: number; puntoNombre: string; nivelCloro: number; estado: string; fechaHora: string; atendida: boolean; cerradaPor?: string; tieneAccion: boolean }
type Farm = { id: number; nombre: string; empresaId?: number; empresaNombre?: string; logoUrl?: string | null; ubicacion?: string | null; latitud?: number | null; longitud?: number | null }
type Company = { id: number; nombre: string; logoUrl?: string | null; ubicacion?: string | null; latitud?: number | null; longitud?: number | null }
type User = { id: number; nombre: string; correo: string; direccion: string; telefono?: string | null; fotoPerfilDisponible?: boolean; rol: string; granjasIds: number[] }
type ManagedUser = { id: number; nombre: string; correo: string; direccion: string; rol: string; granjas: Farm[] }
type Session = { token: string; usuario: User }
type CachedSnapshot = { companies?: Company[]; farms?: Farm[]; profile?: User; points: Point[]; measurements: Measurement[]; alerts: Alert[] }
type LocalPhoto = { id: string; ownerId: number; farmId?: number; file: File; savedAt: string }
type OfflineBackup = { format: 'cloro-offline-v1'; ownerId: number; exportedAt: string; measurements: OfflineMeasurement[]; photos: Array<Omit<LocalPhoto, 'file'> & { fileName: string; fileType: string; fileLastModified: number; fileBase64: string }> }
type AuthMode = 'login' | 'register' | 'recover'
type Section = 'inicio' | 'mediciones' | 'mapa' | 'historial' | 'alertas' | 'perfil'
type ChlorineState = 'normal' | 'advertencia' | 'critico'
type SyncHealth = 'offline' | 'syncing' | 'error' | 'checking' | 'pending' | 'ready'
class ApiConnectionError extends Error {}
class ApiRequestError extends Error {
  constructor(readonly status: number, message: string) { super(message) }
}
// Caddy usa el origen actual. Solo la vista previa LAN usa dos puertos HTTPS.
const API = import.meta.env.DEV || import.meta.env.MODE === 'preview-lan'
  ? (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080').replace(/\/+$/, '') : ''
const OFFLINE_MESSAGE = 'Sin internet. Puedes usar los datos guardados en este dispositivo.'
const DB_NAME = 'medicion-cloro-offline'
const ADMIN_ROLES = ['JEFATURA', 'ADMINISTRADOR', 'ADMINISTRADOR_PLATAFORMA']

function sessionExpiry(token: string): number {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return typeof payload.exp === 'number' ? payload.exp * 1000 : 0
  } catch { return 0 }
}

function SyncStatus({ health, pending, localPhotos, lastSyncAt, allowSync, onSync }: {
  health: SyncHealth; pending: number; localPhotos: number; lastSyncAt: string
  allowSync: boolean; onSync: () => void
}) {
  const states = {
    offline: { text: 'Sin internet', Icon: WifiOff },
    syncing: { text: 'Enviando al servidor', Icon: RefreshCw },
    error: { text: 'Servidor sin respuesta', Icon: CircleAlert },
    checking: { text: 'Comprobando servidor', Icon: RefreshCw },
    pending: { text: 'Conectado. Hay envíos pendientes', Icon: CircleAlert },
    ready: { text: allowSync ? 'Conectado y al día' : 'Servidor disponible', Icon: CircleCheck },
  }
  const { text, Icon } = states[health]
  const sent = lastSyncAt ? new Date(lastSyncAt).toLocaleString('es-CL') : 'Sin envíos confirmados'
  return <aside className={`sync-indicator ${health}`} aria-label="Estado de sincronización">
    <div className="sync-indicator-details" role="status">
      <Icon aria-hidden size={25} />
      <div><strong>{text}</strong>
        {allowSync && <div className="sync-indicator-counts">
          <span>Mediciones pendientes {pending}</span>
          <span>Fotos guardadas en este dispositivo {localPhotos}</span>
          <span>{lastSyncAt ? `Último envío ${sent}` : sent}</span>
        </div>}
      </div>
    </div>
    {allowSync && <button className="secondary-button" type="button" disabled={health === 'syncing' || health === 'offline'} onClick={onSync}>
      Sincronizar ahora
    </button>}
  </aside>
}

function openOfflineDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const opening = indexedDB.open(DB_NAME, 3)
    opening.onupgradeneeded = () => {
      if (!opening.result.objectStoreNames.contains('pending-measurements')) opening.result.createObjectStore('pending-measurements', { keyPath: 'localId' })
      if (!opening.result.objectStoreNames.contains('api-cache')) opening.result.createObjectStore('api-cache')
      if (!opening.result.objectStoreNames.contains('local-photos')) {
        opening.result.createObjectStore('local-photos', { keyPath: 'id' }).createIndex('owner', 'ownerId')
      }
    }
    opening.onsuccess = () => {
      opening.result.onversionchange = () => opening.result.close()
      resolve(opening.result)
    }
    opening.onblocked = () => reject(new Error('Cierra las otras pestañas de Cloro para actualizar el almacenamiento local.'))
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
    request.onsuccess = () => {
      db.close()
      resolve((request.result as OfflineMeasurement[]).filter(item => item.ownerId === ownerId)
        .map(item => item.status === 'syncing' ? { ...item, status: 'pending' as const } : item)
        .sort((left, right) => left.createdAt.localeCompare(right.createdAt)))
    }
    request.onerror = () => { db.close(); reject(request.error) }
  })
}

async function savePending(item: OfflineMeasurement, onlyIfPresent = false): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('pending-measurements', 'readwrite')
    const queue = transaction.objectStore('pending-measurements')
    if (onlyIfPresent) {
      const existing = queue.get(item.localId)
      existing.onsuccess = () => { if (existing.result) queue.put(item) }
    } else queue.add(item)
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onabort = () => { db.close(); reject(transaction.error) }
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

async function userPhotos(ownerId: number): Promise<LocalPhoto[]> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const request = db.transaction('local-photos').objectStore('local-photos').index('owner').getAll(ownerId)
    request.onsuccess = () => { db.close(); resolve(request.result as LocalPhoto[]) }
    request.onerror = () => { db.close(); reject(request.error) }
  })
}

async function savePhoto(photo: LocalPhoto): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('local-photos', 'readwrite')
    transaction.objectStore('local-photos').add(photo)
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onabort = () => { db.close(); reject(transaction.error) }
  })
}

async function replacePhoto(photo: LocalPhoto): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('local-photos', 'readwrite')
    transaction.objectStore('local-photos').put(photo)
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onerror = () => { db.close(); reject(transaction.error) }
  })
}

async function removePhoto(id: string): Promise<void> {
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('local-photos', 'readwrite')
    transaction.objectStore('local-photos').delete(id)
    transaction.oncomplete = () => { db.close(); resolve() }
    transaction.onerror = () => { db.close(); reject(transaction.error) }
  })
}

function readPhotoBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result).split(',')[1] ?? '')
    reader.onerror = () => reject(reader.error)
    reader.readAsDataURL(file)
  })
}

async function exportOfflineBackup(ownerId: number): Promise<void> {
  const [measurements, photos] = await Promise.all([pendingMeasurements(ownerId), userPhotos(ownerId)])
  const backup: OfflineBackup = {
    format: 'cloro-offline-v1', ownerId, exportedAt: new Date().toISOString(),
    measurements: measurements.filter(item => item.status !== 'syncing'),
    photos: await Promise.all(photos.map(async photo => ({
      id: photo.id, ownerId: photo.ownerId, farmId: photo.farmId, savedAt: photo.savedAt,
      fileName: photo.file.name, fileType: photo.file.type, fileLastModified: photo.file.lastModified,
      fileBase64: await readPhotoBase64(photo.file),
    }))),
  }
  const blob = new Blob([JSON.stringify(backup)], { type: 'application/json' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = `cloro-pendientes-${ownerId}-${new Date().toISOString().slice(0, 10)}.json`
  link.click()
  window.setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}

async function importOfflineBackup(file: File, ownerId: number): Promise<{ measurements: number; photos: number; skipped: number }> {
  if (file.size > 100 * 1024 * 1024) throw new Error('La copia supera el límite seguro de 100 MB.')
  const backup = JSON.parse(await file.text()) as OfflineBackup
  if (backup.format !== 'cloro-offline-v1' || backup.ownerId !== ownerId || !Array.isArray(backup.measurements) || !Array.isArray(backup.photos)) {
    throw new Error('La copia no corresponde al formato o a la cuenta actualmente iniciada.')
  }
  if (backup.measurements.some(item => item.ownerId !== ownerId || typeof item.localId !== 'string' || !item.payload) ||
      backup.photos.some(photo => photo.ownerId !== ownerId || typeof photo.id !== 'string' || typeof photo.fileBase64 !== 'string')) {
    throw new Error('La copia contiene registros con propietario o formato no válido.')
  }
  const [existingMeasurements, existingPhotos] = await Promise.all([pendingMeasurements(ownerId), userPhotos(ownerId)])
  const measurementIds = new Set(existingMeasurements.map(item => item.localId))
  const photoIds = new Set(existingPhotos.map(item => item.id))
  const newMeasurements = backup.measurements.filter(item => !measurementIds.has(item.localId))
  const newPhotos = backup.photos.filter(item => !photoIds.has(item.id)).map(photo => {
    const decoded = atob(photo.fileBase64)
    const bytes = new Uint8Array(decoded.length)
    for (let index = 0; index < decoded.length; index++) bytes[index] = decoded.charCodeAt(index)
    return { id: photo.id, ownerId, farmId: photo.farmId, savedAt: photo.savedAt,
      file: new File([bytes], photo.fileName, { type: photo.fileType, lastModified: photo.fileLastModified }) }
  })
  const db = await openOfflineDb()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction(['pending-measurements', 'local-photos'], 'readwrite')
    const measurementStore = transaction.objectStore('pending-measurements')
    const photoStore = transaction.objectStore('local-photos')
    newMeasurements.forEach(item => measurementStore.add({ ...item, status: 'pending' }))
    newPhotos.forEach(photo => photoStore.add(photo))
    transaction.oncomplete = () => { db.close(); resolve({ measurements: newMeasurements.length, photos: newPhotos.length,
      skipped: backup.measurements.length + backup.photos.length - newMeasurements.length - newPhotos.length }) }
    transaction.onabort = () => { db.close(); reject(transaction.error ?? new Error('No se pudo completar la importación.')) }
    transaction.onerror = () => { db.close(); reject(transaction.error ?? new Error('No se pudo completar la importación.')) }
  })
}

export default function App() {
  const [session, setSession] = useState<Session | null>(() => {
    try {
      const stored = JSON.parse(sessionStorage.getItem('session') ?? 'null') as Session | null
      if (stored?.usuario?.id && sessionExpiry(stored.token) > Date.now()) return stored
    } catch { /* Una sesión local incompleta requiere autenticarse de nuevo. */ }
    sessionStorage.removeItem('session')
    return null
  })
  const currentSession = useRef(session)
  const [authMode, setAuthMode] = useState<AuthMode>('login')
  const [loginRoleHint, setLoginRoleHint] = useState<'ADMINISTRADOR' | 'SUPERVISOR' | 'OPERARIO'>('OPERARIO')
  const [rememberEmail, setRememberEmail] = useState(localStorage.getItem('cloro-remember-email') === 'true')
  const [rememberedEmail, setRememberedEmail] = useState(localStorage.getItem('cloro-remembered-email') ?? '')
  const [registrationPassword, setRegistrationPassword] = useState('')
  const [farms, setFarms] = useState<Farm[]>([])
  const [companies, setCompanies] = useState<Company[]>([])
  const [points, setPoints] = useState<Point[]>([])
  const [measurements, setMeasurements] = useState<Measurement[]>([])
  const [alerts, setAlerts] = useState<Alert[]>([])
  const [profile, setProfile] = useState<User | null>(null)
  const [pending, setPending] = useState<OfflineMeasurement[]>([])
  const [photos, setPhotos] = useState<LocalPhoto[]>([])
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [online, setOnline] = useState(navigator.onLine)
  const [backendAvailable, setBackendAvailable] = useState<boolean | null>(null)
  const [syncing, setSyncing] = useState(false)
  const syncLock = useRef(false)
  const saveLock = useRef(false)
  const [editing, setEditing] = useState<Measurement | null>(null)
  const [editingPoint, setEditingPoint] = useState<Point | null>(null)
  const [editingCompany, setEditingCompany] = useState<Company | null>(null)
  const [editingFarm, setEditingFarm] = useState<Farm | null>(null)
  const [photoUrl, setPhotoUrl] = useState('')
  const [profilePhotoUrl, setProfilePhotoUrl] = useState('')
  const [selectedPhotoId, setSelectedPhotoId] = useState('')
  const [measurementGps, setMeasurementGps] = useState<{ latitud: number; longitud: number; precisionGpsMetros: number } | null>(null)
  const [gpsMessage, setGpsMessage] = useState('')
  const [measurementLevel, setMeasurementLevel] = useState('')
  const [measurementPointId, setMeasurementPointId] = useState('')
  const [measurementFormDirty, setMeasurementFormDirty] = useState(false)
  const [updateAvailable, setUpdateAvailable] = useState(false)
  const lastSyncAt = session ? localStorage.getItem(`cloro-last-sync:${session.usuario.id}`) ?? '' : ''
  const gpsRequest = useRef(0)
  const measurementFormRef = useRef<HTMLFormElement>(null)
  const authSubmitLock = useRef(false)
  const [section, setSection] = useState<Section>('inicio')
  const [theme, setTheme] = useState<'light' | 'dark'>(() => localStorage.getItem('cloro-theme') === 'light' ? 'light' : 'dark')
  const [farmFilter, setFarmFilter] = useState('all')
  const [companyFilter, setCompanyFilter] = useState('all')
  const [pointFilter, setPointFilter] = useState('all')
  const [alertFilter, setAlertFilter] = useState<'active' | 'resolved' | 'all'>('active')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')

  useEffect(() => {
    document.documentElement.dataset.theme = theme
    localStorage.setItem('cloro-theme', theme)
  }, [theme])

  useEffect(() => {
    const showUpdate = () => setUpdateAvailable(true)
    window.addEventListener('cloro-update-available', showUpdate)
    return () => window.removeEventListener('cloro-update-available', showUpdate)
  }, [])

  function applyAvailableUpdate() {
    if (busy) return
    if (measurementFormDirty && !window.confirm('Hay una medición sin guardar. Si actualizas ahora, se descartarán esos campos. ¿Continuar?')) return
    setUpdateAvailable(false)
    window.dispatchEvent(new Event('cloro-apply-update'))
  }

  useEffect(() => () => { if (photoUrl) URL.revokeObjectURL(photoUrl) }, [photoUrl])

  useEffect(() => {
    let active = true
    let url = ''
    if (session && profile?.fotoPerfilDisponible) {
      void fetch(`${API}/api/v1/usuarios/perfil/foto`, { headers: { Authorization: `Bearer ${session.token}` }, cache: 'no-store' })
        .then(response => response.ok ? response.blob() : Promise.reject(new Error('Foto de perfil no disponible.')))
        .then(blob => { if (active) { url = URL.createObjectURL(blob); setProfilePhotoUrl(url) } })
        .catch(() => { if (active) setProfilePhotoUrl('') })
    } else setProfilePhotoUrl('')
    return () => { active = false; if (url) URL.revokeObjectURL(url) }
  }, [session?.token, profile?.fotoPerfilDisponible])

  const farmsForCompany = useMemo(() => farms.filter(farm => companyFilter === 'all' || farm.empresaId === Number(companyFilter)), [farms, companyFilter])
  useEffect(() => {
    if (session?.usuario.rol === 'OPERARIO' && farmsForCompany.length &&
        (farmFilter === 'all' || !farmsForCompany.some(farm => String(farm.id) === farmFilter))) {
      setFarmFilter(String(farmsForCompany[0].id))
      setPointFilter('all')
    }
  }, [session?.usuario.rol, farmsForCompany, farmFilter])
  const visiblePoints = useMemo(() => points.filter(point => {
    const farmAllowed = farmsForCompany.some(farm => farm.id === point.granjaId)
    return farmAllowed && (farmFilter === 'all' || point.granjaId === Number(farmFilter))
  }), [points, farmsForCompany, farmFilter])
  const filteredMeasurements = useMemo(() => measurements.filter(item => {
    const point = points.find(candidate => candidate.id === item.puntoId)
    if (!point) return false
    if (!farmsForCompany.some(farm => farm.id === point.granjaId)) return false
    if (farmFilter !== 'all' && point.granjaId !== Number(farmFilter)) return false
    if (pointFilter !== 'all' && item.puntoId !== Number(pointFilter)) return false
    const day = item.fechaHora?.slice(0, 10) ?? ''
    if (fromDate && day < fromDate) return false
    if (toDate && day > toDate) return false
    return true
  }), [measurements, points, farmsForCompany, farmFilter, pointFilter, fromDate, toDate])
  const alertsForSelection = useMemo(() => alerts.filter(alert => {
    const point = points.find(item => item.id === alert.puntoId)
    if (!point || !farmsForCompany.some(farm => farm.id === point.granjaId)) return false
    if (farmFilter !== 'all' && point.granjaId !== Number(farmFilter)) return false
    return true
  }), [alerts, points, farmsForCompany, farmFilter])
  const visibleAlerts = useMemo(() => alertsForSelection.filter(alert => alertFilter === 'all' || (alertFilter === 'active' ? !alert.atendida : alert.atendida)), [alertsForSelection, alertFilter])
  const statistics = useMemo(() => {
    const values = filteredMeasurements.map(item => Number(item.nivelCloroMgL)).filter(Number.isFinite)
    const average = values.length ? values.reduce((sum, value) => sum + value, 0) / values.length : null
    const deviation = values.length > 1 && average !== null
      ? Math.sqrt(values.reduce((sum, value) => sum + (value - average) ** 2, 0) / values.length)
      : 0
    const within = filteredMeasurements.filter(item => {
      const point = points.find(candidate => candidate.id === item.puntoId)
      const value = Number(item.nivelCloroMgL)
      return value >= (point?.normalBajo ?? 3) && value <= (point?.normalAlto ?? 5)
    }).length
    const distribution = filteredMeasurements.reduce((counts, item) => {
      counts[stateFor(Number(item.nivelCloroMgL), points.find(point => point.id === item.puntoId))] += 1
      return counts
    }, { normal: 0, advertencia: 0, critico: 0 })
    const now = new Date()
    const startToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
    const weekAgo = startToday - 6 * 24 * 60 * 60 * 1000
    const monthAgo = startToday - 29 * 24 * 60 * 60 * 1000
    const inRange = (item: Measurement, start: number) => new Date(item.fechaHora).getTime() >= start
    const anomalyIds = values.length >= 8 && deviation > 0
      ? new Set(filteredMeasurements.filter(item => Math.abs(Number(item.nivelCloroMgL) - (average ?? 0)) / deviation > 3).map(item => item.id))
      : new Set<number>()
    return {
      total: values.length,
      average,
      minimum: values.length ? Math.min(...values) : null,
      maximum: values.length ? Math.max(...values) : null,
      deviation,
      compliance: values.length ? Math.round(within / values.length * 100) : null,
      distribution,
      today: filteredMeasurements.filter(item => inRange(item, startToday)).length,
      week: filteredMeasurements.filter(item => inRange(item, weekAgo)).length,
      month: filteredMeasurements.filter(item => inRange(item, monthAgo)).length,
      anomalyIds,
    }
  }, [filteredMeasurements, points])
  const todayKey = new Date().toLocaleDateString('en-CA')
  const measuredPointIdsToday = new Set(measurements.filter(item => item.fechaHora?.slice(0, 10) === todayKey).map(item => item.puntoId))
  const pointsWithoutReadingToday = visiblePoints.filter(point => !measuredPointIdsToday.has(point.id)).length
  const selectedCompanyName = companies.find(company => String(company.id) === companyFilter)?.nombre
  const selectedFarmName = farmFilter === 'all' ? 'Todas las granjas autorizadas' : farmsForCompany.find(farm => String(farm.id) === farmFilter)?.nombre
  const shareItems = farmFilter === 'all' ? [] : [
    ...filteredMeasurements.map(record => ({
      key: `measurement-${record.id}`,
      label: `Medición ${record.id} de ${new Date(record.fechaHora).toLocaleDateString('es-CL')}`,
      text: `${selectedFarmName}. Medición de cloro de ${record.nivelCloroMgL} mg/L en ${points.find(point => point.id === record.puntoId)?.nombre ?? 'el punto registrado'}, ${new Date(record.fechaHora).toLocaleString('es-CL')}.`,
    })),
    ...alertsForSelection.map(alert => ({
      key: `alert-${alert.id}`,
      label: `${alert.atendida ? 'Alerta atendida' : 'Alerta activa'} de ${alert.puntoNombre}`,
      text: `${selectedFarmName}. Alerta de cloro en ${alert.puntoNombre}, ${alert.nivelCloro} mg/L, ${new Date(alert.fechaHora).toLocaleString('es-CL')}.`,
    })),
  ]
  const measurementPoint = visiblePoints.find(point => point.id === Number(measurementPointId))
    ?? visiblePoints.find(point => point.id === Number(pointFilter)) ?? visiblePoints[0]
  const parsedMeasurementLevel = Number(measurementLevel.trim().replace(',', '.'))
  const liveMeasurementStatus: ChlorineState | null = measurementLevel.trim() && Number.isFinite(parsedMeasurementLevel)
    ? stateFor(parsedMeasurementLevel, measurementPoint) : null

  async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
    if (!API && window.location.protocol !== 'https:') throw new Error('No se configuró VITE_API_BASE_URL para esta compilación. Vuelve a generar la PWA con la dirección HTTPS del backend.')
    const controller = new AbortController()
    const isAuthenticationRequest = path.startsWith('/api/v1/auth/')
    // Safari en iPhone puede tardar más en la primera conexión TLS o al despertar el backend.
    // Un plazo corto hacía que fetch se cancelara antes de recibir respuesta.
    const timeout = window.setTimeout(() => controller.abort(), isAuthenticationRequest ? 45000 : 30000)
    let response: Response
    try {
      response = await fetch(`${API}${path}`, {
        ...init,
        signal: controller.signal,
        headers: {
          'Content-Type': 'application/json',
          ...(session ? { Authorization: `Bearer ${session.token}` } : {}),
          ...init.headers,
        },
      })
    } catch (cause) {
      if (controller.signal.aborted || (cause instanceof DOMException && cause.name === 'AbortError')) {
        throw new ApiConnectionError(isAuthenticationRequest
          ? 'El servidor tardó demasiado en responder. Comprueba la conexión y vuelve a intentarlo.'
          : 'La solicitud tardó demasiado. Comprueba la conexión y vuelve a intentarlo.')
      }
      throw new ApiConnectionError('No se pudo conectar con el servidor. Comprueba la red y la dirección de la API.')
    } finally { window.clearTimeout(timeout) }
    if (!response.ok) {
      if (response.status === 401 && session && currentSession.current === session) closeSession()
      const endpoint = new URL(response.url).pathname
      throw new ApiRequestError(response.status, response.status === 401 ? 'La sesión venció o las credenciales son incorrectas.' :
        response.status === 409 && path === '/api/v1/mediciones' ? 'Conflicto de envío. Revisa el historial antes de volver a registrar la medición.' :
        response.status === 403 ? 'Tu rol no tiene permiso para esta operación.' :
          response.status === 404 ? `El backend no encontró ${endpoint}. Verifica la URL base y que la versión de la API esté activa.` :
            `La solicitud a ${endpoint} falló (${response.status}).`)
    }
    return response.status === 204 ? undefined as T : await response.json() as T
  }

  async function load() {
    if (!session) return
    const ownerId = session.usuario.id
    const showSnapshot = (snapshot: CachedSnapshot) => {
      setCompanies(snapshot.companies ?? [])
      setFarms(snapshot.farms ?? [])
      setPoints(snapshot.points)
      setMeasurements(snapshot.measurements)
      setAlerts(snapshot.alerts)
      setProfile(snapshot.profile ?? null)
    }
    try {
      if (!navigator.onLine) throw new ApiConnectionError(OFFLINE_MESSAGE)
      const [nextCompanies, nextFarms, nextPoints, nextMeasurements, nextAlerts, nextProfile] = await Promise.all([
        request<Company[]>('/api/v1/empresas'),
        request<Farm[]>('/api/v1/granjas'),
        request<Point[]>('/api/v1/puntos'), request<Measurement[]>('/api/v1/mediciones'),
        request<Alert[]>('/api/v1/alertas'), request<User>('/api/v1/usuarios/perfil'),
      ])
      if (currentSession.current !== session) return
      const snapshot = { companies: nextCompanies, farms: nextFarms, points: nextPoints,
        measurements: nextMeasurements, alerts: nextAlerts, profile: nextProfile }
      showSnapshot(snapshot)
      setError(current => current === OFFLINE_MESSAGE ? '' : current)
      setCompanyFilter(current => (current === 'all' || !nextCompanies.some(company => String(company.id) === current)) && nextCompanies.length ? String(nextCompanies[0].id) : current)
      await saveSnapshot(ownerId, snapshot)
    } catch (cause) {
      if (currentSession.current !== session) return
      // Un rechazo de permisos no habilita datos antiguos de la granja.
      if (cause instanceof ApiRequestError && cause.status === 403) {
        showSnapshot({ points: [], measurements: [], alerts: [] })
      } else {
        const cached = await readSnapshot(ownerId).catch(() => undefined)
        if (cached && currentSession.current === session) showSnapshot(cached)
      }
      if (currentSession.current === session) setError(cause instanceof Error ? cause.message : 'No se pudo actualizar la información.')
    }
  }

  function clearMeasurement() {
    gpsRequest.current++
    measurementFormRef.current?.reset()
    setEditing(null); setMeasurementGps(null); setGpsMessage('')
    setMeasurementLevel(''); setMeasurementPointId(''); setMeasurementFormDirty(false)
  }

  function closeSession() {
    currentSession.current = null
    sessionStorage.removeItem('session')
    setSession(null)
    setCompanies([]); setFarms([]); setPoints([]); setMeasurements([]); setAlerts([]); setProfile(null)
    setPending([]); setPhotos([]); setPhotoUrl(''); setSelectedPhotoId(''); setMessage(''); setError('')
    clearMeasurement()
    setEditingCompany(null); setEditingPoint(null); setEditingFarm(null)
    setFromDate(''); setToDate(''); setRegistrationPassword('')
    setCompanyFilter('all'); setFarmFilter('all'); setPointFilter('all'); setSection('inicio')
  }

  useEffect(() => {
    const refresh = () => {
      setOnline(navigator.onLine)
      if (document.visibilityState === 'visible') void syncPending()
    }
    const disconnect = () => { setOnline(false); setBackendAvailable(null) }
    window.addEventListener('online', refresh)
    window.addEventListener('offline', disconnect)
    window.addEventListener('focus', refresh)
    window.addEventListener('pageshow', refresh)
    document.addEventListener('visibilitychange', refresh)
    const timer = window.setInterval(refresh, 30000)
    const remaining = session ? sessionExpiry(session.token) - Date.now() : 0
    const expiryTimer = session ? window.setTimeout(() => {
      if (currentSession.current !== session) return
      closeSession(); setError('Tu sesión venció. Inicia sesión para continuar; los pendientes se conservaron.')
    }, Math.max(0, Math.min(remaining, 2147483647))) : undefined
    if (session) {
      void pendingMeasurements(session.usuario.id).then(queue => {
        if (currentSession.current === session && !syncLock.current) setPending(queue)
      }).catch(() => setError('No se pudo abrir la cola de envíos en este dispositivo.'))
      void userPhotos(session.usuario.id).then(result => {
        if (currentSession.current !== session) return
        setPhotos(result)
        const latest = [...result].sort((a, b) => b.savedAt.localeCompare(a.savedAt))[0]
        if (latest) setPhotoUrl(URL.createObjectURL(latest.file))
      }).catch(() => setError('No se pudieron abrir las fotografías guardadas.'))
    }
    refresh()
    return () => {
      window.removeEventListener('online', refresh)
      window.removeEventListener('offline', disconnect)
      window.removeEventListener('focus', refresh)
      window.removeEventListener('pageshow', refresh)
      document.removeEventListener('visibilitychange', refresh)
      window.clearInterval(timer); window.clearTimeout(expiryTimer)
    }
  }, [session])

  async function submitAuth(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (authSubmitLock.current) return
    authSubmitLock.current = true
    setBusy(true); setError(''); setMessage('')
    const data = new FormData(event.currentTarget)
    if (authMode === 'register' && data.get('clave') !== data.get('claveConfirmacion')) {
      setError('Las contraseñas no coinciden.')
      authSubmitLock.current = false
      setBusy(false)
      return
    }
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
        if (!register) {
          if (rememberEmail) {
            localStorage.setItem('cloro-remember-email', 'true')
            localStorage.setItem('cloro-remembered-email', String(body.correo))
            setRememberedEmail(String(body.correo))
          } else {
            localStorage.removeItem('cloro-remember-email')
            localStorage.removeItem('cloro-remembered-email')
            setRememberedEmail('')
          }
        }
        if (!result.usuario?.id || sessionExpiry(result.token) <= Date.now()) throw new Error('El servidor no entregó una sesión válida.')
        sessionStorage.setItem('session', JSON.stringify(result)); currentSession.current = result; setSession(result)
      }
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo completar la solicitud.') }
    finally { authSubmitLock.current = false; setBusy(false) }
  }

  async function saveMeasurement(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!session || saveLock.current || session.usuario.rol === 'AUDITOR') return
    setError(''); setMessage('')
    const form = event.currentTarget
    const data = new FormData(form)
    const selectedPoint = visiblePoints.find(point => point.id === Number(data.get('puntoId')))
    if (!selectedPoint || (session?.usuario.rol === 'OPERARIO' &&
        (farmFilter === 'all' || selectedPoint.granjaId !== Number(farmFilter)))) {
      setError('Selecciona una granja autorizada y un punto de medición de esa granja.'); return
    }
    let payload
    try { payload = measurementPayload(data, editing, measurementGps) }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Revisa los valores de la medición.'); return }
    saveLock.current = true
    setBusy(true)
    try {
      if (editing) {
        await request(`/api/v1/mediciones/${editing.id}`, { method: 'PUT', body: JSON.stringify(payload) })
        if (currentSession.current !== session) return
        setMessage('Cambio recibido por el servidor.')
        void load()
      } else {
        const item: OfflineMeasurement = { localId: crypto.randomUUID(), ownerId: session.usuario.id,
          payload, createdAt: new Date().toISOString(), status: 'pending' }
        await savePending(item)
        if (currentSession.current !== session) return
        setPending(current => [...current, item])
        setMessage('Medición guardada en este dispositivo. Envío pendiente.')
        void syncPending()
      }
      if (currentSession.current !== session) return
      clearMeasurement()
    } catch (cause) {
      setError(editing && cause instanceof Error ? cause.message : 'No se pudo guardar la medición en el dispositivo. Los campos siguen en el formulario.')
    } finally { saveLock.current = false; setBusy(false) }
  }

  function captureMeasurementGps() {
    const attempt = ++gpsRequest.current
    setGpsMessage('Solicitando ubicación del dispositivo…')
    if (!navigator.geolocation) { setGpsMessage('Este navegador no ofrece geolocalización. Puedes guardar la medición sin GPS.'); return }
    navigator.geolocation.getCurrentPosition(
      position => { if (attempt !== gpsRequest.current) return; setMeasurementFormDirty(true); const captured = { latitud: position.coords.latitude, longitud: position.coords.longitude, precisionGpsMetros: position.coords.accuracy }; setMeasurementGps(captured); setGpsMessage(`Ubicación obtenida con precisión estimada de ${Math.round(captured.precisionGpsMetros)} m. Es evidencia complementaria, no prueba de presencia.`) },
      cause => { if (attempt !== gpsRequest.current) return; setGpsMessage(cause.code === cause.PERMISSION_DENIED ? 'Permiso de ubicación denegado. Puedes continuar sin GPS.' : cause.code === cause.TIMEOUT ? 'No se obtuvo ubicación a tiempo. Reintenta o continúa sin GPS.' : 'No se pudo obtener ubicación. Comprueba el servicio de localización.') },
      { enableHighAccuracy: true, maximumAge: 0, timeout: 12000 },
    )
  }

  async function isBackendAvailable(): Promise<boolean> {
    if (!navigator.onLine) return false
    const controller = new AbortController()
    const timer = window.setTimeout(() => controller.abort(), 8000)
    try {
      const response = await fetch(`${API}/actuator/health`, { cache: 'no-store', signal: controller.signal })
      return response.ok && (await response.json()).status === 'UP'
    } catch { return false }
    finally { window.clearTimeout(timer) }
  }

  async function syncPending(manual = false) {
    if (syncLock.current) return
    if (!navigator.onLine) {
      if (session) await load()
      return
    }
    syncLock.current = true
    try {
      const available = await isBackendAvailable()
      setBackendAvailable(available)
      if (currentSession.current !== session || !session) return
      if (!available) { await load(); return }
      const queued = await pendingMeasurements(session.usuario.id)
      setPending(queued)
      const eligible = queued.filter(item => manual || !item.requiresReview)
      setSyncing(eligible.length > 0)
      let confirmed = 0
      for (const item of eligible) {
        if (currentSession.current !== session || !navigator.onLine) break
        setPending(current => current.map(entry => entry.localId === item.localId ? { ...entry, status: 'syncing' } : entry))
        try {
          await sendMeasurement(item, request<Measurement>, removePending)
          localStorage.setItem(`cloro-last-sync:${session.usuario.id}`, new Date().toISOString())
          confirmed++
        } catch (cause) {
          const status = cause instanceof ApiRequestError ? cause.status : 0
          const review = requiresReview(status)
          const failed = { ...item, status: 'error' as const, requiresReview: review,
            lastError: cause instanceof Error ? cause.message : 'El envío sigue pendiente.' }
          await savePending(failed, true)
          if (cause instanceof ApiConnectionError || status >= 500) setBackendAvailable(false)
          if (!review) break
        }
      }
      if (currentSession.current !== session) return
      const remaining = await pendingMeasurements(session.usuario.id)
      if (currentSession.current !== session) return
      setPending(remaining)
      if (confirmed) setMessage(`${confirmed} ${confirmed === 1 ? 'medición recibida' : 'mediciones recibidas'} por el servidor.`)
      await load()
    } catch (cause) {
      if (currentSession.current === session) setError(cause instanceof Error ? cause.message : 'La sincronización quedó pendiente.')
    } finally { syncLock.current = false; setSyncing(false) }
  }

  async function capturePhoto(file: File) {
    if (!session) return
    if (!file.type.startsWith('image/')) { setError('Elige un archivo de imagen.'); return }
    const farm = farmsForCompany.find(candidate => String(candidate.id) === farmFilter)
    const photo = { id: crypto.randomUUID(), ownerId: session.usuario.id, farmId: farm?.id, file, savedAt: new Date().toISOString() }
    try {
      await savePhoto(photo)
      if (currentSession.current !== session) return
      setPhotos(current => [...current, photo])
      setSelectedPhotoId(photo.id)
      setPhotoUrl(URL.createObjectURL(file))
      setMessage('Fotografía guardada en este dispositivo.')
    } catch { setError('No se pudo guardar la fotografía. Comprueba el espacio disponible e inténtalo de nuevo.') }
  }

  async function replaceSelectedPhoto(file?: File) {
    if (!session || !selectedPhotoId || !file) return
    if (!file.type.startsWith('image/')) { setError('Elige un archivo de imagen.'); return }
    const current = photos.find(photo => photo.id === selectedPhotoId && photo.ownerId === session.usuario.id)
    if (!current) { setError('Selecciona primero una fotografía tuya.'); return }
    const updated = { ...current, file, savedAt: new Date().toISOString() }
    try {
      await replacePhoto(updated)
      setPhotos(items => items.map(photo => photo.id === updated.id ? updated : photo))
      setPhotoUrl(URL.createObjectURL(file))
      setMessage('Fotografía reemplazada en este dispositivo.')
    } catch { setError('No se pudo reemplazar la fotografía local.') }
  }

  async function deleteSelectedPhoto() {
    if (!session || !selectedPhotoId) return
    const photo = photos.find(item => item.id === selectedPhotoId && item.ownerId === session.usuario.id)
    if (!photo || !window.confirm(`Eliminar solo esta fotografía local (${new Date(photo.savedAt).toLocaleString('es-CL')})? La medición y el respaldo del origen no se borrarán.`)) return
    try {
      await removePhoto(photo.id)
      setPhotos(items => items.filter(item => item.id !== photo.id))
      setSelectedPhotoId('')
      setPhotoUrl('')
      setMessage('Fotografía local eliminada. Las mediciones se conservaron.')
    } catch { setError('No se pudo eliminar la fotografía local.') }
  }

  async function downloadOfflineBackup() {
    if (!session) return
    try {
      await exportOfflineBackup(session.usuario.id)
      setMessage('Copia privada descargada. Los pendientes siguen guardados en este dispositivo.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo preparar la copia local.') }
  }

  async function restoreOfflineBackup(file?: File) {
    if (!session || !file) return
    try {
      const imported = await importOfflineBackup(file, session.usuario.id)
      setPending(await pendingMeasurements(session.usuario.id))
      setPhotos(await userPhotos(session.usuario.id))
      setMessage(`Copia importada: ${imported.measurements} mediciones y ${imported.photos} fotos nuevas. ${imported.skipped} duplicadas se omitieron. La copia del origen permanece intacta.`)
      if (imported.measurements) void syncPending()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo importar la copia local.') }
  }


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
      const openAlerts = alertsForSelection.filter(alert => !alert.atendida).length
      if (openAlerts) new Notification('Alertas de cloro', { body: `Hay ${openAlerts} alertas abiertas.` })
      else setMessage('No hay alertas abiertas.')
    } else setError('No se autorizó el permiso de notificaciones.')
  }

  async function saveProfile(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault(); const data = new FormData(event.currentTarget)
    try { setProfile(await request<User>('/api/v1/usuarios/perfil', { method: 'PUT', body: JSON.stringify({ nombre: data.get('nombre'), direccion: data.get('direccion'), telefono: data.has('telefono') ? data.get('telefono') : profile?.telefono ?? null }) })); setMessage('Perfil actualizado.') }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo guardar el perfil.') }
  }

  async function saveContactPhone(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!session) return
    const data = new FormData(event.currentTarget)
    try {
      const updated = await request<User>('/api/v1/usuarios/perfil', { method: 'PUT', body: JSON.stringify({
        nombre: profile?.nombre ?? session.usuario.nombre, direccion: profile?.direccion ?? session.usuario.direccion,
        telefono: String(data.get('telefono') ?? '').trim() || null,
      }) })
      setProfile(updated); setMessage('Teléfono actualizado en tu cuenta.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo actualizar el teléfono.') }
  }

  async function uploadProfilePhoto(file?: File) {
    if (!session || !file) return
    if (!file.type.startsWith('image/')) { setError('Elige una fotografía de perfil.'); return }
    const body = new FormData(); body.append('archivo', file)
    try {
      const response = await fetch(`${API}/api/v1/usuarios/perfil/foto`, { method: 'PUT', headers: { Authorization: `Bearer ${session.token}` }, body })
      if (!response.ok) throw new Error((await response.text()) || 'El servidor no aceptó la foto.')
      setProfile(current => current ? { ...current, fotoPerfilDisponible: true } : current)
      setMessage('Fotografía de perfil guardada para tu cuenta.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo guardar la foto de perfil.') }
  }

  async function deleteProfilePhoto() {
    if (!session || !profile?.fotoPerfilDisponible || !window.confirm('¿Eliminar solo la fotografía de perfil? No se eliminarán tus mediciones.')) return
    try {
      await request('/api/v1/usuarios/perfil/foto', { method: 'DELETE' })
      setProfile(current => current ? { ...current, fotoPerfilDisponible: false } : current)
      setMessage('Fotografía de perfil eliminada.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo eliminar la foto de perfil.') }
  }

  async function saveCredentials(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const data = new FormData(form)
    const currentPassword = String(data.get('claveActual') ?? '')
    const newEmail = String(data.get('correoNuevo') ?? '').trim()
    const newPassword = String(data.get('claveNueva') ?? '')
    if (!newEmail && !newPassword) { setError('Ingresa un correo o una contraseña nueva.'); return }
    if (newPassword !== String(data.get('confirmarClave') ?? '')) { setError('Las contraseñas nuevas no coinciden.'); return }
    if (newPassword && new TextEncoder().encode(newPassword).length > 72) { setError('La contraseña supera el límite seguro de 72 bytes.'); return }
    setBusy(true); setError(''); setMessage('')
    try {
      const renewed = await request<Session>('/api/v1/usuarios/perfil/credenciales', {
        method: 'PUT', body: JSON.stringify({ claveActual: currentPassword, correoNuevo: newEmail || null, claveNueva: newPassword || null }),
      })
      if (!renewed.token || !renewed.usuario?.id || sessionExpiry(renewed.token) <= Date.now()) throw new Error('El servidor no entregó la sesión renovada.')
      sessionStorage.setItem('session', JSON.stringify(renewed)); currentSession.current = renewed; setSession(renewed); setProfile(renewed.usuario)
      if (rememberEmail && newEmail) { localStorage.setItem('cloro-remembered-email', newEmail); setRememberedEmail(newEmail) }
      form.reset(); setMessage('Correo o contraseña actualizados. La sesión anterior quedó cerrada.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudieron actualizar las credenciales.') }
    finally { setBusy(false) }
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

  async function saveCompany(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const body = { nombre: String(data.get('nombre')).trim(), logoUrl: String(data.get('logoUrl') || '').trim() || null,
      ubicacion: String(data.get('ubicacion') || '').trim() || null,
      latitud: data.get('latitud') ? Number(data.get('latitud')) : null,
      longitud: data.get('longitud') ? Number(data.get('longitud')) : null }
    try {
      if (editingCompany) await request(`/api/v1/empresas/${editingCompany.id}`, { method: 'PUT', body: JSON.stringify(body) })
      else await request('/api/v1/empresas', { method: 'POST', body: JSON.stringify(body) })
      setEditingCompany(null); setMessage(editingCompany ? 'Empresa actualizada.' : 'Empresa creada.'); await load()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo guardar la empresa.') }
  }

  async function saveFarm(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const body = { empresaId: Number(data.get('empresaId')), nombre: String(data.get('nombre')).trim(),
      logoUrl: String(data.get('logoUrl') || '').trim() || null, ubicacion: String(data.get('ubicacion') || '').trim() || null,
      latitud: data.get('latitud') ? Number(data.get('latitud')) : null,
      longitud: data.get('longitud') ? Number(data.get('longitud')) : null }
    try {
      if (editingFarm) await request(`/api/v1/granjas/${editingFarm.id}`, { method: 'PUT', body: JSON.stringify(body) })
      else await request('/api/v1/granjas', { method: 'POST', body: JSON.stringify(body) })
      setEditingFarm(null); setMessage(editingFarm ? 'Granja actualizada.' : 'Granja creada sin reiniciar el servidor.'); await load()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo guardar la granja.') }
  }

  async function saveWorker(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const data = new FormData(form)
    const body = { nombre: String(data.get('nombre')).trim(), correo: String(data.get('correo')).trim(),
      direccion: String(data.get('direccion')).trim(), clave: String(data.get('clave')),
      rol: String(data.get('rol')), granjasIds: data.getAll('granjasIds').map(Number) }
    try {
      await request('/api/v1/auth/registro', { method: 'POST', body: JSON.stringify(body) })
      form.reset(); setMessage('Cuenta de trabajador creada y limitada a las granjas seleccionadas.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo crear la cuenta de trabajador.') }
  }

  async function listCompanyUsers(companyId: string): Promise<ManagedUser[]> {
    return request<ManagedUser[]>(`/api/v1/usuarios?empresaId=${encodeURIComponent(companyId)}`)
  }

  async function saveUserFarms(userId: number, companyId: string, farmIds: number[]) {
    await request(`/api/v1/usuarios/${userId}/granjas`, { method: 'PUT', body: JSON.stringify({ empresaId: Number(companyId), granjasIds: farmIds }) })
    setMessage('Asignaciones de granjas actualizadas.')
    await load()
  }

  async function saveUserRole(userId: number, companyId: string, role: string) {
    await request(`/api/v1/usuarios/${userId}/rol`, { method: 'PUT', body: JSON.stringify({ empresaId: Number(companyId), rol: role }) })
    setMessage('Rol actualizado según los permisos de la empresa.')
    await load()
  }

  async function deletePoint(id: number) {
    if (!window.confirm('¿Eliminar este punto de medición?')) return
    try { await request(`/api/v1/puntos/${id}`, { method: 'DELETE' }); setMessage('Punto eliminado.'); await load() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudo eliminar el punto.') }
  }

  const health = !online ? "offline" : syncing ? "syncing" : backendAvailable === false ? "error"
    : backendAvailable === null ? "checking" : pending.length > 0 ? "pending" : "ready"
  const syncStatus = <SyncStatus health={health} pending={pending.length} localPhotos={photos.length}
    lastSyncAt={lastSyncAt} allowSync={Boolean(session)} onSync={() => void syncPending(true)} />

  if (!session) return <main className="auth-screen">
    {updateAvailable && <aside className="feedback update-notice" role="status">Hay una actualización lista. <button type="button" className="text-button" disabled={busy} onClick={applyAvailableUpdate}>Actualizar ahora</button></aside>}
    <section className="auth-art"><img src="/images/aqua-farm-monitoring.jpg" alt="Medici&#243;n de calidad de agua en una granja" /><div className="auth-art-shade"><div className="brand-lockup"><img src="/logo-mark.svg" alt="" /><span className="brand-name">Medici&#243;n de cloro<br />en l&#237;nea</span></div><p className="eyebrow">CONTROL DE CALIDAD DEL AGUA</p><h1>Medici&#243;n de cloro<br />en l&#237;nea</h1><p>Informaci&#243;n confiable para cuidar cada punto de agua.</p></div></section>
    <form className="card auth-card" onSubmit={submitAuth}>
      {syncStatus}
      <div className="auth-heading"><p className="eyebrow">BIENVENIDO</p><h2>{authMode === 'login' ? 'Inicia sesión' : authMode === 'register' ? 'Crea tu cuenta' : 'Recupera tu acceso'}</h2><p className="muted">Accede a tus granjas y mediciones.</p></div>
      <nav className="tabs" aria-label="Acceso a cuenta"><button type="button" className={authMode === 'login' ? 'selected' : 'quiet'} onClick={() => { setAuthMode('login'); setError('') }}>Ingresar</button></nav>
      {authMode === 'login' && <div className="login-role-choice"><p>Acceso para</p><div role="group" aria-label="Tipo de usuario"><button type="button" className={loginRoleHint === 'ADMINISTRADOR' ? 'role-selected' : ''} onClick={() => setLoginRoleHint('ADMINISTRADOR')}><UserRound size={15}/>Administrador</button><button type="button" className={loginRoleHint === 'SUPERVISOR' ? 'role-selected' : ''} onClick={() => setLoginRoleHint('SUPERVISOR')}><History size={15}/>Supervisor</button><button type="button" className={loginRoleHint === 'OPERARIO' ? 'role-selected' : ''} onClick={() => setLoginRoleHint('OPERARIO')}><MapPinned size={15}/>Operario</button></div><small>El rol y los permisos se validan en el servidor.</small></div>}
      {authMode === 'register' && <><label>Nombre<input name="nombre" maxLength={120} required /></label><label>Dirección<input name="direccion" maxLength={180} required /></label></>}
      <label>Correo<input name="correo" type="email" autoComplete="username" defaultValue={authMode === 'login' ? rememberedEmail : undefined} maxLength={180} required /></label>
      {authMode === 'register' && <><label>Contraseña<PasswordField name="clave" autoComplete="new-password" value={registrationPassword} onChange={setRegistrationPassword} minLength={8} maxLength={72} required /></label><PasswordStrength value={registrationPassword}/><label>Confirmar contraseña<PasswordField name="claveConfirmacion" autoComplete="new-password" minLength={8} maxLength={72} required /></label><label>Rol<select name="rol"><option value="OPERARIO">Operario</option><option value="AUDITOR">Auditor</option></select></label><label>Granja<select name="granjasIds" required>{farms.map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}</select></label></>}
      {authMode === 'login' && <><label>Contraseña<PasswordField name="clave" autoComplete="current-password" required /></label><label className="remember-email"><input type="checkbox" checked={rememberEmail} onChange={event => setRememberEmail(event.target.checked)}/> Recordar mi correo en este dispositivo</label><button type="button" className="text-button recover-link" onClick={() => setAuthMode('recover')}>Recuperar contraseña</button></>}
      {authMode === 'recover' && <><label>Código de recuperación<input name="codigo" pattern="[A-Za-z0-9_-]{32}" required /></label><label>Nueva contraseña<PasswordField name="claveNueva" autoComplete="new-password" minLength={8} maxLength={72} required /></label><p className="muted">Solicita un código de un solo uso al administrador autorizado.</p></>}
      {error && <p className="feedback error" role="alert">{error}</p>}{message && <p className="feedback success" role="status">{message}</p>}<button className="primary-button" disabled={busy}>{busy ? <><span className="spinner" /> Procesando…</> : authMode === 'login' ? 'Continuar' : authMode === 'register' ? 'Crear cuenta' : 'Actualizar contraseña'}</button>
    </form>
  </main>

  return <main className="shell" data-section={section} data-theme={theme}>
    {updateAvailable && <aside className="feedback update-notice" role="status">Hay una actualización lista. <button type="button" className="text-button" disabled={busy} onClick={applyAvailableUpdate}>Actualizar ahora</button></aside>}
    <header className="app-header"><div className="app-title"><img src="/logo-mark.svg" alt="" /><div><p className="eyebrow">MEDICIÓN DE CLORO EN LÍNEA</p><h1>Hola, {(profile?.nombre ?? session.usuario.nombre).split(' ')[0]}</h1><small className="header-context">{session.usuario.rol}{selectedCompanyName ? ' '+String.fromCharCode(183)+' '+selectedCompanyName : ''}{selectedFarmName ? ' '+String.fromCharCode(183)+' '+selectedFarmName : ''}</small></div></div><div className="header-actions"><button className="icon-button notification-button" aria-label={`${alertsForSelection.filter(alert => !alert.atendida).length} alertas activas`} onClick={() => { setSection('alertas'); void load() }}><BellIcon/>{alertsForSelection.some(alert => !alert.atendida) && <b className="notification-count">{alertsForSelection.filter(alert => !alert.atendida).length}</b>}</button><button className="icon-button" aria-label={theme === 'dark' ? 'Cambiar a modo claro' : 'Cambiar a modo oscuro'} onClick={() => setTheme(current => current === 'dark' ? 'light' : 'dark')}>{theme === 'dark' ? <Sun size={18}/> : <Moon size={18}/>}</button><button className="quiet-button" onClick={closeSession}>Salir</button></div></header>
    {syncStatus}
    <div className="page-content">
    <CompanySwitcher companies={companies} farms={farmsForCompany} companyId={companyFilter} farmId={farmFilter} allowAll={session.usuario.rol !== 'OPERARIO'}
      onCompany={id => { setCompanyFilter(id); setFarmFilter('all'); setPointFilter('all') }} onFarm={id => { setFarmFilter(id); setPointFilter('all') }} />
    <RoleWorkspace role={session.usuario.rol} company={companies.find(item => String(item.id) === companyFilter)?.nombre ?? ''}
      farms={farmsForCompany.length} alerts={alertsForSelection.filter(alert => !alert.atendida).length} pending={pending.length}
      onNavigate={setSection} onSync={() => void syncPending(true)} />
    {ADMIN_ROLES.includes(session.usuario.rol) && <CompanyAdminPanel companies={companies} farms={farms} activeCompanyId={companyFilter} actorRole={session.usuario.rol}
      onSaveCompany={saveCompany} onEditCompany={setEditingCompany} editingCompany={editingCompany}
      onSaveFarm={saveFarm} onEditFarm={setEditingFarm} editingFarm={editingFarm} onSaveWorker={saveWorker}
      onLoadUsers={listCompanyUsers} onSaveUserFarms={saveUserFarms} onSaveUserRole={saveUserRole} />}
    {error && <p className="feedback error notice" role="alert">{error}</p>}{message && <p className="feedback success notice" role="status">{message}</p>}
    <section id="inicio" className="dashboard-hero"><img src="/images/aqua-farm-monitoring.jpg" alt="Técnico midiendo la calidad del agua en una granja" /><div className="dashboard-hero-overlay"><p className="eyebrow">PANEL DE OPERACIONES</p><h2>Calidad de agua, en tiempo real</h2><p>Revisa el estado de los puntos y las últimas mediciones registradas.</p></div></section>
    <MapPanel id="mapa" farms={farmsForCompany.filter(farm => farmFilter === 'all' || farm.id === Number(farmFilter))} />
    <div id="dashboard-filters"><DateRangeFilters farms={farmsForCompany} points={visiblePoints} farmFilter={farmFilter} pointFilter={pointFilter} fromDate={fromDate} toDate={toDate} onFarm={value => { setFarmFilter(value); setPointFilter('all') }} onPoint={setPointFilter} onDates={(from, to) => { setFromDate(from); setToDate(to); setError('') }} onClear={() => { setFromDate(''); setToDate(''); setFarmFilter('all'); setPointFilter('all') }} onError={setError} /></div>
    <section id="dashboard-metrics" className="summary metric-grid"><MetricCard label="Puntos" value={visiblePoints.length.toString()} detail="En tus granjas autorizadas" icon="◉" tone="blue"/><MetricCard label="Mediciones" value={statistics.total.toLocaleString('es-CL')} detail={`${statistics.today} hoy · ${statistics.week} últimos 7 días · ${statistics.month} últimos 30`} icon="▤" tone="teal"/><MetricCard label="Promedio de cloro" value={statistics.average === null ? '—' : `${statistics.average.toFixed(2)} mg/L`} detail="De los datos filtrados" icon="≈" tone="green"/><MetricCard label="Puntos sin lectura hoy" value={pointsWithoutReadingToday.toString()} detail="No equivale a tareas atrasadas: no existe agenda configurada" icon="◷" tone={pointsWithoutReadingToday ? 'red' : 'green'}/><MetricCard label="Alertas abiertas" value={alertsForSelection.filter(alert => !alert.atendida).length.toString()} detail={`${alertsForSelection.filter(alert => alert.atendida).length} resueltas`} icon="!" tone={alertsForSelection.some(alert => !alert.atendida) ? 'red' : 'green'}/></section>
    {pending.some(item => item.requiresReview) && <section className="card"><h2>Envíos por revisar</h2>{pending.filter(item => item.requiresReview).map(item => <p key={item.localId}>{new Date(item.createdAt).toLocaleString('es-CL')} · {item.lastError}</p>)}</section>}
    <div id="dashboard-analytics" className="analytics-grid"><section className="card trend-panel"><div className="section-head"><div><p className="eyebrow">ANÁLISIS HISTÓRICO</p><h2>Tendencia de cloro</h2></div><span className="panel-note">{filteredMeasurements.length} lecturas</span></div><TrendChart measurements={filteredMeasurements}/><h3 className="chart-subtitle">Lecturas por estado</h3><StatusBars counts={statistics.distribution}/></section><section className="card stats-panel"><div className="section-head"><div><p className="eyebrow">ESTADÍSTICAS</p><h2>Rango y variación</h2></div></div><div className="stat-line"><span>Mínimo</span><strong>{statistics.minimum === null ? '—' : `${statistics.minimum.toFixed(2)} mg/L`}</strong></div><div className="stat-line"><span>Máximo</span><strong>{statistics.maximum === null ? '—' : `${statistics.maximum.toFixed(2)} mg/L`}</strong></div><div className="stat-line"><span>Desviación estándar</span><strong>{statistics.total < 2 ? '—' : `${statistics.deviation.toFixed(3)} mg/L`}</strong></div><div className="stat-line"><span>Dentro del rango normal</span><strong>{statistics.compliance === null ? '—' : `${statistics.compliance}%`}</strong></div><div className="range-bar"><span style={{width:`${statistics.compliance ?? 0}%`}}/></div><p className="muted small-copy">Calculado sobre datos reales y los rangos configurados por punto.</p></section></div>
    <section id="point-grid" className="point-grid" aria-label="Estado de los puntos de medición">{visiblePoints.map(point => { const latest = measurements.filter(item => item.puntoId === point.id).sort((a,b) => b.fechaHora.localeCompare(a.fechaHora))[0]; const value = latest ? Number(latest.nivelCloroMgL) : Number(point.nivelActual); const status = Number.isFinite(value) ? stateFor(value, point) : 'sin-datos'; return <article className="card point-card" key={point.id}><div className="point-card-top"><span className={`status-pill ${status}`}>{status === 'sin-datos' ? 'Sin datos' : statusLabel(status)}</span><small>{point.codigo}</small></div><h3>{point.nombre}</h3><p className="muted">{point.ubicacion || point.galpon || 'Punto de medición'}</p><strong className="point-reading">{Number.isFinite(value) ? `${value.toFixed(3)} mg/L` : '—'}</strong><small className="muted">Rango normal: {point.normalBajo ?? 3}–{point.normalAlto ?? 5} mg/L</small><button className="text-button" onClick={() => { setPointFilter(String(point.id)); setSection('historial') }}>Ver historial →</button></article>})}{visiblePoints.length === 0 && <EmptyState text="No hay puntos disponibles para estos filtros."/>}</section>
    {ADMIN_ROLES.includes(session.usuario.rol) && <section id="points-admin" className="card manager-panel"><details><summary>Administrar puntos de medición</summary><form key={editingPoint?.id ?? 'new-point'} onSubmit={savePoint} className="form-grid"><label>Granja<select name="granjaId" defaultValue={editingPoint?.granjaId ?? farms[0]?.id} required>{farmsForCompany.filter(farm => farmFilter === 'all' || farm.id === Number(farmFilter)).map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}</select></label><label>Nombre<input name="nombre" maxLength={100} defaultValue={editingPoint?.nombre} required /></label><label>Código<input name="codigo" maxLength={30} defaultValue={editingPoint?.codigo} required /></label><label>Ubicación<input name="ubicacion" maxLength={150} defaultValue={editingPoint?.ubicacion} /></label><label>Densidad<input name="densidad" maxLength={50} defaultValue={editingPoint?.densidad ?? 'Media'} required /></label><label>Galpón<input name="galpon" maxLength={100} defaultValue={editingPoint?.galpon} required /></label><label>Tipo<input name="tipo" maxLength={50} defaultValue={editingPoint?.tipo} required /></label><div className="thresholds"><label>Crítico bajo<input name="criticoBajo" type="number" min="0" max="20" step="0.001" defaultValue={editingPoint?.criticoBajo ?? 2} required /></label><label>Normal bajo<input name="normalBajo" type="number" min="0" max="20" step="0.001" defaultValue={editingPoint?.normalBajo ?? 3} required /></label><label>Normal alto<input name="normalAlto" type="number" min="0" max="20" step="0.001" defaultValue={editingPoint?.normalAlto ?? 5} required /></label><label>Crítico alto<input name="criticoAlto" type="number" min="0" max="20" step="0.001" defaultValue={editingPoint?.criticoAlto ?? 6} required /></label></div><div className="form-actions"><button className="primary-button">{editingPoint ? 'Actualizar punto' : 'Crear punto'}</button>{editingPoint && <button type="button" className="secondary-button" onClick={() => setEditingPoint(null)}>Cancelar</button>}</div></form><div className="managed-list">{visiblePoints.map(point => <article className="managed-row" key={point.id}><span><strong>{point.codigo} · {point.nombre}</strong><small>{point.galpon} · {point.tipo}</small></span><button className="text-button" onClick={() => setEditingPoint(point)}>Editar</button><button className="danger-button" onClick={() => void deletePoint(point.id)}>Eliminar</button></article>)}</div></details></section>}
    <section id="mediciones" className="card form-panel"><div className="section-head"><div><p className="eyebrow">REGISTRO EN TERRENO</p><h2>{session.usuario.rol === 'AUDITOR' ? 'Consulta de mediciones' : editing ? 'Editar medición' : 'Nueva medición'}</h2><p className="muted small-copy">Responsable asignado por la sesión autenticada.</p></div></div>{session.usuario.rol === 'AUDITOR' ? <p className="muted">El rol Auditor tiene acceso de solo lectura.</p> : <form key={editing?.id ?? 'new'} ref={measurementFormRef} onChange={() => setMeasurementFormDirty(true)} onSubmit={saveMeasurement} className="form-grid"><label>Granja y punto<select name="puntoId" required defaultValue={editing?.puntoId ?? (pointFilter !== 'all' ? pointFilter : visiblePoints[0]?.id)} onChange={event => setMeasurementPointId(event.target.value)}>{visiblePoints.map(point => <option key={point.id} value={point.id}>{farms.find(farm => farm.id === point.granjaId)?.nombre ?? `Granja ${point.granjaId}`} · {point.codigo} · {point.nombre}</option>)}</select></label><label>Tipo de cloro<select name="tipoCloro" defaultValue={editing?.tipoCloro ?? "CLORO_LIBRE"}><option value="CLORO_LIBRE">Cloro libre</option><option value="CLORO_TOTAL">Cloro total</option></select></label><label>Cloro (mg/L)<input name="nivel" type="text" inputMode="decimal" pattern="[0-9]+([.,][0-9]{1,3})?" minLength={1} maxLength={7} value={measurementLevel} onChange={event => setMeasurementLevel(event.target.value)} placeholder="Ej.: 3,25" required /></label><MeasurementRangeIndicator point={measurementPoint} value={parsedMeasurementLevel} status={liveMeasurementStatus}/><details className="full-field optional-measurement-fields"><summary>Datos complementarios</summary><div className="optional-measurement-grid"><label>Temperatura del agua (°C)<input name="temperaturaAguaC" defaultValue={editing?.temperaturaAguaC ?? ''} type="number" inputMode="decimal" min="-10" max="100" step="0.01" /></label><label>Temperatura ambiental (°C)<input name="temperaturaAmbienteC" defaultValue={editing?.temperaturaAmbienteC ?? ''} type="number" inputMode="decimal" min="-70" max="80" step="0.01" /></label><label>Humedad ambiental (%)<input name="humedadPorcentaje" defaultValue={editing?.humedadPorcentaje ?? ''} type="number" inputMode="decimal" min="0" max="100" step="0.01" /></label><label>Instrumento utilizado<input name="instrumento" defaultValue={editing?.instrumento ?? ''} maxLength={120} autoComplete="off" /></label><label>Método de medición<input name="metodo" defaultValue={editing?.metodo ?? ''} maxLength={120} /></label><label className="full-field">Observaciones<textarea name="observaciones" defaultValue={editing?.observaciones ?? ''} maxLength={1000} rows={3} /></label><div className="gps-capture full-field"><button type="button" className="secondary-button" onClick={captureMeasurementGps}>⌖ Obtener ubicación GPS</button>{measurementGps && <strong>Lat. {measurementGps.latitud.toFixed(6)} · Lon. {measurementGps.longitud.toFixed(6)} · ±{Math.round(measurementGps.precisionGpsMetros)} m</strong>}<p className="muted small-copy" role="status">{gpsMessage || 'La ubicación solo se solicita al pulsar el botón. Puedes guardar sin GPS.'}</p></div></div></details><p className="field-hint">Validación de ingreso: 0 a 20 mg/L. Temperatura y humedad se ingresan manualmente; el clima externo no se mezcla con estas lecturas.</p><div className="form-actions"><button className="primary-button" disabled={busy || visiblePoints.length === 0}>{busy ? <><span className="spinner"/> Guardando…</> : editing ? 'Guardar cambios' : 'Guardar y enviar medición'}</button>{editing && <button type="button" className="secondary-button" onClick={clearMeasurement}>Cancelar edición</button>}</div></form>}</section>
    <section id="historial" className="card history-panel"><div className="section-head"><div><p className="eyebrow">DATOS REGISTRADOS</p><h2>Historial de mediciones</h2></div><div className="form-actions"><button className="text-button" onClick={() => void load()}>Actualizar</button><button className="secondary-button" disabled={!filteredMeasurements.length} onClick={() => exportMeasurementsCsv(filteredMeasurements, points)}>Exportar CSV</button></div></div><DateRangeFilters farms={farmsForCompany} points={visiblePoints} farmFilter={farmFilter} pointFilter={pointFilter} fromDate={fromDate} toDate={toDate} onFarm={value => { setFarmFilter(value); setPointFilter('all') }} onPoint={setPointFilter} onDates={(from, to) => { setFromDate(from); setToDate(to); setError('') }} onClear={() => { setFromDate(''); setToDate(''); setFarmFilter('all'); setPointFilter('all') }} onError={setError}/>{selectedFarmName && farmFilter !== "all" && <SharePanel key={farmFilter} items={shareItems}
      photos={photos.filter(photo => photo.farmId === Number(farmFilter)).map(photo => photo.file)} apiBase={API} token={session.token} />}
      <TrendChart measurements={filteredMeasurements}/>{filteredMeasurements.slice(0, 100).map(item => { const point = points.find(candidate => candidate.id === item.puntoId); const status = stateFor(Number(item.nivelCloroMgL), point); return <article className="row history-row" key={item.id}><span className={`status-dot ${status}`} /><div><strong>{point?.codigo ?? `Punto ${item.puntoId}`} · {point?.nombre ?? 'Punto'}</strong><small>{item.fechaHora ? new Date(item.fechaHora).toLocaleString('es-CL') : 'Sin fecha'}</small></div><b>{Number(item.nivelCloroMgL).toFixed(3)} mg/L</b><span className={`status-pill ${status}`}>{statusLabel(status)}</span>{statistics.anomalyIds.has(item.id) && <span className="anomaly-tag">Posible anomalía</span>}{['OPERARIO','SUPERVISOR','JEFATURA','ADMINISTRADOR','ADMINISTRADOR_PLATAFORMA'].includes(session.usuario.rol) && <button className="text-button" onClick={() => { clearMeasurement(); setEditing(item); if (item.latitud != null && item.longitud != null) setGpsMessage('Se conservará la ubicación registrada, salvo que obtengas una nueva.'); setMeasurementPointId(String(item.puntoId)); setMeasurementLevel(String(item.nivelCloroMgL)); setSection('mediciones') }}>Editar</button>}{ADMIN_ROLES.includes(session.usuario.rol) && <button className="danger-button" onClick={() => void deleteMeasurement(item.id)}>Eliminar</button>}<RevisionHistory load={() => request(`/api/v1/mediciones/${item.id}/revisiones`)} /></article>})}{filteredMeasurements.length === 0 && <EmptyState text="No hay mediciones para mostrar con estos filtros."/>}{statistics.total > 0 && statistics.total < 8 && <p className="muted small-copy">La detección estadística de posibles anomalías se habilita desde 8 mediciones.</p>}</section>
    <section id="alertas" className="card alert-panel"><div className="section-head"><div><p className="eyebrow">SEGUIMIENTO</p><h2>Centro de alertas</h2><p className="muted small-copy">Leer una alerta no la cierra; solo supervisión puede resolverla tras acción correctiva y lectura normal.</p></div><div className="alert-tools"><label>Mostrar<select aria-label="Filtrar alertas" value={alertFilter} onChange={event => setAlertFilter(event.target.value as 'active' | 'resolved' | 'all')}><option value="active">Activas ({alertsForSelection.filter(alert => !alert.atendida).length})</option><option value="resolved">Resueltas ({alertsForSelection.filter(alert => alert.atendida).length})</option><option value="all">Todas ({alertsForSelection.length})</option></select></label><button className="secondary-button" onClick={() => void enableNotifications()}>Activar avisos locales</button></div></div>{alertsForSelection.length === 0 && <EmptyState text="Sin alertas para esta granja."/>}{alertsForSelection.length > 0 && visibleAlerts.length === 0 && <EmptyState text="No hay alertas en esta categoría."/>}{visibleAlerts.map(alert => <article className={`alert-row ${alert.atendida ? 'resolved' : 'active'}`} key={alert.id}><span className="alert-mark">{alert.atendida ? '✓' : '!'}</span><div className="alert-body"><strong>{alert.puntoNombre} · {alert.atendida ? 'Cerrada / resuelta' : `Activa · ${alert.estado}`}</strong><small>{Number(alert.nivelCloro).toFixed(3)} mg/L · {new Date(alert.fechaHora).toLocaleString('es-CL')}</small>{alert.cerradaPor && <small>Resuelta por {alert.cerradaPor}</small>}<div className="form-actions">{!alert.tieneAccion && ['SUPERVISOR','JEFATURA','ADMINISTRADOR','ADMINISTRADOR_PLATAFORMA'].includes(session.usuario.rol) && <button className="text-button" onClick={() => void addCorrectiveAction(alert.id)}>Registrar acción correctiva</button>}{!alert.atendida && ['SUPERVISOR','JEFATURA','ADMINISTRADOR','ADMINISTRADOR_PLATAFORMA'].includes(session.usuario.rol) && <button className="primary-button" onClick={() => void closeAlert(alert.id)}>Cerrar alerta (requiere lectura normal)</button>}</div></div></article>)}</section>
    <section id="perfil" className="card profile-panel"><div className="section-head"><div><p className="eyebrow">CUENTA</p><h2>Mi perfil</h2></div><span className="role-badge">{session.usuario.rol}</span></div><form key={profile ? `${profile.nombre}-${profile.direccion}` : 'profile-loading'} onSubmit={saveProfile} className="form-grid"><label>Nombre<input name="nombre" defaultValue={profile?.nombre ?? session.usuario.nombre} maxLength={120} required /></label><label>Correo<input value={profile?.correo ?? session.usuario.correo} readOnly /></label><label>Dirección<input name="direccion" defaultValue={profile?.direccion ?? ''} maxLength={180} required /></label><button className="primary-button">Guardar perfil</button></form><hr/><div className="offline-transfer"><strong>Conservar pendientes al pasar desde una dirección IP anterior</strong><p className="muted small-copy">La dirección estable mantiene los datos locales entre redes. Si tienes pendientes en la dirección IP antigua, descarga allí una copia y luego impórtala aquí. El archivo incluye fotos locales; la copia de origen no se borra.</p><div className="form-actions"><button className="secondary-button" type="button" onClick={() => void downloadOfflineBackup()}>Descargar copia local</button><label className="file-picker">Importar copia<input type="file" accept="application/json,.json" onChange={event => { void restoreOfflineBackup(event.target.files?.[0]); event.target.value = '' }} /></label></div></div><hr/><button className="theme-setting" onClick={() => setTheme(current => current === 'dark' ? 'light' : 'dark')}><span><strong>Apariencia</strong><small>Preferencia guardada en este dispositivo</small></span><span className="theme-switch">{theme === 'dark' ? 'Modo oscuro ☾' : 'Modo claro ☼'}</span></button></section>
    <section id="perfil-contacto" className="card profile-panel"><h2>Datos personales</h2><form className="form-grid" onSubmit={saveContactPhone}><label>Teléfono de contacto<input name="telefono" type="tel" maxLength={30} defaultValue={profile?.telefono ?? ''} placeholder="+56 9…" /></label><button className="secondary-button">Guardar teléfono</button></form><div className="form-actions"><label className="file-picker">Actualizar foto de perfil<input type="file" accept="image/png,image/jpeg,image/webp" onChange={event => { void uploadProfilePhoto(event.target.files?.[0]); event.target.value = '' }} /></label>{profile?.fotoPerfilDisponible && <button type="button" className="danger-button" onClick={() => void deleteProfilePhoto()}>Eliminar foto de perfil</button>}</div>{profilePhotoUrl && <img className="profile-photo-preview" src={profilePhotoUrl} alt="Tu foto de perfil"/>}<p className="muted small-copy">La foto de perfil se guarda en tu cuenta, no junto a las mediciones.</p></section>
    <section id="conexion" className="card profile-panel"><ShareAccessPanel/></section>
    <section id="credenciales" className="card profile-panel"><details><summary>Cambiar correo o contraseña</summary><form className="form-grid" onSubmit={saveCredentials}><label>Contraseña actual<PasswordField name="claveActual" autoComplete="current-password" maxLength={72} required /></label><label>Correo nuevo<input name="correoNuevo" type="email" autoComplete="email" maxLength={180} placeholder="Dejar vacío para conservarlo" /></label><label>Nueva contraseña<PasswordField name="claveNueva" autoComplete="new-password" minLength={8} maxLength={72} /></label><label>Repite la nueva contraseña<PasswordField name="confirmarClave" autoComplete="new-password" minLength={8} maxLength={72} /></label><p className="muted small-copy">Se requiere la contraseña actual. Al guardar, se cierran las sesiones anteriores y se conserva tu rol y acceso.</p><button className="primary-button" disabled={busy}>Actualizar credenciales</button></form></details></section>
    <section id="foto" className="card photo-panel">
      <h2>Cámara y galería</h2>
      <label className="file-picker">Tomar foto o elegir desde Fotos<input type="file" accept="image/*" capture="environment" onChange={event => { const file = event.target.files?.[0]; if (file) void capturePhoto(file); event.target.value = "" }} /></label>
      {photos.length > 0 && <><label>Fotografías guardadas <select value={selectedPhotoId} onChange={event => { const photo = photos.find(item => item.id === event.target.value); setSelectedPhotoId(event.target.value); if (photo) setPhotoUrl(URL.createObjectURL(photo.file)) }}>
        <option value="">Selecciona una fotografía</option>{[...photos].sort((a,b) => b.savedAt.localeCompare(a.savedAt)).map(photo => <option key={photo.id} value={photo.id}>{new Date(photo.savedAt).toLocaleString("es-CL")} · {photo.file.name}</option>)}
      </select></label>
      {selectedPhotoId && <div className="form-actions"><label className="file-picker">Reemplazar fotografía<input type="file" accept="image/*" capture="environment" onChange={event => { void replaceSelectedPhoto(event.target.files?.[0]); event.target.value = '' }} /></label><button className="danger-button" type="button" onClick={() => void deleteSelectedPhoto()}>Eliminar fotografía seleccionada</button></div>}</>}
      {photoUrl && <img className="photo" src={photoUrl} alt="Fotografía guardada en el dispositivo" />}
      <p className="muted small-copy">Las fotografías se conservan en este dispositivo.</p>
    </section>
    <section id="clima" className="card weather-panel"><div className="section-head"><div><p className="eyebrow">CONDICIONES EXTERNAS</p><h2>Clima de la granja</h2></div><span className="weather-icon">☀</span></div><Weather /></section>
    <p className="muted foot">Rol {session.usuario.rol}. Las lecturas pendientes permanecen en IndexedDB. El historial guardado en caché es de solo lectura sin conexión.</p>
    </div>
    <nav className="bottom-nav" aria-label="Navegación principal">{[{id:'inicio',label:'Inicio',icon:<Home size={19}/>},{id:'mediciones',label:'Mediciones',icon:<ClipboardPlus size={19}/>},{id:'mapa',label:'Mapa',icon:<MapPinned size={19}/>},{id:'historial',label:'Historial',icon:<History size={19}/>},{id:'alertas',label:'Alertas',icon:<Bell size={19}/>},{id:'perfil',label:'Perfil',icon:<UserRound size={19}/> }].map(item => <button key={item.id} className={section === item.id ? 'nav-active' : ''} onClick={() => setSection(item.id as Section)} aria-current={section === item.id ? 'page' : undefined}><span aria-hidden="true">{item.icon}</span><small>{item.label}</small></button>)}</nav>
  </main>
}

function MapPanel({ id, farms }: { id: string; farms: Farm[] }) {
  const [location, setLocation] = useState<[number, number] | null>(null)
  const mappedFarms = farms.filter(farm => Number.isFinite(farm.latitud) && Number.isFinite(farm.longitud))
  const center: [number, number] | null = location ?? (mappedFarms[0] ? [mappedFarms[0].latitud!, mappedFarms[0].longitud!] : null)
  function locate() {
    if (!navigator.geolocation) return
    navigator.geolocation.getCurrentPosition(position => {
      setLocation([position.coords.latitude, position.coords.longitude])
    }, () => undefined, { enableHighAccuracy: true, timeout: 10000, maximumAge: 60000 })
  }
  return <section id={id} className="card map-panel" aria-label="Mapa GPS de granjas autorizadas">
    <div className="section-head"><div><p className="eyebrow">UBICACIONES AUTORIZADAS</p><h2>Mapa GPS</h2><p className="muted small-copy">Solo se solicitan coordenadas del dispositivo cuando presionas el botón.</p></div>
      <button type="button" className="secondary-button map-locate" onClick={locate}><LocateFixed size={17}/> Mi ubicación</button></div>
    {center ? <div className="map-frame"><MapContainer center={center} zoom={12} scrollWheelZoom={false} key={`${center[0]}-${center[1]}`}>
      <TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
      {mappedFarms.map(farm => <CircleMarker key={farm.id} center={[farm.latitud!, farm.longitud!]} radius={8} pathOptions={{ color: '#00c9b7', fillColor: '#087f8c', fillOpacity: 0.9 }}><Popup>{farm.nombre}</Popup></CircleMarker>)}
      {location && <CircleMarker center={location} radius={7} pathOptions={{ color: '#fff', fillColor: '#2585ff', fillOpacity: 1 }}><Popup>Ubicación actual del dispositivo</Popup></CircleMarker>}
      {location && <MapFocus center={location}/>}
    </MapContainer></div> : <div className="map-empty"><MapPinned size={22}/><p>Las granjas seleccionadas no tienen coordenadas registradas.</p><small>El mapa no inventa ni aproxima ubicaciones.</small></div>}
    <p className="map-attribution">Mapa base de OpenStreetMap · puede requerir conexión a Internet.</p>
  </section>
}

function MapFocus({ center }: { center: [number, number] }) {
  const map = useMap()
  useEffect(() => { map.setView(center, Math.max(map.getZoom(), 14), { animate: true }) }, [center, map])
  return null
}

function CompanySwitcher({ companies, farms, companyId, farmId, onCompany, onFarm, allowAll }: {
  companies: Company[]; farms: Farm[]; companyId: string; farmId: string
  onCompany: (id: string) => void; onFarm: (id: string) => void; allowAll: boolean
}) {
  return <section className="card tenant-switcher" aria-label="Contexto de empresa y granja">
    <label>Empresa activa<select aria-label="Seleccionar empresa" value={companyId} onChange={event => onCompany(event.target.value)}>
      {companies.map(company => <option key={company.id} value={String(company.id)}>{company.nombre}</option>)}
    </select></label>
    <label>Granja activa<select aria-label="Seleccionar granja" value={farmId} onChange={event => onFarm(event.target.value)}>
      {allowAll && <option value="all">Todas las granjas autorizadas de esta empresa</option>}
      {farms.map(farm => <option key={farm.id} value={String(farm.id)}>{farm.nombre}</option>)}
    </select></label>
  </section>
}

function RoleWorkspace({ role, company, farms, alerts, pending, onNavigate, onSync }: {
  role: string; company: string; farms: number; alerts: number; pending: number
  onNavigate: (section: Section) => void; onSync: () => void
}) {
  const admin = ADMIN_ROLES.includes(role)
  const title = admin ? 'Panel de administración' : role === 'SUPERVISOR' ? 'Panel de supervisión' : role === 'AUDITOR' ? 'Panel de auditoría' : 'Panel de terreno'
  const description = admin ? 'Configura empresas, granjas, trabajadores y puntos autorizados.' :
    role === 'SUPERVISOR' ? 'Revisa lecturas, alertas activas e historial de las granjas asignadas.' :
      role === 'AUDITOR' ? 'Consulta mediciones e historial de forma de solo lectura.' :
        'Selecciona tu granja autorizada y registra mediciones de terreno.'
  return <section className="card role-workspace" aria-label={title}>
    <div><p className="eyebrow">{role === 'JEFATURA' ? 'ADMINISTRADOR · ROL LEGADO' : role === 'ADMINISTRADOR_PLATAFORMA' ? 'ADMINISTRADOR PRINCIPAL' : role}</p><h2>{title}</h2><p className="muted">{description}</p>
      <small>{company || 'Empresa asignada'} · {farms} granjas autorizadas</small></div>
    <div className="role-workspace-actions">
      {admin && <button className="secondary-button" onClick={() => document.querySelector('#company-admin')?.scrollIntoView({ behavior: 'smooth' })}>Administrar empresas</button>}
      {role === 'SUPERVISOR' && <button className="secondary-button" onClick={() => onNavigate('alertas')}>Revisar alertas ({alerts})</button>}
      {role === 'OPERARIO' && <button className="primary-button operator-primary-action" onClick={() => onNavigate('mediciones')}><span aria-hidden="true">+</span> Nueva medici&#243;n</button>}
      {role === 'OPERARIO' && <button className="secondary-button operator-shortcut" onClick={() => onNavigate('mapa')}><span aria-hidden="true">[ ]</span> Mapa</button>}
      {role === 'OPERARIO' && <button className="secondary-button operator-shortcut" onClick={() => onNavigate('historial')}><span aria-hidden="true">#</span> Mis registros</button>}
      {role === 'OPERARIO' && <button className="secondary-button operator-shortcut" onClick={() => onNavigate('historial')}><span aria-hidden="true">&gt;</span> Enviar informaci&#243;n</button>}
      {role !== 'AUDITOR' && pending > 0 && <button className="secondary-button" onClick={onSync}>Sincronizar ({pending})</button>}
      {role !== 'OPERARIO' && <button className="text-button" onClick={() => onNavigate('historial')}>Ver historial</button>}
    </div>
  </section>
}

function CompanyAdminPanel({ companies, farms, activeCompanyId, actorRole, editingCompany, editingFarm, onSaveCompany, onEditCompany, onSaveFarm, onEditFarm, onSaveWorker, onLoadUsers, onSaveUserFarms, onSaveUserRole }: {
  companies: Company[]; farms: Farm[]; activeCompanyId: string; actorRole: string; editingCompany: Company | null; editingFarm: Farm | null
  onSaveCompany: (event: React.FormEvent<HTMLFormElement>) => void; onEditCompany: (company: Company | null) => void
  onSaveFarm: (event: React.FormEvent<HTMLFormElement>) => void; onEditFarm: (farm: Farm | null) => void
  onSaveWorker: (event: React.FormEvent<HTMLFormElement>) => void
  onLoadUsers: (companyId: string) => Promise<ManagedUser[]>
  onSaveUserFarms: (userId: number, companyId: string, farmIds: number[]) => Promise<void>
  onSaveUserRole: (userId: number, companyId: string, role: string) => Promise<void>
}) {
  const [workerCompanyId, setWorkerCompanyId] = useState('')
  const [farmSearch, setFarmSearch] = useState('')
  const activeCompany = activeCompanyId !== 'all' ? activeCompanyId : String(companies[0]?.id ?? '')
  const selectedCompanyId = workerCompanyId || activeCompany
  const selectedCompany = companies.find(company => String(company.id) === selectedCompanyId) ?? companies[0]
  const visibleFarms = farms.filter(farm => `${farm.nombre} ${farm.empresaNombre ?? ''}`.toLocaleLowerCase().includes(farmSearch.trim().toLocaleLowerCase()))
  const [managedUsers, setManagedUsers] = useState<ManagedUser[]>([])
  const [userLoadError, setUserLoadError] = useState('')
  const isPlatformAdmin = actorRole === 'ADMINISTRADOR_PLATAFORMA'
  useEffect(() => {
    if (!activeCompany) { setManagedUsers([]); return }
    let active = true
    void onLoadUsers(activeCompany).then(users => { if (active) { setManagedUsers(users); setUserLoadError('') } })
      .catch(cause => { if (active) setUserLoadError(cause instanceof Error ? cause.message : 'No se pudieron cargar los usuarios de la empresa.') })
    return () => { active = false }
  }, [activeCompany])

  async function submitFarmAssignments(event: React.FormEvent<HTMLFormElement>, user: ManagedUser) {
    event.preventDefault()
    const ids = new FormData(event.currentTarget).getAll('granjasIds').map(Number)
    try {
      await onSaveUserFarms(user.id, activeCompany, ids)
      setManagedUsers(await onLoadUsers(activeCompany))
      setUserLoadError('')
    } catch (cause) { setUserLoadError(cause instanceof Error ? cause.message : 'No se pudieron guardar las asignaciones.') }
  }

  async function submitRole(event: React.FormEvent<HTMLFormElement>, user: ManagedUser) {
    event.preventDefault()
    const role = String(new FormData(event.currentTarget).get('rol'))
    try {
      await onSaveUserRole(user.id, activeCompany, role)
      setManagedUsers(await onLoadUsers(activeCompany))
      setUserLoadError('')
    } catch (cause) { setUserLoadError(cause instanceof Error ? cause.message : 'No se pudo actualizar el rol.') }
  }
  return <section id="company-admin" className="card manager-panel">
    <details><summary>Administrar empresas, granjas y trabajadores</summary>
      <h3>Empresas autorizadas</h3>
      {isPlatformAdmin && <form key={editingCompany?.id ?? 'new-company'} onSubmit={onSaveCompany} className="form-grid">
        <label>Nombre de la empresa<input name="nombre" maxLength={120} defaultValue={editingCompany?.nombre} required /></label>
        <label>Logotipo (URL opcional)<input name="logoUrl" type="url" maxLength={500} defaultValue={editingCompany?.logoUrl ?? ''} /></label>
        <label>Ubicación<input name="ubicacion" maxLength={255} defaultValue={editingCompany?.ubicacion ?? ''} /></label>
        <label>Latitud<input name="latitud" type="number" min="-90" max="90" step="any" defaultValue={editingCompany?.latitud ?? ''} /></label>
        <label>Longitud<input name="longitud" type="number" min="-180" max="180" step="any" defaultValue={editingCompany?.longitud ?? ''} /></label>
        <button className="primary-button">{editingCompany ? 'Guardar empresa' : 'Registrar empresa'}</button>
        {editingCompany && <button type="button" className="secondary-button" onClick={() => onEditCompany(null)}>Cancelar</button>}
      </form>}
      <div className="managed-list">{companies.map(company => <article className="managed-row" key={company.id}>
        <span><strong>{company.nombre}</strong><small>{farms.filter(farm => farm.empresaId === company.id).length} granjas</small></span>
        <button className="text-button" onClick={() => onEditCompany(company)}>Editar empresa</button>
      </article>)}</div>
      <h3>Granjas</h3>
      <label>Buscar granja<input type="search" value={farmSearch} onChange={event => setFarmSearch(event.target.value)} placeholder="Nombre de la granja o empresa" /></label>
      <form key={`${editingFarm?.id ?? 'new-farm'}-${activeCompany}`} onSubmit={onSaveFarm} className="form-grid">
        <label>Empresa<select name="empresaId" defaultValue={editingFarm?.empresaId ?? activeCompany} required>
          {companies.map(company => <option key={company.id} value={company.id}>{company.nombre}</option>)}
        </select></label>
        <label>Nombre<input name="nombre" maxLength={120} defaultValue={editingFarm?.nombre} required /></label>
        <label>Logotipo (URL opcional)<input name="logoUrl" type="url" maxLength={500} defaultValue={editingFarm?.logoUrl ?? ''} /></label>
        <label>Ubicación<input name="ubicacion" maxLength={255} defaultValue={editingFarm?.ubicacion ?? ''} /></label>
        <label>Latitud<input name="latitud" type="number" min="-90" max="90" step="any" defaultValue={editingFarm?.latitud ?? ''} /></label>
        <label>Longitud<input name="longitud" type="number" min="-180" max="180" step="any" defaultValue={editingFarm?.longitud ?? ''} /></label>
        <button className="primary-button">{editingFarm ? 'Guardar granja' : 'Registrar granja'}</button>
        {editingFarm && <button type="button" className="secondary-button" onClick={() => onEditFarm(null)}>Cancelar</button>}
      </form>
      <div className="managed-list">{visibleFarms.map(farm => <article className="managed-row" key={farm.id}>
        <span><strong>{farm.nombre}</strong><small>{farm.empresaNombre ?? 'Empresa aún no asociada'}</small></span>
        <button className="text-button" onClick={() => onEditFarm(farm)}>Editar granja</button>
      </article>)}</div>
      {visibleFarms.length === 0 && <p className="muted small-copy">No se encontraron granjas con ese nombre.</p>}
      <h3>Crear trabajador en una empresa</h3>
      <form onSubmit={onSaveWorker} className="form-grid">
        <label>Empresa<select value={selectedCompanyId} onChange={event => setWorkerCompanyId(event.target.value)} required>
          {companies.map(company => <option key={company.id} value={company.id}>{company.nombre}</option>)}
        </select></label>
        <label>Nombre<input name="nombre" maxLength={120} required /></label>
        <label>Correo<input name="correo" type="email" maxLength={180} required /></label>
        <label>Dirección<input name="direccion" maxLength={180} required /></label>
        <label>Contraseña inicial<input name="clave" type="password" minLength={8} maxLength={72} autoComplete="new-password" required /></label>
        <label>Rol<select name="rol"><option value="OPERARIO">Operario</option><option value="SUPERVISOR">Supervisor</option>{isPlatformAdmin && <option value="ADMINISTRADOR">Administrador de esta empresa</option>}<option value="AUDITOR">Auditor</option></select></label>
        <label>Granjas autorizadas<select name="granjasIds" multiple required>
          {farms.filter(farm => farm.empresaId === Number(selectedCompanyId)).map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}
        </select></label>
        <p className="muted small-copy">Elige una o varias granjas; el servidor rechaza asignaciones fuera de las empresas administradas.</p>
        <button className="primary-button">Crear cuenta</button>
      </form>
      <h3>Usuarios y asignaciones de {selectedCompany?.nombre ?? 'la empresa'}</h3>
      {userLoadError && <p className="feedback error" role="alert">{userLoadError}</p>}
      <div className="managed-list">{managedUsers.map(user => <article className="managed-row user-assignment" key={user.id}>
        <div><strong>{user.nombre}</strong><small>{user.correo} · {user.rol}</small></div>
        <form className="user-farm-assignment" onSubmit={event => void submitFarmAssignments(event, user)}>
          <label>Granjas<select name="granjasIds" multiple defaultValue={user.granjas.map(farm => String(farm.id))}>
            {farms.filter(farm => farm.empresaId === Number(activeCompany)).map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}
          </select></label>
          <button className="secondary-button">Guardar granjas</button>
        </form>
        {isPlatformAdmin && <form className="user-role-assignment" onSubmit={event => void submitRole(event, user)}>
          <label>Rol<select name="rol" defaultValue={user.rol}><option value="ADMINISTRADOR">Administrador de empresa</option><option value="SUPERVISOR">Supervisor</option><option value="OPERARIO">Operario</option><option value="AUDITOR">Auditor</option></select></label>
          <button className="text-button">Guardar rol</button>
        </form>}
      </article>)}</div>
      {managedUsers.length === 0 && !userLoadError && <p className="muted small-copy">No hay cuentas administrables asignadas a esta empresa.</p>}
    </details>
  </section>
}

function PasswordField({ name, autoComplete, value, onChange, minLength, maxLength, required }: {
  name: string; autoComplete: string; value?: string; onChange?: (value: string) => void
  minLength?: number; maxLength?: number; required?: boolean
}) {
  const [visible, setVisible] = useState(false)
  return <span className="password-control"><input name={name} type={visible ? 'text' : 'password'} autoComplete={autoComplete} value={value} onChange={onChange ? event => onChange(event.target.value) : undefined} minLength={minLength} maxLength={maxLength} required={required}/><button type="button" className="password-toggle" onClick={() => setVisible(current => !current)} aria-label={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'} aria-pressed={visible}>{visible ? 'Ocultar' : 'Mostrar'}</button></span>
}

function PasswordStrength({ value }: { value: string }) {
  const score = [value.length >= 8, value.length >= 12, /[a-z]/.test(value) && /[A-Z]/.test(value), /\d/.test(value), /[^A-Za-z0-9]/.test(value)].filter(Boolean).length
  const label = !value ? 'Mínimo 8 caracteres' : score < 3 ? 'Débil' : score < 5 ? 'Aceptable' : 'Fuerte'
  return <div className="password-strength" aria-live="polite"><div className="strength-bars" aria-hidden="true">{[1, 2, 3, 4, 5].map(level => <i key={level} className={level <= score ? `filled strength-${score}` : ''}/>)}</div><small>Seguridad de contraseña: {label}. Usa una combinación larga y única.</small></div>
}

function stateFor(value: number, point?: Point): ChlorineState {
  if (value < (point?.normalBajo ?? 3) || value > (point?.normalAlto ?? 5)) {
    return value < (point?.criticoBajo ?? 2) || value > (point?.criticoAlto ?? 6) ? 'critico' : 'advertencia'
  }
  return 'normal'
}

function statusLabel(status: ChlorineState): string {
  return status === 'normal' ? 'En rango' : status === 'advertencia' ? 'Advertencia' : 'Crítico'
}

function MetricCard({ label, value, detail, tone }: { label: string; value: string; detail: string; icon: ReactNode; tone: string }) {
  const Icon = label === 'Puntos' ? MapPinned : label === 'Mediciones' ? ClipboardPlus : label === 'Promedio de cloro' ? History : label === 'Alertas abiertas' ? Bell : LocateFixed
  return <article className={`metric-card tone-${tone}`}><span className="metric-icon" aria-hidden="true"><Icon size={18} strokeWidth={1.8}/></span><span className="metric-label">{label}</span><strong>{value}</strong><small>{detail}</small></article>
}

function MeasurementRangeIndicator({ point, value, status }: { point?: Point; value: number; status: ChlorineState | null }) {
  const criticalLow = point?.criticoBajo ?? 2
  const normalLow = point?.normalBajo ?? 3
  const normalHigh = point?.normalAlto ?? 5
  const criticalHigh = point?.criticoAlto ?? 6
  const validInput = Number.isFinite(value) && value >= 0 && value <= 20
  const fmt = (number: number) => number.toFixed(3)
  const stateText = status === 'critico' ? 'Crítico: requiere atención inmediata y genera una alerta.'
    : status === 'advertencia' ? 'Advertencia: fuera del rango normal; el sistema registrará la alerta.'
      : status === 'normal' ? 'Normal: dentro del rango operativo del punto.'
        : 'Ingresa una concentración para ver su clasificación.'
  return <div className="measurement-range full-field" aria-live="polite">
    <p className={`range-current ${status ?? ''}`}>{status ? `${value.toFixed(3)} mg/L · ${statusLabel(status)}` : stateText}</p>
    <div className="range-legend">
      <span className="range-normal"><b>Normal</b><small>{fmt(normalLow)}–{fmt(normalHigh)} mg/L, inclusive</small></span>
      <span className="range-warning"><b>Advertencia</b><small>{fmt(criticalLow)}–&lt;{fmt(normalLow)} y &gt;{fmt(normalHigh)}–{fmt(criticalHigh)} mg/L</small></span>
      <span className="range-critical"><b>Crítico</b><small>&lt;{fmt(criticalLow)} o &gt;{fmt(criticalHigh)} mg/L</small></span>
    </div>
    {status && !validInput && <small className="range-invalid">El valor se clasifica, pero no se puede guardar: la validación de ingreso admite de 0 a 20 mg/L.</small>}
    <small className="muted">Rangos operacionales del punto {point?.codigo ?? ''}; no modifican el límite de validación del formulario.</small>
  </div>
}

function BellIcon() {
  return <svg className="bell-icon" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M18 9a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"/></svg>
}

function TrendChart({ measurements }: { measurements: Measurement[] }) {
  const values = [...measurements].sort((a, b) => a.fechaHora.localeCompare(b.fechaHora)).slice(-30)
  if (values.length < 2) return <div className="chart-empty">Se necesitan al menos dos mediciones para mostrar una tendencia.</div>
  const readings = values.map(item => Number(item.nivelCloroMgL)).filter(Number.isFinite)
  const min = Math.min(...readings); const max = Math.max(...readings); const spread = max - min || 1
  const points = readings.map((value, index) => `${(index / (readings.length - 1)) * 100},${92 - ((value - min) / spread) * 76}`).join(' ')
  return <div className="chart-wrap"><svg className="trend-chart" viewBox="0 0 100 100" preserveAspectRatio="none" role="img" aria-label={`Gráfico de tendencia con ${readings.length} mediciones, mínimo ${min.toFixed(2)} y máximo ${max.toFixed(2)} miligramos por litro`}><line x1="0" y1="16" x2="100" y2="16"/><line x1="0" y1="54" x2="100" y2="54"/><line x1="0" y1="92" x2="100" y2="92"/><polyline points={points}/>{readings.map((value, index) => <circle key={`${index}-${value}`} cx={(index / (readings.length - 1)) * 100} cy={92 - ((value - min) / spread) * 76} r="1.6"/>)}</svg><div className="chart-axis"><span>{min.toFixed(2)} mg/L</span><span>{max.toFixed(2)} mg/L</span></div></div>
}

function EmptyState({ text }: { text: string }) { return <p className="empty-state">{text}</p> }

function StatusBars({ counts }: { counts: Record<ChlorineState, number> }) {
  const total = counts.normal + counts.advertencia + counts.critico
  const rows: Array<{ id: ChlorineState; label: string }> = [
    { id: 'normal', label: 'En rango' }, { id: 'advertencia', label: 'Advertencia' }, { id: 'critico', label: 'Crítico' },
  ]
  return <div className="status-bars" aria-label={`Distribución de ${total} mediciones según estado`}>
    {rows.map(row => <div className="status-bar-row" key={row.id}><span>{row.label}</span><div className="status-bar-track"><i className={row.id} style={{ width: `${total ? counts[row.id] / total * 100 : 0}%` }}/></div><b>{counts[row.id]}</b></div>)}
    {!total && <small className="muted">Sin lecturas dentro del filtro actual.</small>}
  </div>
}

function exportMeasurementsCsv(measurements: Measurement[], points: Point[]) {
  const safe = (value: string | number) => { const text = String(value).replace(/[\r\n]+/g, ' '); return /^[=+@-]/.test(text) ? `'${text}` : text }
  const quote = (value: string | number) => `"${safe(value).replace(/"/g, '""')}"`
  const rows = [['Fecha', 'Punto', 'Granja ID', 'Cloro (mg/L)'], ...measurements.map(item => { const point = points.find(candidate => candidate.id === item.puntoId); return [item.fechaHora, point?.nombre ?? item.puntoId, point?.granjaId ?? '', Number(item.nivelCloroMgL).toFixed(3)] })]
  const blob = new Blob(['\ufeff' + rows.map(row => row.map(quote).join(';')).join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob); const anchor = document.createElement('a'); anchor.href = url; anchor.download = 'mediciones-cloro.csv'; anchor.click(); URL.revokeObjectURL(url)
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
