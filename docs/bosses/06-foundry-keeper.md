# The Foundry Keeper

**Rung / act / level band:** rung 4, Act 4, levels 28-36 (boss level 34). **Fight:** 2.5 to 3 minutes, 2 phases
(3 in Dissonant). **Status:** built (`boss/FoundryKeeperEntity.java`, `boss/CastCopyProjectile.java`, `foundry/`),
drawn on GeckoLib since 2026-12-03 (#1967; see "As built" under Model).
**Signature verb:** quench it: read its heat, and when it glows white, drop cold water on it so thermal shock cracks
the iron.
**Lever (a condition, #1130):** the Keeper is quenched when water, or anything cold, reaches it while it glows white.
It never asks how the cold got there: a sluice, a bucket filled at the quench basins, a Create pipe or spout, an Ars
water glyph, an Iron's frost spell, ice or snow under its feet, powder snow, a snowball. What counts is data: the
`exile_frontier:quenching` fluid, block and damage type tags. **Built (#1130):** the heat meter, white heat, quench,
steam, brittle and blowout (`ThermalShock` in exile-rules, `ColdContact`, `FoundryKeeperEntity`); the sluices, the
renderer's heat tint and the rest of this plan are still to build.

## Who it is

The old crew built the Keeper to run the great floor when the furnaces were too hot for people. It poured, cast and
kept the ledgers square, and when the Foundry sank it kept working, because nobody told it to stop. It holds the
Archivist to his books and the stair to its seal. Cast iron does one thing badly: go from white heat to cold water
all at once. The crew knew that, and they hung the sluices.

## Summon and arena

- **Call.** As built: at night, talk to the bound Archivist in the Archive. New line before it wakes: "It runs hot.
  The crew kept it in hand with the sluices. Pull a chain when it glows white, not before." The Keeper wakes
  **seated at its casting bench** (north wall, z = -12) and stays dormant until a player steps onto the hall floor.
  Then it plays a 60-tick wake (event 70) and the boss bar appears. Nobody is fought from 28 blocks up the stair.
- **Arena.** The Keeper's Hall as `FoundryBuilder.hall(keeperFloor, 13, 12, forge)` builds it: 27 x 27 blocks inside,
  12 high, Foundry stone walls, the stair shaft free-standing in the middle (5 x 5 stair ring and a railing at
  radius 3), a lava channel under copper grates in a square ring at |x| or |z| = 11, quench basins at z = -9 and
  casting basins at z = 9.
- **New dressing: four quench sluices.** A 3 x 3 sluice plate of copper grate is set into the floor at (±6, ±6), and
  a copper tank sits on the ceiling above each plate. Each plate has a pull chain at its outer corner
  (±8, ±8), 3 blocks up, out of the Keeper's path. Pulling it **primes** the sluice for 200 ticks: the tank creaks and
  water drips onto the plate. A primed sluice dumps 10 ticks after the Keeper's hitbox centre enters its plate, as a
  30-tick curtain of water over the 3 x 3. Then it refills for 400 ticks: the tank's blockstate goes empty, filling,
  full. Players under a curtain are put out and take no harm. Lanterns over the plates are skipped.
- **Arena rule (replaces the 30-block leash).** The arena is the hall's interior box. A player above the ceiling,
  up the stair, is out of the fight. With no player in the box for 200 ticks, the Keeper walks back to its bench and
  banks its fire: it heals 1% a second, **only up to the top of its current phase**, so a phase once taken stays
  taken. With nobody back for 1200 ticks it sits down dormant again, and the next visit re-wakes it.
- **Anti-cheese.**
  - Pillars and perches: anyone 3 or more blocks above the hall floor for 60 ticks becomes the target of its next
    aimed throw. In P1 that is a hot ingot, with the same tell as a cast copy. No perch in the hall is safe.
  - Blocks placed mid-fight glow, then melt to air after 100 ticks. The first time this happens, the group is told
    "Nothing but Foundry stone holds in this heat."
  - Water and cold are the lever, not cheese (#1130): any cold that reaches the Keeper counts, and it boils off
    whatever touched it, so each douse costs the group a bucket, a spell or a block of ice. A pipe left running steams
    it every second and keeps it from ever glowing white, which also denies the group the brittle window: a trade,
    not a skip. Cheese is leaving the fight (perching out of reach, digging out), and the rules above answer that.
  - Digging: the walls and floor are Foundry stone (about an hour a block before cobalt), so nothing changes there.
- **Hollow** seals the stair at the ceiling and floor with Keeper's Seal blocks until the fight ends (#183).
- **Fight end.** On death or reset, every temporary block (molten tiles, cast ridges, the melted channel) is put
  back, and the grates return.

## Model

**As built (#1967, 2026-12-03).** A GeckoLib model from `tools/textures/boss_drafts/foundry_keeper_rig.py`, painted
and written by `bosses.py --only foundry_keeper` (docs/bosses/README.md § Building a boss's look), drawn by
`BossGeoRenderer` with `FoundryKeeperGeoModel`. It is 62 px (3.9 blocks) to the chimney top and 43 px across the
pauldrons, at scale 1.0; the hitbox is 2.4 x 3.6. The bones follow the part tree below, in model space with y up:
`body` carries the five belt lamps `heat_1..5`, `torso` (hunched 10°) carries `crucible` (with `crucible_molten`,
`spout_glow`, `door_glow`, `crucible_seam` and the hinged `door_grate`), `head` (`face_grate`, `eyes`, `chimney`)
and both arms down to `*_tongs` and their jaws. The lamps light one per 20 heat; the crucible and face glow from 45%
when cold to full at white heat, and everything cools out over the 2 s death clip.
- **Clips and cues** (`FoundryKeeperEntity.CLIPS`, entity events 70-76): `tong_slam` (the melee swing starts it;
  it lands at 0.8 s on a ring 2.5 ahead, radius 1.6, marked on the floor through `FrontierBoss.windup`), `pour`
  (tips at the telegraph, lands at 1.2 s = `POUR_TELEGRAPH` 24), `cast_throw` (phase 2, every 60 ticks: the left
  tongs dip and the copy leaves them at 1.0 s, from where the clip draws them, with no spread), `quenched` (the
  30-tick stagger), `blowout` (cued at the tell, bursting at 2.0 s = `BLOWOUT_TELL` 40), `stamp` (each phase change,
  and a short reveal), `summon` (16 beats of B06 at 140 bpm with the reveal scene), `death` (held 2 s), and the
  `idle` and `walk` loops on the world clock. Effects: `boss_drafts/foundry_keeper.effects.json`.
- **Parts** (`boss/parts`, #890): the grate face is a weak spot (1.25, destroyed after 20% of its health lands
  there); the crucible's hitbox takes 0.7 of a blow behind its barred door until the door breaks (6%), then 1.5 into
  the open bowl; the left tongs break away at 5% and end the cast throws. Cracks: `foundry_keeper_cracks.png`.
- Not yet built from the plan below: the grab, the Great Casting and its cast parts, the crucible-crack scene and
  the heat tint's colours (the glow brightens with heat but does not change hue).

**Silhouette:** a hunched cast-iron furnace on two stubby legs, its crucible chest glowing through a barred door, a
chimney-topped grate face, and long tong arms that hang to the floor. **Size:** 3.6 blocks tall to the chimney
(56 px body, 4 px chimney), 2.4 blocks wide at the shoulders, 1.0 block deep. Authored at **scale 1.0**, so the
renderer's `SCALE = 1.25` goes. **Hitbox** 2.4 x 3.6, up from 1.4 x 3.2, which was narrower than the arms drawn.

Part tree. Model pixels, y down, ground at y = 24. "Box" = size w x h x d at its offset from the pivot.

| Part | Parent | Pivot | Boxes |
| --- | --- | --- | --- |
| right_leg / left_leg | root | (∓6, 2, 0) | thigh 10x12x10 at (-5,0,-5); boot 12x10x14 at (-6,12,-8) |
| torso (hip) | root | (0, 2, 0) | belt 20x4x14 at (-10,-4,-7); back plate 20x22x4 at (-10,-26,4); side plates 4x22x10 at (-10,-26,-6) and (6,-26,-6); front apron 12x10x3 at (-6,-14,-7) |
| heat_1..heat_5 | torso | (0,0,0) | 2x2x1 rivet lamps along the belt front at x = -8,-4,0,4,8 (glow; one lights per 20 heat) |
| crucible | torso | (0, -14, 0) | bowl 12x12x10 at (-6,-12,-5); rim 14x2x12 at (-7,-14,-6); spout 4x3x5 at (-2,-14,-11); molten surface 10x1x8 at (-5,-13,-4) (glow); crack seam 2x10x1 at (-1,-11,-6) (glow, Dissonant only) |
| door_grate | crucible | (-4, -3, -6) | barred door 8x6x1 at (0,-6,0) (glow behind bars); swings open in a blowout |
| head | torso | (0, -24, 2) | grate face 12x9x10 at (-6,-9,-5); visor 10x4x1 at (-5,-7,-6) with two 2x1 eye slits (glow); chimney 4x4x4 at (-2,-13,-2) |
| right_arm / left_arm | torso | (∓10, -22, 0) | pauldron 9x8x12 at (-9 or 0,-2,-6); upper arm 6x12x6 at (∓7 centred,6,-3). The pauldrons carry a cobalt-blue enamel maker's band |
| *_forearm | *_arm | (∓4, 18, 0) | forearm 6x12x6 at (-3,0,-3); cuff 8x4x8 at (-4,8,-4) |
| *_tongs | *_forearm | (0, 12, 0) | palm 8x3x8 at (-4,0,-4) |
| *_jaw_in / *_jaw_out | *_tongs | (∓2.5, 3, 0) | jaw 3x10x3 each; zRot ±25° opens them |
| great_cast_blade | right_tongs | (0, 10, 0) | sprue grip 2x6x2; guard 10x2x4; blade 4x34x2 (hidden unless CAST_KIND = blade) |
| great_cast_head | right_tongs | (0, 10, 0) | haft 3x26x3; head 14x8x8 (hidden unless CAST_KIND = head) |

The arms hang 38 px from the shoulder (model y -20) to the jaw tips (y 23), so the tongs graze the floor. That reach
sets the attack zones below. The small cast copy in the **left** tongs is the real item, drawn at vanilla item scale
by an item-in-hand layer, so no part is drawn at a second texel density. The great cast is drawn in boxes so it
keeps 1/16 texels.

- **Texture:** 128 x 128 main, a 128 x 128 glow sheet, and a 128 x 128 crack overlay drawn while brittle.
- **Palette (Acts 4-5):** blackened iron #2B2A2E, #3D3B40, #57545A; soot #1C1A1C; rust streaks #7A3420, #9C4A2A;
  cobalt enamel #2F4F9E; molten #FF8A1F, #FFC24A, white heat #FFF2D0.
- **Glow parts:** molten surface, door grate, spout, eye slits, heat rivets, crack seam, and the great cast while it
  is hot. The renderer tints the glow by HEAT: dull red below 40, orange 40-79, white at 80 and over. It also fades
  the glow out as the Keeper dies, as `heat()` already does.
- **Multipart:** one hierarchy, plus one `PartEntity`, the left tongs, which exists only during a Tong Grab. Allies
  have to hit the arm that holds their friend, and the main hitbox can't stand in for it.

```
        [ch]
      [ grate ]        side view, facing left
  ___[==crucible==]_
 |pd|  door ##  |back|
 |  |  rivets°°°|    |
 |  |___________|____|
 ||        [thigh]
 ||        [ boot  ]
 ][  <- tongs at the floor
```

## Animations

Server-driven entity events, or synced data: `PHASE` (int), `HEAT` (0-100), `STATE` (dormant, active, casting,
white_hot, brittle, banked), `CAST_KIND` (none, blade, head), `CAST_ITEM` (ItemStack), `GRABBED` (entity id).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | client, always | 40 loop | crucible swells 2.5%, torso sways ±1°, chimney smoke |
| walk | limb swing | 20 loop | legs ±25°, arms ±18°, torso bob 0.5 px |
| wake | event 70 | 60 | rises from its seated slump, eyes light, chimney puffs |
| tong_slam | event 4 | 30 | both arms rise overhead (0-16), crash down (16-19), hold (19-30) |
| pour | event 71 | 40 | torso leans 15°, crucible tips 40° so the spout points down the line (0-28), holds and rights (28-40) |
| cast_throw | event 72 | 28 | left tongs dip into the crucible and lift the glowing copy (0-12), wind back (12-20), throw (20-24) |
| grab_reach | event 73 | 20 | left arm reaches level, jaws open 30° (0-20), snap shut at 20 |
| grab_hold | GRABBED set | ≤60 | arm lifts to shoulder height, shakes every 20 ticks |
| grab_slam | event 74 | 16 | arm drives down to the floor |
| great_casting | event 75 | 160 | stamps (0-20), crucible boils over (20-40), right tongs plunge in (40-80), cast drawn up glowing (80-120), held aloft (120-160) |
| cast_sweep | event 76 | 34 | cast wound back across the body (0-20), sweeps 180° (20-26), follows through |
| cast_pound | event 77 | 36 | cast raised overhead (0-22), driven down (22-25) |
| quenched | event 78 | 30 | recoils, arms flung wide, head back, shudders; crack overlay on |
| blowout | event 79 | 60 | plants wide (0-10), door grate swings open 100° (10-40), burst at 40 |
| crucible_crack | event 80 | 60 | left tongs clamp the rim, the seam opens (Dissonant) |
| recast | event 81 | 60 | right tongs back into the crucible, a new cast drawn |
| death | vanilla death, 40 ticks | 40 | slumps at the hip as built; if killed while brittle, the plates part 4 px and the arms drop |

## Attacks

Damage is a share of an on-band player's effective health (level 34, on-band armour). Every attack deals mob-attack
damage, not fire damage, so Fire Resistance stops only the burn. **Pacing rule:** at most one floor tell (pour,
blowout, remelt) and one body tell (slam, strike, throw, grab) run at once. A blowout or remelt waits for a pour to
land. If it is quenched mid-tell, the tell fizzles out visibly and hits nobody.

**Heat (every phase).** Each pour adds 25 heat (a double pour 30), and it gains 1 heat a second (2 in P2). At 100 it
is **white-hot** for up to 300 ticks: the glow goes white, sparks fall, a kettle whistle loops, it takes ×0.5
damage, and it pours every 70 ticks instead of 110.
- **Quenched** (cold reaches it while heat ≥ 80: a sluice dumps, or any other road): a 30-tick stagger, then
  **brittle** for 200 ticks. Brittle means ×1.6 damage taken, no pours and no heat gain. Heat resets to 0.
- Cold below 80 heat only steams: heat -20, no brittle. Cold counts once a second at most.
- The glow is the tell: flames off its shoulders from 80 heat (quench now), white sparks and a kettle whistle at
  white heat, a spark ring at 6 blocks while it plants for a blowout.
- Not quenched in 300 ticks: **Blowout**, and heat resets to 40.

### Phase 1: working heat (100% to 50%)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Tong Slam | both arms rise overhead, jaws grind open, rising iron creak; 16 ticks; facing locks at tick 0 | 3 wide x 2 deep patch, 1.5-3.5 blocks ahead, where the jaws land; 1.5-block knockback | step sideways or back 2 blocks | 28% |
| Pour Line | crucible tips, glug and hiss; a dense line of sparks every 2 ticks; 28 ticks | 14-block line from its feet toward the target, 1.8 wide. The line stays **molten** for 100 ticks (6% a second inside), then cools into a **cast ridge** (half-block, 600 ticks, at most 6; the oldest crumbles first) | one step sideways off the line. Later pours stop at the first ridge they meet, and cast copies shatter on ridges, so a ridge between you and it is cover | 22% + 3 s burn |
| Tong Grab | left arm reaches level, jaws open with a clack-clack ratchet; 20 ticks; once per 300 ticks, never on someone grabbed in the last 600 | catches whoever is in the 1.5 x 2 x 1.5 box at the jaws (2.2 blocks ahead), lifts them, crushes for up to 60 ticks, then slams them down | step out of its front at mid range. Allies free you by hitting the left tongs for 3% of its health (about two on-band hits each from two players); the held player's own hits count double, so a solo player gets out alone. After release or the slam: 60 ticks untargeted, and 20 ticks immune to its damage | 8% catch, 8%/s held, 16% slam (40% if nobody helps) |
| Blowout | only after 300 white-hot ticks: plants, the door grate blows open, a whistle rises; a spark ring marks 6 blocks out; 40 ticks | burst inside 6 blocks | get past the spark ring; or quench it first, which cancels the blowout | 40% + 3 s burn |

### Transition: the Great Casting (50%)

It stops where it stands and takes no damage for 160 ticks. It stamps. Down the whole ring the channel grates glow
for 40 ticks, then sag into an open **molten channel** one block wide and one block down (10% a second, step or jump
out). The fight floor is now the 21 x 21 inside the channel, with the outer strip a jump away. The right tongs
plunge into the crucible and draw out a glowing cast-iron copy of the **tool held by the player who has dealt the
most damage**. The copy is a blade if that tool is in `#minecraft:swords` or `#minecraft:axes`, and a head
otherwise. Chat: "The Keeper casts Ana's Scorchsteel Cleaver." Heat is set to 60, and the group can prime sluices
during the scene.

### Phase 2: the great cast (50% to 0%, or to 25% in Dissonant)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Great Cast: sweep (blade) | cast wound back across its body, scraping screech, blade glows brighter; 20 ticks | 180° front arc, 4.5 blocks (arm plus blade), ground to 2 blocks up | back out past 4.5 blocks, or get behind it | 30% |
| Great Cast: pound (head) | cast raised overhead; 22 ticks | 3 x 3 centred 4 blocks ahead, where the head lands | sidestep 2 blocks | 30% |
| Double Pour | as Pour Line, both lines at once; 28 ticks | one line at the target and one at the farthest other player. Solo: a V 30° either side of the target | step off your line. Ridges still stop both | 22% each |
| Cast Copy | left tongs lift a glowing copy of the target's held item, hiss, wind back; 20 ticks | thrown at where the target stood at release, 1.3 blocks a tick, **no spread**; replaces the built 45-tick throw at 4.0 inaccuracy | strafe after it throws, or put a ridge in the way | 14% + 3 s burn |
| Tong Grab | as in P1, left hand only | as in P1 | as in P1 | as in P1 |
| Blowout | as in P1 | as in P1 | as in P1 | 40% |

**Quenching the great cast:** a quench in P2 also **shatters the cast** (crack, shards). It fights with bare tongs
(Tong Slam) for 300 ticks, then recasts over 60 ticks. It takes damage during the recast, so that is a free window.

## The memorable moment

**It casts your weapon.** At half health the hall's floor melts into a moat. The Keeper stands still in the middle,
plunges its tongs into its own chest and draws out a three-block cast-iron copy of the tool the best player in the
group is holding. Chat names it, and the Keeper fights the rest of the phase with it. The shot that completes it:
the group lures the white-hot Keeper under a sluice, the curtain drops, and the hall fills with steam. A crack like
a rifle shot follows, and the great cast breaks apart in its hand.
**Build:** event 75 plus the `CAST_KIND` and `CAST_ITEM` synced data. The cast is drawn by model parts. The channel
is melted by the temporary-block primitive below and put back at fight end. A 0.5 s camera shake runs on the quench
crack.

## Difficulty and fairness

- **First attempt.** The group fights it like a big golem. The first white-hot catches them: hits glance off
  (×0.5), pours speed up, and about 40 s in a Blowout hits whoever is in melee, on top of a slam. A group that hasn't
  read the Archivist's line or the dripping tanks takes a blowout every 28 s. Its kill time drifts past 4 minutes,
  and P2's double pours and great-cast sweeps catch the tired. Usually a wipe.
- **Mastery.** One player watches the five heat rivets and primes the sluice nearest the Keeper's path at four
  rivets. Another player kites it across the plate. That gives a quench every ~35 s, each with 10 s at ×1.6 damage,
  and no blowouts at all. They fight beside ridges and shatter the great cast early. Kill in ~150 s, against ~240 s
  for a group that never quenches.
- **Why each death is yours.** Every tell is 16 ticks or more, with its own sound. Slam and sweep facing locks at
  the start of the tell. The floor shows each pour before it lands. Cast copies fly without spread. Heat is on the
  Keeper's belt for everyone to read. A blowout comes only after 15 s of white heat you could have ended. The
  largest single hit is 40%, so nothing one-shots from full. The boss never breaks one of Exile Core's limbs (its
  hits floor each limb at 1). Pours land on the legs, slams on the head and torso, grabs on the torso.
- **The hardest combination** is in P2: white-hot near blowout, a double pour telegraphed, a cast copy wound up and a
  sweep coming. **The way out:**
  - The pacing rule holds the blowout until the pours land.
  - Pour lines run outward from its feet, so the gaps between them run outward too. Back out diagonally between the
    lines, past the 4.5-block sweep. That also clears the 6-block spark ring.
  - Then strafe the throw.
  - In Dissonant, Adrenaline's dodge goes through any one of them.
- **Group size.** Health scales ×(1 + 0.75 × (players - 1)). For one player: the V pour, double-weight self-release,
  and the 200-tick prime window let a soloist prime a plate, then stand on it and step off as the Keeper arrives. For
  eight: heat gains +10% per player over four, so quenches stay on rhythm, and cast copies go to two targets at once.
  There are still four sluices.

## Adds

None. The pressure is the floor (molten lines, ridges, the moat) and its own cast copies. The Foundry's guardians
(#56) stay in the labyrinth.

## Resonance modes

- **Dissonant: the cracked crucible (25% to 0%).** A 60-tick scene (event 80): its left tongs clamp the crucible,
  and a white seam opens down the front. The grab is gone, because that hand holds the crucible together.
  - **Crossed Pour (built):** the line toward you, plus a second line across it through where you stand; 28 ticks;
    22% each.
  - **Leaking Trail:** every block it leaves gets a molten tile for 60 ticks, 6% a second; don't follow in its wake.
  - **Remelt:** every ridge glows for 30 ticks, then floods one block either side for 60 ticks; 22%. Leave your
    cover when it glows.
  - **Paired Casts:** two copies, at the target and the nearest other player; 20 ticks.
  - **Great Cast strikes**, as in P2.
  - Heat climbs twice as fast and brittle lasts 140 ticks.
  - **Dissonant-only modifier:** *Brittle Cast* (Exile Tinkers). Your hit on a wet enemy (in water or rain, or doused
    in the last 3 seconds) leaves it brittle for 60 ticks; your next hit on it deals +4 and ends the mark. It is the
    quench in your hand. (It was Thermal Shock, the Regent's Smother verb: DESIGN-CALLS bosses 11.)
- **Hollow: it learns where the water falls.** After its first quench it walks around any primed plate. The group
  now has to pull the chain while it is already standing on the plate: the 10-tick drop is shorter than the ~20
  ticks it takes to cross 3 blocks. The arena seals (#183). The built Hollow behaviours (the stillness pool and the
  leap with no tell) go; see Open questions.

## Drops

The Archivist is freed on the first kill, so in-world refights wait on #114. The Recurrence runs it again.
- **Core:** Keeper's Crucible, **one per participant** (each player in the hall at death). It crafts the fourth
  harness slot, which is per player, and opens Tinkers alloying and the Descent.
- **Material:** Scorchsteel, 8-14 ingots per participant. A Tinkers head material whose role is fire-touched heads
  (`tconstruct:scorching`, as shipped).
- **Trophy part:** *Keeper's tong jaws*, a Scorchsteel pickaxe or hammer head with the Keeper's look. One per world,
  to the top-damage player.
- **Gems:** one rare Apotheosis gem per participant. Rare starts at level 20 and the band is 28-36.
- **Coins:** 40-60 silver per participant. This replaces the loot table's 3-6 gold ingots. Paid by worth (4,000-6,000 copper), so the coins follow the amount.
- **Repeat** (Recurrence or a #114 refight): Scorchsteel and coins only, with the Crucible once per player who lacks
  one.

## Sound

Under `exile_frontier:entity.foundry_keeper.*`:

| Event | What it sounds like |
| --- | --- |
| `wake` | bellows drawing in, iron grinding as it stands |
| `step` | cast iron on stone, with a slosh of metal inside |
| `slam_windup`, `slam_impact` | jaws grinding open and a rising creak; then an anvil strike with a floor thud |
| `pour_tip`, `pour_land` | a heavy glug and rising hiss; then a splash and sizzle |
| `metal_cool` | the tick-tick of iron setting as a ridge forms |
| `tongs_open`, `grab`, `grab_slam` | a ratchet clack-clack; the jaws shutting; a body thrown down |
| `cast_draw`, `cast_throw` | a wet hiss from the crucible; a heavy whoosh |
| `heat_hum` (loop) | a low furnace roar, pitched up with heat |
| `white_hot` (loop) | a high kettle whistle |
| `sluice_prime`, `sluice_dump` | a tank creak and dripping; a rush of water |
| `quench` | a huge hiss, then the sharp ping of cast iron cracking |
| `blowout_whistle`, `blowout` | a 40-tick rising whistle; a burst of sparks and slag |
| `great_cast` | a deep bell note of a mold struck, under a floor rumble |
| `channel_melt`, `cast_shatter` | grates sagging into lava; a cast breaking into shards |
| `crucible_crack` (Dissonant) | a long splitting groan |
| `death` | a settling creak as it cools, and one last ping |

## Build plan

**Changes to the code as it is.**
1. **Melee.** Drop `MeleeAttackGoal`. The built melee hits on contact and plays SLAM as it hits, so there is no
   tell. Tong Slam becomes a telegraphed attack that locks facing.
2. **Pours.** `POUR_TELEGRAPH` goes from 24 to 28 ticks, with denser spark marks. Lines stop at ridges. Molten tiles
   and cast ridges are temporary blocks. Add the P2 double pour and V pour. Keep the Dissonant cross.
3. **Cast throw.** Inaccuracy 4.0 becomes 0. Period 45 becomes 60, with a 20-tick tell. `CAST_ITEM` syncs the copy
   shown in the left tongs. P1's perch answer reuses it with an ingot.
4. **State machine.** Add `HEAT`, `STATE` and `CAST_KIND` beside `PHASE`, plus the Great Casting scene (invulnerable,
   160 ticks), white-hot, quenched, brittle and blowout. P2 starts at 50% only through the scene.
5. **Arena.** The 30-block leash becomes the hall box. Banking heals only to the phase top. The Keeper spawns
   dormant at the bench (`Layout.keeper` moves to (0, f+1, -11)) and wakes on entry. Recurrence passes its own box.
6. **Hollow.** Remove `learn()`: the leap has no tell, and two counters break the one-counter rule. Add the
   sluice-avoid counter.
7. **Size.** Hitbox goes from 1.4 x 3.2 to 2.4 x 3.6. The renderer's `SCALE` goes from 1.25 to 1.0, and the model
   is re-authored at full size as above. It reuses the art branch's renderer, `GlowLayer` and `Keys`, with the glow
   tinted by `HEAT`.
8. **Numbers.** Damage moves from fixed numbers (12, 9/12, 7) to shares through a boss damage helper. Health stays
   900 base until Core's level scaling lands, then is tuned to the 150 s target.
9. **Bestiary.** Level 40 becomes 34, in band. The behaviour text gains heat and quench.
10. **Loot.** Gold ingots become silver coins. The Crucible goes to every participant. Add the gem and the trophy
    part.
11. **Death.** Also put temporary blocks back and reset the sluices.

**New classes.** Java has no 600-line limit, but the 320-line entity would grow past 800, so split it:
- `boss/keeper/` holds `FoundryKeeperEntity` (sync, lifecycle, phases), `KeeperAttacks` (slam, strike, grab, throw),
  `KeeperHeat` (meter, quench, blowout) and `KeeperArenaFeatures` (sluices, channel).
- `foundry/QuenchSluiceBlock` plus its block entity (tank: primed, empty, filling, full), with the pull chain as its
  child block.
- `KeeperTongsPart` (`PartEntity`).
- `FoundryBuilder.dressForge` adds the four sluices.

**Shared boss primitives** (a `boss/core/` package, so the Slag Regent, Gale Orrery and Tolling Ring can move onto
it):
- **Telegraph:** a tell length, an event id, a sound, then the strike, with a tell-length floor of 16 ticks checked
  by test.
- **Phase machine:** synced phase, scripted transitions with an invulnerable window.
- **Arena bounds:** a box leash, banking to the phase top, the in-arena player list, the Hollow seal hook.
- **Ground line shapes:** line, cross and V, with obstruction stop; #56's Cinder Acolyte reuses it.
- **Temporary blocks:** timed hazard tiles and terrain that revert and clean up on fight end and on chunk unload.
  The Slag Regent's glob fire can move onto it.
- **Arena build rule:** melt, forbid or allow placed blocks, and forbid water.
- **Pacing:** one floor tell and one body tell at a time.
- **Grace window** after any hold or knockdown.
- **Boss damage as shares.**
- **Synced boss meter** for client tints.
- **Per-participant loot.**
- **Arena kit:** stamps temporary sluices as a free-standing copper gantry in the Recurrence's Wake Hall arena.

**GameTests.**
- `keeper_tells_meet_floor` (every attack ≥ 16 ticks from event to damage).
- `keeper_pour_stops_at_ridge`.
- `keeper_quench_needs_white_heat` (80 gives brittle, 50 only steams). Written for #1130 (not yet run):
  `BossLeverGameTest.keeperQuenchedByPouredWater` (a bucket's water, no sluice) and
  `keeperSteamedByIceBelowTheGlow` (ice under it at 50 heat).
- `keeper_blowout_after_300`.
- `keeper_grab_released_by_arm_hits` (and the grace).
- `keeper_casting_invulnerable_and_channel_restored`.
- `keeper_banks_only_to_phase_top`.
- `hall_placed_blocks_melt`.
- `cast_copy_has_no_spread`.
- `keeper_dissonant_third_phase_at_quarter`.
- `keeper_hollow_avoids_primed_plate`.
- Mind the persisted GameTest world gotcha in HANDOFF.

**Bestiary page:** existing `foundry_keeper.json`. Stage 5 reveals "cold" (already listed) and the behaviour line
"Douse it at white heat and it cracks."

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Hollow: it learns the sluices.
- Keeper's Crucible: one per participant (ladder-wide rule).
- The Great Casting copies the current target's tool: the player it is fighting sees it coming.

The questions as the planning pass left them:

1. **Hollow's counter.** (a) It learns the sluices, as above: it counters the mastery plan. (b) Keep the built and
   design-doc "stand still and it pours where you stand", and drop only the untelegraphed leap. (c) Both, which
   breaks rule 6's one counter.
2. **Keeper's Crucible per participant or one per kill.** The fourth slot is per player, so one per kill leaves the
   others needing a #114 refight. (a) One per participant. (b) One per kill, with a Crucible recipe from Scorchsteel
   for the rest.
3. **Whose tool the great cast copies.** (a) The top-damage player's (a reward and a spotlight). (b) The summoner's,
   the player who talked to the Archivist. (c) The current target's, recast at each recast, which is livelier but
   changes shape mid-phase.
