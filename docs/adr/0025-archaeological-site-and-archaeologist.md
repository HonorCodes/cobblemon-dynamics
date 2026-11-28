# ADR-0025: The Archaeological Site and the Ground-type Archaeologist

Status: Accepted (2026-11-28) by the approver (R98). Input R98 of the
[spec sheet](../plans/2026-11-09-v1-spec-sheet.md) holds the rulings, and the [2.1 plan](../plans/2026-11-28-v2.1-plan.md)
builds them. The spec sheet area ARC holds the rows.

## Context

Vanilla archaeology gives a one-time loot roll per suspicious sand or gravel block that a structure placed. Cobblemon
1.8.4 adds its own archaeology loot tables (`cobblemon:fossils/{common,uncommon,rare}/…`, type
`minecraft:archaeology`) with fossils, evolution items and seeds, and adds 6 sherds to the vanilla item tag
`#minecraft:decorated_pot_sherds`. No block lets a base produce archaeology loot again, and no role uses a Ground-type
other than the Cultivator.

The approver asked for a craftable block that looks like suspicious sand, that a Ground-type digs for a chance at
archaeology loot, that regrows every 4 hours, and that a player can place many times. Each dig costs a large share of
Work Stamina, and the rare loot is about a tenth as likely as at a natural site.

## Decision

1. **The block.** `cobblemon_dynamics:archaeological_site` is a block with a non-ticking block entity and the boolean
   state `excavated`. It is not a `FallingBlock` and not a `BrushableBlock`, so it never falls, and a player's brush or a
   dispenser with a brush does nothing to it. A shovel mines it. Its art is original, in the style of suspicious sand,
   with one texture for each state (ADR 0012).
2. **The recipe.** Shapeless, 9 ingredients: 2 of `#minecraft:decorated_pot_sherds`, 1 `minecraft:brush`, 3 of
   `#c:sands` and 3 of `#c:gravels`. The tag takes the 23 vanilla sherds, the 6 sherds of Cobblemon and the sherds of
   any other mod that tags them.
3. **The role.** `archaeologist.json` registers the handler `cobblemon_dynamics:archaeology` for the `ground` type,
   with `auto_assign: true`, `priority: 0` and `range: 6.0`. The Work Leash binds it, and Quick Work orders it. The
   effect plays the first of the poser animations `bulldoze`, `physical` and `special` that the model has, with the
   silent Sand Attack particles of Cobblemon (`cobblemon:sandattack_residual`, `cobblemon:sandattack_impactresidual`;
   `sandattack_actor` and `sandattack_impact` play a sound). No Cobblemon model
   has a `dig` or `sandattack` animation.
4. **Crops first.** Role selection sorts targets by distance first, and `priority` only orders roles on one target, so
   `priority` cannot keep a Ground-type on its crops. A new optional role-file field `defers_to` (a list of role ids)
   makes the assigner drop the candidates of a role while the worker has a free candidate of a listed role.
   `archaeologist.json` sets `"defers_to": ["cobblemon_dynamics:cultivator", "cobblemon_dynamics:cultivator_botanypots"]`. A
   Work Leash binding ignores `defers_to`.
5. **The dig.** A dig takes `dig_ticks` (role param, default `60`) of `Working`. At its end, the handler rolls the
   site's theme table with `LootContextParamSets.ARCHAEOLOGY` (origin and the worker as `THIS_ENTITY`), drops the items
   from the face toward the worker as the Harvester does (`Block.popResourceFromFace`), sets `excavated = true`,
   stores `readyAt = gameTime + regenTicks` and schedules a block tick for `regenTicks`. An empty roll still excavates
   the site.
6. **The stamina cost.** Each dig spends a share of Work Stamina once, through `Stamina.spend(share)`:
   `share = (0.75 − 0.50 × (clamp(level, 1, 100) − 1) ÷ 99) × drainScale`, where `drainScale` is the machine-capped
   scale of 2.0 (the trait multiplier `M` divides it, and Majestic and Nocturnal reduce it). The handler path stays out
   of `WorkTraits.OUTPUT_OR_PACE_HANDLERS`, so `M` divides the cost and does not speed the dig.

   | Worker | Share per dig | Digs per full bar |
   | --- | --- | --- |
   | Level 1 | 75% | 1 |
   | Level 50 | 50.3% | 1 |
   | Level 100 | 25% | 4 |
   | Level 100 legendary (`M = 2.0`) | 12.5% | 8 |
   | Level 100 legendary and Shiny (`M = 2.3`) | 10.9% | 9 |
   | Level 100 with every trait (`M ≈ 5.36`) | 4.7% | 21 |

