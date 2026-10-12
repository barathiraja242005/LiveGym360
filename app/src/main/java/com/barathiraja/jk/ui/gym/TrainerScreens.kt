package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.ExerciseRepo
import com.barathiraja.jk.data.repsAndWeight
import com.barathiraja.jk.gym.Assignment
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.formatDuration
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.plex

/** How many workouts a member's page lists before "Show all". */
private const val WORKOUTS_PREVIEW = 5

/** A member's month and workout history. Their trainer can verify sessions, add notes and assign more. */
@Composable
fun MemberDetailScreen(uid: String, gvm: GymViewModel, nav: NavHostController) {
    val me by gvm.me.collectAsStateWithLifecycle()
    val people by gvm.people.collectAsStateWithLifecycle()
    val assignments by gvm.assignments.collectAsStateWithLifecycle()
    val scores by gvm.monthScores.collectAsStateWithLifecycle()
    val ranking by gvm.memberRanking.collectAsStateWithLifecycle()
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    val member = people.firstOrNull { it.uid == uid }?.takeIf { it.active }
    val isTrainer = me?.role == Role.TRAINER && member?.trainerUid == me?.uid
    val today = gvm.today
    var confirmRemove by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<Assignment?>(null) }
    var deleteFor by remember { mutableStateOf<Assignment?>(null) }
    var showAllWorkouts by rememberSaveable { mutableStateOf(false) }

    if (member == null) {
        // An empty list means the gym's people haven't loaded yet, not that the member left.
        if (people.isEmpty()) GymLoading()
        else PersonPage(stringResource(R.string.back), onBack = { nav.popBackStack() }) {
            item { Text(stringResource(R.string.this_member_isn_t_in_the), style = plex(15.sp), color = Jk.Ink) }
        }
        return
    }
    val list = assignments.filter { it.memberUid == uid }.sortedByDescending { it.epochDay }
    val s = scores[uid]
    val rank = ranking.indexOfFirst { it.uid == uid } + 1

    PersonPage(stringResource(R.string.back), onBack = { nav.popBackStack() }) {
        memberOverview(member, s, rank, digest?.idle?.firstOrNull { it.member.uid == uid }, gvm.trainerOf(member), list, today,
            actions = when {
                me?.role == Role.OWNER -> ({ OwnerPersonActions(member, gvm, onRemoved = { nav.popBackStack() }) })
                isTrainer -> ({ TrainerPersonActions(member, onAssign = { nav.navigate(Routes.assign(uid)) }, onRemove = { confirmRemove = true }) })
                else -> null
            })
        item { PageHeading(stringResource(R.string.workouts_2), stringResource(R.string.newest_first)) }
        if (list.isEmpty()) item { Text(stringResource(R.string.no_workouts_assigned_yet), style = plex(15.sp), color = Jk.Muted) }
        val shown = if (showAllWorkouts) list else list.take(WORKOUTS_PREVIEW)
        items(shown, key = { it.id }) { a ->
            AssignmentCard(a, today, expandedByDefault = a.epochDay == today) {
                if (isTrainer) TrainerAssignmentActions(a, onVerify = { gvm.verify(a, !a.verified, a.trainerNote) },
                    onNote = { noteFor = a }, onDelete = { deleteFor = a })
            }
        }
        if (list.size > WORKOUTS_PREVIEW) item {
            PlainButton(if (showAllWorkouts) stringResource(R.string.show_fewer) else stringResource(R.string.show_all_workouts, list.size), { showAllWorkouts = !showAllWorkouts }, Modifier.fillMaxWidth())
        }
    }

    noteFor?.let { a ->
        var note by rememberSaveable(a.id) { mutableStateOf(a.trainerNote) }
        AlertDialog(onDismissRequest = { noteFor = null },
            title = { Text(stringResource(R.string.note_for, member.firstName)) },
            text = { OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.great_form_today_add_2_5kg)) }) },
            confirmButton = { TextButton(onClick = { gvm.verify(a, a.verified, note); noteFor = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { noteFor = null }) { Text(stringResource(R.string.cancel)) } })
    }
    deleteFor?.let { a ->
        AlertDialog(onDismissRequest = { deleteFor = null },
            title = { Text(stringResource(R.string.delete_this_workout)) },
            text = { Text(stringResource(R.string.will_be_removed_from_s_workouts, a.title, dayLabel(a.epochDay, today), member.firstName)) },
            confirmButton = { TextButton(onClick = { deleteFor = null; gvm.deleteAssignment(a) }) { Text(stringResource(R.string.delete), color = Jk.RedText) } },
            dismissButton = { TextButton(onClick = { deleteFor = null }) { Text(stringResource(R.string.cancel), color = Jk.Ink) } })
    }
    if (confirmRemove) {
        AlertDialog(onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.remove_3, member.firstName)) },
            text = { Text(stringResource(R.string.they_ll_lose_access_to_the)) },
            confirmButton = { TextButton(onClick = { confirmRemove = false; gvm.removeMember(member); nav.popBackStack() }) {
                Text(stringResource(R.string.remove), color = Jk.RedText) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel), color = Jk.Ink) } })
    }
}

