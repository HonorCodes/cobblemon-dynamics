# Cobblemon Dynamics player guide

Cobblemon Dynamics puts your pastured Cobblemon to work. Turn on Work Mode for a pasture. Each of its Cobblemon
then finds a block that fits one of its types, walks to it and works it. For example, a Fire-type keeps a
furnace lit, a Water-type turns a Create water wheel, and an Electric-type pushes Forge Energy into a machine.
A party Cobblemon that you send out while you look at a block can work that block too, with [Quick Work](#quick-work).

Install the mod on the client and on the server. The [README](../README.md#requirements) lists the versions
of Minecraft, NeoForge, Cobblemon and the optional mods.

## Quick start

1. Place a Cobblemon pasture block.
2. Place the blocks that you want worked near the pasture block. The [work area](#work-area) reaches 8
   blocks out on the x and z axes, and 6 blocks up and down.
3. Put your Cobblemon in the pasture.
4. Right-click the pasture block to open its panel.
5. Click the **Work Mode: Off** button above **Recall**. The button then reads **Work Mode: On**.
6. Place beds in the same area, so that Tired workers recover faster.

Each Cobblemon then walks to a block that one of its roles fits, and works it.

In creative mode, the **Cobblemon Dynamics** tab of the creative inventory holds every item of the mod: the Work
Leash, the four beds, the [Charge Cell](#charge-cell) and the [Experience Collector](#experience-collector).

## Work Mode

Work Mode is a setting of each pasture. A new pasture starts with Work Mode off. The pasture keeps the
setting when the world saves.

### Turn Work Mode on or off

1. Right-click the pasture block to open its panel.
2. Click the Work Mode button. It sits directly above the **Recall** button.

The button shows the current state: **Work Mode: On** or **Work Mode: Off**. It works only while you stay
less than 10 blocks from the pasture block. The pasture's owner is the player who placed it. While the pasture
is unlocked (the default), the owner, operators, teammates in the same FTB Teams team or Open Parties and Claims
party, and any player who currently has a Cobblemon tethered in that pasture can change Work Mode. On a pasture
with no recorded owner, for example one set with `/setblock`, operators and players with a Cobblemon tethered in
that pasture can change Work Mode while it is unlocked. When Access Lock is on, only the owner, teammates and
operators can change Work Mode (or operators alone when the pasture has no owner). Other players see the button
disabled.

### Workers

While Work Mode is on, each Cobblemon in the pasture is a worker, if it has an owner and has not fainted. Wild
Cobblemon never work. Cobblemon in a party, or sent out from one, never work. Cobblemon's own limit of Cobblemon
per pasture applies, 16 by default.

A worker's target is the block that it works on, for example a furnace. A worker with no Work Leash binding
is an auto-assigned worker: the mod picks its targets. A worker with a binding is a bound worker: you pick
its target with the [Work Leash](#work-leash).

### Work area

Each pasture has a work area: a box around the pasture block. By default, it reaches 8 blocks out on the x
and z axes, and 6 blocks up and down. Workers look for targets and beds only inside it. You can step each
pasture's horizontal radius through `4`, `8`, `12` and `16` blocks in the **Pasture Shelf** beside the pasture
panel, up to `workArea.maxHorizontalRadius` and never beyond Cobblemon's `pastureMaxWanderDistance`.

### Pasture Shelf

Beside Cobblemon's pasture panel sits a fold-out **Pasture Shelf** with four controls:

- **Work Mode** turns Work Mode on or off, matching the button above **Recall**.
- **Work Radius** steps that pasture's horizontal radius through `4`, `8`, `12` and `16` blocks (capped at
  `workArea.maxHorizontalRadius` and Cobblemon's `pastureMaxWanderDistance`).
- **Work Area** toggles a persistent 3D wireframe box around the pasture's active work area. The wireframe
  stays visible after you close the pasture screen, updates live when the radius changes, and clears when you
  toggle it off, turn Work Mode off, break the pasture, change dimensions or disconnect. Any viewer can toggle
  the wireframe while Work Mode is on.
- **Access Lock** switches between **Shared** (contributors with a tethered Cobblemon may control Work Mode,
  Work Radius and Work Leash bindings) and **Locked** (only the owner, teammates and operators may control
  them).

Disabled controls show a tooltip explaining why they cannot be changed. Hovering a worker's row in the pasture
list, holding the Work Leash near a worker, or looking at a worker with Jade also shows why an idle worker is
waiting (no matching target, needs Work Leash, target already claimed, cannot reach target, blocked by land
claim, level too low, or recovering Work Stamina) and its active trait badges.

### How a worker finds its target

- Every 2 seconds, the pasture scans its work area. Each Idle auto-assigned worker takes the nearest free
  target that one of its roles fits.
- A Cobblemon fits a role through its first or its second type. A Cobblemon with two types can do the roles of
  both types, one role at a time.
- Only one worker can work a machine at a time, across all pastures and all players. The [Magnet](#magnet) and
  [Telekinesis](#telekinesis) share their containers instead, as [What a binding does](#what-a-binding-does) explains.
- The worker walks to a work spot. A work spot is a cell in the work area where the worker can stand and
  see the center of the target. The spot is at most 6 blocks from the target, or 2 blocks for the Cranker.
- A worker stands beside its target, on the floor that the target stands on, when it has room there and can
  walk there. It never stands on top of its target, and it uses a one-block pit beside the target only when
  no other spot exists.
- Keep some open floor around each target. A target with no work spot gets no worker, and the worker skips
  it for 5 minutes. A target with solid blocks on all six sides never has a work spot.
- A worker works only while its target needs work, for example while a furnace has an item to smelt.
  Otherwise it waits at the target in Standby.
- After 10 seconds in Standby, an auto-assigned worker moves to another free target that needs work, when a
  scan finds one.
- If an auto-assigned worker cannot reach its target within 30 seconds, it gives the target up and skips
  it for 5 minutes.
- When two roles fit one target, the role with the higher priority wins. For example, the Brew Stoker wins
  over the Brewer.
- A Ground-type takes a free crop that needs to grow before an [Archaeological Site](#archaeological-site), even a
  nearer one.
- A pure Fairy-type never takes a target on its own: with no binding, it is a [healer](#healers). An unbound
  dual-type Fairy Cobblemon (such as Water and Fairy) heals first whenever a pasture ally needs a heal and the
  Fairy worker has enough Work Stamina for a heal (25% by default, reduced by its trait multipliers); when no
  ally needs a heal (or the Fairy worker lacks the stamina for a heal and is not Tired), it takes auto-assigned
  roles of its non-Fairy type, and leaves that auto-assigned target on the next scan as soon as an ally needs
  healing and it can afford the heal. The [Pump](#pump) and the [Muse](#muse) work only through the
  Work Leash.

### Turn Work Mode off

When you turn Work Mode off, the workers stop at once and give up their targets, beds and heals. The
Cobblemon then act as normal pastured Cobblemon. Their bindings stay, and the bound workers go back to their
targets when you turn Work Mode on again. When the pasture block breaks, the bindings of its Cobblemon clear.

### Worker states

Each worker is in one of these states:

| State | Meaning |
| --- | --- |
| Idle | The worker has no target. It acts as a normal pastured Cobblemon. |
| Traveling | The worker walks to its target. |
| Working | The worker is at its work spot, and the target needs work. Only this state uses Work Stamina. |
| Standby | The worker waits at its target, which needs no work now. A bound worker also waits in Standby after it fails to reach its target. |
| Slacking Off... | The worker takes a short break inside its pasture's work area while keeping its target. It neither drains nor recovers Work Stamina. |
| To Bed | The worker is Tired and walks to a bed. |
| Sleeping | The worker sleeps on a bed. |
| Resting in Place | The worker is Tired and sleeps where it stands, because no bed is free. |
| Healing | A healer walks to an ally, or heals it. |

The pasture panel and the head bars show an icon for each state. Slacking Off... shares the Standby icon, and
To Bed and Resting in Place share the Tired icon, so seven icons cover the nine states.

### Work effects

A Working worker faces its target and plays its role's move. The move's animation plays to its end, and the
worker then stands idle for 2 seconds before it plays the move again. A worker whose model has no animation
for the move shows the move's particles every 2 seconds. The move's particles fly to the center of the
target. A player sees the effects while the player is within 64 blocks of the worker and the player's game shows
the worker. Work effects play no sound.

## Work Leash

The Work Leash binds a pastured Cobblemon in a pasture that you may control to a target that you choose.

**Recipe:** shapeless, 1 Lead and 1 Poké Ball.

### Bind a Cobblemon to a target

1. Hold the Work Leash in your main hand.
2. Right-click a Cobblemon in a pasture with Work Mode on that you may control. The action bar shows
   "Selected {Cobblemon}", and the leash's tooltip names the Cobblemon.
3. Right-click the target. The action bar shows "Bound {Cobblemon} to {target}". The target does not open its
   own screen.

The leash forgets its selection after the bind. To move a bound worker to a new target, bind it again. The
new binding replaces the old one. A click on any block of a large water wheel binds the whole wheel.

When a bind fails, the action bar shows why:

| Message | Cause |
| --- | --- |
| "Not in a Work Mode pasture" | The Cobblemon is not in a pasture with Work Mode on. |
| "No role fits" | None of the Cobblemon's roles works on the block. |
| "{Cobblemon} works here on its own, with no Work Leash" | Only a role that no leash binds works on the block, such as the [Picker](#picker) on an apricorn. The Cobblemon takes that work on its own. |
| "Outside its pasture's work area" | The block is outside the work area of the Cobblemon's pasture. |
| "Already assigned to {Cobblemon}" | Another of your Cobblemon has a binding of a machine role on the block. Bindings of the Magnet, Telekinesis and the Soul Collector never cause this message. |
| "Already assigned to another player's {species}" | A Cobblemon of another player has a binding of a machine role on the block. The message names its species, never its nickname. |
| "{target} already has 5 workers" | The container already has as many Magnet and Telekinesis Cobblemon, or the Experience Collector as many Soul Collectors, as `logistics.maxWorkersPerContainer` allows, 5 by default. With the key set to 1, the message is "{target} already has a worker". |
| "Select a Cobblemon first" | The selected Cobblemon is no longer yours, for example after a trade or a release. |
| "Destination must differ from the source" | The second click of a [Telekinesis](#telekinesis) binding is on its source container. |
| "Too far from its pasture" | The destination of a Telekinesis binding is more than 32 blocks from the pasture block on an axis. |

### What a binding does

- The binding of a machine reserves the target for its worker. The reservation holds while the worker sleeps
  and while Work Mode is off.
- A new binding of a machine takes the target away from an auto-assigned worker at once.
- The [Magnet](#magnet) and [Telekinesis](#telekinesis) share their containers. Up to 5 Cobblemon of these two
  roles together can use one container, for example a Magnet that fills a chest and a Telekinesis worker that
  empties it. Each binding keeps its own source and destination, and it takes one place at each container
  that it names. Such a binding reserves nothing, and it never blocks the worker of a machine on the same
  block. For example, a Stoker heats a furnace while a Telekinesis worker empties it. Each worker still needs
  its own free work spot. The server config key `logistics.maxWorkersPerContainer` changes the 5. The
  [Soul Collector](#soul-collector) shares its Experience Collector in the same way.
- A bound worker never moves to another target.
- The binding stays with the Cobblemon through server restarts.
- A bound worker that is Tired starts on its target after it has recovered. After each rest, a bound worker
  goes back to its target.
- If a bound worker cannot reach its target within 30 seconds, the action bar shows "{Cobblemon} cannot
  reach {target}". The worker keeps its binding, waits 5 minutes in Standby and then tries again.

### Clear a binding

Sneak and right-click a bound Cobblemon with the Work Leash. Any player who may control the pasture can clear
its workers' bindings, and a Cobblemon's own owner can always sneak and right-click that Cobblemon to clear its
binding even when the pasture is locked. The action bar shows "Cleared the binding of {Cobblemon}". A click with
the leash on your own Cobblemon or an active worker never opens Cobblemon's interaction wheel and never mounts
the Cobblemon.

A binding also clears in the cases below. The player who bound the Cobblemon then gets the chat message
"{Cobblemon} lost its work binding: {reason}". If that player is offline, the message waits for their next login. The
server keeps up to 10 such messages per player, the newest, and a server restart drops them.

| Case | Reason in the message |
| --- | --- |
| The target breaks or is replaced, is picked up with a Create wrench, or moves into a Create contraption. | its target was broken or replaced |
| The destination of a Telekinesis binding breaks or is replaced. | its destination was broken or replaced |
| The Cobblemon goes back to the PC or the party. | it left its pasture |
| The Cobblemon moves to another pasture. | it moved to another pasture |
| The Cobblemon is released. | it was released |
| The Cobblemon goes to a new owner, for example in a trade. | it has a new owner |
| The Cobblemon evolves into a form that no role on its target fits. | its new form cannot do the job |
| The pasture block breaks. | its pasture block is gone |
| An operator runs [`/cobblemondynamics unbind`](#commands) on its target. | an operator cleared it |

A binding stays when its target is in an unloaded chunk.

In a shared pasture, another player can bind one of their own Cobblemon to your block, and the binding then
reserves that block. Cobblemon lets only a Cobblemon's owner take it out of a pasture, so if that player does not
come back, ask an operator to run `/cobblemondynamics unbind` on the block.

### Flip a water wheel or a hand crank

Hold the Work Leash, then sneak and right-click a water wheel or a hand crank that a worker turns. Its
direction reverses at once. Any player who may currently control the worker's pasture (or, for Quick Work,
the Cobblemon's owner or an operator) can flip it. Each wheel and each crank keeps its own direction, also through
restarts and when another worker takes over.

The same click switches a fan that a Fan Catalyst works between blasting and smoking (see [Fan Catalyst
Fire](#fan-catalyst-fire)).

### While you hold the Work Leash

- A Work Stamina bar and a state icon show over each worker within 16 blocks of you. The client config key
  `hud.headBarRange` changes this distance.
- The targets of your own bound workers, and the bound targets of shared pastures that you may control, show an
  outline. Other players' targets show none.

## Quick Work

A party Cobblemon can work one block on demand, with no pasture and no Work Leash.

1. Select a party Cobblemon whose type fits a role, for example a Fire-type for a furnace.
2. Look at the block, up to 16 blocks away.
3. Press **R** to send the Cobblemon out, as you always do.

The Cobblemon walks to the block and works it, as a worker in a pasture does. Its Work Stamina drains while it works. The
action bar tells you when the work starts, and when and why it stops.

Quick Work uses the roles that a pasture gives out on its own: the Stoker, Wheel Driver, Cranker, Superheater,
Generator, Crystal Tender, Brew Stoker, Brewer, Cultivator and Harvester, and the Heater on Mekanism, also on the
machines of other mods. It also uses the Muse, whose role file opts in to Quick Work.
A pasture gives out the Freezer and the Sentry on its own too, but their role files opt out, so no Ice-type does Quick Work as a Freezer and no Dark-type does Quick Work as a Sentry. When only a
Work Leash role of the Cobblemon fits the block, for example Telekinesis for a Psychic-type at a chest, the action bar shows
"Chest needs the Work Leash". A Cobblemon with a Fairy type does Quick Work only as a Muse, because it is otherwise a healer.

### Quick Work at an enchanting table

Send out a Fairy-type while you look at an enchanting table. The Cobblemon waits by the table. While you have the table's
menu open, it adds its bonus, as a Muse with a Work Leash binding does (see [Muse](#muse)). It stays while you close
the table to fetch lapis or books, and it does not leave because the table needs no work. It stops for the other reasons
of [When Quick Work stops](#when-quick-work-stops), for example when you go more than 16 blocks away or recall it.

### When Quick Work does not start

The Cobblemon comes out as usual, with no work, and the action bar tells you why, when:

- another Cobblemon works the block already, or a Work Leash binding holds it
- the Cobblemon is Tired
- the block needs no work now, for example a furnace with nothing to smelt. A Muse at an enchanting table starts anyway
  and waits for the menu.
- the Cobblemon cannot reach the block
- you may not use the block, for example inside spawn protection, or in a land claim that does not let you right-click
  the block (see [Land claims](#land-claims))

### When Quick Work stops

The work stops for good when:

- you go more than 16 blocks from the block
- you recall the Cobblemon, or it faints
- the Cobblemon gets Tired. It then recovers in your party at the rate with no bed.
- the block breaks or changes, or a Work Leash binding takes it
- the block needs no work for 10 seconds, except at an enchanting table
- the Cobblemon cannot reach the block within 30 seconds
- you log out or go to another dimension
- the Cobblemon starts a battle
- you may no longer use the block, for example when you leave the party that owns its land claim, or when another player
  claims its chunk

The Cobblemon then follows you again. It does not look for other work. To work the block again, recall the Cobblemon and send
it out again while you look at the block.

## Land claims

Cobblemon Dynamics follows the land claims of three claim mods: FTB Chunks, Open Parties and Claims and MineColonies.
Each claim mod decides with its own rules who may use a block. A Cobblemon works a block in a land claim only if the claim
lets the right player right-click that block with an empty hand:

- **Quick Work** asks about you, the owner of the Cobblemon that you send out.
- **A Work Mode pasture** asks about the owner of the pasture (the player who placed the pasture block), the owner of
  that worker's Cobblemon, and, for a bound worker, the player who placed the binding. A worker can use a block in a
  claim when at least one of those players is allowed to right-click that block by every loaded claim mod, and roles
  that break or replace a block (the Harvester, the Lumberjack and the Freezer) also require that at least one of those
  players pass every loaded claim mod's block-break check across every broken block before the worker claims the target.
  This holds also while you are offline or in another dimension: your pasture and your pastured Cobblemon keep your
  rights when you log out, and never get more rights than those players have.

### What each claim mod allows

- **FTB Chunks.** The members of the team that owns the claim can use its blocks. Its allies can too, while the team's
  setting for block interaction is "allies", which is the default. A team can set it to "public" for every player, or to
  "private" for its members only.
- **Open Parties and Claims.** The owner of the claim can, and by default the members of the owner's party can too. The
  members of an allied party can only if the owner sets `claims.protection.exceptions.fullAccess` to `A` in the owner's
  player config.
- **MineColonies.** The ranks of the colony decide. By default, an Officer can use the blocks of the colony. A Friend can
  use a block with no inventory, but not a container such as a furnace. A player outside the colony has the Neutral rank.
  The Neutral and the Hostile rank can use neither. Huts need the rank's permission to access huts. An operator in
  creative mode can Quick Work in any colony, as that player's own click can, if the operator's permission level is at
  least the colony setting `permissionEventMinBypassPermLevel` (2 by default). A pasture gets no such exception.

Each claim mod applies its own rules, so allies differ between them. By default, an ally can use the machines in a land
claim of FTB Chunks, but not in a land claim of Open Parties and Claims.

### What a refusal does

- **Quick Work.** A refused send-out stays a normal one, and the action bar shows a message such as "You may not use
  Furnace". While the Cobblemon works, Quick Work checks your right again every 20 ticks (1 second), and the work stops
  when the right is gone.
- **Pastures.** A worker skips a target that none of its actors (the pasture's owner, the Cobblemon's owner or its
  binder) may use, and block-breaking roles (the Harvester, the Lumberjack and the Freezer) also skip any target that
  none of those actors may break before walking to it. Nobody gets a message for that. When the right ends, a worker
  lets go of the machine or the bed that it holds within 20 ticks. A Tired worker takes no bed that none of its actors
  may use, and rests where it stands if no other bed is free.
- **Work Leash bindings.** A binding to a block that none of those actors may use ends within 20 ticks, and the binder
  gets a chat message such as "Charmander lost its work binding: the owner of its pasture may not use its target". For
  Telekinesis, the destination counts too.

### Limits

- A pasture with no owner still checks each worker's Cobblemon owner and binder; an ownerless worker with no actor works
  no block in a land claim.
- If a claim mod fails with an error, for example after an update that changes its code, Quick Work refuses every order,
  and the pastures work no target, also outside land claims. The log holds one warning for each kind of error. Install a
  tested version of the claim mod, or a release of Cobblemon Dynamics that supports the installed one.
  [Modpack integration](modpack-integration.md#claim-mods) lists the tested versions.
- Other protection mods that only stop right-clicks do not see Quick Work or the pastures, because nobody clicks the
  block. A server owner can turn Quick Work off with `quickWork.enabled`. The keys `quickWork.targetRange` and
  `quickWork.leashRange` change the two distances of 16 blocks.

## Work Stamina

Work Stamina measures how long a worker can keep working. It goes from 0% to 100%.

### Drain and recovery

- A worker loses Work Stamina only while it is Working. In every other state, it recovers.
- A full drain takes 3 minutes of Working per level. A level 10 worker works for 30 minutes, and a level 100
  worker works for 5 hours. Legendary and mythical Cobblemon get no extra time.
- At night, a Cobblemon with the Dark type, as its first or its second type, loses half as much Work Stamina
  while it is Working, in any role. A level 10 Dark-type works for 60 minutes through the night, and a level 100
  Dark-type for 10 hours.
- A worker recovers as fast as it drains: from 0% to 100% in 3 minutes per level. A [bed](#beds) makes the
  recovery faster.
- Healers recover by their own rule (see [Healer recovery](#healer-recovery)).
- A Cobblemon starts at 100% when it first enters a pasture with Work Mode on. A level-up keeps the percentage.
- Work Stamina stays with the Cobblemon. Time in the PC, in a party or in an unloaded chunk counts as rest,
  at the rate with no bed. A change of the time of day changes no Work Stamina value.

### Tired

At 0%, a worker is Tired. A Tired worker takes no target until it is back at 100%.

- It walks to the nearest free bed in its work area and sleeps there.
- If no bed is free, or it cannot reach its bed within 30 seconds, it rests where it stands. It then
  recovers at the rate with no bed.
- An auto-assigned worker gives up its target at once, so another worker can take it.
- A bound worker keeps its binding. Its target stays reserved, and the worker goes back to it at 100%.
- A heal ends the rest early, because it sets the worker to 100% at once.

| Level | Working time from 100% to 0% | Recovery with no bed | Hay Bed | Wool Bed | Plush Bed | Starlit Bed |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 3 min | 3 min | 1.5 min | 1 min | 45 s | 22.5 s |
| 10 | 30 min | 30 min | 15 min | 10 min | 7.5 min | 3.75 min |
| 50 | 150 min | 150 min | 75 min | 50 min | 37.5 min | 18.75 min |
| 100 | 300 min | 300 min | 150 min | 100 min | 75 min | 37.5 min |

With no bed and no healer, a worker works half of the time at most. With a Starlit Bed, it works up to 8/9
of the time (88.9%).

### See Work Stamina

- **Pasture panel.** Each Cobblemon's row shows a Work Stamina bar and a state icon. The bar is green from
  50%, yellow from 25% and red below 25%. Hover over the bar or the icon to see "{N}% Work Stamina" and the
  state name. The panel updates the values every second. The client config key `hud.panelBars` hides the
  bars.
- **Head bars.** Hold the Work Leash in your main hand (see [Work Leash](#while-you-hold-the-work-leash)).
- **Command.** Operators can run `/cobblemondynamics stamina` (see [Commands](#commands)).

## Beds

A bed lets a Tired worker recover faster. A bed is a low block, 6/16 of a block high. A Cobblemon of any size
can lie on it.

| Bed | Tier | Recovery time | Recipe |
| --- | --- | --- | --- |
| Hay Bed | 1 | 1/2 | Shaped: 3 hay bales in a row over 3 planks of any wood. |
| Wool Bed | 2 | 1/3 | Shaped: a Hay Bed in the center, 4 wool blocks of any color on the edges and 4 iron ingots in the corners. |
| Plush Bed | 3 | 1/4 | Shaped: a Wool Bed in the center, 4 gold ingots on the edges and 4 diamonds in the corners. |
| Starlit Bed | 4 | 1/8 | Shapeless: 1 Plush Bed, 1 Nether Star and 4 Rare Candy. |

- Place beds inside the pasture's work area. A worker never uses a bed outside it.
- A Tired worker takes the nearest free bed. When two free beds are at the same distance, it takes the
  higher tier.
- A bed holds one worker at a time.
- A bed speeds up the recovery only while the worker lies on it.
- At 100%, the worker gets up and frees the bed.
- If a bed breaks under a sleeping worker, the worker rests where it stands, at the rate with no bed.
- Only Tired workers of pastures with Work Mode on use beds.
- A sleeping worker shows Cobblemon's sleep particles every 2 seconds, with no sound. A worker that rests
  where it stands shows them too.

The server config key `beds.speedFactors` changes the factor of each tier.

## Healers

Each Fairy-type in a pasture with Work Mode on is a healer, unless it has a binding. A healer restores the
Work Stamina of the other workers in its pasture.

### How a healer picks an ally

- It heals only Cobblemon in its own pasture. It never heals itself or a Fairy-type.
- In a pasture that several players share, it heals the other players' workers too, because a shared pasture
  works as one team.
- It picks the nearest Tired ally first.
- When no ally is Tired, it picks the ally with the lowest Work Stamina under 25%.
- A healer heals one ally at a time, and an ally gets one healer at a time.

### A heal

- The healer walks to within 2 blocks of the ally and heals it. The ally goes to 100% at once, whatever the
  levels of the two Cobblemon.
- Each heal costs the healer 25 points of its own Work Stamina. A healer starts a heal only with at least
  25%, and never while it is Tired.
- If the ally stops needing the heal before the heal completes, for example because it leaves the pasture,
  the heal stops at no cost.
- If the healer cannot reach the ally within 30 seconds, the heal stops at no cost. The healer then skips
  that ally for 5 minutes.
- A heal that takes the healer to 0% makes it Tired. It then goes to a bed like any worker.
- If Cobblemon has a Floral Healing action effect, the heal plays it. Otherwise, as on Cobblemon 1.8.4, the
  healer plays its special pose, if its model has one, and heal circles show on the ally. The heal plays no
  sound.

### Healer recovery

A healer recovers by the healer rule: from 0% to 100% in 4 × (300 − 270 × (L − 1) ÷ 99) minutes, where L is
its level. The time falls in a straight line from 1,200 minutes at level 1 to 120 minutes at level 100. A bed
divides it, as it does for any worker.

| Level | From 0% to 100% | One heal (25 points) |
| --- | --- | --- |
| 1 | 1,200 min | 300 min |
| 25 | about 938 min | about 235 min |
| 50 | about 665 min | about 166 min |
| 75 | about 393 min | about 98 min |
| 100 | 120 min | 30 min |

A Fairy-type with a binding, for example a [Muse](#muse), is a normal worker. It recovers by the worker rule
and heals no ally.

## Charge Cell

The Charge Cell is a block that stores Forge Energy (FE). It holds up to 50,000 FE.

- Each face of the cell takes FE. A [Generator](#generator) works a cell as it works any block that takes FE, so a
  Generator next to a cell charges it.
- Every tick, the cell pushes its FE into the blocks around it that take FE. Each of them gets an equal share. When a
  block takes less than its share, the others get the rest.
- Two cells side by side share their FE until both hold the same amount. FE never moves from a cell into a cell that
  holds more, so it does not flow back and forth between cells.
- A comparator reads how full the cell is: 0 when the cell is empty, 1 to 14 while it holds some FE, and 15 when it is
  full.
- When you break a cell, its item keeps the FE. The tooltip of the item shows it, for example "12,345 / 50,000 FE". The
  cell that you place from the item holds that FE again. An explosion drops the cell with its FE too, and so does a
  break in creative mode while the cell holds FE.

| Item | Recipe |
| --- | --- |
| Charge Cell | Shaped: a Thunder Stone (`cobblemon:thunder_stone`) in the center, redstone dust above and below it, and 6 copper ingots in the side columns. |

## Experience Collector

The Experience Collector is a block that stores experience (XP). It holds up to 100,000 XP, enough to take a
player from level 0 to level 166. The server config key `experienceCollector.capacity` sets the limit. A
[Soul Collector](#soul-collector) fills it with the XP orbs of its pasture's work area.

- When you place the collector, its front turns toward you, as the front of a furnace does. Its back and its
  bottom face away from you.
- A comparator reads how full the collector is: 0 when it is empty, 1 to 14 while it holds some XP, and 15 when
  it is full.
- When you break the collector, its item keeps the XP. The tooltip of the item shows it, for example "12,345 /
  100,000 XP". The collector that you place from the item holds that XP again. An explosion drops the collector with
  its XP too, and so does a break in creative mode while the collector holds XP.
- A collector that holds more XP than a lowered limit keeps its XP. It takes no more XP until it holds less.
- Right-click the collector to open its screen. The screen shows the stored XP in points, and the level that a
  player at level 0 would reach with it. Press **Collect experience** to take all the stored XP. Anyone who can
  open the collector can collect, as anyone who can open a chest can take its items. A land claim mod that keeps
  you out of a chest keeps you out of the collector too.
- The back and the bottom of the collector are outputs for pipes. Pipes drain the XP as a fluid, and they cannot
  fill the collector. With Create: Enchantment Industry installed, the fluid is its liquid experience at 1 mB per
  XP. Otherwise it is the first XP fluid of the tag `c:experience` at 20 mB per XP, for example the XP of
  Sophisticated Core. A pipe takes whole points of XP only. With no XP fluid installed, the outputs offer no fluid,
  and the button still works.
- With experiencelib installed, the back and the bottom also offer its XP capability, so an Applied Experienced
  import bus takes the XP into an ME network.

| Item | Recipe |
| --- | --- |
| Experience Collector | Shaped: iron ingots in the 4 corners, glass in the top middle and on both sides of the middle row, a block of lapis lazuli in the centre, and a hopper in the bottom middle. |

## Archaeological Site

The Archaeological Site is a block of packed sand with a fossil in it. A Ground-type
[Archaeologist](#archaeologist) digs it for archaeology loot: the items of the vanilla archaeology sites and the
fossils, evolution items and seeds of Cobblemon. After a dig the site is excavated, and it is ready again after
4 hours of game time. You can place as many sites as you like.

- Only a Cobblemon digs a site. A brush in your hand or in a dispenser does nothing to it, and the site never falls.
- A dig finds an item 1 time in 2. Of the items found, 1 in 100 is rare: a Cobblemon fossil or an item of the
  rare trail ruins. Loot drops beside the site, on the side of the worker, so a [Magnet](#magnet) collects it.
- The biome of the site picks the loot: a snowy or cold biome and a cold ocean give the loot of the cold ocean
  ruins, an ocean or a beach the loot of the warm ocean ruins, and a desert or badlands the loot of the desert
  temple and the desert well. Any other biome gives the loot of the trail ruins. Each biome also has the Cobblemon
  fossil sites of its kind. Build sites in more than one biome for more kinds of loot.
- The time passes while the chunk of the site is unloaded, but not while the server is stopped. The server config key
  `archaeologySite.regenTicks` sets the time (288,000 ticks by default).
- A shovel breaks a site quickly. A broken excavated site keeps the time that it has left on its item, so the site
  that you place from the item is excavated for the same time. A ready site drops a plain item.
- With Jade installed, the tooltip of a site shows "Ready" or the time until it is ready.

| Item | Recipe |
| --- | --- |
| Archaeological Site | Shapeless: any 2 pottery sherds (the tag `#minecraft:decorated_pot_sherds`, which holds the sherds of Cobblemon too), 1 brush, 3 sand and 3 gravel. Any sand of the tag `#c:sands`, red sand included, and any gravel of the tag `#c:gravels` works. |

## Farming

Two roles work crops. A Ground-type is a Cultivator: it grows crops with the effect of bone meal. A Grass-type is a
Harvester: it harvests fully grown crops and replants them. Both work vanilla crops, Cobblemon's crops and berry trees,
and the crops of many other mods. All farming work is silent.

### The Cultivator

The Cultivator uses no bone meal item. Each growth use costs 100 ticks of Work Stamina, on top of the drain of work, so
a Cultivator tires faster than other workers. A worker applies ceil(30 × L ÷ 100) uses per minute, where L is its level:
1 at level 1, 15 at level 50 and 30 at level 100. Green sparkles show each use. The Cultivator stops when the crop is
fully grown, where the Harvester starts. When 20 uses in a row change nothing, for example on rice under a blocked
cell, that worker leaves the crop alone for 5 minutes.

### The Harvester

The Harvester harvests a fully grown crop 20 ticks after it starts work. The harvest drops on the ground beside the
crop, on the side that faces the worker. A Steel-type [Magnet](#magnet) bound to a chest of the same pasture collects
the drops. A crop that the harvest breaks is replanted from its own drops: one seed or one crop item leaves the harvest.
With no such item in the drops, the cell stays empty and every item drops. A bush, a vine or a tree fruit keeps its
plant, and only the fruit comes off. A Harvester never takes an apricorn: a Bug and Flying [Picker](#picker) picks
apricorns.

### Crop to crop, or one crop with the Work Leash

With no binding, a farming worker goes crop to crop. It leaves a crop as soon as its work there is done, and a later
scan gives it the nearest crop that needs it. To keep a worker on one crop, bind it to the crop with the Work Leash. A
bound Cultivator waits in Standby while its crop is fully grown, and grows the crop again after the harvest. A bound
Harvester waits until the crop is fully grown again. One crop takes one Cultivator and one Harvester at the same time,
auto-assigned or bound. A harvest by hand leaves the cell empty above the farmland. The binding stays, so the worker
goes on when you plant the crop again.

A Cobblemon of both types, such as Torterra, binds to a crop in the role of its primary type. A Quick Work order of such
a Cobblemon takes the role that the aimed crop needs. That is the Harvester at a fully grown crop, and the Cultivator at a
growing crop.

A worker that the work engine directs never tramples farmland. A Harvester also asks the land claim checks in the tick
of each harvest. A harvest that breaks a block also asks each claim mod whether its player may break that block. See
[Land claims](#land-claims).

### Which crops

The block tag `#cobblemon_dynamics:cultivator_targets` names the blocks that a Cultivator grows, and
`#cobblemon_dynamics:harvester_targets` names the blocks that a Harvester harvests. Both hold `#minecraft:crops`, so the
crops of each mod that tags its crops are in them. A server can add blocks to the tags with a data pack. The
[modpack integration page](modpack-integration.md#farming-roles) lists the crops of each supported mod and the adapter
tags that decide how a crop is harvested.

## Roles

A role is a job that Cobblemon of some types do on one kind of block. Auto-assigned workers take the roles
marked "Auto". The roles marked "Work Leash" need a binding. The numbers below are the defaults of the
built-in role files. A server can change them with a data pack (see [Role files](#role-files)).

| Role | Role id | Types | Target | Assignment | Needs |
| --- | --- | --- | --- | --- | --- |
| [Stoker](#stoker) | `cobblemon_dynamics:stoker` | Fire | Furnace, smoker, blast furnace, Cobblemon's Campfire Pot | Auto | |
| [Wheel Driver](#wheel-driver) | `cobblemon_dynamics:wheel_driver` | Water | Water wheel, large water wheel | Auto | Create |
| [Cranker](#cranker) | `cobblemon_dynamics:cranker` | Fighting, Normal | Hand crank | Auto | Create |
| [Superheater](#superheater) | `cobblemon_dynamics:superheater` | Dragon | Blaze Burner with a blaze | Auto | Create |
| [Generator](#generator) | `cobblemon_dynamics:generator` | Electric | A block that accepts Forge Energy | Auto | |
| [Crystal Tender](#crystal-tender) | `cobblemon_dynamics:crystal_tender` | Rock | Budding amethyst, budding tumblestones, AE2 budding certus quartz | Auto | |
| [Brew Stoker](#brew-stoker) | `cobblemon_dynamics:brew_stoker` | Fire | Brewing stand | Auto | |
| [Brewer](#brewer) | `cobblemon_dynamics:brewer` | Poison | Brewing stand | Auto | |
| [Cultivator](#cultivator) | `cobblemon_dynamics:cultivator` | Ground | A crop that bone meal grows | Auto | |
| [Harvester](#harvester) | `cobblemon_dynamics:harvester` | Grass | A fully grown crop | Auto | |
| [Archaeologist](#archaeologist) | `cobblemon_dynamics:archaeologist` | Ground | An Archaeological Site that is ready, after any free Cultivator target | Auto | |
| [Picker](#picker) | `cobblemon_dynamics:picker` | Bug and Flying, both | A ripe apricorn | Auto, never the Work Leash | |
| [Freezer](#freezer) | `cobblemon_dynamics:freezer` | Ice | A water source under air | Auto, no Quick Work | |
| [Sentry](#sentry) | `cobblemon_dynamics:sentry` | Dark | Its own pasture's work area | Auto, no Quick Work, never the Work Leash | |
| [Pump](#pump) | `cobblemon_dynamics:pump` | Water | A block that accepts water, cauldron, farmland | Work Leash | |
| [Muse](#muse) | `cobblemon_dynamics:muse` | Fairy | Enchanting table | Work Leash | |
| [Telekinesis](#telekinesis) | `cobblemon_dynamics:telekinesis` | Psychic | Two containers: a source and a destination | Work Leash | |
| [Magnet](#magnet) | `cobblemon_dynamics:magnet` | Steel | A container | Work Leash | |
| [Fan Catalyst Fire](#fan-catalyst-fire) | `cobblemon_dynamics:fan_catalyst_fire` | Fire | Encased fan that faces sideways | Work Leash | Create |
| [Fan Catalyst Water](#fan-catalyst-water) | `cobblemon_dynamics:fan_catalyst_water` | Water | Encased fan that faces sideways | Work Leash | Create |
| [Fan Catalyst Ghost](#fan-catalyst-ghost) | `cobblemon_dynamics:fan_catalyst_ghost` | Ghost | Encased fan that faces sideways | Work Leash | Create |
| [Tailwind](#tailwind) | `cobblemon_dynamics:tailwind` | Flying | Windmill bearing | Work Leash | Create |
| [Lumberjack](#lumberjack) | `cobblemon_dynamics:lumberjack` | Bug | A tree, a sapling | Work Leash | |
| [Soul Collector](#soul-collector) | `cobblemon_dynamics:soul_collector` | Ghost | Experience Collector | Work Leash | |
| [Heater](#heater) | `cobblemon_dynamics:heater_mekanism`, `cobblemon_dynamics:heater_pneumaticcraft` | Fire | A heat block of Mekanism or PneumaticCraft | Auto on Mekanism, Work Leash on PneumaticCraft | Mekanism or PneumaticCraft |

Many roles also work the machines of other mods, each with a role file that loads only with its mod. The
role sections below describe them, and [Other mods](#other-mods) lists them by mod.

Level changes the output of the Generator, the Pump, the Muse, Telekinesis, the Magnet, Tailwind, the
Cultivator, the Lumberjack, the Freezer, the Soul Collector and the Heater, and the Work Stamina that a dig of the
Archaeologist costs. The Superheater superheats only
from level 50, and the Stoker works the blast furnaces of Immersive Engineering and Railcraft Reborn only from
level 50. Every other role works the same at every level.

### Stoker

**Types:** Fire. **Level:** any, and the furnace cooks faster with level. **Move:** Ember.

**Target:** a furnace, a smoker, a blast furnace, a modded furnace that extends the vanilla furnace, or
Cobblemon's Campfire Pot.

The Stoker keeps its furnace lit, as if it burned coal, while the furnace has an item to smelt and room for
the result. It lights an unlit furnace. It never takes fuel from the fuel slot, and the flame gauge stays
full while the furnace cooks. When the Stoker stops, the furnace goes back to its own fuel within 2 ticks.

A Stoker of a higher level also makes the furnace cook faster. The furnace cooks at S × M times its own speed,
where S = 8^((L − 1) ÷ 99) for a level L from 1 to 100, and M is the worker's
[combined multiplier](#multipliers-and-traits). The furnace still finishes at most one item per tick.

| Level | 1 | 25 | 50 | 75 | 100 | 100, legendary |
| --- | --- | --- | --- | --- | --- | --- |
| Speed | 1× | 1.66× | 2.8× | 4.73× | 8× | 16× |
| Ticks per vanilla item | 200 | 121 | 71 | 42 | 25 | 13 |

On Cobblemon's Campfire Pot, the Stoker works while a recipe cooks with the lid closed. The pot cooks at
2 × S × M times its own speed, so a level 1 Stoker finishes each dish in about half the time. An empty pot and a
pot with an open lid need no work.

**Role file parameters:** `max_speed_multiplier` (8.0), the speed S of a level 100 Stoker.

The Stoker never works a block of the tag `#cobblemon_dynamics:stoker/never`. By default it holds the Freezer of
the Aether, which extends the vanilla furnace but burns Icestone to make ice.

The Stoker also fuels the machines of the mods below, each through its own role file. On each machine, it gives
free fuel at the machine's own speed, one machine per worker. The machine never takes fuel from its fuel slot
while the Stoker works, and it goes back to its own fuel when the Stoker stops.

#### Immersive Engineering

**Role id:** `cobblemon_dynamics:stoker_immersiveengineering`. **Needs:** Immersive Engineering.
**Assignment:** Auto.

The Stoker fuels the alloy kiln at any level, and the crude and the improved blast furnace from level 50. A
click on any block of the furnace names the whole furnace. The furnace runs at its own speed, and it never
takes fuel from its fuel slot while the Stoker works. The preheaters of an improved blast furnace still need
their own power. A Stoker leaves a furnace that has nothing to smelt or no room for the result, and comes
back when it has.

**Role file parameter:** `blast_furnace_min_level` (50).

#### Mekanism

**Role id:** `cobblemon_dynamics:stoker_mekanism`. **Needs:** Mekanism. **Assignment:** Auto.

The Stoker keeps a Fuelwood Heater burning without fuel, at the heater's own 400 J/t of heat. It works only
while a block beside the heater takes Mekanism heat, such as a thermodynamic conductor, because the heat goes
nowhere otherwise. The heater never takes fuel from its fuel slot while the Stoker works.

#### Railcraft Reborn

**Role id:** `cobblemon_dynamics:stoker_railcraft`. **Needs:** Railcraft Reborn. **Assignment:** Auto.

From level 50, the Stoker fuels a blast furnace while it has iron to smelt and room for the steel and the
slag. A click on any brick names the whole furnace, and the furnace never takes fuel from its fuel slot while
the Stoker works.

**Role file parameter:** `blast_furnace_min_level` (50).

#### Railcraft Reborn boilers

**Role id:** `cobblemon_dynamics:stoker_railcraft_boiler`. **Needs:** Railcraft Reborn. **Assignment:** Work
Leash only, so that no worker lights a boiler that you never fueled.

The Stoker fuels a solid-fueled boiler at any level. Bind one Fire-type with the Work Leash to each block of
the boiler's firebox: a boiler of 1 tank has 1 firebox block, a 2 × 2 boiler 4 and a 3 × 3 boiler 9. The
workers fuel the boiler together, and only while every firebox block has its worker at work. Then the boiler
burns no fuel from its fuel slot. With a firebox block short of its worker, the others wait in Standby and
the boiler burns its own fuel. The workers also wait while less than half of the boiler's tank holds water,
because Railcraft blows up a hot boiler that gets water into an empty tank. When the workers stop, the boiler
burns its own fuel again within one fuel step: 16 ticks at low pressure and 8 at high pressure.

#### PneumaticCraft

**Role id:** `cobblemon_dynamics:stoker_pneumaticcraft`. **Needs:** PneumaticCraft: Repressurized.
**Assignment:** Auto.

The Stoker fuels an Air Compressor or an Advanced Air Compressor with no fuel item. It gives the compressor's
base burn rate: 1 burn tick per tick for the Air Compressor and 5 for the Advanced Air Compressor, which runs a
compressor with no Speed Upgrade at its full rate. Speed Upgrades burn more than that, so they still take
fuel from the fuel slot. The flame gauge stays full while only the Stoker's fuel burns. The Stoker works only
while its redstone setting lets the compressor run, and while the air of the compressor's next tick keeps the
pressure below the lowest danger pressure of the compressor and the machines connected to it. Air spreads
into connected machines with no tier check, so a tier 1 machine beside a tier 2 compressor stops the Stoker
below 5 bar. When the Stoker stops, the compressor goes back to its own fuel within 2 ticks.

#### Iron Furnaces

**Role id:** `cobblemon_dynamics:stoker_ironfurnaces`. **Needs:** Iron Furnaces. **Assignment:** Auto.

The Stoker keeps each furnace of Iron Furnaces lit, from the copper furnace to the million furnace, at the
furnace's own speed. A copper furnace smelts an item in 180 ticks and a netherite furnace in 5, so a fast furnace
saves much more fuel than a vanilla one. The Stoker works only while the furnace's own recipe check passes, and
only while the furnace runs as a furnace: a furnace with the Factory augment or the Generator augment is no target.

#### Cooking for Blockheads

**Role id:** `cobblemon_dynamics:stoker_cookingforblockheads`. **Needs:** Cooking for Blockheads.
**Assignment:** Auto.

The Stoker keeps an Oven lit at the oven's own rate while one of its 9 slots cooks, and the flame gauge stays
full. An oven with a Heating Unit also takes Forge Energy, which a [Generator](#generator) gives.

#### Forbidden & Arcanus

**Role id:** `cobblemon_dynamics:stoker_forbidden_arcanus`. **Needs:** Forbidden & Arcanus. **Assignment:** Auto.

The Stoker keeps a Clibano lit while it can smelt, 100 ticks for each item. A click on any block of the
3 × 3 × 3 Clibano names the whole Clibano. The Stoker gives the burn of normal fire only, so soul fire and
enchanted fire still take your own fuel.

#### Cobblemon Incubator

**Role id:** `cobblemon_dynamics:stoker_cobblemon_incubator`. **Needs:** Cobblemon Incubator, with Cobbreeding.
**Assignment:** Auto.

A Fire-type keeps an Egg Incubator warm. An incubator with no Speed Upgrade then counts its egg down at the
speed of one Speed Upgrade. An incubator that has a Speed Upgrade gains nothing, so a worker gives at most one
upgrade. The Stoker works an incubator only while the incubator counts an egg down: not while an Analyse Upgrade
holds the egg, and not while the incubator's filter refuses the egg. Where the incubator's config turns Speed
Upgrades off (`speedUpgradeEnabled`), the Stoker gives no speed either and leaves the incubator alone. When the
Stoker stops, the incubator goes back to its own speed at once.

#### Ars Nouveau

**Role id:** `cobblemon_dynamics:stoker_ars_nouveau`. **Needs:** Ars Nouveau. **Assignment:** Auto.

The Stoker gives a Volcanic Sourcelink the Source of one coal every 1,600 ticks of Working, as a vanilla furnace
burns one coal in 1,600 ticks. It works only while the sourcelink takes Source and no redstone signal turns it off.

**Role file parameter:** `interval_ticks` (1,600).

### Wheel Driver

**Types:** Water. **Level:** any. **Move:** Water Gun, aimed at the wheel's axle. **Needs:** Create.

**Target:** a water wheel or a large water wheel. A large water wheel is one target.

The Wheel Driver turns a wheel that has no water, as if water flowed through it. A small wheel turns at
8 RPM with 256 SU, and a large wheel at 4 RPM with 512 SU. Create's goggles show the capacity. The Wheel
Driver works only while no real water turns the wheel. Next to a wheel that real water turns, it waits in
Standby and uses no Work Stamina. When the Wheel Driver stops, the wheel stops within 2 ticks.

A new wheel turns in Create's positive direction. To reverse it, [flip it with the Work
Leash](#flip-a-water-wheel-or-a-hand-crank).

#### Immersive Engineering

**Role id:** `cobblemon_dynamics:wheel_driver_immersiveengineering`. **Needs:** Immersive Engineering.
**Assignment:** Auto.

The Wheel Driver turns a watermill that has no water, with the torque of an optimized overshot wheel, so a
Kinetic Dynamo on the wheel gives power. It works only while no real water turns the wheel, and only while a
Kinetic Dynamo takes the wheel's power: beside the wheel on its axle, or past at most 2 more wheels of the row,
which Immersive Engineering adds together. To reverse the wheel, flip it with the Work Leash as a Create wheel.
The wheel keeps its direction through restarts.

**Role file parameter:** `virtual_torque` (29.5), at most the torque of an optimized overshot wheel.

### Cranker

**Types:** Fighting, Normal. **Level:** any. **Move:** Pound. **Needs:** Create.

**Target:** a hand crank. A valve handle is not a target, because Create turns it only by a fixed angle.

The Cranker turns its crank every 5 ticks, so the crank never stops. The crank gives 32 RPM with 256 SU. A
crank always needs work, so a Cranker works without a break until it is Tired. Its work spot is at most 2
blocks from the crank.

A new crank turns in Create's positive direction. To reverse it, [flip it with the Work
Leash](#flip-a-water-wheel-or-a-hand-crank).

With Create: Connected installed, the Cranker also turns its Crank Wheel and Large Crank Wheel, as it turns a hand
crank.

#### AE2

**Role id:** `cobblemon_dynamics:cranker_ae2`. **Needs:** AE2. **Assignment:** Auto.

The Cranker works an AE2 crank on a machine that a crank powers, such as a Charger or an Inscriber, also the
machines of ExtendedAE. It gives the machine one turn every 18 ticks while the machine can take one, as a player at
the crank does. The AE2 crank charges its machine, but it does not turn on screen.

**Role file parameter:** `interval_ticks` (18).

### Superheater

**Types:** Dragon. **Level:** kindles below level 50, superheats from level 50. **Move:** Dragon Breath.
**Needs:** Create.

**Target:** a Blaze Burner that holds a blaze. An empty Blaze Burner is not a target.

Below level 50, the Superheater keeps the burner kindled, as coal does. Under a boiler, the burner then
counts 1 heat. From level 50, the Superheater keeps the burner superheated, as a Blaze Cake does. Under a
boiler, the burner then counts 2 heat.

The Superheater works only while a block that uses the burner's heat sits directly on top of the burner: a
block of the tag `#cobblemon_dynamics:superheater/heat_users`. By default it holds Create's basin and fluid tank,
the cooking pot and the skillet of Farmer's Delight (through Create: Central Kitchen), the distillation tank of
Create: Diesel Generators and the heat pipe of Create: New Age. Create's own check also counts the Fluid Vessel
of Create: Connected. The Superheater never works a creative Blaze Burner, whose heat a worker cannot change. It
never changes the burner's own fuel. When it stops, the burner goes back to the heat of its own fuel within 2
ticks.

Only Dragon-types heat Blaze Burners. A Fire-type with no Dragon type never works a burner, and the Work Leash
cannot bind it to one.

**Role file parameters:** `heat` (`seething`), `min_level` (50) and `below_min_level_heat` (`kindled`).

#### Create Crafts & Additions

**Role id:** `cobblemon_dynamics:superheater_createaddition`. **Needs:** Create Crafts & Additions.
**Assignment:** Auto.

**Target:** a Liquid Blaze Burner.

The Superheater heats a Liquid Blaze Burner as it heats a Blaze Burner: kindled below level 50 and superheated
from level 50, while a block of the tag of heat users sits on top of it. The burner keeps its own liquid fuel, and
the Superheater works only while its heat is above the heat of that fuel. When it stops, the burner goes back to
the heat of its own fuel. The role file has the same parameters as the Superheater's.

### Generator

**Types:** Electric. **Level:** the output grows with level. **Move:** Thunder Shock.

**Target:** any block that accepts Forge Energy through NeoForge's energy capability. This includes the AE2
machines that accept FE, such as the Energy Acceptor.

The Generator pushes round(M × g(L)) FE per tick into its target, where L is its level and M is its
[combined multiplier](#multipliers-and-traits), which is 2 for a legendary or mythical Cobblemon with no other
trait. The curve has a knee at level 75: g(L) = 31^((L − 1) ÷ 74) up to level 75, and
g(L) = 31 × (20,700 ÷ 31)^((L − 75) ÷ 25) above it, about 1.3 times more for each level.

| Level | FE per tick | Legendary or mythical |
| --- | --- | --- |
| 1 | 1 | 2 |
| 25 | 3 | 6 |
| 50 | 10 | 19 |
| 75 | 31 | 62 |
| 80 | 114 | 228 |
| 85 | 418 | 836 |
| 90 | 1,535 | 3,070 |
| 95 | 5,637 | 11,274 |
| 100 | 20,700 | 41,400 |

A small AE2 network needs 2 or 3 level 75 Generators. A level 100 Generator runs about 10 large AE2 networks.

The Generator pushes through the face of the target nearest to it that accepts energy. It stores no energy,
so any FE that the target refuses is lost. To keep FE for later, let the Generator charge a
[Charge Cell](#charge-cell). It works only while the target can take more energy. Next to a
full target, it waits in Standby. An AE2 Energy Acceptor converts the FE at AE2's own ratio.

**Role file parameters:** `base_fe_per_tick` (1), `knee_level` (75), `knee_fe_per_tick` (31), `max_fe_per_tick`
(20700), `rare_multiplier` (2.0) and `rare_labels` (`legendary`, `mythical`). A role file without `knee_level`
uses the single curve round(m × base × (max ÷ base)^((L − 1) ÷ 99)) of 2.0.

#### Generator Healing Machine

**Role id:** `cobblemon_dynamics:generator_healing_machine`. **Assignment:** Auto.

**Target:** a Cobblemon Healing Machine.

The Generator recharges the Healing Machine at 4 × L ÷ 100 times the machine's own rate, where L is its level, on
top of the machine's own recharge. With Cobblemon's default config, a machine recharges its 6 charges in 900
seconds by itself. A level 100 Generator adds 4 times that, so the machine refills 5 times as fast, in 180
seconds. The Generator works only while the machine holds less than its maximum charge and recharges by itself,
so not while a player heals at it. It leaves the last step of a charge to the machine, which then shows its full
charge.

**Role file parameter:** `recharge_multiplier_at_level_100` (4).

### Crystal Tender

**Types:** Rock. **Level:** any. **Move:** Rock Throw.

**Target:** a block in the tag `#cobblemon_dynamics:crystal_tender_targets`. It holds `#c:budding_blocks`, with
budding amethyst, Cobblemon's crystal core and, with AE2, budding certus quartz. It also holds Cobblemon's nine
budding tumblestones, the budding citrine of Unusual End and the corundum blocks of Quark. The budding blocks of
GeOre and the entro budding blocks of ExtendedAE are in `#c:budding_blocks`, so they are targets too.

The Crystal Tender gives its target 1 extra random tick every 10 ticks, as one AE2 Growth Accelerator does.
It works only while a face of the block can still grow a bud. A full type gem cluster on Cobblemon's crystal
core counts as grown.

- A budding tumblestone grows only by Cobblemon's own rule: while lava or a magma block lies within 1 block of
  it, and until it reaches its last stage. The Crystal Tender works it only then.
- The budding citrine of Unusual End grows only with a worker. The Crystal Tender grows it on 1 extra tick in 5,
  the pace of budding amethyst, and only into air.
- If 200 extra ticks in a row change no block of the target or of its faces, the worker leaves that target for
  6,000 ticks. That covers a block that grows only in some places, such as Quark's corundum above y 24.

**Role file parameters:** `interval_ticks` (10), `scheduled_tick_one_in` (5), `stall_after_unchanged_ticks`
(200) and `stall_wait_ticks` (6,000).

### Brew Stoker

**Types:** Fire. **Level:** any. **Move:** Ember.

**Target:** a brewing stand.

The Brew Stoker keeps the stand fueled, as if it held blaze powder. It works only while the stand holds an
ingredient that can brew at least one of its bottles. It never takes blaze powder from the fuel slot. When
it stops, the stand never has more fuel than it had before the Brew Stoker started.

A brewing stand takes one worker: a Brew Stoker or a Brewer. A Cobblemon that fits both roles, for example a
Fire and Poison type, works a stand as a Brew Stoker.

### Brewer

**Types:** Poison. **Level:** any. **Move:** Poison Gas.

**Target:** a brewing stand.

The Brewer makes each brew finish in 200 ticks (10 seconds), not 400 ticks. It works only while a brew runs.
It never changes the stand's fuel, so the stand needs its own blaze powder.

#### Iron's Spells 'n Spellbooks

**Role id:** `cobblemon_dynamics:brewer_irons_spellbooks`. **Needs:** Iron's Spells 'n Spellbooks.
**Assignment:** Auto.

**Target:** an Alchemist Cauldron.

The Brewer makes each item in the cauldron cook twice as fast: 51 ticks, not 101. It works only while an item
cooks. The cauldron itself finishes each item, as it does with no worker.

**Role file parameter:** `extra_steps_per_tick` (1).

### Cultivator

**Types:** Ground. **Level:** the pace grows with level. **Move:** Mud Sport.

**Target:** a crop in the tag `#cobblemon_dynamics:cultivator_targets` that bone meal can grow. See [Farming](#farming).

A Ground-type gives its crop the effect of bone meal, with no bone meal item. Each use costs 100 ticks of Work
Stamina, on top of the drain of work. A worker applies ceil(30 × L ÷ 100) uses per minute, where L is its
level: 1 at level 1, 15 at level 50 and 30 at level 100. Green sparkles show each use, with no sound. The
Cultivator stops when the crop is fully grown.

**Role file parameters:** `uses_per_minute_at_level_100` (30) and `stamina_ticks_per_use` (100).

The Cultivator's tag also holds `#minecraft:saplings`, so a Ground-type grows saplings in its work area. With a
bound [Lumberjack](#lumberjack) on the same sapling, the two run a wood line. It never works a block of the tag
`#cobblemon_dynamics:cultivator/never`. By default it holds the crops of Mystical Agriculture, which bone meal never
grows.

#### Botany Pots

**Role id:** `cobblemon_dynamics:cultivator_botanypots`. **Needs:** Botany Pots. **Assignment:** Auto.

**Target:** any Botany Pots pot with a crop, of any pot type except a waxed pot.

The Cultivator gives the pot the growth of one bone meal on each use, as a player's bone meal does: a random 400
to 600 ticks, never past 20 ticks before the crop is grown, and then a cooldown of 20 ticks. Its pace and its Work
Stamina cost are those of the Cultivator on a crop. The pot shows green sparkles with no sound. A pot takes one
Cultivator and one Harvester at the same time.

### Harvester

**Types:** Grass. **Level:** any. **Move:** Razor Leaf.

**Target:** a fully grown crop in the tag `#cobblemon_dynamics:harvester_targets`. A Harvester never takes an
apricorn. See [Farming](#farming).

A Grass-type harvests its crop 20 ticks after it starts work. The harvest drops on the ground, on the side of
the crop that faces the worker. A crop that the harvest breaks is replanted from its own drops: one seed, or one
crop item, leaves the harvest. A bush or a vine keeps its plant, and only its fruit comes off. The harvest makes
no sound.

**Role file parameter:** `harvest_ticks` (20).

#### Botany Pots

**Role id:** `cobblemon_dynamics:harvester_botanypots`. **Needs:** Botany Pots. **Assignment:** Auto.

**Target:** a basic Botany Pots pot whose crop is grown. A hopper pot harvests itself, so a Harvester never takes
one.

The Harvester harvests the pot 20 ticks after it starts work, as a player's click does: the crop's harvest drops
out of the side of the pot that faces the worker, and the crop starts to grow again. The seed and the soil stay in
the pot. The harvest makes no sound.

### Picker

**Types:** Bug and Flying, both. **Level:** the area grows with level. **Move:** Bug Bite. **Assignment:** Auto
only, never the Work Leash.

**Target:** a ripe apricorn on its tree inside the work area: an apricorn at its last stage of growth. A block of the
tag `#cobblemon_dynamics:picker_targets` counts too when its `age` is at its largest value. The tag holds Cobblemon's
apricorns, and a data pack can add the tree fruit of other mods to it.

A Cobblemon that is Bug-type and Flying-type, such as Butterfree, Beautifly or Scyther, picks ripe apricorns on its
own. A Cobblemon with only one of the two types never picks. The Picker picks its apricorn 20 ticks after it starts
work, as your right click does: the apricorn comes off the tree and falls to the ground, and its stem stays on the
leaves and grows a new apricorn. Pick up the apricorns yourself, or bind a Steel-type [Magnet](#magnet) to a chest of
the same pasture to collect them. Each pick also takes one more ripe apricorn next to its target for each 10 levels,
up to 10 more, nearest first. The pick makes no sound.

The Work Leash never binds a Picker. A Bug and Flying Cobblemon that you bind to a tree is a
[Lumberjack](#lumberjack), and a click on an apricorn shows "{Cobblemon} works here on its own, with no Work Leash".
A Quick Work order at a ripe apricorn makes the Cobblemon a Picker for that pick. No other role takes an apricorn.

The Picker asks the land claim checks of each apricorn in the tick of its pick, and also asks each claim mod whether
its player may break that block. A refused apricorn waits 6,000 ticks. See [Land claims](#land-claims).

**Role file parameters:** `harvest_ticks` (20), `levels_per_extra_crop` (10) and `max_extra_crops` (10). The role
file sets `"type_match": "all"`, so a Cobblemon needs both types, and `"leash": false`, so no leash binds it.

### Archaeologist

**Types:** Ground. **Level:** the cost of a dig falls with level. **Move:** Bulldoze, with the dust of Sand Attack.
**Assignment:** Auto.

**Target:** an [Archaeological Site](#archaeological-site) that is ready.

A Ground-type digs a site for 60 ticks, then rolls the site's loot, drops it beside the site on its own side and
leaves the site excavated. Dust flies from the worker to the site, with no sound. An empty roll excavates the site too.
At an excavated site the worker waits in Standby, and it moves to a ready site after 10 seconds.

**Crops first.** A Ground-type is also a [Cultivator](#cultivator). While it has a free crop that needs to grow in its
work area, or a free pot of Botany Pots, it takes the crop and leaves the sites alone, even a nearer site. When every
crop is fully grown, it digs. A Work Leash binding to a site keeps the worker at the site, and Quick Work at a site
makes the Cobblemon an Archaeologist for that order.

**Work Stamina.** Each dig costs a large share of Work Stamina once, at its end, on top of the drain of work. The share
falls with level, from 75% at level 1 to 25% at level 100, and the worker's [trait multiplier](#progression) divides
it. A Majestic worker and a Dark-type at night pay less, as they do for every role. The multiplier never makes a dig
faster.

| Worker | Share per dig | Digs on a full bar |
| --- | --- | --- |
| Level 1 | 75% | 1 |
| Level 50 | 50.3% | 1 |
| Level 100 | 25% | 4 |
| Level 100 legendary (×2.0) | 12.5% | 8 |
| Level 100 legendary and Shiny (×2.3) | 10.9% | 9 |

A worker never digs at a discount. With less Work Stamina than its next dig costs, it turns Tired and goes to rest
before it digs, and it digs again when it is rested.

The Archaeologist breaks no block, so it asks the land claim checks of a role that uses a block. See
[Land claims](#land-claims).

**Role file parameters:** `dig_ticks` (60). The role file sets `"defers_to": ["cobblemon_dynamics:cultivator",
"cobblemon_dynamics:cultivator_botanypots"]`.

### Freezer

**Types:** Ice. **Level:** the pace grows with level. **Move:** Ice Beam. **Assignment:** Auto, no Quick Work.

**Target:** a water source with air above it, in the work area.

An Ice-type turns the top layer of the water in its work area into ice, as a lake freezes in a cold biome. It
claims one water source and works from the shore or from the ice beside it. It freezes the water within 5 blocks
of itself, the nearest water first and its claimed source last. Then it takes the next source and walks out over
the new ice. A worker freezes ceil(60 × L ÷ 100) sources per minute, where L is its level: 1 at level 1, 30 at
level 50 and 60 at level 100. The freezes make no sound, and the water under the ice stays water.

The Freezer leaves these sources as water:

- Water that hydrates farmland: farmland lies within 4 blocks of it, at its height or one block below it.
- The top of a bubble column, so an elevator keeps working.
- A source beside or above flowing water, so a stream, an item channel or a waterfall keeps its source.
- Water at a block light of 10 or more, where vanilla freezes no water and the ice would melt again.
- Water that sugar cane, a coral, a coral block, a conduit or an encased fan of Create needs: such a block beside the
  source, on a block beside it, or under it. The tag `#cobblemon_dynamics:needs_adjacent_water` holds these blocks.
- A source with a player, a Cobblemon, a boat or another entity in it, or in the water up to 3 blocks under it. A
  dropped item or an XP orb does not count.

The worker asks each land claim mod about each source, in the tick that it freezes that source. A refusal leaves
the source as water, and the worker leaves it alone for 6,000 ticks. The Freezer never melts ice. Vanilla melts
it where the light is bright enough. To get the water back, break the ice or light it.

**Role file parameters:** `cells_per_minute_at_level_100` (60) and `reach` (5.0). A pace of 0 or less turns the Freezer
off, and a fraction counts as a whole cell.

### Sentry

**Types:** Dark. **Level:** any. **Move:** Snarl. **Assignment:** Auto, no Quick Work, never the Work Leash.

**Target:** its own Work Mode pasture.

A Dark-type stands watch by its pasture and keeps natural hostile monsters from spawning inside the pasture's work
area. One Sentry works a pasture at a time, so a second Dark-type in the same pasture stays rested until the first
stops. Spawners, trial spawners, village raids, structure spawns, passive and ambient mobs, and all Cobblemon still
spawn as usual. When the Sentry stops Working, for example when Work Mode turns off, when you recall it or when it
gets Tired, natural spawns start again within 1 tick.

Like every Dark-type worker, a Sentry loses half as much Work Stamina at night (see
[Work Stamina](#drain-and-recovery)).

The role file sets `"quick_work": false` and `"leash": false`, so the Sentry takes neither Quick Work orders nor
Work Leash bindings.

### Pump

**Types:** Water. **Level:** the rate grows with level. **Move:** Water Gun. **Assignment:** Work Leash only.

**Target:** any block that accepts water through NeoForge's fluid capability, for example a Create fluid
tank or basin, a vanilla cauldron, and farmland.

The Pump fills its target with 5 × L mB of water per tick, where L is its level. A level 1 Pump gives 5 mB
per tick, and a level 100 Pump gives 500 mB per tick. In a cauldron, each 333 mB raises the water by one
level, up to a full cauldron. The Pump works only while the target accepts water. A tank that holds another
fluid does not, and a cauldron accepts water only while it is empty or holds water below the top level.

The Pump needs a binding, so that it never fills a tank that you keep for another fluid.

A Pump bound to farmland waters the field around it. It keeps each farmland block of the work area within 4
blocks of the bound block horizontally, at the same height, at full moisture, as water does. It checks every 20
ticks, and it works while one of those blocks is dry. The Pump asks each land claim mod about each dry block. A
refused block stays dry, and the Pump asks about it again 20 ticks later.

**Role file parameter:** `mb_per_level` (5).

### Muse

**Types:** Fairy. **Level:** the bonus grows with level. **Move:** Fairy Wind. **Assignment:** Work Leash,
or Quick Work at an enchanting table.

**Target:** an enchanting table.

While a player has the table's enchanting menu open, the Muse adds ceil(15 × L ÷ 100) bookshelves to the
table, where L is its level. The table never counts more than 15 bookshelves in all. While nobody uses the
table, the Muse waits in Standby. The open menu shows the new offers as soon as the Muse starts, also for an
item that the player put in first.

With Apothic Enchanting installed, the Muse adds Quanta and no bookshelves, because Apothic Enchanting's table
reads no bookshelf count. The Muse adds ceil(45 × L ÷ 100) Quanta to the table's stats, as a Quanta shelf does.
A level 100 Muse takes a table without Quanta shelves from 15% to 60% Quanta. The table never counts more than
100% Quanta.

| Level | Bookshelves | Quanta with Apothic Enchanting |
| --- | --- | --- |
| 1 | 1 | 1 |
| 10 | 2 | 5 |
| 25 | 4 | 12 |
| 50 | 8 | 23 |
| 75 | 12 | 34 |
| 100 | 15 | 45 |

With Easy Magic installed, the Muse also works Easy Magic's enchanting table, and with Enchanting Infuser installed,
the Enchanting Infuser and the Advanced Enchanting Infuser. It adds its bookshelves to the power that each of them
counts, within that block's maximum of 15. With Apothic Enchanting also installed, an Enchanting Infuser counts
that power as Eterna, so the Muse adds nothing to an infuser.

With Create: Enchantment Industry and Apothic Enchanting installed, a Muse with a Work Leash binding also
works CEI's Infuser while the Infuser stands over its basin. It adds its Quanta to the stats that the Infuser
reads from the bookshelves around the block below it. The Infuser reads them only while it is idle, every
10 seconds, and an infusion keeps the stats that it started with. More Quanta can take a recipe out of its
range, so bind a Muse only to an Infuser whose recipes want them.

Fairy-types heal by default, so the Muse needs a binding or a Quick Work order. A Muse follows the worker
rule of Work Stamina and heals no ally.

**Role file parameters:** `bookshelves_at_level_100` (15) and `quanta_at_level_100` (45).

### Telekinesis

**Types:** Psychic. **Level:** the rate grows with level. **Move:** Kinesis. **Assignment:** Work Leash only.

**Target:** a source and a destination: two containers that hold items through NeoForge's item capability,
such as chests, barrels, furnaces, hoppers, Create's item vaults, depots and chutes, and AE2's ME Interfaces.
A double chest or a Create item vault is one container. A plain vanilla container with no item capability is a
container too, such as Cobblemon's Gilded Chest, Display Case and Disc Shelf, and the furniture of CobbleFurnies,
Handcrafted and Valhelsia Furniture.

From a plain container, a worker takes only what a hopper may take: the container's own rule decides. So
Cobblemon's TM Machine keeps its inputs, and Visual Workbench keeps its crafting grid. A block of the tag
`#cobblemon_dynamics:logistics/no_fallback` is never a plain container target. By default it holds the
containers of Lootr and the pedestals of Legendary Monuments, so their loot and their items stay where they are.

A Psychic-type moves items from one container to another. Telekinesis is leash only, so a worker never starts
it on its own. Its binding takes three clicks:

1. Select the Cobblemon with the Work Leash.
2. Right-click the source container on the face to take items from. The source must sit inside the pasture's
   work area.
3. Right-click the destination container on the face to put items into. The destination may sit anywhere
   within 32 blocks of the pasture block on each axis. It must be another container than the source.

The action bar asks for the destination after the first click. A right-click on air, or 30 seconds, clears
the first click. The worker stands at the source and moves ceil(64 × L ÷ 100) items every second, where L is
its level: 1 at level 1, 32 at level 50 and 64 at level 100. Several workers can share a source or a
destination, up to 5 Cobblemon of the Magnet and Telekinesis roles on each container. So several workers can
fill one AE2 ME Interface, and a worker can empty the chest that a [Magnet](#magnet) fills. Each worker keeps
its own source and destination. The faces count: a furnace takes fuel through its sides and input through
its top. A worker waits in Standby while the source is empty or the destination is
full. The binding clears when the source or the destination is broken or replaced.

**Role file parameters:** `items_per_second_at_level_100` (64) and `destination_range` (32).

### Magnet

**Types:** Steel. **Level:** the rate grows with level. **Move:** the `special` pose, with metal sparks at the
container. **Assignment:** Work Leash only.

**Target:** a container that holds items through NeoForge's item capability. A double chest or a Create item
vault is one container. A plain vanilla container with no item capability is a container too, with the rules of
[Telekinesis](#telekinesis).

A Steel-type collects dropped items into a container. The Magnet is leash only: select the Cobblemon with the
Work Leash, then right-click the container. The worker stands at the container and collects from the whole
work area of its pasture, ceil(64 × L ÷ 100) items every second, where L is its level: 1 at level 1, 32 at
level 50 and 64 at level 100. It leaves an item alone while the item still has a pickup delay, so a drop that
a player just threw stays theirs for a moment. What does not fit stays on the ground. A worker waits in
Standby while no item lies in range or the container is full.

Up to 5 Cobblemon of the Magnet and Telekinesis roles can share one container. Bind a second Magnet to the
same chest to collect faster, or bind a [Telekinesis](#telekinesis) worker with that chest as its source to
move the loot on to another container. Each Cobblemon needs its own free work spot beside the container.

**Role file parameter:** `items_per_second_at_level_100` (64).

### Fan Catalyst

**Types:** Fire, Water or Ghost. **Level:** any. **Move:** Fire Spin, Bubble or Will-O-Wisp. **Assignment:**
Work Leash only. **Needs:** Create.

**Target:** an encased fan that faces sideways. A fan that faces up or down cannot take a worker, because a
worker in its air current would block it.

A Fire-, Water- or Ghost-type stands in the block in front of the fan and takes the place of the lava, the
water or the soul fire there. The fan then processes the items in its air current as Create does, at
Create's own speed. Select the Cobblemon with the Work Leash, then right-click the fan. The block in front of
the fan must have room for the Cobblemon. If it has none, or if the fan faces up or down, the action bar shows
"No room in front of the fan". No fan pushes, burns or harms the worker while it holds its claim. A worker
waits in Standby while the fan stands still or no item is in its air current.

Each type has its own role file. A Cobblemon with two of these types works as the catalyst of its primary
type: a Fire and Ghost type blasts or smokes, and a Ghost and Fire type haunts. A role file with a higher
`priority` wins before the type order.

**Role file parameter:** `catalyst` (`fire`, `water` or `ghost`).

#### Fan Catalyst Fire

Blasting by default. To switch the fan to smoking, hold the Work Leash, then sneak and right-click the fan
while its worker Works. Do it again to switch it back. The action bar shows the new mode. The player who
bound the worker, the owner of the worker's pasture and operators can switch it. Each fan keeps its own
mode, also through restarts.

#### Fan Catalyst Water

Washing, as Create's bulk washing does.

#### Fan Catalyst Ghost

Haunting, as Create's bulk haunting does.

### Tailwind

**Types:** Flying. **Level:** the bonus grows with level. **Move:** Gust. **Assignment:** Work Leash only.
**Needs:** Create.

**Target:** a windmill bearing.

A Flying-type adds wind to a Create windmill. Select the Cobblemon with the Work Leash, then right-click the
windmill bearing. While the worker Works, the windmill counts floor(S × L ÷ 100) more sails, where S is its
number of real sails and L the worker's level. Real and added sails together stay at 128 or less. So a
64-sail windmill turns at 12 RPM with a level 50 worker, and at 16 RPM, Create's maximum, with a level 100
worker. The added sails end within 2 ticks of the end of the work. A windmill still needs 8 real sails to
assemble.

The worker stands beside or behind the bearing, never where the sails turn. Under a windmill that faces up,
the worker needs room below the sails, so assemble the windmill before you bind. A worker waits in Standby
while the windmill is not assembled. A worker that lands anywhere on the turning sails drops down to its work
spot and starts to work.

**Role file parameters:** `bonus_per_level_of_real_sails` (0.01) and `max_total_sails` (128).

#### Immersive Engineering

**Role id:** `cobblemon_dynamics:tailwind_immersiveengineering`. **Needs:** Immersive Engineering.
**Assignment:** Work Leash only.

Immersive Engineering stops a windmill at 8 sails, so Tailwind adds wind there, not sails. The windmill's speed
has a weather factor w: 0.495 in clear weather, 0.66 in rain and 1 in a thunderstorm. A worker of level L sets
it to w + (1 − w) × L ÷ 100, so at level 100 the windmill turns as in a thunderstorm. In a thunderstorm the
worker waits in Standby. The worker stands in front of the windmill or behind it, never where the sails turn.
The windmill turns faster on screen too.

#### Mekanism Generators

**Role id:** `cobblemon_dynamics:tailwind_mekanism`. **Needs:** Mekanism Generators. **Assignment:** Work Leash
only.

A Flying-type adds wind to a Wind Generator. Bind it to any block of the generator. A generator makes more
power the higher it stands, and a worker of level L closes L % of the gap to the generator's maximum, so a
level 100 worker makes the maximum of Mekanism's config, 480 J/t by default, at any height. A generator that
cannot see the sky, or that has a fluid above it, makes nothing, and its worker waits in Standby. The bonus
ends within 20 ticks of the end of the work, at the generator's next update.

#### PneumaticCraft

**Role id:** `cobblemon_dynamics:tailwind_pneumaticcraft`. **Needs:** PneumaticCraft: Repressurized.
**Assignment:** Work Leash only.

**Target:** any PneumaticCraft machine that holds air, such as a pressure tube or a Pressure Chamber valve.

A Flying-type blows ceil(50 × L ÷ 100) mL of air per tick into the machine, where L is its level: 1 mL at
level 1, 25 mL at level 50 and 50 mL, an Advanced Air Compressor's output, at level 100. The worker never
raises the pressure to the danger pressure, which is 5 bar for a tier 1 machine and 20 bar for a tier 2
machine. Air spreads into the connected machines with no tier check, so the worker counts the lowest danger
pressure of the machine and the machines connected to it: a tier 2 tube beside a tier 1 machine stays below
5 bar. When the next tick of air would reach that pressure, the worker adds only the air that keeps the
pressure below it, and then waits in Standby.

**Role file parameter:** `air_per_tick_at_level_100` (50).

### Lumberjack

**Types:** Bug. **Level:** the pace grows with level. **Move:** Aerial Ace. **Assignment:** Work Leash only.

**Target:** a tree whose logs are in the tag `#cobblemon_dynamics:lumberjack_targets` (by default
`#minecraft:logs`), or a sapling.

A Bug-type fells a whole tree and replants it. Select the Cobblemon with the Work Leash, then right-click a log
of the tree or a sapling. The binding goes to the lowest log of the trunk, which must be in the work area of
the pasture. The rest of the tree can rise above the work area.

The tree falls T ticks of Working for each log after the work starts, where T = round(20 − 15 × (L − 1) ÷ 99)
and L is the worker's level: 20 ticks at level 1, 10 ticks at level 67 and 5 ticks at level 100. The tree
falls with its own natural leaves and with what hangs on it, such as cocoa, vines, torches, item frames and
paintings, with no sound. Leaves that a player placed stay. The drops land beside the trunk, on the side that faces the worker,
where a [Magnet](#magnet) collects them. One sapling of the drops goes where the trunk stood. A 2 × 2 trunk
gets four saplings of one kind when the drops hold four. A dark oak sapling never grows alone, so a dark oak
gets four saplings or none. With no sapling in the drops, the cell stays empty for you to plant. The binding
waits on the sapling until a tree stands there again.

The Lumberjack does not fell a tree with fewer than 3 natural leaves, which is a build, or a tree of more than
256 logs or 1,024 leaves. It also leaves mangroves, huge nether fungi, apricorn trees, trees with a bee nest or
a beehive, the fruit trees of Pam's HarvestCraft and the magic trees of the Twilight Forest. A bind on such a
tree, or on a sapling that grows one, such as a mangrove propagule, shows "{Cobblemon} cannot fell this tree".

The worker asks each land claim mod about each block of the fell, in the tick that the fell starts. One
refusal stops the whole fell, and the worker leaves that tree alone for 6,000 ticks.

A Ground-type [Cultivator](#cultivator) grows the sapling that the Lumberjack plants, so the two run a wood line on
one cell.

With Dynamic Trees installed, the Lumberjack fells a tree of Dynamic Trees through that mod's own fell. Dynamic
Trees then drops the wood by its own rules and grows the tree back, so the Lumberjack plants nothing. That fell is
not silent: see [Known limits](#known-limits).

**Role file parameters:** `ticks_per_log_at_level_1` (20), `ticks_per_log_at_level_100` (5), `max_logs`
(256), `max_leaves` (1,024) and `blocks_per_tick` (128).

### Soul Collector

**Types:** Ghost. **Level:** the pace grows with level. **Move:** Night Shade. **Assignment:** Work Leash only.

**Target:** an [Experience Collector](#experience-collector).

A Ghost-type collects XP orbs into an Experience Collector. Select the Cobblemon with the Work Leash, then
right-click the collector. The worker stands at the collector and takes the orbs of the whole work area of its
pasture, nearest first: ceil(10 × L ÷ 100) orb units every second, where L is its level. That is 1 at level 1, 5
at level 50 and 10 at level 100, so a level 100 worker takes orbs as fast as a player picks them up. It leaves
every orb within 8 blocks of a player who is not a spectator, so it never takes your XP or the repairs of your
Mending gear. For 5 minutes after a player dies, it also leaves every orb within 8 blocks of the spot of the death,
so the XP that the player dropped waits for them. It moves only the XP of the orbs, and takes none that the
collector has no room for. A worker waits in Standby while no orb lies in range or the collector is full.

Up to 5 Soul Collectors can share one Experience Collector. Each Cobblemon needs its own free work spot beside
the collector.

**Role file parameters:** `orb_units_per_second_at_level_100` (10) and `player_distance` (8).

### Heater

**Types:** Fire. **Level:** the heat grows with level. **Move:** Ember.

A Fire-type warms the heat blocks of Mekanism and PneumaticCraft. The Heater has no role file of its own: each
mod has one, which loads only with that mod.

#### Mekanism

**Role id:** `cobblemon_dynamics:heater_mekanism`. **Needs:** Mekanism. **Assignment:** Auto.

**Target:** the valve of a Thermal Evaporation Plant or of a Thermoelectric Boiler. A Heater never warms a
reactor port, a Heat Generator or a Quantum Entangloporter.

The Heater gives ceil(1,500 × L ÷ 100) J of heat per tick, where L is its level, through the valve's face
nearest to it. A level 100 Heater gives 1,500 J/t, less than a full evaporation plant can use. It works only
while the structure is formed and colder than 3,000 K, above which a plant runs no faster.

**Role file parameter:** `heat_per_tick_at_level_100` (1,500), from 0 to 1,870, the heat that a full
evaporation plant uses.

#### PneumaticCraft

**Role id:** `cobblemon_dynamics:heater_pneumaticcraft`. **Needs:** PneumaticCraft: Repressurized.
**Assignment:** Work Leash only, because some PneumaticCraft machines need a cold side.

**Target:** any block that takes PneumaticCraft heat on a side, such as an Advanced Air Compressor or a
Thermal Compressor.

The Heater gives the heat of one lava block, scaled by its level: max(0, (1,300 − T) ÷ 100) × L ÷ 100 heat per
tick, where T is the machine's temperature in kelvin and L the Heater's level. It warms the side of the machine
nearest to it. A machine at 1,300 K or hotter gets no heat, and the Heater waits in Standby beside it.

**Role file parameters:** `source_temperature` (1,300) and `thermal_resistance` (100).

## Progression

Workers grow stronger as they work, and their variants, moves and pasture mates multiply their work.

### Multipliers and traits

Five traits and Friendship multiply together on a worker:

- **Shiny** (`progression.shinyMultiplier`, 1.15 by default).
- **Alpha** (`progression.alphaMultiplier`, 1.25 by default). An Alpha worker also has 25% more Work Stamina
  capacity, and its Cultivator, Harvester, Picker and Freezer roles handle one extra crop, fruit or water cell
  in each work cycle.
- **Majestic** (`progression.majesticMultiplier`, 1.35 by default), for a Cobblemon with the `majestic` aspect
  or feature of Cobblemon Majesty. A Majestic worker also drains 15% less Work Stamina while Working.
- **Move Mastery** (`progression.moveMasteryMultiplier`, 1.20 by default), when the worker knows a damaging move
  of base power 60 or more whose type fits the active role, or a move listed in the role file's optional
  `mastery_moves`. A worker with Move Mastery plays that move's silent Cobblemon animation and particles while
  Working, or falls back to the role's effect when the move has none.
- **Mate** (`progression.mateMultiplier`, 1.15 by default), when at least one male and one female of the same
  species (or canon gendered counterparts: the Nidoran family, Volbeat and Illumise, or Tauros and Miltank) are
  tethered in the same Work Mode pasture. Quick Work orders never receive the Mate bonus.

Friendship multiplies the work of every worker too: `1 + (progression.friendshipMultiplier − 1) × friendship ÷ 255`,
from 1.0 at Friendship 0 to 1.25 at 255 by default.

On the output and pace roles (Generator, Pump, Telekinesis, Magnet, Cultivator, Harvester, Picker, Lumberjack,
Soul Collector, Freezer, Crystal Tender, Heater, Muse, and the Stoker on a furnace or a Campfire Pot), legendary and
mythical Cobblemon also apply the role's `rare_multiplier` (2.0 by default) once alongside the trait product. On
fixed-output roles (Brew Stoker, Brewer, Wheel Driver, Cranker, Tailwind, Fan Catalyst, Superheater, Sentry, healers,
and the Stoker on the machines of other mods), the combined trait multiplier divides Work Stamina drain instead.

### Work experience and Friendship

- Every minute (1,200 ticks) of Working grants `4 + floor(level / 15)` Cobblemon experience while
  `progression.workXpEnabled` is `true` and the worker is below Cobblemon's maximum level. Work experience never
  grants EVs.
- Every 10 minutes (12,000 ticks) of Working grants `+1` Friendship while `progression.friendshipEnabled` is
  `true`, or `+2` when the worker has an active Mate bonus or its owner is within 16 blocks in the same
  dimension.

### Slacking Off

Every `progression.slackCheckTicks` (1,200 ticks by default) of Working, a pasture worker rolls to take a short
break (`progression.baseSlackChance`, 0.12 by default), scaled by its effective Nature (0.35 for Driven Natures,
0.75 for Steady, 1.15 for Distracted and 1.60 for Lazy), the highest Dynamics bed tier in the work area or that
the worker last slept on (from 1.00 with no bed down to 0.35 with a Starlit Bed), and its Friendship (from 1.00
at 0 down to 0.25 at 255).

A worker that enters **Slacking Off...** stops its machine at once, keeps its claim and binding, neither drains
nor recovers Work Stamina, and wanders inside its work area for `progression.slackDurationTicks` (300 ticks by
default) before walking back to its target. Quick Work orders never slack off, and a Lumberjack finishes felling
its current tree before taking a break.

## Configuration

A key such as `workArea.horizontalRadius` is the key `horizontalRadius` in the section `[workArea]` of the
file.

### Server config

The server config is `config/cobblemon_dynamics-server.toml`. NeoForge writes it at the first start. A copy
in the `serverconfig/` folder of a world overrides it for that world.

| Key | Default | Range | What it does |
| --- | --- | --- | --- |
| `workArea.horizontalRadius` | 8 | 2 to 32 | Blocks that the work area reaches from the pasture block on the x and z axes by default. Never more than `workArea.maxHorizontalRadius` or Cobblemon's `pastureMaxWanderDistance`. |
| `workArea.maxHorizontalRadius` | 16 | 4 to 32 | Highest horizontal radius that a pasture's Work Radius shelf control or default can use. Never more than Cobblemon's `pastureMaxWanderDistance`. |
| `workArea.verticalRadius` | 6 | 2 to 32 | Blocks that the work area reaches up and down from the pasture block. Never more than Cobblemon's `pastureMaxWanderDistance`. |
| `engine.scanIntervalTicks` | 40 | 20 to 1,200 | Ticks between the starts of two scans of one pasture. |
| `engine.maxBlockChecksPerTick` | 512 | 64 to 4,096 | Most block positions that the scan of one pasture checks in one tick. |
| `engine.travelTimeoutTicks` | 600 | 100 to 6,000 | Ticks that a worker has to reach its target, its bed or the ally that it heals. |
| `engine.retryWaitTicks` | 6,000 | 0 to 72,000 | Ticks that a worker skips a target after a missed arrival, and that a bound worker waits before it tries again. |
| `engine.standbyMoveTicks` | 200 | 20 to 6,000 | Ticks that an auto-assigned worker stays in Standby before it can move to a target that needs work. |
| `engine.effectBroadcastRadius` | 64 | 16 to 128 | Blocks around a worker within which players receive its work effects. |
| `workMode.toggleCooldownTicks` | 10 | 0 to 200 | Ticks after a player's accepted Work Mode change during which the server ignores that player's next change. |
| `leash.pendingSelectionTicks` | 600 | 100 to 6,000 | Ticks that the Work Leash keeps a pending source before it clears it. A [Telekinesis](#telekinesis) binding has a pending source between its source click and its destination click. |
| `logistics.maxWorkersPerContainer` | 5 | 1 to 16 | Most Cobblemon of the [Magnet](#magnet) and [Telekinesis](#telekinesis) roles that use one container at once, together, and most [Soul Collectors](#soul-collector) at one Experience Collector. A double chest or a Create item vault is one container. A Telekinesis destination counts only when you bind. A lower value clears no binding: a Cobblemon above the new limit keeps its binding, and it waits for a free place before it starts again. |
| `quickWork.enabled` | `true` | `true`, `false` | Turns [Quick Work](#quick-work) on or off. With `false`, a send-out never starts Quick Work. |
| `quickWork.targetRange` | 16 | 2 to 24 | Blocks that your view reaches to find the block for Quick Work. Never more than `quickWork.leashRange`. |
| `quickWork.leashRange` | 16 | 2 to 24 | Blocks between your eyes and the block at which Quick Work stops. |
| `stamina.ticksPerLevel` | 3,600 | 20 to 72,000 | Ticks of Working per level from 100% to 0%. The worker rule takes the same time to recover. |
| `stamina.healerRecoveryMinutesAtLevel1` | 1,200 | 1 to 10,000 | Minutes that a level 1 healer takes from 0% to 100%. |
| `stamina.healerRecoveryMinutesAtLevel100` | 120 | 1 to 10,000 | Minutes that a level 100 healer takes from 0% to 100%. |
| `stamina.flushIntervalTicks` | 600 | 20 to 12,000 | Ticks between two saves of a worker's Work Stamina into the Cobblemon's data. A change of state also saves it. |
| `beds.speedFactors` | `[2, 3, 4, 8]` | 4 values, each 1 to 64 | The number that each bed tier divides the recovery time by, Hay Bed first. A list with the wrong number of values gives the defaults. |
| `heal.cost` | 0.25 | 0.01 to 1.0 | Share of its Work Stamina that a heal costs the healer. A healer needs at least this share to start a heal. |
| `heal.lowStaminaThreshold` | 0.25 | 0.0 to 1.0 | Share of Work Stamina under which an ally that is not Tired needs a heal. |
| `roles.disabled` | `[]` | role ids | Roles to turn off, for example `["cobblemon_dynamics:stoker"]`. The [Roles](#roles) table lists the ids. |
| `compat.cobbleworkers` | `true` | `true`, `false` | With Cobbleworkers installed, mark the workers of Work Mode pastures as resting for Cobbleworkers. |
| `compat.cobblebase` | `true` | `true`, `false` | With Cobblebase installed, stop its pasture behavior in Work Mode pastures. |
| `experienceCollector.capacity` | 100,000 | 1,000 to 1,000,000 | Most XP that one [Experience Collector](#experience-collector) holds. A collector that holds more after you lower the value keeps its XP, and takes no more until it holds less. |
| `archaeologySite.regenTicks` | 288,000 | 1,200 to 2,592,000 | Ticks of game time from a dig until an [Archaeological Site](#archaeological-site) is ready again. 288,000 ticks is 4 hours. A change applies from the next dig of each site. |
| `progression.shinyMultiplier` | 1.15 | 1.0 to 5.0 | Multiplier for a Shiny worker. |
| `progression.alphaMultiplier` | 1.25 | 1.0 to 5.0 | Multiplier for an Alpha worker. |
| `progression.majesticMultiplier` | 1.35 | 1.0 to 5.0 | Multiplier for a Majestic worker of Cobblemon Majesty. |
| `progression.moveMasteryMultiplier` | 1.20 | 1.0 to 5.0 | Multiplier for a worker with Move Mastery in its active role. |
| `progression.mateMultiplier` | 1.15 | 1.0 to 5.0 | Multiplier for a worker with a male and female pair of its species in the same Work Mode pasture. |
| `progression.friendshipMultiplier` | 1.25 | 1.0 to 5.0 | Multiplier for a worker with Friendship 255. A worker with less Friendship gets a share of it, and Friendship 0 gives 1.0. |
| `progression.workXpEnabled` | `true` | `true`, `false` | Grant Cobblemon experience with zero EVs for every minute of Working. |
| `progression.friendshipEnabled` | `true` | `true`, `false` | Grant passive Friendship for every 10 minutes of Working. |
| `progression.baseSlackChance` | 0.12 | 0.0 to 1.0 | Base chance for a pasture worker to enter Slacking Off... at each check before Nature, bed tier and Friendship factors. Set `0.0` to turn slacking off. |
| `progression.slackCheckTicks` | 1,200 | 100 to 72,000 | Ticks of Working between two Slacking Off... checks for a pasture worker. |
| `progression.slackDurationTicks` | 300 | 20 to 6,000 | Ticks that a Slacking Off... break lasts before the worker returns to its target. |

### Client config

The client config is `config/cobblemon_dynamics-client.toml`.

| Key | Default | Range | What it does |
| --- | --- | --- | --- |
| `hud.headBarRange` | 16 | 4 to 64 | Blocks within which workers show their head bars. |
| `hud.panelBars` | `true` | `true`, `false` | Show the Work Stamina bars and the state icons in the pasture panel. |

### Role files

Each role is a JSON file in a data pack, at `data/<namespace>/cobblemon_dynamics/roles/<role>.json`. The
built-in files use the namespace `cobblemon_dynamics`, and a data pack file at the same path replaces one.
A role file holds the role's types, its auto-assign flag, its priority, its range, its handler, the handler's
parameters and its effect. The range is the largest distance from the work spot to the target. The role
sections above name each parameter. The optional key `quick_work` changes which roles take Quick Work orders.
With `true`, a role whose `auto_assign` is false takes them, if the role has one target. Such an order starts
while the target needs no work, and its Cobblemon waits there with no time limit. With `false`, a role whose
`auto_assign` is true takes none. A file without the key follows its `auto_assign` flag. The Muse's file sets
`true`, and the Freezer's and the Sentry's files set `false`. Two more optional keys came with 1.2.1. With `"type_match": "all"`, a
Cobblemon needs every type of the file's `types`, and with `"any"`, the default, one of them is enough. With
`"leash": false`, no Work Leash binds the role. The default is `true`. The [Picker](#picker)'s file sets both, and
the [Sentry](#sentry)'s file sets `"leash": false`. Version 2.1 adds the optional key `defers_to`, a list of ids. An
auto-assigned worker takes no target of the role while it has a free target that needs work of a role that the list
names, by the role's id or by the id of its handler. A Work Leash binding ignores the list. The
[Archaeologist](#archaeologist)'s file names both Cultivators.

The `effect` object holds these keys:

| Key | Default | Meaning |
| --- | --- | --- |
| `animations` | none | The animation names to try, in order. The worker plays the first one that its model has with no sound. A file that names `cry` does not load, because the cry animation plays the Cobblemon's cry. |
| `actor_particles` | `[]` | Cobblemon particle ids that fly from the worker to the target. |
| `target_particles` | `[]` | Cobblemon particle ids that burst at the target. |
| `idle_ticks` | 40 | The ticks that the worker stands idle after its animation ends, before it plays the move again. |
| `loop_ticks` | 40 | The interval of a worker whose model has none of the animations. It shows only the particles. |

Work is silent, so an effect has no sound key. A file whose effect names a `sound` does not load.

- `/reload` applies changed role files without a restart.
- A file that does not parse is skipped. The log then holds one error that names the file.
- A file that names an unknown handler turns its role off. The log then holds one line that names the role.
- If a role's code fails in the game, the mod turns off every role that uses the same code, and the log holds
  one warning. `/reload` or a server restart turns those roles on again.

## Commands

All three commands need permission level 2 (operator).

| Command | Result |
| --- | --- |
| `/cobblemondynamics claims` | Lists each claim and each binding. A claim line reads `claim <kind> <target> <worker> (<UUID>)`, where the kind is `work`, `bed` or `heal`. A binding line reads `binding <target> <worker> (<UUID>)`. With neither, the reply is "No claims and no leash bindings". |
| `/cobblemondynamics stamina <target>` | Shows one Cobblemon's Work Stamina, state and recovery rule, for example "Charmander: 42.5% Work Stamina, Working, worker rule". |
| `/cobblemondynamics unbind <pos>` | Clears every binding on the block at `<pos>` in your dimension. Any block of a large water wheel names the whole wheel, as with the Work Leash. Each line reads "Cleared the binding of {Cobblemon} at {target}", and the player who bound the Cobblemon gets the chat message "{Cobblemon} lost its work binding: an operator cleared it". With no binding there, the reply is "No leash binding at {target}". |

A claim gives one worker one target for now: a block to work, a bed or an ally to heal. Claims are never
saved, so the workers make them again after a restart. In a line, a block target is its dimension and its
position, and an ally is its name.

The `<target>` of the stamina command is one entity, for example
`@e[type=cobblemon:pokemon,sort=nearest,limit=1]`. The percentage is rounded down to one decimal. For a
Cobblemon that is not a worker, the state reads "not in Work Mode". The value is then its saved value plus the
recovery of its time away.

The `<pos>` of the unbind command is a block position, for example the coordinates of the furnace that a worker
is bound to. The command works in the dimension that it runs in, so from the server console a block in the
Nether needs `/execute in minecraft:the_nether run cobblemondynamics unbind <pos>`.

## Compatibility

- **Cobbleworkers.** In a pasture with Work Mode on, the mod marks each worker as resting for
  Cobbleworkers, so Cobbleworkers gives it no job. The mark clears when Work Mode turns off or the Cobblemon
  leaves. A rest mark that a player set stays. The server config key `compat.cobbleworkers` turns this off.
- **Cobblebase.** In a pasture with Work Mode on, Cobblebase's pasture behavior stops. This covers its idle
  and sleep behavior, wandering, moves into water, jobs, teleports back to the pasture and passive
  experience. Pastures with Work Mode off keep Cobblebase as usual. If a Cobblebase version lacks a method
  that the mod hooks, the log holds one warning, and the game goes on. The server config key
  `compat.cobblebase` turns this off.
- **FTB Chunks, Open Parties and Claims and MineColonies.** Quick Work asks the claim mod whether you may
  right-click the block, before the work starts and every 20 ticks while it runs. The workers of a Work Mode
  pasture ask whether the pasture's owner may right-click each machine, also while that player is offline.
  See [Land claims](#land-claims). If the claim mod fails with an error, Quick Work and the pastures refuse
  the work, and the log holds one warning.
### Other mods

The roles work the machines and crops of the mods below with no setup. Each target of another mod works only
while that mod is installed. The [modpack integration page](modpack-integration.md#mods-that-the-roles-support)
names the tested version of each mod. Beyond this list, the Stoker works any furnace that extends the vanilla
furnace, the Generator any block that accepts Forge Energy, and the Pump any block that accepts water, through
NeoForge's capabilities.

| Mod | Roles and what they work |
| --- | --- |
| Immersive Engineering | [Stoker](#stoker): the alloy kiln, and the blast furnaces from level 50. [Wheel Driver](#wheel-driver): the watermill. [Tailwind](#tailwind): the windmill. |
| Mekanism | [Stoker](#stoker): the Fuelwood Heater. [Heater](#heater): the valves of the Thermal Evaporation Plant and the Thermoelectric Boiler. |
| Mekanism Generators | [Tailwind](#tailwind): the Wind Generator. |
| Railcraft Reborn | [Stoker](#stoker): the blast furnace from level 50, and the solid-fueled boilers with the Work Leash. |
| PneumaticCraft: Repressurized | [Stoker](#stoker): the Air Compressor and the Advanced Air Compressor. [Heater](#heater): a block that takes heat. [Tailwind](#tailwind): a block that holds air. |
| Iron Furnaces | [Stoker](#stoker): every furnace. |
| Cooking for Blockheads | [Stoker](#stoker): the Oven. |
| Forbidden & Arcanus | [Stoker](#stoker): the Clibano. |
| Cobblemon Incubator | [Stoker](#stoker): the Egg Incubator. |
| Ars Nouveau | [Stoker](#stoker): the Volcanic Sourcelink. [Cultivator](#cultivator) and [Harvester](#harvester): the pods. |
| Create Crafts & Additions | [Superheater](#superheater): the Liquid Blaze Burner. |
| Create: Connected | [Cranker](#cranker): the crank wheels. [Superheater](#superheater): the Fluid Vessel above a burner. |
| Applied Energistics 2 (AE2) and ExtendedAE | [Cranker](#cranker): the AE2 crank. [Crystal Tender](#crystal-tender): budding certus quartz and the entro budding blocks. |
| Botany Pots | [Cultivator](#cultivator) and [Harvester](#harvester): the pots. |
| Iron's Spells 'n Spellbooks | [Brewer](#brewer): the Alchemist Cauldron. |
| Easy Magic, Enchanting Infuser, Apothic Enchanting | [Muse](#muse): their tables and infusers, and Quanta with Apothic Enchanting. |
| Create: Enchantment Industry | [Muse](#muse): the Infuser, with Apothic Enchanting. [Experience Collector](#experience-collector): its XP fluid. |
| experiencelib and Applied Experienced | [Experience Collector](#experience-collector): the import bus of an ME network. |
| Dynamic Trees | [Lumberjack](#lumberjack): its trees, through its own fell. [Cultivator](#cultivator): its saplings and rooty soil. |
| Quark, Unusual End and GeOre | [Crystal Tender](#crystal-tender): corundum, budding citrine and GeOre's budding blocks. |
| Farmer's Delight, Create: Diesel Generators and Create: New Age | [Superheater](#superheater): the cooking pot and skillet (through Create: Central Kitchen), the distillation tank and the heat pipe. |
| The Aether | [Stoker](#stoker): never its Freezer. The Altar and the Incubator stay targets. |
| The Twilight Forest | [Cultivator](#cultivator) and [Harvester](#harvester): the berry bushes, and the oreberries for the Harvester. |
| Mystical Agriculture | [Harvester](#harvester): its crops. The Cultivator leaves them, because bone meal never grows them. |
| Cobblemon: Mega Showdown, Ars Elemental, Oh The Biomes We've Gone, Allthemodium, Deep Aether, Deeper and Darker, YUNG's Cave Biomes, the Undergarden and Actually Additions | [Cultivator](#cultivator) and [Harvester](#harvester): their crops, as the integration page lists them. |
| CobbleFurnies, Handcrafted and Valhelsia Furniture | [Telekinesis](#telekinesis) and [Magnet](#magnet): their furniture containers. |
| Sophisticated Core | [Experience Collector](#experience-collector): its XP fluid on the outputs, while Create: Enchantment Industry is absent. |
| Better Archeology | [Lumberjack](#lumberjack): never a tree that holds its rotten log. |
| Just Dire Things | [Experience Collector](#experience-collector): its XP machines take the XP fluid of the outputs. |
| Jade | Shows worker role, state, Work Stamina, idle reason, traits and output multiplier on workers, active workers on worked machines and pastures, and Work Stamina recovery factor and occupant on beds. |

### Known limits

- **The Freezer and a conduit.** A conduit needs water in all the blocks around it. The Freezer keeps the water
  beside a conduit and above it, but it can freeze a surface source diagonally above the conduit, on top of a
  block beside it. The conduit then stops. Light that cell to block light 10 or more to keep it as water.
- **Hanging things on a tree.** The Lumberjack also takes down fixed item frames. A map in a frame keeps the
  frame's marker after the fell. The fell ignores leash knots.
- **Your own logs.** Logs of the same kind that touch a bound tree belong to the tree, so a log build that touches
  the tree comes down with it.
- **Dynamic Trees.** A tree of Dynamic Trees falls through that mod's own fell, which can play its sounds. The
  falling tree can hurt entities where it lands, if the `enableFallingTreeDamage` setting of Dynamic Trees is on.
  A Cultivator on rooty soil can stop after 20 uses that change nothing at the soil while the tree above still
  grows, and it then leaves the soil for 5 minutes.
- **The AE2 crank.** A Cranker charges the machine of an AE2 crank, but the crank does not turn on screen.
- **Easy Magic's power setting.** A Muse raises the power of Easy Magic's table to at most 15, the default of Easy
  Magic's `maxEnchantingPower` setting, so on a server that raises that setting a Muse gives less than its full share.
