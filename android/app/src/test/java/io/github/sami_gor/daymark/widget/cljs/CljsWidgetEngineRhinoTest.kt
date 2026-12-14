package io.github.sami_gor.daymark.widget.cljs

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.io.File

/**
 * JVM-only smoke test for the widget decision engine on the shipped Rhino path.
 *
 * `CljsWidgetEngine` cannot be instantiated here because it needs Android
 * `Context.assets` and `android.util.Log`, so this test mirrors
 * [CljsWidgetBundleTest]: it reads the tracked asset from
 * `src/main/assets/widget/daymark-widget.js`, bootstraps a CommonJS-ish scope,
 * and calls `exports.render(inputJson)` across the capacity tiers.
 *
 * The input is the canonical v3.0 enriched widget snapshot (including the
 * structured stats/hourly payload). The tracked asset may lag the
 * ClojureScript source until a fresh `shadow-cljs release widget` is copied
 * into `src/main/assets`, so assertions deliberately stay structural: the
 * render must succeed, produce valid JSON, and expose the same view-model
 * blocks for slim and rich bundles alike.
 */
class CljsWidgetEngineRhinoTest {

    private val bundle = File("src/main/assets/widget/daymark-widget.js")

    // Fixed instant: 2026-12-13T14:12:00Z, ~52 s before `now`, i.e. fresh.
    private val now = 1797171172062L
    private val updatedAtIso = "2026-12-13T14:12:00Z"

    private fun bundleSource(): String = bundle.readText()

    /** A realistic enriched v3.0 snapshot. Coordinates are intentionally absent. */
    private fun richSnapshot(): JSONObject = JSONObject()
        .put("placeLabel", "London")
        .put("tempFormatted", "10°")
        .put("conditionLabel", "Overcast")
        .put("dayCue", "Cloudy this afternoon")
        .put("updatedAtIso", updatedAtIso)
        .put("unit", "c")
        .put("locale", "en-GB")
        .put("temperatureC", 9.8)
        .put("feelsLikeC", 6.9)
        .put("humidity", 71)
        .put("windKmh", 11.9)
        .put("windDirectionDegrees", 268)
        .put("rainProbability", 0)
        .put("rainfallMm", 0.0)
        .put("uvIndex", 0.1)
        .put("aqi", 29)
        .put("aqiLabel", "Good")
        .put("pressureHpa", 1019.3)
        .put("visibilityKm", 13.08)
        .put("weatherCode", 3)
        .put("sunrise", "2026-12-13T07:57")
        .put("sunset", "2026-12-13T15:51")
        .put(
            "hourly",
            JSONArray()
                .put(hourly("2026-12-13T14:00", 9.8, 0))
                .put(hourly("2026-12-13T15:00", 9.5, 0))
                .put(hourly("2026-12-13T16:00", 9.1, 10))
                .put(hourly("2026-12-13T17:00", 8.6, 10))
        )

    private fun hourly(time: String, temperatureC: Double, rain: Int): JSONObject = JSONObject()
        .put("time", time)
        .put("temperatureC", temperatureC)
        .put("precipitationProbability", rain)

    private fun input(width: Int, height: Int): String = JSONObject()
        .put("now", now)
        .put("options", JSONObject().put("width", width).put("height", height))
        .put("stats", "temperature,feels_like,humidity,wind,rain_probability,hourly,uv_index,sun")
        .put("weather", richSnapshot())
        .toString()

