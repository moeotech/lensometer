import re

with open('/app/applet/app/src/test/java/com/example/calibration/DisplacementExperimentUnitTest.kt', 'r') as f:
    content = f.read()

content = content.replace("result.opticalSetup.referenceFrameTimestamp", "result.referenceFrameTimestamp")
content = content.replace("result.opticalSetup.lensFrameTimestamp", "result.lensFrameTimestamp")
content = content.replace("result.opticalSetup.source", "result.source")

with open('/app/applet/app/src/test/java/com/example/calibration/DisplacementExperimentUnitTest.kt', 'w') as f:
    f.write(content)
