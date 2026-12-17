'use strict'

const dgram = require('node:dgram')

const hostname = (process.env.EFT_MDNS_HOST || '').replace(/\.$/, '').toLowerCase()
const address = process.env.EFT_MDNS_IPV4 || ''
const iface = process.env.EFT_MDNS_INTERFACE_IPV4 || undefined
const multicast = '224.0.0.251'

if (!/^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\.local$/.test(hostname)) {
  throw new Error('EFT_MDNS_HOST must be a valid .local DNS name.')
}
if (!/^\d{1,3}(?:\.\d{1,3}){3}$/.test(address) || address.split('.').some(part => Number(part) > 255)) {
  throw new Error('EFT_MDNS_IPV4 must be a valid IPv4 address.')
}

function readName(packet, start) {
  let offset = start
  const labels = []
  while (offset < packet.length) {
    const length = packet[offset++]
    if ((length & 0xc0) !== 0 || length > 63 || offset + length > packet.length) return null
    if (length === 0) break
    labels.push(packet.subarray(offset, offset + length).toString('ascii'))
    offset += length
  }
  if (offset + 4 > packet.length) return null
  return {
    name: labels.join('.').toLowerCase(),
    type: packet.readUInt16BE(offset),
    questionClass: packet.readUInt16BE(offset + 2),
    next: offset + 4,
  }
}

function encodeName(name) {
  const labels = name.split('.').map(label => Buffer.from(label, 'ascii'))
  return Buffer.concat([...labels.flatMap(label => [Buffer.from([label.length]), label]), Buffer.from([0])])
}

function answerFor(query, peer, send) {
  if (query.length < 12 || (query.readUInt16BE(2) & 0x8000) !== 0) return
  const questionCount = query.readUInt16BE(4)
  let offset = 12
  let answerCount = 0
  let unicastResponse = false
  const answers = []
  for (let index = 0; index < questionCount; index++) {
    const question = readName(query, offset)
    if (!question) return
    offset = question.next
    if (question.name !== hostname || (question.type !== 1 && question.type !== 255)) continue
    if ((question.questionClass & 0x8000) !== 0) unicastResponse = true
    const record = Buffer.alloc(10)
    record.writeUInt16BE(1, 0) // A
    record.writeUInt16BE(0x8001, 2) // IN, cache-flush
    record.writeUInt32BE(120, 4)
    record.writeUInt16BE(4, 8)
    answers.push(Buffer.concat([encodeName(hostname), record, Buffer.from(address.split('.').map(Number))]))
    answerCount++
  }
  if (!answerCount) return
  const header = Buffer.alloc(12)
  query.copy(header, 0, 0, 2)
  header.writeUInt16BE(0x8400, 2) // authoritative response
  header.writeUInt16BE(0, 4)
  header.writeUInt16BE(answerCount, 6)
  const response = Buffer.concat([header, ...answers])
  if (unicastResponse) send?.(response, peer.port, peer.address)
  else send?.(response, 5353, multicast)
}

if (require.main === module) {
  const socket = dgram.createSocket({ type: 'udp4', reuseAddr: true })
  socket.on('error', error => { process.stderr.write(`${error.message}\n`); process.exitCode = 1 })
  socket.on('message', (packet, peer) => answerFor(packet, peer, (response, port, host) => socket.send(response, port, host)))
  socket.bind(5353, '0.0.0.0', () => {
    try {
      socket.addMembership(multicast, iface)
      socket.setMulticastTTL(255)
      socket.setMulticastLoopback(true)
      process.stdout.write(`mDNS ${hostname} -> ${address}\n`)
    } catch (error) {
      process.stderr.write(`${error.message}\n`)
      process.exitCode = 1
      socket.close()
    }
  })

  for (const signal of ['SIGINT', 'SIGTERM']) {
    process.on(signal, () => socket.close(() => process.exit(0)))
  }
}

module.exports = { answerFor, encodeName }
