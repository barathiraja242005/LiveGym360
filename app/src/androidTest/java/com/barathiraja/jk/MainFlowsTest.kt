package com.barathiraja.jk

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The main paths through the app, on the made-up gym (see [JkTestRunner]): the owner approves a trainer, a trainer
 * makes a new member code, and a member starts the coach's workout and ticks a set.
 */
@RunWith(AndroidJUnit4::class)
class MainFlowsTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String, substring: Boolean = false, timeoutMs: Long = 15_000) {
        app.waitUntil(timeoutMs) {
            // Until the splash screen lets go (the exercise library is loading) there is no screen to search yet.
            runCatching { app.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty() }.getOrDefault(false)
        }
    }

    private fun viewAs(label: String) {
        // A cold start of a debug build can take a while.
        waitFor("Viewing as", substring = true, timeoutMs = 45_000)
        app.onNodeWithContentDescription("Switch view", useUnmergedTree = true).performClick()
        app.onNodeWithText(label).performClick()
        app.waitForIdle()
    }

    /** Taps the first button showing [text], scrolling a lazy list to it first if it isn't drawn yet. */
    private fun tap(text: String, substring: Boolean = false): SemanticsNodeInteraction {
        val target = hasText(text, substring = substring) and hasClickAction()
        if (app.onAllNodes(target).fetchSemanticsNodes().isEmpty()) {
            app.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = substring))
        }
        return app.onAllNodes(target).onFirst().apply {
            // Buttons fixed outside a scrolling list (e.g. "Continue" at the bottom of setup) need no scrolling.
            runCatching { performScrollTo() }
            performClick()
        }
    }

    @Test fun ownerApprovesAWaitingTrainer() {
        viewAs("Owner")
        waitFor("members trained", substring = true)
        app.onNodeWithContentDescription("Approve Sanjay").performClick()
        waitFor("Sanjay is now a trainer")
    }

    @Test fun trainerMakesANewMemberCode() {
        viewAs("Trainer")
        waitFor("Assign a workout")
        app.onNodeWithText("Members").performClick()
        tap("Make a new code", substring = true)
        app.onNodeWithText("Make new code").performClick()
        waitFor("New member code ready", substring = true)
    }

    @Test fun memberStartsTheCoachsWorkoutAndTicksASet() {
        viewAs("Member")
        // A phone that hasn't set up a profile goes through profile and training setup first.
        val onSetup = { app.onAllNodes(hasText("Start training") or hasText("Continue")).fetchSemanticsNodes().isNotEmpty() }
        val onToday = { app.onAllNodes(hasText("Start workout")).fetchSemanticsNodes().isNotEmpty() }
        app.waitUntil(15_000) { runCatching { onSetup() || onToday() }.getOrDefault(false) }
        if (!onToday()) {
            tap("Start training")
            // Setup has several pages: Continue on each, "Create my plan" on the last. Wait for each before tapping.
            val next = { listOf("Continue", "Create my plan").firstOrNull { app.onAllNodes(hasText(it) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() } }
            repeat(SETUP_PAGES) {
                app.waitUntil(10_000) { onToday() || next() != null }
                if (!onToday()) next()?.let { tap(it) }
            }
        }
        waitFor("Start workout")
        tap("Start workout")
        waitFor("of 18 sets", substring = true)
        app.onAllNodes(SemanticsMatcher("can tick a set") { n ->
            n.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label == "Tick set 1"
        }).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor("1 of 18 sets")
        waitFor("Rest")
    }

    private companion object {
        /** Pages in training setup (where, level, goal, days, equipment, injuries, rest). */
        const val SETUP_PAGES = 7
    }
}
