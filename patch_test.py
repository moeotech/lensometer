import re
with open('/app/applet/app/src/test/java/com/example/calibration/DisplacementExperimentUnitTest.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'visionEngine.detectReference(blackFrame)',
    'visionEngine.detectReference(blackFrame, 10.0)'
)

with open('/app/applet/app/src/test/java/com/example/calibration/DisplacementExperimentUnitTest.kt', 'w') as f:
    f.write(content)
