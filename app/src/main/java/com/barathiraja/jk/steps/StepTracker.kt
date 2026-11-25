package com.barathiraja.jk.steps

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.barathiraja.jk.data.JkDao
import com.barathiraja.jk.data.StepDay
import com.barathiraja.jk.data.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** What the tracker remembers between sensor readings: the day, its baseline and the last counter value seen. */
data class StepState(val day: Long, val baseline: Float, val lastTotal: Float) {
    companion object {
        /** Nothing recorded yet (fresh install or cleared prefs). */
        val NONE = StepState(day = -1, baseline = 0f, lastTotal = -1f)
    }
}

/** Result of one reading: the new state, today's steps and, on a rollover, the final count for the day that ended. */
data class StepUpdate(val state: StepState, val steps: Int, val finished: StepDay? = null)

/**
 * Turns a cumulative-since-boot counter reading into "steps today". Pure so it can be unit tested.
 * On a new day the previous day keeps everything up to the last reading and today starts from there, so
 * steps walked between the last reading and the first one after midnight are not lost.
 */
fun nextSteps(prev: StepState, day: Long, total: Float): StepUpdate {
    val seen = prev.day >= 0 && prev.lastTotal >= 0f
    val rebooted = seen && total < prev.lastTotal
    val baseline = when {
        prev.day < 0 -> total // first reading ever
        prev.day != day -> when {
            // Next day, same boot: carry on from the last reading. After a gap or reboot we can't split steps by day.
            seen && !rebooted && day == prev.day + 1 -> prev.lastTotal
            rebooted && day == prev.day + 1 -> 0f
            else -> total
        }
        // Same day after a reboot (counter restarts at 0): today's count so far plus everything since boot.
        rebooted -> -(prev.lastTotal - prev.baseline)
        else -> prev.baseline
    }
    val finished = if (prev.day >= 0 && prev.day != day && seen) {
        StepDay(prev.day, (prev.lastTotal - prev.baseline).toInt().coerceAtLeast(0))
    } else null
    val steps = (total - baseline).toInt().coerceAtLeast(0)
    return StepUpdate(StepState(day, baseline, total), steps, finished)
}

/** Where today's steps come from. */
enum class StepSource {
    /** Health Connect: the whole day, even while JK is closed. */
    HEALTH_CONNECT,
    /** The phone's step sensor, counted while JK is open. */
    SENSOR,
    /** Nothing yet (no permission, or no sensor). */
    NONE,
}

/**
 * Today's steps (and the last week's, for Progress), from two places, taking the higher count for each day:
 * Health Connect when the person has allowed it (all day, even while JK is closed, if something on the phone records
 * steps there) and the hardware step counter (cumulative since boot, turned into "steps today" with a per-day baseline,
 * so it only counts while JK is open). Some phones never write steps to Health Connect; the sensor still counts there.
 */
class StepTracker(
    private val context: Context,
    private val prefs: UserPrefs,
    private val dao: JkDao,
    private val scope: CoroutineScope,
    private val health: HealthSteps = HealthSteps(context.applicationContext),
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    val available: Boolean get() = sensor != null

    private val _today = MutableStateFlow(0)
    val today: StateFlow<Int> = _today.asStateFlow()

    private val _source = MutableStateFlow(StepSource.NONE)
    val source: StateFlow<StepSource> = _source.asStateFlow()

    private var listening = false
    private var healthJob: Job? = null

    /**
     * Starts counting while the app is open: Health Connect if allowed (re-read every minute), else the sensor.
     * Safe to call again, e.g. right after a permission is given.
     */
    fun start() {
        if (context.canCountSteps()) startSensor()
        healthJob?.cancel()
        healthJob = scope.launch {
            if (health.status() != HealthSteps.Status.READY) return@launch
            while (isActive) {
                runCatching { readHealth() }
                delay(HEALTH_REFRESH_MS)
            }
        }
    }

    fun stop() {
        healthJob?.cancel()
        healthJob = null
        stopSensor()
    }

    /** Today's count from the sensor alone; the published [today] is the higher of this and Health Connect's. */
    private var sensorToday = 0
    private var healthToday = 0

    /**
     * The last week's daily totals from Health Connect. A day is saved only when Health Connect has more steps than
     * already stored (from the sensor), so a phone that records nothing there loses nothing.
     */
    private suspend fun readHealth() {
        val today = LocalDate.now().toEpochDay()
        val totals = health.dailyTotals(today - WEEK_DAYS, today)
        val stored = dao.stepsBetween(today - WEEK_DAYS, today).associate { it.epochDay to it.steps }
        totals.forEach { (day, steps) -> if (steps > (stored[day] ?: 0)) dao.upsertSteps(StepDay(day, steps)) }
        healthToday = totals[today] ?: 0
        if (healthToday > 0) _source.value = StepSource.HEALTH_CONNECT
        publish()
    }

    private fun publish() { _today.value = maxOf(sensorToday, healthToday) }

    private fun startSensor() {
        if (listening || sensor == null) return
        listening = sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        if (listening && _source.value == StepSource.NONE) _source.value = StepSource.SENSOR
    }

    private fun stopSensor() {
        if (!listening) return
        sensorManager.unregisterListener(this)
        listening = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val total = event.values.firstOrNull() ?: return
        val update = nextSteps(prefs.stepState, LocalDate.now().toEpochDay(), total)
        prefs.stepState = update.state
        if (update.finished != null) healthToday = 0 // a new day
        update.finished?.let { scope.launch { dao.upsertSteps(it.copy(steps = maxOf(it.steps, dao.stepsOn(it.epochDay) ?: 0))) } }
        if (update.steps != sensorToday || update.finished != null) {
            sensorToday = update.steps
            publish()
            if (sensorToday >= healthToday) scope.launch { dao.upsertSteps(StepDay(update.state.day, sensorToday)) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val HEALTH_REFRESH_MS = 60_000L
        const val WEEK_DAYS = 6L
    }
}
