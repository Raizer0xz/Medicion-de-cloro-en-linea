export type Coordinates = { latitud?: number; longitud?: number; precisionGpsMetros?: number }
export type MeasurementPayload = Coordinates & {
  puntoId: number
  nivelCloroMgL: number
  fechaHora: string
  tipoCloro?: string
  temperaturaAguaC?: number
  temperaturaAmbienteC?: number
  humedadPorcentaje?: number
  instrumento?: string
  metodo?: string
  observaciones?: string
}

export type Measurement = MeasurementPayload & { id: number }
export type OfflineMeasurement = {
  localId: string
  ownerId: number
  payload: MeasurementPayload
  createdAt: string
  status?: 'pending' | 'syncing' | 'error'
  lastError?: string
  requiresReview?: boolean
}

// La API usa LocalDateTime, igual que Android. El orden de la cola usa UTC por separado.
export function localTimestamp(date: Date): string {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 19)
}

export function measurementPayload(data: FormData, editing: Measurement | null, gps: Coordinates | null): MeasurementPayload {
  const puntoId = Number(data.get('puntoId'))
  if (!Number.isSafeInteger(puntoId) || puntoId <= 0) {
    throw new Error('Selecciona un punto de medición válido.')
  }
  function decimal(name: string, min: number, max: number, digits: number) {
    const value = String(data.get(name) ?? '').trim().replace(',', '.')
    if (!value && name !== 'nivel') return undefined
    const number = Number(value)
    if (!/^-?\d+(\.\d+)?$/.test(value) || (value.split('.')[1]?.length ?? 0) > digits || number < min || number > max) {
      const field = { nivel: 'Cloro (mg/L)', temperaturaAguaC: 'Temperatura del agua (°C)',
        temperaturaAmbienteC: 'Temperatura ambiental (°C)', humedadPorcentaje: 'Humedad (%)' }[name]
      throw new Error(`${field} debe estar entre ${min} y ${max}, con hasta ${digits} decimales.`)
    }
    return number
  }
  const text = (name: string) => String(data.get(name) ?? '').trim() || undefined
  return {
    puntoId,
    nivelCloroMgL: decimal('nivel', 0, 20, 3)!,
    fechaHora: editing?.fechaHora ?? localTimestamp(new Date()),
    tipoCloro: text('tipoCloro') ?? 'CLORO_LIBRE',
    temperaturaAguaC: decimal('temperaturaAguaC', -10, 100, 2),
    temperaturaAmbienteC: decimal('temperaturaAmbienteC', -70, 80, 2),
    humedadPorcentaje: decimal('humedadPorcentaje', 0, 100, 2),
    latitud: gps?.latitud ?? editing?.latitud,
    longitud: gps?.longitud ?? editing?.longitud,
    precisionGpsMetros: gps ? gps.precisionGpsMetros : editing?.precisionGpsMetros,
    instrumento: text('instrumento'), metodo: text('metodo'), observaciones: text('observaciones'),
  }
}

export function requiresReview(status: number): boolean {
  // El contrato de POST usa 409 cuando el mismo UUID representa otra medición.
  // Conservarla para revisión. Un nuevo UUID podría duplicar datos.
  return status >= 400 && status < 500 && ![401, 408, 429].includes(status)
}

export async function sendMeasurement(
  item: OfflineMeasurement,
  send: (path: string, init: RequestInit) => Promise<Measurement>,
  remove: (id: string) => Promise<void>,
) {
  const received = await send('/api/v1/mediciones', {
    method: 'POST', headers: { 'Idempotency-Key': item.localId }, body: JSON.stringify(item.payload),
  })
  if (!Number.isSafeInteger(received?.id) || received.id <= 0 || received.puntoId !== item.payload.puntoId) {
    throw new Error('Falta la confirmación de la medición para el punto seleccionado.')
  }
  await remove(item.localId)
}

