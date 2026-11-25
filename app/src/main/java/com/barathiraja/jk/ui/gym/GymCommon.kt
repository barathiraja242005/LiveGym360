package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barathiraja.jk.data.SetSpec
import com.barathiraja.jk.data.weightLabel
import com.barathiraja.jk.gym.AssignStatus
import com.barathiraja.jk.gym.Assignment
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.gym.GymState
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.components.formatDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.PersonAvatar
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.StatusChip
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.Tone
import com.barathiraja.jk.ui.theme.plex
import com.barathiraja.jk.gym.MAX_KG
import com.barathiraja.jk.gym.MAX_REPS
import com.barathiraja.jk.gym.MAX_SET_SECONDS

private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

fun dayLabel(epochDay: Long, today: Long): String = when (epochDay) {
    today -> Strings.get(R.string.today_2)
    today + 1 -> Strings.get(R.string.tomorrow)
    today - 1 -> Strings.get(R.string.yesterday)
    else -> LocalDate.ofEpochDay(epochDay).format(dayFmt)
}

/** Status of one assignment as a word in a chip: done / in progress / missed / not started. */
@Composable
fun StatusPill(a: Assignment?, today: Long, modifier: Modifier = Modifier) {
    val (text, tone) = when {
        a == null -> stringResource(R.string.nothing_assigned) to Tone.NONE
        a.status == AssignStatus.DONE -> (if (a.verified) stringResource(R.string.done_verified) else stringResource(R.string.done)) to Tone.GOOD
        a.status == AssignStatus.IN_PROGRESS -> stringResource(R.string.in_progress, a.exercisesDone, a.exercises.size) to Tone.WARN
        a.epochDay < today -> stringResource(R.string.missed) to Tone.BAD
        else -> stringResource(R.string.not_started) to Tone.NONE
    }
    StatusChip(text, tone, modifier)
}

/** A person's photo and name in a row, with an optional line under the name and something on the right. */
@Composable
internal fun MemberLine(p: Person, modifier: Modifier = Modifier, size: Dp = 44.dp, trailing: @Composable () -> Unit = {}, sub: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PersonAvatar(p.photoUrl, p.name, size)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = plex(16.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            sub()
        }
        trailing()
    }
}

/** Completion rate as a percentage string, or "–" when nothing was due. */
fun pct(done: Int, due: Int) = if (due == 0) "–" else "${Math.round(done * 100f / due)}%"

/** Gym section on a member's Me screen (staff have their own Me tab): who you are in the gym, leave, sign out; or join a gym if using JK alone. */
@Composable
fun GymAccountCard(gvm: GymViewModel) {
    val state by gvm.state.collectAsStateWithLifecycle()
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    when (val s = state) {
        is GymState.Ready -> CardBox {
            Column {
                Text(s.gym.name, style = plex(17.sp, FontWeight.SemiBold), color = Jk.Ink)
                val role = when (s.me.role) { Role.OWNER -> stringResource(R.string.owner); Role.TRAINER -> stringResource(R.string.trainer); Role.MEMBER -> stringResource(R.string.member_2) }
                Text(role + (gvm.trainerOf(s.me)?.let { stringResource(R.string.coach, it.name) } ?: ""), style = plex(15.sp), color = Jk.Muted)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.me.role != Role.OWNER) PlainButton(stringResource(R.string.leave_gym), { confirmLeave = true }, ink = Jk.RedText)
                    PlainButton(stringResource(R.string.sign_out), { confirmSignOut = true })
                }
                if (s.me.role != Role.OWNER) DeleteAccountButton(gvm, Modifier.padding(top = 4.dp))
            }
        }
        else -> {}
    }
    if (confirmSignOut) AlertDialog(onDismissRequest = { confirmSignOut = false },
        title = { Text(stringResource(R.string.sign_out_2)) },
        text = { Text(stringResource(R.string.your_gym_workouts_stay_safe_in)) },
        confirmButton = { TextButton(onClick = { confirmSignOut = false; gvm.signOut() }) { Text(stringResource(R.string.sign_out)) } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) } })
    if (confirmLeave) AlertDialog(onDismissRequest = { confirmLeave = false },
        title = { Text(stringResource(R.string.leave_the_gym)) },
        text = { Text(stringResource(R.string.you_ll_stop_getting_workouts_from)) },
        confirmButton = { TextButton(onClick = { confirmLeave = false; gvm.leaveGym() }) { Text(stringResource(R.string.leave)) } },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(stringResource(R.string.cancel)) } })
}

