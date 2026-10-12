package com.barathiraja.jk.ui.member

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.steps.rememberStepPermission
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.domain.Health
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.gym.firstNameOf
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.switchTab
import com.barathiraja.jk.ui.components.Avatar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.compose.ui.graphics.vector.ImageVector
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PersonAvatar
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.ProgressRing
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.plex
import com.barathiraja.jk.ui.gym.AssignmentCard
import com.barathiraja.jk.ui.gym.RankCard
import com.barathiraja.jk.ui.gym.TodayWorkoutCard
import com.barathiraja.jk.ui.gym.greeting

/**
 * A gym member's Today: the coach's workout for today (or the next one), where they stand in the gym, and one card
 * of daily habits. Nothing else competes with the coach's plan.
 */
@Composable
fun MemberTodayScreen(vm: JkViewModel, gvm: GymViewModel, nav: NavHostController) {
    val me by gvm.me.collectAsStateWithLifecycle()
    val mine by gvm.myWorkouts.collectAsStateWithLifecycle()
    val streak by gvm.myStreak.collectAsStateWithLifecycle()
    val ranking by gvm.memberRanking.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val m = me ?: return
    if (m.role != Role.MEMBER) return
    val today = gvm.today
    val coach = gvm.trainerOf(m)
    val todays = mine.filter { it.epochDay == today }.minByOrNull { if (it.done) 1 else 0 }
    val next = mine.filter { it.epochDay > today }.minByOrNull { it.epochDay }
    val rank = ranking.indexOfFirst { it.uid == m.uid }

    JkPage {
        item {
            Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern(stringResource(R.string.eeee_d_mmm))), style = plex(14.sp, FontWeight.Medium), color = Jk.RedText)
                    Text("${greeting()}, ${firstNameOf(if (gvm.testMode) m.name else profile.name.ifBlank { m.name })}",
                        style = plex(24.sp, FontWeight.Bold, line = 30.sp, tracking = (-0.4).sp), color = Jk.Ink)
                }
            }
        }
        item { StreakLine(streak, todays?.done == true) }
        when {
            todays != null -> item { TodayWorkoutCard(todays, coach?.firstName.orEmpty(), gvm.restSec) { nav.navigate(Routes.assigned(todays.id)) } }
            else -> item {
                CardBox {
                    Column {
                        Text(if (mine.isEmpty()) stringResource(R.string.your_first_workout_is_on_its) else stringResource(R.string.rest_day_2), style = plex(18.sp, FontWeight.Bold), color = Jk.Ink)
                        Text(when {
                            mine.isEmpty() -> stringResource(R.string.will_send_it_soon_until_then, coach?.let { Strings.get(R.string.coach_3, it.firstName) } ?: Strings.get(R.string.your_coach))
                            else -> stringResource(R.string.nothing_set_for_today_rest_helps)
                        }, Modifier.padding(top = 4.dp), style = plex(15.sp, line = 21.sp), color = Jk.Muted)
                    }
                }
            }
        }
        // After today's is done (or on a rest day) the next one is a glance away.
        if (next != null && (todays == null || todays.done)) item {
            Heading(stringResource(R.string.next_workout))
        }
        if (next != null && (todays == null || todays.done)) item {
            AssignmentCard(next, today, onClick = { nav.navigate(Routes.assigned(next.id)) })
        }
        if (rank >= 0) item {
            val s = ranking[rank]
            val ahead = ranking.getOrNull(rank - 1)
            RankCard(rank + 1, s.points, ahead?.let { it.points - s.points }, ahead?.let { gvm.person(it.uid)?.firstName }) {
                nav.navigate(Routes.RANKS)
            }
        }
        item { HabitsCard(vm, nav) }
    }
}

