package com.barathiraja.jk.ui.gym

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.ThemeMode
import com.barathiraja.jk.gym.Person
import com.barathiraja.jk.gym.Role
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.shareText
import com.barathiraja.jk.ui.theme.CodeFont
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.components.PersonAvatar
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.RedButton
import com.barathiraja.jk.ui.components.SegmentTab
import com.barathiraja.jk.ui.components.SegmentedTabs
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.plex

/**
 * The Me tab for gym staff (owner and trainers): who they are, their gym, how the app looks, and the account.
 * The owner's gym card carries the trainer code (the only place it shows); a trainer's member code lives on their
 * Members tab instead. Nothing about personal training.
 */
@Composable
fun StaffMeScreen(vm: JkViewModel, gvm: GymViewModel, nav: NavHostController) {
    val me by gvm.me.collectAsStateWithLifecycle()
    val gym by gvm.gym.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val owner = me?.role == Role.OWNER
    var renamingGym by remember { mutableStateOf(false) }
    var renamingMe by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    JkPage {
        item { PageTitle(stringResource(R.string.me), if (owner) stringResource(R.string.your_gym_its_code_for_new) else stringResource(R.string.your_name_your_gym_and_the)) }

        item {
            CardBox(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PersonAvatar(me?.photoUrl, me?.name ?: stringResource(R.string.owner), 50.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(me?.name ?: stringResource(R.string.owner), style = plex(16.sp, FontWeight.Bold, line = 20.sp), color = Jk.Ink, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(if (owner) stringResource(R.string.owner) else stringResource(R.string.trainer), style = plex(14.sp), color = Jk.Muted)
                    }
                    EditDisc(stringResource(R.string.change_your_name)) { renamingMe = true }
                }
            }
        }

        gym?.let { g ->
            if (owner) {
                item { Heading(stringResource(R.string.your_gym_2), stringResource(R.string.new_trainers_join_with_this_code)) }
                item {
                    CodeHeroCard(g.name, stringResource(R.string.code_for_new_trainers), g.gymCode, onRename = { renamingGym = true },
                        onShare = { context.shareText(Strings.get(R.string.join_as_a_trainer_on_the, g.name, g.gymCode)) },
                        onCopy = { copyText(context, Strings.get(R.string.gym_code), g.gymCode); gvm.showMessage(Strings.get(R.string.gym_code_copied)) })
                }
                item { GymLogoCard(g.name, g.logo, gvm) }
            } else {
                item { Heading(stringResource(R.string.your_gym_2), stringResource(R.string.your_member_code_is_on_the)) }
                item {
                    CardBox(padding = 16.dp) {
                        Column {
                            Text(g.name, style = plex(17.sp, FontWeight.Bold), color = Jk.Ink)
                            Text(stringResource(R.string.you_train_members_here), style = plex(14.sp), color = Jk.Muted)
                        }
                    }
                }
            }
        }

        item { Heading(stringResource(R.string.settings)) }
        item {
            CardBox(padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.theme), style = plex(15.sp, FontWeight.SemiBold), color = Jk.Ink)
                    SegmentedTabs(ThemeMode.entries.map { SegmentTab(it.name.lowercase().replaceFirstChar(Char::uppercase)) },
                        ThemeMode.entries.indexOf(s.theme), { vm.saveSettings(s.copy(theme = ThemeMode.entries[it])) }, track = Jk.Well)
                }
            }
        }

        item { Heading(stringResource(R.string.account), stringResource(R.string.signed_in_with_google)) }
        item { PlainButton(stringResource(R.string.help_and_questions), { nav.navigate(Routes.HELP) }, Modifier.fillMaxWidth(), Icons.AutoMirrored.Outlined.HelpOutline) }
        if (!gvm.testMode) item {
            PlainButton(stringResource(R.string.test_mode_made_up_gym), { gvm.setTestMode(true) }, Modifier.fillMaxWidth(), Icons.Outlined.Science)
        }
        if (!owner) item {
            PlainButton(stringResource(R.string.leave_this_gym), { leaving = true }, Modifier.fillMaxWidth(), Icons.AutoMirrored.Outlined.ExitToApp, ink = Jk.RedText)
        }
        item { PlainButton(stringResource(R.string.sign_out), { signingOut = true }, Modifier.fillMaxWidth(), Icons.AutoMirrored.Outlined.Logout, ink = Jk.RedText) }
        if (!owner) item { DeleteAccountButton(gvm, Modifier.fillMaxWidth()) }
    }

    if (renamingGym) NameDialog(stringResource(R.string.gym_name), null, gym?.name.orEmpty(), { renamingGym = false }) { gvm.renameGym(it) }
    if (leaving) AlertDialog(onDismissRequest = { leaving = false },
        title = { Text(stringResource(R.string.leave_2, gym?.name ?: Strings.get(R.string.this_gym))) },
        text = { Text(stringResource(R.string.your_members_will_need_a_new),
            style = plex(15.sp, line = 21.sp)) },
        confirmButton = { TextButton(onClick = { leaving = false; gvm.leaveGym() }) {
            Text(stringResource(R.string.leave), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText) } },
        dismissButton = { TextButton(onClick = { leaving = false }) { Text(stringResource(R.string.stay), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
    if (renamingMe) NameDialog(stringResource(R.string.your_name), if (owner) stringResource(R.string.trainers_and_members_see_this_name) else stringResource(R.string.your_members_and_the_owner_see), me?.name.orEmpty(), { renamingMe = false }) { gvm.renameMe(it) }
    if (signingOut) AlertDialog(onDismissRequest = { signingOut = false },
        title = { Text(stringResource(R.string.sign_out_2)) },
        text = { Text(stringResource(R.string.your_gym_stays_safe_sign_in), style = plex(15.sp, line = 21.sp)) },
        confirmButton = { TextButton(onClick = { signingOut = false; gvm.signOut() }) {
            Text(stringResource(R.string.sign_out), style = plex(14.sp, FontWeight.SemiBold), color = Jk.RedText) } },
        dismissButton = { TextButton(onClick = { signingOut = false }) { Text(stringResource(R.string.cancel), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
}

/** The owner's gym logo: a preview (or the gym's initial), and buttons to pick a new one or remove it. */
@Composable
private fun GymLogoCard(gymName: String, logo: String?, gvm: GymViewModel) {
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) gvm.setGymLogo(context, uri)
    }
    val image = remember(logo) { GymLogo.decode(logo)?.asImageBitmap() }
    CardBox(padding = 16.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(if (image != null) Color.White else Jk.Yellow),
                    contentAlignment = Alignment.Center) {
                    if (image != null) Image(image, null, Modifier.size(52.dp))
                    else Text(gymName.trim().take(1).uppercase().ifBlank { "J" }, style = plex(24.sp, FontWeight.Bold), color = Color.Black)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.gym_logo), style = plex(16.sp, FontWeight.Bold), color = Jk.Ink)
                    Text(stringResource(R.string.gym_logo_hint), style = plex(13.sp, line = 18.sp), color = Jk.Muted)
                }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlainButton(stringResource(if (image != null) R.string.change_logo else R.string.add_logo),
                    { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f))
                if (logo != null) PlainButton(stringResource(R.string.remove_logo), { gvm.removeGymLogo() }, Modifier.weight(1f), ink = Jk.RedText)
            }
        }
    }
}

