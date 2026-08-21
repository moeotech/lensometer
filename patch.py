import re

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'r') as f:
    content = f.read()

# Add rememberCoroutineScope
content = content.replace(
    "val cameraManager = remember { com.example.camera.CameraXManager(context, lifecycleOwner) }",
    "val cameraManager = remember { com.example.camera.CameraXManager(context, lifecycleOwner) }\n    val coroutineScope = rememberCoroutineScope()"
)

# Fix run10xBaseline
baseline_old = """onClick = { 
                            // Quick synchronous capture of 10 frames from cameraManager
                            val frames = mutableListOf<com.example.models.ImageFrame>()
                            for(i in 0 until 10) {
                                val f = cameraManager.latestFrame
                                if(f != null) frames.add(f)
                            }
                            viewModel.run10xBaseline(frames) 
                        }"""
baseline_new = """onClick = { 
                            coroutineScope.launch {
                                val frames = mutableListOf<com.example.models.ImageFrame>()
                                var lastTs = 0L
                                for(i in 0 until 10) {
                                    val f = cameraManager.awaitNextFrame(lastTs)
                                    if(f != null) {
                                        frames.add(f)
                                        lastTs = f.timestamp
                                    } else break
                                }
                                viewModel.run10xBaseline(frames)
                            }
                        }"""
content = content.replace(baseline_old, baseline_new)

# Fix run10xRepeatabilityExperiment
repeat_old = """onClick = { 
                            val frames = mutableListOf<com.example.models.ImageFrame>()
                            for(i in 0 until 10) {
                                val f = cameraManager.latestFrame
                                if(f != null) frames.add(f)
                            }
                            viewModel.run10xRepeatabilityExperiment(frames)
                        }"""
repeat_new = """onClick = { 
                            coroutineScope.launch {
                                val frames = mutableListOf<com.example.models.ImageFrame>()
                                var lastTs = 0L
                                for(i in 0 until 10) {
                                    val f = cameraManager.awaitNextFrame(lastTs)
                                    if(f != null) {
                                        frames.add(f)
                                        lastTs = f.timestamp
                                    } else break
                                }
                                viewModel.run10xRepeatabilityExperiment(frames)
                            }
                        }"""
content = content.replace(repeat_old, repeat_new)

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'w') as f:
    f.write(content)
