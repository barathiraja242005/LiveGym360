package com.barathiraja.jk.ui.member

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.ui.gym.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.ExerciseRepo
import com.barathiraja.jk.data.weightStep
import com.barathiraja.jk.data.SetSpec
import com.barathiraja.jk.gym.Assignment
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.BackScreen
import com.barathiraja.jk.ui.components.Confetti
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.style.TextOverflow
import com.barathiraja.jk.gym.Award
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.gym.Scoring
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.ProgressRing
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.plex
import com.barathiraja.jk.ui.gym.AwardBadge
import com.barathiraja.jk.ui.gym.ExerciseCard
import com.barathiraja.jk.ui.gym.GymLoading
import com.barathiraja.jk.ui.gym.MemberLine
import com.barathiraja.jk.ui.gym.RestBar
import com.barathiraja.jk.ui.gym.SessionSummary
import com.barathiraja.jk.ui.gym.SetEditorRow
import com.barathiraja.jk.ui.gym.ShareStoryButton
import com.barathiraja.jk.ui.gym.awardLook
import com.barathiraja.jk.ui.gym.dayLabel
import com.barathiraja.jk.ui.gym.monthLabel
import com.barathiraja.jk.ui.gym.pct
import com.barathiraja.jk.ui.gym.rememberWorkoutClock

/** Awards this member has won, the owner's and the monthly ones, each with "Share to Instagram story". */
@Composable
internal fun AwardsWonCard(gvm: GymViewModel, m: Person) {
    val awards by gvm.awards.collectAsStateWithLifecycle()
    val given by gvm.givenAwards.collectAsStateWithLifecycle()
    val myAwards = awards.flatMap { a -> a.winners.filterValues { it == m.uid }.keys.map { a.month to it } }
    // Awards the owner handed out by hand count too, newest first.
    val myGiven = given.filter { it.uid == m.uid }
    if (myAwards.isEmpty() && myGiven.isEmpty()) return
    CardBox(padding = 16.dp) {
        Column {
            Text(stringResource(R.string.you_ve_won), style = plex(16.sp, FontWeight.Bold), color = Jk.Ink)
            myGiven.forEach { a ->
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AwardBadge(awardLook(a.emoji, a.title), 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("${a.title} · ${monthLabel(a.month)}", style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink)
                        if (a.note.isNotBlank()) Text(a.note, style = plex(14.sp, line = 18.sp), color = Jk.Muted)
                    }
                }
                ShareStoryButton(gvm, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    gvm.awardStory(a.title, a.emoji, a.uid, a.note, a.month)
                }
            }
            myAwards.forEach { (month, award) ->
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AwardBadge(award.look(), 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("${award.label} · ${monthLabel(month)}", style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink)
                }
                ShareStoryButton(gvm, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    gvm.awardStory(award.label, award.emoji, m.uid, "", month)
                }
            }
        }
    }
}

/** The member's coach, with the last note they wrote on a workout (tap to open that workout and reply). */
@Composable
internal fun CoachCard(coach: Person?, lastNote: Assignment?, today: Long, onOpen: (Assignment) -> Unit) {
    CardBox(padding = 16.dp, onClick = lastNote?.let { { onOpen(it) } }, onClickLabel = stringResource(R.string.open_the_workout_with_this_note)) {
        Column {
            if (coach == null) {
                Text(stringResource(R.string.no_coach_yet), style = plex(16.sp, FontWeight.Bold), color = Jk.Ink)
                Text(stringResource(R.string.the_gym_will_give_you_a),
                    Modifier.padding(top = 4.dp), style = plex(15.sp, line = 21.sp), color = Jk.Muted)
                return@Column
            }
            MemberLine(coach, sub = { Text(stringResource(R.string.your_coach), style = plex(14.sp), color = Jk.Muted) })
            if (lastNote != null) {
                Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Jk.Well).padding(12.dp)) {
                    Text(stringResource(R.string.latest_note, lastNote.title, dayLabel(lastNote.epochDay, today)), style = plex(12.sp, FontWeight.SemiBold), color = Jk.Muted)
                    Text(lastNote.trainerNote, Modifier.padding(top = 4.dp), style = plex(15.sp, line = 21.sp), color = Jk.Ink, maxLines = 4,
                        overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.reply_on_that_workout), Modifier.padding(top = 6.dp), style = plex(13.sp, FontWeight.SemiBold), color = Jk.RedText)
                }
            } else Text(stringResource(R.string.notes_from_on_your_workouts_will, coach.firstName), Modifier.padding(top = 10.dp),
                style = plex(14.sp, line = 19.sp), color = Jk.Muted)
        }
    }
}

