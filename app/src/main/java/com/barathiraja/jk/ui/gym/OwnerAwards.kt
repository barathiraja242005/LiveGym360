package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.gym.GivenAward
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.PersonAvatar
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.RedButton
import com.barathiraja.jk.ui.components.StatusChip
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.Tone
import com.barathiraja.jk.ui.theme.plex

/**
 * The owner's Awards tab: everything about awards in one place. Give one (the page's red button), see who is
 * leading this month (good picks), change or take back the awards already given, and the app's monthly awards.
 */
@Composable
fun OwnerAwardsScreen(gvm: GymViewModel, nav: NavHostController) {
    val given by gvm.givenAwards.collectAsStateWithLifecycle()
    val awards by gvm.awards.collectAsStateWithLifecycle()
    val digest by gvm.ownerDigest.collectAsStateWithLifecycle()
    val ranking by gvm.memberRanking.collectAsStateWithLifecycle()
    // Kept by id so the open editor survives rotation and follows live edits.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    val topMember = ranking.firstOrNull { it.points > 0 }?.let { s -> gvm.person(s.uid)?.let { it to s } }
    val topTrainer = digest?.trainers?.filter { it.due > 0 }?.maxByOrNull { it.rate }

    JkPage {
        item { PageTitle(stringResource(R.string.awards), stringResource(R.string.reward_your_best_members_and_trainers)) }
        item { RedButton(stringResource(R.string.give_an_award), { nav.navigate(Routes.GIVE_AWARD) }, Modifier.fillMaxWidth().padding(top = 4.dp), Icons.Outlined.EmojiEvents) }

        if (topMember != null || topTrainer != null) {
            item { Heading(stringResource(R.string.leading_this_month), stringResource(R.string.who_is_ahead_right_now_good)) }
            topMember?.let { (p, s) ->
                item {
                    LeaderRow(p, stringResource(R.string.top_member), stringResource(R.string.finished_of, s.completed, Strings.plural(R.plurals.workouts, s.due))) { nav.navigate(Routes.gymMember(p.uid)) }
                }
            }
            topTrainer?.let { t ->
                item {
                    LeaderRow(t.trainer, stringResource(R.string.top_trainer), stringResource(R.string.members_finished_of, t.done, Strings.plural(R.plurals.workouts, t.due))) { nav.navigate(Routes.gymTrainer(t.trainer.uid)) }
                }
            }
        }

        item { Heading(stringResource(R.string.awards_you_gave), if (given.isEmpty()) stringResource(R.string.none_yet_tap_give_an_award) else stringResource(R.string.tap_one_to_change_it_or)) }
        items(given, key = { "g" + it.id }) { a -> GivenAwardRow(a, gvm.person(a.uid), onClick = { editingId = a.id }) }

        item { Heading(stringResource(R.string.monthly_awards), stringResource(R.string.the_app_picks_these_on_the)) }
        if (awards.isEmpty()) item {
            CardBox {
                Text(stringResource(R.string.the_first_ones_come_on_the),
                    style = plex(14.sp, line = 19.sp), color = Jk.Muted)
            }
        }
        awards.sortedByDescending { it.month }.forEach { m -> item(key = m.month) { AwardsCard(m, gvm) } }
    }
    GivenAwardEditor(given.firstOrNull { it.id == editingId }, gvm) { editingId = null }
}

/** This month's leader: face, a yellow "Top …" chip and their numbers. Opens their page. */
@Composable
private fun LeaderRow(p: Person, chip: String, line: String, onClick: () -> Unit) {
    CardBox(onClick = onClick, onClickLabel = stringResource(R.string.open, p.firstName), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(p.photoUrl, p.name, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusChip(chip, Tone.TOP)
                Text(p.name, style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(line, style = plex(13.sp), color = Jk.Muted)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(22.dp), tint = Jk.Muted)
        }
    }
}

/**
 * One hand-given award: medal, award, who and when, and the gift. [onClick] (owner only) opens the edit sheet;
 * [share] (the winner only) adds "Share to Instagram story".
 */
@Composable
fun GivenAwardRow(a: GivenAward, person: Person?, onClick: (() -> Unit)? = null, share: GymViewModel? = null) {
    CardBox(onClick = onClick, onClickLabel = stringResource(R.string.change_or_take_back), padding = 14.dp) {
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AwardBadge(awardLook(a.emoji, a.title), 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${a.title} · ${monthLabel(a.month)}", style = plex(13.sp), color = Jk.Muted)
                Text(person?.name ?: stringResource(R.string.former_member), style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                if (a.note.isNotBlank()) StatusChip(stringResource(R.string.gift_2, a.note), Tone.WARN, Modifier.padding(top = 3.dp), lines = 3)
            }
            if (onClick != null) Icon(Icons.Outlined.Edit, null, Modifier.padding(start = 8.dp).size(20.dp), tint = Jk.Muted)
        }
        if (share != null) ShareStoryButton(share, Modifier.fillMaxWidth().padding(top = 12.dp)) {
            share.awardStory(a.title, a.emoji, a.uid, a.note, a.month)
        }
      }
    }
}

/** Edit sheet for a given award, then a confirm step before taking it back. Shown while [editing] is set. */
@Composable
internal fun GivenAwardEditor(editing: GivenAward?, gvm: GymViewModel, onClose: () -> Unit) {
    var removing by remember { mutableStateOf<GivenAward?>(null) }
    editing?.let { a ->
        AwardSheet(a, gvm.person(a.uid), onDismiss = onClose,
            onSave = { title, note -> onClose(); gvm.editGivenAward(a, title, note) },
            onRemove = { onClose(); removing = a })
    }
    removing?.let { a ->
        AlertDialog(onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.take_back_this_award)) },
            text = { Text(stringResource(R.string.for_will_disappear_for_everyone, a.title, gvm.person(a.uid)?.name ?: Strings.get(R.string.this_person)), style = plex(15.sp, line = 21.sp)) },
            confirmButton = { TextButton(onClick = { removing = null; gvm.removeGivenAward(a) }) {
                Text(stringResource(R.string.take_it_back), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.keep_it), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
    }
}

/** Bottom sheet for one given award: rename it, change the gift, or take it back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AwardSheet(a: GivenAward, person: Person?, onDismiss: () -> Unit, onSave: (String, String) -> Unit, onRemove: () -> Unit) {
    var title by rememberSaveable(a.id) { mutableStateOf(a.title) }
    var note by rememberSaveable(a.id) { mutableStateOf(a.note) }
    val changed = title.trim() != a.title || note.trim() != a.note
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Jk.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AwardBadge(awardLook(a.emoji, title), 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.change_award), style = plex(17.sp, FontWeight.Bold), color = Jk.Ink)
                    Text(stringResource(R.string.for_label, person?.name ?: Strings.get(R.string.a_former_member), monthLabel(a.month)), style = plex(13.sp), maxLines = 2, color = Jk.Muted)
                }
            }
            OutlinedTextField(title, { title = it.take(32) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.award_name)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            OutlinedTextField(note, { note = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.gift_optional)) },
                placeholder = { Text(stringResource(R.string.e_g_free_pt_session)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            RedButton(stringResource(R.string.save_changes), { onSave(title, note) }, Modifier.fillMaxWidth(), enabled = title.isNotBlank() && changed)
            PlainButton(stringResource(R.string.take_back_award), onRemove, Modifier.fillMaxWidth(), Icons.Outlined.Close, ink = Jk.RedText)
            Spacer(Modifier.height(4.dp))
        }
    }
}
