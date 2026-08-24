import re
with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'r') as f:
    content = f.read()

# Replace unprotected calls
content = content.replace(
    'val pattern = visionEngine.detectReference(frame, _opticalSetup.value.squareSizeMm)',
    'val pattern = try { visionEngine.detectReference(frame, _opticalSetup.value.squareSizeMm) } catch(e: Exception) { null }'
)
content = content.replace(
    'val pattern = visionEngine.detectReference(lensFrame, _opticalSetup.value.squareSizeMm)',
    'val pattern = try { visionEngine.detectReference(lensFrame, _opticalSetup.value.squareSizeMm) } catch(e: Exception) { null }'
)

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'w') as f:
    f.write(content)

