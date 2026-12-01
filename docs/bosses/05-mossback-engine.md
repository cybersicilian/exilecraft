# The Mossback Engine

**Rung / act / level band:** rung 3, Act 3, levels 20-28 (silver coin). **Fight:** 2.5 to 3 minutes, 2 phases
(a third in Dissonant). **Status:** drafted (First wave, #13; no code yet).
**Signature verb:** lead its roll: aim the Engine's rolling charge so it mows the cogvines flat and breaks itself on the
shrine's piers.

## Who it is

We built the Mossback to keep the copper terraces clear. It rolled the cogvines flat every morning so the steam lines
stayed open, and it did the job for ninety years without a complaint. When the order left, nobody shut it down; it
curled up on its last instruction and the moss took it. Mend its heart and it remembers that one order: keep the floor
clear. You are standing on the floor.

The Engine is a machine built on the plan of a pill bug: seven riveted shell plates over a brass keel, three pairs of
piston legs, and a heart of Resonance-driven gears in its belly. It curls into a wheel to roll. Its grudge is not
with you; you are one more thing growing where it was told nothing should.

## Summon and arena

**Where.** One Mossback shrine per Verdigris Wilds region (structure `exile_frontier:mossback_shrine`, placed by the
worldgen thread like the biome's `verdigris_boulder`). From outside it is a sunken round courtyard with a moss-covered
mound in its north quarter. The mound is the sleeping Engine, curled up, and it looks like one of the biome's verdigris
boulders. It foreshadows the fight before anyone knows what it is.

**How it is called.** The heart plinth at the centre holds an open gear frame with three sockets. Fit two Create
cogwheels, one Create shaft and one bronze ingot (`#c:ingots/bronze`, Act 3's alloy, so the fight ends Act 3 rather
than opening it, #1326; it was a brass hand, an Act 1 part) (use each on the plinth; a missing part shows through Exile Core's
`Cue.want` ghost). Then turn the frame with a Create hand crank for 3 seconds. The shaft spins, a line of gears in the
floor lights up from the plinth to the mound, and the mound uncurls over 100 ticks (the wake, with no attacks).
Everyone within 30 blocks of the plinth when the wake ends sets the group size the boss health scales to.

**Shape (all in blocks, the plinth is 0,0).**

| Feature | Size and place | Role |
| --- | --- | --- |
| Floor | Disc of radius 20, verdigris tile, sunk 3 below the land | Where cogvines grow |
| Wall | Radius 20 to 21, 4 high, 4 open arches (3 wide, 4 high) at N, E, S, W | A roll that meets it bounces |
| Heart plinth | 3×3, 1 high, at the centre; the floor within radius 3 never grows vines | Summon, phase-change dock, always-safe ground |
| Piers | Four, 3×3, 5 high, at (±8, ±8), about 11 out on the diagonals | A roll that meets one flips the Engine; two crashes break a pier |
| Steam vents | Eight 2×2 grates at radius 16, at 22.5° plus every 45° (never lined up with a pier) | Phase 2 eruptions |

**Arena rule.** The Engine never goes more than 19 from the plinth; the wall keeps it in. Its leash is 28 from the
plinth, as with the built bosses (Keeper 30, Regent 32). If no player has been within 30 blocks for 200 ticks it
resets: it rolls back to its sleeping place and curls up, and its health refills. Vines wither, and broken piers set
back up over 200 ticks (the shrine stone is artificer work and holds its shape). A retry finds the same arena.

**Anti-cheese.**
- *Digging in.* Shrine tile, pier and wall blocks cannot be broken while the Engine is awake (the Foundry stone rule,
  scoped to the arena). A player who stands 2 or more blocks below floor level for 60 ticks has vines sprout over
  them, with the normal 30-tick sprout tell, and then the normal root rule applies.
- *Pillaring.* Standing on a pier top works for a while, since the Engine can't reach it. Vines grow where you linger,
  though: 100 ticks on a pier top sprouts vines there (30-tick tell). A roll that crashes into a pier throws whoever
  is on top 2 blocks outward, for no damage, with 20 ticks of grace.
- *Blocks placed mid-fight.* They never stop a roll; the roll crushes any player-placed block in its lane (removed,
  no drop). Only piers, the wall and Dissonant's toppled plates stop it.
- *Ranged from the arches.* The arches count as inside. Past the wall you are outside the boss bar's 30-block count,
  and cog tosses still reach you (see Attacks).

**Hollow** seals the four arches with grown cogvine walls for the whole fight.

## Model

**Silhouette:** a low, wide, segmented brass pill bug with a moss-grown back, two long copper antennae and twin
exhaust stacks on its tail. Standing it is 5.25 blocks long (6.5 counting the antennae), 3.5 wide and 2.25 tall at
the back (3 to the stack tops). Curled, it is a 4.0-block wheel in phase 1 and 3.7 in phase 2, once the moss is gone.
All parts are at scale 1, 1/16 texel, Box UV, on a **256×128** sheet.

Model space: y 24 is the ground and the head faces −z. The spine runs from the middle plate out both ways, so the
curl closes evenly: each of the six joints turns 51.4° about x, and the seventh gap closes the wheel.

```
root
└ body              pivot (0, 12, 0)   anchor at plate 3 (the middle)
  ├ plate3          plate 56×10×12, skirts 2×6×12 ×2, keel 40×6×12, moss3 (below)
  │ ├ heart         gear 20×2×20 + hub 8×4×8 + teeth 4×2×4 ×4, underside of keel   [glow: Resonance blue-white]
  │ ├ leg_l3/r3     hip 8×6×8, upper 6×14×6 (40° out), lower 4×14×4, rod 2×6×2, foot 8×2×10   pivot at hip
  │ ├ plate2 ─ plate1 ─ head        each joined at its keel's front edge (pivot y 12, z −6)
  │ │   plate2: same boxes as plate3, with leg_l2/r2;  plate1: plate, skirts, keel, moss1
  │ │   head: shell 48×12×10, visor 32×8×2, lamps 6×4×1 ×2 [glow: amber], scoop 36×3×6,
  │ │         antenna 2×2×20 ×2 (30° fore and out), bead 4×4×4 ×2
  │ └ plate4 ─ plate5 ─ tail        each joined at its keel's back edge (pivot y 12, z +6)
  │     plate4: with leg_l4/r4;  tail: shell 48×12×10, uropods 6×4×10 ×2,
  │     stacks (pivot at the tail's top centre): stack 6×16×6 ×2, cap 8×2×8 ×2   [glow: orange mouths in P2]
  └ (each plate N has a child mossN: mat 52×3×11, tufts 3×5×3 ×2 or 3; hidden from the phase change on)
```

- **Palette (Acts 1-3 look):** shell brass `#B5892E` streaked with verdigris `#4E9A7A`, riveted iron keel `#3A3530`,
  copper antennae and stacks `#B8673A`, moss mats in three greens `#3F6B2E` `#5C8A3A` `#7BA84A`, lamp amber
  `#F2C46B`. Shading follows vanilla, with no outlines.
- **Glow layer** (`mossback_engine_glow.png`): the heart (Resonance's soft blue-white, because the heart runs on
  Resonance), the two lamps, and in phase 2 the seams between plates and the stack mouths in heat orange. The phase 2
  seams are a second glow texture the renderer swaps in by phase.
- **Multipart, and why.** One square vanilla hitbox can't match a body twice as long as it is wide. Standing, the
  Engine uses two NeoForge `PartEntity` boxes, each 3.5 wide and 2.25 high, at ±1.3 blocks along its facing. Curled,
  it uses one 4.0 box (3.7 in phase 2). When it faces a diagonal the axis-aligned parts overhang by up to half a
  block. That error favours the players, who can hit it a little outside the model. Its attacks on players are tested
  against the drawn shape, as an oriented box or lane, never against the AABBs.

```
 side view, standing (1 char ≈ 4 px)          curled (phase 1, 4.0 blocks)
          ▄▄▄▄▄▄▄▄▄▄▄▄▄   ▌▌ stacks                 ▄▄▄▄▄
 ╲╲   ▄▄██▓▓▓▓▓▓▓▓▓▓▓██▄▄▌▌                       ▄██▓▓▓██▄
  ╲▄██▓ moss on plates ▓██▄                      ██▓     ▓██
  ███▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄▄███▀                      ██▓  ⊙  ▓██   ⊙ heart hidden inside
   ╱╲    ╱╲    ╱╲    (legs)                       ▀██▓▓▓██▀
```

## Animations

Long states are synced data (`STANCE` byte: DORMANT, WALK, CURLING, LOCKED, ROLLING, FLIPPED, DOCKING, GYRE; plus
`PHASE` int and `AIM_YAW` float for the lamp beam and lane), so a late joiner sees the right pose. One-shots are entity
events: vanilla 4 for melee, Frontier's own numbers from 70. Event ids are per entity class, so they can overlap with
the Ring's 70 or the Keeper's 71 and 72.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | STANCE WALK, no target | 40 loop | Antennae sway ±10°, plates rise 0.5 px in turn, lamps pulse |
| walk | limb swing | 20 loop | Legs step in a front-mid-back ripple, body bobs 1 px |
| wake | STANCE DORMANT → WALK | 100 | Plates unroll one by one, legs unfold, moss sheds a few particles |
| curl | STANCE CURLING | 20 | The six joints go 0 → 51.4°, legs fold flat, antennae tuck |
| lock | STANCE LOCKED | 20 | The wheel rocks back 10°, lamps go from amber to white |
| roll | STANCE ROLLING | loop | The root turns about x by distance rolled (renderer side) |
| crash and flip | event 71 | 12 | It uncurls in the air and lands on its back (root z 180°) |
| flipped | STANCE FLIPPED | 60 (P1) or 45 (P2) | Legs kick in pairs, heart exposed and bright |
| right itself | event 72 | 14 | It rolls onto its side, then onto its feet |
| wall bounce | event 73 | 20 | It uncurls and shakes its head, dazed |
| shell slam | event 4 | 26 + 4 + 10 | Front plates and head rear up 35° with the front legs high (the heart shows), then slam |
| double slam | event 74 | 26 + 4 + 16 + 4 + 10 | A slam, a 90° turn, a second slam |
| cogvine stamp | event 75 | 10 | All six feet lift 3 px and stamp at once |
| cog toss | event 76 | 15 + 5 | The head dips, a cog shows on the scoop, then it flicks |
| exhaust breath | event 77 | 25 + 20 | The stacks swivel up to 70° toward their target and the caps chatter, then they blow |
| dock and burn-off | STANCE DOCKING | 100 | It sits on the plinth, the floor gears spin, fire runs along the moss, the moss parts hide, legs push 2 px longer |
| gyre (Dissonant) | STANCE GYRE | 30 | Curled, spinning in place at the wall, sparks |
| shed plates (Dissonant) | event 78 | 20 | Plates 1 and 5 lift off and drop to the floor |
| death | vanilla death, held 40 | 40 | It uncurls on its back, legs fold, the heart's light runs down and goes out |

## Attacks

Shares are of an on-band player's total health. Exile Core's body places each hit by its cause: rolls on torso and
legs, slams on torso, vents and fire on legs. No attack lands on the head limb, so no hit is a head one-shot.
Minimum tell at this rung is 20 ticks. At most two tells run at once, and never two that land on the same player in
the same tick. After any hit from the Engine a player gets 20 ticks of grace from its damage.

**The root rule (both phases).** Cogvines grow on the floor in two visible stages. A *sprout* is a pale shoot on the
tile with a soft rustle, and lasts 30 ticks. A *grown vine* is a dark green tangle with small copper cogs in it. Stand
on grown vine for 10 ticks in a row and you are rooted: a snap, and vine loops round your legs. While rooted you can
turn, attack and use items, but not move. To get free, press jump 3 times (about 6 ticks), or an ally hits the vine at
your feet once. Roots let go on their own after 60 ticks. After any release you have 40 ticks of root grace, and the
tile you stood on withers. Sprinting across grown vine never roots you.

### Phase 1: Moss-backed (100% to 50%)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Lead roll** (every 200) | The lamp beam lands on one player and follows them while it curls (20, plate clatter, `curl`). Then it locks (20): the lamps go white with a click (`lock`) and crushed-moss dust marks a 3.5-wide lane to the first pier or wall, while a rumble rises | It rolls the lane at 0.9 blocks a tick, up to 30 blocks. It crushes all vines in the lane and any placed blocks. Into a pier: it **flips for 60 ticks**, its heart takes ×2 damage, and the pier cracks (the second crash breaks it into a 1-high rubble mound). Into the wall: it bounces 2 back and is dazed for 20 | The target picks the lane: stand so a pier is behind you, or with the vines between you, then step 2 blocks sideways after the click. Everyone else stays out of the dust lane | 40%, knocked 1.5 blocks sideways out of the lane |
| **Shell slam** (cooldown 60, only with a player within 4.5 blocks in front) | It rears (26): the head and front plates go up, the heart shows, and gears grind (`slam_rear`) | The front comes down over the drawn area: 3.5 wide, from its middle to 2 blocks past its head | Step to its side or behind it. The flanks are always safe | 35% |
| **Cogvine stamp** (every 240, 120 after each roll) | All six feet stamp (10, `stamp`), then sprouts appear (30, `vine_sprout`) | A ring of vine tiles from 4 to 9 blocks around it, about 40% of the tiles in that ring, grows in | Get off the sprouts before they grow, or plan a roll lane through them | None; it sets up roots |
| **Cog toss** (every 100, never during a lock) | The head dips toward a player more than 8 blocks off who is not the roll target. A cog shows on the scoop with a clank (`cog_toss`, 15), audible from anywhere in the arena | A 1-block cog bounces along the ground toward them, twice, and stops at the wall | Sidestep or jump it. Range is not safe, but it reads | 15% |

**At 75%: the Mow.** From here a stamp is followed 30 ticks later by a roll, and the roll goes for whoever is
nearest the new sprouts. Done right, the roll mows the sprouts it just sowed. Done wrong, the target is still
standing in them when the vines grow.

**Phase change at 50%: the Burn-off** (see The memorable moment). During it the Engine makes no other attacks.

### Phase 2: Burned clean (50% to 0; to 25% in Dissonant)

The moss is gone. The shell is hot brass with glowing seams, and the Engine is louder and quicker (walk speed 0.24 → 0.3).

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Hot roll, twice** (every 180) | First roll: the same curl (20) and lock (20). The second goes for a different player if there is one, with no curl, only a 25-tick lock: the lamps go white with a click and the dust lane appears | Same lane rules at 1.0 blocks a tick. Grown vines it crosses catch fire for 60 ticks, then are gone. Into a pier it **flips for 45 ticks** (×2 heart). If the first roll flips, the second is cancelled | As phase 1. Watch for the second click, and don't run into the burning lane the first roll left | 40% |
| **Double slam** (cooldown 80) | The same 26-tick rear, then after the first impact a 90° turn with a grind (16) | Two slams. The second lands on its new front, and its impact sows a stamp's ring of sprouts (30-tick tell) | Stay on a flank. After the turn, the flank you were on may be the new front, so move with it | 35% each |
| **Exhaust breath** (cooldown 100, a player within 8 blocks behind it for 20 ticks) | The stacks swivel toward that player and the caps chatter as a whistle rises (`exhaust_whistle`, 25) | A steam cone 8 long and 60° wide behind it, for 20 ticks | Get to its flanks. Front and back are now both dangerous; the flanks still aren't | 30% over the 20 ticks |
| **Vent cycle** (every 300) | Each grate rattles and gives off wisps 30 ticks before it bursts (`vent_rattle`). The bursts go clockwise, 10 ticks apart, starting at the vent nearest the Engine | Each bursts as a 2×2 column 6 high, and vines within 4 of a vent grow straight to grown, with no sprout stage (on that vent's 30-tick tell) | Inside radius 13 there are no vents. Follow the sequence round, or stand in the gap behind the burst | 25%, lifted 1 block (no fall damage) |
| **Cog toss, two cogs** (every 100) | The same tell, two cogs on the scoop | Two cogs, 20° apart | Step out between them or past them | 15% each |

### Phase 3, Dissonant only (25% to 0)

See Resonance modes.

## The memorable moment

**The Burn-off, at 50%.** The Engine stops whatever it is doing and rolls to the centre. The lane it takes is marked
like a roll's but does no damage. It docks on its own heart, the frame you fixed. The floor gears spin up with a rising
whine, and every vine in the arena starts to smoke and glow orange. For 100 ticks (5 seconds) it sits there and its moss
burns off its back, plate by plate. At tick 100 a wall of fire runs out from the plinth at 0.4 blocks a tick **along the
vines only**. Anyone on vine when it arrives takes 45% and burns for 4 seconds. Bare tile does not carry it, so the
lanes your rolls mowed are firebreaks. So are the plinth's 3-block clear ring, pier tops, rubble and the arches.

This is the payoff for phase 1's verb. A group that led the rolls well has a clear arena and watches the fire go round
them. A group that didn't is running for the middle through smoking vines, and that is a story too. When the fire is
out, the floor is scorched black (a `scorched_tile` blockstate on shrine tile). The vines are all gone, and the Engine
gets up taller and glowing and comes off the plinth. The second set piece is flipping it: a 4-block wheel crashing into
a pier, turning over and kicking its legs in the air with its blue heart shining. Everyone gets to that part.

Build: the docking is a `STANCE DOCKING` timer. The fire front is a Telegraph ring (see Build plan) that spreads by
flood fill over the cogvine blocks at 0.4 blocks a tick, so its edge is exactly the vine edge. The scorch is a
blockstate, so every client sees the same floor.

## Difficulty and fairness

**A first attempt.** A new group spreads out and hits it, and gets rooted in a stamp ring they didn't notice. The
first roll locks on someone in vines and they learn the jump-to-struggle. They waste rolls into the wall. They reach
50% with vines everywhere, and one or two die to the Burn-off because nobody mowed. In phase 2 the second hot roll's
click catches someone running from a vent. A typical first try ends around 30%, with three of the four dead.

**Mastery.** The roll target calls it ("rolling at me, NE pier"), stands with a pier at their back and steps clear
on the click. That gives about four flips in phase 1 and three in phase 2. With each flip worth 3 seconds of ×2
damage, a skilled group finishes in about 2 minutes 20, against 3 minutes 30 for a group that only chips at it. A
skilled group also spends its piers carefully. The piers are a finite resource (eight flips in all in Standard), and
the end of phase 2 is hardest because by then the piers are rubble.

**Why each death reads as yours.** Every damaging attack has a tell of 20 ticks or more, and the same tell always
means the same attack. The lamp beam on you means a roll; the click means the lane is fixed; rearing means a slam to
the front; chattering stacks mean steam to the back; a rattling grate means that vent. The root rule is the same
everywhere: a rustle and a pale shoot always come 30 ticks before a grown vine, and 10 more ticks before it can root
you. A rooted player at the moment a roll picks them has 40 ticks of tell against about 14 needed (6 to struggle free,
8 to step out). The biggest hit is the Burn-off at 45% plus fire, behind a 100-tick tell with nothing else happening.
No hit kills a healthy player. Hitboxes are the drawn shape: the lane is the wheel's width, the slam is the front
half that comes down, the cone comes from the stacks you can see.

**The hardest combination and its way out.** Late phase 2 (35-50%): a vent cycle running, a double hot roll, a
double slam's sprout ring, and vines grown fast near the vents. The way out is the inner ring. There are no vents
inside radius 13, vines never grow within 3 of the plinth, and the lanes and fire are drawn on the floor. Stand
between the plinth and a surviving pier, take the roll into the pier, and the vents never reach you. Exhaust plus slam
is the other squeeze: front and back are both closed, but the two flanks, about 90° each, are never covered by either.

## Adds

None in Standard. The fight is the Engine, the vines and the arena.

**Dissonant: rolling plates** (cap 2 alive). When it sheds plates 1 and 5, each becomes a 1.5-block wheel (model: the
plate's own boxes, 56×10×12 plus skirts, standing on edge; 32 health). A plate rolls a straight lane three times: a
10-tick wobble, then a 20-tick dust lane and a smaller click. It rolls at 0.7 blocks a tick for 15% a hit. Then it
topples flat as a 3.5×0.6×0.75 block slab, which stops the Engine's roll (one flip) and then cracks. Killing a plate
early also topples it where it stands.

## Resonance modes

**Dissonant: phase 3, "Thrown gear" (25% to 0).** The heart overspins and its blue-white light flickers. It keeps
every phase 2 attack (hot rolls every 140) and adds:
- **Gyre.** It curls against the wall and spins in place, throwing sparks (`gyre_spin`, 30). Then it rolls three laps
  of the arena at radius 15, along a ring of dust marked during the 30 ticks. Vines on its track burn for 100 ticks,
  so the arena's edge is on fire. Counterplay: be inside radius 12 or on a pier top. Damage 40%.
- **Shed plates.** Once, as the phase starts (20-tick lift with a shriek of metal), it sheds two rolling plates (see
  Adds). The toppled plates are the new stalls once the piers are gone.

**Dissonant-only modifier: Curl** (armor; a trait for one armor part). If you are sneaking when a hit for a quarter
of your health or more lands, you take half and roll 3 blocks back along the ground. 15-second cooldown. It is a
defensive verb; Adrenaline's burst dodge is a different one.

**Hollow counter: "Lead it into the same pier twice and it brakes short."** The Engine remembers each pier that has
flipped it. A roll whose lane ends at a remembered pier stops 3 blocks short, braking with a shower of sparks and a
squeal (`brake`). It uncurls facing the nearest player and goes straight into a Shell slam, with the normal 26-tick
rear. Each pier is good for one flip in Hollow, so the group has to spread its leads and use the toppled plates.
Hollow also seals the arches with vine walls.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| **Gearwork Heart** (core; heads Act 4's tab. Its old job, opening first electricity, is stale: electricity is Act 3's work before the fight, #1326) | One for each player present at the wake who is still in range | 1 in 3, one per kill |
| **Verdigris scrapings** (raw verdigris; mixed with copper in a Create mixer into Verdigris alloy, the Tinkers head, binding and armor material, "Grows back durability in sunlight", act 3; see Open questions) | 8-12 | 4-6 |
| **Mossback plating** (trophy part: Tinkers chestplate plating, moss-grown look, Verdigris alloy stats) | 1 | 1 in 10 |
| Apotheosis gems | 1 uncommon, 20% chance of a rare | 1 common, 10% chance of an uncommon |
| Exile Core coins | 15-20 silver | 6-10 silver |
| Dissonant only: **Curl** modifier | 1 | 1 in 4 |

No finished non-Tinkers gear. Death sets the flag `boss/mossback_engine` and calls `Resonance.bossFell`. The plinth's
gear frame keeps its parts, so a repeat summon only needs the crank.

## Sound

All `exile_frontier:boss.mossback.*`.

| Event | What it is like |
| --- | --- |
| `ambient` | Slow gear ticking under a rustle of moss, like a clock in a hedge |
| `wake` | A long rising crank-and-ratchet, then a hiss of old steam |
| `curl` | Plates clattering shut, like a stack of tin trays |
| `lock` | A sharp, loud brass click, the one sound every player learns |
| `roll` | A deep rumble that follows the wheel, with crunching vines in it |
| `crash` | A boom of stone and brass, then legs scrabbling on the shell |
| `flipped` | Legs kicking: rhythmic piston thumps, faster as the timer runs out |
| `brake` (Hollow) | A metal squeal with sparks |
| `slam_rear`, `slam` | A gear grind as it rears, then a flat heavy impact with dust |
| `stamp`, `vine_sprout`, `vine_root`, `root_break` | Six hard footfalls; a soft rustle; a wet snap; a tearing pop |
| `cog_toss` | A clank and a ringing spin as the cog leaves |
| `dock`, `burn_off` | A rising gear whine with crackle; a roaring whoosh that runs outward |
| `vent_rattle`, `vent_burst` | A grate rattling with a rising hiss; a steam burst |
| `exhaust_whistle`, `exhaust` | A kettle whistle rising in pitch; a long roaring vent |
| `gyre_spin`, `plate_shed` (Dissonant) | A grinding spin with sparks; a metal shriek and a ringing fall |
| `hurt`, `death` | A dull brass knock; the gears running down to silence |

## Build plan

**Classes (Exile Frontier, `boss/`):**
- `MossbackEngineEntity`: phases, `STANCE`, attack timers, the root rule's scheduling, the Hollow pier memory.
  Built like `FoundryKeeperEntity` and `SlagRegentEntity` (a `ServerBossEvent`, `PHASE` synced, attributes on
  `createAttributes`, flag and `Resonance.bossFell` on death), but with each attack in its own small class (`LeadRoll`,
  `ShellSlam`, `VentCycle`, ...) so no file grows long.
- `MossbackPart extends PartEntity<MossbackEngineEntity>`: the two standing boxes and the one curled box.
- `RollingPlateEntity`: the Dissonant add.
- `CogvineCarpetBlock`: a non-solid carpet with `stage` (sprout, grown, burning) and `rooting` (true in the arena,
  false where it grows wild in the biome, so the biome's cogvines and the fight's are one block).
- `ShrineHeartBlock` + its block entity: the sockets, the crank's rotation (read from Create's kinetic API), the
  wake. `ShrinePierBlock` with `cracks` 0-2.
- Data: structure `mossback_shrine` (template, structure set, biome tag `exile_frontier:has_mossback_shrine`);
  loot table `entities/mossback_engine`; the sound events; the lang entries.
- Client (art branch style): `MossbackEngineModel` (`HierarchicalModel`), `MossbackEngineAnimations` (`Keys`),
  renderer with the glow layer and the phase 2 seam swap, `RollingPlateModel`. Pose it offline first with
  `tools/model-preview/`.

**Attributes (four players, before Exile Core's level multiplier):** health 720 (solo 222, eight 1385, from
×(1 + 0.75 × (players − 1)) counted at the wake), armor 8, knockback resistance 1.0, walk speed 0.24 (0.3 in phase 2),
follow range 48. Damage is given as health shares above; it is turned into points from the on-band player health at
level 24.

**One, four, eight.** Solo: the same patterns. The lead roll always picks the solo player, the struggle-free is the
only escape from roots (3 jumps), the second hot roll waits 40 ticks instead of 25, and the stamp ring covers 25% of
tiles instead of 40%. Eight: stamp coverage goes to 50%, three cog tosses instead of two in phase 2, and a third hot
roll above six players. The pier count stays the same; flips become shorter in relative terms because damage per
second rises with the group.

**Shared boss primitives this plan wants** (none of these should live in this class):
1. **Telegraph**: a scheduled ground hazard with a shape (lane, oriented rectangle, cone, ring, column, flood fill
   over a block set), a tell length in ticks, synced markers, and the damage applied with per-player grace. The
   Keeper's `pourLine`, the Regent's `Wave` and the Orrery's `Strike` are three hand-rolled copies of this today.
2. **BossArena**: centre, leash radius, reset when empty, an arena-scoped block-break guard, the placed-block policy,
   the Hollow seal, and a template restore on reset (piers, tile, vines).
3. **Multipart hitbox**: a set of `PartEntity` boxes laid out per stance and turned with yaw, and oriented-box tests
   for the boss's own hits.
4. **Boss phases + group scaling**: `PHASE` sync, the boss bar, Resonance thresholds (50% / 25%), and health set from
   the group size counted at the wake.
5. **Exile Core `rooted` effect**: struggle-to-break (jump presses), ally free, a maximum duration, then a grace
   window. Other bosses and mobs (the Splinter Matriarch's webs, Act 3's Naga) could use it.
6. **Hollow learner hook**: a small interface each boss implements to observe and answer, so `Resonance.hollow`
   checks stop being scattered through each boss.

**GameTests** (`MossbackEngineTest`, Frontier's GameTest server through `tools/game-slot`):
- A lead roll at a pier flips the Engine for 60 ticks; the second crash on that pier turns it to rubble; a roll at
  the wall gives a 20-tick daze and no flip.
- A roll clears every cogvine in its 3.5-wide lane and crushes a placed block in the lane.
- Grown vine roots after 10 ticks, never while sprinting; 3 jumps free you; root grace lasts 40 ticks.
- The Burn-off front damages a player on vine and not one on cleared tile, in the plinth ring or on a pier top.
- Every attack's tell is 20 ticks or more (read from the attack classes' constants); no two land on one player in
  one tick.
- Leash and reset: with no players for 200 ticks it refills, and piers, tile and vines restore.
- Dissonant starts phase 3 at 25% and sheds two plates; Hollow brakes short of a remembered pier and slams.
- Health scales 222 / 720 / 1385 for 1 / 4 / 8 players at the wake.

**Bestiary:** a page in Core's format (`docs/bestiary.md`, #18), a line in Frontier's `BestiaryCheck.LIVING`, and a
Systema row: *Volvomachina muscosa* (a new genus, *Volvomachina*, "rolling machine", in `genera.csv`), with the
rolling plate as *V. muscosa*, shed plate. The study stages give lore, the root rule, "it rolls where it is led", and
the heart's ×2 weakness.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Verdigris trait: sun-fed, stronger in daylight (C3).
- Piers break after two flips.

The questions as the planning pass left them:

1. **Verdigris alloy's trait.** The materials table says "grows back durability in sunlight". `material-roles.md`
   C3 recommends (a) leaving regrowth to the slime metals and making Verdigris sun-fed, stronger in daylight.
   Options: (a) sun-fed, stronger in daylight; (b) keep regrowth in sunlight. The drop is written so either works.
2. **Should piers break?** As written, each pier is good for two flips and then crumbles. Flips are a resource
   spent across the fight, and the end of phase 2 has none left (Dissonant's plates add a few). Options: (a) as
   written; (b) piers never break, which is more forgiving and keeps the arena more stable; (c) piers break, but
   the Burn-off sets one back up, which gives phase 2 a fresh stall.
3. **The Gearwork Heart on first kill.** Options: (a) one for each player present, as written, so everyone can start
   their own electricity; (b) one per kill, shared, which keeps the core scarce and asks the group to share a base.
