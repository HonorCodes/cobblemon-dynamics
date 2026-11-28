package codes.honor.cobblemondynamics.handler.vanilla

import com.google.gson.JsonObject
import kotlin.math.floor
import kotlin.math.pow

/**
 * CD-STK-08, CD-SNT-07: a Stoker cooks at `S × M` times a furnace's own speed and at `2 × S × M` times a Campfire Pot's, where
 * `S = max_speed_multiplier^((clamp(L, 1, 100) − 1) ÷ 99)` (ADR 0026). The work adds the speed beyond the target's own tick, carries
 * the fraction, and leaves the last step to the target's own tick, which finishes the item.
 */
object StokerSpeed {
    const val DEFAULT_MAX_SPEED = 8.0
    const val POT_FACTOR = 2.0

    private const val MAX_SPEED = "max_speed_multiplier"
    private const val MIN_LEVEL = 1
    private const val MAX_LEVEL = 100

    /** The work's progress, and the fraction of a step that it carries to the next tick. */
    data class Step(val progress: Int, val carry: Double)

    /** The role file's `max_speed_multiplier`, or 8. A value below 1 counts as 1, so a Stoker never slows a furnace. */
    fun maxSpeedOf(params: JsonObject): Double {
        val value = params.get(MAX_SPEED)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble ?: DEFAULT_MAX_SPEED
        return if (value.isNaN()) DEFAULT_MAX_SPEED else value.coerceAtLeast(1.0)
    }

    fun levelSpeed(level: Int, maxSpeed: Double): Double =
        maxSpeed.pow((level.coerceIn(MIN_LEVEL, MAX_LEVEL) - MIN_LEVEL).toDouble() / (MAX_LEVEL - MIN_LEVEL))

    /** The speed of a furnace that a worker of [level] with the combined [multiplier] stokes. */
    fun speed(level: Int, maxSpeed: Double, multiplier: Double): Double = levelSpeed(level, maxSpeed) * multiplier.coerceAtLeast(1.0)

    /** Adds `speed − 1` ticks of progress and the carry, never past `totalTime − 1`. */
    fun furnace(progress: Int, totalTime: Int, speed: Double, carry: Double): Step {
        if (totalTime <= 1 || progress < 0 || progress >= totalTime - 1) return Step(progress, carry)
        val extra = (speed - 1.0).coerceAtLeast(0.0) + carry
        val whole = floor(extra)
        val next = minOf(progress.toLong() + whole.toLong(), totalTime - 1L).toInt()
        return Step(next, extra - whole)
    }

    /**
     * Adds `POT_FACTOR × speed − 1` pot steps and the carry to a pot that cooks, aligned to multiples of [step] and never past
     * `totalTime − step` (CD-SNT-07). A pot at 0 has not started its recipe, so the work leaves it to the pot's own tick.
     */
    fun pot(progress: Int, totalTime: Int, step: Int, speed: Double, carry: Double): Step {
        if (step <= 0 || totalTime <= step || progress <= 0 || progress >= totalTime) return Step(progress, carry)
        val extra = (POT_FACTOR * speed - 1.0).coerceAtLeast(0.0) + carry
        val whole = floor(extra)
        return Step(CampfirePotRule.nextProgress(progress, totalTime, step, whole.toInt()), extra - whole)
    }
}
