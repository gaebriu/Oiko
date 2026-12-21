package com.gaebriu.oiko

import com.gaebriu.oiko.widget.RingMath
import com.gaebriu.oiko.widget.WidgetMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetMathTest {
    @Test fun aWideWidgetShowsFourBalancesOnlyWhereTheyFit() {
        assertEquals(1, WidgetMath.rows(110f, 1f))
        assertEquals(3, WidgetMath.rows(156f, 1f))
        assertEquals(4, WidgetMath.rows(184f, 1f))
        assertEquals(4, WidgetMath.rows(400f, 1f))
    }

    @Test fun aLargerFontShowsFewerBalancesAndNeverNone() {
        assertEquals(2, WidgetMath.rows(184f, 2f))
        assertEquals(1, WidgetMath.rows(110f, 2f))
    }

    @Test fun anAmountTakesTheLargestSizeThatFits() {
        val width: (Int) -> Float = { it * 5f }
        assertEquals(20, WidgetMath.fit(100f, listOf(32, 20, 12), width))
        assertEquals(32, WidgetMath.fit(160f, listOf(32, 20, 12), width))
    }

    @Test fun anAmountThatNeverFitsTakesTheSmallestSize() = assertEquals(12, WidgetMath.fit(10f, listOf(32, 20, 12)) { it * 5f })
}

class RingMathTest {
    private val ring = RingMath(size = 96f, stroke = 8f, gap = 8f, amplitude = 3f, wavelength = 28f)

    @Test fun halfWayTheWaveTakesHalfTheRingAndTheTrackTheRestMinusTheGaps() {
        val wave = ring.wave(0.5f)!!
        val track = ring.track(0.5f)!!
        assertEquals(0f, wave.start, 0.001f)
        assertEquals(180f, wave.end, 0.001f)
        assertEquals("same gap at both ends", track.start - wave.end, 360f - track.end, 0.001f)
        assertTrue(track.start > wave.end)
    }

    @Test fun anEmptyGoalHasNoWaveAndAFullTrack() {
        assertNull(ring.wave(0f))
        assertEquals(360f, ring.track(0f)!!.let { it.end - it.start }, 0.001f)
    }

    @Test fun almostFullLeavesNoRoomForTheTrackAndTheWaveStillDoesNotClose() {
        assertNull(ring.track(0.99f))
        assertTrue(ring.wave(0.999f)!!.end < 360f)
    }

    @Test fun theWaveStaysInsideTheImageAndMeetsItself() {
        for (degree in 0..360) {
            val radius = ring.radius(degree.toFloat())
            assertTrue("radius $radius at $degree", radius + 4f <= 48f && radius > 30f)
        }
        assertEquals(ring.radius(0f), ring.radius(360f), 0.001f)
    }
}
