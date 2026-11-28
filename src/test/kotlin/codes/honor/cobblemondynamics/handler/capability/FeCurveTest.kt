package codes.honor.cobblemondynamics.handler.capability

import codes.honor.cobblemondynamics.role.BuiltInRoles
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FeCurveTest {
    private fun fe(l: Int, rare: Boolean = false) = FeCurve.fePerTick(l, rare, 10, 5_000, 2.0)

    private val defaults: GeneratorParams by lazy { GeneratorParams.of(BuiltInRoles.parse("generator").params) }

    private fun params(max: Int): GeneratorParams = GeneratorParams.of(
        JsonParser.parseString(
            """{ "base_fe_per_tick": 10, "max_fe_per_tick": $max, "rare_multiplier": 2.0, "rare_labels": ["legendary", "mythical"] }""",
        ).asJsonObject,
    )

    @Test
    fun `CD-GEN-02 the 2_0 single curve of a file with no knee hits 10, 45, 217, 1041 and 5000`() =
        assertEquals(listOf(10, 45, 217, 1_041, 5_000), listOf(1, 25, 50, 75, 100).map { fe(it) })

    @Test
    fun `CD-GEN-02 the default knee curve hits 1, 3, 10, 31, 114, 1,535, 5,637 and 20,700`() = assertEquals(
        listOf(1, 3, 10, 31, 114, 1_535, 5_637, 20_700),
        listOf(1, 25, 50, 75, 80, 90, 95, 100).map { defaults.fePerTick(it, emptySet()) },
    )

    @Test
    fun `CD-GEN-02 the ADR 0026 table gives 418 at Lv85`() = assertEquals(418, defaults.fePerTick(85, emptySet()))

    /** g(50) = 31^(49 ÷ 74) = 9.72, so round(2 × 9.72) = 19. Rounding first would give 2 × 10 = 20 (CD-PRG-08). */
    @Test
    fun `CD-GEN-02 a legendary Lv50 gives 19 and a legendary Lv100 gives 41,400, rounding once`() {
        assertEquals(19, defaults.fePerTick(50, setOf("legendary")))
        assertEquals(41_400, defaults.fePerTick(100, setOf("legendary")))
        assertEquals(19, defaults.fePerTick(50, 2.0))
        assertEquals(41_400, defaults.fePerTick(100, 2.0))
    }

    @Test
    fun `CD-GEN-02 a role file with base 10, max 5000 and no knee gives 217 at Lv50`() {
        val legacy = params(max = 5_000)
        assertEquals(null, legacy.kneeLevel)
        assertEquals(217, legacy.fePerTick(50, emptySet()))
        assertEquals(5_000, legacy.fePerTick(100, emptySet()))
    }

    /** 113.77 × 1.25 = 142.2, where rounding first would give 114 × 1.25 = 142.5 and then 143 (CD-PRG-08). */
    @Test
    fun `CD-GEN-02 the knee curve rounds once after the multiplier`() = assertEquals(142, defaults.fePerTick(80, 1.25))

    @Test
    fun `CD-GEN-02 legendary doubles before rounding`() {
        assertEquals(433, fe(50, true))
        assertEquals(10_000, fe(100, true))
    }

    @Test
    fun `CD-GEN-03 ultra_beast and paradox are not rare`() {
        assertFalse(FeCurve.isRare(setOf("ultra_beast"), setOf("legendary", "mythical")))
        assertFalse(FeCurve.isRare(setOf("paradox"), setOf("legendary", "mythical")))
        assertTrue(FeCurve.isRare(setOf("mythical"), setOf("legendary", "mythical")))
    }

    /** Cobblemon compares labels without case (`Pokemon.hasLabels`). */
    @Test
    fun `CD-GEN-03 labels match without case`() {
        assertTrue(FeCurve.isRare(setOf("Legendary"), setOf("legendary")))
        assertTrue(FeCurve.isRare(setOf("mythical"), setOf("MYTHICAL")))
    }

    @Test
    fun `CD-GEN-03 a Lv100 ultra beast and a Lv100 paradox Pokemon each give 20,700 FE per tick with the default file`() {
        assertEquals(20_700, defaults.fePerTick(100, setOf("ultra_beast", "gen7")))
        assertEquals(20_700, defaults.fePerTick(100, setOf("paradox", "gen9")))
        assertEquals(41_400, defaults.fePerTick(100, setOf("legendary", "gen1")))
        assertEquals(19, defaults.fePerTick(50, setOf("mythical")))
    }

    @Test
    fun `CD-GEN-02 the default Generator file holds 1, 75, 31, 20,700, 2 and the labels legendary and mythical`() {
        assertEquals(GeneratorParams(1, 20_700, 2.0, setOf("legendary", "mythical"), kneeLevel = 75, kneeFePerTick = 31), defaults)
        assertEquals(GeneratorParams.DEFAULT, defaults)
    }

    @Test
    fun `CD-CFG-03 a level-100 rate of 2,500 gives a Lv100 Generator 2,500 FE per tick`() =
        assertEquals(2_500, params(max = 2_500).fePerTick(100, emptySet()))

    @Test
    fun `CD-CFG-13 a level-100 rate of 20,000 gives a Lv100 legendary 40,000 FE per tick`() =
        assertEquals(40_000, params(max = 20_000).fePerTick(100, setOf("legendary")))

    /** The level-100 rate stays the most a worker gives when a server raises Cobblemon's level cap (CD-BAL-01). */
    @Test
    fun `a level outside 1 to 100 takes the rate of the nearest end of the curve`() {
        assertEquals(10, fe(0))
        assertEquals(5_000, fe(150))
        assertEquals(10_000, fe(1_000, true))
    }

    @Test
    fun `a rate too large for an int offers the largest int`() =
        assertEquals(Int.MAX_VALUE, FeCurve.fePerTick(100, true, 10, Int.MAX_VALUE, 2.0))

    @Test
    fun `a file with no params gives the default file's numbers`() = assertEquals(defaults, GeneratorParams.of(JsonObject()))

    @Test
    fun `a file that sets only rare_multiplier keeps the default knee curve`() {
        val only = GeneratorParams.of(JsonParser.parseString("""{ "rare_multiplier": 3.0 }""").asJsonObject)
        assertEquals(31, only.fePerTick(75, emptySet()))
        assertEquals(62_100, only.fePerTick(100, setOf("legendary")))
    }

    @Test
    fun `a knee outside 2 to 99 or without a rate leaves the single curve`() {
        for (knee in listOf(1, 100, 150)) {
            assertEquals(217, FeCurve.fePerTick(50, 10, 5_000, kneeLevel = knee, kneeFePerTick = 31), "knee $knee")
        }
        assertEquals(217, FeCurve.fePerTick(50, 10, 5_000, kneeLevel = 75, kneeFePerTick = null))
        assertEquals(217, FeCurve.fePerTick(50, 10, 5_000, kneeLevel = 75, kneeFePerTick = 0))
    }
}
