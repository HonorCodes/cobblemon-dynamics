package codes.honor.cobblemondynamics.compat.jade

import codes.honor.cobblemondynamics.client.TextSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** CD-ARC-14: the Jade line of an Archaeological Site. */
class JadeLinesTest {
    @Test
    fun `CD-ARC-14 a ready site reads Ready`() {
        assertEquals(listOf(TextSpec.Key(JadeTooltipRules.SITE_READY)), JadeTooltipRules.siteLines(excavated = false, remainingTicks = 0))
        assertEquals(listOf(TextSpec.Key(JadeTooltipRules.SITE_READY)), JadeTooltipRules.siteLines(excavated = false, remainingTicks = 500))
    }

    @Test
    fun `CD-ARC-14 an excavated site reads the time until it is ready`() {
        assertEquals(
            listOf(TextSpec.Key(JadeTooltipRules.SITE_REGROWS, listOf("4:00:00"))),
            JadeTooltipRules.siteLines(excavated = true, remainingTicks = 288_000),
        )
        assertEquals(
            listOf(TextSpec.Key(JadeTooltipRules.SITE_REGROWS, listOf("2:30"))),
            JadeTooltipRules.siteLines(excavated = true, remainingTicks = 3_000),
        )
        assertEquals(
            listOf(TextSpec.Key(JadeTooltipRules.SITE_REGROWS, listOf("0:01"))),
            JadeTooltipRules.siteLines(excavated = true, remainingTicks = 1),
        )
    }

    /** An excavated site whose scheduled tick has not yet run, at or after its time, has no time left, so it reads Ready. */
    @Test
    fun `CD-ARC-14 an excavated site with no time left reads Ready`() {
        assertEquals(listOf(TextSpec.Key(JadeTooltipRules.SITE_READY)), JadeTooltipRules.siteLines(excavated = true, remainingTicks = 0))
    }
}
