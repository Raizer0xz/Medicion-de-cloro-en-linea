import { test } from 'node:test'
import assert from 'node:assert/strict'
import { localTimestamp, measurementPayload, requiresReview, sendMeasurement } from '../src/measurements.ts'

function form(overrides = {}) {
  const data = new FormData()
  for (const [key, value] of Object.entries({ puntoId: '32', nivel: '3,125', ...overrides })) data.set(key, value)
  return data
}

test('Fecha de terreno local compatible con LocalDateTime, incluso cerca de medianoche', () => {
  const date = new Date(2026, 11, 16, 23, 59, 58)
  assert.equal(localTimestamp(date), '2026-12-16T23:59:58')
})

test('Admite coma decimal, cloro en los límites y campos opcionales vacíos', () => {
  for (const [input, expected] of [['3,125', 3.125], ['0', 0], ['20.0', 20]]) {
    const payload = measurementPayload(form({nivel: input}), null, null)
    assert.equal(payload.nivelCloroMgL, expected)
    assert.equal(payload.temperaturaAguaC, undefined)
    assert.equal(payload.tipoCloro, 'CLORO_LIBRE')
  }
})

test('Rechaza un punto ausente, no numérico, no entero o fuera del rango seguro', () => {
  for (const puntoId of ['', ' ', '0', '-8', 'NaN', '1.5', '9007199254740992']) {
    assert.throws(() => measurementPayload(form({ puntoId }), null, null), /punto de medición/)
  }
  const data = form()
  data.delete('puntoId')
  assert.throws(() => measurementPayload(data, null, null), /punto de medición/)
  assert.equal(measurementPayload(form({ puntoId: '7' }), null, null).puntoId, 7)
})

test('Rechaza vacío, notación científica, valores fuera del rango y exceso de decimales antes de encolar', () => {
  for (const nivel of ['', ' ', '-1', '20,001', '1.3333', 'NaN', '1e1']) {
    assert.throws(() => measurementPayload(form({ nivel }), null, null), /Cloro/)
  }
  for (const fields of [{temperaturaAguaC:'-10.01'}, {temperaturaAmbienteC:'80.01'}, {humedadPorcentaje:'100.01'}, {humedadPorcentaje:'0.001'}]) {
    assert.throws(() => measurementPayload(form(fields), null, null), /Temperatura|Humedad/)
  }
})

test('Editar conserva fecha, GPS, tipo, mediciones ambientales y observaciones', () => {
  const saved = { id: 17, fechaHora:'2026-01-02T03:04:05', latitud:-33.123, longitud:-70.124, precisionGpsMetros:12 }
  const fields = { temperaturaAguaC:'0', temperaturaAmbienteC:'-2.44', humedadPorcentaje:'100', tipoCloro:'CLORO_TOTAL',
    observaciones:'Prueba', instrumento:'QA', metodo:'Manual' }
  const result = measurementPayload(form(fields), saved, null)
  assert.deepEqual(result, { fechaHora:saved.fechaHora, latitud:saved.latitud, longitud:saved.longitud, precisionGpsMetros:12,
    puntoId:32, nivelCloroMgL:3.125, tipoCloro:'CLORO_TOTAL', temperaturaAguaC:0, temperaturaAmbienteC:-2.44,
    humedadPorcentaje:100, instrumento:'QA', metodo:'Manual', observaciones:'Prueba' })
})

test('Solo la captura explícita modifica la ubicación de la lectura anterior', () => {
  const saved = { latitud:-33, longitud:-70, precisionGpsMetros:3 }
  const gps = { latitud:-32, longitud:-71, precisionGpsMetros:4 }
  const result = measurementPayload(form(), saved, gps)
  for (const key of Object.keys(gps)) assert.equal(result[key], gps[key])
})

const item = { localId: crypto.randomUUID(), ownerId: 12, payload: measurementPayload(form(), null, null) }