/** Puts [text] on the clipboard under [label]. */
internal fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

/**
 * A charcoal card holding a join code: [title] (with a rename button when [onRename] is set), the code in big
 * yellow letters, and Share (red, the page's main action) with Copy beside it.
 */
@Composable
internal fun CodeHeroCard(title: String, codeLabel: String, code: String, onRename: (() -> Unit)?, onShare: () -> Unit, onCopy: () -> Unit,
                          onNewCode: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Jk.Hero).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = plex(20.sp, FontWeight.Bold, line = 24.sp), color = Color.White, maxLines = 2)
            if (onRename != null) EditDisc(stringResource(R.string.rename), onDark = true, onClick = onRename)
        }
        Text(codeLabel, style = plex(13.sp), color = Jk.OnDarkMuted, modifier = Modifier.padding(top = 18.dp))
        Text(code, style = plex(29.sp, FontWeight.SemiBold, tracking = 6.sp).copy(fontFamily = CodeFont), color = Jk.Yellow)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RedButton(stringResource(R.string.share_code), onShare, Modifier.weight(1.4f), Icons.Outlined.Share)
            Surface(onClick = onCopy, shape = RoundedCornerShape(50), color = Jk.DarkStrip, contentColor = Color.White,
                modifier = Modifier.weight(1f).height(48.dp)) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.copy), style = plex(15.sp, FontWeight.SemiBold))
                }
            }
        }
        if (onNewCode != null) TextButton(onClick = onNewCode, modifier = Modifier.padding(top = 6.dp)) {
            Text(stringResource(R.string.make_a_new_code_the_old), style = plex(14.sp, FontWeight.SemiBold), color = Jk.OnDarkSoft)
        }
    }
}

