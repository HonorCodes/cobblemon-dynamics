# ADR-0026: The Generator rebalanced against AE2 and Mekanism, Friendship, and Stoker speed

Status: Accepted (2026-11-28) by the approver (R99). It amends the Generator numbers of
[ADR 0010](0010-balance-rule.md) and the Stoker rule of [ADR 0023](0023-variant-mastery-mate-and-work-progression.md). The [2.1 plan](../plans/2026-11-28-v2.1-plan.md) builds it.

## Context

The default Generator offers `round(m × 10 × 500^((L − 1) ÷ 99))` FE/t (CD-GEN-02): 217 FE/t at level 50, 1,041 FE/t
at level 75 and 5,000 FE/t at level 100. The approver asked to check it against the draw of AE2 networks and the
output of Mekanism setups, and set two targets:

1. A small AE2 network needs at least 2 or 3 level-75 Pikachu.
2. A level-100 legendary Electric-type that is also shiny and majestic, with full Friendship, out-performs a decent
   Mekanism reactor. The level is the main curve and is exponential up to that point. Legendary is a flat `×2`, and
   the other traits are multipliers.

The approver also asked that a Fire-type's level speed up the furnaces that it stokes.

### Benchmark: AE2 19.2.19 draw

The numbers come from the AE2 jar. The config default `powerRatios.forgeEnergy = 0.5` makes 1 AE = 2 FE. Idle draw:
controller 3 AE/t per block, ME Drive 2 AE/t plus 0.5, 1, 1.5, 2 or 2.5 AE/t per 1k, 4k, 16k, 64k or 256k cell,
terminals 0.5 AE/t, and 1 AE/t for each interface, pattern provider, bus and crafting CPU block. Cables, Molecular
Assemblers, Energy Acceptors and Inscribers draw nothing at idle. An assembler draws 10 AE/t while it crafts, and each
item that the network stores or moves costs 1 AE.

| Reference network | Parts | Idle | Crafting |
| --- | --- | --- | --- |
| Small | 1 controller, 1 drive with 2 × 4k and 2 × 16k, 2 terminals, 2 pattern providers, 2 assemblers, 1 CPU of 4 blocks, 4 buses | 42 FE/t | 82 FE/t |
| Medium | 9 controller blocks, 4 full drives of 16k and 64k, 8 providers, 8 assemblers, 3 CPUs, 20 buses | 304 FE/t | 464 FE/t |
| Large | 60 controller blocks, 12 full drives of 64k and 256k, 32 providers, 32 assemblers, 8 CPUs, 64 buses, 16 ME P2P | 1,368 FE/t | about 2,000 FE/t |

### Benchmark: Mekanism 10.7.19 output

The numbers come from the Mekanism jars. The config default `feConversionRate = 2.5` makes 1 J = 0.4 FE.

| Source | FE/t |
| --- | --- |
| Solar Generator, peak | 20 |
| Heat Generator, burning | 80 |
| Advanced Solar Generator, peak | 120 |
| Bio-Generator | 140 |
| Wind Generator, by height | 24 to 192 |
| 20 Advanced Solar and 10 Wind Generators, by day | about 2,600 to 4,300 |
| Gas-Burning Generators on 5 to 20 mB/t of ethylene | about 56,000 to 225,000 |
| Fission reactor and turbine at 10 to 100 mB/t of fuel | about 800,000 to 8,000,000 |

A typical Mekanism machine draws 20 FE/t (Enrichment Chamber, Crusher) to 180 FE/t (an Ultimate Factory).

### The problem

Under the 2.0 curve, a level-25 worker (45 FE/t) runs the small network at idle, a level-50 worker (217 FE/t) runs it
while it crafts, with room to spare, and a level-75 worker (1,041 FE/t) runs most of the large network. A level-100
worker (5,000 FE/t) outputs more than 40 Advanced Solar Generators. With the multipliers of 2.0, a worker can reach
`5,000 × 5.36 ≈ 26,800` FE/t.

## Decision

1. **One curve cannot meet both targets.** With 1 FE/t at level 1, a single exponential that reaches the reactor bar at
   level 100 gives 137 FE/t at level 50 and 1,683 FE/t at level 75, so one worker runs a small AE2 network again. The
   approver chose a curve with a knee at level 75.
2. **The Generator curve.** `generator.json` holds `base_fe_per_tick` `1`, `knee_level` `75`, `knee_fe_per_tick` `31`
   and `max_fe_per_tick` `20700`:
   - up to the knee: `base × (knee ÷ base)^((L − 1) ÷ (kneeLevel − 1))`;
   - above the knee: `knee × (max ÷ knee)^((L − kneeLevel) ÷ (100 − kneeLevel))`, about `×1.3` per level;
   - a role file without `knee_level` uses the single curve of 2.0, so data packs of 2.0 keep working.

   The result is multiplied by `M`, the combined multiplier (legendary `×2`, the traits of 2.0 and Friendship), and
   rounded once.

   | Level | 1 | 25 | 50 | 75 | 80 | 85 | 90 | 95 | 100 |
   | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
   | 2.0 FE/t | 10 | 45 | 217 | 1,041 | 1,425 | 1,950 | 2,669 | 3,653 | 5,000 |
   | 2.1 FE/t | 1 | 3 | 10 | 31 | 114 | 418 | 1,535 | 5,637 | 20,700 |

