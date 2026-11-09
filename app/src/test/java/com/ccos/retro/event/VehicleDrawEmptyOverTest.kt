package com.ccos.retro.event

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * vc161 regression: after stage sep, assembled-path hulls with baked tank colour
 * (cz12 / cz6a / h3) must charcoal-over emptied bands. Canvas is hard to unit-test;
 * this locks the masking decision Ada's DIAGNOSIS.md requires.
 */
class VehicleDrawEmptyOverTest {

    @Test
    fun cz12Cz6aH3NeedAssembledEmptyOver() {
        for (id in listOf("cz12", "cz6a", "h3")) {
            assertTrue("$id must charcoal-over after assembled hull", AssembledEmptyOver.needsAssembledEmptyOver(id))
        }
    }

    @Test
    fun f9NeverAssembledSoNoAssembledEmptyOverFleet() {
        assertFalse(AssembledEmptyOver.needsAssembledEmptyOver("f9"))
    }

    @Test
    fun boosterPartAfterSepMasksOnlyStage1() {
        // Ada: pass separated=true on booster so only s1 masks hit destB.
        val (s1, s2) = AssembledEmptyOver.emptyOverMaskStages(stage = 1, separated = true)
        assertTrue(s1)
        assertFalse(s2)
    }

    @Test
    fun upperPartAfterSepMasksOnlyStage2() {
        val (s1, s2) = AssembledEmptyOver.emptyOverMaskStages(stage = 2, separated = true)
        assertFalse(s1)
        assertTrue(s2)
    }

    @Test
    fun preSepContinuousStillMasksBothOnStage1() {
        // Existing stamp-99 continuous path: stage 1 + !separated paints s1 and s2.
        val (s1, s2) = AssembledEmptyOver.emptyOverMaskStages(stage = 1, separated = false)
        assertTrue(s1)
        assertTrue(s2)
    }

    @Test
    fun emptyStagesGetFullCharcoalBand() {
        assertEquals(1f, AssembledEmptyOver.emptyBandFraction(0f), 0.0001f)
        assertEquals(0f, AssembledEmptyOver.emptyBandFraction(1f), 0.0001f)
        assertEquals(0.5f, AssembledEmptyOver.emptyBandFraction(0.5f), 0.0001f)
    }

    @Test
    fun assembledPostSepFleetMatchesDrawGate() {
        // Must stay in sync with drawAssembledParts pre-sep return-null list.
        for (id in listOf(
            "cz12", "cz2d", "kz11", "cz8a", "cz6a", "sr75", "nuri", "h3",
            "zq3", "gravity1", "kinetica1", "pallas1", "electron", "fh"
        )) {
            assertTrue(id, AssembledEmptyOver.needsAssembledEmptyOver(id))
        }
    }
}
