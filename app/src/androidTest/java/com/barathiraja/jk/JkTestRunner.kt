package com.barathiraja.jk

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import org.json.JSONObject

/**
 * Runs UI tests on the made-up gym: turns test mode on before the app starts (the app reads the switch once, at
 * start), so tests never read or write a real gym. The phone's real settings are saved first, the same way the app's
 * own test-mode switch does it, and put back when the tests finish, so onboarding a test member never sticks.
 */
class JkTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application {
        context?.let { ctx ->
            val test = ctx.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE)
            if (!test.getBoolean(TEST_KEY, false)) {
                test.edit().putString(SNAPSHOT_KEY, snapshot(ctx).toString()).putBoolean(TEST_KEY, true).commit()
            }
        }
        return super.newApplication(cl, className, context)
    }

    override fun finish(resultCode: Int, results: Bundle?) {
        restore(InstrumentationRegistry.getInstrumentation().targetContext)
        super.finish(resultCode, results)
    }

    /** The real settings as typed strings ("b:true", "i:25"), the format the app's test-mode switch uses. */
    private fun snapshot(ctx: Context): JSONObject = JSONObject().apply {
        ctx.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            when (v) {
                is Boolean -> put(k, "b:$v")
                is Int -> put(k, "i:$v")
                is Long -> put(k, "l:$v")
                is Float -> put(k, "f:$v")
                is String -> put(k, "s:$v")
            }
        }
    }

    private fun restore(ctx: Context) {
        val test = ctx.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE)
        val saved = test.getString(SNAPSHOT_KEY, null)?.let(::JSONObject) ?: JSONObject()
        val e = ctx.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE).edit().clear()
        saved.keys().forEach { k ->
            val raw = saved.getString(k); val v = raw.drop(2)
            when (raw.take(2)) {
                "b:" -> e.putBoolean(k, v == "true")
                "i:" -> v.toIntOrNull()?.let { e.putInt(k, it) }
                "l:" -> v.toLongOrNull()?.let { e.putLong(k, it) }
                "f:" -> v.toFloatOrNull()?.let { e.putFloat(k, it) }
                "s:" -> e.putString(k, v)
            }
        }
        e.commit()
        test.edit().clear().commit()
    }

    private companion object {
        const val APP_PREFS = "jk_prefs"
        const val TEST_PREFS = "jk_test_mode"
        const val TEST_KEY = "on"
        const val SNAPSHOT_KEY = "realPrefs"
    }
}
