/* The app's Bar stamp (StampPainter.kt), and the two demonstrations that use it. Reference units: the photo's short side is 360. */
const P = 'Poppins,sans-serif', M = 'StampMono,monospace'
const F = {
  title: [600, 11, 14, P, '#fff'], body: [400, 8.5, 11, P, 'rgba(255,255,255,.9)'], data: [500, 8.5, 11, M, '#fff'],
  note: [500, 8.5, 11, P, '#fff'], meta: [500, 7.5, 10, M, 'rgba(255,255,255,.9)']
}

/* Times come from each photo's own public record. The cameras saved no position: places are looked up on OpenStreetMap. Notes are examples. */
export const STAMPS = {
  repair: { lines: [['title', 'Sector V, Kolkata, West Bengal'], ['body', '7MJCHCGJ+5W, Street Number 13, DN Block, Sector V, Kolkata, 700091'], ['data', 'Lat 22.575454°  Long 88.432257°'], ['body', 'Saturday, 12/02/2011, 2:44 pm GMT +05:30'], ['note', 'Road repair, tar laid']] },
  metro: { deg: 88, lines: [['title', 'Tapuriaghat, Kolkata, West Bengal'], ['body', '7MJCG9VX+GP, Barun Sengupta Metro Station, EM Bypass, Kolkata, 700105'], ['data', 'Lat 22.543801°  Long 88.399304°'], ['body', 'Saturday, 15/07/2017, 5:53 pm GMT +05:30'], ['note', 'Metro station, pillar work']] },
  campus: { lines: [['title', 'College Street, Kolkata, West Bengal'], ['body', '7MJCH9F7+X3, University of Calcutta, College Street Campus, Kolkata'], ['data', 'Lat 22.574945°  Long 88.362629°'], ['body', 'Monday, 30/08/2010, 2:08 pm GMT +05:30'], ['note', 'Heritage survey, street front']] },
  pier: { lines: [['title', 'Mukundapur, Kolkata, West Bengal'], ['body', '7MJCF9MV+V3, Satyajit Ray Metro Station, EM Bypass, Kolkata, 700075'], ['data', 'Lat 22.484678°  Long 88.392645°'], ['body', 'Thursday, 23/06/2016, 1:13 pm GMT +05:30'], ['note', 'Pier cap, height check']] }
}

const wrap = (x, t, w) => {
  const o = []
  let l = ''
  for (const s of t.split(' ')) {
    const n = l ? l + ' ' + s : s
    if (l && x.measureText(n).width > w) { o.push(l); l = s } else l = n
  }
  o.push(l)
  return o
}
const box = (x, a, b, w, h, r = 8) => { x.beginPath(); x.roundRect(a, b, w, h, r) }

function layout(x, s, W) {
  const outer = Math.min(W - 16, 560)
  let h = 28, tile = 0, L = []
  for (let i = 0; i < 5; i++) { // the map is as tall as the text, and the text wraps beside the map
    tile = s.map === false ? -4 : Math.min(h, outer * .28)
    const tw = outer - tile - 4 - 16
    L = []
    for (const [k, t] of s.lines) {
      const f = F[k]
      x.font = `${f[0]} ${f[1]}px ${f[3]}`
      wrap(x, t, k === 'title' ? tw - 22 : tw).forEach((l, j, a) => L.push([k, l, j === a.length - 1]))
    }
    const own = s.mark !== false && !(L.length && L[L.length - 1][0] === 'meta') // the app's mark shares the last line only with the readings
    h = Math.max(28, L.reduce((n, [k]) => n + F[k][2] + 1.5, -1.5) + 12 + (own ? 11.5 : 0))
  }
  return { outer, tile, h, L, x0: (W - outer) / 2 }
}

