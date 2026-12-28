package com.geotagcamera.geotagginglocationonphoto.ui.onboarding

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** When the drawing's frame has closed and the stamp may print, in seconds. */
private const val SHOT_AT = 3.02f

/**
 * One site with both kinds of work: a high-rise going up, and a survey crew on the land around
 * it. A finger turns it. Plain 3D maths and lines, no library and no picture file; the approved
 * original is docs/design-1.4.7/prototype.html.
 */
@Composable
internal fun WelcomeArt(ink: Color, paper: Color, calm: Boolean, onShot: () -> Unit, modifier: Modifier = Modifier) {
    val art = remember { SiteDrawing() }
    var time by remember { mutableFloatStateOf(0f) }
    var yaw by remember { mutableFloatStateOf(0f) }
    val motion = remember { FloatArray(2) } // speed of the turn; 1 = a finger holds it
    val currentOnShot by rememberUpdatedState(onShot)
    LaunchedEffect(calm) {
        // "Remove animations" or the battery saver: the finished picture stands still.
        if (calm || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            time = 9f
            currentOnShot()
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            val before = time
            time += dt
            if (before <= SHOT_AT && time > SHOT_AT) currentOnShot()
            if (motion[1] == 0f) {
                yaw = (yaw + motion[0]) * (1 - dt * 0.35f)
                motion[0] *= 0.94f
            }
        }
    }
    val text = tr("A line drawing of a high-rise under construction and a survey crew on the land around it. One worker takes a photo.")
    Canvas(
        modifier
            .aspectRatio(SiteDrawing.W / SiteDrawing.H)
            .semantics { contentDescription = text }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { motion[1] = 1f; motion[0] = 0f },
                    onDragEnd = { motion[1] = 0f },
                    onDragCancel = { motion[1] = 0f }
                ) { change, dx ->
                    change.consume()
                    motion[0] = dx / density * 0.0045f
                    yaw += motion[0]
                }
            }
    ) {
        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            c.save()
            c.scale(size.width / SiteDrawing.W, size.height / SiteDrawing.H)
            art.draw(c, time, yaw, ink.toArgb(), paper.toArgb(), ProofColors.Verified.toArgb())
            c.restore()
        }
    }
}

private fun clamp(v: Float, a: Float = 0f, b: Float = 1f) = v.coerceIn(a, b)
private fun ease(v: Float) = 1 - (1 - clamp(v)).pow(4)
private fun mix(a: Float, b: Float, p: Float) = a + (b - a) * p
private fun soft(v: Float) = clamp(v).let { it * it * (3 - 2 * it) }

/** Draws in a space of 360 x 470 units. World units: one floor is [FH] high. */
private class SiteDrawing {
    companion object {
        const val W = 360f
        const val H = 470f
        private const val A0 = 0.42f
        private const val DS = 9.9f
        private const val EYE = 0.58f
        private const val F = 372f
        private const val HY = 258f
        private const val CX = 172f
        private const val X0 = 0.3f
        private const val X1 = 2.2f
        private const val Z0 = -0.45f
        private const val Z1 = 1f
        private const val FLOORS = 12
        private const val GLASS = 6
        private const val FH = 0.33f
        private const val TOP = FLOORS * FH
        private const val STEPS = 14
        /** Line widths; a line belongs to one width and one of [STEPS] strengths, so one call draws many. */
        private val WIDTHS = floatArrayOf(1f, 1.2f, 1.3f, 1.4f, 1.5f, 2.4f, 4.4f)
    }

    /** A point on the page; [z] is its distance. */
    private class Pt(val x: Float, val y: Float, val z: Float = 0f)
    private class Vec(val x: Float, val y: Float, val z: Float)
    private class Seg(val f1: Int, val f2: Int, val a: Vec, val b: Vec, val alpha: Float, val width: Int, val start: Float)

    private val segs = ArrayList<Seg>()
    private val spot = at(-0.45f, 6.4f)
    /** The power line, walking away behind the building. */
    private val pylons = listOf(at(-4.6f, 7.6f), at(-2.75f, 12.4f), at(-1.75f, 19f), at(-0.9f, 28f))

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val lines = Array(WIDTHS.size * (STEPS + 1)) { FloatArray(256) }
    private val counts = IntArray(lines.size)

    private lateinit var canvas: Canvas
    private var ink = 0
    private var paper = 0
    private var ca = 1f
    private var sa = 0f

