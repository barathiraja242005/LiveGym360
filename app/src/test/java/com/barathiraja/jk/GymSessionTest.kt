package com.barathiraja.jk

import com.barathiraja.jk.gym.Account
import com.barathiraja.jk.gym.GymSession
import com.barathiraja.jk.gym.GymState
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.gym.Scoring
import com.barathiraja.jk.gym.TestGym
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What each kind of person sees through [GymSession], run against the made-up gym. */
@OptIn(ExperimentalCoroutinesApi::class)
class GymSessionTest {
    private val today = LocalDate.of(2026, 10, 8)

    private fun TestScope.session(gym: TestGym, account: Flow<Account?> = gym.account) = GymSession(
        backgroundScope, gym, account, MutableStateFlow(today.toEpochDay()),
        compute = UnconfinedTestDispatcher(testScheduler), whileUsed = SharingStarted.Eagerly,
    )

    private fun gymAs(v: TestGym.Viewer) = TestGym(today).also { it.viewAs(v) }

    @Test fun signedOutWhenThereIsNoAccount() = runTest(UnconfinedTestDispatcher()) {
        val s = session(TestGym(today), flowOf(null))
        advanceUntilIdle()
        assertEquals(GymState.SignedOut, s.state.value)
    }

    @Test fun eachViewerLandsOnTheirScreen() = runTest(UnconfinedTestDispatcher()) {
        val owner = session(gymAs(TestGym.Viewer.OWNER))
        val waiting = session(gymAs(TestGym.Viewer.WAITING))
        val newcomer = session(gymAs(TestGym.Viewer.NEWCOMER))
        advanceUntilIdle()
        assertEquals(Role.OWNER, (owner.state.value as GymState.Ready).me.role)
        assertTrue(waiting.state.value is GymState.Pending)
        assertTrue(newcomer.state.value is GymState.NoGym)
    }

    @Test fun memberLoadsOnlyTheirOwnWorkoutsButSeesTheWholeLeaderboard() = runTest(UnconfinedTestDispatcher()) {
        val s = session(gymAs(TestGym.Viewer.MEMBER))
        advanceUntilIdle()
        val me = s.me.value!!
        assertTrue(s.assignments.value.isNotEmpty())
        assertTrue(s.assignments.value.all { it.memberUid == me.uid })
        assertEquals(s.assignments.value.sortedBy { it.epochDay }, s.myWorkouts.value)
        // Every active member is on the board, though this phone only loaded its own workouts in full.
        val activeMembers = s.people.value.count { it.role == Role.MEMBER && it.active }
        assertEquals(activeMembers, s.memberRanking.value.size)
        assertTrue(s.memberRanking.value.count { it.points > 0 } > 1)
        // Members never work out the owner's digest.
        assertNull(s.ownerDigest.value)
        assertEquals(Scoring.workoutStreak(s.myWorkouts.value, today.toEpochDay()), s.myStreak.value)
    }

    @Test fun trainerLoadsOnlyTheirMembersWorkouts() = runTest(UnconfinedTestDispatcher()) {
        val s = session(gymAs(TestGym.Viewer.TRAINER))
        advanceUntilIdle()
        val me = s.me.value!!
        assertTrue(s.assignments.value.isNotEmpty())
        assertTrue(s.assignments.value.all { it.trainerUid == me.uid })
        assertTrue(s.myWorkouts.value.isEmpty())
        assertNotNull(s.ownerDigest.value)
    }

    @Test fun ownerLoadsTheWholeGym() = runTest(UnconfinedTestDispatcher()) {
        val s = session(gymAs(TestGym.Viewer.OWNER))
        advanceUntilIdle()
        assertTrue(s.assignments.value.map { it.trainerUid }.distinct().size > 1)
        assertNotNull(s.ownerDigest.value)
        assertTrue(s.trainerRanking.value.isNotEmpty())
    }

    @Test fun newcomerWhoJoinsWithACodeIsInTheGym() = runTest(UnconfinedTestDispatcher()) {
        val gym = gymAs(TestGym.Viewer.NEWCOMER)
        val s = session(gym)
        advanceUntilIdle()
        // A newcomer isn't in the gym yet, so the code comes from the gym itself (as a trainer would hand it over).
        val code = gym.people(TestGym.GYM_ID).first().first { it.role == Role.TRAINER && it.active }.trainerCode!!
        gym.joinAsMember(code, TestGym.NEWCOMER_UID, "Nila Newcomer", null)
        advanceUntilIdle()
        val ready = s.state.value as GymState.Ready
        assertEquals(Role.MEMBER, ready.me.role)
        assertNotNull(s.trainerOf(ready.me))
    }
}
