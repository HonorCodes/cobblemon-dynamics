package codes.honor.cobblemondynamics.site

import com.google.gson.JsonObject
import java.util.Locale

/** The biome theme of an Archaeological Site, and the path of its loot table under `cobblemon_dynamics:archaeology/site/` (CD-ARC-10). */
enum class SiteTheme(val path: String) {
    FROZEN("frozen"),
    OCEAN("ocean"),
    DESERT("desert"),
    DEFAULT("default"),
}

/** The pure rules of the Archaeological Site and the Archaeologist of ADR-0025. */
object SiteRules {
    const val DEFAULT_DIG_TICKS = 60
    const val DIG_TICKS = "dig_ticks"

    private const val MAX_LEVEL = 100
    private const val SHARE_AT_LEVEL_1 = 0.75
    private const val SHARE_DROP_TO_LEVEL_100 = 0.50
    private const val EPSILON = 1e-9
    private const val TICKS_PER_SECOND = 20
    private const val SECONDS_PER_MINUTE = 60
    private const val SECONDS_PER_HOUR = 3_600

    /**
     * CD-ARC-07: the share of Work Stamina that one dig spends, from 75% at level 1 to 25% at level 100, times the machine-capped
     * [drainScale], which the trait multiplier divides and Majestic and Nocturnal reduce. A level above 100 costs as level 100.
     */
    fun digShare(level: Int, drainScale: Double): Double {
        val l = level.coerceIn(1, MAX_LEVEL)
        return (SHARE_AT_LEVEL_1 - SHARE_DROP_TO_LEVEL_100 * (l - 1) / (MAX_LEVEL - 1.0)) * drainScale
    }

    /** CD-ARC-05: only a ready site has demand, and only while the land claim checks of a non-breaking role let the worker change it. */
    fun hasDemand(excavated: Boolean, claimAllows: Boolean): Boolean = !excavated && claimAllows

    /** CD-ARC-08: a dig starts only with at least its [share] of Work Stamina, so no dig costs less than its share. */
    fun mayStartDig(fraction: Double, share: Double): Boolean = fraction >= share - EPSILON

    /** The Working ticks of one dig, the role param `dig_ticks` (CD-ARC-06). A missing, bad or lower value than 1 reads as its default or 1. */
    fun digTicks(params: JsonObject): Int {
        val value = params.get(DIG_TICKS)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt ?: DEFAULT_DIG_TICKS
        return value.coerceAtLeast(1)
    }

    /**
     * CD-ARC-09: what the scheduled tick of an excavated site does at [now]: null to regrow, at or after [readyAt], or else the ticks
     * until [readyAt], for which it schedules itself again.
     */
    fun rescheduleTicks(readyAt: Long, now: Long): Long? = (readyAt - now).takeIf { it > 0 }

    /** CD-ARC-11: the ticks that an excavated site has left at [now], which its broken item carries. Never below 0. */
    fun remaining(readyAt: Long, now: Long): Long = (readyAt - now).coerceAtLeast(0)

    /** CD-ARC-10: the first theme of the order frozen, ocean, desert whose biome tag holds the site's biome, else the default. */
    fun themeOf(frozen: Boolean, ocean: Boolean, desert: Boolean): SiteTheme = when {
        frozen -> SiteTheme.FROZEN
        ocean -> SiteTheme.OCEAN
        desert -> SiteTheme.DESERT
        else -> SiteTheme.DEFAULT
    }

    /** CD-ARC-14: [ticks] of game time as `h:mm:ss`, or `m:ss` under one hour, rounded up to the next whole second. */
    fun formatTime(ticks: Long): String {
        val seconds = (ticks.coerceAtLeast(0) + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND
        val h = seconds / SECONDS_PER_HOUR
        val m = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
        val s = seconds % SECONDS_PER_MINUTE
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%d:%02d", m, s)
    }
}
