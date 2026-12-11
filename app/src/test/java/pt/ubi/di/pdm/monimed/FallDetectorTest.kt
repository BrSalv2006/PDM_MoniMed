package pt.ubi.di.pdm.monimed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ubi.di.pdm.monimed.notifications.FallDetector

class FallDetectorTest {

    @Test
    fun `normal walking and handling never trigger fall detection`() {
        val detector = FallDetector()
        var t = 1_000L
        repeat(40) { idx ->
            val z = if (idx % 2 == 0) 11.5f else 8.4f
            assertFalse(detector.onAccelerometerSample(0.4f, 0.2f, z, t))
            t += 100L
        }
    }

    @Test
    fun `dropped phone picked up shortly after impact does not trigger fall`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.2f, 0.1f, 2.0f, 1_000L))
        assertFalse(detector.onAccelerometerSample(0.5f, 0.3f, 28.0f, 1_250L))
        // Pick-up motion during stillness window cancels detection
        assertFalse(detector.onAccelerometerSample(5.0f, 7.0f, 12.0f, 1_850L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 2_800L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 3_600L))
    }

    @Test
    fun `free fall plus high-G impact followed by stillness triggers once then respects cooldown`() {
        val detector = FallDetector()
        // Free-fall phase
        assertFalse(detector.onAccelerometerSample(0.2f, 0.2f, 2.1f, 1_000L))
        // Impact peak
        assertFalse(detector.onAccelerometerSample(12.0f, 18.0f, 18.0f, 1_300L))
        // Settle period (< 400ms after impact)
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 1_600L))
        // Stillness window samples (>= 400ms after impact)
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 1_900L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_500L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 3_250L))

        // Inside 30s cooldown window, another impact sequence does not trigger
        assertFalse(detector.onAccelerometerSample(0.2f, 0.2f, 2.0f, 10_000L))
        assertFalse(detector.onAccelerometerSample(12.0f, 18.0f, 18.0f, 10_200L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 10_900L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 12_500L))
    }
}
