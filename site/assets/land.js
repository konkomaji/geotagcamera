/* The app's opening drawing (WelcomeArt.kt), for the website: a high-rise going up, and a survey crew on the land around it.
   Plain 3D maths and lines on a canvas. The drawing space is 360 x 470; view() says where that space sits in the page.
   strip: only the land and the power line, for the foot of the page. */
export function land(cv, { strip = false, still = false, view, onshot }) {
    const g = cv.getContext('2d')
    let V = { S: 1, D: 1, OX: 0, OY: 0, W: 360, H: 470 },
        yaw = 0,
        vel = 0,
        grab = null,
        t0 = 0,
        raf = 0,
        last = 0,
        snapAt = -1e4,
        shot = false,
        seen = false,
        paused = false
    const A0 = 0.42,
        ds = 9.9,
        eye = 0.58,
        F = 372,
        HY = 258,
        CX = 172
    /* at(): a world point given as it looks from the first view: across, distance, height */
    const at = (x, d, y = 0) => {
        const z = d - ds,
            c = Math.cos(A0),
            n = Math.sin(A0)
        return [x * c + z * n, y, z * c - x * n]
    }
    /* the building: a box [x0,x1] x [z0,z1]; faces 0:+x 1:-x 2:+z 3:-z */
    const x0 = 0.3,
        x1 = 2.2,
        z0 = -0.45,
        z1 = 1.0,
        NF = 12,
        GL = 6,
        fh = 0.33,
        TOP = NF * fh,
        seg = [],
        on = (f, u, y) => (f < 2 ? [f ? x0 : x1, y, z0 + (z1 - z0) * u] : [x0 + (x1 - x0) * u, y, f > 2 ? z0 : z1]),
        L = (fs, a, b, al, w, i) => seg.push([fs, a, b, al, w, 0.35 + i * 0.17])
    for (let i = 0; i < NF; i++)
        for (let f = 0; f < 4; f++) {
            const y = i * fh,
                Y = y + fh,
                n = f < 2 ? 4 : 5,
                gl = i < GL
            L([f], on(f, 0, Y), on(f, 1, Y), 0.95, 1.2, i + 0.6)
            L([f], on(f, 0, Y - 0.055), on(f, 1, Y - 0.055), 0.6, 1, i + 0.6)
            if (gl) {
                for (let k = 1; k < n * 2; k++) L([f], on(f, k / n / 2, y), on(f, k / n / 2, Y - 0.055), 0.38, 1, i + 1.6)
                L([f], on(f, 0, y + 0.1), on(f, 1, y + 0.1), 0.28, 1, i + 1.6)
                const p = ((i * 3 + f * 2) % (n * 2 - 1)) / (n * 2),
                    q = 0.5 / n
                L([f], on(f, p + q * 0.2, y + 0.13), on(f, p + q * 0.75, y + 0.25), 0.6, 1, i + 2.4)
                L([f], on(f, p + q * 0.45, y + 0.13), on(f, p + q * 0.9, y + 0.22), 0.6, 1, i + 2.4)
            } else for (let k = 1; k < n; k++) L([f], on(f, k / n, y), on(f, k / n, Y - 0.055), 0.8, 1.2, i)
            if (i === NF - 1) {
                for (let k = 0; k <= n * 2; k++) L([f], on(f, k / n / 2, TOP), on(f, k / n / 2, TOP + (k % 2 ? 0.1 : 0.24)), 0.7, 1, i + 1)
                L([f], on(f, 0, TOP + 0.1), on(f, 1, TOP + 0.1), 0.4, 1, i + 1.4)
            }
            if (i === NF - 2) for (let k = 0.5; k < n * 2; k++) L([f], on(f, k / n / 2, y), on(f, k / n / 2, Y - 0.055), 0.3, 1, i + 1)
        }
    for (let i = 0; i < NF; i++)
        [
            [0, 2, x1, z1],
            [0, 3, x1, z0],
            [1, 2, x0, z1],
            [1, 3, x0, z0],
        ].forEach(([a, b, x, z]) => L([a, b], [x, i * fh, z], [x, (i + 1) * fh, z], 1, 1.4, i))
    /* the pylons of the field side, one off the left edge, the rest walking away behind the building */
    const PY = strip
            ? [
                  [7, 8.4],
                  [2.6, 11.5],
                  [-2.6, 15.5],
                  [-8.6, 20.5],
                  [-15.5, 26.5],
              ]
            : [
                  [-4.6, 7.6],
                  [-2.75, 12.4],
                  [-1.75, 19],
                  [-0.9, 28],
              ],
        SPOT = at(-0.45, 6.4)
    const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v)),
        ease = (v) => 1 - Math.pow(1 - clamp(v), 4),
        mix = (a, b, p) => a + (b - a) * p,
        soft = (v) => {
            v = clamp(v)
            return v * v * (3 - 2 * v)
        },
        mid3 = (a, b, k) => a.map((v, i) => mix(v, b[i], k))
    let tone
    const colours = () => {
        const css = getComputedStyle(cv)
        tone = { ink: css.getPropertyValue('--fg'), ok: css.getPropertyValue('--dot'), paper: css.getPropertyValue('--bg') }
    }
    colours()
    let scrolled = 0,
        drawn = 0
    if (!still) addEventListener('scroll', () => (scrolled = performance.now()), { passive: true })
    function draw(t, now = 0) {
        const { ink, ok, paper } = tone,
            k0 = V.S * V.D
        g.setTransform(k0, 0, 0, k0, V.OX * k0, V.OY * k0)
        g.clearRect(-V.OX, -V.OY, V.W, V.H)
        g.lineCap = g.lineJoin = 'round'
        const sway = yaw * 0.5 + 0.05 * Math.sin(t * 0.22),
            A = A0 + sway,
            ca = Math.cos(A),
            sa = Math.sin(A),
            P = (p) => {
                const z = p[0] * sa + p[2] * ca + ds
                return z < 0.6 ? null : [CX + ((p[0] * ca - p[2] * sa) * F) / z, HY + ((eye - p[1]) * F) / z, z]
            }
        let bk = {}
        const put = (a, b, al, w) => {
                if (!a || !b) return
                const k = Math.round(clamp(al) * 14) + '|' + w
                ;(bk[k] || (bk[k] = [])).push(a, b)
            },
            flush = () => {
                g.strokeStyle = ink
                for (const k in bk) {
                    const [al, w] = k.split('|')
                    if (al === '0') continue
                    g.globalAlpha = al / 14
                    g.lineWidth = +w
                    g.beginPath()
                    const v = bk[k]
                    for (let i = 0; i < v.length; i += 2) {
                        g.moveTo(v[i][0], v[i][1])
                        g.lineTo(v[i + 1][0], v[i + 1][1])
                    }
                    g.stroke()
                }
                bk = {}
            }
        /* sun */ if (!strip) {
            const sx = 96 - sway * 70,
                sy = 128,
                sp = ease((t - 0.5) / 1.6)
            g.strokeStyle = ink
            g.lineWidth = 1
            g.globalAlpha = 0.45 * sp
            g.beginPath()
            g.arc(sx, sy, 30, -1.57, -1.57 + 6.283 * sp)
            g.stroke()
            for (let i = 0; i < 6; i++) {
                const y = 5 + i * 4.4,
                    h = Math.sqrt(900 - y * y) * sp
                g.globalAlpha = 0.3 * sp
                g.beginPath()
                g.moveTo(sx - h, sy + y)
                g.lineTo(sx + h, sy + y)
                g.stroke()
            }
        }
        /* ground: contour lines, hills far off, and a slow ring that leaves the surveyed place and crosses them */
        const land = (x, z) => {
                const d = Math.hypot(x, z),
                    far = clamp((d - 2.4) / 3) * clamp((Math.hypot(x - SPOT[0], z - SPOT[2]) - 1) / 3)
                return (
                    far * (0.1 * Math.sin(x * 0.8 + 1) + 0.09 * Math.sin(z * 0.9 - x * 0.4) + 0.04 * Math.sin(x * 2.1 + z * 1.3)) +
                    clamp((d - 8) / 9) * (0.5 + 0.55 * Math.sin(x * 0.33 + z * 0.12 + 1.2) + 0.2 * Math.sin(x * 0.8 - z * 0.3))
                )
            },
            ring = (t * 0.95) % 8.5
        for (let i = 0; i < 32; i++) {
            const d = 1.75 * Math.pow(1.088, i),
                b = ease(clamp((t - 0.3 - i * 0.022) / 1.3))
            if (!b) continue
            let q = null
            const x0 = -V.OX - 16,
                x1 = V.W - V.OX + 16,
                n0 = Math.max(44, Math.ceil((x1 - x0) / 11))
            for (let j = 0; j <= n0; j++) {
                const X = x0 + ((x1 - x0) * j) / n0
                if (Math.abs(X - CX) > b * Math.max(CX - x0, x1 - CX)) {
                    q = null
                    continue
                }
                const cx = ((X - CX) * d) / F,
                    cz = d - ds,
                    x = cx * ca + cz * sa,
                    z = -cx * sa + cz * ca,
                    e = Math.hypot(x - SPOT[0], z - SPOT[2]) - ring,
                    h = Math.exp(-e * e * 2.6) * (1 - ring / 8.5) * (t > 1.9 ? 1 : 0),
                    n = [CX + (cx * F) / d, HY + ((eye - land(x, z) * (d < 5 ? 0.4 : 1) - h * 0.06) * F) / d, d]
                put(q, n, 0.12 + 0.2 * Math.pow(1 - i / 32, 0.6) + h * 0.6, 1)
                q = n
            }
        }
        /* pylons and their wires */ {
            let prev = null
            PY.forEach(([x, d], i) => {
                if (V.clear && !i) return // the nearest pylon would stand in the headline
                const k = ease((t - 0.9 - i * 0.25) / 0.9),
                    b = at(x, d),
                    y = land(b[0], b[2]),
                    al = [0.7, 0.75, 0.5, 0.34, 0.28][i],
                    h = 3.1 * k,
                    q = (a, e, c = 0) => P([b[0] + a * Math.cos(A0), y + e, b[2] - a * Math.sin(A0) + c]),
                    wd = (e) => mix(0.36, 0.07, clamp(e / 2.2))
                if (!k) {
                    prev = null
                    return
                }
                for (const m of [-1, 1])
                    (put(q(m * 0.36, 0), q(m * wd(Math.min(h, 2.2)), Math.min(h, 2.2)), al, 1.2), h > 2.2 && put(q(m * 0.07, 2.2), q(0, h), al, 1.2))
                for (let e = 0; e < 2.1 && e < h; e += 0.42) {
                    const n = Math.min(e + 0.42, 2.2)
                    put(q(-wd(e), e), q(wd(n), n), al * 0.7, 1)
                    put(q(wd(e), e), q(-wd(n), n), al * 0.7, 1)
                }
                const tips = []
                ;[
                    [2.1, 0.62],
                    [2.5, 0.5],
                    [2.86, 0.36],
                ].forEach(([e, a]) => {
                    if (h < e) return
                    for (const m of [-1, 1]) {
                        put(q(0, e + 0.1), q(m * a, e), al, 1)
                        put(q(0, e - 0.04), q(m * a, e), al, 1)
                        const u = q(m * a, e - 0.13)
                        put(q(m * a, e), u, al, 1)
                        tips.push([m * a, e - 0.13])
                    }
                })
                const here3 = tips.map(([a, e]) => [b[0] + a * Math.cos(A0), y + e, b[2] - a * Math.sin(A0)])
                if (prev)
                    here3.forEach((e, j) => {
                        const s0 = prev[j]
                        if (!s0) return
                        const wk = ease((t - 1.7 - i * 0.2) / 0.9)
                        let o = null
                        for (let m = 0; m <= 10 * wk; m++) {
                            const v = m / 10,
                                p = mid3(s0, e, v)
                            p[1] -= 0.5 * v * (1 - v) * 1.6
                            const n = P(p)
                            put(o, n, al * 0.55, 1)
                            o = n
                        }
                    })
                prev = here3.length === 6 ? here3 : null
            })
        }
        flush()
        if (strip) return
        /* the building: hide what is behind it, then draw it */
        const cx = -ds * sa,
            cz = -ds * ca,
            vis = [cx > x1, cx < x0, cz > z1, cz < z0],
            up = clamp((t - 0.5) / (NF * 0.17 + 0.2)) * TOP
        g.globalAlpha = 1
        g.fillStyle = paper
        if (up > 0.02)
            vis.forEach((v, f) => {
                if (!v) return
                const p = [on(f, 0, 0), on(f, 1, 0), on(f, 1, up), on(f, 0, up)].map(P)
                if (p.some((e) => !e)) return
                g.beginPath()
                p.forEach((e, i) => (i ? g.lineTo(e[0], e[1]) : g.moveTo(e[0], e[1])))
                g.fill()
            })
        for (const [fs, a, b, al, w, s0] of seg) {
            const k = clamp((t - s0) / 0.45)
            if (!k) continue
            const fr = fs.some((f) => vis[f])
            if (!fr && a[1] < GL * fh - 0.06) continue
            const p = P(a),
                q = P(b)
            if (p && q) put(p, k < 1 ? [mix(p[0], q[0], k), mix(p[1], q[1], k), 0] : q, fr ? al : al * 0.26, w)
        }
        /* site hoist on the left face */ {
            const k = ease((t - 2) / 0.8),
                hx = x0 + 0.32,
                z = z0 - 0.1,
                q = 0.085,
                y = 0.12 + 3.2 * (0.5 - 0.5 * Math.cos(t * 0.33))
            if (k) {
                for (const m of [-q, q]) put(P([hx + m, 0, z]), P([hx + m, TOP * k, z]), 0.7, 1)
                for (let e = 0; e < TOP * k; e += 0.16) put(P([hx - q, e, z]), P([hx + q, Math.min(e + 0.16, TOP), z]), 0.4, 1)
                flush()
                const c = [
                    [-0.13, 0],
                    [0.13, 0],
                    [0.13, 0.26],
                    [-0.13, 0.26],
                ].map(([a, e]) => P([hx + a, y + e, z - 0.06]))
                g.globalAlpha = k
                g.beginPath()
                c.forEach((e, i) => (i ? g.lineTo(e[0], e[1]) : g.moveTo(e[0], e[1])))
                g.closePath()
                g.fillStyle = ink
                g.fill()
            }
        }
        /* builders on the open floors */ {
            const k = clamp((t - 2.3) / 0.6)
            ;[
                [0.75, TOP, -0.3, 0],
                [1.5, TOP, -0.2, 1],
                [1.15, TOP - 3 * fh, -0.36, 2],
                [1.85, TOP - 2 * fh, -0.34, 3],
            ].forEach(([x, y, z, i]) => {
                const u = x + (i === 2 ? 0.16 * Math.sin(t * 0.4) : 0),
                    a = 0.05 * Math.sin(t * 1.3 + i * 2)
                put(P([u, y, z]), P([u, y + 0.15, z]), k, 2.4)
                put(P([u, y + 0.14, z]), P([u + (i % 2 ? -0.09 : 0.09), y + 0.15 + a, z]), k, 1.3)
                put(P([u, y + 0.215, z]), P([u, y + 0.22, z]), k, 4.4)
            })
        }
        /* tower crane: lifts a panel from the ground, swings it over the top floor, sets it down */ {
            const k = ease((t - 1.1) / 1.3)
            if (k > 0) {
                const M = at(2.85, 10.3),
                    h = 4.95 * k,
                    c = (t * 0.06 + 0.2) % 1,
                    to = Math.atan2((z0 + z1) / 2 - M[2], (x0 + x1) / 2 - M[0]),
                    sl = to + 1.05 * (1 - soft((c - 0.36) / 0.16) + soft((c - 0.68) / 0.16)),
                    lift = c < 0.36 ? soft(c / 0.34) : c < 0.84 ? 1 : 1 - soft((c - 0.84) / 0.16),
                    dip = 0.3 * (soft((c - 0.53) / 0.07) - soft((c - 0.63) / 0.05)),
                    jx = Math.cos(sl),
                    jz = Math.sin(sl),
                    q = 0.1
                for (let y = 0; y < h - 0.01; y += 0.32)
                    for (const [a, b] of [
                        [
                            [-q, -q],
                            [q, -q],
                        ],
                        [
                            [q, -q],
                            [q, q],
                        ],
                        [
                            [q, q],
                            [-q, q],
                        ],
                        [
                            [-q, q],
                            [-q, -q],
                        ],
                    ]) {
                        const n = Math.min(h, y + 0.32)
                        put(P([M[0] + a[0], y, M[2] + a[1]]), P([M[0] + a[0], n, M[2] + a[1]]), 0.75, 1)
                        put(P([M[0] + a[0], y, M[2] + a[1]]), P([M[0] + b[0], n, M[2] + b[1]]), 0.35, 1)
                    }
                const J = (e, y) => P([M[0] + jx * e * k, y, M[2] + jz * e * k]),
                    R = 2.75
                put(J(-0.9, h), J(R, h), 0.95, 1.3)
                put(J(-0.4, h + 0.2), J(R, h + 0.06), 0.7, 1)
                put(J(-0.9, h), J(0, h + 0.6), 0.6, 1)
                put(J(0, h + 0.6), J(R * 0.7, h + 0.12), 0.6, 1)
                put(J(0, h), J(0, h + 0.6), 0.8, 1)
                for (let e = 0; e < R - 0.1; e += 0.275) {
                    put(J(e, h), J(e + 0.135, h + 0.17 - (0.05 * e) / R), 0.45, 1)
                    put(J(e + 0.135, h + 0.17 - (0.05 * e) / R), J(e + 0.275, h), 0.45, 1)
                }
                for (const e of [0, 0.16]) put(J(-0.9, h - e), J(-0.62, h - e), 0.9, 1.3)
                const hook = 1.85,
                    sw = 0.03 * Math.sin(t * 1.5),
                    by = mix(0.3, TOP + 0.5, lift) - dip,
                    B = [M[0] + jx * hook + sw, by, M[2] + jz * hook]
                if (t > 2.4) put(J(hook, h), P([B[0], by + 0.24, B[2]]), 0.8, 1)
                if (c < 0.62 && t > 2.4) {
                    const e = 0.36,
                        s1 = [B[0] - e * ca, B[2] + e * sa],
                        s2 = [B[0] + e * ca, B[2] - e * sa],
                        v = (s0, y) => P([s0[0], by + y, s0[1]])
                    put(P([B[0], by + 0.24, B[2]]), v(s1, 0), 0.8, 1)
                    put(P([B[0], by + 0.24, B[2]]), v(s2, 0), 0.8, 1)
                    put(v(s1, 0), v(s2, 0), 1, 1.5)
                    put(v(s1, -0.16), v(s2, -0.16), 1, 1.5)
                    put(v(s1, 0), v(s1, -0.16), 1, 1.3)
                    put(v(s2, 0), v(s2, -0.16), 1, 1.3)
                }
            }
        }
        flush()
        /* the crew on the ground: outlined figures, solid against the lines behind */
        const man = (x, d, o, t1) => {
            const k = ease((t - t1) / 0.7),
                b = P(at(x, d))
            if (!k || !b) return
            const u = (0.72 * F) / b[2],
                X = b[0],
                Y = b[1],
                m = o.flip ? -1 : 1,
                q = (a, e) => [X + a * u * m, Y - e * u]
            g.globalAlpha = k
            const tube = (p, w) => {
                const line = () => {
                    g.beginPath()
                    p.forEach((e, i) => {
                        const c = q(...e)
                        i ? g.lineTo(...c) : g.moveTo(...c)
                    })
                    g.stroke()
                }
                g.strokeStyle = ink
                g.lineWidth = w + 2.4
                line()
                g.strokeStyle = paper
                g.lineWidth = w
                line()
            }
            const shape = (p, w = 1.4) => {
                g.beginPath()
                p.forEach((e, i) => {
                    const c = q(...e)
                    i ? g.lineTo(...c) : g.moveTo(...c)
                })
                g.closePath()
                g.fillStyle = paper
                g.fill()
                g.strokeStyle = ink
                g.lineWidth = w
                g.stroke()
            }
            const w = u * 0.062,
                by = o.kneel ? -0.2 : 0
            if (o.back) tube(o.back, w * 0.85)
            tube(o.legs[0], w)
            tube(o.legs[1], w)
            shape([
                [-0.1, 0.8 + by],
                [0.09, 0.8 + by],
                [0.085, 0.46 + by],
                [-0.085, 0.46 + by],
            ])
            g.strokeStyle = ink
            g.lineWidth = 1
            for (const e of [-0.045, 0.045]) {
                g.beginPath()
                g.moveTo(...q(e, 0.79 + by))
                g.lineTo(...q(e, 0.5 + by))
                g.stroke()
            }
            g.beginPath()
            g.moveTo(...q(-0.085, 0.6 + by))
            g.lineTo(...q(0.085, 0.6 + by))
            g.stroke()
            const hy = 0.905 + by,
                hr = 0.068 * u,
                hc = q(0.015, hy)
            g.beginPath()
            g.arc(...hc, hr, 0, 7)
            g.fillStyle = paper
            g.fill()
            g.lineWidth = 1.4
            g.stroke()
            const cap = q(0.015, hy + 0.012)
            g.beginPath()
            g.arc(...cap, hr * 1.22, Math.PI, 0)
            g.closePath()
            g.fillStyle = ink
            g.fill()
            g.lineWidth = 2
            g.beginPath()
            g.moveTo(cap[0] - hr * (1.3 + (m < 0 ? 0.45 : 0)), cap[1])
            g.lineTo(cap[0] + hr * (1.3 + (m > 0 ? 0.45 : 0)), cap[1])
            g.stroke()
            tube(o.arm, w * 0.85)
            o.extra && o.extra(q)
        }
        const line = (w, ...p) => {
                g.strokeStyle = ink
                g.lineWidth = w
                g.beginPath()
                p.forEach((e, i) => (i ? g.lineTo(e[0], e[1]) : g.moveTo(e[0], e[1])))
                g.stroke()
            },
            st = [
                [
                    [-0.04, 0.48],
                    [-0.07, 0.25],
                    [-0.09, 0],
                ],
                [
                    [0.04, 0.48],
                    [0.07, 0.25],
                    [0.08, 0],
                ],
            ]
        /* survey: the pole stands on the place, the instrument looks at it */
        const prism = P([SPOT[0], 0.8, SPOT[2]]),
            foot = P(SPOT)
        let lens = null
        man(
            -0.66,
            6.4,
            {
                legs: st,
                back: [
                    [0.05, 0.74],
                    [0.16, 0.62],
                    [0.29, 0.62],
                ],
                arm: [
                    [-0.02, 0.74],
                    [0.13, 0.7],
                    [0.29, 0.8],
                ],
                extra: () => {
                    line(1.8, foot, prism)
                    g.fillStyle = paper
                    g.beginPath()
                    g.arc(prism[0], prism[1], 3.4, 0, 7)
                    g.fill()
                    g.lineWidth = 1.4
                    g.stroke()
                    g.beginPath()
                    g.arc(prism[0], prism[1], 1, 0, 7)
                    g.stroke()
                },
            },
            1.7,
        )
        man(
            -1.5,
            5,
            {
                legs: st,
                arm: [
                    [-0.02, 0.74],
                    [0.12, 0.62],
                    [0.25, 0.76],
                ],
                extra: (q) => {
                    const c = q(0.33, 0.74)
                    for (const e of [0.16, 0.34, 0.52]) line(1.6, c, q(e, 0))
                    line(1, q(0.255, 0.33), q(0.415, 0.33))
                    const a = q(0.265, 0.92),
                        b = q(0.395, 0.76)
                    g.fillStyle = paper
                    g.lineWidth = 1.5
                    g.beginPath()
                    g.roundRect(a[0], a[1], b[0] - a[0], b[1] - a[1], 2)
                    g.fill()
                    g.stroke()
                    lens = q(0.42, 0.85)
                    line(3, q(0.395, 0.85), lens)
                },
            },
            1.4,
        )
        if (lens && t > 2.4) {
            g.globalAlpha = 0.75 * clamp((t - 2.4) / 0.5)
            g.setLineDash([3, 4])
            g.lineDashOffset = -t * 9
            line(1, lens, [prism[0] - 4, prism[1]])
            g.setLineDash([])
        }
        /* construction: one worker finishes a beam, the engineer takes the photo */
        {
            const rx = 0.5 + 0.17 * Math.sin(t * 1.3)
            man(
                0.5,
                4.75,
                {
                    kneel: 1,
                    legs: [
                        [
                            [-0.04, 0.3],
                            [-0.02, 0.06],
                            [-0.24, 0.02],
                        ],
                        [
                            [0.04, 0.3],
                            [0.2, 0.26],
                            [0.19, 0],
                        ],
                    ],
                    arm: [
                        [0, 0.55],
                        [0.16, 0.4],
                        [rx - 0.14, 0.44],
                    ],
                    extra: (q) => {
                        const e = q(rx - 0.14, 0.44),
                            z = q(rx, 0.29)
                        line(1.8, e, z)
                        line(4.5, [z[0] - 3.5, z[1]], [z[0] + 3.5, z[1]])
                        const b = q(0.28, 0.25),
                            d = q(0.98, 0.12)
                        g.lineWidth = 1.4
                        g.fillStyle = paper
                        g.beginPath()
                        g.rect(b[0], b[1], d[0] - b[0], d[1] - b[1])
                        g.fill()
                        g.stroke()
                        const sx = (d[0] - b[0]) / 5
                        for (let i = 0; i < 5; i++) line(1, [b[0] + i * sx, i % 2 ? b[1] : d[1]], [b[0] + (i + 1) * sx, i % 2 ? d[1] : b[1]])
                        for (const v of [0.36, 0.9]) {
                            const c = q(v, 0.12),
                                h = q(v, 0)
                            line(1, [h[0] - 4, h[1]], c, [h[0] + 4, h[1]])
                        }
                    },
                },
                1.7,
            )
        }
        man(
            1.68,
            5,
            {
                flip: 1,
                legs: st,
                back: [
                    [0.05, 0.74],
                    [0.2, 0.7],
                    [0.31, 0.84],
                ],
                arm: [
                    [-0.02, 0.74],
                    [0.13, 0.64],
                    [0.3, 0.82],
                ],
                extra: (q) => {
                    g.fillStyle = paper
                    g.strokeStyle = ink
                    g.lineWidth = 1.5
                    const a = q(0.285, 1.0)
                    g.beginPath()
                    g.roundRect(a[0] - 8, a[1], 8, 14, 2)
                    g.fill()
                    g.stroke()
                    g.fillStyle = ok
                    g.beginPath()
                    g.arc(a[0] - 4, a[1] + 5, 1.7, 0, 7)
                    g.fill()
                },
            },
            1.55,
        )
        /* the launch mark opens into the viewfinder; its green dot becomes the place */
        const p = ease((t - 0.15) / 1.05),
            sn = t > 2.9 ? Math.sin(clamp((t - 2.9) / 0.3) * Math.PI) * 5 : 0,
            sq = Math.sin(clamp((now - snapAt) / 460) * Math.PI) * 12 + sn,
            fx0 = mix(155, 24, p) + sq,
            fx1 = mix(205, 336, p) - sq,
            fy0 = mix(316, 58, p) + sq,
            fy1 = mix(366, 402, p) - sq,
            rr = mix(16, 22, p),
            arm = mix(12, 20, p)
        g.strokeStyle = ink
        g.globalAlpha = 1
        g.lineWidth = mix(4.5, 2.5, p)
        g.beginPath()
        for (const [ax, ay, dx, dy] of [
            [fx0, fy0, 1, 1],
            [fx1, fy0, -1, 1],
            [fx1, fy1, -1, -1],
            [fx0, fy1, 1, -1],
        ]) {
            g.moveTo(ax, ay + dy * (rr + arm))
            g.lineTo(ax, ay + dy * rr)
            g.quadraticCurveTo(ax, ay, ax + dx * rr, ay)
            g.lineTo(ax + dx * (rr + arm), ay)
        }
        g.stroke()
        const m = ease((t - 0.5) / 1.3),
            px = mix(180, foot ? foot[0] : 180, m),
            py = mix(341, foot ? foot[1] : 341, m)
        g.globalAlpha = 1
        g.fillStyle = ok
        g.beginPath()
        g.arc(px, py, mix(7.5, 4.5, m), 0, 7)
        g.fill()
    }
    const LAST = 9 // the still picture, for people who asked for less movement
    function size() {
        const b = cv.getBoundingClientRect()
        if (!b.width) return
        const D = Math.min(1.5, devicePixelRatio || 1),
            p = view(b.width, b.height)
        cv.width = Math.round(b.width * D)
        cv.height = Math.round(b.height * D)
        V = { ...p, D, W: b.width / p.S, H: b.height / p.S }
        draw(still ? LAST : t0)
    }
    function tick(n) {
        const dt = Math.min(0.05, (n - last) / 1000)
        last = n
        t0 += t0 < 4 ? dt * 1.9 : dt
        if (grab === null) {
            yaw += vel
            vel *= 0.94
            yaw *= 1 - dt * 0.35
        }
        // once the picture stands, 30 frames a second are enough, and none while the page scrolls
        const calm = t0 > 5 && grab === null && Math.abs(vel) < 0.0004 && n - snapAt > 500
        if (!calm || (n - drawn > 30 && n - scrolled > 140)) {
            draw(t0, n)
            drawn = n
        }
        if (!shot && t0 > 3.02) {
            shot = true
            onshot && onshot()
        }
        raf = requestAnimationFrame(tick)
    }
    function run() {
        const go = seen && !paused && !still && !document.hidden
        if (go && !raf) {
            last = performance.now()
            raf = requestAnimationFrame(tick)
        }
        if (!go && raf) {
            cancelAnimationFrame(raf)
            raf = 0
        }
    }
    if (!strip) {
        cv.addEventListener('pointerdown', (e) => {
            cv.setPointerCapture(e.pointerId)
            grab = e.clientX
            vel = 0
        })
        cv.addEventListener('pointermove', (e) => {
            if (grab === null) return
            vel = ((e.clientX - grab) * 0.0045) / V.S
            yaw += vel
            grab = e.clientX
            if (!raf) draw(still ? LAST : t0)
        })
        for (const n of ['pointerup', 'pointercancel'])
            cv.addEventListener(n, () => {
                grab = null
            })
    }
    new ResizeObserver(size).observe(cv)
    new MutationObserver(() => {
        colours()
        if (!raf) draw(still ? LAST : t0)
    }).observe(document.documentElement, { attributeFilter: ['data-tone'] })
    new IntersectionObserver((e) => {
        seen = e[0].isIntersecting
        run()
    }).observe(cv)
    document.addEventListener('visibilitychange', run)
    size()
    if (still && onshot) onshot()
    return {
        pause(on) {
            paused = on
            run()
        },
        snap() {
            snapAt = performance.now()
        },
    }
}