/** The member's photo: the one they picked on this phone, else their Google photo, else their initial. */
@Composable
internal fun MyAvatarButton(vm: JkViewModel, gvm: GymViewModel, size: Dp, onClick: () -> Unit) {
    val local by vm.avatar.collectAsStateWithLifecycle()
    val me by gvm.me.collectAsStateWithLifecycle()
    val p = me ?: return
    if (local != null) Avatar(local, p.name, size, onClick)
    else Box(Modifier.size(maxOf(size, 48.dp)).clip(CircleShape)
        .clickable(onClickLabel = stringResource(R.string.open_your_profile), role = SemanticsRole.Button, onClick = onClick)
        .semantics { contentDescription = Strings.get(R.string.your_profile) }, contentAlignment = Alignment.Center) { PersonAvatar(p.photoUrl, p.name, size) }
}

/** Workouts done in a row, counted in workouts (not days), so the coach's rest days never break it. */
@Composable
private fun StreakLine(streak: Int, doneToday: Boolean) {
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(22.dp), tint = if (streak > 0) Jk.RedText else Jk.Muted)
        Spacer(Modifier.width(6.dp))
        Text(when {
            streak == 0 -> stringResource(R.string.finish_a_workout_to_start_a)
            doneToday -> stringResource(R.string.in_a_row_nice_work_today, Strings.plural(R.plurals.workouts, streak))
            else -> stringResource(R.string.in_a_row_keep_it_going, Strings.plural(R.plurals.workouts, streak))
        }, style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink)
    }
}

/** Steps and food for today in one card. */
@Composable
private fun HabitsCard(vm: JkViewModel, nav: NavHostController) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val steps by vm.stepsToday.collectAsStateWithLifecycle()
    val food by vm.foodToday.collectAsStateWithLifecycle()
    val sessions by vm.weekSessions.collectAsStateWithLifecycle()
    val stepPerm = rememberStepPermission { vm.startSteps() }
    val today by vm.currentDay.collectAsStateWithLifecycle()
    val burned = sessions.filter { it.epochDay == today }.sumOf { it.calories } + Health.stepCalories(steps, profile.weightKg)
    val eaten = food.sumOf { it.kcal }
    val target = Health.targetCalories(profile)

    CardBox(padding = 16.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.today_s_habits), Modifier.weight(1f), style = plex(16.sp, FontWeight.Bold), color = Jk.Ink)
                Text(stringResource(R.string.kcal_burned, burned), style = plex(13.sp, FontWeight.Medium), color = Jk.Muted)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                when {
                    !stepPerm.granted && (stepPerm.canAskAllDay || vm.stepSensorAvailable) ->
                        Habit(stringResource(R.string.off), stringResource(R.string.steps_2), stringResource(R.string.tap_to_count), 0f, onClick = stepPerm.ask)
                    !stepPerm.granted -> Habit("–", stringResource(R.string.steps_2), stringResource(R.string.no_step_sensor), 0f, onClick = null)
                    else -> Habit("%,d".format(steps), stringResource(R.string.steps_2), "of %,d".format(settings.stepGoal), steps / settings.stepGoal.toFloat(), onClick = null)
                }
                Habit("$eaten", stringResource(R.string.kcal_eaten), stringResource(R.string.of_3, target), eaten / target.toFloat().coerceAtLeast(1f)) { nav.switchTab(Routes.FOOD) }
            }
        }
    }
}

/** One habit: a ring with the number in it, its unit and goal under it. Full rings turn yellow. */
@Composable
private fun Habit(value: String, unit: String, goal: String, fraction: Float, onClick: (() -> Unit)?) {
    Column(
        Modifier.width(96.dp).clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val full = fraction >= 1f
        ProgressRing(fraction.coerceIn(0f, 1f), 74.dp, 7.dp, Jk.Well, if (full) Jk.Yellow else Jk.Ink, key = unit) {
            Text(value, style = plex(17.sp, FontWeight.Bold), color = Jk.Ink, maxLines = 1)
        }
        Text(unit, Modifier.padding(top = 6.dp), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink, textAlign = TextAlign.Center)
        Text(goal, style = plex(13.sp), color = Jk.Muted, textAlign = TextAlign.Center)
    }
}
