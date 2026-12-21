package com.gaebriu.oiko

import com.gaebriu.oiko.ui.theme.BalanceShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceShapeTest {
    @Test fun everyShapeBuildsInsideTheUnitSquare() {
        for (shape in BalanceShape.entries) {
            val p = shape.polygon
            assertTrue("${shape.name} has no curves", p.cubics.isNotEmpty())
            val b = p.calculateBounds()
            val e = 1e-3f
            assertTrue("${shape.name} bounds $b", b[0] >= -e && b[1] >= -e && b[2] <= 1 + e && b[3] <= 1 + e)
        }
    }

    @Test fun storedKeysAreUniqueAndStable() {
        assertEquals(BalanceShape.entries.size, BalanceShape.entries.map { it.key }.toSet().size)
        assertEquals(BalanceShape.Flower, BalanceShape.of("flower"))
        assertEquals(BalanceShape.Circle, BalanceShape.of("unknown"))
        assertEquals(16, BalanceShape.choices.size)
    }
}
