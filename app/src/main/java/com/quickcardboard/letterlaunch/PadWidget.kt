package com.quickcardboard.letterlaunch

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** The see-through widget. Tapping it opens the full-screen pad; [PadService] makes it drawable. */
class PadWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        fun component(context: Context) = ComponentName(context, PadWidget::class.java)

        fun refresh(context: Context) =
            AppWidgetManager.getInstance(context).updateAppWidget(component(context), views(context))

        private fun views(context: Context) = RemoteViews(context.packageName, R.layout.widget).apply {
            setInt(R.id.pad, "setBackgroundResource",
                if (Store.get(context).showOutline) R.drawable.outline else android.R.color.transparent)
            setOnClickPendingIntent(R.id.pad, PendingIntent.getActivity(
                context, 0, Intent(context, DrawActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
    }
}
