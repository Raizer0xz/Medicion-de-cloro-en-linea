import { mkdir } from 'node:fs/promises'
import { dirname, resolve } from 'node:path'
import { isIPv4 } from 'node:net'
import QRCode from 'qrcode'

const url = process.argv[2]
const destination = resolve(process.argv[3] ?? '')
let access
try { access = new URL(url) } catch { throw new Error('Indica una URL HTTPS de acceso local válida.') }
const octets = access.hostname.split('.').map(Number)
const privateIpv4 = isIPv4(access.hostname) &&
  (octets[0] === 10 || octets[0] === 192 && octets[1] === 168 ||
    octets[0] === 172 && octets[1] >= 16 && octets[1] <= 31)
if (access.protocol !== 'https:' || !/^\d{1,5}$/.test(access.port) || access.pathname !== '/' || access.search || access.hash ||
    !(access.hostname.toLowerCase().endsWith('.local') || privateIpv4)) {
  throw new Error('El QR requiere HTTPS con nombre .local o una dirección IPv4 privada de la red local.')
}
if (!process.argv[3]) throw new Error('Indica la ruta local del archivo SVG.')
await mkdir(dirname(destination), { recursive: true })
await QRCode.toFile(destination, url, {
  type: 'svg', errorCorrectionLevel: 'Q', margin: 2, width: 512,
  color: { dark: '#0b2942', light: '#ffffff' },
})
process.stdout.write(`QR local generado para ${url}\n`)
