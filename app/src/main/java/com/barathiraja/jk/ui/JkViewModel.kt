package com.barathiraja.jk.ui

import com.barathiraja.jk.R

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.barathiraja.jk.AppContainer
import com.barathiraja.jk.data.Block
import com.barathiraja.jk.data.BodyPhoto
import com.barathiraja.jk.data.Catalog
import com.barathiraja.jk.data.ChallengeDay
import com.barathiraja.jk.data.CustomWorkout
import com.barathiraja.jk.data.ExerciseFlag
import com.barathiraja.jk.data.ExerciseRepo
import com.barathiraja.jk.data.Food
import com.barathiraja.jk.data.FoodEntry
import com.barathiraja.jk.data.Level
import com.barathiraja.jk.data.Meal
import com.barathiraja.jk.domain.Nutrition
import kotlin.math.roundToInt
import com.barathiraja.jk.data.WalkSession
import com.barathiraja.jk.data.Workout
import com.barathiraja.jk.data.Profile
import com.barathiraja.jk.data.Settings
import com.barathiraja.jk.data.WeightEntry
import com.barathiraja.jk.data.WorkoutSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide state shared by all tabs. Room flows are exposed as StateFlows. */
@OptIn(ExperimentalCoroutinesApi::class)
class JkViewModel(private val c: AppContainer) : ViewModel() {
    /** Day new logs go to; reading it also moves [AppContainer.currentDay] on if midnight has passed. */
    private val today get() = c.today()

    /** Today's epoch day for screens: the app's one clock, which ticks over at midnight. */
    val currentDay: StateFlow<Long> = c.currentDay

    /** Runs [query] for the current day and re-runs it when the day rolls over. */
    private fun <T> daily(query: (Long) -> Flow<T>): Flow<T> = c.currentDay.flatMapLatest(query)

    val profile: StateFlow<Profile> = c.prefs.profile
    val settings: StateFlow<Settings> = c.prefs.settings
    val stepsToday: StateFlow<Int> = c.steps.today
    val stepSensorAvailable: Boolean get() = c.steps.available

    val sessions: StateFlow<List<WorkoutSession>> = c.dao.sessions().state(emptyList())
    val weekSessions = daily { c.dao.sessionsSince(it - WEEK_BACK_DAYS) }.state(emptyList())
    val weekSteps = daily { c.dao.stepsSince(it - WEEK_BACK_DAYS) }.state(emptyList())
    val weights: StateFlow<List<WeightEntry>> = c.dao.weights().state(emptyList())
    fun saveProfile(p: Profile, logWeight: Boolean = true) {
        c.prefs.saveProfile(p)
        if (logWeight) viewModelScope.launch { c.dao.upsertWeight(WeightEntry(today, p.weightKg)) }
    }

    /** Reminders follow the saved settings on their own (see JkApp). */
    fun saveSettings(s: Settings) = c.prefs.saveSettings(s)

    fun logWeight(kg: Float) = viewModelScope.launch {
        c.dao.upsertWeight(WeightEntry(today, kg))
        c.prefs.saveProfile(profile.value.copy(weightKg = kg))
    }

    fun deleteWeight(day: Long) = viewModelScope.launch { c.dao.deleteWeight(day) }

    fun startSteps() = c.steps.start()

    // ---- Exercise flags (likes / saves) ----
    val flags = c.dao.flags().map { list -> list.associateBy { it.exerciseId } }.state(emptyMap())

    fun toggleSave(id: String) = viewModelScope.launch {
        val f = c.dao.flag(id) ?: ExerciseFlag(id)
        c.dao.upsertFlag(f.copy(saved = !f.saved))
    }

    // ---- Custom workouts ----
    val customWorkouts = c.dao.customWorkouts().state(emptyList())

    fun saveCustom(w: CustomWorkout, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        val id = c.dao.upsertCustom(w)
        onSaved(if (w.id != 0L) w.id else id)
    }

    fun deleteCustom(id: Long) = viewModelScope.launch { c.dao.deleteCustom(id) }

