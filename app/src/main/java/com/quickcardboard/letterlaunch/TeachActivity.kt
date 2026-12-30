package com.quickcardboard.letterlaunch

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Collects a few examples of a letter or custom gesture. */
class TeachActivity : Activity() {
    private val examples = mutableListOf<FloatArray>()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val key = intent.getStringExtra(KEY) ?: return finish()
        val store = Store.get(this)
        val title = TextView(this).apply { textSize = 20f; gravity = Gravity.CENTER; minLines = 2 }
        fun progress() {
            title.text = getString(R.string.teach_progress, store.label(key), examples.size + 1, NEEDED)
        }
        progress()
        val pad = InkView(this).apply {
            background = GradientDrawable().apply { setColor(getColor(R.color.accent_dark)); cornerRadius = dp(28).toFloat() }
            onDrawing = { strokes ->
                val points = Recognizer.normalize(strokes)
                if (points == null || Recognizer.swipe(strokes) != null) {
                    toast(getString(R.string.teach_straight))
                } else {
                    if (examples.isEmpty()) warnIfTaken(store, key, strokes)
                    examples += points + strokes.size.toFloat()
                    if (examples.size == NEEDED) {
                        store.teach(key, examples)
                        setResult(RESULT_OK, intent)
                        finish()
                    } else progress()
                }
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(title, LinearLayout.LayoutParams(MATCH_PARENT, dp(110)))
            addView(pad, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { setMargins(dp(20), 0, dp(20), dp(20)) })
        })
    }

    private fun warnIfTaken(store: Store, key: String, strokes: List<Stroke>) {
        val other = store.recognizer.match(strokes).firstOrNull() ?: return
        if (other.key != key && other.score < LOOKALIKE) toast(getString(R.string.teach_lookalike, store.label(other.key)))
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    companion object {
        const val KEY = "key"
        private const val NEEDED = 3
        private const val LOOKALIKE = 0.10f
    }
}
