package com.quickcardboard.letterlaunch

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Turns a finished drawing into an opened app, a question, or a "not recognised" message. */
object Launcher {
    /** False when nothing was recognised, so the caller can let the user try again. */
    fun handle(context: Context, strokes: List<Stroke>): Boolean {
        val store = Store.get(context)
        when (val d = Decider.decide(strokes, store.recognizer, store::appFor)) {
            is Decision.Launch -> if (!open(context, d.app)) ask(context, listOf(d.key))
            is Decision.Ask -> ask(context, d.keys)
            Decision.Unknown -> {
                Toast.makeText(context, R.string.not_recognised, Toast.LENGTH_SHORT).show()
                return false
            }
        }
        return true
    }

    fun open(context: Context, app: String): Boolean = try {
        start(context, Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName.unflattenFromString(app)))
        true
    } catch (_: ActivityNotFoundException) {
        false // Uninstalled since it was assigned.
    } catch (_: SecurityException) {
        false
    }

    fun start(context: Context, intent: Intent) =
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun ask(context: Context, keys: List<String>) = start(context,
        Intent(context, ChooserActivity::class.java).putExtra(ChooserActivity.KEYS, keys.toTypedArray())
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))
}
