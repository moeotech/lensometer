package com.example.models

enum class Eye(val label: String, val shortName: String) {
    RIGHT("Right Eye", "OD"),
    LEFT("Left Eye", "OS"),
    BOTH("Both Eyes", "OU")
}

typealias EyeSelection = Eye

enum class LensType(val displayName: String) {
    SINGLE_VISION("Single Vision"),
    BIFOCAL("Bifocal"),
    PROGRESSIVE("Progressive PAL"),
    UNKNOWN("Unknown")
}

enum class MeasurementStatus {
    SUCCESS,
    WARNING_ALIGNMENT,
    WARNING_LIGHTING,
    ERROR_NO_LENS,
    ERROR_BLUR,
    ERROR_UNRESOLVED_PATTERN,
    COMPLETED,
    UNCERTAIN,
    REJECTED
}
