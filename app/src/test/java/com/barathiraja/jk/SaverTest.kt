package com.barathiraja.jk

import com.barathiraja.jk.gym.GymException
import com.barathiraja.jk.gym.Saver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes report how they went, and a slow (offline) write is never cancelled half-way. */
@OptIn(ExperimentalCoroutinesApi::class)
class SaverTest {
    // Like the app: the UI's scope, and a supervisor scope for writes, so a failed write is reported, not thrown.
    private fun TestScope.saver() = Saver(this, CoroutineScope(coroutineContext + SupervisorJob()), offlineWaitMs = 8_000)

    @Test fun quickWriteShowsSuccessAndRunsThen() = runTest(StandardTestDispatcher()) {
        val s = saver()
        var then = false
        s.run("Saved", then = { then = true }) { }
        advanceUntilIdle()
        assertEquals("Saved", s.message.value)
        assertTrue(then)
        assertFalse(s.busy.value)
    }

    @Test fun offlineWriteIsQueuedAndFinishesLater() = runTest(StandardTestDispatcher()) {
        val s = saver()
        val server = CompletableDeferred<Unit>()
        var chunks = 0
        var then = false
        s.run("Assigned", then = { then = true }) {
            chunks++              // first batch queued
            server.await()        // offline: the server doesn't answer
            chunks++              // second batch: must still happen once back online
        }
        advanceTimeBy(9_000)
        assertEquals(Saver.SAVED_OFFLINE, s.message.value)
        assertTrue("the screen moves on once it's saved on the phone", then)
        assertEquals(1, chunks)
        server.complete(Unit)     // back online
        advanceUntilIdle()
        assertEquals("the rest of the write wasn't cancelled", 2, chunks)
    }

    @Test fun errorIsShownInWordsAndThenDoesNotRun() = runTest(StandardTestDispatcher()) {
        val s = saver()
        var then = false
        s.run("Saved", then = { then = true }) { throw GymException("No trainer found with that code.") }
        advanceUntilIdle()
        assertEquals("No trainer found with that code.", s.message.value)
        assertFalse(then)
        assertFalse(s.busy.value)
    }

    @Test fun quietWriteShowsNoSuccessButStillShowsErrors() = runTest(StandardTestDispatcher()) {
        val s = saver()
        s.run("Saved", quiet = true) { }
        advanceUntilIdle()
        assertEquals(null, s.message.value)
        s.run("Saved", quiet = true) { throw GymException("You don't have permission to do that") }
        advanceUntilIdle()
        assertEquals("You don't have permission to do that", s.message.value)
    }

    @Test fun lateFailureAfterQueuingIsStillShown() = runTest(StandardTestDispatcher()) {
        val s = saver()
        val server = CompletableDeferred<Unit>()
        s.run("Saved") { server.await(); throw GymException("Refused by the server") }
        advanceTimeBy(9_000)
        assertEquals(Saver.SAVED_OFFLINE, s.message.value)
        server.complete(Unit)
        advanceUntilIdle()
        assertEquals("Refused by the server", s.message.value)
    }
}
