package com.barathiraja.jk.ui

import com.barathiraja.jk.R

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.barathiraja.jk.AppContainer
import com.barathiraja.jk.gym.Account
import com.barathiraja.jk.gym.AssignStatus
import com.barathiraja.jk.gym.AssignedExercise
import com.barathiraja.jk.gym.Assignment
import com.barathiraja.jk.gym.GivenAward
import com.barathiraja.jk.gym.GymBackend
import com.barathiraja.jk.gym.TestGym
import com.barathiraja.jk.gym.Gym
import com.barathiraja.jk.gym.GymException
import com.barathiraja.jk.gym.MonthAwards
import com.barathiraja.jk.gym.OwnerStats
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.gym.PersonStatus
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.gym.Scoring
import com.barathiraja.jk.gym.tidyName
import com.barathiraja.jk.gym.AwardsJob
import com.barathiraja.jk.gym.HistorySync
import com.barathiraja.jk.gym.Template
import com.barathiraja.jk.gym.withinLimits
import com.barathiraja.jk.gym.GymSession
import com.barathiraja.jk.gym.Saver
import com.barathiraja.jk.gym.GymState
import com.barathiraja.jk.ui.gym.AwardStory
import com.barathiraja.jk.ui.gym.GymLogo
import com.barathiraja.jk.ui.gym.monthLabel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class GymViewModel(private val c: AppContainer) : ViewModel() {
    /** True when the gym screens run on the made-up test gym instead of the real one. */
    val testMode: Boolean = c.testMode
    private val repo: GymBackend get() = if (testMode) c.testGym else c.gym

    /** Test mode: whose eyes the test gym is seen through. */
    val testViewer: StateFlow<TestGym.Viewer> get() = c.testGym.viewer
    fun viewTestGymAs(v: TestGym.Viewer) { if (testMode) { clearMessage(); c.testGym.viewAs(v) } }
    fun setTestMode(on: Boolean) = c.setTestMode(on)
    val today: Long get() = c.currentDay.value
    private val month get() = YearMonth.from(LocalDate.ofEpochDay(today))
    val restSec: Int get() = c.prefs.training.value.restSec.coerceAtLeast(15)

    /** True while this account's saved profile is being fetched after sign-in (JkRoot waits before onboarding). */
    val restoring = MutableStateFlow(false)

    private val saver = Saver(viewModelScope, c.appScope)
    /** Short error/confirmation messages for a snackbar. */
    val message: StateFlow<String?> get() = saver.message
    /** Shows [text] in the snackbar. */
    fun showMessage(text: String) = saver.show(text)
    /** Called once the snackbar has shown the message (or a screen wants an old error gone). */
    fun clearMessage() = saver.show(null)
    val busy: StateFlow<Boolean> get() = saver.busy

    /** The gym as the screens read it: who's signed in, the people, workouts, scores. See [GymSession]. */
    private val session = GymSession(
        viewModelScope, repo,
        account = when {
            testMode -> c.testGym.account
            c.gymEnabled -> c.auth.user.map { u -> u?.let { Account(it.uid, it.displayName.orEmpty(), it.photoUrl?.toString()) } }
            // A build without google-services.json can't sign in; it stops at the sign-in screen, which says so.
            else -> flowOf(null)
        },
        currentDay = c.currentDay,
    )
    private val user get() = session.user
    private val gymId get() = session.gymId

    val state: StateFlow<GymState> get() = session.state
    val me: StateFlow<Person?> get() = session.me
    val gym: StateFlow<Gym?> get() = session.gym
    val people: StateFlow<List<Person>> get() = session.people
    val awards: StateFlow<List<MonthAwards>> get() = session.awards
    val givenAwards: StateFlow<List<GivenAward>> get() = session.givenAwards
    val assignments: StateFlow<List<Assignment>> get() = session.assignments
    val templates: StateFlow<List<Template>> get() = session.templates
    val monthScores: StateFlow<Map<String, Scoring.MemberScore>> get() = session.monthScores
    val memberRanking: StateFlow<List<Scoring.MemberScore>> get() = session.memberRanking
    val trainerRanking: StateFlow<List<Scoring.TrainerScore>> get() = session.trainerRanking
    val ownerDigest: StateFlow<OwnerStats.Digest?> get() = session.ownerDigest
    /** A member's own workouts, oldest first. */
    val myWorkouts: StateFlow<List<Assignment>> get() = session.myWorkouts
    /** A member's workouts done in a row. */
    val myStreak: StateFlow<Int> get() = session.myStreak
    fun person(uid: String?): Person? = session.person(uid)
    /** A member's current trainer; null when they have none or their trainer has left the gym. */
    fun trainerOf(member: Person): Person? = session.trainerOf(member)

    private val history = HistorySync(c.dao)
    private val awardsJob = AwardsJob({ c.prefs.awardsCheckedMonth }, { c.prefs.awardsCheckedMonth = it })

    private val _ranksTab = MutableStateFlow(0)
    /** Which section the Ranks tab shows (0 members, 1 trainers, 2 awards); kept here so other screens can open it. */
    val ranksTab: StateFlow<Int> = _ranksTab
    fun showRanksTab(index: Int) { _ranksTab.value = index }

    init {
        // After sign-in: bring back this account's profile and settings if the phone doesn't have them.
        viewModelScope.launch {
            user.collect { u ->
                if (u == null || testMode || c.prefs.profile.value.onboarded) return@collect
                restoring.value = true
                runCatching { repo.loadBackup(u.uid) }.getOrNull()?.let { c.prefs.importBackup(it) }
                restoring.value = false
            }
        }
        // Keep the backup current (debounced) while signed in and set up.
        viewModelScope.launch {
            combine(user, c.prefs.profile, c.prefs.settings, c.prefs.training) { u, p, _, _ -> u?.uid.takeIf { p.onboarded && !testMode } }
                .debounce(3_000)
                .collect { uid -> if (uid != null && !restoring.value) runCatching { repo.saveBackup(uid, c.prefs.exportBackup()) } }
        }
        // Tidy names saved before tidyName existed (e.g. "_S. Janarthanan_").
        viewModelScope.launch {
            state.collect { s ->
                if (s is GymState.Ready && s.me.name != tidyName(s.me.name)) runCatching { repo.setName(s.gym.id, s.me.uid, tidyName(s.me.name)) }
            }
        }
        // A member's finished gym workouts count in this phone's history (streak, calories, Progress).
        viewModelScope.launch {
            combine(me, myWorkouts) { m, mine -> if (m?.role == Role.MEMBER && !testMode) mine else null }
                .filterNotNull().distinctUntilChanged().debounce(500)
                .collect { mine ->
                    runCatching { history.sync(mine, session.windowStart(), c.prefs.training.value.restSec, c.prefs.profile.value.weightKg) }
                        .onFailure { Log.w("GymViewModel", "History sync failed", it) }
                }
        }
        // The owner's phone saves last month's awards once they're missing (see AwardsJob).
        viewModelScope.launch {
            combine(state, awards) { s, aw -> s to aw }.collect { (s, aw) ->
                if (s is GymState.Ready && s.me.role == Role.OWNER) awardsJob.saveLastMonthIfDue(repo, s.gym.id, aw, LocalDate.ofEpochDay(today))
            }
        }
    }

    // ---------- actions ----------

    /** Runs one write and reports it; see [Saver]. */
    private fun act(
        success: String? = null, queuedOk: Boolean = true, quiet: Boolean = false, then: (() -> Unit)? = null,
        block: suspend () -> Unit,
    ) = saver.run(success, queuedOk, quiet, then, block)

    private val gymIdOrThrow get() = gymId.value?.takeIf { it.isNotEmpty() } ?: error(Strings.get(R.string.not_in_a_gym))
    private val uid get() = user.value?.uid ?: error(Strings.get(R.string.not_signed_in))
    private val myName get() = tidyName(user.value?.displayName ?: c.prefs.profile.value.name).ifBlank { Strings.get(R.string.jk_user) }
    private val myPhoto get() = user.value?.photoUrl

    fun signIn(activity: Context) = act(queuedOk = false) {
        c.auth.signIn(activity)
    }

    /** Signs out and removes this account's data from the phone so the next person starts clean. */
    fun signOut() = act(queuedOk = false) {
        // In test mode "sign out" just leaves test mode: the real account and this phone's data stay as they were.
        if (testMode) { setTestMode(false); return@act }
        c.auth.signOut()
        c.wipePhone()
        c.restart()
    }

    /**
     * Deletes the account: its gym record loses the name and photo and is marked as left, the private backup is
     * deleted, then the Firebase account, then everything on this phone. The owner runs the gym, so can't do this here.
     */
    fun deleteAccount() = act(queuedOk = false) {
        if (me.value?.role == Role.OWNER) throw GymException(Strings.get(R.string.the_owner_s_account_runs_the))
        repo.deleteAccount(gymId.value?.takeIf { it.isNotEmpty() }, uid)
        if (testMode) { setTestMode(false); return@act }
        c.auth.deleteUser()
        c.wipePhone()
        c.restart()
    }

    /** Trainer: a new member code; the old one stops working, members who already joined stay. */
    fun newMemberCode() = act(Strings.get(R.string.new_member_code_ready_the_old)) {
        repo.newTrainerCode(gymIdOrThrow, uid, me.value?.trainerCode)
    }

    fun createGym(name: String) = act(Strings.get(R.string.gym_created), queuedOk = false) { repo.createGym(name.trim(), uid, myName, myPhoto) }
    fun joinAsTrainer(code: String) = act(queuedOk = false) { repo.joinAsTrainer(code, uid, myName, myPhoto) }
    /**
     * A new member always fills in their details (age, height, weight, goal) after joining, even on a phone that
     * already had a profile: from a restored backup, or from being a trainer or owner here before.
     */
    fun joinAsMember(code: String) = act(Strings.get(R.string.welcome_to_the_gym), queuedOk = false) {
        repo.joinAsMember(code, uid, myName, myPhoto)
        c.prefs.saveProfile(c.prefs.profile.value.copy(onboarded = false))
    }
    fun leaveGym() = act(queuedOk = false) { repo.leave(gymIdOrThrow, uid) }

    fun approve(p: Person) {
        act(Strings.get(R.string.is_now_a_trainer, p.firstName)) { repo.setStatus(gymIdOrThrow, p.uid, PersonStatus.ACTIVE) }
    }
    fun reject(p: Person) {
        act { repo.setStatus(gymIdOrThrow, p.uid, PersonStatus.REMOVED) }
    }
    fun removeMember(p: Person) = act(Strings.get(R.string.removed, p.firstName)) { repo.setStatus(gymIdOrThrow, p.uid, PersonStatus.REMOVED) }

    /** Active members a trainer looks after. */
    fun membersOf(trainerUid: String): List<Person> = people.value.filter { it.role == Role.MEMBER && it.active && it.trainerUid == trainerUid }

    /** Owner: moves one member to another trainer. */
    fun changeTrainer(member: Person, trainer: Person) {
        val done = Strings.get(R.string.now_trains_with, member.firstName, trainer.firstName)
        act(done) { repo.setTrainer(gymIdOrThrow, listOf(member.uid), trainer.uid) }
    }

    /**
     * Owner: takes a trainer or member out of the gym. A trainer's members move to [moveTo] (null leaves them
     * without a trainer until the owner picks one). Their past workouts stay in the records.
     */
    fun removeFromGym(p: Person, moveTo: Person?) {
        val theirs = if (p.role == Role.TRAINER) membersOf(p.uid).map { it.uid }.toSet() else emptySet()
        val done = Strings.get(R.string.removed_from_the_gym, p.firstName)
        act(done) { repo.removeFromGym(gymIdOrThrow, p.uid, theirs.toList(), moveTo?.uid) }
    }

    /** Your own display name, as everyone in the gym sees it. */
    fun renameMe(name: String) {
        val n = tidyName(name)
        if (n.isBlank()) return
        val p = me.value ?: return
        act(Strings.get(R.string.name_saved)) { repo.setName(gymIdOrThrow, p.uid, n) }
    }

    /** Creates one assignment per member per day; [note] reaches the member as the coach's note. */
    fun assign(title: String, members: Collection<String>, days: Collection<Long>, exercises: List<AssignedExercise>, note: String = "", onDone: () -> Unit) {
        val clean = withinLimits(exercises)
        val n = members.size * days.size
        act(Strings.get(R.string.assigned, Strings.plural(R.plurals.workouts, n)), then = onDone) {
            val list = members.flatMap { m -> days.map { d -> Assignment("", uid, m, title.trim().ifBlank { Strings.get(R.string.workout) }, d, clean, trainerNote = note.trim()) } }
            repo.assign(gymIdOrThrow, list)
        }
    }

    fun deleteAssignment(a: Assignment) = act(Strings.get(R.string.workout_removed)) { repo.deleteAssignment(gymIdOrThrow, a.id) }
    fun verify(a: Assignment, verified: Boolean, note: String) = act(if (verified) Strings.get(R.string.verified) else Strings.get(R.string.saved)) {
        repo.verify(gymIdOrThrow, a.id, verified, note.trim())
    }

    fun saveTemplate(title: String, exercises: List<AssignedExercise>) = act(Strings.get(R.string.saved_as_template)) {
        repo.saveTemplate(gymIdOrThrow, Template("", uid, title.trim().ifBlank { Strings.get(R.string.workout) }, withinLimits(exercises)))
    }
    fun giveAward(title: String, emoji: String, person: Person, note: String, onDone: () -> Unit) {
        act(Strings.get(R.string.given_to, emoji, title.trim(), person.firstName), then = onDone) {
            repo.giveAward(gymIdOrThrow, GivenAward("", title.trim(), emoji, person.uid, note.trim(), month.toString(), System.currentTimeMillis()))
        }
    }
    fun editGivenAward(a: GivenAward, title: String, note: String) {
        val t = title.trim(); val n = note.trim()
        act(Strings.get(R.string.award_updated)) { repo.editGivenAward(gymIdOrThrow, a.id, t, n) }
    }
    fun removeGivenAward(a: GivenAward) {
        act(Strings.get(R.string.award_removed)) { repo.deleteGivenAward(gymIdOrThrow, a.id) }
    }
    fun renameGym(name: String) = act(Strings.get(R.string.gym_name_saved)) { repo.renameGym(gymIdOrThrow, name.trim()) }

    /** Scales the picked image down and saves it as the gym's logo, which award stories carry. */
    fun setGymLogo(context: Context, uri: Uri) = act(Strings.get(R.string.logo_saved)) {
        val logo = GymLogo.encode(context.applicationContext, uri) ?: throw GymException(Strings.get(R.string.couldn_t_read_that_image))
        repo.setGymLogo(gymIdOrThrow, logo)
    }
    fun removeGymLogo() = act(Strings.get(R.string.logo_removed)) { repo.setGymLogo(gymIdOrThrow, null) }

    /** The Instagram story for an award [uid] won: this gym's name and logo, the award, them, and the gift. */
    fun awardStory(title: String, emoji: String, uid: String, reward: String, month: String): AwardStory {
        val p = person(uid)
        val g = gym.value
        return AwardStory(g?.name.orEmpty(), g?.logo, emoji, title, p?.name.orEmpty(), p?.photoUrl, reward.trim(), monthLabel(month))
    }

    fun deleteTemplate(t: Template) = act { repo.deleteTemplate(gymIdOrThrow, t.id) }

    /** Member progress. Finished workouts reach the local history through [syncGymSessions]. */
    fun saveProgress(a: Assignment) {
        val now = System.currentTimeMillis()
        val allDone = a.exercises.isNotEmpty() && a.exercises.all { it.done }
        val anyDone = a.setsDone > 0
        val updated = a.copy(
            status = when { allDone -> AssignStatus.DONE; anyDone -> AssignStatus.IN_PROGRESS; else -> AssignStatus.ASSIGNED },
            startedAt = a.startedAt ?: now.takeIf { anyDone },
            completedAt = if (allDone) a.completedAt ?: now else null,
        )
        act(quiet = true) { repo.saveProgress(gymIdOrThrow, updated) }
    }

    companion object {

        fun factory(c: AppContainer) = viewModelFactory { initializer { GymViewModel(c) } }
    }
}
