package com.nuvio.tv.ui.screens.player

import kotlin.math.floor

/**
 * Pure rules for the IntroDB timestamp-submission flow.
 * Ported from NuvioMobile's SubmitIntroDialog helpers, TV-adapted availability rule
 * (series only, IntroDbSettingsDataStore enabled + API key set + resolved context).
 */

/** Formats a position in seconds as the MM:SS string the dialog fields show. */
internal fun formatSecondsToMMSS(seconds: Double): String {
    val mins = floor(seconds / 60).toInt()
    val secs = floor(seconds % 60).toInt()
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

/**
 * Parses a dialog time field back into seconds. Accepts "MM:SS", "MM.SS" or a plain
 * number of seconds; returns null for blank or unparseable input. Minutes are not
 * capped, seconds must be 0..59 in a separated value (mobile parity).
 */
internal fun parseTimeToSeconds(input: String): Double? {
    if (input.isBlank()) return null
    val separator = when {
        input.contains(':') -> ":"
        input.contains('.') -> "."
        else -> null
    }
    if (separator != null) {
        val parts = input.split(separator)
        if (parts.size == 2) {
            val mins = parts[0].toIntOrNull() ?: return null
            val secs = parts[1].toIntOrNull() ?: return null
            if (secs in 0..59) return (mins * 60 + secs).toDouble()
        }
    }
    return input.toDoubleOrNull()
}

/**
 * Adds [deltaSec] to a dialog time field and formats the result back as MM:SS,
 * clamped at 0:00 (never negative). Returns null — a no-op for the caller — when
 * the field doesn't parse.
 */
internal fun nudgeTimeValue(value: String, deltaSec: Int): String? {
    val seconds = parseTimeToSeconds(value) ?: return null
    return formatSecondsToMMSS((seconds + deltaSec).coerceAtLeast(0.0))
}

/** Whether the submit-intro trigger may show for the current item and settings. */
internal fun submitIntroAvailable(
    contentType: String?,
    season: Int?,
    episode: Int?,
    submitEnabled: Boolean,
    apiKey: String,
    context: SubmitIntroContext?
): Boolean =
    contentType.equals("series", ignoreCase = true) &&
        season != null &&
        episode != null &&
        submitEnabled &&
        apiKey.isNotBlank() &&
        context != null