/** The trainer's buttons under one of their member's workouts: verify (once done), note, delete (if not started). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainerAssignmentActions(a: Assignment, onVerify: () -> Unit, onNote: () -> Unit, onDelete: () -> Unit) {
    FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (a.done) PlainButton(if (a.verified) stringResource(R.string.unverify) else stringResource(R.string.verify), onVerify)
        PlainButton(if (a.trainerNote.isBlank()) stringResource(R.string.add_note) else stringResource(R.string.edit_note), onNote)
        if (!a.done && a.setsDone == 0) PlainButton(stringResource(R.string.delete), onDelete, ink = Jk.RedText)
    }
}

/** One assigned workout: title, status and (expanded) every exercise with its logged sets. Tapping toggles the list unless [onClick] is given. */
@Composable
fun AssignmentCard(a: Assignment, today: Long, expandedByDefault: Boolean = false, onClick: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    var expanded by rememberSaveable(a.id) { mutableStateOf(expandedByDefault) }
    CardBox(
        onClick = onClick ?: { expanded = !expanded },
        onClickLabel = if (onClick != null) stringResource(R.string.open_workout) else if (expanded) stringResource(R.string.hide_exercises) else stringResource(R.string.show_exercises),
        padding = 16.dp,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dayLabel(a.epochDay, today), style = plex(14.sp, FontWeight.Medium), color = Jk.Muted)
                    Text(a.title, style = plex(16.sp, FontWeight.SemiBold), color = Jk.Ink)
                    Text(stringResource(R.string.sets_3, Strings.plural(R.plurals.exercises, a.exercises.size), a.setsDone, a.setsTotal), style = plex(13.sp), color = Jk.Muted)
                }
                StatusPill(a, today)
            }
            if (expanded) AssignmentDetails(a)
            actions()
        }
    }
}

/** Every exercise in a workout with its sets; sets not done yet are in brackets. */
@Composable
private fun AssignmentDetails(a: Assignment) {
    Spacer(Modifier.height(8.dp))
    a.exercises.forEach { e ->
        val name = ExerciseRepo.get(e.exerciseId)?.name ?: e.exerciseId.replace('_', ' ')
        Text((if (e.done) "✓ " else "• ") + name, style = plex(15.sp), color = Jk.Ink)
        Text(e.sets.joinToString("  ") { st ->
            val v = if (st.timed) formatDuration(st.seconds.toLong()) else repsAndWeight(st.reps, st.weightKg, e.exerciseId)
            if (st.done) v else "($v)"
        }, Modifier.padding(start = 14.dp, bottom = 4.dp), style = plex(13.sp), color = Jk.Muted)
    }
    if (a.memberNote.isNotBlank()) Text(stringResource(R.string.member_3, a.memberNote), style = plex(13.sp), color = Jk.Ink)
    if (a.trainerNote.isNotBlank()) Text(stringResource(R.string.coach_2, a.trainerNote), style = plex(13.sp, FontWeight.SemiBold), color = Jk.Ink)
}
