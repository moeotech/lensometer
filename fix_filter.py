import re
with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm)',
    '(try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch(e: Exception) { null })'
)

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'w') as f:
    f.write(content)

with open('/app/applet/app/src/main/java/com/example/optical/CalibratedOpticalEngine.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'val refPattern = visionEngine.detectReference(reference, setup.squareSizeMm)',
    'val refPattern = try { visionEngine.detectReference(reference, setup.squareSizeMm) } catch(e: Exception) { null }'
)

with open('/app/applet/app/src/main/java/com/example/optical/CalibratedOpticalEngine.kt', 'w') as f:
    f.write(content)
