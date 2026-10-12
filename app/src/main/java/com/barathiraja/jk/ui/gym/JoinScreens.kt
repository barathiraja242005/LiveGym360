package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barathiraja.jk.gym.Gym
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.theme.CodeFont
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.RedButton
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.Tone
import com.barathiraja.jk.ui.theme.plex
import com.barathiraja.jk.gym.tidyName

/*
 * Getting in: sign in with Google, say who you are at the gym, then create the gym (owner) or enter a code.
 * One question per screen, one red button per screen, big type. The black card at the top is the brand moment.
 */

@Composable
fun GymLoading() {
    Box(Modifier.fillMaxSize().background(Jk.Paper), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Jk.Red) }
}

@Composable
private fun JoinColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Jk.Paper).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { content() }
}

/** The JK mark: a red K after the J, on a black tile ([onDark]: a white tile, for black cards). */
@Composable
private fun Logo(size: Int = 56, onDark: Boolean = false) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.28f).dp)).background(if (onDark) Color.White else Jk.Black),
        contentAlignment = Alignment.Center) {
        Row {
            Text("J", style = plex((size * 0.42f).sp, FontWeight.Bold), color = if (onDark) Jk.Black else Color.White)
            Text("K", style = plex((size * 0.42f).sp, FontWeight.Bold), color = Jk.Red)
        }
    }
}

/** First screen: what JK does in three lines, then sign in with the Google account on the phone. */
@Composable
fun SignInScreen(gvm: GymViewModel) {
    val busy by gvm.busy.collectAsStateWithLifecycle()
    val message by gvm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    JoinColumn {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Jk.Hero).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(44, onDark = true)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.jk_gym), style = plex(16.sp, FontWeight.Bold), color = Color.White)
            }
            Spacer(Modifier.height(32.dp))
            Text(stringResource(R.string.your_whole_gym_nin_one_place), style = plex(28.sp, FontWeight.Bold, line = 35.sp, tracking = (-1).sp), color = Color.White)
            Box(Modifier.padding(top = 14.dp).width(56.dp).height(6.dp).clip(RoundedCornerShape(50)).background(Jk.Red))
            Spacer(Modifier.height(24.dp))
            listOf(
                stringResource(R.string.owners_see_who_trained_today),
                stringResource(R.string.trainers_send_workouts_to_members),
                stringResource(R.string.members_log_every_set_and_earn),
            ).forEach { Point(it) }
        }
        Spacer(Modifier.height(4.dp))
        RedButton(
            if (busy) stringResource(R.string.signing_in) else stringResource(R.string.continue_with_google), { gvm.clearMessage(); gvm.signIn(context) },
            Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy,
            leading = {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Jk.Muted, strokeWidth = 2.dp)
                else Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Text("G", style = plex(15.sp, FontWeight.Bold), color = Jk.Black)
                }
            },
        )
        Text(stringResource(R.string.we_use_your_google_name_and), Modifier.fillMaxWidth(),
            style = plex(13.sp, line = 18.sp), color = Jk.Muted, textAlign = TextAlign.Center)
        message?.let { ErrorText(it) }
        Text(stringResource(R.string.try_it_with_test_data), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(50)).clickable(role = Role.Button) { gvm.setTestMode(true) }
                .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 14.dp))
    }
}

/** A yellow tick and a short line, on the black card. */
@Composable
private fun Point(text: String) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(Jk.Yellow), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = Jk.Black)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = plex(15.sp, line = 19.sp), color = Jk.OnDarkSoft)
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tone.BAD.fill).padding(14.dp),
        style = plex(14.sp, line = 18.sp), color = Tone.BAD.ink)
}

private enum class JoinMode { CHOOSE, OWNER, TRAINER, MEMBER }

