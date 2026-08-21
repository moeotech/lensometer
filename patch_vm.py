import re

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'r') as f:
    content = f.read()

content = re.sub(
    r'val baselineMean = _baselineSummary\.value\?\.meanDisplacementPx \?\: 0\.50',
    'val baseline = _baselineSummary.value\n            if (baseline == null) {\n                _statusMessage.value = "BASELINE_REQUIRED"\n                _isRunning.value = false\n                return@launch\n            }\n            val baselineMean = baseline.meanDisplacementPx',
    content
)

with open('/app/applet/app/src/main/java/com/example/ui/viewmodels/ViewModels.kt', 'w') as f:
    f.write(content)
