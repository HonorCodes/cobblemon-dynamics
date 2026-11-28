# ADR-0026: The Generator rebalanced against AE2 and Mekanism

Status: Accepted (2026-11-28) by the approver (R99). It amends the Generator numbers of
[ADR 0010](0010-balance-rule.md). The [2.1 plan](../plans/2026-11-28-v2.1-plan.md) builds it.

## Context

The default Generator offers `round(m × 10 × 500^((L − 1) ÷ 99))` FE/t (CD-GEN-02): 217 FE/t at level 50, 1,041 FE/t
at level 75 and 5,000 FE/t at level 100. The approver asked to check it against the draw of AE2 networks and the
output of Mekanism setups, and set a target: a small AE2 network needs at least 2 or 3 level-75 Pikachu.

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

1. **The curve.** `generator.json` sets `base_fe_per_tick` to `1` and `max_fe_per_tick` to `100`. The formula and the
   multipliers stay the same: `round(M × 1 × 100^((L − 1) ÷ 99))`, where `M` is the trait multiplier of 2.0 with the
   rare factor `2.0`.

   | Level | 2.0 FE/t | 2.1 FE/t | Legendary 2.1 FE/t |
   | --- | --- | --- | --- |
   | 1 | 10 | 1 | 2 |
   | 25 | 45 | 3 | 6 |
   | 50 | 217 | 10 | 20 |
   | 75 | 1,041 | 31 | 63 |
   | 100 | 5,000 | 100 | 200 |

2. **The checks against the benchmarks.**
   - Small AE2 network: 2 level-75 workers (62 FE/t) run it at idle, and 3 (93 FE/t) run it while it crafts. A single
     level-75 worker runs neither. This is the approver's target.
   - A level-50 worker (10 FE/t) runs half of a Mekanism Enrichment Chamber.
   - A level-100 worker (100 FE/t) is close to 1 Advanced Solar Generator at peak (120 FE/t) or 1 Bio-Generator
     (140 FE/t).
   - A level-100 worker with every trait (`M ≈ 5.36`) gives 536 FE/t. Its job is to help a medium AE2 network, not to
     run a large one.
   - A full pasture of 16 level-100 workers averages 800 FE/t over a work-and-rest cycle. That is less than the
     2,600 FE/t of an early solar and wind array, and far less than any gas, fission or fusion setup.
3. **The limits.** CD-BAL-01 caps a worker at 1,000 FE/t with the default role files and every multiplier, and
   CD-BAL-02 caps a full pasture at 800 FE/t. A pack that wants the 2.0 numbers can set the 2 params in a data pack.

## Consequences

- Electric Cobblemon remain an early-game and midgame power source, but each worker counts. A base needs a few of them
  for small AE2 networks, and engineering for anything larger.
- Every world that runs on 2.0 Generators gets 10 to 50 times less FE (10 times less at level 1, about 22 times less
  at level 50, 50 times less at level 100). The release notes of 2.1.0 must say so, and must name the
  data-pack override.
- The Charge Cell (50,000 FE) now holds 25 seconds of a level-100 worker's output, not half a second, so it becomes a
  useful buffer.

## Alternatives considered

- **Divide the 2.0 curve by 3.** Simpler, but a level-50 worker (72 FE/t) would still run the small network alone.
- **A flat cap on the multipliers.** It limits the top end, but it does not fix the low and middle levels.
- **A linear curve.** It gives more to low levels, but low-level Cobblemon are easy to get, so they would power early
  AE2 networks too easily.
