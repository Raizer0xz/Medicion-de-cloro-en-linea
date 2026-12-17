import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { pathToFileURL } from 'node:url';

const out = path.resolve('DEFENSA_FINAL_OMAR');
const chrome = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const profile = path.join(out, '.chrome-pdf-temp');
if (!fs.existsSync(chrome)) throw new Error('Chrome no encontrado en la ruta configurada.');
const htmlFiles = fs.readdirSync(out).filter(name => name.endsWith('.html')).sort();
if (htmlFiles.length !== 7) throw new Error(`Se esperaban 7 fuentes HTML; hay ${htmlFiles.length}.`);
for (const html of htmlFiles) {
  const pdf = path.join(out, html.replace(/\.html$/i, '.pdf'));
  const result = spawnSync(chrome, [
    '--headless=new', '--disable-gpu', '--no-sandbox', '--disable-dev-shm-usage',
    `--user-data-dir=${profile}`, '--no-pdf-header-footer', `--print-to-pdf=${pdf}`,
    pathToFileURL(path.join(out, html)).href
  ], { encoding: 'utf8', timeout: 90000, windowsHide: true });
  if (result.status !== 0 || !fs.existsSync(pdf) || fs.statSync(pdf).size < 1024) {
    throw new Error(`Falló render ${html}: ${result.stderr || result.stdout || result.error}`);
  }
  const magic = fs.readFileSync(pdf).subarray(0, 5).toString('ascii');
  if (magic !== '%PDF-') throw new Error(`Firma PDF inválida: ${pdf}`);
  console.log(`${path.basename(pdf)} ${fs.statSync(pdf).size} bytes`);
}
console.log('7 PDF creados y encabezado PDF verificado.');
