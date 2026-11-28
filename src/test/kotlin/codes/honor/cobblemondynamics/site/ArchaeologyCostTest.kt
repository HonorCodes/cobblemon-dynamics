package codes.honor.cobblemondynamics.site

import codes.honor.cobblemondynamics.id
import codes.honor.cobblemondynamics.stamina.Stamina
import codes.honor.cobblemondynamics.stamina.StaminaMath
import codes.honor.cobblemondynamics.stamina.WorkTraits
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** CD-ARC-07: the share of Work Stamina that one dig spends, with the machine-capped drain scale of the CD-PRG rows. */
class ArchaeologyCostTest {
    private fun scale(multiplier: Double = 1.0, majestic: Boolean = false, dark: Boolean = false, night: Boolean = false): Double =
        StaminaMath.drainScale(
            isMajestic = majestic,
            roleMultiplier = multiplier,
            machineCapped = true,
            hasDarkType = dark,
            isNight = night,
        )

    @Test
    fun `CD-ARC-07 a dig costs 75 percent at level 1, 50_25 percent at level 50 and 25 percent at level 100`() {
        assertEquals(0.75, SiteRules.digShare(1, scale()), 1e-9)
        // 0.75 - 0.50 x 49 / 99 = 199 / 396, which the row rounds to 0.5025 and ADR 0025 to 50.3%.
        assertEquals(199.0 / 396.0, SiteRules.digShare(50, scale()), 1e-9)
        assertEquals(0.5025, SiteRules.digShare(50, scale()), 5e-5)
        assertEquals(0.25, SiteRules.digShare(100, scale()), 1e-9)
    }

    @Test
    fun `CD-ARC-07 the trait multiplier divides the cost of a level-100 dig`() {
        assertEquals(0.125, SiteRules.digShare(100, scale(multiplier = 2.0)), 1e-9)
        assertEquals(0.25 / 2.3, SiteRules.digShare(100, scale(multiplier = 2.3)), 1e-9)
    }

    @Test
    fun `CD-ARC-07 Majestic and a Dark-type's night lower the cost`() {
        assertEquals(0.25 * StaminaMath.MAJESTIC_DRAIN_MULTIPLIER, SiteRules.digShare(100, scale(majestic = true)), 1e-9)
        assertEquals(0.75 * StaminaMath.NOCTURNAL_DRAIN_FACTOR, SiteRules.digShare(1, scale(dark = true, night = true)), 1e-9)
        assertEquals(0.75, SiteRules.digShare(1, scale(dark = true)), 1e-9)
    }

    @Test
    fun `CD-ARC-07 a level outside 1 to 100 costs as its nearest end`() {
        assertEquals(0.75, SiteRules.digShare(0, scale()), 1e-9)
        assertEquals(0.25, SiteRules.digShare(150, scale()), 1e-9)
    }

    /** The Digs per full bar column of ADR 0025: a full bar pays for whole digs only, because a dig never starts below its share. */
    @Test
    fun `CD-ARC-07 CD-ARC-08 a full bar pays for 1, 4 and 8 digs at level 1, level 100 and a level-100 legendary`() {
        fun digs(share: Double): Int {
            val stamina = Stamina()
            var n = 0
            while (!stamina.tired && SiteRules.mayStartDig(stamina.fraction, share)) {
                stamina.spend(share)
                n++
            }
            return n
        }
        assertEquals(1, digs(SiteRules.digShare(1, scale())))
        assertEquals(1, digs(SiteRules.digShare(50, scale())))
        assertEquals(4, digs(SiteRules.digShare(100, scale())))
        assertEquals(8, digs(SiteRules.digShare(100, scale(multiplier = 2.0))))
        assertEquals(9, digs(SiteRules.digShare(100, scale(multiplier = 2.3))))
    }

    /** The trait multiplier divides the cost instead of speeding the dig: the handler is no output or pace handler. */
    @Test
    fun `CD-ARC-07 the archaeology handler is no output or pace handler, so the multiplier does not speed the dig`() {
        assertFalse(WorkTraits.isOutputOrPace(id("archaeology")))
        assertTrue(WorkTraits.isOutputOrPace(id("harvester")), "the check misses an output handler")
    }
}