function flag(x, a, b) {
  x.save(); box(x, a, b, 15, 10, 1.5); x.clip()
  ;['#FF9933', '#fff', '#138808'].forEach((c, i) => { x.fillStyle = c; x.fillRect(a, b + i * 10 / 3, 15, 3.4) })
  x.strokeStyle = '#000080'; x.lineWidth = .5; x.beginPath(); x.arc(a + 7.5, b + 5, 1.2, 0, 7); x.stroke(); x.restore()
}

function bar(x, s, W, H, map) {
  const { outer, tile, h, L, x0 } = layout(x, s, W), y0 = H - 8 - h, cx = x0 + tile + 4, cw = outer - tile - 4
  x.textBaseline = 'alphabetic'
  if (tile > 0) {
    const a = x0 + tile / 2, b = y0 + h / 2, mw = map.height * tile / h
    x.save(); box(x, x0, y0, tile, h); x.clip()
    x.drawImage(map, (map.width - mw) / 2, 0, mw, map.height, x0, y0, tile, h)
    if (s.deg !== undefined) { // where the camera pointed
      const m = (s.deg - 90) * Math.PI / 180, r = tile * .44
      x.beginPath(); x.moveTo(a, b); x.arc(a, b, r, m - .5, m + .5); x.closePath()
      x.fillStyle = 'rgba(66,133,244,.4)'; x.fill(); x.strokeStyle = '#4285F4'; x.lineWidth = .7; x.stroke()
      x.fillStyle = 'rgba(255,255,255,.92)'; box(x, x0 + tile - 11, y0 + 3, 8, 13, 2.4); x.fill()
      x.fillStyle = '#E53935'; x.beginPath(); x.moveTo(x0 + tile - 7, y0 + 4.6); x.lineTo(x0 + tile - 5, y0 + 8.4); x.lineTo(x0 + tile - 9, y0 + 8.4); x.fill()
      x.fillStyle = '#16181a'; x.font = '600 5px ' + P; x.fillText('N', x0 + tile - 8.8, y0 + 14)
    }
    x.fillStyle = '#E53935'; x.beginPath(); x.arc(a, b - 6, 4.6, Math.PI * .85, Math.PI * .15); x.lineTo(a, b + 1.5); x.fill()
    x.fillStyle = '#fff'; x.beginPath(); x.arc(a, b - 6.4, 1.7, 0, 7); x.fill()
    x.font = '400 4.3px ' + P
    const cr = '© OpenStreetMap', w = x.measureText(cr).width + 6 // measured, so that the credit is never cut
    x.fillStyle = 'rgba(255,255,255,.8)'; x.fillRect(x0 + tile - w, y0 + h - 7, w, 7)
    x.fillStyle = '#333'; x.fillText(cr, x0 + tile - w + 1.5, y0 + h - 2.2); x.restore()
    x.strokeStyle = 'rgba(255,255,255,.14)'; x.lineWidth = 1; box(x, x0, y0, tile, h); x.stroke()
  }
  x.fillStyle = s.solid ? 'rgba(18,20,23,.9)' : 'rgba(18,20,23,.74)'; box(x, cx, y0, cw, h); x.fill()
  x.strokeStyle = 'rgba(255,255,255,.14)'; x.lineWidth = 1; x.stroke()
  let y = y0 + 6
  for (const [k, l, last] of L) {
    const f = F[k]
    x.font = `${f[0]} ${f[1]}px ${f[3]}`; x.fillStyle = f[4]; x.fillText(l, cx + 8, y + f[2] * .5 + f[1] * .35)
    if (k === 'title' && last && s.flag !== false) flag(x, cx + 8 + x.measureText(l).width + 5, y + 2)
    y += f[2] + 1.5
  }
  if (s.mark === false) return
  x.font = '500 6.5px ' + M; x.letterSpacing = '.6px'; x.fillStyle = 'rgba(255,255,255,.65)'
  x.fillText('GEOTAG', cx + cw - 8 - x.measureText('GEOTAG').width, y0 + h - 8); x.letterSpacing = '0px'
}

