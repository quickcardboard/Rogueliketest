package com.quickcardboard.letterlaunch

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognizerTest {
    private val letters = Recognizer.readLetters(File("src/main/res/raw/letters.bin").inputStream())
    private val recognizer = Recognizer(letters)
    private val a = Keys.letter('A')

    private fun line(vararg xy: Int) = FloatArray(xy.size) { xy[it].toFloat() }
    private fun decide(vararg strokes: Stroke, r: Recognizer = recognizer, apps: Map<String, String> = emptyMap()) =
        Decider.decide(strokes.toList(), r, apps::get)

    private val drawnL = line(0, 0, 0, 100, 60, 100)
    private val drawnA = arrayOf(line(0, 100, 40, 0, 80, 100), line(15, 60, 65, 60))
    private val star = line(20, 100, 50, 0, 80, 100, 0, 35, 100, 35, 20, 100)

    @Test fun `reads handwriting from people it was not built from`() {
        var total = 0; var first = 0; var topThree = 0
        javaClass.getResourceAsStream("/handwriting.tsv")!!.bufferedReader().forEachLine { row ->
            val (char, ink) = row.split("\t")
            val strokes = ink.split(";").map { s -> s.split(" ").map(String::toFloat).toFloatArray() }
            val found = recognizer.match(strokes).take(3).map { it.key }
            val want = Keys.letter(char.single().uppercaseChar())
            total++
            if (found.firstOrNull() == want) first++
            if (want in found) topThree++
        }
        println("ACCURACY of $total: first ${100.0 * first / total}%, top three ${100.0 * topThree / total}%")
        assertTrue("first choice $first/$total", first > 0.85 * total)
        assertTrue("top three $topThree/$total", topThree > 0.94 * total)
    }

    @Test fun `size and position do not matter`() {
        fun moved(scale: Float) = drawnA.map { s -> FloatArray(s.size) { s[it] * scale + 500 } }
        assertEquals(a, recognizer.match(moved(0.3f)).first().key)
        assertEquals(a, recognizer.match(moved(9f)).first().key)
    }

    @Test fun `degenerate input is ignored`() {
        assertEquals(Decision.Unknown, decide())
        assertEquals(Decision.Unknown, decide(line(5, 5)))
        assertEquals(Decision.Unknown, decide(line(5, 5, 5, 5)))
    }

    @Test fun `swipes have a direction`() {
        assertEquals(Keys.SWIPE_RIGHT, Recognizer.swipe(listOf(line(0, 0, 50, 4, 100, 0))))
        assertEquals(Keys.SWIPE_LEFT, Recognizer.swipe(listOf(line(100, 0, 0, 10))))
        assertEquals(Keys.SWIPE_UP, Recognizer.swipe(listOf(line(0, 100, 5, 0))))
        assertEquals(Keys.SWIPE_DOWN, Recognizer.swipe(listOf(line(0, 0, 5, 100))))
        assertNull("diagonal", Recognizer.swipe(listOf(line(0, 0, 100, 100))))
        assertNull("L", Recognizer.swipe(listOf(drawnL)))
    }

    @Test fun `assigned letter launches and unassigned letter asks`() {
        assertEquals(Decision.Launch(a, "app"), decide(*drawnA, apps = mapOf(a to "app")))
        assertEquals(a, (decide(*drawnA) as Decision.Ask).keys.first())
    }

    @Test fun `downward line is a swipe when assigned and otherwise an I`() {
        val i = Keys.letter('I'); val down = line(0, 0, 0, 100)
        assertEquals(Decision.Ask(listOf(i)), decide(down))
        assertEquals(Decision.Launch(i, "ink"), decide(down, apps = mapOf(i to "ink")))
        assertEquals(
            Decision.Launch(Keys.SWIPE_DOWN, "s"),
            decide(down, apps = mapOf(i to "ink", Keys.SWIPE_DOWN to "s")),
        )
    }

    @Test fun `near tie asks only when the rival opens a different app`() {
        val shape = Recognizer.normalize(listOf(drawnL))!!
        val r = Recognizer(listOf(Template("x", shape), Template("y", shape)))
        assertTrue(decide(drawnL, r = r, apps = mapOf("x" to "1", "y" to "2")) is Decision.Ask)
        assertTrue(decide(drawnL, r = r, apps = mapOf("x" to "1", "y" to "1")) is Decision.Launch)
    }

    @Test fun `custom gesture is recognised alongside letters`() {
        val key = Keys.custom("star")
        val r = Recognizer(letters + Template(key, Recognizer.normalize(listOf(star))!!, personal = true))
        val wobbly = line(24, 97, 48, 3, 83, 96, 3, 38, 96, 31, 18, 99)
        assertEquals(Decision.Launch(key, "app"), decide(wobbly, r = r, apps = mapOf(key to "app")))
        assertEquals(a, r.match(drawnA.toList()).first().key)
    }
}
