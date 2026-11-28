package codes.honor.cobblemondynamics.handler.capability

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * The Generator's output per tick: an exponential curve from the role file's level-1 rate to its level-100 rate, with an optional
 * knee where a second exponential takes over (ADR 0026).
 */
object FeCurve {
    private const val MIN_LEVEL = 1
    private const val MAX_LEVEL = 100

    /**
     * round(m × g(L)), rounding last (CD-GEN-02, CD-PRG-08). Without a knee, g(L) = base × (max ÷ base)^((L − 1) ÷ 99). With a knee
     * at level K of rate k, g(L) = base × (k ÷ base)^((L − 1) ÷ (K − 1)) up to K and k × (max ÷ k)^((L − K) ÷ (100 − K)) above it. A
     * level outside 1 to 100 takes the nearest end, so `max` stays the most that a worker gives under a raised level cap (CD-BAL-01).
     * `IEnergyStorage` takes an int, which bounds the result.
     */
    fun fePerTick(
        level: Int,
        rare: Boolean,
        base: Int,
        max: Int,
        rareMultiplier: Double,
        traitMultiplier: Double = 1.0,
        kneeLevel: Int? = null,
        kneeFePerTick: Int? = null,
    ): Int {
        if (base <= 0 || max <= 0) return 0
        val m = (if (rare) rareMultiplier else 1.0) * traitMultiplier
        val raw = m * curve(level.coerceIn(MIN_LEVEL, MAX_LEVEL), base, max, kneeLevel, kneeFePerTick)
        if (raw.isNaN() || raw <= 0.0) return 0
        return raw.roundToLong().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun fePerTick(level: Int, base: Int, max: Int, multiplier: Double = 1.0, kneeLevel: Int? = null, kneeFePerTick: Int? = null): Int =
        fePerTick(level, rare = false, base, max, 1.0, multiplier, kneeLevel, kneeFePerTick)

    /** A knee outside 2 to 99, or with no positive rate, leaves the single curve. */
    private fun curve(level: Int, base: Int, max: Int, kneeLevel: Int?, kneeFePerTick: Int?): Double {
        if (kneeLevel == null || kneeFePerTick == null || kneeFePerTick <= 0 || kneeLevel !in MIN_LEVEL + 1 until MAX_LEVEL) {
            return segment(base.toDouble(), max.toDouble(), level - MIN_LEVEL, MAX_LEVEL - MIN_LEVEL)
        }
        return if (level <= kneeLevel) {
            segment(base.toDouble(), kneeFePerTick.toDouble(), level - MIN_LEVEL, kneeLevel - MIN_LEVEL)
        } else {
            segment(kneeFePerTick.toDouble(), max.toDouble(), level - kneeLevel, MAX_LEVEL - kneeLevel)
        }
    }

    private fun segment(from: Double, to: Double, step: Int, steps: Int): Double = from * (to / from).pow(step.toDouble() / steps)

    /** CD-GEN-03: only the listed labels count, without case, as Cobblemon's `Pokemon.hasLabels` compares them. */
    fun isRare(labels: Set<String>, rareLabels: Set<String>): Boolean =
        labels.any { label -> rareLabels.any { it.equals(label, ignoreCase = true) } }
}

/**
 * The Generator's numbers from its role file's `params` (CD-CFG-03), applied with no cap beyond them (CD-CFG-13). A key that a file
 * leaves out, or gives the wrong type, takes the value of the mod's own `generator.json`. The knee keys take the default only in a file
 * that names none of the 4 curve keys, so a file of 1.0 to 2.0 with its own `base_fe_per_tick` or `max_fe_per_tick` keeps the single
 * curve (CD-GEN-02).
 */
data class GeneratorParams(
    val base: Int,
    val max: Int,
    val rareMultiplier: Double,
    val rareLabels: Set<String>,
    val kneeLevel: Int? = null,
    val kneeFePerTick: Int? = null,
) {
    /** The FE that a worker of [level] with [labels], its form's labels, offers per tick. */
    fun fePerTick(level: Int, labels: Set<String>, traitMultiplier: Double = 1.0): Int = FeCurve.fePerTick(
        level,
        FeCurve.isRare(labels, rareLabels),
        base,
        max,
        rareMultiplier,
        traitMultiplier,
        kneeLevel,
        kneeFePerTick,
    )

    fun fePerTick(level: Int, multiplier: Double): Int = FeCurve.fePerTick(level, base, max, multiplier, kneeLevel, kneeFePerTick)

    companion object {
        private const val BASE = "base_fe_per_tick"
        private const val MAX = "max_fe_per_tick"
        private const val KNEE_LEVEL = "knee_level"
        private const val KNEE_FE = "knee_fe_per_tick"
        private const val RARE_MULTIPLIER = "rare_multiplier"
        private const val RARE_LABELS = "rare_labels"

        val DEFAULT = GeneratorParams(1, 20_700, 2.0, setOf("legendary", "mythical"), kneeLevel = 75, kneeFePerTick = 31)

        fun of(params: JsonObject): GeneratorParams {
            val ownCurve = listOf(BASE, MAX, KNEE_LEVEL, KNEE_FE).any(params::has)
            return GeneratorParams(
                base = number(params.get(BASE))?.toInt() ?: DEFAULT.base,
                max = number(params.get(MAX))?.toInt() ?: DEFAULT.max,
                rareMultiplier = number(params.get(RARE_MULTIPLIER))?.toDouble() ?: DEFAULT.rareMultiplier,
                rareLabels = labels(params.get(RARE_LABELS)) ?: DEFAULT.rareLabels,
                kneeLevel = number(params.get(KNEE_LEVEL))?.toInt() ?: DEFAULT.kneeLevel.takeUnless { ownCurve },
                kneeFePerTick = number(params.get(KNEE_FE))?.toInt() ?: DEFAULT.kneeFePerTick.takeUnless { ownCurve },
            )
        }

        private fun number(element: JsonElement?): Number? = element?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asNumber

        private fun labels(element: JsonElement?): Set<String>? {
            val array = element?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            return array.filter { it.isJsonPrimitive && it.asJsonPrimitive.isString }.mapTo(LinkedHashSet()) { it.asString.lowercase() }
        }
    }
}