export const load = u => new Promise((y, n) => { const i = new Image(); i.onload = () => y(i); i.onerror = n; i.src = u })
export const fonts = () => Promise.all(['600 11px Poppins', '500 11px Poppins', '400 11px Poppins', '500 11px StampMono', '700 11px StampMono'].map(f => document.fonts.load(f)))

/** A photo, cropped to the ratio, with its stamp. */
export function photo(c, img, map, s, ratio, px) {
  const W = ratio >= 1 ? 360 * ratio : 360, H = ratio >= 1 ? 360 : 360 / ratio
  c.width = px; c.height = Math.round(px * H / W)
  const x = c.getContext('2d'), k = c.width / W
  let sx = 0, sy = 0, sw = img.width, sh = img.height
  if (sw / sh > ratio) { const n = sh * ratio; sx = (sw - n) / 2; sw = n } else { const n = sw / ratio; sy = (sh - n) / 2; sh = n }
  x.drawImage(img, sx, sy, sw, sh, 0, 0, c.width, c.height)
  if (s) { x.scale(k, k); bar(x, s, W, H, map) }
  return c
}

/** Only the stamp, for the opening drawing. W: how wide the photo is in stamp units. */
export function print(c, s, map, W, px) {
  let x = c.getContext('2d')
  const { outer, h } = layout(x, s, W), k = px / outer
  c.width = px; c.height = Math.ceil(h * k)
  x = c.getContext('2d'); x.scale(k, k); x.translate(-(W - outer) / 2, 0); bar(x, s, W, h + 8, map)
}

/** The time in Kolkata now, written the way the app writes it. */
export function now() {
  const p = Object.fromEntries(new Intl.DateTimeFormat('en-GB', { timeZone: 'Asia/Kolkata', weekday: 'long', day: '2-digit', month: '2-digit', year: 'numeric', hour: 'numeric', minute: '2-digit', hour12: true }).formatToParts(new Date()).map(v => [v.type, v.value]))
  return `${p.weekday}, ${p.day}/${p.month}/${p.year}, ${+p.hour || 12}:${p.minute} ${p.dayPeriod} GMT +05:30`
}

/* ---------- "set the stamp": switches with the names they have in the app ---------- */
export async function builder(form, canvas, base) {
  const [img, map] = await Promise.all([load(base + 'assets/photos/metro-plain.webp'), load(base + 'assets/photos/metro-map.webp'), fonts()])
  const [title, addr, co, date] = STAMPS.metro.lines
  const show = () => {
    const v = new FormData(form), note = String(v.get('note') || '').trim().slice(0, 60), l = []
    if (v.get('place')) l.push(title)
    if (v.get('address')) l.push(addr)
    if (v.get('coordinates')) l.push(co)
    if (v.get('date')) l.push(date)
    if (note) l.push(['note', note])
    const r = [v.get('accuracy') && '±4 m', v.get('direction') && '88° E'].filter(Boolean)
    if (r.length) l.push(['meta', r.join('  ·  ')])
    photo(canvas, img, map, { lines: l, flag: !!v.get('flag'), map: !!v.get('map'), mark: !!v.get('mark'), deg: v.get('direction') ? 88 : undefined }, 4 / 3, 1200)
  }
  form.addEventListener('input', show)
  show()
  canvas.classList.add('ready')
}

