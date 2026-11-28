package codes.honor.cobblemondynamics.site

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The pure rules of the site and the Archaeologist (ADR 0025): demand, rest first, regrowth, the theme order and the dig time. */
class ArchaeologyRulesTest {
    @Test
    fun `CD-ARC-05 only a ready site that the land claims allow has demand`() {
        assertTrue(SiteRules.hasDemand(excavated = false, claimAllows = true))
        assertFalse(SiteRules.hasDemand(excavated = true, claimAllows = true))
        assertFalse(SiteRules.hasDemand(excavated = false, claimAllows = false))
        assertFalse(SiteRules.hasDemand(excavated = true, claimAllows = false))
    }

    @Test
    fun `CD-ARC-08 a dig starts only with at least its share of Work Stamina`() {
        assertFalse(SiteRules.mayStartDig(fraction = 0.20, share = 0.25))
        assertFalse(SiteRules.mayStartDig(fraction = 0.2499, share = 0.25))
        assertTrue(SiteRules.mayStartDig(fraction = 0.25, share = 0.25))
        assertTrue(SiteRules.mayStartDig(fraction = 1.0, share = 0.75))
        assertFalse(SiteRules.mayStartDig(fraction = 0.0, share = 0.047))
    }

    /** One-tick steps leave a rounding error, as Work Stamina's own snap to 0 allows for, so a share equal to the fraction starts. */
    @Test
    fun `CD-ARC-08 a rounding error below the share still starts the dig`() {
        val fraction = 1.0 - 0.75
        assertTrue(SiteRules.mayStartDig(fraction - 1e-12, 0.25))
        assertFalse(SiteRules.mayStartDig(fraction - 1e-6, 0.25))
    }

    @Test
    fun `CD-ARC-09 the scheduled tick regrows the site at readyAt, and before it waits for the rest of the time`() {
        assertEquals(1L, SiteRules.rescheduleTicks(readyAt = 1_200, now = 1_199))
        assertEquals(1_100L, SiteRules.rescheduleTicks(readyAt = 1_200, now = 100))
        assertNull(SiteRules.rescheduleTicks(readyAt = 1_200, now = 1_200))
        assertNull(SiteRules.rescheduleTicks(readyAt = 1_200, now = 5_000))
    }

    @Test
    fun `CD-ARC-11 the broken item carries the ticks left, never fewer than 0`() {
        assertEquals(287_900L, SiteRules.remaining(readyAt = 288_000, now = 100))
        assertEquals(0L, SiteRules.remaining(readyAt = 288_000, now = 288_000))
        assertEquals(0L, SiteRules.remaining(readyAt = 288_000, now = 300_000))
    }

    @Test
    fun `CD-ARC-10 the theme order is frozen, ocean, desert, then default`() {
        assertEquals(SiteTheme.FROZEN, SiteRules.themeOf(frozen = true, ocean = true, desert = true))
        assertEquals(SiteTheme.FROZEN, SiteRules.themeOf(frozen = true, ocean = true, desert = false))
        assertEquals(SiteTheme.OCEAN, SiteRules.themeOf(frozen = false, ocean = true, desert = true))
        assertEquals(SiteTheme.DESERT, SiteRules.themeOf(frozen = false, ocean = false, desert = true))
        assertEquals(SiteTheme.DEFAULT, SiteRules.themeOf(frozen = false, ocean = false, desert = false))
        assertEquals(listOf("frozen", "ocean", "desert", "default"), SiteTheme.entries.map { it.path })
    }

    @Test
    fun `CD-ARC-06 a dig takes dig_ticks, 60 by default`() {
        assertEquals(60, SiteRules.digTicks(JsonObject()))
        assertEquals(100, SiteRules.digTicks(JsonParser.parseString("""{"dig_ticks": 100}""").asJsonObject))
        assertEquals(60, SiteRules.digTicks(JsonParser.parseString("""{"dig_ticks": "fast"}""").asJsonObject))
        assertEquals(1, SiteRules.digTicks(JsonParser.parseString("""{"dig_ticks": 0}""").asJsonObject))
    }

    @Test
    fun `CD-ARC-14 the time until a site is ready reads in hours, minutes and seconds, rounded up`() {
        assertEquals("4:00:00", SiteRules.formatTime(288_000))
        assertEquals("1:00", SiteRules.formatTime(1_200))
        assertEquals("1:00", SiteRules.formatTime(1_199))
        assertEquals("0:01", SiteRules.formatTime(1))
        assertEquals("0:00", SiteRules.formatTime(0))
        assertEquals("1:01:01", SiteRules.formatTime((3_661L) * 20))
        assertEquals("36:00:00", SiteRules.formatTime(2_592_000))
    }
}
