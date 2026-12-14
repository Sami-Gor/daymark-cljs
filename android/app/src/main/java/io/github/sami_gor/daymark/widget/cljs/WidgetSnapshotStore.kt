package io.github.sami_gor.daymark.widget.cljs

import android.content.Context

/**
 * Reads the weather snapshot the application already saved.
 *
 * The widget never fetches weather and never stores coordinates. Contract
 * carried over unchanged from the released v2.5 widget: one JSON string under
 * `weather` in `daymark_widget_data`.
 */
object WidgetSnapshotStore {

    const val PREFS = "daymark_widget_data"
    const val KEY = "weather"

    /** Raw snapshot JSON, or null when the application has not saved one. */
    fun load(context: Context): String? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return null
        val trimmed = raw.trim()
        return if (trimmed.isEmpty() || trimmed == "null") null else trimmed
    }
}