/** Member does an assigned workout: tick sets, adjust reps/weight, rest timer between sets. */
@Composable
fun AssignedSessionScreen(id: String, gvm: GymViewModel, nav: NavHostController) {
    val assignments by gvm.assignments.collectAsStateWithLifecycle()
    val me by gvm.me.collectAsStateWithLifecycle()
    val remote = assignments.firstOrNull { it.id == id }
    // Local copy so taps feel instant; Firestore catches up (offline too).
    var a by remember(id) { mutableStateOf(remote) }
    LaunchedEffect(remote) { a = remote }
    val w = a ?: run {
        // No workouts at all means they're still loading, not that this one was removed.
        if (assignments.isEmpty()) GymLoading()
        else BackScreen(stringResource(R.string.workout), onBack = { nav.popBackStack() }) { item { Text(stringResource(R.string.this_workout_was_removed_by_your), style = plex(15.sp)) } }
        return
    }
    val mine = w.memberUid == me?.uid
    val today = gvm.today
    var editing by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable(id) { mutableStateOf(w.memberNote) }
    val focus = LocalFocusManager.current
    val restSec = gvm.restSec
    val clock = rememberWorkoutClock(restSec)

    fun save(updated: Assignment) { a = updated; gvm.saveProgress(updated) }
    // Ticking every set at once is for logging a workout done without the phone; ask first so it's never a slip.
    var confirmAll by rememberSaveable { mutableStateOf(false) }
    if (confirmAll) AlertDialog(onDismissRequest = { confirmAll = false },
        title = { Text(stringResource(R.string.mark_the_whole_workout_done)) },
        text = { Text(stringResource(R.string.every_set_left_is_ticked_as, w.setsTotal - w.setsDone)) },
        confirmButton = { TextButton(onClick = {
            confirmAll = false
            save(w.copy(exercises = w.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true) }) }))
        }) { Text(stringResource(R.string.mark_all_done)) } },
        dismissButton = { TextButton(onClick = { confirmAll = false }) { Text(stringResource(R.string.cancel)) } })
    // Once the coach has checked it the sets are final (the server refuses changes too); a note can still be sent.
    val canEdit = mine && w.epochDay <= today && !w.verified
    val canNote = mine && w.epochDay <= today

    Box(Modifier.fillMaxSize()) {
        BackScreen(w.title, onBack = { nav.popBackStack() }) {
            item { SessionSummary(w, dayLabel(w.epochDay, today), restSec, locked = w.epochDay > today) }
            if (canEdit) item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlainButton(if (editing) stringResource(R.string.done_changing) else stringResource(R.string.change_reps_kg), { editing = !editing },
                        icon = if (editing) Icons.Filled.Check else Icons.Outlined.Edit)
                    if (!w.done && !editing) PlainButton(stringResource(R.string.all_done), { confirmAll = true }, icon = Icons.Outlined.DoneAll)
                }
            }
            // The exercise being done now: the first with a set left, or the last one ticked if they skip around.
            val current = w.exercises.indexOfFirst { e -> e.sets.any { it.done } && !e.done }.takeIf { it >= 0 }
                ?: w.exercises.indexOfFirst { !it.done }
            w.exercises.forEachIndexed { ei, e ->
                item(key = "ex$ei") {
                    val replace = { sets: List<SetSpec> -> save(w.copy(exercises = w.exercises.toMutableList().also { it[ei] = e.copy(sets = sets) })) }
                    val ex = ExerciseRepo.get(e.exerciseId)
                    val step = ex?.weightStep ?: 2.5f
                    ExerciseCard(ei, e, canEdit, current = ei == current, onHowTo = { nav.navigate(Routes.exercise(it)) },
                        onToggle = { si ->
                            val s = e.sets[si]
                            replace(e.sets.toMutableList().also { it[si] = s.copy(done = !s.done) })
                            if (!s.done && w.setsDone + 1 < w.setsTotal) clock.start()
                        },
                        editor = if (!editing) null else { {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                e.sets.forEachIndexed { si, s ->
                                    SetEditorRow(si, s, e.exerciseId, step, onChange = { ns -> replace(e.sets.toMutableList().also { it[si] = ns }) }, onDelete = null)
                                }
                            }
                        } })
                }
            }
            if (mine && w.verified) item {
                Text(stringResource(R.string.checked_by_your_coach_so_the), style = plex(14.sp), color = Jk.Muted)
            }
            if (canNote) item {
                Column {
                    OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.note_for_your_coach_optional)) })
                    if (note.trim() != w.memberNote) PlainButton(stringResource(R.string.send_note), { focus.clearFocus(); note = note.trim(); save(w.copy(memberNote = note)) },
                        Modifier.padding(top = 8.dp))
                }
            }
            if (w.done) item { WorkoutDoneBanner() }
            item { Spacer(Modifier.height(96.dp)) }
        }

        RestBar(clock, next = null, modifier = Modifier.align(Alignment.BottomCenter))
        if (w.done && System.currentTimeMillis() - (w.completedAt ?: 0) < 10 * 60_000) Confetti()
    }
}

/** Shown under a finished workout. Yellow, because it's a reward. */
@Composable
private fun WorkoutDoneBanner() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Jk.Yellow).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.workout_complete_2), style = plex(18.sp, FontWeight.Bold), color = Jk.Black)
        Text(stringResource(R.string.your_coach_can_see_it_now), style = plex(15.sp), color = Jk.Black)
    }
}