7. **Rest first.** A worker never starts a dig while its stamina is below the share of that dig. A worker whose only
   free target is such a site turns `Tired` and goes to rest, so no dig ever costs less than its share.
8. **Regrowth.** The server config key `archaeologySite.regenTicks` (default `288000`, 4 hours of game time; range
   `1200` to `2592000`) sets the time. The site uses the world's game time, so the time passes while its chunk is
   unloaded but not while the server is stopped. A scheduled block tick that fires before `readyAt` (after a config
   change) schedules itself again for the rest of the time. No block entity ticks.
9. **No reset by breaking.** An excavated site that is broken drops an item with the data component
   `cobblemon_dynamics:site_regen_remaining` (ticks left). Placing that item sets `readyAt = gameTime + remaining`
   and `excavated = true`. A ready site drops a plain item.
10. **Biome themes.** The site's biome picks one of 4 theme tables, in this order:
    `#cobblemon_dynamics:archaeology_site/frozen`, `…/ocean`, `…/desert`, and else `default`. Each table is
    `cobblemon_dynamics:archaeology/site/<theme>`, with 1 roll over 4 weighted groups:

    | Group | Weight | Chance per dig | Contents |
    | --- | --- | --- | --- |
    | Nothing | 100 | 50% | `minecraft:empty` |
    | Common | 78 | 39% | The theme's vanilla tables, and the theme's Cobblemon `common` tables |
    | Uncommon | 21 | 10.5% | The theme's Cobblemon `uncommon` tables |
    | Rare | 1 | 0.5% | `minecraft:archaeology/trail_ruins_rare` and the Cobblemon `rare` fossil tables |

    | Theme | Vanilla tables | Cobblemon structure tables |
    | --- | --- | --- |
    | frozen | `ocean_ruin_cold` | `frozen_pond`, `frozen_spike` |
    | ocean | `ocean_ruin_warm` | `submerged_impact`, `submerged_spike`, `underwater_fissure`, `hydrothermal_vents`, `vibrant_hydrothermal_vents` |
    | desert | `desert_pyramid`, `desert_well` | `sandy_den`, `sunscorched_den`, `sunscorched_remains` |
    | default | `trail_ruins_common` | the other 13 structure tables |

    A rare item is 1% of all finds. Vanilla gives no item odds for its natural sites: every suspicious block yields an
    item, and a structure places only a few rare blocks. The 1% is a tenth of an assumed natural rare share of about
    10%, and a data pack can change every weight.
11. **Land claims.** The Archaeologist breaks no block. It asks the land claim checks of a non-breaking role.

## Consequences

- A base can farm archaeology loot and Cobblemon fossils at a steady, slow rate, and the cost in stamina, beds and
  Ground-types grows with the number of sites.
- `defers_to` is a general field. Later roles can use it to share a type with a role that must come first.
- The loot is data. Packs can rebalance the themes and weights with no code.
- A new block, block entity, data component, recipe, 4 loot tables, 3 biome tags, 2 textures, a role file and a config
  key join the save and network surface. The block entity saves only `readyAt`.

## Alternatives considered

- **Nearest target, no `defers_to`.** Simpler, but a Ground-type next to a site would leave crops to dig, and each dig
  can cost 75% of its stamina. The approver chose crops first.
- **Leash only.** It controls the stamina cost, but many sites would each need their own binding.
- **One mixed loot pool.** Simpler data, but biome themes give a reason to build sites in more than one place.
- **A ticking block entity for regrowth.** Simple, but it ticks every site every tick. A scheduled tick costs nothing
  while it waits.
- **Brushing by hand.** It would give the loot with no stamina cost. The approver chose Cobblemon only.
