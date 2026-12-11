package pt.ubi.di.pdm.monimed.notifications

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure accelerometer fall-detection state machine using three sequential criteria:
 * free-fall (or strong shock), high-G impact peak, and brief post-impact stillness.
 */
class FallDetector(
    private val freeFallThresholdMs2: Float = 4.2f,
    private val impactThresholdMs2: Float = 24.5f,
    private val directImpactThresholdMs2: Float = 29.5f,
    private val freeFallWindowMs: Long = 700L,
    private val settleDurationMs: Long = 400L,
    private val stillnessDurationMs: Long = 1_500L,
    private val stillnessToleranceMs2: Float = 3.0f,
    private val cooldownMs: Long = 30_000L
) {
    private enum class Phase {
        IDLE,
        FREE_FALL,
        MONITORING_STILLNESS
    }

    private var phase = Phase.IDLE
    private var freeFallStartedMs = 0L
    private var impactTimestampMs = 0L
    private var cooldownUntilMs = Long.MIN_VALUE
    private var stillnessSamples = 0

    fun reset() {
        phase = Phase.IDLE
        freeFallStartedMs = 0L
        impactTimestampMs = 0L
        cooldownUntilMs = Long.MIN_VALUE
        stillnessSamples = 0
    }

    /**
     * Feeds an accelerometer sample `(x, y, z)` in m/s² with monotonic event time in milliseconds.
     * Returns `true` exactly once when a fall is confirmed and enters cooldown.
     */
    fun onAccelerometerSample(x: Float, y: Float, z: Float, timestampMs: Long): Boolean {
        if (timestampMs < cooldownUntilMs) return false

        val magnitude = sqrt(x * x + y * y + z * z)
        return when (phase) {
            Phase.IDLE -> {
                when {
                    magnitude <= freeFallThresholdMs2 -> {
                        phase = Phase.FREE_FALL
                        freeFallStartedMs = timestampMs
                    }
                    magnitude >= directImpactThresholdMs2 -> {
                        enterStillnessMonitoring(timestampMs)
                    }
                }
                false
            }

            Phase.FREE_FALL -> {
                when {
                    timestampMs - freeFallStartedMs > freeFallWindowMs -> {
                        phase = Phase.IDLE
                        false
                    }
                    magnitude >= impactThresholdMs2 -> {
                        enterStillnessMonitoring(timestampMs)
                        false
                    }
                    else -> false
                }
            }

            Phase.MONITORING_STILLNESS -> {
                val elapsedSinceImpact = timestampMs - impactTimestampMs
                if (elapsedSinceImpact < settleDurationMs) {
                    return false
                }
                if (abs(magnitude - GRAVITY_MS2) > stillnessToleranceMs2) {
                    phase = Phase.IDLE
                    return false
                }
                stillnessSamples++
                if (elapsedSinceImpact >= settleDurationMs + stillnessDurationMs && stillnessSamples >= 2) {
                    phase = Phase.IDLE
                    cooldownUntilMs = timestampMs + cooldownMs
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun enterStillnessMonitoring(timestampMs: Long) {
        phase = Phase.MONITORING_STILLNESS
        impactTimestampMs = timestampMs
        stillnessSamples = 0
    }

    private companion object {
        const val GRAVITY_MS2 = 9.81f
    }
}
