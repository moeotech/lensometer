package com.example.models

enum class Eye(val label: String, val shortName: String) {
    RIGHT("Right Eye", "OD"),
    LEFT("Left Eye", "OS"),
    BOTH("Both Eyes", "OU")
}

enum class LensType(val displayName: String) {
    SINGLE_VISION("Single Vision"),
    BIFOCAL("Bifocal"),
    PROGRESSIVE("Progressive")
}

enum class MeasurementStatus {
    COMPLETED,
    UNCERTAIN,
    REJECTED
}
