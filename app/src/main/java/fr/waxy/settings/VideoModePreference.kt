package fr.waxy.settings

internal val VALID_VIDEO_MODES = setOf("Fit", "Fill", "Zoom", "16:9", "4:3")

internal fun validatedVideoMode(value: String?): String =
    value?.takeIf { it in VALID_VIDEO_MODES } ?: "Fill"
