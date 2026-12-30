package com.lianleme.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lianleme.app.R
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.ui.screens.AchievementsScreen
import com.lianleme.app.ui.screens.CelebrationDialog
import com.lianleme.app.ui.screens.DetailScreen
import com.lianleme.app.ui.screens.DoneScreen
import com.lianleme.app.ui.screens.EquipmentConflictDialog
import com.lianleme.app.ui.screens.HomeScreen
import com.lianleme.app.ui.screens.LibraryScreen
import com.lianleme.app.ui.screens.PreviewScreen
import com.lianleme.app.ui.screens.StatsScreen
import com.lianleme.app.ui.screens.WorkoutRoute
import com.lianleme.app.ui.theme.Palette

enum class Tab(val route: String, val label: String, @param:DrawableRes val icon: Int) {
    TODAY("today", "今天", R.drawable.ic_home),
    LIBRARY("library", "动作库", R.drawable.ic_dumbbell),
    STATS("stats", "统计", R.drawable.ic_bar_chart),
    ACHIEVEMENTS("achievements", "成就", R.drawable.ic_trophy),
}

private object Routes {
    const val PREVIEW = "preview"
    const val WORKOUT = "workout"
    const val DETAIL = "detail/{id}"
    const val DONE = "done/{sessionId}"
}

