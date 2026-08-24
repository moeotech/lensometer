package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.ui.screens.*
import com.example.ui.viewmodels.*

@Composable
fun LensMeasureNavGraph(
    navController: NavHostController
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onSplashFinished = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Home.route) {
            val homeViewModel: HomeViewModel = viewModel()
            HomeScreen(
                viewModel = homeViewModel,
                onNavigateNewMeasurement = { navController.navigate(Screen.NewMeasurement.route) },
                onNavigateDisplacementExperiment = { navController.navigate(Screen.DisplacementExperiment.route) },
                onNavigateVisualDebug = { navController.navigate(Screen.VisualDebug.route) },
                onNavigateCalibration = { navController.navigate(Screen.Calibration.route) },
                onNavigateHistory = { navController.navigate(Screen.MeasurementHistory.route) },
                onNavigateDevice = { navController.navigate(Screen.DeviceCapabilities.route) },
                onNavigateTestMode = { navController.navigate(Screen.TestComparison.route) },
                onNavigateSettings = { navController.navigate(Screen.SettingsDiagnostics.route) }
            )
        }

        composable(Screen.DisplacementExperiment.route) {
            val expViewModel: DisplacementExperimentViewModel = viewModel()
            DisplacementExperimentScreen(
                viewModel = expViewModel,
                onNavigateCalibration = { navController.navigate(Screen.Calibration.route) },
                onNavigateVisualDebug = { navController.navigate(Screen.VisualDebug.route) },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        


        composable(Screen.VisualDebug.route) {
            val expViewModel: DisplacementExperimentViewModel = viewModel()
            VisualDebugScreen(
                viewModel = expViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.NewMeasurement.route) {
            val measurementViewModel: MeasurementViewModel = viewModel()
            NewMeasurementScreen(
                viewModel = measurementViewModel,
                onNavigateCamera = { navController.navigate(Screen.CameraMeasurement.route) },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.CameraMeasurement.route) {
            val measurementViewModel: MeasurementViewModel = viewModel()
            CameraMeasurementScreen(
                viewModel = measurementViewModel,
                onNavigateResult = {
                    navController.navigate(Screen.MeasurementResult.route) {
                        popUpTo(Screen.CameraMeasurement.route) { inclusive = true }
                    }
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.MeasurementResult.route) {
            val measurementViewModel: MeasurementViewModel = viewModel()
            MeasurementResultScreen(
                viewModel = measurementViewModel,
                onNavigateAgain = {
                    navController.navigate(Screen.NewMeasurement.route) {
                        popUpTo(Screen.MeasurementResult.route) { inclusive = true }
                    }
                },
                onNavigateHome = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Calibration.route) {
            val calibrationViewModel: CalibrationViewModel = viewModel()
            CalibrationScreen(
                viewModel = calibrationViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.MeasurementHistory.route) {
            val historyViewModel: HistoryViewModel = viewModel()
            MeasurementHistoryScreen(
                viewModel = historyViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.DeviceCapabilities.route) {
            val settingsViewModel: SettingsViewModel = viewModel()
            DeviceCapabilitiesScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.TestComparison.route) {
            val testViewModel: TestComparisonViewModel = viewModel()
            TestComparisonScreen(
                viewModel = testViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.SettingsDiagnostics.route) {
            val settingsViewModel: SettingsViewModel = viewModel()
            SettingsDiagnosticsScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