    /** A world point given as it looks from the first view: across, distance, height. */
    private fun at(x: Float, d: Float, y: Float = 0f): Vec {
        val z = d - DS
        val c = cos(A0)
        val n = sin(A0)
        return Vec(x * c + z * n, y, z * c - x * n)
    }

    /** A point on a wall. Walls: 0 = +x, 1 = -x, 2 = +z, 3 = -z. */
    private fun wall(f: Int, u: Float, y: Float) =
        if (f < 2) Vec(if (f == 1) X0 else X1, y, Z0 + (Z1 - Z0) * u) else Vec(X0 + (X1 - X0) * u, y, if (f > 2) Z0 else Z1)

    init {
        fun add(f: Int, a: Vec, b: Vec, alpha: Float, width: Int, i: Float, f2: Int = -1) { segs += Seg(f, f2, a, b, alpha, width, 0.35f + i * 0.17f) }
        for (i in 0 until FLOORS) for (f in 0..3) {
            val y = i * FH
            val top = y + FH
            val n = if (f < 2) 4 else 5
            add(f, wall(f, 0f, top), wall(f, 1f, top), 0.95f, 1, i + 0.6f)
            add(f, wall(f, 0f, top - 0.055f), wall(f, 1f, top - 0.055f), 0.6f, 0, i + 0.6f)
            if (i < GLASS) {
                for (k in 1 until n * 2) add(f, wall(f, k / (n * 2f), y), wall(f, k / (n * 2f), top - 0.055f), 0.38f, 0, i + 1.6f)
                add(f, wall(f, 0f, y + 0.1f), wall(f, 1f, y + 0.1f), 0.28f, 0, i + 1.6f)
                val p = (i * 3 + f * 2) % (n * 2 - 1) / (n * 2f)
                val q = 0.5f / n
                add(f, wall(f, p + q * 0.2f, y + 0.13f), wall(f, p + q * 0.75f, y + 0.25f), 0.6f, 0, i + 2.4f)
                add(f, wall(f, p + q * 0.45f, y + 0.13f), wall(f, p + q * 0.9f, y + 0.22f), 0.6f, 0, i + 2.4f)
            } else for (k in 1 until n) add(f, wall(f, k / n.toFloat(), y), wall(f, k / n.toFloat(), top - 0.055f), 0.8f, 1, i.toFloat())
            if (i == FLOORS - 1) {
                for (k in 0..n * 2) add(f, wall(f, k / (n * 2f), TOP), wall(f, k / (n * 2f), TOP + if (k % 2 == 1) 0.1f else 0.24f), 0.7f, 0, i + 1f)
                add(f, wall(f, 0f, TOP + 0.1f), wall(f, 1f, TOP + 0.1f), 0.4f, 0, i + 1.4f)
            }
            if (i == FLOORS - 2) for (k in 0 until n * 2) add(f, wall(f, (k + 0.5f) / (n * 2), y), wall(f, (k + 0.5f) / (n * 2), top - 0.055f), 0.3f, 0, i + 1f)
        }
        for (i in 0 until FLOORS) for ((f, x, z) in listOf(Triple(0 to 2, X1, Z1), Triple(0 to 3, X1, Z0), Triple(1 to 2, X0, Z1), Triple(1 to 3, X0, Z0))) {
            add(f.first, Vec(x, i * FH, z), Vec(x, (i + 1) * FH, z), 1f, 3, i.toFloat(), f.second)
        }
    }

    private fun view(x: Float, y: Float, z: Float): Pt? {
        val d = z * ca + x * sa + DS
        return if (d < 0.6f) null else Pt(CX + (x * ca - z * sa) * F / d, HY + (EYE - y) * F / d, d)
    }
    private fun view(v: Vec) = view(v.x, v.y, v.z)

    private fun put(a: Pt?, b: Pt?, alpha: Float, width: Int) {
        if (a == null || b == null) return
        val k = width * (STEPS + 1) + (clamp(alpha) * STEPS + 0.5f).toInt()
        if (k % (STEPS + 1) == 0) return
        val n = counts[k]
        if (n + 4 > lines[k].size) lines[k] = lines[k].copyOf(lines[k].size * 2)
        lines[k][n] = a.x; lines[k][n + 1] = a.y; lines[k][n + 2] = b.x; lines[k][n + 3] = b.y
        counts[k] = n + 4
    }

