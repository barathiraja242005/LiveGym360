package com.barathiraja.jk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.R
import com.barathiraja.jk.data.Aisle
import com.barathiraja.jk.data.Cookbook
import com.barathiraja.jk.data.Meal
import com.barathiraja.jk.domain.Cook
import com.barathiraja.jk.domain.CookGoal
import com.barathiraja.jk.domain.Dish
import com.barathiraja.jk.domain.Health
import com.barathiraja.jk.domain.Nutrition
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Strings
import com.barathiraja.jk.ui.components.CardBox
import com.barathiraja.jk.ui.components.LocalNavBarInset
import com.barathiraja.jk.ui.components.ProgressBar
import com.barathiraja.jk.ui.components.RoundBack
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.theme.plex
import java.time.LocalTime
import kotlin.math.roundToInt

/** What's still to eat today: the member's targets less what they've logged, never below zero. */
@Composable
internal fun rememberLeftToday(vm: JkViewModel): Pair<Nutrition, Nutrition> {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val food by vm.foodToday.collectAsStateWithLifecycle()
    val m = Health.macros(profile)
    val target = Nutrition(Health.targetCalories(profile).toFloat(), m.proteinG.toFloat(), m.carbsG.toFloat(), m.fatG.toFloat())
    val eaten = Nutrition(food.sumOf { it.kcal }.toFloat(), food.sumOf { it.protein.toDouble() }.toFloat(),
        food.sumOf { it.carbs.toDouble() }.toFloat(), food.sumOf { it.fat.toDouble() }.toFloat())
    return target to eaten
}

