package com.quickcardboard.letterlaunch

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import kotlin.concurrent.thread

class AppEntry(val label: String, val component: String)

/** One tappable row; [key] is the drawing it answers, when choosing between several. */
class AppRow(val app: AppEntry, val key: String, val note: String? = null)

object Apps {
    fun label(context: Context, component: String): String? = runCatching {
        val pm = context.packageManager
        pm.getActivityInfo(ComponentName.unflattenFromString(component)!!, 0).loadLabel(pm).toString()
    }.getOrNull()

    fun icon(context: Context, component: String): Drawable? = runCatching {
        context.packageManager.getActivityIcon(ComponentName.unflattenFromString(component)!!)
    }.getOrNull()

    /** Reading every label is slow, so this happens off the main thread. */
    fun load(activity: Activity, done: (List<AppEntry>) -> Unit) {
        thread {
            val pm = activity.packageManager
            val apps = pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { AppEntry(it.loadLabel(pm).toString(),
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name).flattenToString()) }
                .distinctBy { it.component }
                .sortedBy { it.label.lowercase() }
            activity.runOnUiThread { if (!activity.isDestroyed) done(apps) }
        }
    }

    /** Apps with a word starting with [letter]; names that start with it come first. */
    fun startingWith(apps: List<AppEntry>, letter: Char): List<AppEntry> = apps
        .filter { a -> a.label.split(' ', '-', '.').any { it.startsWith(letter, ignoreCase = true) } }
        .sortedBy { !it.label.startsWith(letter, ignoreCase = true) }

    fun pick(activity: Activity, title: String, onPick: (AppEntry) -> Unit) = load(activity) { apps ->
        val adapter = AppAdapter(activity).apply { rows = apps.map { AppRow(it, "") } }
        val search = EditText(activity).apply {
            setHint(R.string.search_apps)
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable) {
                    adapter.rows = apps.filter { it.label.contains(s.trim(), true) }.map { AppRow(it, "") }
                }
                override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) = Unit
            })
        }
        val list = ListView(activity).apply { this.adapter = adapter; divider = null }
        val dialog = AlertDialog.Builder(activity).setTitle(title)
            .setView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                val p = activity.dp(20)
                setPadding(p, p / 2, p, 0)
                addView(search)
                addView(list)
            })
            .setNegativeButton(android.R.string.cancel, null).show()
        list.setOnItemClickListener { _, _, i, _ -> dialog.dismiss(); onPick(adapter.rows[i].app) }
    }
}

class AppAdapter(private val context: Context) : BaseAdapter() {
    var rows: List<AppRow> = emptyList()
        set(value) { field = value; notifyDataSetChanged() }

    override fun getCount() = rows.size
    override fun getItem(i: Int) = rows[i]
    override fun getItemId(i: Int) = i.toLong()
    override fun getView(i: Int, old: View?, parent: ViewGroup): View {
        val view = old as? LinearLayout ?: LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(4), context.dp(8), context.dp(4), context.dp(8))
            addView(ImageView(context), LinearLayout.LayoutParams(context.dp(40), context.dp(40)))
            addView(TextView(context).apply {
                textSize = 16f
                setPadding(context.dp(16), 0, 0, 0)
            })
        }
        val row = rows[i]
        (view.getChildAt(0) as ImageView).setImageDrawable(Apps.icon(context, row.app.component))
        (view.getChildAt(1) as TextView).text = listOfNotNull(row.app.label, row.note).joinToString("  ·  ")
        return view
    }
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