    private fun flush() {
        for (k in lines.indices) if (counts[k] > 0) {
            pen(WIDTHS[k / (STEPS + 1)], k % (STEPS + 1) / STEPS.toFloat())
            canvas.drawLines(lines[k], 0, counts[k], stroke)
            counts[k] = 0
        }
    }

    private fun pen(width: Float, alpha: Float = 1f, color: Int = ink): Paint {
        stroke.color = color
        stroke.strokeWidth = width
        stroke.alpha = (clamp(alpha) * 255).toInt()
        return stroke
    }
    private fun solid(color: Int, alpha: Float = 1f): Paint {
        fill.color = color
        fill.alpha = (clamp(alpha) * 255).toInt()
        return fill
    }
    private fun trace(points: List<Pt>, close: Boolean = false): Path {
        path.rewind()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        if (close) path.close()
        return path
    }
    private fun line(width: Float, vararg points: Pt) { canvas.drawPath(trace(points.asList()), pen(width)) }

    private fun land(x: Float, z: Float): Float {
        val d = hypot(x, z)
        val far = clamp((d - 2.4f) / 3) * clamp((hypot(x - spot.x, z - spot.z) - 1) / 3)
        return far * (0.1f * sin(x * 0.8f + 1) + 0.09f * sin(z * 0.9f - x * 0.4f) + 0.04f * sin(x * 2.1f + z * 1.3f)) +
            clamp((d - 8) / 9) * (0.5f + 0.55f * sin(x * 0.33f + z * 0.12f + 1.2f) + 0.2f * sin(x * 0.8f - z * 0.3f))
    }

    fun draw(c: Canvas, t: Float, yaw: Float, ink: Int, paper: Int, green: Int) {
        canvas = c
        this.ink = ink
        this.paper = paper
        val sway = yaw * 0.5f + 0.05f * sin(t * 0.22f)
        ca = cos(A0 + sway)
        sa = sin(A0 + sway)
        sun(t, sway)
        ground(t)
        powerLine(t)
        flush()
        building(t)
        hoist(t)
        builders(t)
        crane(t)
        flush()
        crew(t, green)
        frame(t, green)
    }

    private fun sun(t: Float, sway: Float) {
        val x = 96 - sway * 70
        val y = 128f
        val k = ease((t - 0.5f) / 1.6f)
        canvas.drawArc(x - 30, y - 30, x + 30, y + 30, -90f, 360 * k, false, pen(1f, 0.45f * k))
        for (i in 0 until 6) {
            val dy = 5 + i * 4.4f
            val half = sqrt(900 - dy * dy) * k
            canvas.drawLine(x - half, y + dy, x + half, y + dy, pen(1f, 0.3f * k))
        }
    }

    /** Contour lines, hills far off, and a slow ring that leaves the surveyed place and crosses them. */
    private fun ground(t: Float) {
        val ring = (t * 0.95f) % 8.5f
        val ringOn = if (t > 1.9f) 1 - ring / 8.5f else 0f
        for (i in 0 until 32) {
            val d = 1.75f * 1.088f.pow(i)
            val b = ease((t - 0.3f - i * 0.022f) / 1.3f)
            if (b == 0f) continue
            val w = (W / 2 + 16) * d / F
            val base = 0.12f + 0.2f * (1 - i / 32f).pow(0.6f)
            var q: Pt? = null
            for (j in 0..44) {
                val u = j / 44f * 2 - 1
                if (abs(u) > b) { q = null; continue }
                val cx = u * w
                val cz = d - DS
                val x = cx * ca + cz * sa
                val z = -cx * sa + cz * ca
                val e = hypot(x - spot.x, z - spot.z) - ring
                val h = exp(-e * e * 2.6f) * ringOn
                val n = Pt(CX + cx * F / d, HY + (EYE - land(x, z) * (if (d < 5) 0.4f else 1f) - h * 0.06f) * F / d)
                put(q, n, base + h * 0.6f, 0)
                q = n
            }
        }
    }

