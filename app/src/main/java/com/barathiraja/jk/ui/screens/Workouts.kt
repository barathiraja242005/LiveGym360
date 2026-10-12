package com.barathiraja.jk.ui.screens

import com.barathiraja.jk.ui.Strings

import androidx.compose.ui.res.stringResource
import com.barathiraja.jk.R

import com.barathiraja.jk.ui.components.BackScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.barathiraja.jk.data.Block
import com.barathiraja.jk.data.Catalog
import com.barathiraja.jk.data.Challenge
import com.barathiraja.jk.data.Exercise
import com.barathiraja.jk.data.ExerciseRepo
import com.barathiraja.jk.data.Level
import com.barathiraja.jk.data.Place
import com.barathiraja.jk.data.Workout
import com.barathiraja.jk.data.cap
import com.barathiraja.jk.ui.JkViewModel
import com.barathiraja.jk.ui.Routes
import com.barathiraja.jk.ui.components.ExerciseDemo
import com.barathiraja.jk.ui.components.JkCard
import com.barathiraja.jk.ui.components.Pill
import com.barathiraja.jk.ui.components.SectionTitle
import com.barathiraja.jk.ui.components.openUrl
import com.barathiraja.jk.ui.theme.Accent
import com.barathiraja.jk.ui.theme.Good
import com.barathiraja.jk.ui.theme.Watch
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.TextButton
import androidx.compose.runtime.ReadOnlyComposable
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.TrainingViewModel
import com.barathiraja.jk.ui.components.LocalNavBarInset
import com.barathiraja.jk.ui.gym.ExerciseFacts
import com.barathiraja.jk.ui.gym.HowToSteps
import com.barathiraja.jk.ui.member.MemberPlanTab
import com.barathiraja.jk.ui.theme.Jk
import com.barathiraja.jk.ui.components.PlainButton
import com.barathiraja.jk.ui.components.RedButton
import com.barathiraja.jk.ui.theme.plex
import com.barathiraja.jk.ui.components.ProgressBar

@Composable @ReadOnlyComposable
fun Level.color(): Color = when (this) { Level.BEGINNER -> Good; Level.INTERMEDIATE -> Watch; Level.ADVANCED -> Accent }

@Composable
fun ExerciseDetailScreen(id: String, vm: JkViewModel, nav: NavHostController) {
    val ex = ExerciseRepo.get(id) ?: return
    val context = LocalContext.current
    BackScreen(ex.name, onBack = { nav.popBackStack() }) {
        item { ExerciseDemo(ex, Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(20.dp))) }
        item { ExerciseFacts(ex) }
        item {
            RedButton(stringResource(R.string.watch_video), { context.openUrl(ex.tutorialUrl) }, Modifier.fillMaxWidth(), Icons.Filled.PlayArrow)
        }
        item { HowToSteps(ex.instructions) }
        item {
            Text(stringResource(R.string.photos_free_exercise_db_public_domain),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp))
        }
    }
}
