import { useState } from 'react'
import type { Measurement } from './measurements'

type Revision = {
  id: number
  tipo: 'EDICION' | 'ELIMINACION'
  actor: string
  fechaUtc: string
  anterior: Measurement
  posterior: Measurement | null
}

export default function RevisionHistory({ load }: { load: () => Promise<Revision[]> }) {
  const [revisions, setRevisions] = useState<Revision[] | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  async function open() {
    if (revisions !== null || loading) return
    setLoading(true)
    setError('')
    try { setRevisions(await load()) }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'No se pudieron consultar los cambios.') }
    finally { setLoading(false) }
  }
  return <details className="revision-history" onToggle={event => {
    if (event.currentTarget.open) void open()
    else setRevisions(null)
  }}>
    <summary>Ver cambios</summary>
    {loading && <p role="status">Consultando cambios…</p>}
    {error && <p role="alert">{error}</p>}
    {revisions?.length === 0 && <p>Esta medición no tiene cambios registrados.</p>}
    {revisions?.map(item => <div className="revision-entry" key={item.id}>
      <strong>{item.tipo === 'EDICION' ? 'Edición' : 'Eliminación'} · {item.actor}</strong>
      <small>{new Date(item.fechaUtc + 'Z').toLocaleString('es-CL')}</small>
      <span>Cloro anterior {Number(item.anterior.nivelCloroMgL).toFixed(3)} mg/L
        {item.posterior && <> · Nuevo {Number(item.posterior.nivelCloroMgL).toFixed(3)} mg/L</>}</span>
      <span>Punto anterior {item.anterior.puntoId}
        {item.posterior && <> · Nuevo {item.posterior.puntoId}</>}</span>
      {item.anterior.observaciones && <span>Observaciones anteriores {item.anterior.observaciones}</span>}
      {item.posterior?.observaciones && <span>Observaciones nuevas {item.posterior.observaciones}</span>}
    </div>)}
  </details>
}