    private fun powerLine(t: Float) {
        var before: List<Vec>? = null
        pylons.forEachIndexed { i, b ->
            val k = ease((t - 0.9f - i * 0.25f) / 0.9f)
            if (k == 0f) { before = null; return@forEachIndexed }
            val y = land(b.x, b.z)
            val alpha = floatArrayOf(0.7f, 0.75f, 0.5f, 0.34f)[i]
            val h = 3.1f * k
            fun world(a: Float, e: Float) = Vec(b.x + a * cos(A0), y + e, b.z - a * sin(A0))
            fun q(a: Float, e: Float) = view(world(a, e))
            fun half(e: Float) = mix(0.36f, 0.07f, clamp(e / 2.2f))
            for (m in intArrayOf(-1, 1)) {
                put(q(m * 0.36f, 0f), q(m * half(minOf(h, 2.2f)), minOf(h, 2.2f)), alpha, 1)
                if (h > 2.2f) put(q(m * 0.07f, 2.2f), q(0f, h), alpha, 1)
            }
            var e = 0f
            while (e < 2.1f && e < h) {
                val n = minOf(e + 0.42f, 2.2f)
                put(q(-half(e), e), q(half(n), n), alpha * 0.7f, 0)
                put(q(half(e), e), q(-half(n), n), alpha * 0.7f, 0)
                e += 0.42f
            }
            val tips = ArrayList<Vec>()
            for ((level, arm) in listOf(2.1f to 0.62f, 2.5f to 0.5f, 2.86f to 0.36f)) {
                if (h < level) continue
                for (m in intArrayOf(-1, 1)) {
                    put(q(0f, level + 0.1f), q(m * arm, level), alpha, 0)
                    put(q(0f, level - 0.04f), q(m * arm, level), alpha, 0)
                    put(q(m * arm, level), q(m * arm, level - 0.13f), alpha, 0)
                    tips += world(m * arm, level - 0.13f)
                }
            }
            before?.let { from ->
                val run = ease((t - 1.7f - i * 0.2f) / 0.9f)
                tips.forEachIndexed { j, end ->
                    val s = from[j]
                    var o: Pt? = null
                    for (m in 0..(10 * run).toInt()) {
                        val v = m / 10f
                        val n = view(mix(s.x, end.x, v), mix(s.y, end.y, v) - 0.8f * v * (1 - v), mix(s.z, end.z, v))
                        put(o, n, alpha * 0.55f, 0)
                        o = n
                    }
                }
            }
            before = tips.takeIf { it.size == 6 }
        }
    }

    /** Hides what is behind the building, then draws it floor by floor. */
    private fun building(t: Float) {
        val eyeX = -DS * sa
        val eyeZ = -DS * ca
        val seen = booleanArrayOf((eyeX > X1), (eyeX < X0), (eyeZ > Z1), (eyeZ < Z0))
        val up = clamp((t - 0.5f) / (FLOORS * 0.17f + 0.2f)) * TOP
        if (up > 0.02f) for (f in 0..3) if (seen[f]) {
            val p = listOf(wall(f, 0f, 0f), wall(f, 1f, 0f), wall(f, 1f, up), wall(f, 0f, up)).mapNotNull { view(it) }
            if (p.size == 4) canvas.drawPath(trace(p, close = true), solid(paper))
        }
        for (s in segs) {
            val k = clamp((t - s.start) / 0.45f)
            if (k == 0f) continue
            val front = seen[s.f1] || s.f2 >= 0 && seen[s.f2]
            if (!front && s.a.y < GLASS * FH - 0.06f) continue
            val p = view(s.a) ?: continue
            val q = view(s.b) ?: continue
            put(p, if (k < 1) Pt(mix(p.x, q.x, k), mix(p.y, q.y, k)) else q, if (front) s.alpha else s.alpha * 0.26f, s.width)
        }
    }

    private fun hoist(t: Float) {
        val k = ease((t - 2) / 0.8f)
        if (k == 0f) return
        val x = X0 + 0.32f
        val z = Z0 - 0.1f
        val q = 0.085f
        val y = 0.12f + 3.2f * (0.5f - 0.5f * cos(t * 0.33f))
        for (m in floatArrayOf(-q, q)) put(view(x + m, 0f, z), view(x + m, TOP * k, z), 0.7f, 0)
        var e = 0f
        while (e < TOP * k) {
            put(view(x - q, e, z), view(x + q, minOf(e + 0.16f, TOP), z), 0.4f, 0)
            e += 0.16f
        }
        flush()
        val cabin = listOfNotNull(view(x - 0.13f, y, z - 0.06f), view(x + 0.13f, y, z - 0.06f), view(x + 0.13f, y + 0.26f, z - 0.06f), view(x - 0.13f, y + 0.26f, z - 0.06f))
        canvas.drawPath(trace(cabin, close = true), solid(ink, k))
    }

