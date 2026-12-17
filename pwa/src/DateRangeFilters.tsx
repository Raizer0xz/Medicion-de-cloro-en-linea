import { useEffect, useRef, useState } from 'react'
import { CalendarDays, X } from 'lucide-react'

export type FarmFilterOption = { id: number; nombre: string }
export type PointFilterOption = { id: number; codigo: string; nombre: string }

type Props = {
  farms: FarmFilterOption[]
  points: PointFilterOption[]
  farmFilter: string
  pointFilter: string
  fromDate: string
  toDate: string
  onFarm: (value: string) => void
  onPoint: (value: string) => void
  onDates: (from: string, to: string) => void
  onClear: () => void
  onError: (message: string) => void
}

const toDisplay = (value: string) => value ? `${value.slice(8, 10)}-${value.slice(5, 7)}-${value.slice(0, 4)}` : ''
function toIso(value: string): string | null {
  const match = /^(\d{2})-(\d{2})-(\d{4})$/.exec(value.trim())
  if (!match) return null
  const [, dayText, monthText, yearText] = match
  const day = Number(dayText), month = Number(monthText), year = Number(yearText)
  const date = new Date(Date.UTC(year, month - 1, day))
  return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day
    ? `${yearText}-${monthText}-${dayText}` : null
}
function localIso(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}
function displayIso(value: string) {
  return value ? toDisplay(value) : ''
}

export default function DateRangeFilters(props: Props) {
  const [fromText, setFromText] = useState(() => toDisplay(props.fromDate))
  const [toText, setToText] = useState(() => toDisplay(props.toDate))
  const fromPicker = useRef<HTMLInputElement>(null)
  const toPicker = useRef<HTMLInputElement>(null)

  useEffect(() => { setFromText(toDisplay(props.fromDate)) }, [props.fromDate])
  useEffect(() => { setToText(toDisplay(props.toDate)) }, [props.toDate])

  function setQuickRange(from: string, to: string) {
    setFromText(displayIso(from)); setToText(displayIso(to))
  }
  function applyDates(from = fromText, to = toText) {
    const parsedFrom = from.trim() ? toIso(from) : ''
    const parsedTo = to.trim() ? toIso(to) : ''
    if (from.trim() && !parsedFrom) { props.onError('La fecha inicial debe tener formato DD-MM-AAAA y ser válida.'); return }
    if (to.trim() && !parsedTo) { props.onError('La fecha final debe tener formato DD-MM-AAAA y ser válida.'); return }
    if (parsedFrom && parsedTo && parsedFrom > parsedTo) { props.onError('La fecha inicial no puede ser posterior a la fecha final.'); return }
    props.onDates(parsedFrom || '', parsedTo || '')
  }
  function openPicker(ref: React.RefObject<HTMLInputElement | null>) {
    const input = ref.current
    if (!input) return
    try { input.showPicker() } catch { input.click() }
  }
  function quickToday() {
    const today = localIso(new Date()); setQuickRange(today, today)
  }
  function quickYesterday() {
    const day = new Date(); day.setDate(day.getDate() - 1); const value = localIso(day); setQuickRange(value, value)
  }
  function quickLastWeek() {
    const end = new Date(), start = new Date(); start.setDate(start.getDate() - 6)
    setQuickRange(localIso(start), localIso(end))
  }
  function quickThisMonth() {
    const today = new Date(), start = new Date(today.getFullYear(), today.getMonth(), 1)
    setQuickRange(localIso(start), localIso(today))
  }

  return <div className="filterbar filterbar-professional" aria-label="Filtros de mediciones">
    <label>Granja<select value={props.farmFilter} onChange={event => props.onFarm(event.target.value)}>
      <option value="all">Todas las granjas autorizadas</option>
      {props.farms.map(farm => <option key={farm.id} value={farm.id}>{farm.nombre}</option>)}
    </select></label>
    <label>Punto<select value={props.pointFilter} onChange={event => props.onPoint(event.target.value)}>
      <option value="all">Todos los puntos</option>
      {props.points.map(point => <option key={point.id} value={point.id}>{point.codigo} · {point.nombre}</option>)}
    </select></label>
    <label>Desde (DD-MM-AAAA)<span className="date-filter-control">
      <input type="text" inputMode="numeric" placeholder="DD-MM-AAAA" aria-label="Fecha inicial, formato día-mes-año" value={fromText}
        onChange={event => setFromText(event.target.value)} />
      {fromText && <button type="button" className="date-clear" aria-label="Limpiar fecha inicial" onClick={() => { setFromText(''); props.onDates('', props.toDate) }}><X size={15}/></button>}
      <button type="button" className="date-calendar" aria-label="Abrir calendario para fecha inicial" onClick={() => openPicker(fromPicker)}><CalendarDays size={17}/></button>
      <input ref={fromPicker} className="native-date-picker" type="date" value={props.fromDate} aria-hidden="true" tabIndex={-1}
        onChange={event => { const value = event.target.value; setFromText(toDisplay(value)); props.onDates(value, props.toDate) }} />
    </span></label>
    <label>Hasta (DD-MM-AAAA)<span className="date-filter-control">
      <input type="text" inputMode="numeric" placeholder="DD-MM-AAAA" aria-label="Fecha final, formato día-mes-año" value={toText}
        onChange={event => setToText(event.target.value)} />
      {toText && <button type="button" className="date-clear" aria-label="Limpiar fecha final" onClick={() => { setToText(''); props.onDates(props.fromDate, '') }}><X size={15}/></button>}
      <button type="button" className="date-calendar" aria-label="Abrir calendario para fecha final" onClick={() => openPicker(toPicker)}><CalendarDays size={17}/></button>
      <input ref={toPicker} className="native-date-picker" type="date" value={props.toDate} aria-hidden="true" tabIndex={-1}
        onChange={event => { const value = event.target.value; setToText(toDisplay(value)); props.onDates(props.fromDate, value) }} />
    </span></label>
    <div className="date-quick-actions" aria-label="Rangos rápidos">
      <button type="button" onClick={quickToday}>Hoy</button><button type="button" onClick={quickYesterday}>Ayer</button>
      <button type="button" onClick={quickLastWeek}>Últimos 7 días</button><button type="button" onClick={quickThisMonth}>Este mes</button>
      <button type="button" onClick={() => setQuickRange('', '')}>Todas las fechas</button>
    </div>
    <div className="date-apply-actions"><button type="button" className="primary-button" onClick={() => applyDates()}>Aplicar filtros</button>
      <button type="button" className="secondary-button" onClick={() => { setFromText(''); setToText(''); props.onClear() }}>Limpiar filtros</button></div>
  </div>
}