/**
 * What can I cook: the member ticks what's in their kitchen (the only thing they choose), and JK shows the dish that
 * best fills what they still need today, then the other dishes they can make, then a few that one more buy unlocks.
 * Vegetarians get veg dishes on their own, since they don't tick meat or eggs. A dish opens with its recipe and goes
 * into the food log as one serving, under the meal that fits the time of day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookScreen(vm: JkViewModel, nav: NavHostController, onMessage: (String) -> Unit) {
    val kitchen by vm.kitchen.collectAsStateWithLifecycle()
    // The picker starts open for an empty kitchen; once there's something in it, the dishes come first.
    var picking by rememberSaveable { mutableStateOf(kitchen.isEmpty()) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val (target, eaten) = rememberLeftToday(vm)
    val left = (target - eaten).atLeastZero()

    val ranked = remember(kitchen, left) { Cook.rank(Cook.dishes(kitchen, vegOnly = false), CookGoal.FIT, left) }
    val ready = ranked.filter { it.canMake }
    val oneShort = ranked.filterNot { it.canMake }.take(ONE_SHORT_SHOWN)
    fun toggle(id: String) = vm.setKitchen(if (id in kitchen) kitchen - id else kitchen + id)
    // Switching between the picker and the dishes starts the page from the top.
    val list = rememberLazyListState()
    LaunchedEffect(picking) { list.scrollToItem(0) }

    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().background(Jk.Paper).windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp + LocalNavBarInset.current),
    ) {
        item {
            Column(Modifier.padding(bottom = 20.dp)) {
                // RoundBack carries its own 8dp start gap; pull it back so it lines up with the text.
                Box(Modifier.offset(x = (-8).dp)) { RoundBack { nav.popBackStack() } }
                Text(stringResource(R.string.cook_card_title), style = plex(28.sp, FontWeight.Bold, line = 34.sp, tracking = (-0.4).sp), color = Jk.Ink,
                    modifier = Modifier.padding(top = 16.dp))
                Text(when {
                    left.protein >= 1f -> stringResource(R.string.still_need, left.protein.roundToInt(), left.kcal.roundToInt())
                    else -> stringResource(R.string.protein_done, left.kcal.roundToInt())
                }, style = plex(16.sp, line = 23.sp), color = Jk.Muted, modifier = Modifier.padding(top = 8.dp))
            }
        }

        if (picking) {
            item { Label(stringResource(R.string.what_do_you_have)) }
            Aisle.entries.forEach { aisle ->
                val list = Cookbook.ingredients.filter { it.aisle == aisle && !it.basic }
                item(key = "aisle-" + aisle.name) {
                    Column(Modifier.padding(top = 6.dp, bottom = 14.dp)) {
                        Text(aisle.label, style = plex(13.sp), color = Jk.Muted, modifier = Modifier.padding(bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            list.forEach { ing -> Pill(ing.name, ing.id in kitchen, Role.Checkbox) { toggle(ing.id) } }
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.oil_and_spices_assumed), style = plex(13.sp, line = 18.sp), color = Jk.Muted) }
            item {
                InkButton(if (kitchen.isEmpty()) stringResource(R.string.tick_to_start) else stringResource(R.string.show_dishes, ready.size),
                    Modifier.fillMaxWidth().padding(top = 20.dp), enabled = kitchen.isNotEmpty()) { picking = false }
            }
        } else {
            val best = ready.firstOrNull()
            if (best == null) item {
                Text(stringResource(R.string.nothing_yet_add_more), style = plex(15.sp, line = 22.sp), color = Jk.Ink, modifier = Modifier.padding(vertical = 8.dp))
            } else item { BestMatch(best, left) { openId = best.recipe.id } }

            if (ready.size > 1) {
                item { Label(stringResource(R.string.also_ready, ready.size - 1), Modifier.padding(top = 28.dp)) }
                itemsIndexed(ready.drop(1), key = { _, d -> d.recipe.id }) { i, d -> DishRow(d, divider = i > 0) { openId = d.recipe.id } }
            }
            if (oneShort.isNotEmpty()) {
                item { Label(stringResource(R.string.buy_one_thing), Modifier.padding(top = 28.dp)) }
                itemsIndexed(oneShort, key = { _, d -> "short-" + d.recipe.id }) { i, d -> DishRow(d, divider = i > 0) { openId = d.recipe.id } }
            }

            // What's in the kitchen, at the foot: one line, and Edit.
            item {
                val names = Cookbook.ingredients.filter { it.id in kitchen }.map { it.name }
                Column(Modifier.padding(top = 32.dp)) {
                    HorizontalDivider(color = Jk.Line)
                    Label(stringResource(R.string.your_kitchen), Modifier.padding(top = 8.dp), action = stringResource(R.string.edit) to { picking = true })
                    Text(names.take(KITCHEN_PREVIEW).joinToString(", ") +
                        if (names.size > KITCHEN_PREVIEW) "  " + stringResource(R.string.and_more, names.size - KITCHEN_PREVIEW) else "",
                        style = plex(14.sp, line = 20.sp), color = Jk.Muted)
                    Text(stringResource(R.string.cook_estimates), style = plex(12.sp, line = 17.sp), color = Jk.Muted, modifier = Modifier.padding(top = 20.dp))
                }
            }
        }
    }

    ranked.firstOrNull { it.recipe.id == openId }?.let { d ->
        DishSheet(d, kitchen, left, onDismiss = { openId = null }) {
            vm.logDish(d.recipe.name, d.nutrition, mealNow(), 1f)
            onMessage(Strings.get(R.string.added_to_meal, d.recipe.name, mealNow().label))
            openId = null
        }
    }
}

/** How many "buy one thing" dishes show: enough to give ideas, few enough to stay a short page. */
private const val ONE_SHORT_SHOWN = 3

/** How many kitchen items the folded kitchen names before "+N more". */
private const val KITCHEN_PREVIEW = 5

/** Indian food mark: green for veg, red for the rest. */
private val VegGreen = Color(0xFF2E8B3E)

/** Four numbers side by side between two hairlines: calories, then protein, carbs and fat. */
@Composable
private fun StatRow(n: Nutrition, modifier: Modifier = Modifier, first: String) {
    Column(modifier) {
        HorizontalDivider(color = Jk.Line)
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            listOf(
                "${n.kcal.roundToInt()}" to first,
                "${n.protein.roundToInt()} g" to stringResource(R.string.protein),
                "${n.carbs.roundToInt()} g" to stringResource(R.string.carbs),
                "${n.fat.roundToInt()} g" to stringResource(R.string.fat),
            ).forEach { (value, label) ->
                Column(Modifier.weight(1f)) {
                    Text(value, style = plex(19.sp, FontWeight.SemiBold), color = Jk.Ink, maxLines = 1)
                    Text(label, style = plex(12.sp), color = Jk.Muted, maxLines = 1)
                }
            }
        }
        HorizontalDivider(color = Jk.Line)
    }
}

