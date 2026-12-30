package com.quickcardboard.letterlaunch

import android.annotation.SuppressLint
import android.content.Context
import org.json.JSONArray

/** Everything the user has set up, kept in private preferences. Use from the main thread. */
class Store private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("letterlaunch", Context.MODE_PRIVATE)
    private val letters by lazy { Recognizer.readLetters(context.resources.openRawResource(R.raw.letters)) }
    private var cached: Recognizer? = null

    val recognizer: Recognizer
        get() = cached ?: Recognizer(letters + samples()).also { cached = it }

    var showOutline: Boolean
        get() = prefs.getBoolean("outline", false)
        set(value) = prefs.edit().putBoolean("outline", value).apply()

    /** Flattened ComponentName assigned to [key]. */
    fun appFor(key: String): String? = prefs.getString("app/$key", null)

    fun assign(key: String, app: String?) =
        prefs.edit().apply { if (app == null) remove("app/$key") else putString("app/$key", app) }.apply()

    fun customKeys(): List<String> = prefs.all.keys.filter { it.startsWith("name/") }
        .map { it.removePrefix("name/") }.sortedBy { label(it).lowercase() }

    fun label(key: String): String = Keys.letterOf(key)?.toString() ?: when (key) {
        Keys.SWIPE_UP -> context.getString(R.string.swipe_up)
        Keys.SWIPE_DOWN -> context.getString(R.string.swipe_down)
        Keys.SWIPE_LEFT -> context.getString(R.string.swipe_left)
        Keys.SWIPE_RIGHT -> context.getString(R.string.swipe_right)
        else -> prefs.getString("name/$key", null) ?: "?"
    }

    fun rename(key: String, name: String) = prefs.edit().putString("name/$key", name).apply()

    fun hasSamples(key: String) = prefs.contains("ink/$key")

    fun teach(key: String, drawings: List<FloatArray>) {
        val all = JSONArray(prefs.getString("ink/$key", "[]"))
        drawings.forEach { d -> all.put(JSONArray().also { a -> d.forEach { a.put(it.toDouble()) } }) }
        prefs.edit().putString("ink/$key", all.toString()).apply()
        cached = null
    }

    fun forgetSamples(key: String) {
        prefs.edit().remove("ink/$key").apply()
        cached = null
    }

    fun delete(key: String) {
        prefs.edit().remove("ink/$key").remove("name/$key").remove("app/$key").apply()
        cached = null
    }

    private fun samples(): List<Template> = prefs.all.keys.filter { it.startsWith("ink/") }.flatMap { k ->
        val all = JSONArray(prefs.getString(k, "[]"))
        List(all.length()) { i ->
            val a = all.getJSONArray(i)
            Template(k.removePrefix("ink/"), FloatArray(a.length()) { a.getDouble(it).toFloat() }, personal = true)
        }
    }

    companion object {
        @SuppressLint("StaticFieldLeak") // Holds the application context.
        private var instance: Store? = null
        fun get(context: Context) = instance ?: Store(context.applicationContext).also { instance = it }
    }
}
