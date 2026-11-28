package codes.honor.cobblemondynamics.config

object ConfigRanges {
    val WORK_RADIUS = 2..32
    val MAX_HORIZONTAL_RADIUS = 4..32
    val SCAN_INTERVAL = 20..1_200
    val BLOCK_CHECKS = 64..4_096
    val TRAVEL_TIMEOUT = 100..6_000
    val RETRY_WAIT = 0..72_000
    val STANDBY_MOVE = 20..6_000
    val EFFECT_RADIUS = 16..128
    val TOGGLE_COOLDOWN = 0..200
    val PENDING_SELECTION = 100..6_000
    val QUICK_WORK_RANGE = 2..24
    val WORKERS_PER_CONTAINER = 1..16
    val TICKS_PER_LEVEL = 20..72_000
    val HEALER_MINUTES = 1..10_000
    val FLUSH_INTERVAL = 20..12_000
    val BED_FACTOR = 1..64
    val HEAL_COST = 0.01..1.0
    val LOW_STAMINA_THRESHOLD = 0.0..1.0
    val HEAD_BAR_RANGE = 4..64

    /** CD-CFG-20: 1,000,000 XP at 20 mB per XP stays inside the `int` of a fluid stack. */
    val COLLECTOR_CAPACITY = 1_000..1_000_000

    /** CD-ARC-09: 1 minute to 36 hours of game time. */
    val SITE_REGEN_TICKS = 1_200..2_592_000

    val PROGRESSION_MULTIPLIER = 1.0..5.0
    val SLACK_CHANCE = 0.0..1.0
    val SLACK_CHECK_TICKS = 100..72_000
    val SLACK_DURATION_TICKS = 20..6_000
}
