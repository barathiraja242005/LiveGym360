package com.barathiraja.jk.ui.screens

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.ui.components.BackScreen
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.barathiraja.jk.ui.components.JkCard
import com.barathiraja.jk.ui.components.SectionTitle
import com.barathiraja.jk.ui.components.openUrl

private val faq = listOf(
    Strings.get(R.string.how_does_jk_pick_today_s) to Strings.get(R.string.it_rotates_through_programs_that_match),
    Strings.get(R.string.why_aren_t_my_steps_counting) to Strings.get(R.string.tap_enable_on_the_health_tab),
    Strings.get(R.string.do_i_need_internet) to Strings.get(R.string.no_for_the_main_features_built),
    Strings.get(R.string.where_is_my_data_stored) to Strings.get(R.string.only_on_this_phone_jk_has),
    Strings.get(R.string.how_are_calories_calculated) to Strings.get(R.string.workout_calories_use_met_values_your),
    Strings.get(R.string.how_do_challenges_work) to Strings.get(R.string.each_day_unlocks_a_workout_that),
    Strings.get(R.string.can_i_make_my_own_workouts) to Strings.get(R.string.yes_train_my_workouts_new_workout),
)

private val guide = listOf(
    Strings.get(R.string.home_tab) to Strings.get(R.string.guide_home),
    Strings.get(R.string.workouts_title) to Strings.get(R.string.guide_workouts),
    Strings.get(R.string.food) to Strings.get(R.string.guide_food),
    Strings.get(R.string.me) to Strings.get(R.string.guide_me),
)

@Composable
fun HelpScreen(nav: NavHostController) {
    val context = LocalContext.current
    BackScreen(stringResource(R.string.help_about), onBack = { nav.popBackStack() }) {
        item { SectionTitle(stringResource(R.string.user_guide_2)) }
        items(guide) { (t, d) ->
            JkCard(Modifier.fillMaxWidth()) {
                Text(t, style = MaterialTheme.typography.titleMedium)
                Text(d, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { SectionTitle(stringResource(R.string.faq)) }
        items(faq) { (q, a) ->
            var open by remember { mutableStateOf(false) }
            JkCard(Modifier.fillMaxWidth().clickable { open = !open }) {
                Text(q, style = MaterialTheme.typography.titleSmall)
                AnimatedVisibility(open) { Text(a, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        item {
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_SUBJECT, Strings.get(R.string.jk_app_feedback)))
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.send_feedback_by_email)) }
        }
        item { SectionTitle(stringResource(R.string.credits_licences)) }
        item {
            JkCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.exercise_data_photos), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.free_exercise_db_by_yuhonas_released),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("github.com/yuhonas/free-exercise-db", color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { context.openUrl("https://github.com/yuhonas/free-exercise-db") })
                Text(stringResource(R.string.typeface), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.ibm_plex_sans_mono_by_ibm), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.icons), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.material_symbols_by_google_apache_license), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.sounds_animations), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.generated_in_app_by_jk), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Text(stringResource(R.string.jk_is_for_general_fitness_and),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp))
        }
    }
}
