package com.quickcardboard.letterlaunch

import java.text.Normalizer
import kotlin.math.ln

/** An app as the search sees it. [uses] is how often it is opened, in any consistent unit. */
class SearchApp(val label: String, val component: String, val uses: Float = 0f) {
    /** What can be drawn to find it: the name from each word onwards, letters only. */
    val starts: List<String> = Normalizer.normalize(label, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").uppercase()
        .split(Regex("[^A-Z]+")).filter { it.isNotEmpty() }
        .let { words -> words.indices.map { words.drop(it).joinToString("") } }
}

/**
 * Finds apps from ink. One stroke may be a whole letter or part of one, so rather than deciding on
 * letters first, every split of the strokes is scored against the names of the installed apps.
 */
class Search(private val recognizer: Recognizer) {
    private val cache = HashMap<Pair<Int, Int>, Map<String, Float>>()

    /** Forget the previous drawing. */
    fun reset() = cache.clear()

    /**
     * Best app first. [assigned] maps [Keys] to app components. While a stroke is still being drawn,
     * pass [unfinished] so that its readings aren't remembered.
     */
    fun find(
        strokes: List<Stroke>,
        apps: List<SearchApp>,
        assigned: Map<String, String> = emptyMap(),
        unfinished: Boolean = false,
    ): List<SearchApp> {
        val n = strokes.size
        if (n == 0) return emptyList()
        val groups = Array(n) { from ->
            Array(minOf(MAX_STROKES, n - from)) { extra ->
                val to = from + extra + 1
                if (unfinished && to == n) read(strokes.subList(from, to))
                else cache.getOrPut(from to to) { read(strokes.subList(from, to)) }
            }
        }
        val whole = if (n <= MAX_STROKES) groups[0][n - 1] else read(strokes)
        val swipe = Recognizer.swipe(strokes)
        val hits = ArrayList<Hit>()
        for (app in apps) {
            var best = app.starts.minOfOrNull { spell(it, groups, n) } ?: NO_MATCH
            var uses = app.uses
            for ((key, component) in assigned) {
                if (component != app.component) continue
                val cost = if (key == swipe) SWIPE_COST + PER_LETTER
                    else (whole[key] ?: continue) + PER_LETTER * if (Keys.isCustom(key)) n else 1
                if (cost <= best) { best = cost; uses = ASSIGNED_USES }
            }
            if (best < NO_MATCH) hits += Hit(app, best, best * CERTAINTY - ln(1 + uses))
        }
        val closest = hits.minOfOrNull { it.cost } ?: return emptyList()
        return hits.filter { it.cost < closest + SPREAD }
            .sortedWith(compareBy<Hit> { it.rank }.thenBy { it.app.label.lowercase() })
            .map { it.app }
    }

    private class Hit(val app: SearchApp, val cost: Float, val rank: Float)

    private fun read(strokes: List<Stroke>): Map<String, Float> {
        // A lone sideways line is the bar of an unfinished T, E or H, not a letter.
        val swipe = Recognizer.swipe(strokes)
        if (swipe == Keys.SWIPE_LEFT || swipe == Keys.SWIPE_RIGHT) return emptyMap()
        return recognizer.match(strokes).associate { it.key to it.score }
    }

    /** Cheapest way to read all [n] strokes as the first few letters of [name]. */
    private fun spell(name: String, groups: Array<Array<Map<String, Float>>>, n: Int): Float {
        var reached = FloatArray(n + 1) { if (it == 0) 0f else NO_MATCH }
        var best = NO_MATCH
        for (char in name.take(n)) {
            val key = Keys.letter(char)
            val next = FloatArray(n + 1) { NO_MATCH }
            for (from in 0 until n) {
                if (reached[from] >= NO_MATCH) continue
                groups[from].forEachIndexed { extra, scores ->
                    val cost = reached[from] + PER_LETTER + (scores[key] ?: return@forEachIndexed)
                    if (cost < next[from + extra + 1]) next[from + extra + 1] = cost
                }
            }
            best = minOf(best, next[n])
            reached = next
        }
        return best
    }

    companion object {
        private const val NO_MATCH = 1e6f
        private const val MAX_STROKES = 4
        private const val SWIPE_COST = 0.02f
        /** An app the user assigned beats anything found by name, unless the ink clearly disagrees. */
        private const val ASSIGNED_USES = 5000f
        /** Matches this much worse than the closest are not shown. */
        private const val SPREAD = 0.12f
        /** Credit per letter, since reading strokes as more letters otherwise adds up to a worse score. */
        private const val PER_LETTER = -0.15f
        /** How strongly neat ink outweighs a habit of opening some other app. */
        private const val CERTAINTY = 45f
    }
}
