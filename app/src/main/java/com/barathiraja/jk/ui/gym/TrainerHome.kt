package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.gym.AssignStatus
import com.barathiraja.jk.gym.Assignment
import com.barathiraja.jk.gym.OwnerStats
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.shareText
import androidx.compose.runtime.remember
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.RedButton
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.Tone
import com.barathiraja.jk.ui.theme.plex

/*
 * The trainer's app, laid out like the owner's: Home answers "how are my members doing today and what do I need to
 * do?", Members is the ranked list with the member code, and every action lives in one place.
 */

/**
 * Trainer Home: today's card, the one main action (assign a workout), the members who need the trainer (finished
 * workouts to check, members with no plan coming, members who stopped training), and today's workouts.
 */
@Composable
fun TrainerHomeScreen(gvm: GymViewModel, nav: NavHostController) {
    val me by gvm.me.collectAsStateWithLifecycle()
    val gym by gvm.gym.collectAsStateWithLifecycle()
    val people by gvm.people.collectAsStateWithLifecycle()
    val assignments by gvm.assignments.collectAsStateWithLifecycle()
    val scores by gvm.monthScores.collectAsStateWithLifecycle()
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAllNeeds by rememberSaveable { mutableStateOf(false) }
    var showAllToday by rememberSaveable { mutableStateOf(false) }
    val trainer = me ?: return
    val today = gvm.today

    val members = people.filter { it.role == Role.MEMBER && it.active && it.trainerUid == trainer.uid }
    val byUid = members.associateBy { it.uid }
    val mine = assignments.filter { it.trainerUid == trainer.uid && it.memberUid in byUid }
    val todays = mine.filter { it.epochDay == today }
    val month = members.mapNotNull { scores[it.uid] }
    val needs = trainerNeeds(mine, members, digest?.idle.orEmpty(), today, gvm, nav, context)

    JkPage {
        item { GreetingHeader(trainer) }
        item {
            TodayHero(
                label = Strings.get(R.string.today_at, gym?.name ?: Strings.get(R.string.the_gym)),
                done = todays.count { it.done }, total = todays.size,
                unit = if (todays.size == 1) stringResource(R.string.workout_done) else stringResource(R.string.workouts_done_2),
                compare = if (todays.isEmpty()) AnnotatedString(stringResource(R.string.no_workouts_given_for_today_yet))
                    else comparedWithYesterday(todays.count { it.done }, mine.count { it.epochDay == today - 1 && it.done },
                        todays.count { it.status == AssignStatus.IN_PROGRESS }.takeIf { it > 0 }?.let { stringResource(R.string.training_now, it) }),
                monthDone = month.sumOf { it.completed }, monthDue = month.sumOf { it.due },
            )
        }
        item {
            RedButton(stringResource(R.string.assign_a_workout), { nav.navigate(Routes.assign("")) }, Modifier.fillMaxWidth(), Icons.Outlined.Add,
                enabled = members.isNotEmpty())
        }
        item {
            MemberCodesCard(listOf(MemberCode(trainer, trainer.trainerCode.orEmpty())), gym?.name ?: stringResource(R.string.the_gym), gvm, mine = true)
        }

        item {
            Heading(stringResource(R.string.needs_you), if (needs.isEmpty()) null else
                stringResource(R.string.to_check_or_sort_out, if (needs.size == 1) Strings.get(R.string.s_1_thing) else Strings.get(R.string.things, needs.size)))
        }
        item {
            when {
                members.isEmpty() -> AllClearCard(stringResource(R.string.no_members_yet_share_your_member))
                needs.isEmpty() -> AllClearCard(stringResource(R.string.every_finished_workout_is_checked_and))
                else -> NeedsList(needs, showAllNeeds) { showAllNeeds = !showAllNeeds }
            }
        }

        if (todays.isNotEmpty()) {
            item { Heading(stringResource(R.string.today_s_workouts), stringResource(R.string.tap_a_member_to_see_their)) }
            item {
                val rows = todays.sortedBy { if (it.done) 2 else if (it.status == AssignStatus.IN_PROGRESS) 0 else 1 }.mapNotNull { a ->
                    val m = byUid[a.memberUid] ?: return@mapNotNull null
                    val (word, tone) = when {
                        a.done -> (if (a.verified) stringResource(R.string.done_checked) else stringResource(R.string.done)) to Tone.GOOD
                        a.status == AssignStatus.IN_PROGRESS -> stringResource(R.string.in_progress_of, a.exercisesDone, a.exercises.size) to Tone.WARN
                        else -> stringResource(R.string.not_started) to Tone.NONE
                    }
                    NeedRow("t" + a.id, m, word, tone, a.title, onOpen = { nav.navigate(Routes.gymMember(m.uid)) })
                }
                NeedsList(rows, showAllToday) { showAllToday = !showAllToday }
            }
        }
    }
}

/**
 * What needs the trainer, most useful first: finished workouts from the last week waiting to be checked (one tap),
 * members with no workout coming up (assign one), and members who stopped training (message them).
 */