    /** People on the open floors. */
    private fun builders(t: Float) {
        val k = clamp((t - 2.3f) / 0.6f)
        listOf(Vec(0.75f, TOP, -0.3f), Vec(1.5f, TOP, -0.2f), Vec(1.15f, TOP - 3 * FH, -0.36f), Vec(1.85f, TOP - 2 * FH, -0.34f)).forEachIndexed { i, p ->
            val u = p.x + if (i == 2) 0.16f * sin(t * 0.4f) else 0f
            val wave = 0.05f * sin(t * 1.3f + i * 2)
            put(view(u, p.y, p.z), view(u, p.y + 0.15f, p.z), k, 5)
            put(view(u, p.y + 0.14f, p.z), view(u + if (i % 2 == 1) -0.09f else 0.09f, p.y + 0.15f + wave, p.z), k, 2)
            put(view(u, p.y + 0.215f, p.z), view(u, p.y + 0.22f, p.z), k, 6)
        }
    }

    /** Lifts a panel from the ground, swings it over the top floor and sets it down. */
    private fun crane(t: Float) {
        val k = ease((t - 1.1f) / 1.3f)
        if (k == 0f) return
        val m = at(2.85f, 10.3f)
        val h = 4.95f * k
        val cyc = (t * 0.06f + 0.2f) % 1
        val swing = atan2((Z0 + Z1) / 2 - m.z, (X0 + X1) / 2 - m.x) + 1.05f * (1 - soft((cyc - 0.36f) / 0.16f) + soft((cyc - 0.68f) / 0.16f))
        val lift = if (cyc < 0.36f) soft(cyc / 0.34f) else if (cyc < 0.84f) 1f else 1 - soft((cyc - 0.84f) / 0.16f)
        val dip = 0.3f * (soft((cyc - 0.53f) / 0.07f) - soft((cyc - 0.63f) / 0.05f))
        val jx = cos(swing)
        val jz = sin(swing)
        val q = 0.1f
        val corners = listOf(-q to -q, q to -q, q to q, -q to q)
        var y = 0f
        while (y < h - 0.01f) {
            val n = minOf(h, y + 0.32f)
            for (i in 0..3) {
                val (ax, az) = corners[i]
                val (bx, bz) = corners[(i + 1) % 4]
                put(view(m.x + ax, y, m.z + az), view(m.x + ax, n, m.z + az), 0.75f, 0)
                put(view(m.x + ax, y, m.z + az), view(m.x + bx, n, m.z + bz), 0.35f, 0)
            }
            y += 0.32f
        }
        fun jib(e: Float, at: Float) = view(m.x + jx * e * k, at, m.z + jz * e * k)
        val reach = 2.75f
        put(jib(-0.9f, h), jib(reach, h), 0.95f, 2)
        put(jib(-0.4f, h + 0.2f), jib(reach, h + 0.06f), 0.7f, 0)
        put(jib(-0.9f, h), jib(0f, h + 0.6f), 0.6f, 0)
        put(jib(0f, h + 0.6f), jib(reach * 0.7f, h + 0.12f), 0.6f, 0)
        put(jib(0f, h), jib(0f, h + 0.6f), 0.8f, 0)
        var e = 0f
        while (e < reach - 0.1f) {
            val top = h + 0.17f - 0.05f * e / reach
            put(jib(e, h), jib(e + 0.135f, top), 0.45f, 0)
            put(jib(e + 0.135f, top), jib(e + 0.275f, h), 0.45f, 0)
            e += 0.275f
        }
        for (d in floatArrayOf(0f, 0.16f)) put(jib(-0.9f, h - d), jib(-0.62f, h - d), 0.9f, 2)
        if (t <= 2.4f) return
        val hook = 1.85f
        val px = m.x + jx * hook + 0.03f * sin(t * 1.5f)
        val py = mix(0.3f, TOP + 0.5f, lift) - dip
        val pz = m.z + jz * hook
        put(jib(hook, h), view(px, py + 0.24f, pz), 0.8f, 0)
        if (cyc >= 0.62f) return
        fun side(s: Int, dy: Float) = view(px + s * 0.36f * ca, py + dy, pz - s * 0.36f * sa)
        for (s in intArrayOf(-1, 1)) {
            put(view(px, py + 0.24f, pz), side(s, 0f), 0.8f, 0)
            put(side(s, 0f), side(s, -0.16f), 1f, 2)
        }
        put(side(-1, 0f), side(1, 0f), 1f, 4)
        put(side(-1, -0.16f), side(1, -0.16f), 1f, 4)
    }

