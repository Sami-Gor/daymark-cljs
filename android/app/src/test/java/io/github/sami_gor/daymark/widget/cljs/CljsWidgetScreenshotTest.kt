package io.github.sami_gor.daymark.widget.cljs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.app.Activity
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Emulator-free widget screenshots: the real Rhino bundle renders the view
 * model, the real `CljsWidgetProvider.bind` builds RemoteViews, and Robolectric
 * native graphics rasterises the inflated layout at exact dp sizes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w480dp-h480dp-xxhdpi")
class CljsWidgetScreenshotTest {

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(
            changeThreshold = 0.01f,
            imageComparator = SimpleImageComparator(maxDistance = 0.01f, hShift = 2, vShift = 2),
        ),
    )

    private lateinit var context: Context
    private lateinit var activity: Activity
    private lateinit var previousTimeZone: TimeZone

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        context = activity
        previousTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(previousTimeZone)
    }

    @Test
    fun smallWidgetMatchesBaseline() = capture("widget_small", 176, 124)

    @Test
    fun mediumWidgetMatchesBaseline() = capture("widget_medium", 368, 194)

    @Test
    fun largeWidgetMatchesBaseline() = capture("widget_large", 368, 400)

    private fun capture(name: String, widthDp: Int, heightDp: Int) {
        val result = CljsWidgetEngine.render(context, inputJson(widthDp, heightDp))
        assertNull("Rhino render failed: ${result.error}", result.error)
        val model = JSONObject(requireNotNull(result.modelJson))

        val parent = FrameLayout(context)
        val view = bind(model).apply(context, parent)

        val density = context.resources.displayMetrics.density
        val widthPx = (widthDp * density).roundToInt()
        val heightPx = (heightDp * density).roundToInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, widthPx, heightPx)
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        bitmap.captureRoboImage("src/test/screenshots/$name.png", options)
    }

    private fun bind(model: JSONObject): RemoteViews {
        val method = CljsWidgetProvider::class.java.getDeclaredMethod(
            "bind", Context::class.java, JSONObject::class.java, Int::class.javaPrimitiveType,
        )
        method.isAccessible = true
        return method.invoke(CljsWidgetProvider(), context, model, 1) as RemoteViews
    }

    private fun inputJson(width: Int, height: Int): String = JSONObject()
        .put("now", NOW)
        .put("options", JSONObject().put("width", width).put("height", height))
        .put("stats", STATS)
        .put("weather", snapshot())
        .toString()

    private fun snapshot(): JSONObject = JSONObject()
        .put("placeLabel", "London")
        .put("tempFormatted", "10°")
        .put("conditionLabel", "Overcast")
        .put("dayCue", "Cloudy this afternoon")
        .put("updatedAtIso", "2026-12-13T14:12:00Z")
        .put("unit", "c")
        .put("locale", "en")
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
        .put("hourly", JSONArray(listOf(
            slot("2026-12-13T14:00", 9.8),
            slot("2026-12-13T15:00", 9.5),
            slot("2026-12-13T16:00", 9.1),
            slot("2026-12-13T17:00", 8.6),
        )))

    private fun slot(time: String, temp: Double): JSONObject = JSONObject()
        .put("time", time)
        .put("temperatureC", temp)
        .put("precipitationProbability", 0)

    private companion object {
        const val NOW = 1797171172062L
        const val STATS = "temperature,feels_like,humidity,wind,rain_probability,hourly,uv_index,sun"
    }
}
