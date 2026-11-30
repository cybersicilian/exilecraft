# The Ooze Regent

**Rung / act / level band:** proposed side rung 1b, Act 1 into 2 (after the Tolling Ring, before the Splinter
Matriarch), level band 5-12; the boss is level 10. **Fight:** 2.5 minutes (2-3), 2 phases (Dissonant adds a third).
**Status:** drafted (#55; no roster row or core yet, proposed under Open questions).
**Signature verb:** go inside. Its heart can only be struck from within its gel, so the group chooses who dives in
through the opening, and gets them out again before it clenches.

## Who it is

The order cured its slime bindings in sounding pools on the slime islands, and metered Resonance into each pool through
a brass regulator so the gel set evenly. One regulator stuck open. That pool drank for a hundred years and learned to
want, and it still wears the regulator's gauge through the top of its body like a crown. It swallows whatever falls
in. The Ledger's note on the pool reads: "Found the fault. Lost two apprentices and a good anvil finding it. Do not
reach in for the anvil."

## Summon and arena

- **The Sounding Weight.** A cast copper plumb bob on a rope: 3 copper ingots cast in the smeltery's first ingot cast
  (Act 1, after the Tuned Core), 1 rope, 1 seared brick, 1 iron nugget, at the engineering bench. You use it on a
  slime pool on a Tinkers earth or sky slime island. The rope pays out for 60 ticks (creaking line), goes taut, tugs
  twice, the pool heaves for 40 ticks, and the Regent rises out of it over 60 ticks. It is invulnerable and does
  nothing until it has risen. The boss bar ("The Ooze Regent", blue, `NOTCHED_10`) shows for everyone within 32
  blocks.
- **Where it works.** The pool needs an island top with at least a 12-block radius of standing room around it. On a
  smaller island, or anywhere else, the weight comes back up dry (`Cue.no`) and is not used up. One Regent per island
  at a time.
- **Shape.** A disc of radius R round the pool's centre, where R is the island top's radius minus 2, clamped to 12-20
  blocks. It is built of what the island already has: congealed slime, slime grass, skyroot or greenheart trees and
  the pool itself (about 7 x 7 and 3 deep in Tinkers' generation). The earth island variant sits in the sea, so a
  fall off its rim lands in water. The sky island variant floats, so a fall off its rim is a real fall (see the rim
  rule).
- **The rim rule.** No Regent attack pushes anyone outward by more than 1 block. Settle never lands within 4 blocks
  of the rim, and Undertow pulls inward. Walking off the edge is the only way off the island.
- **Leash.** The Regent never goes more than R + 4 blocks from the pool's centre. Dragged further, it drops its
  target, hops home, and heals 1% of its health per second. A player more than R + 4 out, more than 6 blocks below
  the island top or more than 12 above it is out of the arena. Once every player has been out for 100 ticks, it
  sinks into the pool and the fight resets. After 600 empty ticks it is gone, and the weight lies at the pool's
  edge, so a wipe never costs you the summon.
- **Pillaring.** Blocks a player places in the arena during the fight soften. At 40 ticks they show a dripping
  crack overlay, and at 100 ticks they melt. Their items go back to whoever placed them when the fight ends.
- **Digging in.** A player whose feet stay 2 or more blocks below the island top inside the arena for 60 ticks gets
  a Seep. Gel drips from the ceiling of the hole for 40 ticks (a dripping sound), then the hole fills with
  swimmable gel (`regent_gel`, as thick as honey; no suffocation, no damage). They swim up and out.
- **Hollow** seals the arena (#183): a 4-block gel curtain rises at radius R + 1 and holds until the fight ends. On a
  sky island it also stops rim falls.

## Model

**Silhouette:** a stepped, three-tier mound of translucent sky-blue gel. A brass regulator hangs in its middle with
old tools floating round it, and a brass gauge on a stem pokes up through the top like a crown. **Size:** 4 blocks
wide (64 px), 3 blocks of gel (48 px), 3.9 blocks to the top of the gauge (62 px). It is big for Act 1: a player
reaches mid-tier height.

The model is drawn in two layers, as vanilla's slime is: an opaque inner model drawn first, then a translucent gel
layer drawn over it. The gel uses `entityTranslucent`, which draws without back-face culling, so a player inside
sees the walls from within. Everything uses Box UV at 1/16 texel. There is no scale keyframe anywhere: squash and
stretch come from the tiers telescoping, each over a hidden collar box.

**Gel layer** (`OozeRegentGelModel`, sheet 256 x 256). Coordinates in px, y down, ground at root y 24.

| Part | Parent | Box (origin; size) | Pivot | Notes |
| --- | --- | --- | --- | --- |
| `root` | - | - | 0, 24, 0 | |
| `base` | root | -31, -28, -31; 62 x 28 x 62 | 0, 0, 0 | lighter gel; UV 0,0 |
| `rind_n` / `rind_s` | base | -30, -26, -32 / 31; 60 x 26 x 1 | 0, 0, ∓31 | darker, denser rind; slides down 26 px to open a gape |
| `rind_e` / `rind_w` | base | ±31, -26, -30; 1 x 26 x 60 | ±31, 0, 0 | as above |
| `septum` | base | -0.5, -26, -30; 1 x 26 x 60 (rotates 90° for a north-south split) | 0, 0, 0 | hidden below the floor; rises for Half-Clench |
| `mid` | root | -24, -14, -24; 48 x 14 x 48 | 0, -28, 0 | |
| `mid_collar` | mid | -22, 0, -22; 44 x 6 x 44 | 0, 0, 0 | sits inside the base until the mid tier rises |
| `drip` x4 | mid | -1, 0, -1; 2 x 4 x 2 | ±23, 0, ±23 | gel hanging off the mid tier's rim |
| `top` | mid | -16, -6, -16; 32 x 6 x 32 | 0, -14, 0 | |
| `top_collar` | top | -14, 0, -14; 28 x 4 x 28 | 0, 0, 0 | |

**Inner model** (`OozeRegentModel`, sheet 128 x 64, opaque).

| Part | Parent | Box (origin; size) | Pivot | Notes |
| --- | --- | --- | --- | --- |
| `regulator` | root | -6, -5, -6; 12 x 10 x 12 | 0, -20, 0 | brass box at chest height (15-25 px up) |
| `valve` | regulator | -5, -5, -1; 10 x 10 x 1 | 0, 0, -6 | spoked wheel on the north face; spins |
| `window` | regulator | -3, -2, 0; 6 x 4 x 1 | 0, 0, 6 | glow layer |
| `stem` | regulator | -2, -38, -2; 4 x 33 x 4 | 0, 0, 0 | runs up through all three tiers |
| `dial` | stem | -5, -10, -2; 10 x 10 x 4 | 0, -38, 0 | the gauge crown, 48-58 px up |
| `needle` | dial | 0, -4, 0; 1 x 4 x 1 | 0, -5, -2.5 | swings from -60° (open, green) to +60° (clench, red); glow tip |
| `pick` | root | 8 x 2 x 2 head on a 2 x 6 x 2 haft | 12, -10, 8; rot z 30° | flotsam |
| `anvil` | root | -4, -6, -3; 8 x 6 x 6 | -14, 0, 10 | flotsam, rests on the floor inside |
| `bone` | root | -1, -10, -1; 2 x 10 x 2 | 10, -14, -12; rot x 70° | flotsam |

**Hitboxes match the tiers** (multipart, `PartEntity` children, because one box can't follow a stepped mound). The
entity's own box is the base, 4.0 x 1.75. It has three parts: `mid` (3.0 x 0.875), `top` (2.0 x 0.375) and `dial`
(0.625 x 0.625). The `regulator` part (0.75 x 0.625) is the weak point, and it is reachable only from inside. Hits on
any gel part or the dial deal ×0.25. Hits on the regulator deal ×1.0.

**Palette** (Act 0-1 warm browns and brass, with Tinkers' slime colours). Sky gel: #7cc8d6 (base), #4f9fb3 (rind),
#a9e3ea (highlights). The earth variant swaps in Tinkers' green (#7fb35a, #5a8a3c, #b2d98d) on the same UVs. Brass:
#b8873a and #8a5f22. The flotsam is rusted iron (#7a4a32) and bone (#e8e0c8). **Glow layer:** the regulator's
window, the needle's tip and, in Dissonant phase 3 only, veins in the gel (`ooze_regent_gel_glow.png`), all in
Resonance blue-white (#dff1ff). The island type is a synced `VARIANT` byte that picks the texture.

```
            [dial]  <- needle
              ||
         +----||----+        top     32 px
     +---+----||----+---+    mid     48 px
  +--+-------[reg]------+--+ base    64 px (rinds on four faces)
  |    pick   ||  anvil     |
==+=========================+== ground
```

## Animations

Each one is triggered by an entity event (ids are per entity, Frontier's from 70) or by synced data, so every client
sees each tell on the same tick.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle_wobble | always (loop) | 40 | tiers sway ±1 px out of phase; drips swing |
| gather | event 70 | 24 | mid and top sink 4 px (collars hide), rinds bulge 1 px |
| land | event 71 | 10 | tiers drop 2 px past rest, rebound 3 px, settle |
| gape_open | event 72 + synced `GAPE` faces | 30 | valve spins two turns; the gape face's rind slides down 26 px; needle to -60° |
| clench | event 73 + synced `CLENCH` ticks | 40 | needle sweeps to +60°; rinds rise; tiers sink 4 px; tint darkens (render colour) |
| half_clench | event 74 (east-west) / 75 (north-south) | 30 | septum rises at tick 10; the clenched half's rind darkens; valve turns toward it |
| spit | event 76 | 15 | top rises 6 px (collar shows), dial leans back 15° |
| spray | event 77 | 20 | top rises 6 px and turns toward the target, three pumps |
| inhale | event 78 | 20 + 60 loop | mid and top rise 4 px and hold; drips stream inward |
| buffet | vanilla 4 | 10 | base leans 10° toward the target over 8 ticks, then snaps back |
| drink | event 79 | 60 | root sinks 48 px into the pool; dial last |
| erupt | event 80 | 20 | root rises from -48 px with a 4 px overshoot |
| wake (Dissonant) | event 81 | 40 | needle spins three full turns; glow veins fade in |
| death | vanilla 3 | 40 | full clench, then tiers slump 6 px each, the dial tips over, the regulator rolls 40 px out the front |

## Attacks

Damage is a share of an on-band player's full health. **Grace rule:** after any Regent hit of 20% or more, that
player takes no Regent or cork damage for 30 ticks. A player who is expelled or launched also gets 30 ticks of grace
and takes no fall damage.

**Interior rules (the verb).** A gape is an open face: its rind is down, and you can see straight into the clear gel.
Walking into an open face takes you inside. Closed faces push you back out with vanilla entity push. Inside, you move
at 35% speed, the camera gets a pale gel fog (it ends at 6 blocks) and sounds are muffled. Pressure costs 2% per
second. Your hits on the regulator deal full damage. You can always walk out through any face. Projectiles you shoot
from inside ignore the gel parts. Up to 4 players fit inside at once. When it is full, the open face's edge glows
and the gel pushes the next player back. A Clench expels everyone inside 4 blocks out through the nearest open face,
and those caught take its damage. A player who left before it lands takes nothing. Inside tells: the fog darkens
over the clench tell, the valve spins shut, and a creak rises. Outside tells: the needle swings to red and the rinds
rise.

### Phase one (100% to 50%): the pool

It runs a fixed 260-tick cycle, so a group can learn the rhythm. Gape tell t0-t30, open t30-t130, Spit at t50 and
t110, corks at t40, clench tell t130-t170, Clench at t170. It is closed t170-t260, with Settle landing at t220 and
Spit at t240.

| Attack | Tell (see / hear, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Gape and Clench | The valve spins and one face's rind slides down with a suction draw (30 ticks before you can enter). Clench: the needle swings to red, the rinds rise and the creak rises (40 ticks) | One face stays open for 100 ticks; then Clench expels anyone inside | Divers stand by the opening face, go in, strike the regulator, and walk out on the creak. From the centre to the wall is 2 blocks, about 27 ticks at 35% speed, inside the 40-tick tell | Clench 20%; pressure 2%/s |
| Settle | gather (24 ticks, wet gurgle), then it is airborne for 16 ticks while a 6 x 6 shadow marks the landing: 40 ticks in all | It hops at the nearest player and lands its 4 x 4 footprint | Get out of the shadow. Damage covers only the 4 x 4; the 1-block margin is warning | 25%, pushed out to the footprint's edge |
| Spit | spit (15 ticks, a gulp); a shadow follows the glob for its 20-30 tick flight | It lobs a gel glob (0.625 hitbox) at the farthest player. It lands a 3 x 3 puddle of `regent_gel` film that lasts 300 ticks | Sidestep the shadow; don't stand in puddles (50% slower, jumping still works) | 10%, to the legs (Exile Core limbs) |
| Gel corks (adds) | Corks pop off the top tier and arc for 20 ticks (pop sound) | Two corks crawl to the open face and seat on it; a seated cork blocks entry there | Archers and the outside players kill corks before they seat (2 sword hits or 1 full-draw arrow) | bite 5% |
| Buffet | buffet lean (10 ticks, slap of wet gel) | Hits a player hugging a closed face | Don't hug the rind; go in through the gape | 12% |

Rules: it never Settles while a face is open, and it never Spits during a clench tell.

### Transition at 50%: the Drink (the set piece, below)

### Phase two (50% to 0%; to 25% in Dissonant): the drained island

It runs a 300-tick cycle. Two opposite faces gape at t30-t150. Spray at t50 and t280, corks at t60, Half-Clench tell
t70-t100, Undertow tell t90-t110 with the pull t110-t140, clench tell t150-t190. It is closed t190-t300, with the
Double Settle landing at t240 and t270.

| Attack | Tell (see / hear, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Two-faced Gape and Clench | as phase one, on two opposite faces | Open for 120 ticks; Clench at the end as before | as before; the second face halves the walk out | 20% |
| Half-Clench | the septum rises across the middle at tick 10 of a 30-tick tell. The clenched half's rind darkens, bubbles fill it and the valve turns toward it | The clenched half expels its occupants through its own face | Cross to the other half (1-2 blocks). The regulator sits at the centre, so it stays reachable from either half | 15% |
| Undertow | inhale (20 ticks, a hiss rising, drips streaming inward), then a 60-tick pull | Everyone within 12 blocks is pulled toward it at 0.09 blocks per tick, slower than a walk, even a walk on gel film | Walk away to hold your ground, or let it carry you into an open face. It always comes during a gape | 0 |
| Spray | spray (20 ticks). A line of drips runs along the ground down the middle of the fan | A fan of 5 globs over 60°, 12° apart, at one player. Each glob leaves a 3 x 3 puddle | Stand in a gap or step out of the arc. The gaps run straight out from the Regent, so a player being pulled stays in their gap | 8%, at most one glob per player |
| Double Settle | as Settle. The second shadow appears as the first lands, 30 ticks before the second | Two hops. Each landing leaves a 6 x 6 puddle for 300 ticks | Leave the first shadow toward clear floor, not into film | 25% each |
| Gel corks | as before | Three per gape (at most 4 alive) | as before | 5% |

Puddles never cover more than 40% of the arena. When a new one would push the film past that, the oldest dries
first.

### Dissonant phase three (25% to 0%): the regulator wakes

Transition: it clenches, and the needle spins three full turns. The regulator's window flares Resonance blue-white,
veins light through the gel and every puddle brightens (40 ticks, invulnerable). It then runs a 280-tick cycle: two
faces gape t30-t150, the first Pulse lands at t130, the clench tell runs t130-t170, the Double Settle lands at t224
and t254, and the second Pulse lands at t260.

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Pulse | every puddle brightens blue-white and a hum rises (30 ticks) | Everyone standing on gel film takes damage; anyone inside the Regent takes none | The first Pulse of a cycle: be inside, or on clear floor. The second, while it is closed: clear floor | 12% |
| Clench after Pulse | the usual 40-tick tell, starting the tick the Pulse lands | The Half-Clench is gone; the full Clench follows each inside-safe Pulse | Dive for the Pulse, then leave on the creak | 20% |
| Lasting film | - | Puddles last 600 ticks (the 40% cap still holds) | Keep the floor clear by fighting away from old film | - |

Spray, Undertow, corks and the Double Settle carry on as in phase two.

## The memorable moment

**The Drink, at 50%.** This is the scene that changes the arena: it is under the island, under your feet.

1. **Down (60 ticks).** It expels everyone inside without damage, hops to the pool and sinks into it. The pool
   drains a layer every 20 ticks with a long gurgle, and its 3-deep basin becomes a pit floored with gel film.
2. **Beneath (140 ticks).** The boss bar empties to a slow throb. The Regent moves through the island's gel and the
   whole island top heaves. There are three Upwells, 40 ticks apart, one under every player each time. Each spot
   bubbles and spits drips for 40 ticks, then a geyser of gel throws whoever is on it 4 blocks up (15%). No fall
   damage; the 30-tick grace applies.
3. **Up (40 ticks).** A 5 x 5 patch at the middle of the group bubbles, darkens and cracks. Then the Regent bursts
   up through it (30% to anyone in the patch). It leaves a 5 x 5 x 3 crater, and phase two begins.

The arena is now different: a drained pit at the centre, a crater where the group stood, and puddles everywhere it
has been. Every change is a `FightBlocks` entry, restored on death or reset. It is built as an `ArenaScene` step list
(down, beneath, up), with the Regent invisible and untargetable during "beneath". The 12 seconds count in the fight
length.

## Difficulty and fairness

**A first attempt.** The group stands round it hitting gel for a quarter damage, and Settle and Spit wear them down.
Someone goes in on the second gape, stays one swing too long and eats the Clench. They took pressure, a Spit and a
Settle earlier, and they fall at the Drink's Upwells. In phase two, players caught in film can't clear the Double
Settle's second shadow. Undertow drags them in while Spray comes, and they panic sideways across the fan. A typical
first-attempt group reaches phase two with three alive and wipes near 30%.

**Mastery.** Two divers wait where the valve starts spinning, enter at t30, take four or five regulator swings and
walk out on the creak. Two outside players kill corks, bait Spit to the rim side and keep the middle free of film.
Each gape is worth about 25% of the boss's damage per diver. A skilled group finishes in about 2 minutes, against
about 3 for a group that has only just learned it, and takes Clench damage only when it chooses to.

**Why each death is your own.**
- Every attack has one tell, and the tell always means that attack: the valve means a gape, the needle means
  Clench, the septum means Half-Clench, a shadow means a landing, a drip line means Spray, a hiss means Undertow.
- The shortest tell is 30 ticks. Every exit fits inside its tell at the slowest speed the fight imposes.
- Hitboxes follow the stepped tiers, and Settle hurts only the drawn footprint.
- No hit is above 30%, the 30-tick grace stops stacking, nothing stuns, and nothing knocks you off the island.
- Every spit or glob is heard from where it is thrown, and the gulp plays at the Regent's position.
- Melee and range both have jobs: divers fight inside (bows work in there too), the outside players hold the faces.
  Only the regulator is restricted, and that is the verb.

**The hardest combination** (phase two, at t110-t140): Undertow pulling, Spray incoming, the Half-Clench just landed,
and film round the faces. **The way out:** walk straight back. The pull is weaker than a walk on film, and the fan's
gaps lie along the pull, so holding a gap and walking away clears both. Or let the pull carry you into the open
face, where Spray can't reach. In phase three, the hardest moment is the second Pulse landing as the two Settle
shadows close. The 40% film cap leaves at least 200 clear blocks at R = 12.

## Adds

**Gel corks.** Squat gel domes, each round a swallowed brass stopper.
- **Model:** a gel layer of a body (-5, -6, -5; 10 x 6 x 10) and a top (-3, -9, -3; 6 x 3 x 6), with an opaque
  stopper (-2, -11, -2; 4 x 4 x 4) sticking 2 px out of the top. Sheet 64 x 32, sky and earth variants.
- **Behaviour:** health is 2 on-band sword hits. They hop toward the nearest open face and seat on it (1 per face),
  and a seated cork blocks entry. They bite for 5% when touched, with a 40-tick cooldown.
- **Caps:** at most 4 alive (6 at eight players). They dissolve if the Regent leaves its arena.
- After the Regent dies, surviving corks turn passive, and you can catch them in a jar through the critter table
  (`tools/guides/critters.json`) as decor.

## Resonance modes

- **Dissonant:** phase three, above. **Dissonant-only modifier: Gummed** (a Tinkers weapon modifier). Hits coat the
  target in gel, and the fifth hit within 4 seconds roots a mob for 20 ticks (a boss is slowed 30% for 40 ticks
  instead), once per target every 10 seconds. Its one role is pinning.
- **Hollow:** the arena seals (the gel curtain). **Its counter: wait at the gape and it opens behind you.** 20 ticks
  before each gape tell, it opens the face (or pair of faces) with the fewest players within 5 blocks; ties go to the
  face toward its target. The tell is unchanged at 30 ticks, so a group that watches the valve still makes it in.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **Gel Regulator** (core; see Open questions for what it opens) | 1 per player (per-player loot) | 25% per player |
| Congealed sky slime (the slimesteel ingredient; the earth variant drops congealed earth slime plus 2-4 sky) | 6-10 | 4-8 |
| The slime binding upgrade the issue names (its exact form is Exile Tinkers' call) | 1 | 1 |
| Tinkers material: **slimesteel** via its ingredient, no new part material (#55). Its one role is overslime: tools that mend themselves | - | - |
| Trophy part: **valve-wheel shield face**, a Neo Tinkers shield face in the regulator's spoked look, with the stats of the metal it is cast in | 1 | 5% |
| Apotheosis gems | 1 uncommon | 1 common |
| Exile Core copper coins | 30-40 | 20-30 |
| Dissonant: Gummed modifier | 1 | 10% |

Its death sets `boss/ooze_regent` and calls `Resonance.bossFell`. Items from softened placed blocks are returned to
whoever placed them.

## Sound

All are `exile_frontier:entity.ooze_regent.*` unless marked as a cork.
- `rise`: a pool heaving and a long wet inhale. `gather`: gel compressing with a low gurgle. `land`: a heavy wet slap
  and a thud through the ground.
- `gape_open`: a brass valve squealing, then suction. `clench_creak`: a rising wood-and-rubber creak, exactly 40
  ticks. `clench`: a hard wet squeeze.
- `half_clench`: a shorter creak, 30 ticks, panned to the clenched side.
- `spit_gulp`, `spit_splat`, `spray` (three pumps). `inhale`: a hiss rising to a roar of air, looping for 60 ticks.
- `buffet`: a wet slap. `inside_loop`: the regulator ticking, heard muffled, while your camera is inside.
- `drink`: draining gurgles. `upwell_bubble`: bubbling under you, 40 ticks. `erupt`: ground cracking, then a gel
  burst.
- `pulse_hum` (Dissonant): a rising tone. `death`: a long deflation, then the regulator rolling out with a brass
  clank.
- Corks: `cork_pop`, `cork_seat` (a squeaky stopper sound), `cork_squish`.

## Build plan

**Classes** (`boss/regent/`; each under 600 lines):
- `OozeRegentEntity`: attributes, synced data (`PHASE`, `GAPE` face bits, `CLENCH`, `SUBMERGED`, `VARIANT`), the
  cycle scheduler per phase and its tick tables as data, parts, and the damage multipliers.
- `RegentInterior`: who is inside (eye inside the base box), slow, pressure, capacity, expel, and the
  regulator-only ×1.0 rule. Its client half (`RegentInteriorClient`) adds the fog, the muffle and the pick rule: gel
  parts are not pickable while the local camera is inside, so the regulator is.
- `RegentSettle`, `RegentSpit` / `GelGlobProjectile`, `RegentUndertow`, `RegentDrink` (an `ArenaScene`),
  `GelCorkEntity`.
- `SoundingWeightItem` (the summon, the pool and radius check, `Cue.no`), `GelRegulatorItem`.
- Client: `OozeRegentModel`, `OozeRegentGelModel`, `OozeRegentAnimations` (with `Keys`, as on
  `claude/frontier-art-14`), `GelCorkModel`, and the renderer with the gel layer and the glow layer.

**Data:** the `regent_gel` film and swimmable gel blocks, the loot tables (`entities/ooze_regent`,
`entities/gel_cork`), the weight recipe, sounds.json, lang, the `#c:bosses` tag (Adrenaline), and its bestiary
pages: `data/exile_frontier/exile/bestiary/ooze_regent.json` (kind boss, act 1, level 10, habitats the earth and sky
islands, weaknesses `inside`, resistances `blunt`, stages as on the Slag Regent's page) and `gel_cork.json`. Its
Systema name for the bestiary is *Myxarchus regulator*. It also needs a row in `docs/progression/ledger/bosses.csv`,
which is the owner's job, not this plan's.

**Reused from the built bosses:** the leash, walk-home and heal (the Slag Regent's 32 and the Keeper's 30), the
synced `PHASE` and its Dissonant check, the boss bar handling, `Resonance.dissonant` and `hollow`, the flag on death
through `FoundryData`, and the Slag Regent's timed fire map, extended into puddles.

**Should be shared boss primitives** (the same names as the Warden's and the Drill Abbot's plans):
- `BossArena`: centre, radius, vertical bounds, leash, players in reach, reset on empty, the Hollow seal, softening
  of placed blocks, the dig-in Seep.
- `Telegraph`: floor shapes (square shadow, disc, fan with gaps, drip line) with a lock tick and a fire tick, synced.
- `BossPhases`: thresholds, Dissonant's third phase, invulnerable transitions.
- `FightBlocks`: temporary block edits (the pool drained, the crater, film, gel fill) saved across reloads and
  restored after the fight.
- `ArenaScene`: the Drink's step list.
- Weak-point parts: multipart `PartEntity` boxes with per-state damage multipliers.
- Player grace: 30 ticks of immunity after a big hit.
- `BossBarHost`.
- **`EnterableBody`** stays inside this boss until a second boss wants it. Its extraction path is
  `RegentInterior`'s interface: inside test, multipliers, expel, client fog.

**GameTests** (`OozeRegentGameTest`):
1. The weight spawns the Regent at a valid pool, and returns dry (not consumed) at a small island or in plain water.
2. A player walking into an open face is inside. A closed face pushes back. A seated cork blocks entry.
3. Damage: gel and dial ×0.25, the regulator ×1.0 only from inside, arrows shot from inside reach the regulator.
4. Clench lands exactly 40 ticks after its tell. A player who leaves at tick 39 takes 0, and one inside takes 20%
   and is expelled 4 blocks with 30 ticks of grace.
5. From the regulator to the nearest open face at 35% speed takes 30 ticks or less (the exit fits the tell).
6. Settle's shadow is down 40 ticks or more before landing, never within 4 of the rim; damage covers only the
   footprint.
7. No attack pushes anyone outward more than 1 block (fuzzed over 500 cycles).
8. The Spray's gaps hold: a player in a gap being pulled by Undertow takes 0 (fuzzed).
9. Film never covers more than 40% of the arena; the Seep fills a dug hole after 60 + 40 ticks, with no damage.
10. The Drink: the pool drains and the crater forms, and both are restored on death and on reset, including after a
    reload.
11. Leash and reset: dragged past R + 4 it goes home and heals; 600 empty ticks returns the weight.
12. Phase three only in Dissonant at 25%; the Hollow face pick; drops and the flag on death.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Gel Regulator opens slimesteel alloying in Act 1-2.
- Row: optional side rung 1b, with its core and gate.
- Name: The Sounding Pool (no clash with the Slag Regent); the file keeps its name until the rename lands.

The questions as the planning pass left them:

1. **What the Gel Regulator opens.** (a) **Slimesteel alloying at Act 1-2.** Set on a smeltery controller, it lets
   the smeltery alloy that one recipe before alloying opens at Act 4 (hook 4). Slimesteel's sky-island ingredients
   are already Act 1, so the material table and the core finally agree. (b) Tinkers' slime movement gear (slime
   boots, slimesling), as a bounce tier. (c) No tech: a trophy-only side boss. Recommend (a).
2. **Its place on the ladder (the roster row).** (a) A side rung 1b beside the Tolling Ring, optional like Mowzie's
   bosses beside rung 5. The row would read: "1b | The Ooze Regent (ours) | a Tinkers earth or sky island's slime pool,
   with a Sounding Weight | Gel Regulator | slimesteel alloying". (b) A required rung between the Ring and the
   Matriarch, with the Matriarch's summon needing a slimesteel part. Recommend (a).
3. **Two Regents.** The Slag Regent (rung 5) already uses the word, and players will mix up "Regent's Ember" and the
   Regent drops. Options: keep both names, or rename this boss to one of these:
   - The Sounding Pool (what it was)
   - The Ooze Sovereign (#55's family name for the slime bosses)
   - The Stuck Regulator (the fault that made it)

   Recommend the Sounding Pool.
