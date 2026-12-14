package io.github.sami_gor.daymark.widget.cljs

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.ListView
import android.widget.TextView
import io.github.sami_gor.daymark.R

/**
 * Per-instance statistic configuration, ported from the released v2.5 widget.
 *
 * Same layout, same copy, same ordering semantics: the arrows change priority,
 * and the chosen order is what the widget shows first when it is small.
 * Saving never fetches weather.
 */
class WidgetConfigureActivity : android.app.Activity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val order = mutableListOf<WidgetStats.Stat>()
    private val selected = mutableSetOf<WidgetStats.Stat>()
    private lateinit var adapter: ConfigAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        setContentView(R.layout.widget_configure)
        title = getString(R.string.widget_config_title)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val saved = WidgetConfigStore.getStats(this, appWidgetId)
        selected.addAll(saved)
        order.addAll(saved)
        for (stat in WidgetStats.all) if (stat !in order) order.add(stat)

        adapter = ConfigAdapter()
        findViewById<ListView>(R.id.widget_config_list).adapter = adapter
        findViewById<Button>(R.id.widget_config_save).setOnClickListener { save() }
        findViewById<Button>(R.id.widget_config_cancel).setOnClickListener { finish() }
    }

    private fun save() {
        val chosen = order.filter { it in selected }
        WidgetConfigStore.setStats(this, appWidgetId, chosen)
        val manager = AppWidgetManager.getInstance(this)
        CljsWidgetProvider.update(context = this, manager = manager, appWidgetId = appWidgetId)

        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_OK, result)
        finish()
    }

    private fun move(from: Int, delta: Int) {
        val to = from + delta
        if (from !in order.indices || to !in order.indices) return
        val moved = order.removeAt(from)
        order.add(to, moved)
        adapter.notifyDataSetChanged()
    }

    private inner class ConfigAdapter : BaseAdapter() {
        override fun getCount(): Int = order.size
        override fun getItem(position: Int): Any = order[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView
                ?: LayoutInflater.from(this@WidgetConfigureActivity)
                    .inflate(R.layout.widget_configure_row, parent, false)
            val stat = order[position]

            val check = view.findViewById<CheckBox>(R.id.widget_config_check)
            check.setOnCheckedChangeListener(null)
            check.isChecked = stat in selected
            check.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selected.add(stat) else selected.remove(stat)
            }

            view.findViewById<TextView>(R.id.widget_config_label).setText(stat.labelRes)

            val up = view.findViewById<ImageButton>(R.id.widget_config_up)
            up.isEnabled = position > 0
            up.alpha = if (position > 0) 1f else 0.3f
            up.setOnClickListener { move(position, -1) }

            val down = view.findViewById<ImageButton>(R.id.widget_config_down)
            down.isEnabled = position < order.size - 1
            down.alpha = if (position < order.size - 1) 1f else 0.3f
            down.setOnClickListener { move(position, 1) }

            return view
        }
    }
}
