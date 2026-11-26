package com.amasesoft.amaseset.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.toRoute
import com.amasesoft.amaseset.data.RunBackground
import com.amasesoft.amaseset.data.StorageJson
import com.amasesoft.amaseset.di.AppContainer
import com.amasesoft.amaseset.domain.WorkoutConfig
import com.amasesoft.amaseset.ui.editor.EditorMode
import com.amasesoft.amaseset.ui.editor.EditorScreen
import com.amasesoft.amaseset.ui.editor.EditorViewModel
import com.amasesoft.amaseset.ui.home.HomeScreen
import com.amasesoft.amaseset.ui.home.HomeViewModel
import com.amasesoft.amaseset.ui.routines.ExerciseEditorScreen
import com.amasesoft.amaseset.ui.routines.ExerciseEditorViewModel
import com.amasesoft.amaseset.ui.routines.ManageRoutinesScreen
import com.amasesoft.amaseset.ui.routines.ManageRoutinesViewModel
import com.amasesoft.amaseset.ui.routines.RoutinesScreen
import com.amasesoft.amaseset.ui.routines.RoutinesViewModel
import com.amasesoft.amaseset.ui.run.RunScreen
import com.amasesoft.amaseset.ui.run.RunViewModel
import com.amasesoft.amaseset.ui.settings.SettingsScreen
import com.amasesoft.amaseset.ui.settings.SettingsViewModel
import kotlin.reflect.typeOf
import kotlinx.serialization.Serializable

// Type-safe routes.

@Serializable
data object HomeRoute

@Serializable
data class EditorRoute(val mode: EditorMode, val workoutId: Long = NO_ID)

/** Must be passed to `composable<EditorRoute>`: see [enumNavType]. */
internal val EditorRouteTypeMap = mapOf(typeOf<EditorMode>() to enumNavType<EditorMode>())

/**
 * The configuration travels with the route, so quick (unsaved) workouts need no storage.
 * [cyclesAreSets]: a timed gym exercise, whose cycles are shown as sets. A Boolean (not an
 * enum), so no `typeMap` is needed.
 */
@Serializable
data class RunRoute(
    val configJson: String,
    val title: String? = null,
    val workoutId: Long = NO_ID,
    val cyclesAreSets: Boolean = false,
)

@Serializable
data object SettingsRoute

/** "Routines" tab (gym routines), the second top-level destination. */
@Serializable
data object RoutinesRoute

@Serializable
data object ManageRoutinesRoute

@Serializable
data class ExerciseEditorRoute(val routineId: Long, val exerciseId: Long = NO_ID)

const val NO_ID = -1L

/**
 * Runs [block] only while this entry is RESUMED. As soon as a navigation starts the entry
 * leaves RESUMED, so double taps (or duplicated events) cannot push or pop twice, which
 * would stack two runs or pop the start destination and leave an empty NavHost.
 */
private inline fun NavBackStackEntry.ifResumed(block: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) block()
}

/** Destinations that show the bottom bar. */
private fun NavBackStackEntry.isTopLevel(): Boolean =
    destination.hasRoute<HomeRoute>() || destination.hasRoute<RoutinesRoute>()

