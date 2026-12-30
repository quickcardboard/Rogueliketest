package com.quickcardboard.letterlaunch

/** Identifies something drawable that an app can be assigned to. */
object Keys {
    const val SWIPE_UP = "swipe:up"
    const val SWIPE_DOWN = "swipe:down"
    const val SWIPE_LEFT = "swipe:left"
    const val SWIPE_RIGHT = "swipe:right"
    val SWIPES = listOf(SWIPE_UP, SWIPE_DOWN, SWIPE_LEFT, SWIPE_RIGHT)
    val LETTERS = ('A'..'Z').map(::letter)

    fun letter(c: Char) = "letter:$c"
    fun letterOf(key: String): Char? = key.removePrefix("letter:").takeIf { it != key }?.single()
    fun custom(id: String) = "custom:$id"
    fun isCustom(key: String) = key.startsWith("custom:")
}

sealed interface Decision {
    /** [app] is a flattened ComponentName. */
    data class Launch(val key: String, val app: String) : Decision
    data class Ask(val keys: List<String>) : Decision
    data object Unknown : Decision
}

object Decider {
    /** Scores closer than this are too close to call. */
    const val NEAR_TIE = 0.012f

    fun decide(strokes: List<Stroke>, recognizer: Recognizer, appFor: (String) -> String?): Decision {
        val swipe = Recognizer.swipe(strokes)
        if (swipe != null) {
            appFor(swipe)?.let { return Decision.Launch(swipe, it) }
            // A plain downward line is also how most people write I.
            return Decision.Ask(listOf(if (swipe == Keys.SWIPE_DOWN) Keys.letter('I') else swipe))
                .let { ask -> ask.keys.single().let { k -> appFor(k)?.let { Decision.Launch(k, it) } } ?: ask }
        }
        val matches = recognizer.match(strokes)
        val first = matches.firstOrNull() ?: return Decision.Unknown
        val rivals = matches.drop(1).takeWhile { it.score - first.score < NEAR_TIE }.take(2)
        val app = appFor(first.key)
        // Only interrupt when a rival would really have opened something else.
        val realRivals = rivals.filter { r -> appFor(r.key).let { it != null && it != app } }
        return when {
            app != null && realRivals.isEmpty() -> Decision.Launch(first.key, app)
            app != null -> Decision.Ask(listOf(first.key) + realRivals.map { it.key })
            else -> Decision.Ask(listOf(first.key) + rivals.map { it.key })
        }
    }
}
