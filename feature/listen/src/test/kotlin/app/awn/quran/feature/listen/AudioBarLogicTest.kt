package app.awn.quran.feature.listen

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioBarLogicTest {

    @Test
    fun speedButtonStepsUpThroughItsChoicesAndWrapsToTheSlowest() {
        assertEquals(1f, nextSpeed(0.75f))
        assertEquals(1.25f, nextSpeed(1f))
        assertEquals(1.5f, nextSpeed(1.25f))
        assertEquals(0.75f, nextSpeed(1.5f))
    }

    @Test
    fun speedButtonGoesToTheNextChoiceAboveASpeedBetweenThem() {
        // The panel slider moves in 0.05 steps, so the bar can start at 0.85 or 1.4.
        assertEquals(1f, nextSpeed(0.85f))
        assertEquals(1.5f, nextSpeed(1.4f))
    }
}
