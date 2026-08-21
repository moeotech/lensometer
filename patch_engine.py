import re

with open('/app/applet/app/src/main/java/com/example/optical/DisplacementExperimentEngine.kt', 'r') as f:
    content = f.read()

content = re.sub(r'val now = System\.currentTimeMillis\(\)\n', '', content)
content = re.sub(r'referenceFrameTimestamp = now.*', 'referenceFrameTimestamp = referenceFrame.timestamp,', content)
content = re.sub(r'lensFrameTimestamp = now', 'lensFrameTimestamp = lensFrame.timestamp', content)

with open('/app/applet/app/src/main/java/com/example/optical/DisplacementExperimentEngine.kt', 'w') as f:
    f.write(content)
