package codes.honor.cobblemondynamics.handler.vanilla

import codes.honor.cobblemondynamics.role.BuiltInRoles
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StokerSpeedTest {
    private val maxSpeed: Double by lazy { StokerSpeed.maxSpeedOf(BuiltInRoles.parse("stoker").params) }

    /** Runs a furnace of [items] items of [totalTime] ticks each, at [speed], as the furnace's own tick and the work alternate. */
    private fun ticksToSmelt(items: Int, totalTime: Int, speed: Double): Int {
        var progress = 0
        var carry = 0.0
        var done = 0
        var ticks = 0
        while (done < items) {
            ticks++
            progress++
            if (progress == totalTime) {
                progress = 0
                done++
            }
            assertTrue(progress < totalTime, "progress passed the total time: $progress")
            val step = StokerSpeed.furnace(progress, totalTime, speed, carry)
            assertTrue(step.progress <= totalTime - 1, "the work set progress to ${step.progress}")
            progress = step.progress
            carry = step.carry
        }
        return ticks
    }

    @Test
    fun `CD-STK-08 stoker json sets max_speed_multiplier 8`() = assertEquals(8.0, maxSpeed, 1e-9)

    @Test
    fun `CD-STK-08 S is 1_0 at Lv1, 1_66 at Lv25, 2_80 at Lv50, 4_73 at Lv75 and 8_0 at Lv100`() {
        val expected = mapOf(1 to 1.0, 25 to 1.66, 50 to 2.80, 75 to 4.73, 100 to 8.0)
        for ((level, s) in expected) assertEquals(s, StokerSpeed.levelSpeed(level, maxSpeed), 0.01, "Lv$level")
        assertEquals(1.0, StokerSpeed.levelSpeed(0, maxSpeed), 1e-9)
        assertEquals(8.0, StokerSpeed.levelSpeed(150, maxSpeed), 1e-9)
    }

    @Test
    fun `CD-STK-08 the speed is S times M`() {
        assertEquals(16.0, StokerSpeed.speed(100, maxSpeed, 2.0), 1e-9)
        assertEquals(1.5, StokerSpeed.speed(1, maxSpeed, 1.5), 1e-9)
    }

    @Test
    fun `CD-STK-08 the work adds S times M minus 1 and carries the fraction`() {
        assertEquals(StokerSpeed.Step(57, 0.0), StokerSpeed.furnace(50, 200, 8.0, 0.0))
        assertEquals(StokerSpeed.Step(50, 0.0), StokerSpeed.furnace(50, 200, 1.0, 0.0))
        val half = StokerSpeed.furnace(50, 200, 1.5, 0.0)
        assertEquals(50, half.progress)
        assertEquals(0.5, half.carry, 1e-9)
        val next = StokerSpeed.furnace(51, 200, 1.5, half.carry)
        assertEquals(52, next.progress)
        assertEquals(0.0, next.carry, 1e-9)
    }

    @Test
    fun `CD-STK-08 progress never passes cookingTotalTime - 1`() {
        assertEquals(199, StokerSpeed.furnace(195, 200, 16.0, 0.0).progress)
        assertEquals(199, StokerSpeed.furnace(198, 200, 53.6, 0.9).progress)
        assertEquals(199, StokerSpeed.furnace(199, 200, 53.6, 0.0).progress)
        assertEquals(0, StokerSpeed.furnace(0, 1, 8.0, 0.0).progress)
        assertEquals(-1, StokerSpeed.furnace(-1, 200, 8.0, 0.0).progress)
    }

    /**
     * 8 items take 1,600 ticks at Lv1. At Lv100 each item takes 25 ticks, and the first one 26, because the work holds it at 199 in its
     * 25th tick, so 8 items take 201. A Lv100 legendary reaches 199 in 12 or 13 ticks and the furnace finishes the item in the next one,
     * so 8 items take 105 ticks.
     */
    @Test
    fun `CD-STK-08 8 vanilla items take 1,600 ticks at Lv1, 201 at Lv100 and 105 for a Lv100 legendary`() {
        assertEquals(1_600, ticksToSmelt(8, 200, StokerSpeed.speed(1, maxSpeed, 1.0)))
        assertEquals(201, ticksToSmelt(8, 200, StokerSpeed.speed(100, maxSpeed, 1.0)))
        assertEquals(105, ticksToSmelt(8, 200, StokerSpeed.speed(100, maxSpeed, 2.0)))
    }

    /** The furnace's own tick finishes the item, so at most 1 item finishes per tick. The first item needs a tick to start. */
    @Test
    fun `CD-STK-08 at every speed one item finishes per tick at most`() {
        for (speed in listOf(53.6, 200.0, 1_000.0)) assertTrue(ticksToSmelt(64, 200, speed) >= 64, "speed $speed")
        assertEquals(65, ticksToSmelt(64, 200, 1_000.0))
    }

    @Test
    fun `CD-STK-08 a value below 1 or of the wrong type takes a safe speed`() {
        val low = JsonParser.parseString("""{ "max_speed_multiplier": 0.5 }""").asJsonObject
        assertEquals(1.0, StokerSpeed.maxSpeedOf(low), 1e-9)
        val wrong = JsonParser.parseString("""{ "max_speed_multiplier": "fast" }""").asJsonObject
        assertEquals(StokerSpeed.DEFAULT_MAX_SPEED, StokerSpeed.maxSpeedOf(wrong), 1e-9)
        assertEquals(StokerSpeed.DEFAULT_MAX_SPEED, StokerSpeed.maxSpeedOf(JsonObject()), 1e-9)
    }

    /** CD-SNT-07: a pot's own tick adds 2 and finishes at 200, so the work keeps progress on multiples of 2 up to 198. */
    private fun potTicks(totalTime: Int, speed: Double): Int {
        var progress = 0
        var carry = 0.0
        var ticks = 0
        while (true) {
            ticks++
            progress += 2
            if (progress == totalTime) return ticks
            assertTrue(progress < totalTime, "overshot totalTime: $progress")
            val step = StokerSpeed.pot(progress, totalTime, 2, speed, carry)
            assertEquals(0, step.progress % 2, "unaligned progress ${step.progress}")
            assertTrue(step.progress <= totalTime - 2, "the work set the pot to ${step.progress}")
            progress = step.progress
            carry = step.carry
        }
    }

    /**
     * A 200-tick recipe takes the pot 100 ticks alone. At 2× it takes 51, as in 2.0, because the last step is the pot's own. At 16× the
     * work reaches 198 in the 7th tick, and the pot finishes in the 8th.
     */
    @Test
    fun `CD-SNT-07 a pot cooks 2x at Lv1 with M 1 and 16x at Lv100 with M 1`() {
        assertEquals(2.0, StokerSpeed.POT_FACTOR * StokerSpeed.speed(1, maxSpeed, 1.0), 1e-9)
        assertEquals(16.0, StokerSpeed.POT_FACTOR * StokerSpeed.speed(100, maxSpeed, 1.0), 1e-9)
        assertEquals(51, potTicks(200, StokerSpeed.speed(1, maxSpeed, 1.0)))
        assertEquals(8, potTicks(200, StokerSpeed.speed(100, maxSpeed, 1.0)))
        assertEquals(StokerSpeed.Step(198, 0.0), StokerSpeed.pot(190, 200, 2, 16.0, 0.0))
        assertEquals(StokerSpeed.Step(0, 0.0), StokerSpeed.pot(0, 200, 2, 16.0, 0.0))
    }
}
