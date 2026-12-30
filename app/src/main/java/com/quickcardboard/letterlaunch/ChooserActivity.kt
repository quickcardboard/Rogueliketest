package com.quickcardboard.letterlaunch

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** Asks which app to open for a drawing with no app yet, or one that could be two things. */
class ChooserActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val keys = intent.getStringArrayExtra(KEYS)?.toList().orEmpty()
        if (keys.isEmpty()) return finish()
        val store = Store.get(this)
        val adapter = AppAdapter(this)
        val remember = CheckBox(this).apply {
            setText(R.string.remember)
            // A letter can be a quick search; anything else is only useful once assigned.
            isChecked = keys.any { Keys.letterOf(it) == null }
        }
        val list = ListView(this).apply {
            this.adapter = adapter
            divider = null
            setOnItemClickListener { _, _, i, _ ->
                val row = adapter.rows[i]
                if (remember.isChecked) store.assign(row.key, row.app.component)
                Launcher.open(this@ChooserActivity, row.app.component)
                finish()
            }
        }
        val title = TextView(this).apply {
            text = keys.joinToString(getString(R.string.or), transform = store::label)
            textSize = 24f
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(20)
            setPadding(p, p, p, p)
            background = GradientDrawable().apply { setColor(getColor(R.color.surface)); cornerRadius = dp(28).toFloat() }
            isClickable = true
            addView(title)
            addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(remember)
        }
        setContentView(FrameLayout(this).apply {
            setOnClickListener { finish() }
            addView(panel, FrameLayout.LayoutParams(MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.6f).toInt(), Gravity.CENTER).apply {
                leftMargin = dp(24); rightMargin = dp(24)
            })
        })
        Apps.load(this) { apps ->
            val rows = keys.flatMap { key ->
                val assigned = store.appFor(key)
                val note = store.label(key).takeIf { keys.size > 1 }
                val found = apps.filter { it.component == assigned }.ifEmpty {
                    Keys.letterOf(key)?.let { Apps.startingWith(apps, it) }.orEmpty()
                }
                found.map { AppRow(it, key, note) }
            }
            adapter.rows = rows.ifEmpty { apps.map { AppRow(it, keys.first()) } }
        }
    }

    companion object { const val KEYS = "keys" }
}