@Composable
fun AppRoot(viewModel: MainViewModel, launchPreset: WorkoutPreset?, onLaunchPresetHandled: () -> Unit) {
    val navController = rememberNavController()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val celebrations by viewModel.celebrations.collectAsStateWithLifecycle()
    val feelPrompt by viewModel.feelPrompt.collectAsStateWithLifecycle()
    val equipmentConflict by viewModel.equipmentConflict.collectAsStateWithLifecycle()
    // Kept out here because the home screen sets it as well.
    var libraryEquipment by rememberSaveable { mutableStateOf<Equipment?>(null) }
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val app = state

    if (app == null) {
        Box(Modifier.fillMaxSize().background(Palette.Background))
        return
    }

    LaunchedEffect(launchPreset, route) {
        if (launchPreset == null || route == null) return@LaunchedEffect
        // A widget tap must not throw away a workout that is already running.
        if (route != Routes.WORKOUT) {
            viewModel.openPreset(launchPreset)
            navController.navigate(Routes.PREVIEW) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        }
        onLaunchPresetHandled()
    }

    fun openWorkout(started: Boolean) {
        if (started) {
            navController.navigate(Routes.WORKOUT) { popUpTo(navController.graph.findStartDestination().id) }
        }
    }

    val hasTabBar = isTab(route)
    val insets = remember { ScreenInsets() }
    Scaffold(
        containerColor = Palette.Background,
        bottomBar = {
            if (hasTabBar) TabBar(route) { navController.openTab(it) }
        },
    ) { padding ->
        if (route != null) insets.update(hasTabBar, padding)
        NavHost(
            navController,
            startDestination = Tab.TODAY.route,
            modifier = Modifier.fillMaxSize(),
            // Screens are transparent, so the old one leaves before the new one appears.
            enterTransition = { fadeIn(tween(140, delayMillis = 60)) },
            exitTransition = { fadeOut(tween(60)) },
        ) {
            screen(insets, Tab.TODAY.route) {
                HomeScreen(
                    state = app,
                    onPreset = {
                        viewModel.openPreset(it)
                        navController.navigate(Routes.PREVIEW)
                    },
                    onFreePick = {
                        libraryEquipment = app.settings.equipment
                        navController.openTab(Tab.LIBRARY)
                    },
                    onSwim = viewModel::addSwim,
                    onUndoSwim = viewModel::undoSwim,
                    onSaveSettings = viewModel::saveSettings,
                    workoutInProgress = viewModel.workoutInProgress,
                    onExportBackup = viewModel::exportBackup,
                    onParseBackup = viewModel::parseBackup,
                    onCurrentBackupCounts = viewModel::currentBackupCounts,
                    onRestoreBackup = viewModel::restoreBackup,
                )
            }
            screen(insets, Tab.LIBRARY.route) {
                val selection by viewModel.selection.collectAsStateWithLifecycle()
                LibraryScreen(
                    exercises = app.exercises,
                    equipment = libraryEquipment,
                    onEquipment = { libraryEquipment = it },
                    selection = selection,
                    onToggle = viewModel::toggleSelected,
                    onOpen = { navController.navigate("detail/$it") },
                    onGo = {
                        viewModel.openSelection()
                        navController.navigate(Routes.PREVIEW)
                    },
                )
            }
            screen(insets, Tab.STATS.route) {
                StatsScreen(app)
            }
            screen(insets, Tab.ACHIEVEMENTS.route) {
                AchievementsScreen(app)
            }
            screen(insets, Routes.DETAIL, listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("id") ?: return@screen
                DetailScreen(
                    exercise = app.exercise(id),
                    onBack = navController::popBackStack,
                    onDuration = { viewModel.setDuration(id, it) },
                    onSingleSet = { openWorkout(viewModel.startSingleSet(id)) },
                    onAdd = {
                        viewModel.select(id)
                        navController.popBackStack()
                    },
                )
            }
            screen(insets, Routes.PREVIEW) {
                val preview by viewModel.preview.collectAsStateWithLifecycle()
                val current = preview
                if (current == null) {
                    // The process was recreated and the in-memory plan is gone.
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    PreviewScreen(
                        preview = current,
                        exercises = app.exercises,
                        onBack = navController::popBackStack,
                        onFilter = viewModel::filterPreview,
                        onRegenerate = viewModel::regeneratePreview,
                        onSwap = viewModel::swapPreviewExercise,
                        onStart = { openWorkout(viewModel.startPreview()) },
                    )
                }
            }
            screen(insets, Routes.WORKOUT) {
                WorkoutRoute(
                    viewModel = viewModel,
                    settings = app.settings,
                    onDone = { sessionId ->
                        navController.navigate(if (sessionId == null) Tab.TODAY.route else "done/$sessionId") {
                            popUpTo(navController.graph.findStartDestination().id)
                            launchSingleTop = true
                        }
                    },
                )
            }
            screen(insets, Routes.DONE, listOf(navArgument("sessionId") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("sessionId")
                val session = app.overview.history.firstOrNull { it.id == id } ?: return@screen
                DoneScreen(
                    session = session,
                    exercises = app.exercises,
                    onExtraRound = { openWorkout(viewModel.startExtraRound(session.id)) },
                    askingFeel = feelPrompt == session.id,
                    onAskFeel = { viewModel.askFeel(session.id) },
                    onFeel = { viewModel.answerFeel(session.id, it) },
                    onSkipFeel = viewModel::skipFeel,
                    onRateExercise = { exerciseId, feel -> viewModel.rateExercise(session.id, exerciseId, feel) },
                    onLevelUp = { viewModel.levelUpNow(session.id) },
                    onClose = { navController.popBackStack() },
                )
            }
        }
    }

    equipmentConflict?.let { tapped ->
        val picked = viewModel.selection.collectAsStateWithLifecycle().value
        EquipmentConflictDialog(tapped.equipment, picked.size, viewModel::resolveConflict)
    }

    // Badges wait for the feel question, so two dialogs never stack.
    val askingFeel = route == Routes.DONE && feelPrompt != null
    if (route != Routes.WORKOUT && !askingFeel) {
        celebrations.firstOrNull()?.let { CelebrationDialog(it, viewModel::dismissCelebration) }
    }
}

private fun isTab(route: String?) = Tab.entries.any { it.route == route }

/**
 * Padding around the screens, kept apart for those with and without the tab bar. The bar comes and goes
 * while the previous screen is still fading out; resizing that screen would shift a list scrolled to its
 * end, and the shifted position is what navigation then saves.
 */
private class ScreenInsets {
    private var withTabBar by mutableStateOf(PaddingValues())
    private var withoutTabBar by mutableStateOf(PaddingValues())

    fun update(hasTabBar: Boolean, padding: PaddingValues) {
        // Scaffold reuses one mutable instance, so the values have to be copied.
        val copy = PaddingValues(
            start = padding.calculateStartPadding(LayoutDirection.Ltr),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(LayoutDirection.Ltr),
            bottom = padding.calculateBottomPadding(),
        )
        if (hasTabBar) withTabBar = copy else withoutTabBar = copy
    }

    fun of(route: String) = if (isTab(route)) withTabBar else withoutTabBar
}

private fun NavGraphBuilder.screen(
    insets: ScreenInsets,
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    val padding = insets.of(route)
    Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) { content(entry) }
}

private fun NavController.openTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun TabBar(currentRoute: String?, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Palette.Card)) {
        RowDivider()
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp)) {
            Tab.entries.forEach { tab ->
                val selected = tab.route == currentRoute
                Column(
                    Modifier.weight(1f).fillMaxSize()
                        .selectable(selected, role = Role.Tab, onClick = { onSelect(tab) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Box(
                        Modifier.width(58.dp).height(30.dp).clip(CircleShape)
                            .background(if (selected) Color(0xFFD9ECE2) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { AppIcon(tab.icon, if (selected) Palette.Green else Palette.Ink) }
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Palette.Green else Palette.Ink,
                    )
                }
            }
        }
    }
}