test('Una respuesta perdida mantiene cuerpo y clave en el reintento y elimina solo después del acuse', async () => {
  const stored = new Map()
  const removed = []
  const requests = []
  async function api(path, init) {
    assert.equal(path, '/api/v1/mediciones')
    assert.equal(init.method, 'POST')
    const key = init.headers['Idempotency-Key']
    requests.push([key, init.body])
    if (!stored.has(key)) {
      stored.set(key, {id:1, ...JSON.parse(init.body)})
      throw new Error('sin conexión')
    }
    return stored.get(key)
  }
  const remove = async id => removed.push(id)
  await assert.rejects(sendMeasurement(item, api, remove), /sin conexión/)
  assert.deepEqual(removed, [])
  await sendMeasurement(item, api, remove)
  assert.deepEqual(requests[0], requests[1])
  assert.equal(stored.size, 1)
  assert.deepEqual(removed, [item.localId])
})

test('Un POST 409 mantiene el original para revisión y permite continuar con la lectura siguiente', async () => {
  const removed = []
  const next = { ...item, localId: crypto.randomUUID() }
  const api = async (_, init) => {
    if (init.headers['Idempotency-Key'] === item.localId) throw Object.assign(new Error('conflicto'), { status:409 })
    return {id:24, puntoId:next.payload.puntoId}
  }
  for (const queued of [item, next]) {
    try { await sendMeasurement(queued, api, async id => removed.push(id)) }
    catch (error) { if (!requiresReview(error.status)) break }
  }
  assert.deepEqual(removed, [next.localId])
})

test('Un acuse sin ID o para un punto distinto mantiene la medición en la cola', async () => {
  const removed = []
  for (const response of [{}, {id:64, puntoId:56}, undefined,
    {id:-1, puntoId:item.payload.puntoId}, {id:0, puntoId:item.payload.puntoId},
    {id:'64', puntoId:item.payload.puntoId}, {id:1.5, puntoId:item.payload.puntoId}]) {
    await assert.rejects(sendMeasurement(item, async () => response, async id => removed.push(id)), /confirmación/)
  }
  assert.deepEqual(removed, [])
})

test('Distingue rechazos definitivos de esperas, vencimiento de sesión o errores transitorios', () => {
  for (const status of [400, 403, 404, 409, 422]) assert.equal(requiresReview(status), true)
  for (const status of [0, 401, 408, 429, 500, 503]) assert.equal(requiresReview(status), false)
})

test('Un fallo al retirar la cola conserva la misma clave al reintentar el envío', async () => {
  const stored = new Map()
  const keys = []
  let removeAttempts = 0
  const api = async (_, init) => {
    const key = init.headers['Idempotency-Key']
    keys.push(key)
    if (!stored.has(key)) stored.set(key, { id: 41, puntoId: item.payload.puntoId })
    return stored.get(key)
  }
  const remove = async id => {
    assert.equal(id, item.localId)
    if (++removeAttempts === 1) throw new Error('almacenamiento ocupado')
  }
  await assert.rejects(sendMeasurement(item, api, remove), /almacenamiento ocupado/)
  await sendMeasurement(item, api, remove)
  assert.deepEqual(keys, [item.localId, item.localId])
  assert.equal(stored.size, 1)
  assert.equal(removeAttempts, 2)
})

test('Acepta los límites ambientales y rechaza valores fuera de cada intervalo', () => {
  for (const values of [
    { temperaturaAguaC: '-10', temperaturaAmbienteC: '-70', humedadPorcentaje: '0' },
    { temperaturaAguaC: '100', temperaturaAmbienteC: '80', humedadPorcentaje: '100' },
  ]) {
    const payload = measurementPayload(form(values), null, null)
    for (const [key, value] of Object.entries(values)) assert.equal(payload[key], Number(value))
  }
  for (const values of [
    { temperaturaAguaC: '100.01' }, { temperaturaAmbienteC: '-70.01' }, { humedadPorcentaje: '-0.01' },
  ]) assert.throws(() => measurementPayload(form(values), null, null))
})

test('Solo los errores HTTP de cliente definitivos requieren revisión', () => {
  for (let status = 100; status < 600; status++) {
    const expected = status >= 400 && status < 500 && ![401, 408, 429].includes(status)
    assert.equal(requiresReview(status), expected, String(status))
  }
})