    /** An outlined figure, solid against the lines behind it. Its own space: feet at 0, head at 0.9. */
    private fun person(
        x: Float, d: Float, t: Float, start: Float, legs: List<List<Pair<Float, Float>>>, arm: List<Pair<Float, Float>>,
        back: List<Pair<Float, Float>>? = null, flip: Boolean = false, kneel: Boolean = false, extra: ((Float, Float) -> Pt) -> Unit
    ) {
        val k = ease((t - start) / 0.7f)
        val foot = view(at(x, d)) ?: return
        if (k == 0f) return
        val layer = canvas.saveLayerAlpha(0f, 0f, W, H, (k * 255).toInt())
        val u = 0.72f * F / foot.z
        val m = if (flip) -1 else 1
        fun q(a: Float, e: Float) = Pt(foot.x + a * u * m, foot.y - e * u)
        fun tube(p: List<Pair<Float, Float>>, w: Float) {
            val points = p.map { q(it.first, it.second) }
            canvas.drawPath(trace(points), pen(w + 2.4f))
            canvas.drawPath(trace(points), pen(w, color = paper))
        }
        val w = u * 0.062f
        val by = if (kneel) -0.2f else 0f
        back?.let { tube(it, w * 0.85f) }
        tube(legs[0], w)
        tube(legs[1], w)
        val body = listOf(q(-0.1f, 0.8f + by), q(0.09f, 0.8f + by), q(0.085f, 0.46f + by), q(-0.085f, 0.46f + by))
        canvas.drawPath(trace(body, close = true), solid(paper))
        canvas.drawPath(trace(body, close = true), pen(1.4f))
        for (e in floatArrayOf(-0.045f, 0.045f)) line(1f, q(e, 0.79f + by), q(e, 0.5f + by))
        line(1f, q(-0.085f, 0.6f + by), q(0.085f, 0.6f + by))
        val r = 0.068f * u
        val head = q(0.015f, 0.905f + by)
        canvas.drawCircle(head.x, head.y, r, solid(paper))
        canvas.drawCircle(head.x, head.y, r, pen(1.4f))
        val hat = q(0.015f, 0.917f + by)
        canvas.drawArc(hat.x - r * 1.22f, hat.y - r * 1.22f, hat.x + r * 1.22f, hat.y + r * 1.22f, 180f, 180f, true, solid(ink))
        canvas.drawLine(hat.x - r * (if (flip) 1.75f else 1.3f), hat.y, hat.x + r * (if (flip) 1.3f else 1.75f), hat.y, pen(2f))
        tube(arm, w * 0.85f)
        extra(::q)
        canvas.restoreToCount(layer)
    }

    private val standing = listOf(listOf(-0.04f to 0.48f, -0.07f to 0.25f, -0.09f to 0f), listOf(0.04f to 0.48f, 0.07f to 0.25f, 0.08f to 0f))

    private fun box(a: Pt, b: Pt, round: Float = 2f) {
        canvas.drawRoundRect(a.x, a.y, b.x, b.y, round, round, solid(paper))
        canvas.drawRoundRect(a.x, a.y, b.x, b.y, round, round, pen(1.5f))
    }

