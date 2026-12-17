import { readdir, readFile } from 'node:fs/promises'
import { join } from 'node:path'

const roots = ['src', 'public', 'scripts']
const explicitFiles = ['index.html', 'README.md', 'vite.config.ts']
const textExtensions = new Set(['.ts', '.tsx', '.js', '.jsx', '.css', '.html', '.svg', '.md', '.json'])
const mojibake = /\u00c3[\u0080-\u00bf\u2018-\u201f\u02dc]|\u00c2[\u0080-\u00bf]|\u00e2(?:\u20ac[\u0080-\u00bf]|[\u0080-\u00bf][\u0080-\u00bf])|\u00ef[\u0080-\u00ff]/u
const rootMarkdown = (await readdir('..', { withFileTypes: true }))
  .filter(entry => entry.isFile() && entry.name.endsWith('.md'))
  .map(entry => join('..', entry.name))
const files = [...explicitFiles, ...rootMarkdown]

async function collect(directory) {
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const path = join(directory, entry.name)
    if (entry.isDirectory()) await collect(path)
    else if (textExtensions.has(path.slice(path.lastIndexOf('.')))) files.push(path)
  }
}

for (const root of roots) await collect(root)
const problems = []
for (const path of new Set(files)) {
  const bytes = await readFile(path)
  let content
  try { content = new TextDecoder('utf-8', { fatal: true }).decode(bytes) }
  catch { problems.push(`${path}: invalid UTF-8`); continue }
  if (mojibake.test(content)) problems.push(`${path}: suspicious double-encoded text`)
}

if (problems.length) {
  console.error(problems.join('\n'))
  process.exitCode = 1
} else {
  console.log(`UTF-8 check passed for ${new Set(files).size} text files.`)
}
