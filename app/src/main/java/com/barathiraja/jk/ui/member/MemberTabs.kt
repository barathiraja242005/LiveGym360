package com.barathiraja.jk.ui.member

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.R
import com.barathiraja.jk.data.Meal
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.Heading
import com.barathiraja.jk.ui.components.JkPage
import com.barathiraja.jk.ui.components.PageTitle
import com.barathiraja.jk.ui.screens.AddFoodDialog
import com.barathiraja.jk.ui.screens.MacroLine
import com.barathiraja.jk.ui.screens.NavRow
import com.barathiraja.jk.ui.screens.rememberLeftToday
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.plex
import kotlin.math.roundToInt

/** The Workouts tab: only the coach's plan, a week at a time, and past workouts to look back on. */
@Composable
fun MemberWorkoutsScreen(gvm: GymViewModel, nav: NavHostController) {
    Column(Modifier.fillMaxSize().background(Jk.Paper).windowInsetsPadding(WindowInsets.statusBars)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp)) {
            Text(stringResource(R.string.workouts_title), style = plex(24.sp, FontWeight.Bold, line = 30.sp, tracking = (-0.4).sp), color = Jk.Ink)
            Text(stringResource(R.string.workouts_explain), style = plex(15.sp, line = 21.sp), color = Jk.Muted, modifier = Modifier.padding(top = 6.dp))
        }
        MemberPlanTab(gvm, nav)
    }
}

/**
 * The Food tab: what's still to eat today, "What can I cook?", and today's log by meal, each meal with one Add.
 */
@Composable
fun MemberFoodScreen(vm: JkViewModel, nav: NavHostController) {
    val entries by vm.foodToday.collectAsStateWithLifecycle()
    val (target, eaten) = rememberLeftToday(vm)
    val left = (target - eaten).atLeastZero()
    var addTo by remember { mutableStateOf<Meal?>(null) }
    addTo?.let { meal -> AddFoodDialog(vm, meal, onDismiss = { addTo = null }) }

    JkPage {
        item {
            PageTitle(stringResource(R.string.food),
                if (left.protein >= 1f) stringResource(R.string.food_left_line, left.protein.roundToInt(), left.kcal.roundToInt())
                else stringResource(R.string.food_protein_done, left.kcal.roundToInt()))
        }
        item {
            CardBox(padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MacroLine(stringResource(R.string.calories), eaten.kcal, target.kcal, stringResource(R.string.kcal_unit))
                    MacroLine(stringResource(R.string.protein), eaten.protein, target.protein)
                    MacroLine(stringResource(R.string.carbs), eaten.carbs, target.carbs)
                    MacroLine(stringResource(R.string.fat), eaten.fat, target.fat)
                }
            }
        }
        item { NavRow(Icons.Outlined.RestaurantMenu, stringResource(R.string.cook_card_title), stringResource(R.string.cook_card_sub)) { nav.navigate(Routes.COOK) } }

        item { Heading(stringResource(R.string.todays_log), stringResource(R.string.todays_log_explain)) }
        item {
            CardBox(padding = 0.dp) {
                Column {
                    Meal.entries.forEachIndexed { mi, meal ->
                        val list = entries.filter { it.meal == meal }
                        if (mi > 0) HorizontalDivider(color = Jk.Line)
                        Row(Modifier.padding(start = 16.dp, end = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(meal.label, style = plex(16.sp, FontWeight.SemiBold), color = Jk.Ink)
                                Text(if (list.isEmpty()) stringResource(R.string.nothing_yet) else stringResource(R.string.kcal, list.sumOf { it.kcal }),
                                    style = plex(13.sp), color = Jk.Muted)
                            }
                            TextButton(onClick = { addTo = meal }, Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Outlined.Add, null, Modifier.padding(end = 4.dp).size(18.dp), tint = Jk.Ink)
                                Text(stringResource(R.string.add), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink)
                            }
                        }
                        list.forEach { e ->
                            Row(Modifier.padding(start = 28.dp, end = 4.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(e.name, Modifier.weight(1f), style = plex(14.sp), color = Jk.Ink, maxLines = 1)
                                Text(stringResource(R.string.kcal, e.kcal), style = plex(13.sp), color = Jk.Muted)
                                IconButton(onClick = { vm.deleteFood(e.id) }) {
                                    Icon(Icons.Outlined.Close, stringResource(R.string.remove_food, e.name), Modifier.size(18.dp), tint = Jk.Muted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
