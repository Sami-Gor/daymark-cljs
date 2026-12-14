package io.github.sami_gor.daymark.widget.cljs

import android.content.Context
import android.util.Log
import org.mozilla.javascript.Context as RhinoContext
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.EvaluatorException
import org.mozilla.javascript.Function
import org.mozilla.javascript.Script
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

/**
 * Phase 0 proof of concept: runs the ClojureScript widget decision module on
 * Rhino inside the widget update path. No WebView, no foreground Activity.
 *
 * The engine compiles the ES5 bundle once per process (`coldMs`), then re-runs
 * it per widget update in a fresh scope (`evalMs` + `callMs`).
 */
object CljsWidgetEngine {

    const val TAG = "DaymarkWidgetPoC"
    private const val ASSET = "widget/daymark-widget.js"
    private const val JSON_ASSET = "widget/fixture_live.json"
    private const val BOOTSTRAP = """
        var module = { exports: {} };
        var exports = module.exports;
        var window = this;
        var global = this;
    """

    /** Wall-clock budget for one render; trips the Rhino instruction observer. */
    var timeoutMs: Long = 1_000L  // guards one render; cold budget is 1000ms, warm 200ms

    private var compiled: Script? = null
    private var compileMs: Long = 0
    private var compileError: String? = null
    private var factory: ContextFactory? = null

    data class RenderResult(
        val modelJson: String?,
        val error: String?,
        val evalMs: Long,
        val callMs: Long,
        val coldMs: Long
    )

    private class DeadlineFactory : ContextFactory() {
        @Volatile var deadline: Long = Long.MAX_VALUE

        override fun makeContext(): RhinoContext {
            val cx = super.makeContext()
            // Interpreted mode: no bytecode generation, and required for the
            // instruction observer that enforces the render timeout.
            cx.optimizationLevel = -1
            cx.languageVersion = RhinoContext.VERSION_ES6
            cx.instructionObserverThreshold = 50_000
            return cx
        }

        override fun observeInstructionCount(cx: RhinoContext, instructionCount: Int) {
            if (System.currentTimeMillis() > deadline) {
                throw EvaluatorException("widget render exceeded ${timeoutMs}ms")
            }
        }
    }

    private fun factory(): ContextFactory {
        factory?.let { return it }
        val created = DeadlineFactory()
        factory = created
        return created
    }

    /** Compile once. Safe to call from any thread; cost is reported, not hidden. */
    @Synchronized
    private fun ensureCompiled(context: Context) {
        if (compiled != null || compileError != null) return
        val started = System.currentTimeMillis()
        try {
            val source = context.assets.open(ASSET).bufferedReader().use { it.readText() }
            val factory = factory()
            val cx = factory.enterContext()
            try {
                compiled = cx.compileString(source, ASSET, 1, null)
            } finally {
                RhinoContext.exit()
            }
        } catch (t: Throwable) {
            compileError = t.message ?: t.javaClass.name
            Log.e(TAG, "compile failed", t)
        } finally {
            compileMs = System.currentTimeMillis() - started
        }
    }

    fun fixture(context: Context, scenario: String): String {
        val name = "widget/fixture_$scenario.json"
        return try {
            context.assets.open(name).bufferedReader().use { it.readText() }
        } catch (io: Exception) {
            context.assets.open(JSON_ASSET).bufferedReader().use { it.readText() }
        }
    }

    fun render(context: Context, inputJson: String): RenderResult {
        ensureCompiled(context)
        val script = compiled
        if (script == null) {
            return RenderResult(null, compileError ?: "widget bundle unavailable", 0, 0, compileMs)
        }
        val factory = factory()
        val deadline = System.currentTimeMillis() + timeoutMs
        (factory as DeadlineFactory).deadline = deadline
        val cx = factory.enterContext()
        try {
            val scope = cx.initStandardObjects()
            cx.evaluateString(scope, BOOTSTRAP, "bootstrap", 1, null)
            val evalStart = System.currentTimeMillis()
            script.exec(cx, scope)
            val evalMs = System.currentTimeMillis() - evalStart

            val module = ScriptableObject.getProperty(scope, "module") as Scriptable
            val exports = ScriptableObject.getProperty(module, "exports") as Scriptable
            val render = ScriptableObject.getProperty(exports, "render") as Function

            val callStart = System.currentTimeMillis()
            val result = render.call(cx, scope, exports, arrayOf<Any>(inputJson))
            val callMs = System.currentTimeMillis() - callStart
            return RenderResult(result as? String, null, evalMs, callMs, compileMs)
        } catch (t: Throwable) {
            val message = (t.message ?: t.javaClass.simpleName).take(200)
            Log.e(TAG, "render failed: $message", t)
            return RenderResult(null, message, 0, 0, compileMs)
        } finally {
            (factory as DeadlineFactory).deadline = Long.MAX_VALUE
            RhinoContext.exit()
        }
    }
}
