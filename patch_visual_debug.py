import re

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'r') as f:
    content = f.read()

# Add VisualDebugScreen to the end
visual_debug_code = """
@Composable
fun VisualDebugScreen(
    viewModel: DisplacementExperimentViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { com.example.camera.CameraXManager(context, lifecycleOwner) }
    
    val liveState by viewModel.liveState.collectAsState()
    val expResult by viewModel.experimentResult.collectAsState()
    
    DisposableEffect(Unit) {
        cameraManager.start()
        viewModel.startLiveAnalysis(cameraManager)
        onDispose {
            viewModel.stopLiveAnalysis()
            cameraManager.stop()
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(title = "Visual Debug", onNavigateBack = onNavigateBack)
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            AndroidView(
                factory = { ctx ->
                    androidx.camera.view.PreviewView(ctx).apply {
                        scaleType = androidx.camera.view.PreviewView.ScaleType.FIT_CENTER
                        implementationMode = androidx.camera.view.PreviewView.ImplementationMode.COMPATIBLE
                        cameraManager.bindPreview(surfaceProvider)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasWidth = size.width
                val canvasHeight = size.height
                val frameW = 640f
                val frameH = 480f
                val scaleX = canvasWidth / frameW
                val scaleY = canvasHeight / frameH
                
                // Draw current live reference points
                liveState.referencePoints.forEach { pt ->
                    drawCircle(
                        color = TechBlue,
                        radius = 4f,
                        center = androidx.compose.ui.geometry.Offset(pt.first * scaleX, pt.second * scaleY)
                    )
                }
                
                // Draw displacement vectors if available
                expResult?.field?.vectors?.forEach { vec ->
                    val start = androidx.compose.ui.geometry.Offset(vec.refX * scaleX, vec.refY * scaleY)
                    val end = androidx.compose.ui.geometry.Offset(vec.obsX * scaleX, vec.obsY * scaleY)
                    drawCircle(color = PrecisionGreen, radius = 5f, center = start)
                    drawCircle(color = ErrorRed, radius = 5f, center = end)
                    drawLine(
                        color = Color(0xFF00B0FF),
                        start = start,
                        end = end,
                        strokeWidth = 2f
                    )
                }
            }
        }
    }
}
"""

if "fun VisualDebugScreen" not in content:
    content += visual_debug_code

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'w') as f:
    f.write(content)

