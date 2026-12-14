package io.github.sami_gor.daymark.widget.cljs

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import io.github.sami_gor.daymark.BuildConfig
import io.github.sami_gor.daymark.MainActivity
import io.github.sami_gor.daymark.R
import org.json.JSONObject

/**
 * Daymark weather widget, decided by ClojureScript running on Rhino.
 *
 * Visual layer: the released v2.5 layout and drawables, unchanged.
 * Decision layer: `daymark/widget/core.cljs`, compiled to ES5 and executed in
 * this receiver's process — capacity tier, statistic selection and order,
 * visibility, formatting and freshness are all decided there.
 *
 * The widget never fetches weather and never touches location. It renders the
 * snapshot the application already saved.
 */
class CljsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) update(context, manager, id)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        update(context, manager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) WidgetConfigStore.delete(context, id)
        if (ids(context).isEmpty()) {
            context.getSharedPreferences(WidgetSnapshotStore.PREFS, Context.MODE_PRIVATE)
                .edit().remove(WidgetSnapshotStore.KEY).apply()
            context.getSharedPreferences(WidgetSnapshotStore.SNAPSHOT_PREFS, Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
    }

    private fun renderAndBind(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val totalStart = System.currentTimeMillis()
        val options = manager.getAppWidgetOptions(appWidgetId)
        val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0

        val snapshot = resolveSnapshot(context)
        val stats = WidgetConfigStore.getSerialized(context, appWidgetId)

        val input = buildInput(snapshot, width, height, stats)
        val result = CljsWidgetEngine.render(context, input)

        if (result.modelJson == null) {
            Log.e(CljsWidgetEngine.TAG, "render returned no model: ${result.error}")
            report(context, width, height, -1, result, System.currentTimeMillis() - totalStart,
                "error:${result.error}")
            manager.updateAppWidget(appWidgetId, fallback(context, appWidgetId))
            return
        }

        val model = JSONObject(result.modelJson)
        manager.updateAppWidget(appWidgetId, bind(context, model, appWidgetId))

        val total = System.currentTimeMillis() - totalStart
        Log.i(
            CljsWidgetEngine.TAG,
            "widget=$appWidgetId size=${width}x$height capacity=${model.optInt("capacity")} " +
                "cold=${result.coldMs}ms eval=${result.evalMs}ms call=${result.callMs}ms total=${total}ms"
        )
        report(context, width, height, model.optInt("capacity"), result, total, "ok")
    }

    /**
     * Production path: the snapshot the application already saved.
     *
     * Fixture scenarios exist only for deterministic tests. The whole branch is
     * guarded by [BuildConfig.DEBUG], which is a compile-time `false` in release,
     * so R8 removes the branch, its preference read and
     * [CljsWidgetEngine.fixture] from the shipped dex.
     */
    private fun resolveSnapshot(context: Context): JSONObject {
        if (BuildConfig.DEBUG) {
            val scenario = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(SCENARIO_KEY, SCENARIO_AUTO) ?: SCENARIO_AUTO
            if (scenario != SCENARIO_AUTO) {
                val fixture = JSONObject(CljsWidgetEngine.fixture(context, scenario))
                return JSONObject()
                    .put("now", fixture.optLong("now", System.currentTimeMillis()))
                    .put("weather", fixture.opt("weather") ?: JSONObject.NULL)
            }
        }
        val live = WidgetSnapshotStore.load(context)
        return JSONObject()
            .put("now", System.currentTimeMillis())
            .put("weather", if (live == null) JSONObject.NULL else JSONObject(live))
    }

    private fun buildInput(
        snapshot: JSONObject, width: Int, height: Int, stats: String?
    ): String {
        snapshot.put("options", JSONObject().put("width", width).put("height", height))
        if (stats != null) snapshot.put("stats", stats)
        return snapshot.toString()
    }

    /** One stat cell: the container toggled by visibility, plus its label and value. */
    private data class StatCell(val container: Int, val label: Int, val value: Int)

    /** One hourly column: time, temperature and rain chance, toggled together. */
    private data class HourlySlot(val time: Int, val temp: Int, val rain: Int)

    /** Single place where a boolean becomes the RemoteViews visibility flag. */
    private fun RemoteViews.show(id: Int, visible: Boolean) {
        setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
    }

    private fun bind(context: Context, model: JSONObject, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_weather)
        val density = context.resources.displayMetrics.density
        val padding = dp(model.optInt("paddingDp", 14), density)
        views.setViewPadding(R.id.widget_root, padding, padding, padding, padding)
        views.setTextViewTextSize(
            R.id.widget_temp, TypedValue.COMPLEX_UNIT_SP, model.optInt("tempSizeSp", 38).toFloat()
        )

        val place = model.getJSONObject("place")
        views.setTextViewText(
            R.id.widget_place,
            if (place.optBoolean("isDefault")) context.getString(R.string.widget_place_empty)
            else place.optString("text")
        )

        val status = model.getJSONObject("status")
        val statusVisible = status.optBoolean("visible")
        if (statusVisible) {
            val res = stringRes(context, status.optString("key"))
            val arg = status.optString("arg")
            views.setTextViewText(
                R.id.widget_updated,
                if (arg.isNullOrEmpty()) context.getString(res) else context.getString(res, arg)
            )
        }
        views.show(R.id.widget_updated, statusVisible)

        views.show(R.id.widget_current, model.getJSONObject("current").optBoolean("visible"))
        views.setTextViewText(R.id.widget_temp, model.getJSONObject("temp").optString("text"))
        val condition = model.getJSONObject("condition")
        views.setTextViewText(R.id.widget_condition, condition.optString("text"))
        views.show(R.id.widget_condition, condition.optBoolean("visible"))

        val stats = model.getJSONArray("stats")
        for (index in STAT_CELLS.indices) {
            val cell = STAT_CELLS[index]
            val entry = if (index < stats.length()) stats.optJSONObject(index) else null
            val visible = entry?.optBoolean("visible") == true
            views.show(cell.container, visible)
            if (visible) {
                views.setTextViewText(
                    cell.label,
                    context.getString(stringRes(context, entry!!.optString("labelKey")))
                )
                views.setTextViewText(cell.value, entry.optString("value"))
            }
        }

        val rows = model.getJSONArray("rows")
        for (index in ROW_IDS.indices) {
            val visible = rows.optJSONObject(index)?.optBoolean("visible") == true
            views.show(ROW_IDS[index], visible)
        }

        val hourly = model.getJSONObject("hourly")
        val hourlyVisible = hourly.optBoolean("visible")
        views.show(R.id.widget_hourly, hourlyVisible)
        if (hourlyVisible) {
            val slots = hourly.getJSONArray("slots")
            for (index in HOURLY_SLOTS.indices) {
                val ids = HOURLY_SLOTS[index]
                val slot = if (index < slots.length()) slots.optJSONObject(index) else null
                views.show(ids.time, slot != null)
                views.show(ids.temp, slot != null)
                views.show(ids.rain, slot != null)
                if (slot != null) {
                    views.setTextViewText(ids.time, slot.optString("time"))
                    views.setTextViewText(ids.temp, slot.optString("temp"))
                    views.setTextViewText(ids.rain, slot.optString("rain"))
                }
            }
        }

        val footer = model.getJSONObject("footer")
        views.setTextViewText(R.id.widget_footer, footer.optString("text"))
        views.show(R.id.widget_footer, footer.optBoolean("visible"))

        views.setOnClickPendingIntent(R.id.widget_root, launchIntent(context, appWidgetId))
        return views
    }

    /** Error path: never leave the launcher with a stale or blank RemoteViews. */
    private fun fallback(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_weather)
        views.setTextViewText(R.id.widget_place, context.getString(R.string.widget_place_empty))
        views.setTextViewText(R.id.widget_updated, context.getString(R.string.widget_status_missing))
        views.setViewVisibility(R.id.widget_current, View.GONE)
        views.setViewVisibility(R.id.widget_stats, View.GONE)
        views.setViewVisibility(R.id.widget_hourly, View.GONE)
        views.setViewVisibility(R.id.widget_footer, View.GONE)
        views.setOnClickPendingIntent(R.id.widget_root, launchIntent(context, appWidgetId))
        return views
    }

    private fun launchIntent(context: Context, appWidgetId: Int): PendingIntent {
        val launch = Intent(context, MainActivity::class.java)
        launch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            context, appWidgetId, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun report(
        context: Context, width: Int, height: Int, capacity: Int,
        result: CljsWidgetEngine.RenderResult, totalMs: Long, detail: String
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(
                "last", JSONObject()
                    .put("width", width).put("height", height).put("capacity", capacity)
                    .put("evalMs", result.evalMs).put("callMs", result.callMs)
                    .put("coldMs", result.coldMs).put("totalMs", totalMs)
                    .put("detail", detail.take(160))
                    .toString()
            )
            .apply()
    }

    private fun stringRes(context: Context, key: String): Int {
        val id = context.resources.getIdentifier(key, "string", context.packageName)
        return if (id != 0) id else R.string.widget_status_missing
    }

    private fun dp(value: Int, density: Float): Int = Math.round(value * density)

    companion object {
        const val PREFS = "daymark_widget_poc"
        const val SCENARIO_AUTO = "auto"
        const val SCENARIO_KEY = "scenario"

        fun update(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            CljsWidgetProvider().renderAndBind(context, manager, appWidgetId)
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            for (id in ids(context)) update(context, manager, id)
        }

        fun ids(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context) ?: return IntArray(0)
            return manager.getAppWidgetIds(ComponentName(context, CljsWidgetProvider::class.java))
        }

        private val ROW_IDS = intArrayOf(
            R.id.widget_stat_row_0, R.id.widget_stat_row_1, R.id.widget_stat_row_2,
            R.id.widget_stat_row_3, R.id.widget_stat_row_4, R.id.widget_stat_row_5
        )
        private val CELL_IDS = intArrayOf(
            R.id.widget_stat_cell_0, R.id.widget_stat_cell_1, R.id.widget_stat_cell_2,
            R.id.widget_stat_cell_3, R.id.widget_stat_cell_4, R.id.widget_stat_cell_5,
            R.id.widget_stat_cell_6, R.id.widget_stat_cell_7, R.id.widget_stat_cell_8,
            R.id.widget_stat_cell_9, R.id.widget_stat_cell_10, R.id.widget_stat_cell_11
        )
        private val LABEL_IDS = intArrayOf(
            R.id.widget_stat_label_0, R.id.widget_stat_label_1, R.id.widget_stat_label_2,
            R.id.widget_stat_label_3, R.id.widget_stat_label_4, R.id.widget_stat_label_5,
            R.id.widget_stat_label_6, R.id.widget_stat_label_7, R.id.widget_stat_label_8,
            R.id.widget_stat_label_9, R.id.widget_stat_label_10, R.id.widget_stat_label_11
        )
        private val VALUE_IDS = intArrayOf(
            R.id.widget_stat_value_0, R.id.widget_stat_value_1, R.id.widget_stat_value_2,
            R.id.widget_stat_value_3, R.id.widget_stat_value_4, R.id.widget_stat_value_5,
            R.id.widget_stat_value_6, R.id.widget_stat_value_7, R.id.widget_stat_value_8,
            R.id.widget_stat_value_9, R.id.widget_stat_value_10, R.id.widget_stat_value_11
        )
        private val HOURLY_TIME_IDS = intArrayOf(
            R.id.widget_hourly_0_time, R.id.widget_hourly_1_time,
            R.id.widget_hourly_2_time, R.id.widget_hourly_3_time
        )
        private val HOURLY_TEMP_IDS = intArrayOf(
            R.id.widget_hourly_0_temp, R.id.widget_hourly_1_temp,
            R.id.widget_hourly_2_temp, R.id.widget_hourly_3_temp
        )
        private val HOURLY_RAIN_IDS = intArrayOf(
            R.id.widget_hourly_0_rain, R.id.widget_hourly_1_rain,
            R.id.widget_hourly_2_rain, R.id.widget_hourly_3_rain
        )

        /** [CELL_IDS], [LABEL_IDS] and [VALUE_IDS] zipped once, column per stat cell. */
        private val STAT_CELLS: List<StatCell> = CELL_IDS.indices.map { index ->
            StatCell(CELL_IDS[index], LABEL_IDS[index], VALUE_IDS[index])
        }

        /** The three hourly ID arrays zipped once, one column per slot. */
        private val HOURLY_SLOTS: List<HourlySlot> = HOURLY_TIME_IDS.indices.map { index ->
            HourlySlot(HOURLY_TIME_IDS[index], HOURLY_TEMP_IDS[index], HOURLY_RAIN_IDS[index])
        }
    }
}
