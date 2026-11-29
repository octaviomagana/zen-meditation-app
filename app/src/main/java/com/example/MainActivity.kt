package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PresetEditorScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.SanctuaryScreen
import com.example.ui.theme.ZazenBellTheme
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.PresetsViewModel
import com.example.ui.viewmodel.TimerViewModel
import com.example.ui.viewmodel.ZazenViewModelFactory

const val ROUTE_SANCTUARY = "sanctuary"
const val ROUTE_PRESETS = "presets"
const val ROUTE_JOURNAL = "journal"
const val ROUTE_EDITOR = "editor/{presetId}"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_DESTINATIONS = listOf(
    TopLevelDestination(
        route = ROUTE_SANCTUARY,
        labelRes = R.string.nav_sanctuary,
        selectedIcon = Icons.Filled.SelfImprovement,
        unselectedIcon = Icons.Outlined.SelfImprovement,
        testTag = "nav_sanctuary"
    ),
    TopLevelDestination(
        route = ROUTE_PRESETS,
        labelRes = R.string.nav_presets,
        selectedIcon = Icons.Filled.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_presets"
    ),
    TopLevelDestination(
        route = ROUTE_JOURNAL,
        labelRes = R.string.nav_journal,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_journal"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ZazenBellApp
        val factory = ZazenViewModelFactory(app)

        setContent {
            val timerViewModel: TimerViewModel = viewModel(factory = factory)
            val presetsViewModel: PresetsViewModel = viewModel(factory = factory)
            val historyViewModel: HistoryViewModel = viewModel(factory = factory)

            val sanctuaryState by timerViewModel.uiState.collectAsStateWithLifecycle()
            val presetsList by presetsViewModel.presets.collectAsStateWithLifecycle()
            val editorState by presetsViewModel.editorState.collectAsStateWithLifecycle()
            val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()

            ZazenBellTheme(themePreference = historyState.preferences.themePreference) {
                ZazenRootScaffold(
                    sanctuaryState = sanctuaryState,
                    presetsList = presetsList,
                    editorState = editorState,
                    historyState = historyState,
                    timerViewModel = timerViewModel,
                    presetsViewModel = presetsViewModel,
                    historyViewModel = historyViewModel
                )
            }
        }
    }
}

@Composable
private fun ZazenRootScaffold(
    sanctuaryState: com.example.ui.viewmodel.SanctuaryUiState,
    presetsList: List<com.example.model.MeditationPreset>,
    editorState: com.example.ui.viewmodel.PresetEditorState,
    historyState: com.example.ui.viewmodel.HistoryUiState,
    timerViewModel: TimerViewModel,
    presetsViewModel: PresetsViewModel,
    historyViewModel: HistoryViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = TOP_DESTINATIONS.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_SANCTUARY,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_SANCTUARY) {
                        SanctuaryScreen(
                            uiState = sanctuaryState,
                            onSelectPreset = { timerViewModel.selectPreset(it) },
                            onStartSelectedPreset = { timerViewModel.startSelectedPreset(context) },
                            onStartQuickSit = { mins, startBell, endBell ->
                                timerViewModel.startQuickSimpleSit(context, mins, startBell, endBell)
                            },
                            onPause = { timerViewModel.pause(context) },
                            onResume = { timerViewModel.resume(context) },
                            onStopEarly = { timerViewModel.stopEarly(context) },
                            onDismissCompleted = { timerViewModel.dismissCompleted(context) },
                            onPreviewBell = { timerViewModel.previewBell(it) },
                            onNavigateToCreatePreset = {
                                presetsViewModel.startNewPreset()
                                navController.navigate("editor/0")
                            }
                        )
                    }

                    composable(ROUTE_PRESETS) {
                        PresetsScreen(
                            presets = presetsList,
                            selectedPresetId = sanctuaryState.selectedPreset?.id ?: 0L,
                            onLaunchPreset = { id ->
                                timerViewModel.selectPreset(id)
                                navigateTopLevel(ROUTE_SANCTUARY)
                            },
                            onCreatePreset = {
                                presetsViewModel.startNewPreset()
                                navController.navigate("editor/0")
                            },
                            onEditPreset = { id ->
                                presetsViewModel.loadPresetForEdit(id)
                                navController.navigate("editor/$id")
                            },
                            onDuplicatePreset = { presetsViewModel.duplicatePreset(it) },
                            onDeletePreset = { presetsViewModel.deletePreset(it) }
                        )
                    }

                    composable(ROUTE_JOURNAL) {
                        HistoryScreen(
                            uiState = historyState,
                            onSetTheme = { historyViewModel.setThemePreference(it) },
                            onSetDefaultSettle = { historyViewModel.setDefaultSettleInSeconds(it) },
                            onSetKeepScreenAwake = { historyViewModel.setKeepScreenAwake(it) },
                            onClearHistory = { historyViewModel.clearHistory() }
                        )
                    }

                    composable(
                        route = ROUTE_EDITOR,
                        arguments = listOf(navArgument("presetId") { type = NavType.LongType })
                    ) {
                        PresetEditorScreen(
                            state = editorState,
                            onBack = { navController.popBackStack() },
                            onUpdateName = { presetsViewModel.updateName(it) },
                            onUpdateTotalMinutes = { presetsViewModel.updateTotalMinutesInput(it) },
                            onSelectTotalPreset = { presetsViewModel.setTotalMinutesPreset(it) },
                            onUpdateSettleSeconds = { presetsViewModel.updateSettleInSeconds(it) },
                            onUpdateStartBell = { presetsViewModel.updateStartBell(it) },
                            onUpdateEndBell = { presetsViewModel.updateEndBell(it) },
                            onSetUseCustomIntervals = { presetsViewModel.setUseCustomIntervals(it) },
                            onAddInterval = { presetsViewModel.addInterval() },
                            onUpdateIntervalTitle = { key, title ->
                                presetsViewModel.updateIntervalTitle(key, title)
                            },
                            onUpdateIntervalDuration = { key, dur ->
                                presetsViewModel.updateIntervalDuration(key, dur)
                            },
                            onUpdateIntervalBell = { key, tone ->
                                presetsViewModel.updateIntervalBell(key, tone)
                            },
                            onMoveInterval = { idx, delta -> presetsViewModel.moveInterval(idx, delta) },
                            onRemoveInterval = { presetsViewModel.removeInterval(it) },
                            onMatchTotalToIntervals = { presetsViewModel.matchTotalToIntervals() },
                            onFillRemainingWithStillness = { presetsViewModel.fillRemainingWithStillness() },
                            onPreviewBell = { presetsViewModel.previewBell(it) },
                            onSave = {
                                presetsViewModel.savePreset { savedId ->
                                    timerViewModel.selectPreset(savedId)
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
