package com.barathiraja.jk.ui.screens

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.ui.components.BackScreenBar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.Food
import com.barathiraja.jk.data.Foods
import com.barathiraja.jk.data.Meal
import com.barathiraja.jk.data.MealPlans
import com.barathiraja.jk.domain.Health
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.components.JkCard
import com.barathiraja.jk.ui.components.KeyValue
import com.barathiraja.jk.ui.components.Ring
import com.barathiraja.jk.ui.components.SectionTitle
import com.barathiraja.jk.ui.theme.Accent
import com.barathiraja.jk.ui.theme.Bad
import com.barathiraja.jk.ui.theme.Good
import com.barathiraja.jk.ui.theme.Watch
import com.barathiraja.jk.ui.theme.Calm
import androidx.compose.foundation.layout.PaddingValues
import com.barathiraja.jk.ui.components.SegmentedTabs
import com.barathiraja.jk.ui.components.SegmentTab
import com.barathiraja.jk.ui.components.ProgressBar
import com.barathiraja.jk.ui.theme.Jk

@Composable
internal fun AddFoodDialog(vm: JkViewModel, meal: Meal, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var vegOnly by remember { mutableStateOf(vm.vegOnly) }
    var picked by remember { mutableStateOf<Food?>(null) }
    var custom by remember { mutableStateOf(false) }
    val results = remember(q, vegOnly) { Foods.search(q, vegOnly) }

    picked?.let { food ->
        var servings by remember(food) { mutableFloatStateOf(1f) }
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(food.name) },
            text = {
                Column {
                    Text(stringResource(R.string.serving_2, food.serving), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.5f, 1f, 1.5f, 2f, 3f).forEach { sv ->
                            FilterChip(servings == sv, { servings = sv }, label = { Text("${if (sv % 1f == 0f) sv.toInt() else sv}×") })
                        }
                    }
                    KeyValue(stringResource(R.string.calories), stringResource(R.string.kcal, (food.kcal * servings).toInt()))
                    KeyValue(stringResource(R.string.protein_carbs_fat), "%.0f · %.0f · %.0f g".format(food.protein * servings, food.carbs * servings, food.fat * servings))
                }
            },
            confirmButton = { TextButton(onClick = { vm.logFood(food, meal, servings); picked = null; onDismiss() }) { Text(stringResource(R.string.add)) } },
            dismissButton = { TextButton(onClick = { picked = null }) { Text(stringResource(R.string.back)) } },
        )
    }

    if (custom) {
        var name by remember { mutableStateOf("") }
        var kcal by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { custom = false },
            title = { Text(stringResource(R.string.quick_add)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.food_name)) }, singleLine = true)
                    NumberField(kcal, { kcal = it }, stringResource(R.string.calories_kcal))
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && (kcal.toFloatOrNull() ?: 0f) > 0f, onClick = {
                    vm.logCustomFood(name.trim(), kcal.toFloat().toInt(), meal); custom = false; onDismiss()
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { custom = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.add_to, meal.label), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, stringResource(R.string.close)) }
                }
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_foods_roti_dosa_paneer, Foods.all.size)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    FilterChip(vegOnly, { vegOnly = !vegOnly; vm.vegOnly = vegOnly }, label = { Text(stringResource(R.string.veg_only)) })
                    FilterChip(false, { custom = true }, label = { Text(stringResource(R.string.quick_add_calories)) })
                }
                LazyColumn {
                    items(results, key = { it.name }) { food ->
                        Row(Modifier.fillMaxWidth().clickable { picked = food }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(if (food.veg) "🟢" else "🔴", Modifier.width(28.dp))
                            Column(Modifier.weight(1f)) {
                                Text(food.name, style = MaterialTheme.typography.bodyLarge)
                                Text(food.serving, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(stringResource(R.string.kcal, food.kcal), style = MaterialTheme.typography.titleSmall)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