@Composable
fun AppNavHost(
    navController: NavHostController,
    container: AppContainer,
    soundEnabled: Boolean,
    tenSecondWarning: Boolean,
    runBackground: RunBackground,
) {
    fun NavBackStackEntry.startRun(
        config: WorkoutConfig,
        title: String?,
        workoutId: Long?,
        cyclesAreSets: Boolean = false,
    ) = ifResumed {
        navController.navigate(
            RunRoute(
                configJson = StorageJson.encodeToString(WorkoutConfig.serializer(), config),
                title = title,
                workoutId = workoutId ?: NO_ID,
                cyclesAreSets = cyclesAreSets,
            ),
        ) { launchSingleTop = true }
    }

    fun NavBackStackEntry.back() = ifResumed { navController.popBackStack() }

    /**
     * Standard bottom-navigation switch: the Timer tab (start destination) stays at the bottom of
     * the stack, so system back from Routines goes to Timer and then exits; each tab keeps its
     * state (ViewModel, scroll) across switches.
     */
    fun NavBackStackEntry.switchTab(tab: MainTab) = ifResumed {
        val route: Any = when (tab) {
            MainTab.Timer -> HomeRoute
            MainTab.Routines -> RoutinesRoute
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        // Between tabs a plain crossfade; into/out of detail screens the usual slide.
        enterTransition = {
            if (initialState.isTopLevel() && targetState.isTopLevel()) fadeIn() else slideInHorizontally { it / 4 } + fadeIn()
        },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = {
            if (initialState.isTopLevel() && targetState.isTopLevel()) fadeOut() else slideOutHorizontally { it / 4 } + fadeOut()
        },
    ) {
        composable<HomeRoute> { entry ->
            val viewModel = viewModel { HomeViewModel(container.workoutRepository, container.settingsRepository, container.gymRepository) }
            HomeScreen(
                viewModel = viewModel,
                onQuickWorkout = { entry.ifResumed { navController.navigate(EditorRoute(EditorMode.Quick)) } },
                // Quick start: no title, no workoutId (no use is counted); same double-tap guard.
                onStartQuick = { config -> entry.startRun(config, title = null, workoutId = null) },
                onNewWorkout = { entry.ifResumed { navController.navigate(EditorRoute(EditorMode.New)) } },
                onEditWorkout = { id -> entry.ifResumed { navController.navigate(EditorRoute(EditorMode.Edit, id)) } },
                onStartWorkout = { workout -> entry.startRun(workout.config, workout.name, workout.id) },
                onSettings = { entry.ifResumed { navController.navigate(SettingsRoute) } },
                bottomBar = { MainTabsBar(selected = MainTab.Timer, onSelect = { entry.switchTab(it) }) },
            )
        }

        composable<RoutinesRoute> { entry ->
            val viewModel = viewModel { RoutinesViewModel(container.gymRepository, container.workoutRepository) }
            RoutinesScreen(
                viewModel = viewModel,
                onAddExercise = { routineId ->
                    entry.ifResumed { navController.navigate(ExerciseEditorRoute(routineId)) }
                },
                onEditExercise = { routineId, exerciseId ->
                    entry.ifResumed { navController.navigate(ExerciseEditorRoute(routineId, exerciseId)) }
                },
                onManage = { entry.ifResumed { navController.navigate(ManageRoutinesRoute) { launchSingleTop = true } } },
                onSettings = { entry.ifResumed { navController.navigate(SettingsRoute) } },
                // Timed exercise: no workoutId (no use counted); linked timer: as from the Home.
                // Same double-tap guard; back from the run returns to this tab.
                onStartRun = { run -> entry.startRun(run.config, run.title, run.workoutId, run.cyclesAreSets) },
                bottomBar = { MainTabsBar(selected = MainTab.Routines, onSelect = { entry.switchTab(it) }) },
            )
        }

        composable<ManageRoutinesRoute> { entry ->
            val viewModel = viewModel { ManageRoutinesViewModel(container.gymRepository) }
            ManageRoutinesScreen(viewModel = viewModel, onBack = { entry.back() })
        }

        composable<ExerciseEditorRoute> { entry ->
            val route = entry.toRoute<ExerciseEditorRoute>()
            val viewModel = viewModel {
                ExerciseEditorViewModel(
                    routineId = route.routineId,
                    exerciseId = route.exerciseId.takeIf { it != NO_ID },
                    repository = container.gymRepository,
                    workoutRepository = container.workoutRepository,
                )
            }
            ExerciseEditorScreen(viewModel = viewModel, onBack = { entry.back() })
        }

        composable<EditorRoute>(typeMap = EditorRouteTypeMap) { entry ->
            val route = entry.toRoute<EditorRoute>()
            val viewModel = viewModel {
                EditorViewModel(
                    mode = route.mode,
                    workoutId = route.workoutId.takeIf { it != NO_ID },
                    workoutRepository = container.workoutRepository,
                    settingsRepository = container.settingsRepository,
                )
            }
            EditorScreen(
                viewModel = viewModel,
                onBack = { entry.back() },
                onStartRun = { config, title, id -> entry.startRun(config, title, id) },
            )
        }

        composable<RunRoute> { entry ->
            val route = entry.toRoute<RunRoute>()
            val viewModel = viewModel {
                RunViewModel(
                    config = StorageJson.decodeFromString(WorkoutConfig.serializer(), route.configJson),
                    title = route.title,
                    workoutId = route.workoutId.takeIf { it != NO_ID },
                    workoutRepository = container.workoutRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
            RunScreen(
                viewModel = viewModel,
                soundEnabled = soundEnabled,
                tenSecondWarning = tenSecondWarning,
                runBackground = runBackground,
                onClose = { entry.back() },
                cyclesAreSets = route.cyclesAreSets,
            )
        }

        composable<SettingsRoute> { entry ->
            val viewModel = viewModel { SettingsViewModel(container.settingsRepository) }
            SettingsScreen(viewModel = viewModel, appVersion = container.appVersion, onBack = { entry.back() })
        }
    }
}
