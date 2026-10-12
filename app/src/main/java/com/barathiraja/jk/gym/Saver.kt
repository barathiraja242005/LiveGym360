package com.barathiraja.jk.gym

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs the gym's writes and says how they went: a busy flag while waiting, then a short message for the snackbar.
 *
 * Firestore keeps writes made offline and sends them later, but a call only returns once the server confirms. So when
 * a write may wait ([queuedOk]) and the server hasn't answered in [offlineWaitMs], the person is told it's saved on the
 * phone. The write itself runs in [writeScope] (the app's), so giving up the wait never cancels it half-way: a long
 * batch of assignments would otherwise lose its later chunks offline. A failure that comes later still shows.
 */
class Saver(
    private val uiScope: CoroutineScope,
    private val writeScope: CoroutineScope,
    private val offlineWaitMs: Long = OFFLINE_WAIT_MS,
) {
    private val _message = MutableStateFlow<String?>(null)
    /** Short error/confirmation messages for a snackbar. */
    val message: StateFlow<String?> = _message
    /** True while a (non-quiet) write is waiting for the server. */
    val busy = MutableStateFlow(false)

    fun show(text: String?) { _message.value = text }

    /**
     * Runs [block], then shows [success] or a plain-words error. Joining and signing in need the server, so they pass
     * [queuedOk] false and keep waiting. [quiet] skips the busy flag and the success message (for saves on every tap,
     * like ticking a set); errors still show. [then] runs once it's saved or queued, not on error.
     */
    fun run(
        success: String? = null, queuedOk: Boolean = true, quiet: Boolean = false, then: (() -> Unit)? = null,
        block: suspend () -> Unit,
    ): Job = uiScope.launch {
        if (!quiet) busy.value = true
        try {
            if (queuedOk) {
                val write = writeScope.async { block() }
                val finished = withTimeoutOrNull(offlineWaitMs) { write.await() } != null
                if (!finished) write.invokeOnCompletion { e -> if (e is Exception && e !is CancellationException) _message.value = friendlyMessage(e) }
                if (!quiet) _message.value = if (finished) success else SAVED_OFFLINE
            } else {
                block()
                _message.value = success
            }
            then?.invoke()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _message.value = friendlyMessage(e)
        } finally {
            if (!quiet) busy.value = false
        }
    }

    companion object {
        /** How long a write waits for the server before telling the person it's saved on the phone. */
        const val OFFLINE_WAIT_MS = 8_000L
        const val SAVED_OFFLINE = "Saved on this phone. It will sync when you're back online."
    }
}
