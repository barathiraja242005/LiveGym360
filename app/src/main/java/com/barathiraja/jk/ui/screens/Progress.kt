package com.barathiraja.jk.ui.screens

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.components.appLocale
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.theme.plex
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barathiraja.jk.data.trimZero
import com.barathiraja.jk.domain.Health
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.components.BarChart
import com.barathiraja.jk.ui.components.LineChart
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.ExerciseRepo
import com.barathiraja.jk.gym.Assignment
import com.barathiraja.jk.gym.Lifts
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.RoundBack
import androidx.compose.foundation.layout.offset
import com.barathiraja.jk.ui.gym.dayLabel

@Composable
fun ProgressScreen(vm: JkViewModel, nav: NavHostController, gvm: GymViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val weekSessions by vm.weekSessions.collectAsStateWithLifecycle()
    val weekSteps by vm.weekSteps.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    var addWeight by remember { mutableStateOf(false) }
    val photos by vm.photos.collectAsStateWithLifecycle()
    // The coach's workouts, for the workout streak and the strength list.
    val mine by gvm.myWorkouts.collectAsStateWithLifecycle()

    val today by vm.currentDay.collectAsStateWithLifecycle()
    val days = (today - 6..today).toList()
    val locale = appLocale()
    val labels = days.map { LocalDate.ofEpochDay(it).dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(2) }
    val week = weekSessions.filter { it.epochDay in days }
    val minutes = days.map { d -> week.filter { it.epochDay == d }.sumOf { it.durationSec } / 60f }
    val steps = days.map { d -> (weekSteps.firstOrNull { it.epochDay == d }?.steps ?: 0).toFloat() }
    val inARow by gvm.myStreak.collectAsStateWithLifecycle()

    if (addWeight) WeightDialog(profile.weightKg, onDismiss = { addWeight = false }) { vm.logWeight(it); addWeight = false }

    JkPage {
        item {
            // Opened from Me, so it has a way back.
            Column {
                Box(Modifier.offset(x = (-4).dp)) { RoundBack { nav.popBackStack() } }
                Text(stringResource(R.string.last_7_days), style = plex(14.sp, FontWeight.Medium), color = Jk.RedText,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp))
                Text(stringResource(R.string.progress), style = plex(24.sp, FontWeight.Bold, line = 30.sp, tracking = (-0.4).sp), color = Jk.Ink,
                    modifier = Modifier.padding(start = 4.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Summary("${week.size}", stringResource(R.string.workouts), Modifier.weight(1f))
                Summary("${week.sumOf { it.durationSec } / 60}", stringResource(R.string.minutes), Modifier.weight(1f))
                Summary("$inARow", stringResource(R.string.in_a_row), Modifier.weight(1f))
            }
        }
        item {
            ChartCard(stringResource(R.string.workout_minutes), if (minutes.sum() == 0f) stringResource(R.string.no_workouts_in_the_last_7) else stringResource(R.string.min_in_the_last_7_days, minutes.sum().toInt()), (if (minutes.sum() > 0f) { { BarChart(minutes, labels, Jk.Red) } } else null))
        }
        item { StrengthCard(mine, today, nav) }
        item {
            CardBox(padding = 16.dp) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.body_weight), style = plex(17.sp, FontWeight.Bold), color = Jk.Ink)
                            val bmi = Health.bmi(profile.weightKg, profile.heightCm)
                            Text("%.1f kg · BMI %.1f (%s)".format(profile.weightKg, bmi, Health.bmiCategory(bmi)), style = plex(14.sp), color = Jk.Muted)
                        }
                        PlainButton(stringResource(R.string.log), { addWeight = true }, icon = Icons.Filled.Add)
                    }
                    if (weights.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        LineChart(weights.takeLast(30).map { it.kg }, Jk.Ink)
                        val change = weights.last().kg - weights.first().kg
                        Text("%+.1f kg since %s".format(change, LocalDate.ofEpochDay(weights.first().epochDay).format(DateTimeFormatter.ofPattern(stringResource(R.string.d_mmm)))),
                            style = plex(13.sp), color = Jk.Muted)
                    } else Text(stringResource(R.string.log_your_weight_on_a_few), Modifier.padding(top = 8.dp),
                        style = plex(13.sp, line = 18.sp), color = Jk.Muted)
                }
            }
        }
        item {
            ChartCard(stringResource(R.string.steps), if (steps.sum() == 0f) stringResource(R.string.no_steps_counted_yet_steps_are) else "%,d in the last 7 days".format(steps.sum().toInt()), (if (steps.sum() > 0f) { { BarChart(steps, labels, Jk.Ink, goal = settings.stepGoal.toFloat()) } } else null))
        }
        item {
            NavRow(Icons.Outlined.PhotoCamera, stringResource(R.string.transformation_photos),
                when { photos.size >= 2 -> stringResource(R.string.compare_before_and_after); photos.size == 1 -> stringResource(R.string.s_1_photo_add_another_to_compare); else -> stringResource(R.string.add_progress_photos) }) { nav.navigate(Routes.PHOTOS) }
        }
        if (sessions.isNotEmpty()) {
            item { Heading(stringResource(R.string.history)) }
            item {
                CardBox(padding = 0.dp) {
                    Column {
                        sessions.take(30).forEachIndexed { i, s ->
                            if (i > 0) Box(Modifier.padding(start = 16.dp).fillMaxWidth()
                                .height(1.dp).background(Jk.Line))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.title, style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1)
                                    Text(historyFmt.format(Instant.ofEpochMilli(s.finishedAt)), style = plex(13.sp), color = Jk.Muted)
                                }
                                Text(stringResource(R.string.min_kcal, s.durationSec / 60, s.calories), style = plex(13.sp, FontWeight.Medium), color = Jk.Ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Heaviest set per exercise from the coach's workouts, and how far it has gone up since the first time. */
@Composable
private fun StrengthCard(mine: List<Assignment>, today: Long, nav: NavHostController) {
    val bests = remember(mine) { Lifts.bests(mine) }
    CardBox(padding = 16.dp) {
        Column {
            Text(stringResource(R.string.strength), style = plex(17.sp, FontWeight.Bold), color = Jk.Ink)
            if (bests.isEmpty()) {
                Text(stringResource(R.string.your_heaviest_set_for_each_exercise),
                    Modifier.padding(top = 4.dp), style = plex(14.sp, line = 20.sp), color = Jk.Muted)
                return@Column
            }
            Text(stringResource(R.string.your_heaviest_set_for_each_exercise_2), Modifier.padding(top = 2.dp),
                style = plex(13.sp, line = 18.sp), color = Jk.Muted)
            bests.take(8).forEach { b ->
                val name = ExerciseRepo.get(b.exerciseId)?.name ?: b.exerciseId.replace('_', ' ')
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)
                    .clickable(onClickLabel = stringResource(R.string.open, name)) { nav.navigate(Routes.exercise(b.exerciseId)) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        val day = dayLabel(b.lastDay, today)
                        Text(stringResource(R.string.last_done, if (b.lastDay >= today - 1) day.lowercase() else stringResource(R.string.on, day)), style = plex(13.sp), color = Jk.Muted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${kg(b.bestKg)} × ${b.bestReps}", style = plex(16.sp, FontWeight.Bold), color = Jk.Ink)
                        if (b.gainKg > 0f) Text("+${kg(b.gainKg)}", style = plex(13.sp, FontWeight.SemiBold), color = Jk.RedText)
                    }
                }
            }
        }
    }
}

private fun kg(v: Float) = Strings.get(R.string.kg_3, v.trimZero())

private val historyFmt = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm").withZone(ZoneId.systemDefault())

@Composable
private fun Summary(value: String, label: String, modifier: Modifier) {
    CardBox(modifier, padding = 14.dp) {
        Column {
            Text(value, style = plex(24.sp, FontWeight.Bold), color = Jk.Ink)
            Text(label, style = plex(13.sp, FontWeight.Medium), color = Jk.Muted)
        }
    }
}

@Composable
private fun ChartCard(title: String, sub: String, chart: (@Composable () -> Unit)?) {
    CardBox(padding = 16.dp) {
        Column {
            Text(title, style = plex(17.sp, FontWeight.Bold), color = Jk.Ink)
            Text(sub, style = plex(14.sp, line = 19.sp), color = Jk.Muted)
            // No chart when there's nothing to draw; the line above says why.
            if (chart != null) Box(Modifier.padding(top = 12.dp)) { chart() }
        }
    }
}

@Composable
fun WeightDialog(current: Float, onDismiss: () -> Unit, onSave: (Float) -> Unit) {
    var text by remember { mutableStateOf("%.1f".format(Locale.US, current)) }
    val value = text.toFloatOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_today_s_weight)) },
        text = { NumberField(text, { text = it }, stringResource(R.string.weight_kg_2)) },
        confirmButton = {
            TextButton(onClick = { onSave(value!!) }, enabled = value != null && value in 25f..300f) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
