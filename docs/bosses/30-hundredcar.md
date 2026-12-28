# The Hundredcar, Endless Burrower

**Rung / act / level band:** Act 7 side boss, beside the Wither (not a ladder gate, so it stays off the Reckoning
Board). Levels 48 to 56, fought at level 52. **Fight:** 4 to 5 minutes, 2 phases (Dissonant adds a third).
**Status:** built, not compiled, never booted (2026-12-13, `boss/hundredcar/`; [#3078](https://github.com/cybersicilian/exilecraft/issues/3078)); planned 2026-12-09. Ian: "one of the bosses should be a very long burrowing worm boss like the destroyer from
terraria." The genre beat is the mechanical worm that swims through the ground; the fight is ours (BRIEF rule 1).
**Signature verb:** cut it short. The Hundredcar is a train of a hundred cars, and a cut length too short to dig stalls
on the surface and burns out, taking its share of the bar with it. A length long enough to dig turns its lead car's
cutter out and becomes a second train. So the group cuts it near the tail, where its amber lamps burn, and never in
the middle.

**Read the cut (#3078).** Aim below the raised post on a surfaced joint. A crossbar means fewer than twelve cars
trail it. Two stacked crossbars mark exactly eleven cars behind the joint: the largest short tail. A plain shaft leaves at least twelve cars behind, enough for another head. A hit rattles high or low respectively. A clang means
the joint was shut at impact. The post follows the last server tick that had a live coupling box. It cannot promise
a hit after the train moves. The older amber lamps still show which part of the train to follow.

**Lever (a condition, #1130):** a coupling can be broken only while it is **bent open**: the two cars it joins meet at
10° or more, or the train is in the Coil. A raised iron post marks an exposed joint. The train bends where its head bent, so every coupling
opens in turn as it passes a breach crest, a dive hole or a hard turn. Anything that deals damage to an open coupling
counts, whatever the source: a blade, an arrow, a spell, a laser beam bent by mirrors, a cannon shell, a servant or a
turret. It never asks who struck.

## Who it is

The artificers needed roads under the world to the certus seams, and no crew would dig them fast enough. So they built
a boring train of a hundred cars, each with its own motor, its own lens and a cutter folded under its nose, so that if
a cave-in cut the train the front half kept boring and the back half took up the work behind it. It never stopped.
When the order scattered nobody sent the recall, and it has bored in circles under the Silicon country since, cutting
the same roads until they collapsed behind it. A sounding charge still makes it turn and come, because a charge meant
a new seam. Ledger margin: "Don't cut the middle. You'll have two."

## Summon and arena

- **Where.** Open ground anywhere in the overworld, at night, on natural blocks: no arena structure, as with the
  Tolling Ring. The fight area is the **leash**, 96 blocks round the charge.
- **The call.** A **Sounding Charge**: a steel can packed with a fluix sounder crystal and black powder, made at the
  Act 7 bench. Set it on natural ground and strike it. It thumps three times over 60 ticks, the ground answers with a
  rumble that rises from below, and the head breaches 40 blocks off, arcs over the charge and dives (100 ticks,
  invulnerable; the intro card stamps *The Hundredcar, Endless Burrower*). The charge is refused, with a why-mark,
  within 128 blocks of a claim or a town, under a roof, or by day.
- **The ground is its water.** It swims through natural blocks (`#exile_frontier:hundredcar_swims`: stone, deepslate,
  soil, sand, gravel, ore, water) **without changing them**. The ground heaves over it as a moving crest of dust and
  that block's break particles, and settles behind it. No world damage, no tunnels.
- **Arena rule and anti-cheese.**
  - **Leash.** The fight is live while any player is within 96 blocks of the charge. If none is for 300 ticks, the
    train dives and leaves, the ground settles, and the bar resets. The charge is spent only on a kill; on a reset it
    lies spent on the ground and is picked up again whole.
  - **Placed blocks.** Its body breaks any player-placed block it touches, which drops as an item. A wall is a speed
    bump, not a bunker.
  - **Height.** Anyone more than 10 blocks over natural ground for 40 ticks (a pillar, a contraption, a jetpack) draws
    a Breach under them with the normal tell. Breaches reach 32 blocks up.
  - **Digging in.** A player in a cave or a dug hole is in its water. They draw Breaches as on the surface, with the
    same grinding tell, and dust falls from the ceiling over the crest.
  - **Outside damage.** Damage from outside the leash is refused.
  - **Hollow** marks the leash's edge with a soft blue-white dust wall that lets nobody leave until the fight ends.
- **Creativity is allowed:** a cannon on a contraption shelling the tail, a Create train on rails crossing its lane as
  bait, a mirror line bending laser power onto a breach hole, servants posted at a turn. Each is the lever met at its
  honest cost.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** It swims through natural ground without
changing it, and its body breaks placed blocks only (the rule above). **At rest** it has none: it is called up, and
with nobody left it dives away; while the leash stands empty before it leaves, its crest circles under the charge,
rumbling. **In the fight** the crest of dust and break particles over every car is its passive: its whole length reads
from above, down to the tail's amber lamps.

## Model

**Silhouette in one line:** a train a hundred and fifty blocks long and two thick, gunmetal cars with a safety-orange
band at each waist and a ruby lens on each flank, led by a blunt head whose cutter crown opens like a fist of six
toothed petals.

- **Size:** 150 blocks long. The head is 3 wide, 3 tall, 4 long; each car is 2 by 2 by 1.25, with a 0.25 coupling gap,
  so 1.5 blocks a car. The tail car carries a red marker lamp.
- **Two models.** The head is GeckoLib 4.9.5 (README § Building a boss's look), rigged with `geo_rig.py`: `root` >
  `head` > `crown` (six `petal` bones, each with its teeth), `jaw_lower`, `lens_eye`, `vent_l`, `vent_r`. Every car
  shares one small GeckoLib model, `car` > `hopper_lid`, `lens`, `lamp`, `drawbar`, `cutter_folded`, drawn once per
  car from the path buffer (below). Cars have no clips of their own: lid, lens and lamp are driven states, so a
  hundred cars cost one model and a hundred transforms.
- **Texture:** one 512² sheet for the head, one 128² for the car. Palette ramps: `gunmetal` (blued grey, scuffed
  edges), `safety_orange` (the waist band, chipped), `ruby_lens` (deep red to white-hot), `amber_lamp`, `spoil`
  (the dirt caught in the seams).
- **Glow layer:** each car's lens as it charges, the amber lamps, the head's eye and vents.
- **Parts:** Monster Expansion parts (`PartedBoss`). Car plating takes ×0.25. A **coupling** is a hitzone that takes
  ×1.0 to its pins only while bent open (closed, it is a clang part, ×0, with a "no damage" spark). The head's crown
  takes ×0.5 and its petals break one by one (a stump per petal); the open maw during a Breach is a ×1.5 hitzone.
- **Damage reads from afar:** cars that took hits drag sparks, broken couplings hang a severed drawbar, a crown with
  broken petals grinds with a stutter, and the amber stretch moves forward as the train shortens.

## The path buffer

The head steers; every car only follows. The server keeps a ring buffer of the head's positions, and car *n* sits at
1.5 × *n* blocks of arc behind it, facing along the path. A coupling's bend is the angle between its two cars' facings,
read from the buffer, so the bend wave travels down the train with no physics. A cut splits the buffer: the rear
piece's lead car becomes a head (if it can) and starts its own. Hitboxes exist only for cars within 32 blocks of a
player and not inside solid ground; the rest are positions. Cars inside opaque ground are not drawn.

**Built (2026-12-13, not compiled):** the buffer and the cut rules as pure code with unit tests, in
`libs/exile-rules` `boss/TrainPath` (the head's path resampled every quarter block; `car`, `coupling`, `facing`,
`bend`, `splitAfter`) and `boss/TrainRules` (a piece under 12 cars stalls, a longer one turns out; the amber stretch;
a coupling opens at a bend of at least 10° or anywhere in the Coil, pins at 3% of the bar, not growing past four
players; burnout at 1% a car, 1.25% alone; the Coil's ring from the train's own length and its head path,
`TrainRules.Coil`). The entity reads both; nothing in the mod calls them yet.

## Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `rise` | summon scene | 100 | the head breaches, arcs over the charge with the crown open, and dives; the first cars stream after |
| `idle` | loop | 40 | it swims: the crown turns slowly, vents pulse |
| `crown_open` | event 70 | 20 | petals spread, the eye flares, the crown spins up (the Breach tell) |
| `bite` | event 71 | 18 | petals snap shut |
| `rear` | event 72 | 24 | the head lifts 6 blocks off the ground, cars bunching behind it |
| `slam` | event 73 | 16 | the head comes down |
| `stagger` | event 78 | 24 | a part struck off: the head jerks back and the crown shudders |
| `overrun` | finisher | 28 | the head rears over a held player and comes down on them |
| `death` | event 77 | 200 | every car stalls in a chain from the tail to the head; the head grinds to a stop on the surface |

Car states (synced data, not clips): `hopper_lid` (shut, tipping), `lens` (dark, charging, firing), `lamp` (off,
amber), `drawbar` (whole, broken). Bespoke particles: `hundredcar:spoil` (its own rubble, flecked orange), `:lens_beam`
(a thin ruby beam with a white core), `:coupling_spark`, `:crest_dust` (tinted by the block below). No vanilla
stand-ins.

## Car animations

The cars' own clips, on their own articulated model, `hundredcar_car` (one model shared by every car).

| Clip | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `idle` | loop | 40 | the hopper lid rattles, the lamp sways |
| `lid_tip` | event | 32 | the hopper lid tips open and spills spoil |
| `turn_out` | event 74 | 30 | a cut piece's lead car unfolds its cutter into a small crown (a new head) |
| `stall` | event 75 | 24 | a short piece lurches, lids bang open, lenses go dark car by car |
| `burnout` | event 76 | 40 | the stalled cars split along their seams and burn out from the front back |

## Attacks

Damage is a share of an on-band player's health. Tells hold the rung 5 to 8 minimum (20 ticks). **The tension that
runs through the fight:** the couplings open where the train bends hardest, and that is where its head just was.

### Phase 1, the Survey (100 to 50%)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Breach** (every 160) | The crest stops under a player; a ring of cracked ground 3 wide and a rising grind (24 ticks) | The head erupts through the ring, crown open, arcs 20 to 30 blocks high and dives 15 blocks on. The train pours up and down through both holes for about 7 seconds | Step out of the ring. Then stand by a hole: every coupling opens as it passes the crest and the dive. Wait for the amber lamps | 22% and a throw |
| **Run the Line** (every 220) | A straight furrow of dust runs ahead along the ground from the crest (30 ticks), with a rail-clatter | The head surfaces and runs the furrow at speed, half the train skimming the ground behind it | Step off the line. Couplings stay shut on a straight; every car takes chip damage at ×0.25 | 18%, knockback |
| **Hairpin** (after every Run the Line) | The head lifts and swings wide at the furrow's end (20 ticks) | It turns back on itself in a 180° hairpin, 6 wide, and dives. Every coupling opens as it rounds the hairpin | Get to the hairpin's inside: the bend is there, and the head has already gone | 14% if the head clips you on the swing |
| **Lens Fire** (every 120) | Up to three surfaced cars within 24 blocks light their lenses, red to white, with a thin aim line drawn to their target (30 ticks) | Each fires a 1-second beam along its line | Break the line: natural blocks stop a beam, a placed block takes one beam and breaks | 12% each |
| **Spoil Cast** (every 140) | Surfaced cars tip their hopper lids with a clank; shadows on the ground (20 ticks) | Rubble falls on the shadows, 2 wide | Stand off the shadows | 10% |

**The amber lamps.** The couplings in the last 11 cars burn amber: the end-of-train lamps the crews read in the
tunnels. A piece under 12 cars cannot dig, so cutting at an amber lamp is always a burnout. As burnouts shorten the
train, the amber moves forward with the tail.

**Cut.** An open coupling breaks after 3% of max health in hits on its pins (scaled with the group). The train
lurches, a drawbar flies, and:

- **A piece under 12 cars stalls** on the surface (`stall`, 60), sprays spoil and burns out (`burnout`, 40). Each car
  that burns out takes 1% of max health off the bar at once. An amber cut of 11 cars is 11%.
- **A piece of 12 or more turns its lead car's cutter out** (`turn_out`, 30) and becomes a second train under the same
  bar, with every attack but Hairpin. Its new head rears at once and slams the cut (24-tick tell, 16%), so the cutters
  step back.
- **The head piece itself** follows the same rule: a cut right behind the head leaves a head too short to dig. It
  stalls, burns out its few cars, and the rest of the train turns out a new head at the cut.

Every train shares one bar; Lens Fire draws on cars, not heads, so splitting adds bites and breaches but no more beams.

### Phase change, at 50%: the Coil

Whatever it is doing, the longest train surfaces and circles the group, close round them, then turns inward. See
the memorable moment.

### Phase 2, the Bore (50 to 0%)

It runs a quarter faster. Phase 1's attacks stay, with these changes and one new attack.

- **Double Breach:** after a Breach the head dives and breaches again under a second player 40 ticks later (a second
  ring, 24-tick tell). Solo: under the same player, 60 ticks later.
- **Lens Fire sweeps:** each aim line swings through 30° over its tell, drawn as an arc on the ground, and the beam
  follows the arc. Stand outside the arc or behind ground.
- **Undercut** (new, every 200): the crest circles one player at radius 6 for 40 ticks, grinding, with the ring of
  dust closing behind it. Then the whole circle heaves (the ground's crest only, no blocks change), throwing anyone
  inside 4 blocks up. Get out through the gap the head leaves as it closes the circle, or jump on the beat it
  closes. 16%.
- **Broken crown.** Each crown petal broken lengthens the Breach tell by 2 ticks (six petals: 24 to 36). A group that
  works the crown gets slower breaches; the fight answers the stump.

## The memorable moment

**The Coil, at 50%.** The ground goes quiet. Then the longest train surfaces all at once, a hundred and fifty blocks of
cars rising out of the earth in a ring round the group (radius 24 for a whole train), lenses lit in a wave from the
head to the tail, and it begins to tighten: the head turns inward and the ring draws into a spiral whose inner turn
closes to radius 4 over 20 seconds. Every coupling in the ring is bent open at once. Lens Fire comes from every
fourth car, inward. Inside radius 4 the spiral grinds (8% a second).

The head ends the ring just behind its own amber tail, so the group has the fight's choice in one picture. **Any cut
breaks the Coil:** a ring with a gap can't draw tight, the head piece breaks off into a Run the Line, and the cut
piece stalls or turns out. A cut far from the head is safe and makes a second train. A cut at the amber lamps is a
burnout of a whole tail, worth 11% of the bar, but it sits beside the head. Groups talk about who went for the amber.

Built from the path buffer: the Coil is a scripted head path (a circle, then an Archimedean spiral) that the cars
follow as they always do.

## Difficulty and fairness

**First attempt.** The group hits whatever is closest, chips the plating and wonders why the bar barely moves. Someone
breaks a coupling in the middle at a Breach, and now there are two trains. By the Coil there are three, and the group
dies inside the spiral because every cut they make there makes another head.

**Mastery.** The group posts at Breach holes and Hairpins and waits for amber. They call it ("amber at the north
hole"), burn out the tail ten or eleven cars at a time, and come to the Coil with a train of 60 that rings them at
radius 14 instead of 24. A skilled group meets the Coil, cuts the amber beside the head on purpose, and never fights
a second train.

**Why each death is the player's.** Every Breach is a ring under you with a grind. Every beam draws its line first.
The furrow shows the Run. A second train is always the group's own cut, and the train shows which cuts are safe with
its lamps.

**The hardest combination and its way out.** Phase 2 with two trains: a Double Breach under one player while the other
train's cars sweep Lens Fire across the hole. The way out: the Breach's ring is the only place the beam can't reach,
because the train itself fills the hole. Step off the ring after the head passes, behind the cars pouring through,
and cut there.

**Solo.** The same rules. The Double Breach waits 60, Lens Fire lights two lenses at most, and a burnout counts 1.25%
a car, so a solo player needs about six amber cuts.

**Eight.** Lens Fire lights up to five lenses; couplings need 3% of the scaled bar, as for four; the amber stretch
stays 11 cars.

## Adds

None. Its adds are its own lengths: every middle cut is a second train. The cap is the train's length: a hundred cars
and a 12-car minimum allow at most eight trains, and in play a group that makes three is already losing.

## Resonance modes

**Dissonant (third phase, 25 to 0%): Re-coupling.** A stalled piece no longer burns out at once: it crawls along the
ground toward the nearest train's tail, amber lamps flashing, and couples back on if it reaches it (100 ticks). Hit it
for 2% while it crawls to finish the burnout. The group has to chase its own cuts.
Dissonant-only modifier: **Tail Lamp** (helmet). Foes within 24 blocks at a quarter of their health or less glow
amber to you and your company. The end-of-train lamp, for whatever is nearly done.

**Hollow counter:** after two burnouts in one phase, it **runs its tail deep**: its last 20 cars swim 6 blocks under
the surface, so amber couplings surface only on a Hairpin or in the Coil. It is shown: the crest over the deep tail
turns amber.

## Drops

- **Drawsteel**, its material (below), as a few ingots: the boss's lesson as a trait.
- **The Hundredcar's crown**, a trophy and wall decor (its six petals, broken ones included, as they were at the kill).
- **A ruby lens** from a car, whole: a laser emitter's gain rod without the lapidary wheel, once per first kill.
- Its bestiary page (kind `boss`, scholarly voice), and a boss share row in `exile/boss_shares/`.
- Apotheosis gems, and 50 sapphire beads on the first kill, 15 after (named in its table). No gear (the pack's drop rules).

### Drawsteel: its material

**Role: Disjoint.** A full hit on a foe's breakable part (a limb, a plate, a coupling, a crown petal) strikes that part
half again as hard. The body takes no more, so parts break sooner and the body is no easier. A Tinkers head material,
Act 7.

- Not knightmetal's Valiant (more damage to armoured targets), Moonhorn's Unmoored (anything airborne), Feathergold's
  Weighing (the side struck) or adamant's Hardbite (blocks).
- It is the pack's parts system (`PartedBoss`, `PartedMob`, Limbs) made a tool trait, so every boss with breakable
  parts answers it, and every creature with Monster Expansion parts.
- Drawsteel is the drawbar steel the cars are coupled with, drawn and work-hardened. Its row goes in
  [material-roles.md](../progression/material-roles.md) with the build issue.

## Sound

The rising grind of a crest under you (positional, louder as it nears, the Breach tell), rail-clatter in the couplings
as it runs, a motor hum per surfaced car that thins as the train shortens, a lens's whine rising to a crack, the clank
of hopper lids, and a long iron shriek when a drawbar parts.

## Checked against the ladder

- **Verb:** no other boss is beaten by where along its length you cut it. The Mossback Engine's burrow is aimed into a
  pier, the Sapper Leviathan is drawn to full stretch while chained, the Crucible Wyrm is ridden, and Anu is tipped by
  the side struck. Choosing a cut that kills a length or makes a new enemy is new. It works no arena device (the five
  stay five): the couplings are its body.
- **Three worms on the ladder, three fights.** The Leviathan is chained in a vault; the Wyrm swims a molten glass
  basin and is boarded; the Hundredcar is a free machine in open country that swims solid ground. It is the only boss
  that splits.
- **Breach** shares the Mossback's tell family (a burrowing head under the floor). It is a lunge out of a ring, not a
  locked lane, and the Mossback's lamp beam is not used.
- **Lens Fire** is a beam from many emitters, not the Prism Choir's mirrors or the Arc Tyrant's stroke.
- **Epithet:** *Endless Burrower*. No word repeats on the roster.

## Finisher

**Overrun.** The head rears over a spent player with its crown spinning and comes down on them, and the train pours
over them into the ground. Death: "was overrun by". **What frees them:** its verb. Break any open coupling on the
train it is pouring from: the train lurches and the head drops short.

## Build plan

Built under [#3078](https://github.com/cybersicilian/exilecraft/issues/3078) (2026-12-13). Nothing here has been
compiled or booted; the fight's numbers are flat until a playtest.

**In code (`mods/exile-frontier`, `boss/hundredcar/`):**

- `HundredcarEntity`: the head, and the owner of the whole train (`TrainSet`). Each running piece has a head that
  steers (`HundredcarDrive`); the entity rides the first. The summon, the leash, the bar, every attack (Breach, Run
  the Line, Hairpin, Lens Fire, Spoil Cast, the new head's slam, Undercut, Double Breach), the Coil, the Bore, the
  height rule, the crest, breaking what is not ground, Dissonant's re-coupling and Hollow's deep tail and wall.
- `HundredcarCarEntity`: a car's or a coupling's box, kept only for cars within 32 blocks of a player and out of the
  ground. `HundredcarView`: the clients' mirror of every piece's path (a head point a tick, a whole layout at a cut
  and every 40 ticks). `client/HundredcarRenderer` draws the head and the one car model down every piece.
- `SoundingChargeBlock`, `HundredcarRegistry`, `HundredcarFinisher` (Overrun), `HundredcarGameTest`; the call-table
  row and the flag `boss/hundredcar`.
- The rules gained a join: `TrainPath.join`, `TrainSet.join` and `TrainSet.recouples`, for a crawled piece's cars.
- Data: `#exile_frontier:hundredcar_swims`, eight damage types, the loot table (Drawsteel, the crown, a ruby lens,
  gems, coins, the Tail Lamp crystal on Dissonant), the bestiary page, lang, ten stand-in sounds, the charge's recipe.
- Drawsteel: the ingot here; the material, its stats and the Disjoint trait in Exile Tinkers
  (`boss/parts/Disjoint` is what the parts ask; `BossParts.wear` and the coupling pins answer it).

**Left:**

- Compile it, then a play check of the whole fight: the 150-block train's server and render cost against the 8 GB
  heap, the head's pitch, the car bones' signs, the mirror's drift, the boxes round a player.
- Art: the charge, the crown and the lens (stand-ins now), ten sounds, an amber outline for Tail Lamp, Drawsteel's
  tool-part sprites (`gen_material_parts.py` needs a Tinkers jar), a Disjoint modifier icon.
- Built since (#3459, not compiled): the crown is a wall block (`HundredcarCrownBlock`), six petal states stamped on
  the item at the kill and copied back by its loot table, in stand-in cuboids; the ruby lens crafts 1:1 into
  `exile_core:ruby_rod`; the charge is a five-wide `exile_core:shaped` recipe (the engineering bench, Engineering 46);
  a saved fight comes back in its pieces (`TrainSet.restored`, the head's `Pieces` list; pins and bends are found
  again as it runs); Disjoint scales part damage on Monster Expansion's monsters (`DisjointOnMonsters`, FORK.md).
- No boss share row (it has no core). Choices made on the way are in `docs/progression/DESIGN-CALLS.md`.

## Open questions

- **Placement** is settled: an Act 7 side boss (Ian, 2026-12-09: "Keep Act 7"). Act 8 was declined.
- **Does its drop open anything?** Default: no core, a trophy side boss with a material, like Anu. A Sounding Charge
  that finds a certus seam once it falls is the cheapest option if Ian wants one.

### Reading a pin during the fight (#3078, 2026-12-27)

Read the collars on the pin for damage. One appears at a third of its break threshold and a
second at two thirds. An open pin can close again. Check the bend or Coil before the next
strike. The amber crossbar answers a separate question about the length of the rear piece.
A cut carries the surviving wear to the matching pin on its new piece. Joining adds fresh
pins. A late arrival sees the current bands. Saving and reopening a fight resets pin damage.
