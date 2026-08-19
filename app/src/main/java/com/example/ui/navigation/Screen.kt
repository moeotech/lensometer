package com.example.ui.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Home : Screen("home")
    object NewMeasurement : Screen("new_measurement")
    object CameraMeasurement : Screen("camera_measurement")
    object MeasurementResult : Screen("measurement_result")
    object DisplacementExperiment : Screen("displacement_experiment")
    object VisualDebug : Screen("visual_debug")
    object Calibration : Screen("calibration")
    object MeasurementHistory : Screen("measurement_history")
    object DeviceCapabilities : Screen("device_capabilities")
    object TestComparison : Screen("test_comparison")
    object SettingsDiagnostics : Screen("settings_diagnostics")
}
