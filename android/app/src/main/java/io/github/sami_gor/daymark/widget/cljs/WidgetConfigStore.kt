package io.github.sami_gor.daymark.widget.cljs

import android.content.Context
import android.content.SharedPreferences
import io.github.sami_gor.daymark.R

/**
 * The twelve statistics a widget instance can show, in the released v2.5
 * order and preference-key vocabulary. The ClojureScript core owns the
 * rendering decision; this list exists only to drive the configuration UI.
 */
object WidgetStats {

    data class Stat(val key: String, val labelRes: Int)

    private val temperature = Stat("temperature", R.string.widget_stat_temperature)
    private val feelsLike = Stat("feels_like", R.string.widget_stat_feels_like)
    private val humidity = Stat("humidity", R.string.widget_stat_humidity)
    private val wind = Stat("wind", R.string.widget_stat_wind)
    private val rain = Stat("rain_probability", R.string.widget_stat_rain)
    private val hourly = Stat("hourly", R.string.widget_stat_hourly)
    private val rainfall = Stat("rainfall", R.string.widget_stat_rainfall)
    private val uv = Stat("uv_index", R.string.widget_stat_uv)
    private val air = Stat("air_quality", R.string.widget_stat_air)
    private val pressure = Stat("pressure", R.string.widget_stat_pressure)
    private val visibility = Stat("visibility", R.string.widget_stat_visibility)
    private val sun = Stat("sun", R.string.widget_stat_sun)

    val all: List<Stat> = listOf(
        temperature, feelsLike, humidity, wind, rain, hourly,
        rainfall, uv, air, pressure, visibility, sun
    )

    val defaults: List<Stat> = listOf(
        temperature, feelsLike, humidity, wind, rain, hourly, uv, sun
    )

    fun parse(serialized: String?): MutableList<Stat> {
        if (serialized == null) return defaults.toMutableList()
        val byKey = all.associateBy { it.key }
        val result = mutableListOf<Stat>()
        for (token in serialized.split(",")) {
            val match = byKey[token.trim()] ?: continue
            if (match !in result) result.add(match)
        }
        return result
    }

    fun serialize(stats: List<Stat>): String =
        stats.map { it.key }.distinct().joinToString(",")
}

/** Per-widget-instance statistic configuration. Not a weather or location store. */
object WidgetConfigStore {

    private const val PREFS = "daymark_widgets"
    private const val KEY_PREFIX = "stats_"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getStats(context: Context, appWidgetId: Int): List<WidgetStats.Stat> {
        val key = KEY_PREFIX + appWidgetId
        if (!prefs(context).contains(key)) return WidgetStats.defaults
        return WidgetStats.parse(prefs(context).getString(key, ""))
    }

    /** Raw serialized selection, or null when the instance has never been configured. */
    fun getSerialized(context: Context, appWidgetId: Int): String? =
        prefs(context).getString(KEY_PREFIX + appWidgetId, null)

    fun setStats(context: Context, appWidgetId: Int, stats: List<WidgetStats.Stat>) {
        prefs(context).edit()
            .putString(KEY_PREFIX + appWidgetId, WidgetStats.serialize(stats))
            .apply()
    }

    fun delete(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(KEY_PREFIX + appWidgetId).apply()
    }
}
