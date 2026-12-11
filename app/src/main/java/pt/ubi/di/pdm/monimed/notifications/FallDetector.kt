package pt.ubi.di.pdm.monimed.notifications

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure accelerometer fall-detection state machine calibrated for real-world body falls:
 * weightlessness/drop dip (or sharp impact peak), cushioned impact spike, and brief post-impact stillness
 * tolerant of minor body settling before cancelling only on sustained motion.
 */
class FallDetector(
    private val freeFallThresholdMs2: Float = 4.9f,
    private val impactThresholdMs2: Float = 22.5f,
    private val directImpactThresholdMs2: Float = 30.0f,
    private val freeFallWindowMs: Long = 700L,
    private val settleDurationMs: Long = 550L,
    private val stillnessDurationMs: Long = 1_800L,
    private val stillnessToleranceMs2: Float = 2.8f,
    private val maxActiveMotionSamples: Int = 2,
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
    private var stillnessStartedMs = 0L
    private var cooldownUntilMs = Long.MIN_VALUE
    private var stillnessSamples = 0
    private var activeMotionSamples = 0

    fun reset() {
        phase = Phase.IDLE
        freeFallStartedMs = 0L
        impactTimestampMs = 0L
        stillnessStartedMs = 0L
        cooldownUntilMs = Long.MIN_VALUE
        stillnessSamples = 0
        activeMotionSamples = 0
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
                    activeMotionSamples++
                    stillnessStartedMs = 0L
                    stillnessSamples = 0
                    if (activeMotionSamples > maxActiveMotionSamples) {
                        phase = Phase.IDLE
                    }
                    return false
                }
                if (stillnessStartedMs == 0L) {
                    stillnessStartedMs = timestampMs
                }
                stillnessSamples++
                if (timestampMs - stillnessStartedMs >= stillnessDurationMs && stillnessSamples >= 2) {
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
        stillnessStartedMs = 0L
        stillnessSamples = 0
        activeMotionSamples = 0
    }

    private companion object {
        const val GRAVITY_MS2 = 9.81f
    }
}