    /** Resolves any workout id: built-in, "challenge:<id>:<day>" or "custom:<id>". */
    suspend fun resolveWorkout(id: String): Workout? {
        if (id.startsWith("warmup:")) return c.training.warmUp(id.removePrefix("warmup:").toLongOrNull() ?: return null)
        if (id.startsWith("custom:")) {
            val cw = c.dao.customWorkout(id.removePrefix("custom:").toLongOrNull() ?: return null) ?: return null
            val blocks = Block.decodeAll(cw.blocks).filter { ExerciseRepo.get(it.exerciseId) != null }
            if (blocks.isEmpty()) return null
            return Workout(id, cw.name, Strings.get(R.string.your_custom_workout), profile.value.place, Level.BEGINNER, Strings.get(R.string.custom),
                cw.restSec, cw.rounds, blocks)
        }
        // Skip blocks whose exercise is missing from the database, so the player never meets an unknown id.
        val w = Catalog.resolve(id) ?: return null
        return w.copy(blocks = w.blocks.filter { ExerciseRepo.get(it.exerciseId) != null }).takeIf { it.blocks.isNotEmpty() }
    }

    // ---- Challenges ----
    val challengeDays = c.dao.challengeDays().map { list -> list.groupBy({ it.challengeId }, { it.day }).mapValues { it.value.toSet() } }
        .state(emptyMap())

    fun resetChallenge(id: String) = viewModelScope.launch { c.dao.resetChallenge(id) }

    /** Saves a finished session; challenge workouts also tick off their day. */
    fun completeWorkout(s: WorkoutSession) = viewModelScope.launch {
        c.dao.insertSession(s)
        if (s.workoutId.startsWith("challenge:")) {
            val p = s.workoutId.split(':')
            val day = p.getOrNull(2)?.toIntOrNull()
            if (day != null) c.dao.markChallengeDay(ChallengeDay(p[1], day, s.finishedAt))
        }
    }

    // ---- Food ----
    val foodToday = daily { c.dao.foodOn(it) }.state(emptyList())

    fun logFood(food: Food, meal: Meal, servings: Float) = viewModelScope.launch {
        c.dao.insertFood(
            FoodEntry(epochDay = today, meal = meal, name = food.name, servings = servings,
                kcal = (food.kcal * servings).toInt(), protein = food.protein * servings,
                carbs = food.carbs * servings, fat = food.fat * servings)
        )
    }

    fun logCustomFood(name: String, kcal: Int, meal: Meal) = viewModelScope.launch {
        c.dao.insertFood(FoodEntry(epochDay = today, meal = meal, name = name, servings = 1f, kcal = kcal,
            protein = 0f, carbs = 0f, fat = 0f))
    }

    fun deleteFood(id: Long) = viewModelScope.launch { c.dao.deleteFood(id) }

    // ---- Body photos ----
    val photos = c.dao.photos().state(emptyList())

    fun addPhoto(uri: String) = viewModelScope.launch {
        c.dao.insertPhoto(BodyPhoto(epochDay = today, uri = uri, weightKg = profile.value.weightKg))
    }

    fun deletePhoto(id: Long) = viewModelScope.launch { c.dao.deletePhoto(id) }

    // ---- Walks ----
    val walks = c.dao.walks().state(emptyList())

    /** Saves a walk, dated today. */
    fun saveWalk(w: WalkSession) = viewModelScope.launch { c.dao.insertWalk(w.copy(epochDay = today)) }

    var vegOnly: Boolean
        get() = c.prefs.vegOnly
        set(v) { c.prefs.vegOnly = v }

    /** What the member has in their kitchen, for the Cook screen. */
    val kitchen = MutableStateFlow(c.prefs.kitchen)
    fun setKitchen(ids: Set<String>) { c.prefs.kitchen = ids; kitchen.value = ids }

    /** Logs one dish from the Cook screen to today's food log. */
    fun logDish(name: String, n: Nutrition, meal: Meal, servings: Float) =
        logFood(Food(name, "1 serving", n.kcal.roundToInt(), n.protein, n.carbs, n.fat), meal, servings)

    // ---- Avatar ----
    val avatar = MutableStateFlow(c.prefs.avatarUri)
    fun setAvatar(uri: String?) { c.prefs.avatarUri = uri; avatar.value = uri }

    private fun <T> Flow<T>.state(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    companion object {
        /** "This week" charts cover today and the 6 days before it. */
        private const val WEEK_BACK_DAYS = 6
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(c: AppContainer) = viewModelFactory {
            initializer { JkViewModel(c) }
        }
    }
}