@Composable
private fun trainerNeeds(
    mine: List<Assignment>, members: List<Person>, idle: List<OwnerStats.Idle>, today: Long,
    gvm: GymViewModel, nav: NavHostController, context: Context,
): List<NeedRow> {
    val byUid = members.associateBy { it.uid }
    val toCheck = mine.filter { it.done && !it.verified && it.epochDay in (today - CHECK_DAYS + 1)..today }
        .sortedByDescending { it.epochDay }
        .mapNotNull { a ->
            val m = byUid[a.memberUid] ?: return@mapNotNull null
            NeedRow("v" + a.id, m, stringResource(R.string.finished_2), Tone.GOOD, "${a.title} · ${dayLabel(a.epochDay, today)}",
                onOpen = { nav.navigate(Routes.gymMember(m.uid)) }) {
                SmallAction(Icons.Outlined.Check, stringResource(R.string.mark_s_workout_as_checked, m.firstName), red = false) { gvm.verify(a, true, a.trainerNote) }
            }
        }
    val mineIdle = idle.filter { it.member.uid in byUid }
    val noPlan = mineIdle.filter { !it.assignedRecently }.map { i ->
        val m = i.member
        NeedRow("p" + m.uid, m, stringResource(R.string.no_plan), Tone.WARN, stringResource(R.string.nothing_given_for, daysText(i.days)), onOpen = { nav.navigate(Routes.gymMember(m.uid)) }) {
            SmallPill(stringResource(R.string.assign)) { nav.navigate(Routes.assign(m.uid)) }
        }
    }
    val away = mineIdle.filter { it.assignedRecently }.map { i ->
        val m = i.member
        NeedRow("a" + m.uid, m, stringResource(R.string.away), Tone.BAD, stringResource(R.string.no_workout_in, daysText(i.days)), onOpen = { nav.navigate(Routes.gymMember(m.uid)) }) {
            SmallAction(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.message, m.firstName), red = false) {
                context.whatsApp(Strings.get(R.string.hi_i_haven_t_seen_you, m.firstName))
            }
        }
    }
    return toCheck + noPlan + away
}

private fun daysText(days: Int) = if (days > 30) Strings.get(R.string.s_30_days) else Strings.plural(R.plurals.days, days)

/** Finished workouts this many days back still show up to be checked. */
private const val CHECK_DAYS = 7

/** The trainer's members, best this month first, and the code new members join with (also on Home). */
@Composable
fun TrainerMembersScreen(gvm: GymViewModel, nav: NavHostController) {
    val me by gvm.me.collectAsStateWithLifecycle()
    val gym by gvm.gym.collectAsStateWithLifecycle()
    val people by gvm.people.collectAsStateWithLifecycle()
    val ranking by gvm.memberRanking.collectAsStateWithLifecycle()
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val trainer = me ?: return
    val idle = digest?.idle.orEmpty().associateBy { it.member.uid }
    val mine = ranking.mapNotNull { s -> people.firstOrNull { it.uid == s.uid && it.active && it.trainerUid == trainer.uid }?.let { it to s } }
    val code = trainer.trainerCode.orEmpty()
    var newCode by remember { mutableStateOf(false) }
    if (newCode) AlertDialog(onDismissRequest = { newCode = false },
        title = { Text(stringResource(R.string.make_a_new_member_code)) },
        text = { Text(stringResource(R.string.new_members_will_need_the_new, code) +
            stringResource(R.string.anymore_members_who_already_joined_stay), style = plex(15.sp, line = 21.sp)) },
        confirmButton = { TextButton(onClick = { newCode = false; gvm.newMemberCode() }) {
            Text(stringResource(R.string.make_new_code), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText) } },
        dismissButton = { TextButton(onClick = { newCode = false }) { Text(stringResource(R.string.cancel), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
    val codeCard: LazyListScope.() -> Unit = {
        item { Heading(stringResource(R.string.add_a_member), stringResource(R.string.new_members_sign_in_to_jk)) }
        item {
            CodeHeroCard(stringResource(R.string.your_member_code), stringResource(R.string.members_join_you_with), code, onRename = null,
                onShare = { context.shareText(Strings.get(R.string.join_me_on_the_jk_app, gym?.name ?: Strings.get(R.string.the_gym), code)) },
                onCopy = { copyText(context, Strings.get(R.string.member_code), code); gvm.showMessage(Strings.get(R.string.member_code_copied)) },
                onNewCode = { newCode = true })
        }
    }

    JkPage {
        item { PageTitle(stringResource(R.string.members), stringResource(R.string.your_members_best_this_month_first)) }
        if (mine.isEmpty()) codeCard()
        else {
            leaderboard(mine.mapIndexed { i, (p, s) ->
                memberEntry(p, s, top = i == 0 && s.points > 0, idle[p.uid], hasTrainer = true, extra = Strings.get(R.string.pts, s.points)) {
                    nav.navigate(Routes.gymMember(p.uid))
                }
            }, "mine")
            codeCard()
        }
    }
}
