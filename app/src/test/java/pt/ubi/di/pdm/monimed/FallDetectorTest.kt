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

    @Test
    fun `detects cushioned human fall with brief post-impact settle before stillness`() {
        val detector = FallDetector()
        // Soft body-cushioned dip (~6.0 m/s^2) followed by moderate impact (~20.5 m/s^2)
        assertFalse(detector.onAccelerometerSample(0.3f, 0.4f, 5.95f, 1_000L))
        assertFalse(detector.onAccelerometerSample(8.0f, 10.0f, 16.0f, 1_300L))
        // 2 brief settling twitches (>3.5 m/s^2 diff from 1G) stay within tolerance
        assertFalse(detector.onAccelerometerSample(0f, 0f, 13.8f, 1_850L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 5.5f, 1_900L))
        // Sustained stillness for >= 1.4s confirms fall
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 1_950L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 3_400L))
    }

    @Test
    fun `sustained user movement after impact cancels fall even after brief settle`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.3f, 0.4f, 5.95f, 1_000L))
        assertFalse(detector.onAccelerometerSample(8.0f, 10.0f, 16.0f, 1_300L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 1_850L))
        // 4 consecutive active motion samples reset detector to IDLE
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 1_950L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 2_000L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 2_050L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 2_100L))
        // Subsequent stillness should not fire without a new impact
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_150L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 4_000L))
    }
}
