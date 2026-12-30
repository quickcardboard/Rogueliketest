package com.quickcardboard.letterlaunch

import java.io.InputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** One pen-down to pen-up path, as x0, y0, x1, y1, ... */
typealias Stroke = FloatArray

/** A drawing reduced to N evenly spaced points, each stored as x, y, dx, dy. [strokes] is 0 if unknown. */
class Template(val key: String, val points: FloatArray, val strokes: Int = 0, val personal: Boolean = false)

/** Lower [score] is a closer match. */
data class Match(val key: String, val score: Float)

/**
 * Nearest-template matcher. Drawings are scaled to a unit box, then compared point-to-nearest-point,
 * with penalties for differing pen direction and drawing order. Position and size don't matter,
 * rotation does (so M and W stay different).
 */
open class Recognizer(private val templates: List<Template>) {

    /** Best score per key, best first; empty when nothing is close enough. */
    open fun match(strokes: List<Stroke>): List<Match> {
        val points = normalize(strokes) ?: return emptyList()
        val best = HashMap<String, Float>()
        for (t in templates) {
            var d = distance(points, t.points)
            if (t.personal) d -= PERSONAL_BONUS
            if (t.strokes > 0) d += STROKE_COUNT * abs(t.strokes - strokes.size)
            if (d < (best[t.key] ?: REJECT)) best[t.key] = d
        }
        return best.map { Match(it.key, it.value) }.sortedBy { it.score }
    }

    companion object {
        const val N = 32
        /** Drawings further than this from every template are "not recognised". */
        const val REJECT = 0.32f
        /** The user's own samples win near-ties against the built-in letters. */
        const val PERSONAL_BONUS = 0.02f

        /** Cost of each stroke more or fewer than the example had. */
        private const val STROKE_COUNT = 0.05f
        private const val UNDIRECTED = 0.5f
        private const val DIRECTED = 0.4f
        private const val ORDER = 0.6f
        private const val TANGENT_SPAN = 0.05f

        fun normalize(input: List<Stroke>): FloatArray? {
            val strokes = input.filter { it.size >= 2 }
            if (strokes.isEmpty()) return null
            var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE
            var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
            for (s in strokes) for (i in s.indices step 2) {
                x0 = min(x0, s[i]); x1 = max(x1, s[i])
                y0 = min(y0, s[i + 1]); y1 = max(y1, s[i + 1])
            }
            val size = max(x1 - x0, y1 - y0)
            if (size <= 0f) return null

            // Cumulative ink length along each stroke, in unit-box coordinates.
            val lengths = strokes.map { s ->
                FloatArray(s.size / 2).also { c ->
                    for (i in 1 until c.size)
                        c[i] = c[i - 1] + hypot(s[2 * i] - s[2 * i - 2], s[2 * i + 1] - s[2 * i - 1]) / size
                }
            }
            val total = lengths.sumOf { it.last().toDouble() }.toFloat()
            val out = FloatArray(N * 4)
            val a = FloatArray(2); val b = FloatArray(2)
            var k = 0
            var before = 0f
            for (n in 0 until N) {
                val pos = total * n / (N - 1)
                while (k < strokes.size - 1 && pos >= before + lengths[k].last()) before += lengths[k++].last()
                val s = strokes[k]; val c = lengths[k]
                val u = (pos - before).coerceIn(0f, c.last())
                at(s, c, u, a)
                out[4 * n] = (a[0] - x0) / size
                out[4 * n + 1] = (a[1] - y0) / size
                at(s, c, max(0f, u - TANGENT_SPAN), a)
                at(s, c, min(c.last(), u + TANGENT_SPAN), b)
                val dx = b[0] - a[0]; val dy = b[1] - a[1]; val len = hypot(dx, dy)
                if (len > 0f) { out[4 * n + 2] = dx / len; out[4 * n + 3] = dy / len }
            }
            for (axis in 0..1) {
                var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
                for (n in 0 until N) { lo = min(lo, out[4 * n + axis]); hi = max(hi, out[4 * n + axis]) }
                for (n in 0 until N) out[4 * n + axis] -= (lo + hi) / 2
            }
            return out
        }

        /** Point at ink length [u] along stroke [s]. */
        private fun at(s: Stroke, c: FloatArray, u: Float, out: FloatArray) {
            var i = c.binarySearch(u)
            if (i < 0) i = -i - 1
            i = i.coerceIn(0, c.size - 1)
            if (i == 0) { out[0] = s[0]; out[1] = s[1]; return }
            val seg = c[i] - c[i - 1]
            val f = if (seg > 0f) (u - c[i - 1]) / seg else 0f
            out[0] = s[2 * i - 2] + f * (s[2 * i] - s[2 * i - 2])
            out[1] = s[2 * i - 1] + f * (s[2 * i + 1] - s[2 * i - 1])
        }

        fun distance(a: FloatArray, b: FloatArray): Float {
            val bestB = FloatArray(N) { Float.MAX_VALUE }
            var sum = 0f
            for (p in 0 until N) {
                var bestA = Float.MAX_VALUE
                val ax = a[4 * p]; val ay = a[4 * p + 1]; val adx = a[4 * p + 2]; val ady = a[4 * p + 3]
                for (q in 0 until N) {
                    val x = ax - b[4 * q]; val y = ay - b[4 * q + 1]
                    val cos = adx * b[4 * q + 2] + ady * b[4 * q + 3]
                    val d = sqrt(x * x + y * y) + UNDIRECTED * (1 - abs(cos)) +
                        DIRECTED * (1 - cos) / 2 + ORDER * abs(p - q) / N
                    if (d < bestA) bestA = d
                    if (d < bestB[q]) bestB[q] = d
                }
                sum += bestA
            }
            for (d in bestB) sum += d
            return sum / (2 * N)
        }

        /** Reads res/raw/letters.bin: per template, a letter byte, a stroke count, then N x (x, y, dx, dy) signed bytes. */
        fun readLetters(input: InputStream): List<Template> {
            val bytes = input.use { it.readBytes() }
            val record = 2 + N * 4
            require(bytes.size % record == 0) { "Corrupt letter templates" }
            return List(bytes.size / record) { r ->
                Template(
                    Keys.letter(bytes[r * record].toInt().toChar()),
                    FloatArray(N * 4) { i ->
                        bytes[r * record + 2 + i] / if (i % 4 < 2) 254f else 127f
                    },
                    strokes = bytes[r * record + 1].toInt(),
                )
            }
        }

        /** The swipe key for a single, straight, roughly horizontal or vertical stroke, else null. */
        fun swipe(strokes: List<Stroke>): String? {
            val s = strokes.singleOrNull()?.takeIf { it.size >= 4 } ?: return null
            var path = 0f
            for (i in 2 until s.size step 2) path += hypot(s[i] - s[i - 2], s[i + 1] - s[i - 1])
            val dx = s[s.size - 2] - s[0]; val dy = s[s.size - 1] - s[1]
            if (path <= 0f || hypot(dx, dy) < 0.93f * path) return null
            return when {
                abs(dy) < 0.47f * abs(dx) -> if (dx > 0) Keys.SWIPE_RIGHT else Keys.SWIPE_LEFT
                abs(dx) < 0.47f * abs(dy) -> if (dy > 0) Keys.SWIPE_DOWN else Keys.SWIPE_UP
                else -> null
            }
        }
    }
}
