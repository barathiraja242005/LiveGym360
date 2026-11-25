package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.gym.Award
import com.barathiraja.jk.gym.MonthAwards
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.gym.Scoring
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import com.barathiraja.jk.ui.components.RoundBack
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.PersonAvatar
import com.barathiraja.jk.ui.components.SegmentTab
import com.barathiraja.jk.ui.components.SegmentedTabs
import com.barathiraja.jk.ui.components.StatusChip
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.Tone
import com.barathiraja.jk.ui.theme.plex
import androidx.compose.ui.res.pluralStringResource

private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
fun monthLabel(key: String): String = runCatching { YearMonth.parse(key).format(monthFmt) }.getOrDefault(key)

/** Trainers' and members' Ranks tab: live leaderboards for this month plus the wall of awards. (The owner has People and Awards tabs instead.) */
@Composable
fun RanksScreen(gvm: GymViewModel, nav: NavHostController) {
    val members by gvm.memberRanking.collectAsStateWithLifecycle()
    val trainers by gvm.trainerRanking.collectAsStateWithLifecycle()
    val awards by gvm.awards.collectAsStateWithLifecycle()
    val given by gvm.givenAwards.collectAsStateWithLifecycle()
    val me by gvm.me.collectAsStateWithLifecycle()
    val tab by gvm.ranksTab.collectAsStateWithLifecycle()
    val month = YearMonth.now()
    val canOpen = me?.role != Role.MEMBER

    val people by gvm.people.collectAsStateWithLifecycle()
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    // A trainer's phone only loads their own members' workouts, so "away" is only known (and shown) for those.
    val idle = digest?.idle.orEmpty().filter { it.member.trainerUid == me?.uid }.associateBy { it.member.uid }

    JkPage {
        // Trainers have Ranks as a tab; members open it from Today or Gym, so they get a way back.
        if (!canOpen) item { Box(Modifier.padding(top = 4.dp)) { RoundBack { nav.popBackStack() } } }
        item { PageTitle(stringResource(R.string.ranks), stringResource(R.string.who_s_on_top_in_points, month.format(monthFmt))) }
        item {
            SegmentedTabs(listOf(SegmentTab(stringResource(R.string.members)), SegmentTab(stringResource(R.string.trainers)), SegmentTab(stringResource(R.string.awards))), tab, onSelect = { gvm.showRanksTab(it) })
        }
        when (tab) {
            0 -> {
                item {
                    Text(stringResource(R.string.finish_a_workout_on_the_day, Scoring.COMPLETED, Scoring.ON_TIME, Scoring.SET_POINT) +
                        stringResource(R.string.checked_by_your_coach_full_week, Scoring.VERIFIED, Scoring.PERFECT_WEEK),
                        style = plex(13.sp, line = 18.sp), color = Jk.Muted, modifier = Modifier.padding(horizontal = 4.dp))
                }
                val entries = members.mapIndexedNotNull { i, s ->
                    val p = people.firstOrNull { it.uid == s.uid } ?: return@mapIndexedNotNull null
                    // Members see each other's points and workouts, never the staff's judgement words ("Away", "Falling behind").
                    if (!canOpen) return@mapIndexedNotNull RankEntry(
                        key = "m" + p.uid, person = p, ranked = s.points > 0,
                        status = (if (i == 0 && s.points > 0) Strings.get(R.string.top_member) to Tone.TOP else "" to Tone.NONE),
                        pct = null, detail = Strings.get(R.string.done_this_month, Strings.plural(R.plurals.workouts, s.completed)), onClick = null,
                        value = Strings.get(R.string.pts, s.points), isMe = p.uid == me?.uid,
                    )
                    memberEntry(p, s, top = i == 0 && s.points > 0, idle[p.uid], gvm.trainerOf(p) != null, extra = null,
                        value = Strings.get(R.string.pts, s.points), isMe = p.uid == me?.uid,
                        onClick = { nav.navigate(Routes.gymMember(p.uid)) }.takeIf { canOpen && p.trainerUid == me?.uid })
                }
                if (entries.isEmpty()) item { CardBox { Text(stringResource(R.string.no_members_yet), style = plex(15.sp), color = Jk.Muted) } }
                leaderboard(entries, "rank-members")
            }
            1 -> {
                item {
                    Text(stringResource(R.string.trainers_are_ranked_by_how_many),
                        style = plex(13.sp, line = 18.sp), color = Jk.Muted, modifier = Modifier.padding(horizontal = 4.dp))
                }
                val entries = trainers.mapIndexedNotNull { i, t ->
                    val p = people.firstOrNull { it.uid == t.uid } ?: return@mapIndexedNotNull null
                    RankEntry(
                        key = "t" + t.uid, person = p, ranked = t.score > 0,
                        status = (if (i == 0 && t.score > 0) Strings.get(R.string.top_trainer) to Tone.TOP else "${Math.round(t.rate * 100)}% done" to Tone.NONE),
                        pct = Math.round(t.rate * 100), detail = Strings.plural(R.plurals.members, t.members),
                        onClick = { nav.navigate(Routes.gymTrainer(t.uid)) }.takeIf { canOpen && t.uid == me?.uid },
                        isMe = t.uid == me?.uid,
                    )
                }
                if (entries.isEmpty()) item { CardBox { Text(stringResource(R.string.no_trainers_yet), style = plex(15.sp), color = Jk.Muted) } }
                leaderboard(entries, "rank-trainers")
            }
            else -> {
                if (given.isNotEmpty()) {
                    item { Heading(stringResource(R.string.from_the_owner)) }
                    items(given, key = { "g" + it.id }) { a -> GivenAwardRow(a, gvm.person(a.uid), share = gvm.takeIf { a.uid == me?.uid }) }
                    if (awards.isNotEmpty()) item { Heading(stringResource(R.string.monthly_awards)) }
                }
                if (awards.isEmpty() && given.isEmpty()) item {
                    CardBox {
                        Column {
                            Text(stringResource(R.string.the_first_awards_are_announced_on), style = plex(16.sp, FontWeight.SemiBold, line = 22.sp), color = Jk.Ink)
                            Text(stringResource(R.string.best_member_best_trainer_most_consistent), Modifier.padding(top = 4.dp),
                                style = plex(15.sp, line = 21.sp), color = Jk.Muted)
                        }
                    }
                }
                awards.sortedByDescending { it.month }.forEach { m -> item(key = m.month) { AwardsCard(m, gvm, me?.uid) } }
            }
        }
    }
}

/**
 * One month's automatic awards: a black header with the month, then each winner with their medal. An award won by
 * [myUid] (the viewer) gets "Share to Instagram story".
 */
@Composable
fun AwardsCard(m: MonthAwards, gvm: GymViewModel, myUid: String? = null) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Jk.Card)) {
        Row(Modifier.fillMaxWidth().background(Jk.Hero).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(monthLabel(m.month), style = plex(15.sp, FontWeight.SemiBold), color = Color.White)
            }
            StatusChip(pluralStringResource(R.plurals.winners, m.winners.size, m.winners.size), Tone.TOP)
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Award.entries.forEach { a ->
                val p = gvm.person(m.winners[a]) ?: return@forEach
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AwardBadge(a.look(), 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.label, style = plex(13.sp), color = Jk.Muted)
                        Text(p.name, style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1)
                    }
                    PersonAvatar(p.photoUrl, p.name, 38.dp)
                }
                if (p.uid == myUid) ShareStoryButton(gvm, Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    gvm.awardStory(a.label, a.emoji, p.uid, "", m.month)
                }
            }
        }
    }
}
