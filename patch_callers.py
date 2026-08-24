import re

# ViewModels.kt
with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'val pattern = try { visionEngine.detectReference(frame) } catch (e: Exception) { null }',
    'val pattern = try { visionEngine.detectReference(frame, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }'
)

content = content.replace(
    'val pattern = visionEngine.detectReference(frame)',
    'val pattern = visionEngine.detectReference(frame, _opticalSetup.value.squareSizeMm)'
)

content = content.replace(
    'val pattern = visionEngine.detectReference(lensFrame)',
    'val pattern = visionEngine.detectReference(lensFrame, _opticalSetup.value.squareSizeMm)'
)

content = content.replace(
    'visionEngine.detectReference(it)',
    'visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm)'
)

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'w') as f:
    f.write(content)

# CalibratedOpticalEngine.kt
with open('/app/applet/app/src/main/java/com/example/optical/CalibratedOpticalEngine.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'val refPattern = visionEngine.detectReference(reference)',
    'val refPattern = visionEngine.detectReference(reference, setup.squareSizeMm)'
)

with open('/app/applet/app/src/main/java/com/example/optical/CalibratedOpticalEngine.kt', 'w') as f:
    f.write(content)
