import re

with open('/app/applet/app/src/main/java/com/example/vision/ComputerVisionEngine.kt', 'r') as f:
    content = f.read()

old_block = """            val minX = pts.minOf { it.first }
            val maxX = pts.maxOf { it.first }
            val spanPx = (maxX - minX).toDouble()
            val scaleMmPerPx = if (spanPx > 10.0) 80.0 / spanPx else 0.082"""

new_block = """            val minX = pts.minOf { it.first }
            val maxX = pts.maxOf { it.first }
            val spanPx = (maxX - minX).toDouble()
            val scaleMmPerPx = (8.0 * squareSizeMm) / spanPx"""

content = content.replace(old_block, new_block)

with open('/app/applet/app/src/main/java/com/example/vision/ComputerVisionEngine.kt', 'w') as f:
    f.write(content)