3. **The reactor bar.** The approver chose a fission reactor with a turbine at 1 mB/t of fuel, about 80,000 FE/t. A
   level-100 legendary that is shiny and majestic, with Friendship 255, gives
   `20,700 × 2 × 1.15 × 1.35 × 1.25 ≈ 80,342` FE/t. A plain level-100 legendary gives 41,400 FE/t.
4. **The Friendship multiplier.** The new key `progression.friendshipMultiplier` (default `1.25`, range `1.0` to `5.0`)
   gives `1 + (friendshipMultiplier − 1) × friendship ÷ 255`, from `×1.0` at 0 to `×1.25` at 255. It joins the
   combined multiplier of every role, as the traits of 2.0 do.
5. **The checks against the benchmarks.**
   - Small AE2 network: 2 level-75 workers (62 FE/t) run it at idle, and 3 (93 FE/t) run it while it crafts. One
     worker runs neither, even with Friendship 255 (39 FE/t).
   - A level-90 worker (1,535 FE/t) runs a large AE2 network. A level-100 worker (20,700 FE/t) runs about 10 of them,
     or about 170 Advanced Solar Generators.
   - A worker with every trait and Friendship 255 (`M ≈ 6.70`) gives about 138,600 FE/t. This is more than a fission
     reactor at 1 mB/t, and less than one at 5 mB/t (about 400,000 FE/t) or a fusion reactor (about 20,000,000 FE/t).
   - A full pasture of 16 level-100 workers averages 165,600 FE/t over a work-and-rest cycle.
6. **The limits.** CD-BAL-01 caps a worker at 150,000 FE/t with the default role files and every multiplier, CD-BAL-02
   caps a full pasture at 165,600 FE/t, CD-BAL-18 holds the small AE2 target and CD-BAL-19 holds the reactor bar.
7. **Stoker speed by level.** While a Stoker heats a furnace that extends `AbstractFurnaceBlockEntity`, the furnace
   cooks at `S × M` times its own speed, where `S = maxSpeed^((clamp(L, 1, 100) − 1) ÷ 99)` and `stoker.json` sets
   `max_speed_multiplier` to `8.0`. The handler adds `S × M − 1` progress per tick, carries the fraction for each
   furnace, and never sets the progress past `cookingTotalTime − 1`. The furnace's own tick finishes the item, so at
   most 1 item finishes per tick. A Campfire Pot cooks at `2 × S × M` times its own speed, so a level-1 Stoker keeps
   the `2×` of 2.0.

   | Level | 1 | 25 | 50 | 75 | 100 | Lv100 legendary | Every trait, Friendship 255 |
   | --- | --- | --- | --- | --- | --- | --- | --- |
   | Speed | 1× | 1.66× | 2.8× | 4.73× | 8× | 16× | 53.6× |
   | Ticks per vanilla item | 200 | 121 | 71 | 42 | 25 | 12.5 | 3.7 |

   The Stoker becomes a pace-scaled role, so `M` speeds the furnace and no longer divides the Work Stamina drain. The
   2.0 rule of bonus cook ticks at `M ≥ 1.5` is removed. The Stoker files of other mods keep their own handlers and the
   machine-capped rule of 2.0.

## Consequences

- Levels 1 to 75 give 10 to 34 times less FE than in 2.0, and levels 76 to 92 also give less. Levels 93 to 100 give
  more, up to 4 times as much at level 100. The release notes of 2.1.0 must say so, and must name the data-pack override of the 4 params.
- Raising a worker from level 75 to 100 is the main power progression. Electric Cobblemon stay an early-game help and
  become an endgame power source.
- The Charge Cell (50,000 FE) holds less than 3 ticks of a level-100 worker's output. A larger cell is a candidate for
  later work.
- Friendship now raises the output of every role. A worker with Friendship 255 and every trait has `M ≈ 6.70`.
- High-level Fire-types replace upgraded furnaces. A level-100 legendary Stoker smelts a stack of 64 in about 40
  seconds.

## Alternatives considered

- **Divide the 2.0 curve by 3.** Simpler, but a level-50 worker (72 FE/t) would still run the small network alone.
- **A flat cap on the multipliers.** It limits the top end, but it does not fix the low and middle levels.
- **A linear curve.** It gives more to low levels, but low-level Cobblemon are easy to get, so they would power early
  AE2 networks too easily.
- **One exponential curve to the reactor bar.** It is smooth, but it gives up the small AE2 target (decision 1).
- **A Stoker speed of 4× at level 100.** The approver chose 8×.
