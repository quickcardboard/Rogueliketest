package com.quickcardboard.letterlaunch

import android.annotation.SuppressLint
import android.content.Context
import kotlin.math.pow
import org.json.JSONArray

/** Everything the user has set up, kept in private preferences. Use from the main thread. */
class Store private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("letterlaunch", Context.MODE_PRIVATE)
    private val usage = context.getSharedPreferences("usage", Context.MODE_PRIVATE)
    private val letters by lazy { Recognizer.readLetters(context.resources.openRawResource(R.raw.letters)) }
    private var cached: Recognizer? = null

    val recognizer: Recognizer
        get() = cached ?: Recognizer(letters + samples()).also { cached = it }

    var showOutline: Boolean
        get() = prefs.getBoolean("outline", false)
        set(value) = prefs.edit().putBoolean("outline", value).apply()

    /** How long to wait after a stroke before opening the top app. */
    var waitMs: Int
        get() = prefs.getInt("wait", 500)
        set(value) = prefs.edit().putInt("wait", value).apply()

    /** Key to app component, for everything assigned by hand. */
    fun assigned(): Map<String, String> = prefs.all.filterKeys { it.startsWith("app/") }
        .map { it.key.removePrefix("app/") to it.value as String }.toMap()

    /** Opens of [app], halving every [HALF_LIFE_DAYS] so that old habits fade. */
    fun uses(app: String): Float {
        val (count, at) = usage.getString(app, null)?.split(" ") ?: return 0f
        val days = (System.currentTimeMillis() - at.toLong()).coerceAtLeast(0) / 86_400_000f
        return count.toFloat() * 0.5f.pow(days / HALF_LIFE_DAYS)
    }

    fun countUse(app: String) =
        usage.edit().putString(app, "${uses(app) + 1} ${System.currentTimeMillis()}").apply()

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

    /** Each drawing is its normalized points followed by its stroke count. */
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
            val points = Recognizer.N * 4
            // Samples saved by the first version have no stroke count.
            Template(k.removePrefix("ink/"), FloatArray(points) { a.getDouble(it).toFloat() },
                strokes = a.optInt(points), personal = true)
        }
    }

    companion object {
        private const val HALF_LIFE_DAYS = 30f
        @SuppressLint("StaticFieldLeak") // Holds the application context.
        private var instance: Store? = null
        fun get(context: Context) = instance ?: Store(context.applicationContext).also { instance = it }
    }
}
