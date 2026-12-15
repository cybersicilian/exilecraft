# The Sapper Leviathan, Last Heresy

**Rung / act / level band:** rung 9 (second wave, any order with the Crane Foreman and the Iron Harrier) / Act 9 /
monster level 80 (band 75 to 85). **Fight:** 4 minutes (3 for a skilled group, 5 for a scraping win), 2 phases (3 in
Dissonant). **Status:** new (2026-12-03). It takes the Siege Loom's place by Ian's card ("I would also like a leviathan
worm boss in there"; the worm replaces the Loom and is an armoured living worm), and the old trio is redone from
scratch ([#563](https://github.com/cybersicilian/exilecraft/issues/563)). Model, skin, clips, effects and its own
particles are written ([#2079](https://github.com/cybersicilian/exilecraft/issues/2079)). The fight is written, not
compiled ([#2999](https://github.com/cybersicilian/exilecraft/issues/2999), `boss/leviathan/`): both phases and
Dissonant's third, the chain and its lever, the anchor scene with its wall slab as blocks, the Stall
(`tools/structures/leviathan_stall.py`, `LeviathanStall`) with its feed chute, gouge ring, gallery and spoil that
churns, slumps and refills, plate lice, the goad-hands, the shared `SpinePath`, Taken Under, the loot table, the core
and Overreach. Owed: the art pass (clip re-keys from the audits, drawn icons, the chute's face, real sounds) and a
first play.
**Signature verb:** make it overreach. Its bronze ring-plates part only when its body is at full stretch, so draw its
strike to the very end of its reach and cut the raw seams before it recoils.

**Lever (a condition, #1130):** the worm is stretched when its spine spans at least 95% of its length (head to the
chain's anchor while it is chained, end to end on a breach arc, maw to maw in Dissonant). It never asks what drew it
out. It strikes at the warmest thing in reach: a player standing on the reach line, a servant or tamed beast it lunges
at, a contraption carrying a carcass, an illusion from a spell, or plain bait, since it is a glutton and eight or more
pieces of raw meat thrown on the floor draw its next lunge (the Ledger's margin says so).

## Who it is

The order found it under the Stonewood Barrens, eating the roots of a forest that had already turned to stone. They
ringed it in engine bronze, bolted carbide teeth into its three jaws, put a goad-seat on its collar and chained it to
the wall of a hangar between sieges. It undermined walls for them through the Long Siege: where the Leviathan went,
towers knelt. The Mossback was the order's first heresy, a living thing cased in brass; this was its last, and the
largest. When the order scattered they left it chained and starving in its stall, and it went torpid. The Second
Starfall woke it hungry. Ledger margin: "Armour everywhere but where it stretches. Let it reach."

## Summon and arena

- **Hangar.** The Stall, buried under the Stonewood Barrens (the hangar row in the Act 9 plot), sealed behind a Cast
  Lock until a hangar key opens it (what the key is cast from is open: Resonant motes were dropped, #533 call 2).
  The Pilot, the Act 9 resident, is found in the crew room off its gallery once the Leviathan falls.
- **Call.** A **gorging cask**: sixteen raw meat of any kind and a bronze cask hoop, packed in a
  Create mixer. Rolled into the feed chute in the west wall, it tumbles into the yard, the spoil heaves, plates grind,
  and the head rises out of the floor at the anchor end (100 ticks, invulnerable, the intro card stamps *The Sapper
  Leviathan, Last Heresy*).
- **Shape.** A vault 64 long (x, west to east), 40 wide (z), 18 high, walls of hangar plate (Foundry-stone rules:
  unbreakable without a beyond-tier tool, blast-proof, no vanilla spawns). The **anchor**, a bronze ring-bolt the
  size of a door, is set in the east wall at floor + 3, with 26 blocks of chain to the worm's collar. The floor is a
  5-wide walkway of plate round the edge and a sunken **yard** of packed spoil inside it, 2 deep.
- **The gouge ring.** Decades of chained lunges cut a half-ring of gouges into the floor at the chain's reach: the line
  where its strike stops. The game draws nothing; the floor already shows it. When a link pops (below), a fresh line
  of sparks scrapes across the floor at the new reach before the worm can lunge again.
- **The gallery.** The handlers' walkway runs along the west wall at floor + 6, with two stairs down. It is inside the
  worm's rearing reach, so it is a vantage, not a refuge.
- **Arena rule and anti-cheese.**
  - **Leash.** The fight is live while any player is in the vault. If none is for 200 ticks, the worm coils in its
    stall, heals 2% of max health a second to the top of its phase, and the yard settles; the summon is spent only on
    a kill. After the chain breaks it stays loose on a reset, coiled in the yard.
  - **Digging.** Players may dig the spoil (it is the worm's water and refills as it swims, `FightBlocks` restoring it
    over 300 ticks); the plate under it and the walls are not diggable.
  - **Placed blocks.** Its body breaks any player-placed block it touches, which drops as an item. A pillar is just a
    taller target: anyone more than 8 blocks over the yard for 40 ticks draws a rearing lunge with the normal tell.
  - **Outside damage.** Damage from outside the vault is refused (the Hollow seal makes it plain).
  - **Hollow** seals both stairs and the chute behind a soft blue-white Resonance pane until the fight ends.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy, in the spoil only.** Its breaches and lunges
crater the yard's spoil and break placed blocks; the plate under the spoil, the walls, walkway, gallery, anchor and
chain keep Foundry-stone rules, and `FightBlocks` restores the spoil over 300 ticks. **At rest** it dozes coiled in
its stall, hull steaming. **In the fight** it undermines: the spoil behind it slumps into a trench, cracking with dust
first, and refills over 300 ticks. A slump never crosses the gouge ring, so its reach line always reads.

## Model

**Silhouette in one line:** a worm as thick as a cart is wide, ringed in verdigrised bronze bands over oxblood flesh,
with a three-jawed maw of grey carbide teeth and a brass goad-seat riding its collar like a saddle. **Size:** 48 blocks
long, 4 thick (5 at the collar), 14 ring segments. **GeckoLib** (Ian's boss bar: animated, imposing, every blow read
in its wind-up): a long chain of bones whose places come from code, clips layered over them, and Monster Expansion's
parts riding the bones (`PartedBoss`).

| Bone | Size (blocks, px at 16 a block) | Pivot | Notes |
| --- | --- | --- | --- |
| `root` > `head` | skull 5 × 4.5 × 2.75 (80 × 72 × 44), with `head_cap`, `scar` and `throat` | the collar's front | Eyeless; `scar` is the pale ring where the order cut its eyes out; `throat` the gullet a `retch` swells |
| `maw_top`, `maw_l`, `maw_r` | empty mounts turned 0°, 120° and -120° about the snout | the skull's front rim | Each holds `jaw_<n>` (4 × 4 long, four steps narrowing to the tip and a keel; rest x 17° so the three meet in a bud, -x opens it) and `teeth_<n>` (carbide studs, breakable) |
| `collar` | 5.5 × 5.5 × 2.5, an eight-bar ring over a cross | `root` | `collar_buckles` (tarred hide straps), `shackle` on the underside, `goad_seat` (brass chair) with `goad_coil_l/r` and their `goad_core_l/r`, `goad_lamp` and its `goad_lens` (it turns to its target) |
| `seg_00` … `seg_13` | empty joints, 2.5 blocks apart, each a child of the one before (`seg_00` of `collar`) | the previous segment's tail | Each carries `flesh_NN` (the core, a cross 60 × 30), `plate_NN` (an eight-bar ring plate 4.25 across, 2 deep, three bolts) and `seam_{NN-1}` (the raw band between two plates); a stretch slides each joint back 10 px |
| `tail` | 3 × 3 × 4, with `tail_lip_l/r` and `tail_wire` | `seg_13` | The sewn mouth under bronze wire (it opens in Dissonant) |
| `chain_0` … `chain_11` | two links a bone | from the shackle along the floor to the anchor | Placed by code along the catenary; taut is straight |

From `seg_10` the body tapers (8% a segment) and its pivots drop so the belly stays on the floor. The full-girth
segments share two skins by parity, and the seams one, through `geo_paint`'s `"same"` key, so the 531 cubes fit one
2048² sheet. The clips move the rings along a path (`geo_spine.py`: the head draws it, each joint follows at its
spacing), so a coil, a sweep or a breach trails behind the head as a body does.

**Texture.** 2× HD skin from palette ramps (`geo_paint.py`): engine bronze with verdigris in the plate seams and bright
wear where plates rub; flesh from deep oxblood to raw rose at the seams, cream scar round every bolt; carbide teeth
blue-grey; tarred black hide; iron chain. **Glow (`_glowmask`):** the goad-seat's coils and lamp (Resonance blue-white),
and each seam's inner band, lit only while open (a per-bone glow strength, `BossGeoRenderer.GlowStrength`), so an open
seam reads across the vault. **Cracks (`_cracks`):** three stages per plate; a plate whose part breaks falls off as a
block-sized bronze shard and leaves its flesh bare for the rest of the fight (organic parts wound: a bare segment
shows cuts that bleed in its own particles).

**Parts (BossParts zones).** Plates ×0.2 (clang), seams ×2.5 while open and ×0 shut, bare flesh where a plate fell ×1,
the maw ×1.2, the goad-seat 4% of max health on its own pool, the teeth (three clusters, 2% each) ×1. The spine is a
path the head draws and the segments follow at fixed spacing (`SpinePath`, below), synced each tick.

```
                  goad-seat
  anchor ~~~~~~~~~~~~~~~~~~~~~~~ [collar]>=<(  maw
  (east wall)   chain           /  head
     seg_13 ... seg_00 =[]=[]=[]=[]=[]=[]=[]
                     <------------- 48 blocks ------------->
```

## Animations

Server-driven: the spine path, the chain's slack, the phase and which seams are open are synced data (`SPINE`,
`SLACK`, `PHASE`, `OPEN_SEAMS`); one-shots are entity events from 70 on, each starting its clip on the action
controller with transition 0 and the shared quarter-second cut blend.

| Clip | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `idle` | loop | 80 | A slow peristaltic swell runs tail to head; plates clink; the goad lamp sweeps |
| `slither` | loop (move controller) | 40 | Side to side along its path as it crawls, the head steady |
| `rear` | event 70 | 24 | The front third draws into an S; the jaws flare; the goad lamp locks on |
| `lunge` | event 71 | 10 | The head drives along the lane; the jaws snap at the end |
| `stretch` | event 72 | 50 (P1) / 30 (P2) | Held at full length: every plate slides apart, the seams bulge and glow, the body trembles |
| `recoil` | event 73 | 16 | Plates slam shut front to back in a rattling wave; it draws back |
| `sweep` | event 74 | 30 + 20 | It rolls on its side, the tail coils toward a flank, then the whole length scythes round the anchor |
| `retch` | event 75 | 40 | A lump swells at the tail and travels segment by segment to the maw (its own track), which gapes |
| `dive` / `surface` | events 76 / 77 | 20 / 16 | It pours into the spoil, plates last; it heaves up through it |
| `thrash` | event 78 | 20 + 40 | The goad crackles white; the head beats a figure-eight |
| `breach` | event 79 | 50 | P2: an arc out of the floor and back in; `stretch` at its apex |
| `coil` | event 80 | 40 + 20 | P2: it rings a cluster of players and closes |
| `chain_break` | event 81 | 140 | The set piece (below) |
| `unseam` | event 82 | 30 | Dissonant: the tail's wire bursts and a second maw opens |
| `summon`, `death` | events 83 / 84 | 100 / 120 | Rise out of the spoil; die stretched, plates sliding off one by one |

Effects (`sapper_leviathan.effects.json`) on every clip's clock: spoil spray where it breaks the floor, plate grit on
`recoil`, bile drips on `retch`, Resonance sparks off the goad, sparks along the floor when the chain drags. Its
particles are its own (`boss_particles/sapper_leviathan.json`: spoil clods and their dust, plate grit, bile, blood,
goad sparks, chain sparks), never vanilla's stand-ins.

## Attacks

Damage is a share of an on-band player's health. No single hit tops 40%; after any launch or knockdown the player has
40 ticks of grace (`AttackDirector`), and at most two tells are in flight at once.

### Phase one: the chain (100% to 50%, about 2 minutes)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Lunge** (the verb) | The goad lamp swings to the target and locks; the front third rears into an S with a rising groan; a 2-wide dust lane draws from the maw to where the strike will stop. 24 ticks | The head drives down the lane. If the target was at or past the reach, the chain snaps taut with a clang and the worm **overreaches**: held at full stretch for 50 ticks, every seam open (×2.5), then it recoils | Inside the reach: step off the lane. To open it: be on the gouge line, or put bait, a servant or a contraption there, and stand clear of the lane's end | 35% |
| **Link pop** (follows each overreach) | A link bursts with a crack; a line of sparks scrapes across the floor 2 blocks beyond the old reach. 20 ticks, always before the next lunge | The reach grows 2 blocks (at most four times before the chain breaks at 50%) | Read the new line; anyone who was safe just past the old one is now inside | none |
| **Yard Sweep** | It rolls on its side, plates rasping; the tail coils toward one flank; a curved dust band shows the arc its body will cut. 30 ticks | The whole length scythes 120° round the anchor, knocking outward | Get past the reach line, or in close under the anchor (within 4 blocks of the wall, where the chain bunches and the body cannot follow) | 30% |
| **Retch** | A lump swells at the tail and creeps segment by segment to the maw, with a wet grinding gurgle (40 ticks: you see it from anywhere in the vault); then 30 ticks of flight with a dust circle (radius 1.5) under each clod | Five gorge clods (its own projectile: chewed spoil glistening with carbide grit) on players **outside** the reach; each leaves a 2 × 2 bile slick (slows) for 200 ticks | Move off your circle. It answers a group that only ever waits beyond the line | 15% each |
| **Undermine** | It dives into the yard; the chain drags along the floor in a spark furrow; a 3 × 3 of floor bulges and cracks under a player inside the reach, plates rattling below. 30 ticks | It bursts up through the square and launches whoever is on it 3 blocks; the square is churned to a 1-deep hole for 300 ticks | Leave the cracking square | 30% |
| **Goad Thrash** | The goad-seat's coils crackle and flash white; the worm shudders head to tail. 20 ticks | 40 ticks of figure-eight head beats within 6 blocks of the head | Back off the head. Break the goad-seat (its own pool, 4% of max health) and it never thrashes again, but, free of the goad, it lunges a third more often | 25% |

**Transition, the anchor (at 50%):** the set piece below. 140 ticks, invulnerable, nothing else lands.

### Phase two: loose (50% to 0%, or to 25% in Dissonant; about 2 minutes)

The chain trails from its collar and drags through the spoil after it, so its path under the floor always shows as a
furrow of sparks. It swims anywhere in the yard and can rear onto the walkway.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Breach** (the verb) | The furrow races ahead of it; two dust rings mark where the head comes up and where it goes back in, 12 to 16 blocks apart, and the head's ring rumbles. 30 ticks | It arcs out of the floor between the rings, belly 3 blocks up at the top. At the apex it is at full stretch for 30 ticks, every seam open (×2.5) | Stand off both rings but under the span: melee reaches the belly seams, range reaches all of them | 35% on either ring |
| **Surface Strike** | A ring of cracks round a player, with the furrow running to it; the jaws break the surface first. 24 ticks | The head erupts and snaps along a 6-block lane | Step out of the ring, then off the lane. No stretch: its body is buried | 30% |
| **Chain Whip** | The trailing chain lifts out of the spoil in a straight line, taut and humming. 25 ticks | It whips across a 24-block lane | Step off the lane. A whip never lies across a breach ring | 25% |
| **Coil** | It surfaces round a cluster of players and runs in a ring (radius 7), plates rasping; the gap at its tail end is the only open stretch of the ring, and it closes as it goes. 40 ticks | It constricts: anyone still inside takes the hit and is knocked down | Leave through the closing gap, or over the walkway if the ring runs against it. Coiled, it is shut tight: nothing opens | 40% |
| **Retch** | As phase one, three lumps one after another | Three volleys of four, from wherever its head is up | As phase one | 15% each |

### Phase three, Dissonant only: two maws (25% to 0%, about 1 minute)

At 25% the tail's bronze wire bursts (`unseam`, 30 ticks, invulnerable): the order had sewn a second mouth shut.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Twin Lunge** (the verb) | Both maws rear, each with its own lane, at two different targets (never the same player) | Both strike at once. If the two lanes point apart and both reach their ends, it is stretched between them: the middle six seams open for 40 ticks | Split the group: one target on each side, each at the end of its lane. Anyone else stays off both lanes | 30% each |
| **Breach** | As phase two, from either end | As phase two | As phase two | 35% |
| **Coil** | As phase two, radius 6 | As phase two | As phase two | 40% |
| **Twin Retch** | Two lumps, one creeping each way from the middle | Two volleys of four, one from each maw | As before | 15% each |

## The memorable moment

**The anchor.** At 50% the worm turns its blind head on the player farthest away and throws everything into one last
chained lunge. The chain snaps taut, and does not hold: links pop one after another back toward the wall, eight
clangs each louder than the last, sparks spraying off the floor. The anchor plate groans in the east wall and the
plate around it cracks outward (dust falls in a marked 9 × 5 footprint for 40 ticks). Then the wall tears: the anchor
rips free with a slab of hangar plate that crashes into the yard (`FightBlocks`, restored on reset or death), opening
the bore behind it that the Leviathan has strained toward for a century. It whips its head round, the loose chain
cracks across the vault once, and it pours into the floor. Nobody is hit by the slab who stood off the footprint.
Built as an `ArenaScene` step list: one long `chain_break` clip, eight scheduled link pops on its clock, the wall slab
as FightBlocks with its fall marked, then phase two.

## Difficulty and fairness

**A first attempt.** The group crowds the head to hit it, eats lunges and sweeps, and learns that plates shrug off
damage. Ranged players stand past the reach and get retched on. When a link pops, someone who had found a safe spot
just beyond the line is suddenly inside it. Phase two's breaches catch people standing on the rings, and the first
coil takes anyone who doesn't see the gap. A typical first wipe comes early in phase two.

**Mastery.** One player baits each lunge at the gouge line (or throws meat there and steps aside) while the rest wait
at the seams; every overreach is 50 ticks of ×2.5 across thirteen seams. They read each new spark line before the next
lunge, decide early whether to break the goad-seat, and in phase two they move under each arc as the rings show. That
group finishes in about three minutes and breaks most plates off along the way.

**Why each death reads as the player's own.** Every lunge draws its lane; every link pop draws its new line before the
next lunge; the retch lump is visible from anywhere for 40 ticks; the chain's furrow always shows where it is under the
floor. Hitboxes are the drawn segments. The anchor slab's footprint is marked 40 ticks ahead. There are no holds: the
coil knocks down and lets go.

**The hardest combination and its way out.** Phase two (or three): a breach rising, a chain whip humming and a retch
in the air. The way out is fixed by rule: no whip lane crosses a breach ring, no clod lands on a ring, and the
`AttackDirector` holds the third tell until one of the first two lands. Step under the arc, between its rings.

**Scaling.** Health: base 650 (solo) before level scaling, ×(1 + 0.75 × (players − 1)); armour 20 on the flesh,
plates as above; no knockback. One player: the overreach holds 60 ticks, retch volleys of three, the coil's ring
radius 6. Eight players: two lunges in turn from one rear (two targets), retch volleys of eight, a second chain whip
in phase two, coil radius 9.

## Adds

**Plate lice** (cap 6): palm-sized bronze-backed lice that live under its plates. Two scuttle out of a seam each time a
plate breaks. They bite (5%), and a louse that reaches a bare segment crusts it over again in 200 ticks (the bare flesh
plates back to ×0.2). One hit kills one. Model: a 6 × 3 × 8 px louse with a bronze back and twelve legs.

The hangar's muster (woken crews raiding the nearest town, Act 9 plot) is its **goad-hands**: two-pole automaton
handlers in tarred aprons who did the driving. They have no part in the fight. Their model is a 12 × 28 × 8 px
automaton with a forked goad.

## Resonance modes

**Dissonant:** phase three at 25% (two maws, above), and Adrenaline is on. Dissonant-only Tinkers modifier:
**Overreach** (melee weapons): a hit on a target within one second of its own attack landing or missing deals 30% more.
Drops only from a Dissonant or Hollow kill.

**Hollow counter: bait it from the same place twice and it stops short.** If the last two overreaches were drawn
within 2 blocks of the same spot, the next lunge at that spot stops 3 blocks short of it, stays shut, and retches
there instead. Phase two: if the same player stood under the last two arcs, the next breach comes up under them. Move
the bait.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| Leviathan Core (goes into the Stellar Cannon's frame, Ian's card 2026-12-05 on #563) | One per player present | One |
| Carbide teeth: tungsten's form (DESIGN-CALLS C8, drill carbide folded into tungsten) | 10 to 14 | 4 to 6 |
| Trophy part: **Sapper's jaw**, a three-pronged pickaxe head cut from its maw, with its own model | One | Never |
| Apotheosis gem at the boss's level (ancient-eligible at 75+) | One per player, epic or better | One, rolled |
| Exile Core coins | 2 diamond beads per player | 1 diamond bead |
| Overreach modifier (Dissonant and Hollow only) | One | One, 25% chance |

No finished gear. The feed chute takes a new gorging cask for a repeat.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.sapper_leviathan.idle` | A deep wet swallow under grinding bronze; slow plate clinks |
| `boss.sapper_leviathan.rear` | A rising groan from a throat the size of a tunnel; jaws parting with a sticky crack |
| `boss.sapper_leviathan.lunge` / `snap` | A rushing scrape; three jaws snapping shut on carbide |
| `boss.sapper_leviathan.taut` | The chain going taut: one huge iron clang that rings in the vault |
| `boss.sapper_leviathan.stretch` | Plates sliding apart, then a low pained keen while it hangs stretched |
| `boss.sapper_leviathan.recoil` | Fourteen plates slamming shut front to back, a rattling cascade |
| `boss.sapper_leviathan.link_pop` | A cracking link and sparks hissing along the floor |
| `boss.sapper_leviathan.sweep` | A long rasp of plates on spoil |
| `boss.sapper_leviathan.retch` | A gurgle climbing up the body, then a heave and spatter |
| `boss.sapper_leviathan.burrow` / `burst` | Spoil pouring; a heaving eruption |
| `boss.sapper_leviathan.goad` | An electric crackle and a whip-like snap |
| `boss.sapper_leviathan.chain_drag` | A grinding drag with sparks, its place in the vault always audible |
| `boss.sapper_leviathan.anchor` | Eight clangs rising, a wall tearing, a slab crashing |
| `boss.sapper_leviathan.unseam` | Wire snapping, then a second, higher voice |
| `boss.sapper_leviathan.death` | A long exhale and plates sliding off one by one onto spoil |

## Build plan

**Classes (Exile Frontier, `boss/leviathan/`):**
- `SapperLeviathanEntity` (`FrontierBoss`, `PartedBoss`): phase, synced spine and open seams, damage routing, leash
  and reset, death sets `boss/sapper_leviathan` and calls `Resonance.bossFell`.
- `LeviathanChain`: the anchor, the reach and its pops, slack and taut, and the stretch test (the lever) for every
  phase; one place answers "is it stretched?".
- `LeviathanMoves`: the attacks as `windup` tells with `GroundMark` / `GroundLane` / `GroundArc`, admitted by the
  `AttackDirector`.
- `GorgeClodShot` (`BossShot`, own model and `flight` clip), `PlateLouseEntity`, `GoadHandEntity` (muster only).
- `GorgingCaskItem`, `FeedChuteBlock` (summon, as `KindledCrucibleItem` and `StormLensItem` do).
- Client: `SapperLeviathanGeoModel` sets each segment's bone from `SPINE`, each seam's glow from `OPEN_SEAMS`, and the
  chain's links along the catenary; the rest is the shared `BossGeoRenderer`.

**Data:** entity types, sounds and .ogg slots, lang (name, epithet, defeat line, finisher line), loot table, the
gorging cask recipe, the Stall structure template under the Barrens (worldgen thread), hangar plate block, bestiary
page, the boss particle set, the finisher row (Taken Under, [finishers.md](finishers.md)).

**Reused:** `FrontierBoss` (phase, bar, Hollow seal), `BossArena` (leash, walk home and heal), `GroundMark` and its
lanes and arcs, `AttackDirector`, `BossParts` (wear and breaks for plates and teeth), `FightBlocks` (the slab, churned
holes, refilled spoil), `BossFinisher`, `BossParticles`, the intro card.

**Should become shared:** **SpinePath**, a head-drawn path that segments follow at fixed spacing, with a burrow flag
per point and a cheap sync. The Crucible Wyrm (44 blocks of beads) and the Mossback's burrow want the same thing; the
Wyrm's plan should take it rather than write its own.

**GameTests:**
- A lunge at a target beyond the reach ends on the reach line, and the seams open for exactly 50 ticks; a lunge at a
  target inside the reach opens nothing.
- Each overreach pops one link and the new spark line shows at least 20 ticks before the next lunge; four pops at most.
- Eight raw meat on the floor at the reach line draw the next lunge there, with no player near.
- Retch never targets a player inside the reach in phase one.
- The anchor scene is invulnerable for 140 ticks; the slab lands only in its marked footprint.
- A breach's seams open for 30 ticks at its apex; a whip lane never crosses a breach ring.
- A seam hit frees a player held by Taken Under.
- Hollow: two overreaches drawn on one spot make the next lunge there stop 3 short.
- No player in the vault for 200 ticks: it coils, heals to its phase top, and the spoil restores.

**Bestiary page:** the Sapper Leviathan, *Annulovermis cunicularius* (the ringed worm that mines), in the scholarly
voice: its eyes taken out by the order, the plates bolted through living hide, the seams. Its kill and Resonance mode
go in the boss ledger (`docs/progression/ledger/bosses.csv`, the Loom's rows renamed).

**For the Concord Engine re-plan** (Ian: the three combine into one boss, plan 25): the Leviathan is the coupled
engine's body. The Crane Foreman rides its collar as the goad-seat's replacement, and the Iron Harrier perches on the
crane's mast.

## Open questions

1. **The Mossback tie.** Default applied: the Mossback (the *First Heresy*) and the Leviathan (the *Last Heresy*) are
   the order's first and last living engines, named in both bestiary pages. Or keep them unrelated.
2. **The Pilot.** Default applied: the Act 9 resident is still found here, in the crew room off the gallery, as at the
   Loom's hangar. Or move the Pilot to another hangar.