/** A small section label in capitals, with an optional text action on the right. */
@Composable
private fun Label(text: String, modifier: Modifier = Modifier, action: Pair<String, () -> Unit>? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), Modifier.weight(1f), style = plex(12.sp, FontWeight.SemiBold, tracking = 1.sp), color = Jk.Muted)
        action?.let { (label, onClick) ->
            TextButton(onClick = onClick, Modifier.heightIn(min = 48.dp)) {
                Text(label, style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink)
            }
        }
    }
}

/** An outlined pill; a chosen one fills with ink. */
@Composable
private fun Pill(label: String, on: Boolean, role: Role, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = if (on) Jk.Ink else Color.Transparent,
        contentColor = if (on) Jk.Paper else Jk.Ink, border = if (on) null else BorderStroke(1.dp, Jk.Line),
        modifier = Modifier.heightIn(min = 40.dp).semantics { selected = on; this.role = role }) {
        Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, style = plex(14.sp), modifier = Modifier.padding(vertical = 9.dp))
        }
    }
}

/** The dish that best fills today's gaps, large: its protein, calories and time, and what share of today it covers. */
@Composable
private fun BestMatch(d: Dish, left: Nutrition, onOpen: () -> Unit) {
    val n = d.nutrition
    CardBox(onClick = onOpen, onClickLabel = stringResource(R.string.open_recipe), padding = 20.dp) {
        Column {
            Text(stringResource(R.string.best_match).uppercase(), style = plex(12.sp, FontWeight.SemiBold, tracking = 1.sp), color = Jk.Muted)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                VegDot(d.veg)
                Text(d.recipe.name, style = plex(22.sp, FontWeight.Bold, line = 28.sp), color = Jk.Ink)
            }
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.grams, n.protein.roundToInt()), style = plex(34.sp, FontWeight.Bold), color = Jk.Ink)
                Text(stringResource(R.string.protein_word), style = plex(15.sp), color = Jk.Muted, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
            }
            Text(stringResource(R.string.kcal_and_time, n.kcal.roundToInt(), d.recipe.minutes), style = plex(15.sp), color = Jk.Muted)
            if (left.protein >= 1f) {
                val share = (n.protein / left.protein).coerceIn(0f, 1f)
                Column(Modifier.padding(top = 14.dp)) {
                    ProgressBar(share, Jk.Well, Jk.Ink, key = "best", height = 6.dp)
                    Text(stringResource(R.string.covers_protein, (share * 100).roundToInt()), style = plex(13.sp), color = Jk.Muted, modifier = Modifier.padding(top = 6.dp))
                }
            }
            InkButton(stringResource(R.string.see_recipe), Modifier.fillMaxWidth().padding(top = 18.dp), onClick = onOpen)
        }
    }
}

/** Veg or not, as the small Indian food mark: a green or red dot. */
@Composable
private fun VegDot(veg: Boolean) {
    val label = stringResource(if (veg) R.string.veg_mark else R.string.non_veg_mark)
    Box(Modifier.padding(end = 10.dp).size(8.dp).clip(CircleShape).background(if (veg) VegGreen else Jk.Red)
        .semantics { contentDescription = label })
}

/** A dish as one row: veg dot, name and time, calories; protein on the right. A dish one short says what it needs. */
@Composable
private fun DishRow(d: Dish, divider: Boolean, onOpen: () -> Unit) {
    val n = d.nutrition
    Column {
        if (divider) HorizontalDivider(color = Jk.Line)
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.open_recipe), onClick = onOpen).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            VegDot(d.veg)
            Column(Modifier.weight(1f)) {
                Text(d.recipe.name, style = plex(16.sp, FontWeight.SemiBold), color = Jk.Ink)
                Text(if (d.missing.isEmpty()) stringResource(R.string.kcal_and_time, n.kcal.roundToInt(), d.recipe.minutes)
                    else stringResource(R.string.needs, d.missing.joinToString { it.name }),
                    style = plex(13.sp), color = if (d.missing.isEmpty()) Jk.Muted else Jk.RedText, modifier = Modifier.padding(top = 2.dp))
            }
            Text(stringResource(R.string.grams_protein, n.protein.roundToInt()), style = plex(14.sp, FontWeight.SemiBold), color = Jk.Ink,
                modifier = Modifier.padding(start = 12.dp))
        }
    }
}

