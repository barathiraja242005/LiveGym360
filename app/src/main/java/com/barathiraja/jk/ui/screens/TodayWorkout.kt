package com.barathiraja.jk.ui.screens

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.ui.components.formatDuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.BodyPart
import com.barathiraja.jk.data.DayMode
import com.barathiraja.jk.data.ExerciseRepo
import com.barathiraja.jk.data.trimZero
import com.barathiraja.jk.data.PlanItem
import com.barathiraja.jk.data.cap
import com.barathiraja.jk.domain.Health
import com.barathiraja.jk.domain.TrainingEngine
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.TrainingViewModel
import com.barathiraja.jk.ui.components.BodyMap
import com.barathiraja.jk.ui.components.ExerciseDemo
import com.barathiraja.jk.ui.components.Pill
import com.barathiraja.jk.ui.theme.Good
import java.time.LocalDate
import java.time.format.TextStyle
import androidx.compose.ui.graphics.vector.ImageVector
import com.barathiraja.jk.data.PlanDay
import com.barathiraja.jk.data.SetSpec
import com.barathiraja.jk.ui.components.ProgressBar
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.components.appLocale

/** Compact "Set · Reps · Weight" table like a gym log. */
@Composable
fun SetTable(sets: List<SetSpec>) {
    val timed = sets.any { it.timed }
    val weighted = sets.any { it.weightKg > 0f }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row {
        Text(stringResource(R.string.set), Modifier.weight(0.6f), style = MaterialTheme.typography.labelSmall, color = dim)
        Text(if (timed) stringResource(R.string.time) else stringResource(R.string.reps), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = dim)
        if (!timed) Text(stringResource(R.string.weight), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = dim)
    }
    sets.take(5).forEachIndexed { i, s ->
        Row {
            Text("${i + 1}", Modifier.weight(0.6f), style = MaterialTheme.typography.bodySmall,
                color = if (s.done) Good else MaterialTheme.colorScheme.onSurface)
            Text(if (s.timed) formatDuration(s.seconds.toLong()) else "${s.reps}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            if (!timed) Text(if (s.weightKg > 0f) "%s KG".format(s.weightKg.trimZero()) else if (weighted) "—" else stringResource(R.string.bw),
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (sets.size > 5) Text(stringResource(R.string.more_2, sets.size - 5), style = MaterialTheme.typography.labelSmall, color = dim)
}
