import { createServer } from 'node:http'
import { readFile, realpath, stat } from 'node:fs/promises'
import { extname, resolve, sep } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('../tmp/code_deploy/', import.meta.url))
const mime = { '.html':'text/html; charset=utf-8', '.css':'text/css', '.js':'text/javascript',
  '.mjs':'text/javascript', '.svg':'image/svg+xml', '.png':'image/png', '.webp':'image/webp',
  '.jpg':'image/jpeg', '.jpeg':'image/jpeg', '.gif':'image/gif', '.json':'application/json',
  '.ico':'image/x-icon', '.woff2':'font/woff2', '.woff':'font/woff', '.avif':'image/avif' }

createServer(async (req, res) => {
  try {
    const path = new URL(req.url, 'http://127.0.0.1').pathname
    const [key, ...parts] = decodeURIComponent(path).slice(1).split('/')
    if (!/^[a-zA-Z0-9]{6}$/.test(key) || parts.some(s => s.startsWith('.') || s.includes('\\') || s.includes(':'))) throw Error()
    const base = resolve(root, key)
    if (await realpath(base) !== base) throw Error()
    if (!parts.length) return res.writeHead(302, { Location: '/' + key + '/' }).end()
    if (!parts.at(-1)) parts.push('index.html')
    const file = await realpath(resolve(base, ...parts))
    if (!file.startsWith(base + sep) || !(await stat(file)).isFile()) throw Error()
    const data = await readFile(file)
    res.writeHead(200, { 'Content-Type': mime[extname(file).toLowerCase()] || 'application/octet-stream',
      'X-Content-Type-Options':'nosniff', 'Cache-Control':'no-store' }).end(data)
  } catch {
    res.writeHead(404).end('Not found')
  }
}).listen(8181, '127.0.0.1', () => console.log('Local deployments on http://127.0.0.1:8181'))
