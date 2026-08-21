import re

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'r') as f:
    content = f.read()

content = content.replace(
    "baselineMean = baselineSummary?.meanDisplacementPx ?: 0.50,",
    "baselineMean = baselineSummary?.meanDisplacementPx,"
)

content = content.replace(
    "baselineMean: Double = 0.50,",
    "baselineMean: Double? = null,"
)

with open('/app/applet/app/src/main/java/com/example/ui/screens/DisplacementExperimentScreens.kt', 'w') as f:
    f.write(content)
