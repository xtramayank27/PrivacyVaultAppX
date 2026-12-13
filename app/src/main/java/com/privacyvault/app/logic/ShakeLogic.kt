package com.privacyvault.app.logic

enum class ShakeSensitivity(val label: String, val threshold: Float, val spikes: Int) {
    LOW("Low (hard shake)", 3.0f, 4),
    MEDIUM("Medium", 2.3f, 3),
    HIGH("High (light shake)", 1.8f, 3);

    companion object {
        fun fromOrdinal(i: Int): ShakeSensitivity = values().getOrElse(i) { MEDIUM }
    }
}

/**
 * Pure shake-detection logic. Feed it the total acceleration in g (gravity included, ~1.0 at rest).
 * A "spike" is one excursion above the threshold; N spikes inside the time window = a shake.
 */
class ShakeLogic(var sensitivity: ShakeSensitivity = ShakeSensitivity.MEDIUM) {
    private var above = false
    private var spikes = 0
    private var windowStart = 0L
    private var lastSpike = 0L

    fun reset() {
        above = false
        spikes = 0
        windowStart = 0L
        lastSpike = 0L
    }

    /** Returns true when a shake gesture has just been completed. */
    fun onSample(gForce: Float, nowMs: Long): Boolean {
        val isAbove = gForce > sensitivity.threshold
        var shaken = false
        if (isAbove && !above && nowMs - lastSpike >= MIN_GAP_MS) {
            if (spikes == 0 || nowMs - windowStart > WINDOW_MS) {
                spikes = 0
                windowStart = nowMs
            }
            spikes++
            lastSpike = nowMs
            if (spikes >= sensitivity.spikes) {
                spikes = 0
                shaken = true
            }
        }
        above = isAbove
        return shaken
    }

    companion object {
        const val WINDOW_MS = 1500L
        const val MIN_GAP_MS = 100L
    }
}
