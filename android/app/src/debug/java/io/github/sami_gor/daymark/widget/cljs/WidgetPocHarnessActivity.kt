package io.github.sami_gor.daymark.widget.cljs

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.util.Log
import org.json.JSONObject

/**
 * Phase 0 instrumentation harness.
 *
 * The launcher offers no shell API for adding, resizing or removing a widget
 * (`cmd appwidget` has no shell implementation on API 34), so the PoC drives
 * widget lifecycle through this tiny exported Activity:
 *
 *   adb shell am start -n io.github.sami_gor.daymark/.widget.cljs.WidgetPocHarnessActivity \
 *       --es action pin
 *   ... --es action refresh
 *   ... --es action scenario --es value stale
 *   ... --es action report
 *
 * It is a test surface only; it does not change widget behaviour.
 */
class WidgetPocHarnessActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent.getStringExtra("action") ?: "report"
        val value = intent.getStringExtra("value")
        when (action) {
            "pin" -> pin()
            "refresh" -> refresh()
            "scenario" -> scenario(value)
            "stats" -> stats(value)
            "size" -> size(intent.getIntExtra("w", 0), intent.getIntExtra("h", 0))
            "perf" -> perf(intent.getIntExtra("n", 5))
            "report" -> report()
            else -> Log.w(CljsWidgetEngine.TAG, "unknown harness action: $action")
        }
        finish()
    }

    private fun pin() {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, CljsWidgetProvider::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            val ok = manager.requestPinAppWidget(provider, null, null)
            Log.i(CljsWidgetEngine.TAG, "pin request accepted=$ok")
        } else {
            Log.w(CljsWidgetEngine.TAG, "launcher does not support pin requests")
        }
    }

    private fun refresh() {
        CljsWidgetProvider.updateAll(this)
        Log.i(CljsWidgetEngine.TAG, "refresh requested")
    }

    private fun scenario(value: String?) {
        getSharedPreferences(CljsWidgetProvider.PREFS, MODE_PRIVATE).edit()
            .putString("scenario", value ?: "live").apply()
        CljsWidgetProvider.updateAll(this)
        Log.i(CljsWidgetEngine.TAG, "scenario=${value ?: "live"}")
    }

    /** Override the per-instance statistic selection for the first widget id. */
    private fun stats(value: String?) {
        val manager = AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(ComponentName(this, CljsWidgetProvider::class.java))
        if (ids.isEmpty()) {
            Log.w(CljsWidgetEngine.TAG, "no PoC widget instance to configure")
            return
        }
        getSharedPreferences("daymark_widgets", MODE_PRIVATE).edit()
            .putString("stats_${ids[0]}", value ?: "").apply()
        CljsWidgetProvider.updateAll(this)
        Log.i(CljsWidgetEngine.TAG, "stats[${ids[0]}]=$value")
    }

    /**
     * Warm-update benchmark. Runs inside one process, with no Activity start
     * overhead, so the numbers describe the receiver path the launcher uses.
     */
    private fun perf(count: Int) {
        val manager = AppWidgetManager.getInstance(this)
        val ids = CljsWidgetProvider.ids(this)
        if (ids.isEmpty()) {
            Log.w(CljsWidgetEngine.TAG, "no PoC widget instance to benchmark")
            return
        }
        for (i in 1..count) {
            CljsWidgetProvider.update(this, manager, ids[0])
            val last = getSharedPreferences(CljsWidgetProvider.PREFS, MODE_PRIVATE)
                .getString("last", "{}")
            Log.i(CljsWidgetEngine.TAG, "perf#$i $last")
        }
    }

    /**
     * Drive the size-tier logic deterministically. The launcher owns real
     * options, and cannot express tiers 8 and 12 on this device, so the harness
     * writes the same option bundle the host would send.
     */
    private fun size(width: Int, height: Int) {
        val manager = AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(ComponentName(this, CljsWidgetProvider::class.java))
        if (ids.isEmpty()) {
            Log.w(CljsWidgetEngine.TAG, "no PoC widget instance to size")
            return
        }
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height)
        }
        manager.updateAppWidgetOptions(ids[0], options)
        CljsWidgetProvider.updateAll(this)
        Log.i(CljsWidgetEngine.TAG, "size=${width}x$height for widget ${ids[0]}")
    }

    private fun report() {
        val prefs = getSharedPreferences(CljsWidgetProvider.PREFS, MODE_PRIVATE)
        Log.i(CljsWidgetEngine.TAG, "report=${prefs.getString("last", "{}")}")
    }
}
