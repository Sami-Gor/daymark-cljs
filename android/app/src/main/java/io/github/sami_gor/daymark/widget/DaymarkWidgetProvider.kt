package io.github.sami_gor.daymark.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.sami_gor.daymark.MainActivity
import io.github.sami_gor.daymark.R
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class DaymarkWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(DaymarkWidgetPlugin.PREFS, Context.MODE_PRIVATE)
        for (id in appWidgetIds) {
            manager.updateAppWidget(id, views(context, prefs))
        }
    }

    private fun views(context: Context, prefs: android.content.SharedPreferences): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.daymark_widget)
        val place = prefs.getString("placeLabel", null)
        val temp = prefs.getString("tempFormatted", null)
        val condition = prefs.getString("conditionLabel", null)
        val cue = prefs.getString("dayCue", null)
        val updated = prefs.getString("updatedAtIso", null)
        views.setTextViewText(R.id.widget_place, place?.takeIf { it.isNotBlank() } ?: "Daymark")
        views.setTextViewText(R.id.widget_temp, temp?.takeIf { it.isNotBlank() } ?: "—")
        views.setTextViewText(R.id.widget_condition, condition.orEmpty())
        views.setTextViewText(R.id.widget_cue, cue.orEmpty())
        views.setTextViewText(R.id.widget_updated, freshness(updated))
        val open = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        return views
    }

    private fun freshness(iso: String?): String {
        val parsed = parseIso(iso) ?: return "Open Daymark"
        val ageMs = System.currentTimeMillis() - parsed
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(parsed))
        return if (ageMs > STALE_MS) "Out of date · $clock" else "Updated $clock"
    }

    private fun parseIso(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = TimeZone.getTimeZone("UTC")
                return format.parse(iso)?.time
            } catch (_: ParseException) {
                // Try the next ISO shape.
            }
        }
        return null
    }

    companion object {
        private const val STALE_MS = 3L * 60L * 60L * 1000L
    }
}
