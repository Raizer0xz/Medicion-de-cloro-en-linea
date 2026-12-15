'use strict'

const test = require('node:test')
const assert = require('node:assert/strict')
const dgram = require('node:dgram')

test('the live Wi-Fi responder publishes the current host address over mDNS', { skip: process.env.EFT_MDNS_NETWORK_TEST !== '1' }, async () => {
  const host = process.env.EFT_MDNS_HOST || 'cloro-omar-1983.local'
  const expectedAddress = process.env.EFT_MDNS_IPV4 || '192.168.1.19'
  const iface = process.env.EFT_MDNS_INTERFACE_IPV4 || expectedAddress
  const labels = host.split('.').flatMap(label => [Buffer.from([label.length]), Buffer.from(label)])
  const header = Buffer.alloc(12)
  header.writeUInt16BE(0x4455, 0)
  header.writeUInt16BE(1, 4)
  const questionTail = Buffer.alloc(4)
  questionTail.writeUInt16BE(1, 0)
  questionTail.writeUInt16BE(0x8001, 2)
  const query = Buffer.concat([header, ...labels, Buffer.from([0]), questionTail])
  const socket = dgram.createSocket('udp4')
  try {
    const answer = await new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error('No se recibió respuesta mDNS en 3 segundos.')), 3000)
      socket.on('error', error => { clearTimeout(timer); reject(error) })
      socket.on('message', packet => { clearTimeout(timer); resolve(packet) })
      socket.bind(0, '0.0.0.0', () => {
        socket.setMulticastInterface(iface)
        socket.send(query, 5353, '224.0.0.251', error => { if (error) { clearTimeout(timer); reject(error) } })
      })
    })
    assert.deepEqual([...answer.subarray(-4)], expectedAddress.split('.').map(Number))
  } finally { socket.close() }
})
