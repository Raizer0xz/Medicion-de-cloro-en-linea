'use strict'

const test = require('node:test')
const assert = require('node:assert/strict')

process.env.EFT_MDNS_HOST = 'cloro-omar.local'
process.env.EFT_MDNS_IPV4 = '192.168.1.19'
const { answerFor } = require('./LocalWifiMdns.cjs')

function question(host, questionClass = 1, type = 1) {
  const labels = host.split('.').flatMap(label => [Buffer.from([label.length]), Buffer.from(label)])
  const header = Buffer.alloc(12)
  header.writeUInt16BE(0x1234, 0)
  header.writeUInt16BE(1, 4)
  const tail = Buffer.alloc(4)
  tail.writeUInt16BE(type, 0)
  tail.writeUInt16BE(questionClass, 2)
  return Buffer.concat([header, ...labels, Buffer.from([0]), tail])
}

test('answers IPv4 records for the configured stable host to the multicast group', () => {
  const sent = []
  answerFor(question('cloro-omar.local'), { address: '192.168.1.50', port: 5353 }, (...args) => sent.push(args))
  assert.equal(sent.length, 1)
  const [packet, port, host] = sent[0]
  assert.equal(port, 5353)
  assert.equal(host, '224.0.0.251')
  assert.equal(packet.readUInt16BE(6), 1)
  assert.deepEqual([...packet.subarray(-4)], [192, 168, 1, 19])
})

test('uses unicast only when the question requests it', () => {
  const sent = []
  answerFor(question('cloro-omar.local', 0x8001), { address: '192.168.1.50', port: 49222 }, (...args) => sent.push(args))
  assert.equal(sent[0][1], 49222)
  assert.equal(sent[0][2], '192.168.1.50')
})

test('ignores other names and malformed packets', () => {
  const sent = []
  answerFor(question('other.local'), { address: '192.168.1.50', port: 5353 }, (...args) => sent.push(args))
  answerFor(Buffer.alloc(4), { address: '192.168.1.50', port: 5353 }, (...args) => sent.push(args))
  assert.equal(sent.length, 0)
})
