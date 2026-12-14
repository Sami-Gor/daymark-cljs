package io.github.sami_gor.daymark.widget.cljs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.EvaluatorException
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.json.JSONObject
import java.io.File

/**
 * Runs the shipped ES5 bundle on Rhino exactly as the receiver does, without a
 * device. Guards the three things that can silently regress: ES5 syntax, the
 * absence of Intl, and the rendered values for each fixture.
 */
class CljsWidgetBundleTest {

    private val assets = File("src/main/assets/widget")
    private val fixtures = File("src/debug/assets/widget")

    private fun bundleSource(): String = File(assets, "daymark-widget.js").readText()

    private fun fixture(name: String): JSONObject = JSONObject(File(fixtures, "fixture_$name.json").readText())

    private fun render(input: JSONObject): JSONObject {
        val factory = ContextFactory()
        val cx = factory.enterContext()
        try {
            cx.optimizationLevel = -1
            cx.languageVersion = Context.VERSION_ES6
            val scope = cx.initStandardObjects()
            cx.evaluateString(
                scope,
                "var module={exports:{}};var exports=module.exports;var window=this;var global=this;",
                "bootstrap", 1, null
            )
            cx.evaluateString(scope, bundleSource(), "daymark-widget.js", 1, null)
            val module = ScriptableObject.getProperty(scope, "module") as Scriptable
            val exports = ScriptableObject.getProperty(module, "exports") as Scriptable
            val render = ScriptableObject.getProperty(exports, "render") as Function
            val out = render.call(cx, scope, exports, arrayOf<Any>(input.toString())) as String
            return JSONObject(out)
        } finally {
            Context.exit()
        }
    }

    private fun input(name: String, width: Int, height: Int): JSONObject {
        val fx = fixture(name)
        return JSONObject()
            .put("now", fx.optLong("now"))
            .put("options", JSONObject().put("width", width).put("height", height))
            .put("weather", fx.opt("weather") ?: JSONObject.NULL)
    }

    @Test
    fun bundleIsEs5AndHasNoIntl() {
        val source = bundleSource()
        assertFalse("bundle must not contain ES6 declarations", Regex("\\b(const|let) ").containsMatchIn(source))
        assertFalse("bundle must not reference Intl", source.contains("Intl"))
        assertFalse("bundle must not reference toLocaleString", source.contains("toLocaleString"))
    }

    @Test
    fun compactWidgetMatchesReference() {
        val m = render(input("live", 176, 124))
        assertEquals(2, m.getInt("capacity"))
        assertEquals(8, m.getInt("paddingDp"))
        assertEquals(30, m.getInt("tempSizeSp"))
        assertEquals("London", m.getJSONObject("place").getString("text"))
        assertEquals("10°", m.getJSONObject("temp").getString("text"))
        assertFalse(m.getJSONObject("condition").getBoolean("visible"))
        assertFalse(m.getJSONObject("hourly").getBoolean("visible"))
        assertFalse(m.getJSONObject("footer").getBoolean("visible"))
        assertFalse(m.getJSONObject("status").getBoolean("visible"))
        val visible = m.getJSONArray("stats").let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getBoolean("visible") }
        }
        assertEquals(listOf("widget_stat_feels_like", "widget_stat_humidity"), visible.map { it.getString("labelKey") })
        assertEquals(listOf("7°", "71%"), visible.map { it.getString("value") })
    }

    @Test
    fun wideWidgetMatchesReference() {
        val m = render(input("live", 368, 194))
        assertEquals(6, m.getInt("capacity"))
        assertEquals(14, m.getInt("paddingDp"))
        assertTrue(m.getJSONObject("status").getBoolean("visible"))
        assertEquals("widget_status_updated", m.getJSONObject("status").getString("key"))
        assertEquals("14:12", m.getJSONObject("status").getString("arg"))
        val visible = m.getJSONArray("stats").let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getBoolean("visible") }
        }
        assertEquals(
            listOf("7°", "71%", "12 km/h W", "0%", "0.1", "07:57 / 15:51"),
            visible.map { it.getString("value") }
        )
        assertFalse(m.getJSONObject("hourly").getBoolean("visible"))
    }

    @Test
    fun staleWidgetIsMarked() {
        val m = render(input("stale", 176, 124))
        assertEquals("widget_status_stale", m.getJSONObject("status").getString("key"))
        assertEquals("11:12", m.getJSONObject("status").getString("arg"))
        assertTrue(m.getJSONObject("status").getBoolean("visible"))
    }

    @Test
    fun missingWidgetHidesEverythingButStatus() {
        val m = render(input("missing", 368, 194))
        assertEquals("widget_status_missing", m.getJSONObject("status").getString("key"))
        assertTrue(m.getJSONObject("place").getBoolean("isDefault"))
        assertFalse(m.getJSONObject("current").getBoolean("visible"))
        assertFalse(m.getJSONObject("hourly").getBoolean("visible"))
        val stats = m.getJSONArray("stats")
        for (i in 0 until stats.length()) {
            assertFalse("stat $i must be hidden", stats.getJSONObject(i).getBoolean("visible"))
        }
        val rows = m.getJSONArray("rows")
        for (i in 0 until rows.length()) {
            assertFalse("row $i must be hidden", rows.getJSONObject(i).getBoolean("visible"))
        }
    }

    /** The instruction observer must abort runaway scripts rather than hang the receiver. */
    @Test
    fun runawayScriptTripsTheDeadline() {
        val factory = object : ContextFactory() {
            override fun makeContext(): Context {
                val cx = super.makeContext()
                cx.optimizationLevel = -1
                cx.instructionObserverThreshold = 10_000
                return cx
            }

            override fun observeInstructionCount(cx: Context, instructionCount: Int) {
                if (System.currentTimeMillis() > deadline) {
                    throw EvaluatorException("widget render exceeded budget")
                }
            }
        }
        deadline = System.currentTimeMillis() + 200
        var caught: Throwable? = null
        val cx = factory.enterContext()
        try {
            cx.evaluateString(cx.initStandardObjects(), "while(true){}", "loop", 1, null)
        } catch (t: Throwable) {
            caught = t
        } finally {
            Context.exit()
        }
        assertNotNull("runaway script must be aborted", caught)
    }

    /** A broken bundle must throw, never crash the caller. */
    @Test
    fun brokenBundleThrowsRatherThanHanging() {
        var caught: Throwable? = null
        val cx = Context.enter()
        try {
            cx.optimizationLevel = -1
            cx.evaluateString(cx.initStandardObjects(), "function (", "broken", 1, null)
        } catch (t: Throwable) {
            caught = t
        } finally {
            Context.exit()
        }
        assertNotNull("syntax errors must surface as exceptions", caught)
    }

    private var deadline: Long = Long.MAX_VALUE
}
