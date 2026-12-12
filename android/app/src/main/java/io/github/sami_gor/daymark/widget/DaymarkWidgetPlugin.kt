package io.github.sami_gor.daymark.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

@CapacitorPlugin(name = "DaymarkWidget")
class DaymarkWidgetPlugin : Plugin() {
    @PluginMethod
    fun updateSnapshot(call: PluginCall) {
        val data = call.data
        for (forbidden in FORBIDDEN_KEYS) {
            if (data.has(forbidden)) {
                call.reject("Widget snapshots cannot include coordinates")
                return
            }
        }
        val snapshot = mapOf(
            "placeLabel" to data.optString("placeLabel", ""),
            "tempFormatted" to data.optString("tempFormatted", ""),
            "conditionLabel" to data.optString("conditionLabel", ""),
            "dayCue" to data.optString("dayCue", ""),
            "updatedAtIso" to data.optString("updatedAtIso", ""),
            "unit" to data.optString("unit", ""),
            "locale" to data.optString("locale", ""),
        )
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .apply {
                snapshot.forEach { (key, value) -> putString(key, value) }
            }
            .apply()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, DaymarkWidgetProvider::class.java))
        val update = Intent(context, DaymarkWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(update)
        call.resolve()
    }

    companion object {
        const val PREFS = "daymark_widget_snapshot"
        val FORBIDDEN_KEYS = listOf("lat", "lon", "latitude", "longitude")
    }
}
