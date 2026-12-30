package com.quickcardboard.letterlaunch

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val search = Search(Recognizer(Recognizer.readLetters(File("src/main/res/raw/letters.bin").inputStream())))
    private val names = """Amazon,Android Auto,Authenticator,Bitwarden,Calculator,Calendar,Camera,Chrome,Clock,
        Contacts,Discord,Drive,Duolingo,eBay,Facebook,Files,Find Hub,Firefox,Gemini,Gmail,Google,Google TV,Home,
        Instagram,Kindle,Lens,LinkedIn,Maps,Meet,Messages,Messenger,My Pixel,Netflix,News,Notion,Outlook,PayPal,
        Phone,Photos,Pinterest,Play Store,Podcasts,Recorder,Reddit,Safety,Settings,Shazam,Signal,Slack,Snapchat,
        Spotify,Steam,Strava,Teams,Telegram,Threads,TikTok,Translate,Twitch,Uber,Venmo,Wallet,Waze,Weather,
        WhatsApp,X,YouTube,YT Music,Zoom""".split(",").map { it.trim() }
    private val apps = names.map { SearchApp(it, it) }

    /** Writer -> character -> strokes. The file lists each writer's characters in the same order. */
    private val writers: List<Map<Char, List<Stroke>>> by lazy {
        val seen = HashMap<Char, Int>()
        val out = List(20) { HashMap<Char, List<Stroke>>() }
        javaClass.getResourceAsStream("/handwriting.tsv")!!.bufferedReader().forEachLine { row ->
            val (char, ink) = row.split("\t")
            val c = char.single()
            val w = seen.merge(c, 1, Int::plus)!! - 1
            out[w][c] = ink.split(";").map { s -> s.split(" ").map(String::toFloat).toFloatArray() }
        }
        out
    }

    /** [step] is how far each letter moves along: 0 writes them all on the same spot. */
    private fun write(writer: Map<Char, List<Stroke>>, text: String, step: Float) = text.flatMapIndexed { i, c ->
        writer.getValue(c).map { s -> FloatArray(s.size) { k -> s[k] + if (k % 2 == 0) i * step else 0f } }
    }

    private fun find(ink: List<Stroke>, from: List<SearchApp> = apps, assigned: Map<String, String> = emptyMap()): List<String> {
        search.reset()
        return search.find(ink, from, assigned).map { it.label }
    }

    /** Share of tries where the first result fits what was written, and where the app is in the top five. */
    private fun accuracy(length: Int, tries: Int, step: Float): Pair<Float, Float> {
        val templates = Recognizer(Recognizer.readLetters(File("src/main/res/raw/letters.bin").inputStream()))
        val outcomes = (0 until tries).toList().parallelStream().map { t ->
            val random = Random(1000 * length + t)
            val app = apps.filter { it.starts.first().length >= length }.random(random)
            val prefix = app.starts.first().take(length)
            val ink = write(writers.random(random), if (random.nextBoolean()) prefix.lowercase() else prefix, step)
            val found = Search(templates).find(ink, apps)
            // Several apps can share a prefix; without usage data any of them is a correct first result.
            (found.firstOrNull()?.starts?.any { it.startsWith(prefix) } == true) to (app in found.take(5))
        }.toList()
        return outcomes.count { it.first }.toFloat() / tries to outcomes.count { it.second }.toFloat() / tries
    }

    @Test fun `names can be found from any word, without accents or digits`() {
        assertEquals(listOf("GOOGLEPLAYSTORE", "PLAYSTORE", "STORE"), SearchApp("Google Play Store", "").starts)
        assertEquals(listOf("POKEMON"), SearchApp("Pokémon", "").starts)
        assertEquals(listOf("PASSWORD"), SearchApp("1Password", "").starts)
    }

    @Test fun `finds apps from one to three letters of unseen handwriting`() {
        for ((length, step) in listOf(1 to 0f, 2 to 0f, 3 to 0f, 2 to 900f, 3 to 900f)) {
            val (first, shown) = accuracy(length, 500, step)
            println("ACCURACY $length letters, step $step: first $first, app listed $shown")
            assertTrue("$length letters: first $first", first >= 0.85f)
        }
    }

    // Neat, unambiguous ink for the ranking tests.
    private fun line(vararg xy: Int) = FloatArray(xy.size) { xy[it].toFloat() }
    private val l = line(0, 0, 0, 100, 60, 100)
    private val z = line(0, 0, 80, 0, 0, 100, 80, 100)

    @Test fun `the most used app comes first`() {
        val lens = SearchApp("Lens", "lens", 3f); val linked = SearchApp("LinkedIn", "in", 40f); val zoom = SearchApp("Zoom", "z", 900f)
        assertEquals(listOf("LinkedIn", "Lens"), find(listOf(l), listOf(lens, linked, zoom)))
    }

    @Test fun `an assigned app wins its letter but not longer words`() {
        val lens = SearchApp("Lens", "lens", 50f); val zoom = SearchApp("Zoom", "z"); val lz = SearchApp("LZ Tool", "lz")
        val assigned = mapOf(Keys.letter('L') to "z")
        assertEquals("Zoom", find(listOf(l), listOf(lens, zoom, lz), assigned).first())
        assertEquals("LZ Tool", find(listOf(l, z), listOf(lens, zoom, lz), assigned).first())
    }

    @Test fun `assigned swipes and custom gestures open their app`() {
        val apps = listOf(SearchApp("Lens", "lens", 50f), SearchApp("Zoom", "z"))
        assertEquals("Zoom", find(listOf(line(0, 0, 100, 3)), apps, mapOf(Keys.SWIPE_RIGHT to "z")).first())
        assertEquals("Zoom", find(listOf(line(0, 0, 3, 100)), apps, mapOf(Keys.SWIPE_DOWN to "z")).first())
        assertEquals(emptyList<String>(), find(listOf(line(0, 0, 100, 3)), apps))
        val key = Keys.custom("cross")
        val cross = listOf(line(0, 0, 100, 100, 100, 0, 0, 100, 0, 0), line(50, -20, 50, 120))
        val custom = Search(Recognizer(Recognizer.readLetters(File("src/main/res/raw/letters.bin").inputStream()) +
            Template(key, Recognizer.normalize(cross)!!, 2, true)))
        assertEquals("Zoom", custom.find(cross, apps, mapOf(key to "z")).first().label)
    }

    @Test fun `an unfinished stroke is not remembered`() {
        search.reset()
        search.find(listOf(line(0, 0, 0, 50)), apps, unfinished = true)
        val live = search.find(listOf(z), apps).map { it.label }
        assertEquals(find(listOf(z)), live)
        assertEquals("Zoom", live.first())
    }
}
