import re

with open('/app/applet/app/src/main/java/com/example/ui/navigation/NavGraph.kt', 'r') as f:
    content = f.read()

# Add composable(Screen.VisualDebug.route) { ... } before composable(Screen.NewMeasurement.route)
visual_debug = """
        composable(Screen.VisualDebug.route) {
            val expViewModel: DisplacementExperimentViewModel = viewModel()
            VisualDebugScreen(
                viewModel = expViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
"""

content = content.replace(
    '        composable(Screen.NewMeasurement.route) {',
    visual_debug + '\n        composable(Screen.NewMeasurement.route) {'
)

with open('/app/applet/app/src/main/java/com/example/ui/navigation/NavGraph.kt', 'w') as f:
    f.write(content)
