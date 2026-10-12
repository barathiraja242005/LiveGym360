package com.barathiraja.jk.gym

import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/** Where the signed-in user stands with the gym; drives which screens JkRoot shows. */
sealed interface GymState {
    data object Loading : GymState
    data object SignedOut : GymState
    data class NoGym(val user: Account) : GymState
    data class Pending(val gym: Gym?) : GymState
    data class Removed(val gym: Gym?) : GymState
    data class Ready(val gym: Gym, val me: Person) : GymState
}

/**
 * Everything the gym screens read, live: who is signed in and where they stand, the gym's people, workouts and awards,
 * and the scores worked out from them. No Android in here, so it runs the same on a phone and in unit tests (against
 * [TestGym]). Writing is [com.barathiraja.jk.ui.GymViewModel]'s job.
 *
 * Each role listens only to what its screens show, which keeps a gym on Firestore's free daily reads: the owner
 * the whole gym, a trainer their own members' workouts, a member their own, and everyone (for the leaderboards) the
 * whole gym's workouts this month so far. Gym listeners stop a few seconds after no screen needs them ([whileUsed]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GymSession(
    private val scope: CoroutineScope,
    private val repo: GymBackend,
    /** The signed-in account (null = signed out); its first value says auth is known. */
    account: Flow<Account?>,
    /** Today's epoch day; the workout windows move when it does. */
    private val currentDay: StateFlow<Long>,
    compute: CoroutineDispatcher = Dispatchers.Default,
    private val whileUsed: SharingStarted = SharingStarted.WhileSubscribed(5_000),
) {
    val today: Long get() = currentDay.value
    private val month: YearMonth get() = YearMonth.from(LocalDate.ofEpochDay(today))

    private val authKnown = MutableStateFlow(false)
    val user: StateFlow<Account?> = account.onEach { authKnown.value = true }.stateIn(scope, SharingStarted.Eagerly, null)

    /** null = still loading, "" = signed in but not in a gym. */
    val gymId: StateFlow<String?> = user.flatMapLatest { u ->
        if (u == null) flowOf("") else repo.userGymId(u.uid).map { it.orEmpty() }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    private val myRecord: StateFlow<Person?> = combine(gymId, user) { g, u -> g to u?.uid }.flatMapLatest { (g, uid) ->
        if (g.isNullOrEmpty() || uid == null) flowOf(null) else repo.person(g, uid)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The gym id once this account is an active member of it; gym-wide listeners restart on approval. */
    private val activeGymId: StateFlow<String> = combine(gymId, myRecord) { g, m -> if (m?.active == true) g.orEmpty() else "" }
        .stateIn(scope, SharingStarted.Eagerly, "")

    private fun <T> perGym(empty: T, f: (String) -> Flow<T>): StateFlow<T> =
        activeGymId.flatMapLatest { id -> if (id.isEmpty()) flowOf(empty) else f(id) }.stateIn(scope, whileUsed, empty)

    val gym: StateFlow<Gym?> = gymId.flatMapLatest { if (it.isNullOrEmpty()) flowOf(null) else repo.gym(it) }
        .stateIn(scope, SharingStarted.Eagerly, null)
    val people: StateFlow<List<Person>> = perGym(emptyList()) { repo.people(it) }
    val awards: StateFlow<List<MonthAwards>> = perGym(emptyList()) { repo.awards(it) }
    /** Awards the owner gave by hand, newest first. */
    val givenAwards: StateFlow<List<GivenAward>> = perGym(emptyList()) { id ->
        repo.givenAwards(id).map { l -> l.sortedByDescending { it.givenAt } }
    }

    val state: StateFlow<GymState> = combine(authKnown, user, gymId, gym, myRecord) { known, u, g, gymDoc, me ->
        when {
            !known -> GymState.Loading
            u == null -> GymState.SignedOut
            g == null -> GymState.Loading
            g.isEmpty() -> GymState.NoGym(u)
            gymDoc == null || me == null -> GymState.Loading
            me.status == PersonStatus.PENDING -> GymState.Pending(gymDoc)
            me.status == PersonStatus.REMOVED -> GymState.Removed(gymDoc)
            else -> GymState.Ready(gymDoc, me)
        }
    }.stateIn(scope, SharingStarted.Eagerly, GymState.Loading)

    val me: StateFlow<Person?> = state.map { (it as? GymState.Ready)?.me }.stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * The workouts this person works with, last month (for "most improved" and history) through [SCHEDULE_DAYS]
     * ahead: the whole gym for the owner, their own members' for a trainer, their own for a member.
     */
    val assignments: StateFlow<List<Assignment>> = combine(activeGymId, myRecord.map { it?.uid to it?.role }.distinctUntilChanged(), currentDay) {
        g, who, day -> Triple(g, who, day)
    }.distinctUntilChanged().flatMapLatest { (g, who, day) ->
        val (uid, role) = who
        val from = windowStart(day)
        val to = day + SCHEDULE_DAYS
        when {
            g.isEmpty() || uid == null -> flowOf(emptyList())
            role == Role.OWNER -> repo.assignments(g, from, to)
            role == Role.TRAINER -> repo.assignmentsOf(g, "trainerUid", uid, from, to)
            else -> repo.assignmentsOf(g, "memberUid", uid, from, to)
        }
    }.stateIn(scope, whileUsed, emptyList())

    /** Everyone's workouts this month up to today: all the leaderboards need. The owner has them in [assignments]. */
    private val gymMonth: StateFlow<List<Assignment>> = combine(activeGymId, myRecord.map { it?.role }.distinctUntilChanged(), currentDay) {
        g, role, day -> Triple(g, role, day)
    }.distinctUntilChanged().flatMapLatest { (g, role, day) ->
        val start = LocalDate.ofEpochDay(day).withDayOfMonth(1).toEpochDay()
        when {
            g.isEmpty() -> flowOf(emptyList())
            role == Role.OWNER -> assignments.map { l -> l.filter { it.epochDay in start..day } }
            else -> repo.assignments(g, start, day)
        }
    }.stateIn(scope, whileUsed, emptyList())

    val templates: StateFlow<List<Template>> = combine(activeGymId, user) { g, u -> g to u?.uid }.flatMapLatest { (g, uid) ->
        if (g.isEmpty() || uid == null) flowOf(emptyList()) else repo.templates(g, uid)
    }.stateIn(scope, whileUsed, emptyList())

    // ---------- worked out from the above, off the main thread ----------

    val monthScores: StateFlow<Map<String, Scoring.MemberScore>> = gymMonth.map {
        Scoring.memberScores(it, Scoring.monthRange(month), today)
    }.flowOn(compute).stateIn(scope, whileUsed, emptyMap())

    /** Every active member, best first; members with nothing assigned yet appear at the bottom. */
    val memberRanking: StateFlow<List<Scoring.MemberScore>> = combine(monthScores, people) { s, p ->
        val active = p.filter { it.role == Role.MEMBER && it.active }.map { it.uid }.toSet()
        val all = s.filterKeys { it in active } + (active - s.keys).associateWith { Scoring.MemberScore(it, 0, 0, 0, 0, 0.0) }
        Scoring.memberRanking(all)
    }.flowOn(compute).stateIn(scope, whileUsed, emptyList())

    val trainerRanking: StateFlow<List<Scoring.TrainerScore>> = combine(people, gymMonth) { p, a ->
        Scoring.trainerScores(p, a, Scoring.monthRange(month), today)
    }.flowOn(compute).stateIn(scope, whileUsed, emptyList())

    /**
     * Turnout, quiet members, this month, trainers: the owner's home, and (over their own members) a trainer's.
     * Members never see it, so their phones don't work it out.
     */
    val ownerDigest: StateFlow<OwnerStats.Digest?> = combine(people, assignments, myRecord) { p, a, m ->
        if (m == null || m.role == Role.MEMBER) null else OwnerStats.digest(p, a, today, month, month.minusMonths(1).atDay(1).toEpochDay())
    }.flowOn(compute).stateIn(scope, whileUsed, null)

    /** A member's own workouts, oldest first (empty for staff). */
    val myWorkouts: StateFlow<List<Assignment>> = combine(me, assignments) { m, a ->
        if (m == null || m.role != Role.MEMBER) emptyList() else a.filter { it.memberUid == m.uid }.sortedBy { it.epochDay }
    }.stateIn(scope, whileUsed, emptyList())

    /** A member's workouts done in a row (rest days don't break it). */
    val myStreak: StateFlow<Int> = combine(myWorkouts, currentDay) { mine, day -> Scoring.workoutStreak(mine, day) }
        .stateIn(scope, whileUsed, 0)

    fun person(uid: String?): Person? = people.value.firstOrNull { it.uid == uid }

    /** A member's current trainer; null when they have none or their trainer has left the gym. */
    fun trainerOf(member: Person): Person? = person(member.trainerUid)?.takeIf { it.active }

    /** First day of the loaded workout window: the 1st of last month. */
    fun windowStart(day: Long = today): Long = LocalDate.ofEpochDay(day).minusMonths(1).withDayOfMonth(1).toEpochDay()

    companion object {
        /** How far ahead scheduled workouts are loaded (about two months). */
        const val SCHEDULE_DAYS = 62L
    }
}