/** Round pencil button, 48dp. */
@Composable
private fun EditDisc(label: String, onDark: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = if (onDark) Jk.DarkStrip else Jk.Well,
        contentColor = if (onDark) Color.White else Jk.Ink, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Edit, label, Modifier.size(20.dp)) }
    }
}

/** One text box to rename something; Save is off until there is a name. */
@Composable
private fun NameDialog(title: String, explain: String?, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (explain != null) Text(explain, style = plex(14.sp, line = 19.sp), modifier = Modifier.padding(bottom = 12.dp))
                OutlinedTextField(name, { name = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onDismiss(); onSave(name) }) { Text(stringResource(R.string.save), style = plex(14.sp, FontWeight.SemiBold)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink) } })
}

/** One trainer's member code on a home page: whose it is, the code itself, and Share / Copy. */
internal data class MemberCode(val trainer: Person, val code: String)

/**
 * The codes new members join with, right on the home page: the trainer's own (one row), or every trainer's for the
 * owner. Members join a trainer, so the code also decides who coaches them.
 */
@Composable
internal fun MemberCodesCard(codes: List<MemberCode>, gymName: String, gvm: GymViewModel, mine: Boolean) {
    val context = LocalContext.current
    CardBox(padding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            codes.forEachIndexed { i, (t, code) ->
                if (i > 0) HorizontalDivider(color = Jk.Line)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!mine) { PersonAvatar(t.photoUrl, t.name, 36.dp); Spacer(Modifier.width(10.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(if (mine) stringResource(R.string.your_member_code) else t.name, style = plex(13.sp, line = 17.sp), color = Jk.Muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(code.ifBlank { "—" }, style = plex(22.sp, FontWeight.SemiBold, tracking = 4.sp).copy(fontFamily = CodeFont),
                            color = Jk.Ink, maxLines = 1)
                    }
                    if (code.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallAction(Icons.Outlined.ContentCopy, stringResource(R.string.copy_s_member_code, t.firstName), red = false) {
                            copyText(context, Strings.get(R.string.member_code), code); gvm.showMessage(Strings.get(R.string.member_code_copied))
                        }
                        SmallAction(Icons.Outlined.Share, stringResource(R.string.share_s_member_code, t.firstName), red = mine) {
                            context.shareText(
                                if (mine) Strings.get(R.string.join_me_on_the_jk_app, gymName, code)
                                else Strings.get(R.string.join_s_members_at_on_the, t.firstName, gymName, code))
                        }
                    }
                }
            }
        }
    }
}
