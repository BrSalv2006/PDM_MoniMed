package pt.ubi.di.pdm.monimed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ubi.di.pdm.monimed.notifications.FallDetector

class FallDetectorTest {

    @Test
    fun `normal walking acceleration does not trigger fall`() {
        val detector = FallDetector()
        val samples = listOf(
            0L to 9.8f, 100L to 11.4f, 200L to 8.3f, 300L to 12.1f,
            400L to 9.5f, 500L to 10.6f, 600L to 9.8f, 1_500L to 9.81f, 3_000L to 9.81f
        )
        for ((first, second) in samples) {
            assertFalse(detector.onAccelerometerSample(0.4f, 0.2f, second, first))
        }
    }

    @Test
    fun `dropped phone picked up shortly after impact does not trigger fall`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.2f, 0.1f, 2.0f, 1_000L))
        assertFalse(detector.onAccelerometerSample(0.5f, 0.3f, 28.0f, 1_250L))
        assertFalse(detector.onAccelerometerSample(5.0f, 7.0f, 12.0f, 1_850L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 2_800L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 3_600L))
    }

    @Test
    fun `firm desk drop or light wrist flick does not trigger false positive`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0f, 0f, 6.0f, 1_000L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 20.0f, 1_250L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 1_900L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 4_000L))

        assertFalse(detector.onAccelerometerSample(0f, 0f, 26.5f, 10_000L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 10_600L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 13_000L))
    }

    @Test
    fun `free fall plus high-G impact followed by stillness triggers once then respects cooldown`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.2f, 0.2f, 2.1f, 1_000L))
        assertFalse(detector.onAccelerometerSample(12.0f, 18.0f, 18.0f, 1_300L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 9.81f, 1_650L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 1_900L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_700L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 3_750L))

        assertFalse(detector.onAccelerometerSample(0.2f, 0.2f, 2.0f, 10_000L))
        assertFalse(detector.onAccelerometerSample(12.0f, 18.0f, 18.0f, 10_200L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 10_900L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 13_500L))
    }

    @Test
    fun `detects body-cushioned fall with brief post-impact settle before stillness`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.3f, 0.4f, 4.7f, 1_000L))
        assertFalse(detector.onAccelerometerSample(8.0f, 10.0f, 19.2f, 1_300L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 13.8f, 1_900L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 5.5f, 1_950L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_000L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 3_850L))
    }

    @Test
    fun `sustained user movement after impact cancels fall even after brief settle`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.3f, 0.4f, 4.7f, 1_000L))
        assertFalse(detector.onAccelerometerSample(8.0f, 10.0f, 19.2f, 1_300L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 1_900L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 2_000L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 2_050L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 15.0f, 2_100L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_150L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 5_000L))
    }

    @Test
    fun `direct high-G impact without prior free fall triggers once and detects again after cooldown`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0f, 0f, 31.0f, 1_000L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 1_650L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 3_600L))

        assertFalse(detector.onAccelerometerSample(0.2f, 0.2f, 2.0f, 35_000L))
        assertFalse(detector.onAccelerometerSample(12.0f, 18.0f, 18.0f, 35_250L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 35_900L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 37_800L))
    }

    @Test
    fun `expired free-fall window longer than 700ms does not trigger on moderate cushioned impact`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0.2f, 0.2f, 3.0f, 1_000L))
        assertFalse(detector.onAccelerometerSample(0f, 0f, 23.0f, 1_800L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_500L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 5_000L))
    }

    @Test
    fun `fall detection works when starting at timestamp zero`() {
        val detector = FallDetector()
        assertFalse(detector.onAccelerometerSample(0f, 0f, 31.0f, 0L))
        assertFalse(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 650L))
        assertTrue(detector.onAccelerometerSample(0.1f, 0.1f, 9.81f, 2_600L))
    }
}