    private fun render(inputJson: String): JSONObject {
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
            val out = render.call(cx, scope, exports, arrayOf<Any>(inputJson)) as String
            return JSONObject(out)
        } finally {
            Context.exit()
        }
    }

    private fun assertStructuredModel(model: JSONObject, expectedCapacity: Int) {
        assertEquals(expectedCapacity, model.getInt("capacity"))
        assertTrue("capacity must be a supported tier", model.getInt("capacity") in setOf(2, 6, 12))

        val place = model.getJSONObject("place")
        assertTrue("place.text must be present", place.has("text"))
        assertTrue("place.text must be a string", place.get("text") is String)
        assertTrue("place.visible must be a boolean", place.get("visible") is Boolean)
        assertTrue("place.isDefault must be a boolean", place.get("isDefault") is Boolean)

        val temp = model.getJSONObject("temp")
        assertTrue("temp.text must be a string", temp.get("text") is String)
        assertTrue("temp.text must not be empty", (temp.get("text") as String).isNotEmpty())

        val status = model.getJSONObject("status")
        assertTrue("status.key must be a string", status.get("key") is String)
        val statusKey = status.getString("key")
        assertTrue("unexpected status key: $statusKey", statusKey.startsWith("widget_status_"))
        assertTrue("status.visible must be a boolean", status.get("visible") is Boolean)
        assertTrue("status.arg must be present", status.has("arg"))

        val hourly = model.getJSONObject("hourly")
        assertTrue("hourly.visible must be a boolean", hourly.get("visible") is Boolean)
        val slots = hourly.getJSONArray("slots")
        assertTrue("hourly slots should be an array", slots.length() in 0..4)
        for (i in 0 until slots.length()) {
            val slot = slots.getJSONObject(i)
            assertTrue("slot $i time", slot.get("time") is String)
            assertTrue("slot $i temp", slot.get("temp") is String)
            assertTrue("slot $i rain", slot.get("rain") is String)
        }

        val stats = model.getJSONArray("stats")
        for (i in 0 until stats.length()) {
            val stat = stats.getJSONObject(i)
            assertTrue("stat $i index", stat.get("index") is Int)
            assertTrue("stat $i labelKey", stat.get("labelKey") is String)
            assertTrue("stat $i value", stat.get("value") is String)
            assertTrue("stat $i visible", stat.get("visible") is Boolean)
        }

        // Rich bundles render the v3 snapshot strings; slim bundles fall back
        // to an empty/default place. Only check the rich values when present.
        if (!place.getBoolean("isDefault")) {
            assertEquals("London", place.getString("text"))
        }
        if (statusKey == "widget_status_updated") {
            assertTrue("fresh snapshot should expose a clock time", !status.optString("arg", "").isEmpty())
        }
    }

    @Test
    fun smallWidgetRendersRichSnapshotAsCapacityTwo() {
        assertStructuredModel(render(input(176, 124)), 2)
    }

    @Test
    fun mediumWidgetRendersRichSnapshotAsCapacitySix() {
        assertStructuredModel(render(input(368, 194)), 6)
    }

    @Test
    fun largeWidgetRendersRichSnapshotAsCapacityTwelve() {
        assertStructuredModel(render(input(480, 480)), 12)
    }

    /** The v3 snapshot must stay coordinate-free before it reaches the script. */
    @Test
    fun richSnapshotInputCarriesNoCoordinates() {
        val snapshot = richSnapshot()
        for (key in listOf("lat", "lon", "latitude", "longitude")) {
            assertFalse("snapshot must not contain $key", snapshot.has(key))
        }
    }

    /** Extends the existing ES5/Intl guard to the v3 snapshot path. */
    @Test
    fun bundleIsEs5AndHasNoIntl() {
        val source = bundleSource()
        assertFalse("bundle must not contain ES6 declarations", Regex("\\b(const|let)\\s").containsMatchIn(source))
        assertFalse("bundle must not reference Intl", source.contains("Intl"))
        assertFalse("bundle must not reference toLocaleString", source.contains("toLocaleString"))
    }

    /** Rendering must be cheap enough for the receiver's deadline. */
    @Test
    fun repeatedRendersAreFast() {
        val started = System.currentTimeMillis()
        repeat(3) { assertStructuredModel(render(input(368, 194)), 6) }
        val elapsed = System.currentTimeMillis() - started
        assertTrue("three renders took ${elapsed}ms (budget 2000ms)", elapsed < 2000)
    }
}
