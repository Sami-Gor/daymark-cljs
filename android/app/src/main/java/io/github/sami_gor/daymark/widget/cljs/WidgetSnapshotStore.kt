package io.github.sami_gor.daymark.widget.cljs

import android.content.Context
import org.json.JSONObject

/**
 * Reads the weather snapshot the application already saved.
 *
 * The widget never fetches weather and never stores coordinates. The active
 * contract is the coordinate-free v3.0 snapshot written by
 * `DaymarkVoicePlugin.updateSnapshot` under `daymark_widget_snapshot`
 * (`placeLabel`, `tempFormatted`, `conditionLabel`, `dayCue`, `updatedAtIso`,
 * `unit`, `locale`). The released v2.5 `daymark_widget_data` → `weather` JSON
 * is still read as a fallback for installs that have not pushed a v3 snapshot.
 */
object WidgetSnapshotStore {

    const val PREFS = "daymark_widget_data"
    const val KEY = "weather"
    const val SNAPSHOT_PREFS = "daymark_widget_snapshot"

    private val SNAPSHOT_KEYS = listOf(
        "placeLabel", "tempFormatted", "conditionLabel", "dayCue",
        "updatedAtIso", "unit", "locale",
    )

    /** Raw snapshot JSON, or null when the application has not saved one. */
    fun load(context: Context): String? {
        val snapshot = context.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)
        val current = JSONObject()
        SNAPSHOT_KEYS.forEach { key ->
            snapshot.getString(key, null)?.let { current.put(key, it) }
        }
        if (current.length() > 0) return current.toString()

        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return null
        val trimmed = raw.trim()
        return if (trimmed.isEmpty() || trimmed == "null") null else trimmed
    }
}