/* ---------- "change it": a real signature, with the app's method: SHA-256 of the picture, signed with the place and time by an ECDSA P-256 key ---------- */
const hex = b => [...new Uint8Array(b)].map(n => n.toString(16).padStart(2, '0')).join('')
export async function proof(root, base) {
  const S = crypto.subtle, c = root.querySelector('canvas'), x = c.getContext('2d', { willReadFrequently: true }), q = s => root.querySelector(s)
  const img = await load(base + 'assets/photos/repair-m.webp')
  c.width = 720; c.height = 480
  x.drawImage(img, 0, 0, 720, 480)
  // the pixels are kept here and never read back from the canvas: some browsers add noise to what they read
  const first = x.getImageData(0, 0, 720, 480), at = { lat: 22.575454, lon: 88.432257, time: '2011-02-12T14:44+05:30' }
  let px = new ImageData(new Uint8ClampedArray(first.data), 720, 480), is = { ...at }, turn = 0
  const algo = { name: 'ECDSA', namedCurve: 'P-256', hash: 'SHA-256' }
  const key = await S.generateKey(algo, false, ['sign', 'verify'])
  const hash = async () => hex(await S.digest('SHA-256', px.data))
  const claim = h => new TextEncoder().encode([h, is.lat.toFixed(6), is.lon.toFixed(6), is.time].join('|'))
  const signed = await hash(), sig = await S.sign(algo, key.privateKey, claim(signed))
  const id = hex(await S.digest('SHA-256', await S.exportKey('raw', key.publicKey))).slice(0, 16).toUpperCase().match(/.{4}/g).join(' ')
  async function check() {
    const mine = ++turn, h = await hash(), ok = await S.verify(algo, key.publicKey, sig, claim(h))
    if (mine !== turn) return // a newer change is already being checked
    const v = q('.verdict')
    v.classList.toggle('bad', !ok)
    q('.verdict strong').textContent = ok ? 'Not changed' : 'Changed'
    q('.verdict p').textContent = ok ? 'The picture, place and time are the same as when this page signed them.' : 'Someone edited, cropped or compressed this photo, or changed its place or time, after it was signed.'
    const put = (n, t, bad) => { const e = q(`[data-now="${n}"]`); e.textContent = t; e.classList.toggle('off', bad) }
    put('hash', h.slice(0, 12), h !== signed)
    put('place', is.lat.toFixed(6) + ', ' + is.lon.toFixed(6), is.lat !== at.lat)
    put('time', is.time.slice(0, 10) + ' ' + is.time.slice(11, 16), is.time !== at.time)
    root.dataset.ok = ok
    return ok
  }
  const paint = (a, b, r) => {
    for (let y = Math.max(0, b - r); y <= Math.min(479, b + r); y++) for (let u = Math.max(0, a - r); u <= Math.min(719, a + r); u++)
      if ((u - a) ** 2 + (y - b) ** 2 <= r * r) px.data.set([226, 73, 71, 255], (y * 720 + u) * 4)
    x.putImageData(px, 0, 0)
  }
  const act = {
    pixel: () => paint(560 + Math.floor(Math.random() * 60), 60 + Math.floor(Math.random() * 60), 0),
    place: () => { is.lat = +(is.lat + .01).toFixed(6) },
    time: () => { is.time = is.time.replace(/T\d\d/, t => 'T' + String((+t.slice(1) + 1) % 24).padStart(2, '0')) },
    chat: async () => {
      x.drawImage(await load(c.toDataURL('image/jpeg', .35)), 0, 0)
      px = x.getImageData(0, 0, 720, 480)
    },
    back: () => { px = new ImageData(new Uint8ClampedArray(first.data), 720, 480); is = { ...at }; x.putImageData(px, 0, 0) }
  }
  root.querySelectorAll('[data-do]').forEach(b => b.addEventListener('click', async () => { await act[b.dataset.do](); check() }))
  let down = false
  const draw = e => { const r = c.getBoundingClientRect(); paint(Math.round((e.clientX - r.left) / r.width * 720), Math.round((e.clientY - r.top) / r.height * 480), 7) }
  c.addEventListener('pointerdown', e => { down = true; c.setPointerCapture(e.pointerId); draw(e) })
  c.addEventListener('pointermove', e => { if (down) draw(e) })
  for (const n of ['pointerup', 'pointercancel']) c.addEventListener(n, () => { if (down) { down = false; check() } })
  q('[data-key]').textContent = 'Key ' + id
  q('[data-signed="hash"]').textContent = signed.slice(0, 12)
  await check()
  root.classList.add('ready')
}