/**
 * "Delete my account", with a confirmation that says exactly what goes and what stays. Not for the owner, whose
 * account runs the gym.
 */
@Composable
internal fun DeleteAccountButton(gvm: GymViewModel, modifier: Modifier = Modifier) {
    var asking by remember { mutableStateOf(false) }
    TextButton(onClick = { asking = true }, modifier = modifier) {
        Text(stringResource(R.string.delete_my_account), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText)
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.delete_your_account)) },
        text = { Text(stringResource(R.string.your_name_and_photo_are_removed) +
            stringResource(R.string.everything_on_this_phone_is_cleared),
            style = plex(15.sp, line = 21.sp)) },
        confirmButton = { TextButton(onClick = { asking = false; gvm.deleteAccount() }) {
            Text(stringResource(R.string.delete), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText) } },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
}

/** One set as "reps × kg" (or seconds) with small steppers; fits inside a card. */
@Composable
fun SetEditorRow(index: Int, s: SetSpec, exerciseId: String, step: Float, onChange: (SetSpec) -> Unit, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${index + 1}", Modifier.width(22.dp), style = plex(15.sp, FontWeight.SemiBold), color = Jk.RedText)
        if (s.timed) {
            MiniStepper(formatDuration(s.seconds.toLong()), stringResource(R.string.time_2), Modifier.weight(1f),
                { onChange(s.copy(seconds = (s.seconds - 15).coerceAtLeast(10))) }, { onChange(s.copy(seconds = (s.seconds + 15).coerceAtMost(MAX_SET_SECONDS))) })
        } else {
            MiniStepper("${s.reps}", stringResource(R.string.reps_2), Modifier.weight(1f),
                { onChange(s.copy(reps = (s.reps - 1).coerceAtLeast(1))) }, { onChange(s.copy(reps = (s.reps + 1).coerceAtMost(MAX_REPS))) })
            MiniStepper(weightLabel(s.weightKg, exerciseId), stringResource(R.string.kg_2), Modifier.weight(1f),
                { onChange(s.copy(weightKg = (s.weightKg - step).coerceAtLeast(0f))) }, { onChange(s.copy(weightKg = (s.weightKg + step).coerceAtMost(MAX_KG))) })
        }
        // IconButton keeps a 48dp target around its smaller icon.
        if (onDelete != null) IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Close, stringResource(R.string.delete_set_2, index + 1), Modifier.size(18.dp), tint = Jk.Muted)
        } else Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun MiniStepper(value: String, unit: String, modifier: Modifier, minus: () -> Unit, plus: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        StepButton(Icons.Filled.Remove, stringResource(R.string.less_2, unit), minus)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = plex(16.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1, softWrap = false)
            Text(unit, style = plex(13.sp), color = Jk.Muted)
        }
        StepButton(Icons.Filled.Add, stringResource(R.string.more_3, unit), plus)
    }
}

/**
 * A ± button: a 30dp circle to look at inside a 36 × 48dp target. Two steppers and a delete button must fit one
 * row of a card, so the target is narrower than 48dp; Compose widens touches on small targets to 48dp, and the
 * value text between the buttons isn't tappable, so nothing else competes for those touches.
 */
@Composable
private fun StepButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.width(36.dp).height(48.dp)
            .clickable(remember { MutableInteractionSource() }, ripple(bounded = false, radius = 22.dp), role = SemanticsRole.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Jk.Well), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp), tint = Jk.Ink)
        }
    }
}

