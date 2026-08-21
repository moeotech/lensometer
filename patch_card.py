import re

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'r') as f:
    content = f.read()

content = content.replace(
    "val signalToBaseline = if (baselineMean > 0.001) res.meanMagnitude / baselineMean else res.meanMagnitude",
    "val signalToBaseline = if (baselineMean != null && baselineMean > 0.001) res.meanMagnitude / baselineMean else 0.0"
)

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'w') as f:
    f.write(content)
