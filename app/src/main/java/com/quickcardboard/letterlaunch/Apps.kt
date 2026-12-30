package com.quickcardboard.letterlaunch

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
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
import java.util.concurrent.Executors

object Apps {
    fun label(context: Context, component: String): String? = runCatching {
        val pm = context.packageManager
        pm.getActivityInfo(ComponentName.unflattenFromString(component)!!, 0).loadLabel(pm).toString()
    }.getOrNull()

    fun icon(context: Context, component: String): Drawable? = runCatching {
        context.packageManager.getActivityIcon(ComponentName.unflattenFromString(component)!!)
    }.getOrNull()

    /** Every app that can be opened, as of the last [refresh]. */
    @Volatile var all: List<SearchApp> = emptyList()
        private set

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** Reading every label is slow, so this happens off the main thread. */
    fun refresh(context: Context, done: () -> Unit = {}) {
        val app = context.applicationContext
        val store = Store.get(app)
        worker.execute {
            val pm = app.packageManager
            val opens = recentOpens(app)
            all = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) to it.loadLabel(pm).toString() }
                .distinctBy { it.first }
                .map { (name, label) ->
                    val id = name.flattenToString()
                    SearchApp(label, id, maxOf(store.uses(id), opens[name.packageName] ?: 0f))
                }
                .sortedBy { it.label.lowercase() }
            main.post(done)
        }
    }

    fun open(context: Context, component: String): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName.unflattenFromString(component))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            return false // Uninstalled a moment ago.
        } catch (_: SecurityException) {
            return false
        }
        Store.get(context).countUse(component)
        return true
    }

    fun canSeeUsage(context: Context) = context.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
        AppOpsManager.MODE_ALLOWED

    /** Times each package was switched to lately, if the user lets us see. Android keeps a few days. */
    private fun recentOpens(context: Context): Map<String, Float> {
        if (!canSeeUsage(context)) return emptyMap()
        val now = System.currentTimeMillis()
        val events = context.getSystemService(UsageStatsManager::class.java)
            .queryEvents(now - 10 * 86_400_000L, now) ?: return emptyMap()
        val opens = HashMap<String, Float>()
        val event = UsageEvents.Event()
        var last = ""
        while (events.getNextEvent(event)) {
            if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED || event.packageName == last) continue
            last = event.packageName
            opens.merge(last, 1f, Float::plus)
        }
        return opens
    }

    fun pick(activity: Activity, title: String, onPick: (SearchApp) -> Unit) = refresh(activity) {
        if (activity.isDestroyed) return@refresh
        val apps = all
        val adapter = AppAdapter(activity).apply { rows = apps }
        val search = EditText(activity).apply {
            setHint(R.string.search_apps)
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable) {
                    adapter.rows = apps.filter { it.label.contains(s.trim(), true) }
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
        list.setOnItemClickListener { _, _, i, _ -> dialog.dismiss(); onPick(adapter.rows[i]) }
    }
}

class AppAdapter(private val context: Context) : BaseAdapter() {
    var rows: List<SearchApp> = emptyList()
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
        (view.getChildAt(0) as ImageView).setImageDrawable(Apps.icon(context, row.component))
        (view.getChildAt(1) as TextView).text = row.label
        return view
    }
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