    private fun crew(t: Float, green: Int) {
        // Survey: the pole stands on the place, the instrument looks at it.
        val prism = view(spot.x, 0.8f, spot.z)
        val foot = view(spot)
        var lens: Pt? = null
        if (prism != null && foot != null) person(
            -0.66f, 6.4f, t, 1.7f, standing, listOf(-0.02f to 0.74f, 0.13f to 0.7f, 0.29f to 0.8f), listOf(0.05f to 0.74f, 0.16f to 0.62f, 0.29f to 0.62f)
        ) {
            line(1.8f, foot, prism)
            canvas.drawCircle(prism.x, prism.y, 3.4f, solid(paper))
            canvas.drawCircle(prism.x, prism.y, 3.4f, pen(1.4f))
            canvas.drawCircle(prism.x, prism.y, 1f, pen(1.4f))
        }
        person(-1.5f, 5f, t, 1.4f, standing, listOf(-0.02f to 0.74f, 0.12f to 0.62f, 0.25f to 0.76f)) { q ->
            val top = q(0.33f, 0.74f)
            for (e in floatArrayOf(0.16f, 0.34f, 0.52f)) line(1.6f, top, q(e, 0f))
            line(1f, q(0.255f, 0.33f), q(0.415f, 0.33f))
            box(q(0.265f, 0.92f), q(0.395f, 0.76f))
            val end = q(0.42f, 0.85f)
            line(3f, q(0.395f, 0.85f), end)
            lens = end
        }
        val from = lens
        if (from != null && prism != null && t > 2.4f) {
            val p = pen(1f, 0.75f * clamp((t - 2.4f) / 0.5f))
            p.pathEffect = DashPathEffect(floatArrayOf(3f, 4f), -t * 9)
            canvas.drawPath(trace(listOf(from, Pt(prism.x - 4, prism.y))), p)
            p.pathEffect = null
        }
        // Construction: one worker finishes a beam, the engineer takes the photo.
        val hand = 0.5f + 0.17f * sin(t * 1.3f)
        person(
            0.5f, 4.75f, t, 1.7f, listOf(listOf(-0.04f to 0.3f, -0.02f to 0.06f, -0.24f to 0.02f), listOf(0.04f to 0.3f, 0.2f to 0.26f, 0.19f to 0f)),
            listOf(0f to 0.55f, 0.16f to 0.4f, hand - 0.14f to 0.44f), kneel = true
        ) { q ->
            val tool = q(hand, 0.29f)
            line(1.8f, q(hand - 0.14f, 0.44f), tool)
            line(4.5f, Pt(tool.x - 3.5f, tool.y), Pt(tool.x + 3.5f, tool.y))
            val a = q(0.28f, 0.25f)
            val b = q(0.98f, 0.12f)
            box(a, b, 0f)
            val step = (b.x - a.x) / 5
            for (i in 0 until 5) line(1f, Pt(a.x + i * step, if (i % 2 == 1) a.y else b.y), Pt(a.x + (i + 1) * step, if (i % 2 == 1) b.y else a.y))
            for (v in floatArrayOf(0.36f, 0.9f)) {
                val h = q(v, 0f)
                line(1f, Pt(h.x - 4, h.y), q(v, 0.12f), Pt(h.x + 4, h.y))
            }
        }
        person(
            1.68f, 5f, t, 1.55f, standing, listOf(-0.02f to 0.74f, 0.13f to 0.64f, 0.3f to 0.82f), listOf(0.05f to 0.74f, 0.2f to 0.7f, 0.31f to 0.84f), flip = true
        ) { q ->
            val a = q(0.285f, 1f)
            box(Pt(a.x - 8, a.y), Pt(a.x, a.y + 14))
            canvas.drawCircle(a.x - 4, a.y + 5, 1.7f, solid(green))
        }
    }

    /** The launch mark opens into the viewfinder, and its green dot becomes the place. */
    private fun frame(t: Float, green: Int) {
        val p = ease((t - 0.15f) / 1.05f)
        val snap = if (t > 2.9f) sin(clamp((t - 2.9f) / 0.3f) * PI.toFloat()) * 5 else 0f
        val l = mix(155f, 24f, p) + snap
        val r = mix(205f, 336f, p) - snap
        val top = mix(316f, 58f, p) + snap
        val b = mix(366f, 402f, p) - snap
        val round = mix(16f, 22f, p)
        val arm = mix(12f, 20f, p)
        path.rewind()
        for ((x, dx) in listOf(l to 1, r to -1)) for ((y, dy) in listOf(top to 1, b to -1)) {
            path.moveTo(x, y + dy * (round + arm))
            path.lineTo(x, y + dy * round)
            path.quadTo(x, y, x + dx * round, y)
            path.lineTo(x + dx * (round + arm), y)
        }
        canvas.drawPath(path, pen(mix(4.5f, 2.5f, p)))
        val m = ease((t - 0.5f) / 1.3f)
        val foot = view(spot)
        canvas.drawCircle(mix(180f, foot?.x ?: 180f, m), mix(341f, foot?.y ?: 341f, m), mix(7.5f, 4.5f, m), solid(green))
    }
}
