#!/usr/bin/env node
// Asks the real Arvan VOD API the questions our notes still have open (docs/reference/ARVAN_VOD_API_NOTES.md).
// Run on your own computer; the key never leaves it and is never printed.
//
//   export ARVAN_API_KEY="<machine-user key, the part after 'Apikey'>"
//   node scripts/arvan-probe.mjs path/to/small.mp4 [--cleanup]
//
// Make a 5 second test file:
//   ffmpeg -f lavfi -i testsrc=duration=5:size=640x360:rate=25 -f lavfi -i sine=duration=5 \
//     -c:v libx264 -pix_fmt yuv420p -c:a aac test.mp4
import { readFile, stat } from 'node:fs/promises'
import { basename } from 'node:path'
import { randomBytes } from 'node:crypto'

const BASE = 'https://napi.arvancloud.ir/vod/2.0'
const KEY = process.env.ARVAN_API_KEY
const [file, ...flags] = process.argv.slice(2)
if (!KEY || !file) {
  console.error('Usage: ARVAN_API_KEY=... node scripts/arvan-probe.mjs file.mp4 [--cleanup]')
  process.exit(1)
}
const cleanup = flags.includes('--cleanup')
const headers = { Authorization: `Apikey ${KEY.replace(/^apikey\s+/i, '')}`, Accept: 'application/json' }

const show = (label, status, body) => {
  const text = typeof body === 'string' ? body : JSON.stringify(body, null, 2)
  console.log(`\n### ${label}\nHTTP ${status}\n${text.replaceAll(KEY, '[KEY]').slice(0, 3500)}`)
}

async function call(label, method, path, body, extra = {}) {
  const res = await fetch(path.startsWith('http') ? path : BASE + path, {
    method,
    headers: { ...headers, ...(body ? { 'Content-Type': 'application/json' } : {}), ...extra },
    body: body ? JSON.stringify(body) : undefined,
  })
  const text = await res.text()
  let data = text
  try { data = JSON.parse(text) } catch { /* not JSON */ }
  show(label, res.status, data)
  return { res, data: data?.data ?? data }
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

// 1. Does the key work, and what is already there?
const list = await call('1. list channels (key check)', 'GET', '/channels')
if (!list.res.ok) process.exit(2)

// 2. A channel with a secure link.
const secureKey = randomBytes(12).toString('hex')
const channel = await call('2. create channel with secure link', 'POST', '/channels', {
  title: `msi-probe-${Date.now()}`,
  description: 'MSI API probe, safe to delete',
  secure_link_enabled: true,
  secure_link_key: secureKey,
  secure_link_with_ip: false,
})
if (!channel.res.ok) process.exit(3)
const channelId = channel.data.id

// 3. TUS upload.
const size = (await stat(file)).size
const b64 = (s) => Buffer.from(s).toString('base64')
const create = await fetch(`${BASE}/channels/${channelId}/files`, {
  method: 'POST',
  headers: { ...headers, 'Tus-Resumable': '1.0.0', 'Upload-Length': String(size),
    'Upload-Metadata': `filename ${b64(basename(file))},filetype ${b64('video/mp4')}` },
})
const location = create.headers.get('location')
show('3a. TUS create', create.status, `Location: ${location}\n${await create.text()}`)
if (!location) process.exit(4)
const patch = await fetch(location.startsWith('http') ? location : BASE + location, {
  method: 'PATCH',
  headers: { ...headers, 'Tus-Resumable': '1.0.0', 'Upload-Offset': '0', 'Content-Type': 'application/offset+octet-stream' },
  body: await readFile(file),
})
show('3b. TUS patch', patch.status, `Upload-Offset: ${patch.headers.get('upload-offset')}\n${await patch.text()}`)
const fileId = location.split('/').filter(Boolean).pop()

// 4. Make the video out of the uploaded file.
const created = await call('4. create video from file', 'POST', `/channels/${channelId}/videos`, {
  title: 'msi probe video', description: 'probe', convert_mode: 'auto', file_id: fileId,
})
if (!created.res.ok) process.exit(5)
const videoId = created.data.id

// 5. Poll the conversion; print each time the status changes.
let last = ''
let video
for (let i = 0; i < 60; i++) {
  const r = await fetch(`${BASE}/videos/${videoId}`, { headers })
  video = (await r.json()).data
  const now = `${video?.status} | available=${video?.available}`
  if (now !== last) { console.log(`\n5. [${new Date().toISOString()}] ${now}`); last = now }
  if (video?.available) break
  await sleep(10_000)
}
show('5. final video object', 200, video)

// 6. Links: plain, then signed.
const plain = video?.hls_playlist
const expire = Math.floor(Date.now() / 1000) + 600
const signed = await call('6a. video with secure_ip + secure_expire_time', 'GET',
  `/videos/${videoId}?secure_ip=203.0.113.7&secure_expire_time=${expire}`)
const signedHls = signed.data?.hls_playlist
const status = async (label, url) => {
  if (!url) return console.log(`\n### ${label}: no URL`)
  const r = await fetch(url)
  console.log(`\n### ${label}\nHTTP ${r.status}  ${url.replaceAll(secureKey, '[SECURE_KEY]')}`)
}
await status('6b. unsigned HLS (expect refusal)', plain)
await status('6c. signed HLS for the wrong IP (expect refusal from this computer)', signedHls)

if (cleanup) {
  await call('7. delete video', 'DELETE', `/videos/${videoId}`)
  await call('7. delete channel', 'DELETE', `/channels/${channelId}`)
} else {
  console.log(`\nLeft in your Arvan panel: channel ${channelId}, video ${videoId}. Re-run with --cleanup to remove next time.`)
}
