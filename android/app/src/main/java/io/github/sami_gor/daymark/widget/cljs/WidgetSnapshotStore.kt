package io.github.sami_gor.daymark.widget.cljs

import android.content.Context
import org.json.JSONObject

/**
 * Reads the weather snapshot the application already saved.
 *
 * The widget never fetches weather and never stores coordinates. The active
 * contract is the coordinate-free v3.0 snapshot written by
 * `DaymarkVoicePlugin.updateSnapshot` under `daymark_widget_snapshot`:
 * a single typed JSON blob (`snapshot`) so numbers and hourly slots survive
 * intact. Installs upgraded from the earlier slim v3.0 writer still have the
 * seven individual string keys, which are rebuilt here; the released v2.5
 * `daymark_widget_data` → `weather` JSON remains the final fallback.
 */
object WidgetSnapshotStore {

    const val PREFS = "daymark_widget_data"
    const val KEY = "weather"
    const val SNAPSHOT_PREFS = "daymark_widget_snapshot"
    const val SNAPSHOT_KEY = "snapshot"

    private val SLIM_SNAPSHOT_KEYS = listOf(
        "placeLabel", "tempFormatted", "conditionLabel", "dayCue",
        "updatedAtIso", "unit", "locale",
    )

    /** Raw snapshot JSON, or null when the application has not saved one. */
    fun load(context: Context): String? {
        val snapshot = context.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)

        snapshot.getString(SNAPSHOT_KEY, null)?.let { blob ->
            val trimmed = blob.trim()
            if (trimmed.isNotEmpty() && trimmed != "null") {
                runCatching { JSONObject(trimmed) }.getOrNull()?.let { return it.toString() }
            }
        }

        // Slim v3.0 installs stored one string per field.
        val legacy = JSONObject()
        SLIM_SNAPSHOT_KEYS.forEach { key ->
            snapshot.getString(key, null)?.let { legacy.put(key, it) }
        }
        if (legacy.length() > 0) return legacy.toString()

        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return null
        val trimmed = raw.trim()
        return if (trimmed.isEmpty() || trimmed == "null") null else trimmed
    }
}