/** A dish's recipe: its numbers, what goes in (grams for one serving), the steps, and one button to log it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DishSheet(d: Dish, kitchen: Set<String>, left: Nutrition, onDismiss: () -> Unit, onLog: () -> Unit) {
    val n = d.nutrition
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Jk.Paper) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 28.dp)) {
            Text(d.recipe.name, style = plex(24.sp, FontWeight.Bold, line = 30.sp), color = Jk.Ink)
            Text(stringResource(R.string.minutes_short, d.recipe.minutes), style = plex(14.sp), color = Jk.Muted, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
            StatRow(n, first = stringResource(R.string.kcal_unit))
            if (left.protein >= 1f) Text(stringResource(R.string.dish_covers, (n.protein / left.protein * 100).roundToInt().coerceAtMost(100),
                (n.kcal / left.kcal.coerceAtLeast(1f) * 100).roundToInt()), style = plex(14.sp, line = 20.sp), color = Jk.Muted,
                modifier = Modifier.padding(top = 12.dp))

            Label(stringResource(R.string.ingredients_for_one), Modifier.padding(top = 24.dp))
            d.recipe.parts.forEachIndexed { i, part ->
                val ing = Cookbook.ingredient(part.id)
                val have = ing.basic || part.id in kitchen
                if (i > 0) HorizontalDivider(color = Jk.Line)
                Row(Modifier.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ing.name, Modifier.weight(1f), style = plex(15.sp), color = Jk.Ink)
                    Text(when {
                        part.optional && !have -> stringResource(R.string.optional_g, part.grams)
                        !have -> stringResource(R.string.missing_g, part.grams)
                        else -> stringResource(R.string.grams, part.grams)
                    }, style = plex(14.sp), color = if (!have && !part.optional) Jk.RedText else Jk.Muted)
                }
            }

            Label(stringResource(R.string.how_to_make), Modifier.padding(top = 24.dp))
            d.recipe.steps.forEachIndexed { i, step ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Text("${i + 1}", Modifier.width(24.dp), style = plex(15.sp, FontWeight.SemiBold), color = Jk.Muted)
                    Text(step, style = plex(15.sp, line = 22.sp), color = Jk.Ink)
                }
            }

            if (d.canMake) InkButton(stringResource(R.string.i_ate_this), Modifier.fillMaxWidth().padding(top = 28.dp), onClick = onLog)
            else Text(stringResource(R.string.buy_first, d.missing.joinToString { it.name }), style = plex(14.sp, FontWeight.Medium), color = Jk.RedText,
                modifier = Modifier.padding(top = 24.dp))
        }
    }
}

/** The page's one solid button: ink with paper-coloured words. */
@Composable
private fun InkButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50), color = if (enabled) Jk.Ink else Jk.Well,
        contentColor = if (enabled) Jk.Paper else Jk.Muted, modifier = modifier.heightIn(min = 52.dp)) {
        Box(contentAlignment = Alignment.Center) { Text(text, style = plex(15.sp, FontWeight.SemiBold), modifier = Modifier.padding(vertical = 14.dp)) }
    }
}

@Composable
internal fun MacroLine(label: String, eaten: Float, target: Float, unit: String = "g") {
    Column {
        Row {
            Text(label, Modifier.weight(1f), style = plex(13.sp, FontWeight.SemiBold), color = Jk.Ink)
            Text(stringResource(R.string.macro_left, (target - eaten).coerceAtLeast(0f).roundToInt(), eaten.roundToInt(), target.roundToInt(), unit),
                style = plex(13.sp), color = Jk.Muted)
        }
        Spacer(Modifier.padding(top = 4.dp))
        ProgressBar(eaten / target.coerceAtLeast(1f), Jk.Well, if (eaten >= target) Jk.Yellow else Jk.Ink, key = label, height = 6.dp)
    }
}

/** The meal that fits the time of day, for the food log. */
private fun mealNow(): Meal = when (LocalTime.now().hour) {
    in 4..10 -> Meal.BREAKFAST
    in 11..15 -> Meal.LUNCH
    in 16..18 -> Meal.SNACK
    else -> Meal.DINNER
}
