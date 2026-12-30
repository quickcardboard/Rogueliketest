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
