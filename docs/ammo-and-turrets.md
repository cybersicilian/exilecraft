# Ammo stores and turrets

Ian, 2026-11-29: "we should have dedicated storage blocks for ammo - bullets, cannonballs, arrows - as well as turrets
for base defense too."

## What the pack already has

| Piece | Where | What it does |
|---|---|---|
| Worn ammo slots | Exile Core `gear/AmmoSlots`, exile-rules `Ammo` (#460) | One `ammo` (arrows, rockets) and one `bullets` slot (rounds and charge cells), up to 3 each with Quivers and Pouches |
| Ammo tags | `data/curios/tags/item/ammo.json`, `bullets.json` | Arrow ammo, and Iron's Arms and Create: Gunsmithing rounds |
| Item storage | Exile Core `storage/StorageBoxBlock` (basket, hide sack, crates) | Items-only boxes; nearby storage reads every `#exile_core:items_only` block within 4 |
| Munition tags | Create Big Cannons | `big_cannon_projectiles`, `big_cannon_propellant`, `autocannon_cartridges`, `autocannon_rounds`, `autocannon_ammo_containers` |
| Turrets | Create Guardian Beam Defense (Act 3 and 5), Ars spell turrets (Act 3 and 4) | Beam and spell turrets; neither fires ammunition |
| [Ritual Cairn](crafting-stations.md#guarding-a-gate) | Storm rod on layer II | One cup per four magic strikes. Fit a blood tap on III or enchant shots on IV and V. |
| Mounted guns | Create Big Cannons (Act 3) | Aimed and fired by hand, by redstone and by Create kinetics; no targeting of its own |

So two gaps: nothing stores ammunition by kind, and nothing defends a base before Act 3 (the Hollowed Muster, the
first invasion, comes in Act 1).

## Ammo stores: tag-filtered storage boxes

Not new blocks with new code: three more storage boxes, each holding only one tag. The box gains an optional
`holds` tag; a box with one takes only that tag and is exempt from the items-only rule for it (CBC shells and
charges are placeable blocks, which every other box refuses). They join `#exile_core:items_only`, so nearby storage
lists them, takes from them and stacks into them, and Create funnels and chutes reach them through the same item
handler.

| Block | Holds | Act | Recipe |
|---|---|---|---|
| Arrow rack | `#exile_core:ammo/arrows` (= `#curios:ammo`) | 0 | Sticks and cordage, like the basket |
| Ammo crate | `#exile_core:ammo/bullets` (= `#curios:bullets`) | 1 | Planks and an iron nugget (guns open in Act 1) |
| Munitions rack | `#exile_core:ammo/munitions` (CBC's five munition tags) | 3 | Planks and iron sheets (CBC opens in Act 3) |

Each holds nine places, all open: ammo is the reason to keep it, so it is not rationed like the basket. There is no
screen (#1838): what it holds stands where it is kept, arrows in the rack's three quivers, rounds in the crate's nine
cells (its lid lifts as you come near), shells on the munitions rack's three shelves. Ammo held to it goes into the
place you point at, or the nearest that takes it.

**Refill (fewer clicks).** Using an arrow rack or ammo crate empty-handed tops up your worn slots of its kind from it;
with them full, it hands you the stack you point at. Exile-rules `AmmoRefill` decides
what moves: a slot holding ammo takes more of the same; an empty slot takes the ammo the rack holds most of.

**Wireless resupply (Act 9, #543).** Wear a linked terminal in the accessory pool. The first terminal in slot order
checks every two seconds for empty ammo slots. Each takes the ammunition of its kind the network holds most of.
A partial stack stays as it is. Stay within a powered access point’s range in the same dimension, even with a
quantum card. The terminal needs 0.5 AE for each round in the planned stack. Only delivered rounds draw that charge.
The network pays extraction power. A flat or disconnected terminal leaves spares alone (`compat/ae2/WirelessResupply`).

## Charge cells: ammunition from the grid (#1173)

Ian kept it on 2026-11-30 (player-power call 1, (b)): charge comes back only as cells, the third ammunition, with no
powered armour or tools. Act 3's reveal is that current from a turning shaft is the first power the Hollow Star can't
take, so a gun fed by it is the first weapon it can't drain.

- **The cell** (`exile_core:charge_cell`, Exile Core `gear/ChargeCells`, rules in exile-rules `ChargeCell`) holds
  20,000 FE, forty shots of 500 FE. It is an FE item that only takes charge in: any item charger fills it (Crafts &
  Additions' tesla coil over a depot, in a second at most), and nothing drains it as a battery. A spent cell is kept.
  Act 3, Engineering 15 at the workbench: a capacitor, a copper wire and three brass sheets.
- **Where it rides.** No new worn slot: a cell is `#curios:bullets`, so it sits in a bullet slot (or the bag) and the
  ammo crate takes it like a box of rounds.
- **What fires it.** A gun built with a **Coil barrel** (docs/gun-forms.md; `"feed": "cells"` on the form) loads from
  the cells carried, bullet slots first, then the bag, and never from bullets. Iron's Arms guns only so far
  (`compat/guns/IronsArmsAmmo`, the reload mixin); the gun is read from the main hand.
- **Turrets (#3237):** the musket turret fires from a charged cell in its crate as well as from bullets: each shot
  takes one shot of charge (`Launcher.afterShot`), the cell goes back to the crate, and a spent one stays there for
  a charger. Its dial counts a cell's charge in shots. GameTest `TurretGameTest.musketTurretFiresFromAChargeCell`.
- **One cell, no Act 7 beam cell (2026-12-11, DESIGN-CALLS).** Act 7's laser lines fill the grid the chargers draw
  on; a second cell filled only by a beam would be a second item for the same job.

## Turrets: one targeting core, launchers per ammo kind

A turret is a block that holds no ammo of its own: it draws from the ammo stores touching it, one round per shot,
and fires at the nearest hostile in range and in sight (raiders first). The core (targeting, cooldown, drawing from
neighbours) is general; what it fires is a `Launcher` per `Ammo.Kind`:

| Turret | Kind | Act | Mod | State |
|---|---|---|---|---|
| Arrow turret | ARROWS | 1 | Exile Core | Built: fires the arrow item it draws (tipped and spectral arrows keep their effects; pitch arrows fly alight and set the target burning, #2980) |
| CBC fire control | munitions | 3 | Exile Core, CBC by reflection | Built: aims the mount, powers its firing side, loads it from munitions racks; pack-run check [#477](https://github.com/cybersicilian/exilecraft/issues/477) |
| Coin turret | coins (`#exile_core:coins/*`) | 3 | Exile Core, shot by Exile Commons | Built (#505): fires the Coin Cannon's shot, each coin spent; Commons installs the shot (`CoinLauncher.install`) and owns the recipe (Coin Cannon, iron, repeater); `CoinTurretGameTest` |
| Musket turret | BULLETS | 1 | Exile Core with Iron's Arms | Built ([#478](https://github.com/cybersicilian/exilecraft/issues/478)): draws loose Iron's Arms bullets from the ammo crates touching it and fires Iron's Arms' own bullet with a musket's shot (its damage, after the server's gun overrides), 24 blocks, one every two seconds, nearly flat; bullet boxes, charge cells and Create: Gunsmithing cartridges stay for hand guns. Built from a musket, iron and planks (`GunLauncher`, `compat/guns/IronsArmsTurret`); holds fire without Iron's Arms. Not MineTorio's gun turret (Act 3), which takes its own magazines |

Exile-rules `Turrets` keeps the rules: target choice, the ballistic aim for an arrow's arc, and the fire interval.
Turret kills train nothing (a machine; the ledger's Guardian Beam row says the same).

## Turret cards and feeding (built 2026-12-05, #1924)

A turret keeps one card, set from a Command Post's view by clicking the turret ([plans/command-post-rts.md](plans/command-post-rts.md) §12):
whom it shoots first (exile-rules `Turrets.Priority`: invaders, the default; nearest; fliers; the most health),
whether it holds fire, and whether it is **fed**. A fed turret (every new one) with fewer than 32 rounds in reach has
the first container touching it topped up to 64 by the town's haulers, with the round it holds most of, else any
round it takes from the stores; under an alert they see to it before anything else. A Create depot (or weighted
ejector) touching the turret is its crate when it has one, so a belt can carry rounds to it; when a belt end, funnel,
chute or arm already reaches the crate, the haulers leave that turret to the line (#2373; tags
`exile_core:turret_depots` and `turret_feeders`). An inert hopper never dismisses a hauler. The card is saved on the turret
and travels on its item. A turret with nothing to fire doesn't count as a gun when raiders read the walls.

## Trap mode: turrets as structure traps (#1197)

Ian, 2026-11-30, asked how structures should make dart traps once the dispenser was cut: "Use our turret system from
base defence?" The same core, in a mode only structure templates set: the `exile_core:dart_trap` block is the arrow
turret's brain with a trap flag (`TurretBlock#trap()`, a full stone block in a wall, no turret head drawn), and its
block entity carries a `Trap` (`defense/Trap.java`) in place of the base turret's watch.

- **It targets players**, never mobs (creative and spectators aside). It sees one for itself within 35 degrees of its
  face (`Turrets.TRAP_CONE`) and in sight, within the arrow turret's 16 blocks. A plate or tripwire wired to it, as a
  dispenser was (a signal into the block or the one above), sets it on the nearest player anywhere before its face
  (`TRAP_FRONT`); with nobody there a trigger still looses a dart straight out, so a thrown item or a pet on the plate
  spends one. Range and cooldown are the arrow launcher's.
- **A tell before it fires**: a click (the dispenser's dry click, pitched up) and a puff of dust, `Turrets.TRAP_TELL`
  (10) ticks before the shot. The shot goes where the tell aimed, so a player who reads it and moves is missed (the
  boss brief's fairness rule, used for traps).
- **Finite.** It draws from its own hidden store first: the template dispenser's nine places, its items or its loot
  table (rolled once, the first time the trap ticks), then from any container touching it, as every turret does.
  Darts are the arrows it holds, tipped ones keeping their effect. Empty, it is spent: no tell, no shot. Haulers and
  the Command Post never feed a trap.
- **World-only.** No recipe and no loot table: broken, it drops nothing, and its rounds go with it (in creative too:
  the store is a spilled key, so it never rides on the item). The item exists only for building templates and is
  hidden from the recipe viewer. Breaking one inside a structure trains Disarm (`niche/traps`).
- Ways past it that differ in what the player does: dodge the tell (move), block its line (build), come at it from
  behind, out of its cone, and break it (it shows nothing at rest, so it is found by knowing how tombs are built), or
  set it off with something thrown.
- **The swap.** `TrapStage`, a piece stage (`PieceStages.TRAPS`, after the rewrites), turns every dispenser a
  structure template places, from any mod (YUNG's desert temples, Terramity's ruins, our own), into a dart trap facing
  the same way, keeping its items and loot table. A dispenser facing up or down stays as built. Users: the desert
  pyramid (#1196), the Sunken Foundry (#1198), the jungle temples, the Act 9 hangars. Flame and bolt traps can come
  later as new `Launcher` kinds with their own trap blocks.
- Tests: `TrapGameTest` (shoots a player after its tell, never a mob, stops when its store is empty, drops nothing)
  and `TurretsTest.aTrapSeesOnlyWhatStandsBeforeItsFace`.

## Decisions (Ian, 2026-11-29)

- Build both turrets now: the arrow turret and CBC fire control.
- Opening an ammo store refills the worn slots (no separate click or panel button).
- A refill fills an empty slot with the ammo the store holds most of.

## How fire control drives a CBC mount (spike, CBC 5.11.7)

Read from the jar with `javap`: `CannonMountBlockEntity.setYaw(float)` and `setPitch(float)` only set the aim fields
(the yaw and pitch shafts add their rotation each tick, so with no shaft turning the aim holds); the mount clamps pitch
to the cannon's elevation and depression. It fires on a redstone signal from the block on its `horizontal_facing` side
and assembles on one from the opposite side. It exposes an item handler that loads the cannon. So fire control sits
on the firing side, sets the aim by reflection (`compat/cbc/CbcMounts`: no Create or CBC on Exile Core's compile
classpath), holds its signal while it has a target, and pushes munitions into that handler. Not yet seen in a pack
run: the pitch sign per mount facing, and the muzzle speed `Turrets.CANNON` assumes (#477).

## Known limits

- Turrets fire at any `Enemy` mob in range and sight. They never target players, but an arrow can hit a player who
  walks into its path.
- A turret sees from just above its top face, so a block on top blinds it (fire control sees from the cannon).
- Turrets draw from any container touching them (a chest works too); the ammo stores are simply the containers made for it.
- The blocks are models with moving parts (#1838): a turret's head turns and pitches to its target, the arrow turret's
  string stands drawn with a bolt laid while a round is ready, the coin turret's hopper shows its beads, and fire
  control's dials show the rounds in reach and whether its cannon is ready, its lever thrown while it fires.

## Which mod owns what

- **Exile Core**: the ammo stores (`storage/`), refill (`gear/AmmoRefills`; wireless from an AE2 network, `compat/ae2/WirelessResupply`), the turret core, the arrow turret and fire control (`defense/`, `compat/cbc`).
- **exile-rules**: `AmmoRefill`, `Turrets`.
- **Create Big Cannons**: cannons and munitions; the munitions rack only stores them.
- **Exile Legends invasions**: unchanged; turrets are the base defence the doc already expects the pack to supply.
