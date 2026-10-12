package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.gym.OwnerStats
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.gym.PersonStatus
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.gym.Scoring
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.PersonAvatar
import com.barathiraja.jk.ui.components.ProgressBar
import com.barathiraja.jk.ui.components.SegmentTab
import com.barathiraja.jk.ui.components.SegmentedTabs
import com.barathiraja.jk.ui.components.StatusChip
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.Tone
import com.barathiraja.jk.ui.theme.plex
import androidx.compose.ui.res.pluralStringResource

/*
 * The owner's Home answers two questions and nothing else: "how is my gym doing today?" (the black card) and
 * "what do I need to do?" (Needs you). People, awards and the gym code each live on their own tab, once.
 */

@Composable
fun OwnerHomeScreen(gvm: GymViewModel, nav: NavHostController) {
    val gym by gvm.gym.collectAsStateWithLifecycle()
    val people by gvm.people.collectAsStateWithLifecycle()
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    val me by gvm.me.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var rejecting by remember { mutableStateOf<Person?>(null) }
    var choosingFor by remember { mutableStateOf<Person?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val gymName = gym?.name ?: stringResource(R.string.your_gym)

    JkPage {
        item { GreetingHeader(me) }
        val d = digest ?: return@JkPage

        item { TodayCard(d, gymName) }

        // Members whose trainer left come first after join requests: they get no workouts until the owner acts.
        val pending = people.filter { it.role == Role.TRAINER && it.status == PersonStatus.PENDING }
        val orphans = people.filter { it.role == Role.MEMBER && it.active && gvm.trainerOf(it) == null }
        val needs = pending.map { Need.Joining(it) } + orphans.map { Need.NoTrainer(it) } +
            d.idle.filter { i -> orphans.none { it.uid == i.member.uid } }.map { Need.Away(it) }

        item {
            Heading(stringResource(R.string.needs_you), if (needs.isEmpty()) null else
                stringResource(R.string.to_say_yes_to_or_check, if (needs.size == 1) Strings.get(R.string.s_1_person) else Strings.get(R.string.people_2, needs.size)))
        }
        if (needs.isEmpty()) item { AllClearCard(stringResource(R.string.no_one_is_waiting_to_join)) }
        else item {
            val rows = needs.map { n ->
                when (n) {
                    is Need.Joining -> joiningRow(n.p, onApprove = { gvm.approve(n.p) }, onReject = { rejecting = n.p })
                    is Need.NoTrainer -> noTrainerRow(n.p, onOpen = { nav.navigate(Routes.gymMember(n.p.uid)) }, onChoose = { choosingFor = n.p })
                    is Need.Away -> awayRow(n.i, gvm.trainerOf(n.i.member), gymName, context,
                        onOpen = { nav.navigate(Routes.gymMember(n.i.member.uid)) })
                }
            }
            NeedsList(rows, showAll) { showAll = !showAll }
        }

        // Members join through a trainer, so each trainer's code is here for the owner to hand out.
        val codes = people.filter { it.role == Role.TRAINER && it.active }.sortedBy { it.name }
            .map { MemberCode(it, it.trainerCode.orEmpty()) }
        item {
            Heading(stringResource(R.string.member_codes), if (codes.isEmpty()) null
                else stringResource(R.string.new_members_choose_i_m_a))
        }
        item {
            if (codes.isEmpty()) AllClearCard(stringResource(R.string.approve_a_trainer_first_each_trainer))
            else MemberCodesCard(codes, gymName, gvm, mine = false)
        }
    }

    rejecting?.let { p ->
        AlertDialog(onDismissRequest = { rejecting = null },
            title = { Text(stringResource(R.string.reject, p.firstName)) },
            text = { Text(stringResource(R.string.won_t_join_as_a_trainer, p.firstName), style = plex(15.sp, line = 21.sp)) },
            confirmButton = { TextButton(onClick = { rejecting = null; gvm.reject(p) }) {
                Text(stringResource(R.string.reject_2, p.firstName), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText) } },
            dismissButton = { TextButton(onClick = { rejecting = null }) { Text(stringResource(R.string.keep_waiting), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
    }
    choosingFor?.let { m -> ChangeTrainerDialog(m, gvm) { choosingFor = null } }
}

/** Today on the charcoal card: members who trained, compared with yesterday, and the whole gym's month. */
@Composable
private fun TodayCard(d: OwnerStats.Digest, gymName: String) {
    TodayHero(
        label = Strings.get(R.string.today_at, gymName), done = d.trainedToday, total = d.members,
        unit = if (d.members == 1) stringResource(R.string.member_trained) else stringResource(R.string.members_trained),
        compare = if (d.members == 0) AnnotatedString(stringResource(R.string.members_join_through_their_trainer))
            else comparedWithYesterday(d.trainedToday, d.trainedYesterday, d.inProgressToday.takeIf { it > 0 }?.let { stringResource(R.string.training_now, it) }),
        monthDone = d.trainers.sumOf { it.done }, monthDue = d.trainers.sumOf { it.due },
    )
}

// ---------- Needs you ----------

private sealed interface Need {
    val key: String
    data class Joining(val p: Person) : Need { override val key get() = "j" + p.uid }
    data class Away(val i: OwnerStats.Idle) : Need { override val key get() = "a" + i.member.uid }
    data class NoTrainer(val p: Person) : Need { override val key get() = "n" + p.uid }
}

@Composable
private fun joiningRow(p: Person, onApprove: () -> Unit, onReject: () -> Unit) = NeedRow(
    "j" + p.uid, p, stringResource(R.string.new_trainer), Tone.WARN, stringResource(R.string.wants_to_join), onOpen = null,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SmallAction(Icons.Outlined.Close, stringResource(R.string.reject_2, p.firstName), red = false, onReject)
        SmallAction(Icons.Outlined.Check, stringResource(R.string.approve, p.firstName), red = true, onApprove)
    }
}

@Composable
private fun noTrainerRow(m: Person, onOpen: () -> Unit, onChoose: () -> Unit) = NeedRow(
    "n" + m.uid, m, stringResource(R.string.no_trainer), Tone.BAD, stringResource(R.string.their_trainer_left), onOpen,
) { SmallPill(stringResource(R.string.choose), onChoose) }

@Composable
private fun awayRow(i: OwnerStats.Idle, trainer: Person?, gymName: String, context: Context, onOpen: () -> Unit): NeedRow {
    val m = i.member
    // The trainer to nudge when they gave no workout lately; null means the member is simply away.
    val nudge = trainer?.takeIf { !i.assignedRecently }
    val days = if (i.days > 30) stringResource(R.string.s_30_days) else pluralStringResource(R.plurals.days, i.days, i.days)
    return NeedRow(
        "a" + m.uid, m, if (nudge != null) stringResource(R.string.no_plan) else stringResource(R.string.away), if (nudge != null) Tone.WARN else Tone.BAD,
        if (nudge != null) stringResource(R.string.no_plan_for, days) else stringResource(R.string.no_workout_in, days), onOpen,
    ) {
        SmallAction(Icons.AutoMirrored.Outlined.Send, if (nudge != null) stringResource(R.string.message, nudge.firstName) else stringResource(R.string.message, m.firstName), red = false) {
            if (nudge != null) context.whatsApp(Strings.get(R.string.hi_hasn_t_had_a_workout, nudge.firstName, m.name, i.days))
            else context.whatsApp(Strings.get(R.string.hi_we_haven_t_seen_you, m.firstName, gymName))
        }
    }
}

/** A small status chip, then a short muted line after it; the name above gets the full width. */
@Composable
private fun ChipLine(chip: String, tone: Tone, line: String, lines: Int) {
    Row(verticalAlignment = Alignment.Top) {
        StatusChip(chip, tone, Modifier.padding(top = 1.dp), small = true)
        Spacer(Modifier.width(6.dp))
        Text(line, style = plex(13.sp, line = 18.sp), color = Jk.Muted, maxLines = lines, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- People tab ----------

/** Everyone in the gym on one tab, Members | Trainers, best first. Tapping someone opens their page. */
@Composable
fun OwnerPeopleScreen(gvm: GymViewModel, nav: NavHostController) {
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    val people by gvm.people.collectAsStateWithLifecycle()
    val ranking by gvm.memberRanking.collectAsStateWithLifecycle()
    var trainersTab by rememberSaveable { mutableStateOf(false) }
    val d = digest
    val trainers = d?.trainers.orEmpty().sortedWith(compareByDescending<OwnerStats.TrainerRow> { it.due > 0 }.thenByDescending { it.rate })
    val idle = d?.idle.orEmpty().associateBy { it.member.uid }
    val members = ranking.mapNotNull { s -> people.firstOrNull { it.uid == s.uid && it.active }?.let { it to s } }

    JkPage {
        item { PageTitle(stringResource(R.string.people), stringResource(R.string.everyone_in_your_gym_best_this)) }
        item {
            SegmentedTabs(listOf(SegmentTab(stringResource(R.string.members), members.size), SegmentTab(stringResource(R.string.trainers), trainers.size)),
                if (trainersTab) 1 else 0, { trainersTab = it == 1 })
        }
        item {
            Text(
                if (trainersTab) stringResource(R.string.workouts_their_members_finished_this_month)
                else stringResource(R.string.workouts_each_member_finished_this_month),
                style = plex(14.sp, line = 19.sp), color = Jk.Muted, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        // Both tabs become the same kind of entries, so members and trainers look exactly alike.
        val entries = if (trainersTab) trainers.mapIndexed { i, t ->
            RankEntry(
                key = "t" + t.trainer.uid, person = t.trainer, ranked = t.due > 0,
                status = trainerStatus(t, top = i == 0 && t.due > 0),
                pct = if (t.due > 0) Math.round(t.rate * 100) else null,
                detail = if (t.due > 0) Strings.get(R.string.of_done_2, t.done, t.due, Strings.plural(R.plurals.members, t.members)) else Strings.get(R.string.no_workouts_yet_2, Strings.plural(R.plurals.members, t.members)),
                onClick = { nav.navigate(Routes.gymTrainer(t.trainer.uid)) },
            )
        } else members.mapIndexed { i, (p, sc) ->
            val trainer = gvm.trainerOf(p)
            memberEntry(p, sc, top = i == 0 && sc.points > 0, idle[p.uid], trainer != null, trainer?.firstName) {
                nav.navigate(Routes.gymMember(p.uid))
            }
        }
        if (entries.isEmpty()) item {
            Empty(if (trainersTab) stringResource(R.string.no_trainers_yet_share_your_gym)
                else stringResource(R.string.no_members_yet_trainers_add_members))
        }
        leaderboard(entries, if (trainersTab) "trainers" else "members")
    }
}

@Composable
private fun Empty(text: String) {
    CardBox { Text(text, style = plex(15.sp, line = 21.sp), color = Jk.Muted) }
}

internal fun trainerStatus(t: OwnerStats.TrainerRow, top: Boolean): Pair<String, Tone> = when {
    top -> Strings.get(R.string.top_trainer) to Tone.TOP
    t.due == 0 -> Strings.get(R.string.no_workouts_yet) to Tone.NONE
    t.rate >= 0.7f -> Strings.get(R.string.doing_well) to Tone.GOOD
    t.rate >= 0.4f -> Strings.get(R.string.could_do_better) to Tone.WARN
    else -> Strings.get(R.string.falling_behind) to Tone.BAD
}

/** A member's status word and its tone; the same rules everywhere the owner sees members. */
internal fun memberStatus(s: Scoring.MemberScore?, top: Boolean, idle: OwnerStats.Idle?, hasTrainer: Boolean): Pair<String, Tone> {
    val noPlan = idle != null && !idle.assignedRecently && hasTrainer
    return when {
        !hasTrainer -> Strings.get(R.string.no_trainer) to Tone.BAD
        top -> Strings.get(R.string.top_member) to Tone.TOP
        noPlan -> Strings.get(R.string.no_plan) to Tone.WARN
        idle != null -> Strings.get(R.string.away) to Tone.BAD
        s != null && s.due == 0 && s.setsDone > 0 -> Strings.get(R.string.started) to Tone.NONE
        s == null || s.due == 0 -> Strings.get(R.string.no_workouts_yet) to Tone.NONE
        s.rate >= 0.7f -> Strings.get(R.string.doing_well) to Tone.GOOD
        s.rate >= 0.4f -> Strings.get(R.string.could_do_better) to Tone.WARN
        else -> Strings.get(R.string.falling_behind) to Tone.BAD
    }
}

/** A compact list row for one person: face, name with status, one line of numbers and a thin bar. */
@Composable
private fun PersonLine(
    photo: String?, name: String, status: Pair<String, Tone>, line: String, fraction: Float?, onClick: () -> Unit,
) {
    CardBox(onClick = onClick, onClickLabel = stringResource(R.string.open, name), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(photo, name, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ChipLine(status.first, status.second, line, lines = 1)
                if (fraction != null) ProgressBar(fraction, Jk.Well, if (status.second == Tone.BAD) Jk.Red else Jk.Ink, "row-$name-$fraction", 5.dp)
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(22.dp), tint = Jk.Muted)
        }
    }
}

/** A member row for other pages (a trainer's members): same look as the People tab, without the rank. */
@Composable
internal fun MemberCard(p: Person, s: Scoring.MemberScore, idle: OwnerStats.Idle?, trainer: Person?, onClick: () -> Unit) {
    PersonLine(
        p.photoUrl, p.name, memberStatus(s, false, idle, trainer != null),
        when {
            idle != null -> stringResource(R.string.no_workout_for, if (idle.days > 30) Strings.get(R.string.over_a_month) else Strings.plural(R.plurals.days, idle.days))
            s.due == 0 -> stringResource(R.string.no_workouts_given_yet_this_month)
            else -> stringResource(R.string.finished_of_this_month, s.completed, Strings.plural(R.plurals.workouts, s.due))
        },
        s.rate.takeIf { s.due > 0 }, onClick,
    )
}
