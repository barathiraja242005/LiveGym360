package com.barathiraja.jk

import com.barathiraja.jk.data.SetSpec
import com.barathiraja.jk.gym.AssignedExercise
import com.barathiraja.jk.gym.MAX_KG
import com.barathiraja.jk.gym.MAX_REPS
import com.barathiraja.jk.gym.MAX_SETS
import com.barathiraja.jk.gym.MAX_SET_SECONDS
import com.barathiraja.jk.gym.withinLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The sets code the app saves must pass the pattern firestore.rules checks, or the server refuses the save. The
 * patterns are read from the rules file itself, so the two can't drift apart.
 */
class SetCodeTest {
    private val rules = File("../firestore.rules").takeIf { it.exists() } ?: File("firestore.rules")
    private fun pattern(function: String): Regex {
        val text = rules.readText()
        val body = text.substringAfter("function $function(sets)").substringAfter("matches('").substringBefore("')")
        return Regex(body)
    }
    private val newSets = pattern("newSets")
    private val loggedSets = pattern("loggedSets")

    private fun code(vararg s: SetSpec) = SetSpec.encode(s.toList())

    @Test fun whatTheAppSendsPassesTheRules() {
        val sent = withinLimits(listOf(AssignedExercise("Bench", "CHEST", listOf(
            SetSpec(12, 22.5f), SetSpec(8, 102.5f), SetSpec(0, 0f, seconds = 45), SetSpec(MAX_REPS, MAX_KG), SetSpec(1, 0f, seconds = MAX_SET_SECONDS),
        ))))
        assertTrue(newSets.matches(SetSpec.encode(sent.single().sets)))
        val logged = sent.single().sets.map { it.copy(done = true) }
        assertTrue(loggedSets.matches(SetSpec.encode(logged)))
    }

    @Test fun limitsAreTheSameOnBothSides() {
        val full = List(MAX_SETS) { SetSpec(10, 60f) }
        assertTrue(newSets.matches(SetSpec.encode(full)))
        assertFalse(newSets.matches(SetSpec.encode(full + SetSpec(10, 60f))))
        assertFalse(loggedSets.matches(code(SetSpec(MAX_REPS + 1, 20f))))
        assertFalse(loggedSets.matches(code(SetSpec(10, MAX_KG + 0.5f))))
        assertFalse(loggedSets.matches(code(SetSpec(10, 20f, seconds = MAX_SET_SECONDS + 1))))
    }

    @Test fun aNewWorkoutHasNothingTicked() {
        assertFalse(newSets.matches(code(SetSpec(10, 20f, done = true))))
        assertTrue(loggedSets.matches(code(SetSpec(10, 20f, done = true))))
    }

    @Test fun withinLimitsTrimsAnOversizedWorkout() {
        val big = List(15) { AssignedExercise("E$it", "CHEST", List(14) { SetSpec(500, 900f, done = true) }) }
        val trimmed = withinLimits(big)
        assertEquals(12, trimmed.size)
        assertTrue(trimmed.all { e -> e.sets.size == MAX_SETS && newSets.matches(SetSpec.encode(e.sets)) })
    }
}