/** Signed in but not in a gym yet: owner creates one, trainers and members join with a code. */
@Composable
fun ChooseRoleScreen(gvm: GymViewModel, userName: String) {
    var mode by rememberSaveable { mutableStateOf(JoinMode.CHOOSE) }
    var text by rememberSaveable { mutableStateOf("") }
    // Back on a code step returns to the role choice instead of leaving the app.
    BackHandler(enabled = mode != JoinMode.CHOOSE) { mode = JoinMode.CHOOSE; gvm.clearMessage() }
    val busy by gvm.busy.collectAsStateWithLifecycle()
    val message by gvm.message.collectAsStateWithLifecycle()

    JoinColumn {
        if (mode == JoinMode.CHOOSE) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Logo(36)
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.use_another_account), style = plex(13.sp, FontWeight.SemiBold), color = Jk.Ink,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button) { gvm.signOut() }
                        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 14.dp))
            }
            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.hi, tidyName(userName).substringBefore(' ').ifBlank { "there" }), style = plex(25.sp, FontWeight.Bold, tracking = (-0.6).sp),
                    color = Jk.Ink)
                Text(stringResource(R.string.who_are_you_at_the_gym), style = plex(15.sp, line = 21.sp), color = Jk.Muted)
            }
            RoleCard(Icons.Outlined.Storefront, stringResource(R.string.i_own_the_gym), stringResource(R.string.set_up_your_gym_and_see)) { mode = JoinMode.OWNER; text = "" }
            RoleCard(Icons.Outlined.Badge, stringResource(R.string.i_m_a_trainer), stringResource(R.string.i_coach_members_the_owner_gave)) { mode = JoinMode.TRAINER; text = "" }
            RoleCard(Icons.Outlined.FitnessCenter, stringResource(R.string.i_m_a_member), stringResource(R.string.i_train_here_my_trainer_gave)) { mode = JoinMode.MEMBER; text = "" }
        } else {
            Surface(onClick = { mode = JoinMode.CHOOSE; gvm.clearMessage() }, shape = CircleShape, color = Jk.Card,
                contentColor = Jk.Ink, modifier = Modifier.padding(top = 8.dp).size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), Modifier.size(24.dp)) }
            }
            val isCode = mode != JoinMode.OWNER
            PageTitle(
                when (mode) { JoinMode.OWNER -> stringResource(R.string.name_your_gym); JoinMode.TRAINER -> stringResource(R.string.join_as_a_trainer); else -> stringResource(R.string.join_your_trainer) },
                when (mode) {
                    JoinMode.OWNER -> stringResource(R.string.members_and_trainers_will_see_this)
                    JoinMode.TRAINER -> stringResource(R.string.type_the_6_letter_gym_code)
                    else -> stringResource(R.string.type_the_6_letter_code_your)
                },
            )
            OutlinedTextField(
                text, { text = if (isCode) codeFrom(it) else it.take(40) },
                Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp),
                label = { Text(if (isCode) stringResource(R.string.code) else stringResource(R.string.gym_name), style = plex(14.sp)) },
                placeholder = { Text(if (isCode) stringResource(R.string.abc123) else stringResource(R.string.e_g_iron_temple_fitness), style = plex(if (isCode) 21.sp else 16.sp)) },
                textStyle = if (isCode) plex(22.sp, FontWeight.SemiBold, tracking = 6.sp).copy(fontFamily = CodeFont, color = Jk.Ink)
                    else plex(16.sp, FontWeight.SemiBold).copy(color = Jk.Ink),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jk.Ink, focusedLabelColor = Jk.Ink, cursorColor = Jk.Red,
                    focusedContainerColor = Jk.Card, unfocusedContainerColor = Jk.Card),
                keyboardOptions = KeyboardOptions(capitalization = if (isCode) KeyboardCapitalization.Characters else KeyboardCapitalization.Words),
            )
            message?.let { ErrorText(it) }
            val ready = !busy && (if (isCode) text.length == 6 else text.isNotBlank())
            RedButton(
                if (busy) stringResource(R.string.please_wait) else if (mode == JoinMode.OWNER) stringResource(R.string.create_my_gym) else stringResource(R.string.join),
                {
                    gvm.clearMessage()
                    when (mode) {
                        JoinMode.OWNER -> gvm.createGym(text)
                        JoinMode.TRAINER -> gvm.joinAsTrainer(text)
                        else -> gvm.joinAsMember(text)
                    }
                },
                Modifier.fillMaxWidth().padding(top = 4.dp), Icons.AutoMirrored.Outlined.ArrowForward, enabled = ready,
            )
        }
    }
}

/** A typed code, or the code inside a pasted share message ("… enter code ABC123"). */
private fun codeFrom(input: String): String {
    val up = input.uppercase()
    if (up.any(Char::isWhitespace)) Regex("\\b[A-Z0-9]{6}\\b").findAll(up).lastOrNull()?.let { return it.value }
    return up.filter(Char::isLetterOrDigit).take(6)
}

@Composable
private fun RoleCard(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    CardBox(onClick = onClick, onClickLabel = title, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(Jk.Ink), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(22.dp), tint = Jk.OnInk)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = plex(16.sp, FontWeight.Bold), color = Jk.Ink)
                Text(sub, style = plex(14.sp, line = 18.sp), color = Jk.Muted)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(24.dp), tint = Jk.Muted)
        }
    }
}

/** Trainer waiting for the owner, or someone removed from the gym. */
@Composable
fun WaitingScreen(gvm: GymViewModel, gym: Gym?, removed: Boolean) {
    JoinColumn {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(if (removed) Tone.BAD.fill else Jk.Yellow).align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.HourglassTop, null, Modifier.size(40.dp), tint = if (removed) Tone.BAD.ink else Jk.Black)
        }
        Text(if (removed) stringResource(R.string.you_re_no_longer_part_of, gym?.name ?: Strings.get(R.string.this_gym)) else stringResource(R.string.waiting_for_the_owner),
            Modifier.fillMaxWidth(), style = plex(21.sp, FontWeight.Bold, line = 27.sp), color = Jk.Ink, textAlign = TextAlign.Center)
        Text(
            if (removed) stringResource(R.string.ask_the_gym_owner_if_this)
            else stringResource(R.string.we_ve_asked_the_owner_of, gym?.name ?: Strings.get(R.string.the_gym)),
            Modifier.fillMaxWidth(), style = plex(15.sp, line = 21.sp), textAlign = TextAlign.Center, color = Jk.Muted,
        )
        Spacer(Modifier.height(8.dp))
        PlainButton(if (removed) stringResource(R.string.join_another_gym) else stringResource(R.string.use_a_different_code), { gvm.leaveGym() }, Modifier.fillMaxWidth())
        PlainButton(stringResource(R.string.sign_out), { gvm.signOut() }, Modifier.fillMaxWidth(), ink = Jk.RedText)
    }
}
