package com.example.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.app.FretAppContainer
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretTheme
import com.example.feature.metronome.MetronomeRoute
import com.example.feature.metronome.MetronomeViewModel
import com.example.feature.settings.SettingsRoute
import com.example.feature.settings.SettingsViewModel
import com.example.feature.tuner.TunerRoute
import com.example.feature.tuner.TunerViewModel
import com.example.feature.tunings.TuningsRoute
import com.example.feature.tunings.TuningsViewModel

@Composable
fun FretAppShell(
    container: FretAppContainer,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute != FretRoutes.SETTINGS

    val tunerViewModel: TunerViewModel = viewModel(
        factory = TunerViewModel.Factory(
            settingsRepository = container.settingsRepository,
            tuningRepository = container.tuningRepository,
            audioCaptureEngine = container.audioCaptureEngine,
            pitchDetector = container.pitchDetector,
            referenceToneGenerator = container.referenceToneGenerator,
        ),
    )
    val tuningsViewModel: TuningsViewModel = viewModel(
        factory = TuningsViewModel.Factory(
            settingsRepository = container.settingsRepository,
            tuningRepository = container.tuningRepository,
        ),
    )
    val metronomeViewModel: MetronomeViewModel = viewModel(
        factory = MetronomeViewModel.Factory(
            settingsRepository = container.settingsRepository,
            metronomeEngine = container.metronomeEngine,
        ),
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            settingsRepository = container.settingsRepository,
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FretTheme.colors.backgroundPrimary),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            NavHost(
                navController = navController,
                startDestination = FretRoutes.TUNER,
                enterTransition = { fadeIn(tween(FretSpacing.ANIM_FAST_MS)) },
                exitTransition = { fadeOut(tween(FretSpacing.ANIM_FAST_MS)) },
                popEnterTransition = { fadeIn(tween(FretSpacing.ANIM_FAST_MS)) },
                popExitTransition = { fadeOut(tween(FretSpacing.ANIM_FAST_MS)) },
            ) {
                composable(FretRoutes.TUNER) {
                    TunerRoute(
                        viewModel = tunerViewModel,
                        onOpenTunings = {
                            navController.navigate(FretRoutes.TUNINGS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(FretRoutes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                    )
                }

                composable(FretRoutes.TUNINGS) {
                    TuningsRoute(
                        viewModel = tuningsViewModel,
                        onTuningSelectedNavigateToTuner = {
                            navController.navigate(FretRoutes.TUNER) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }

                composable(FretRoutes.METRONOME) {
                    MetronomeRoute(
                        viewModel = metronomeViewModel,
                    )
                }

                composable(FretRoutes.SETTINGS) {
                    SettingsRoute(
                        viewModel = settingsViewModel,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }
            }
        }

        if (showBottomBar) {
            FretBottomNavigation(
                currentRoute = currentRoute,
                onNavigate = { destination ->
                    if (currentRoute != destination.route) {
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
            )
        }
    }
}
