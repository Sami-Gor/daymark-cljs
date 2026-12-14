package io.github.sami_gor.daymark.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.widget.RemoteViews
import io.github.sami_gor.daymark.MainActivity
import io.github.sami_gor.daymark.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Home-screen widget. Android requires an AppWidgetProvider, so this stays
 * native; the text it renders is the coordinate-free snapshot that
 * ClojureScript already restricted to `daymark.voice.widget/snapshot-keys`.
 * Only the "Updated 14:02 / Out of date" freshness line is computed here,
 * because it depends on the clock at render time and not on the forecast.
 */
class DaymarkWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (id in appWidgetIds) {
            manager.updateAppWidget(id, views(context, prefs))
        }
    }

    private fun views(context: Context, prefs: SharedPreferences): RemoteViews =
        RemoteViews(context.packageName, R.layout.daymark_widget).apply {
            setTextViewText(R.id.widget_place, prefs.getString("placeLabel", null)?.ifBlank { "Daymark" } ?: "Daymark")
            setTextViewText(R.id.widget_temp, prefs.getString("tempFormatted", null)?.ifBlank { "—" } ?: "—")
            setTextViewText(R.id.widget_condition, prefs.getString("conditionLabel", null).orEmpty())
            setTextViewText(R.id.widget_cue, prefs.getString("dayCue", null).orEmpty())
            setTextViewText(R.id.widget_updated, freshness(prefs.getString("updatedAtIso", null)))
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }

    private fun freshness(iso: String?): String {
        val at = iso?.let(::parseIso) ?: return "Open Daymark"
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(at))
        return if (System.currentTimeMillis() - at > STALE_MS) "Out of date · $clock" else "Updated $clock"
    }

    /** `updatedAtIso` is `Date.toISOString()`; offsets are accepted too. */
    private fun parseIso(iso: String): Long? =
        listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        ).firstNotNullOfOrNull { shape ->
            runCatching {
                SimpleDateFormat(shape, Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }
                    .parse(iso)
            }.getOrNull()?.time
        }

    companion object {
        const val PREFS = "daymark_widget_snapshot"
        private const val STALE_MS = 3L * 60L * 60L * 1000L
    }
}
