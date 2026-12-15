# The Concord Engine

**Rung / act / level band:** rung 9 *side*, the Act 9 capstone: open once the Sapper Leviathan, the Crane Foreman and
the Iron Harrier have each fallen in the world; monster level 88 (band 85 to 90). **Fight:** 6 minutes target (5 to
8), 3 phases. **Status:** re-planned 2026-12-13 for the new trio ([#2074](https://github.com/cybersicilian/exilecraft/issues/2074);
Ian, 2026-12-03: "the three mechanical bosses should be able to combine in a separate boss fight into one boss", and
his card of the same day replacing the Loom, the Walker and the Abbot). Built 2026-12-13, not compiled
or played (§ Build plan): the three engines fight as their own entities, yoked, and the `concord_engine` model is the
coupling hardware between them (§ Model).
**Bar:** *The Concord Engine*, epithet **Threefold Colossus** ([epithets.md](epithets.md)).
**Signature verb:** uncouple it. Three couplings lock the order's three engines into one, and each is worked loose
only by its own engine's verb: make the worm overreach to part the **bedplate** (the Leviathan's), make two booms
cross to foul the **reins** (the Foreman's), make the Harrier stall on its line to tear out the **perch** (the
Harrier's). Which coupling the group springs, and in what order, decides what is left of it.
**Lever (a condition, #1130):** a coupling springs when its engine's own condition is met, exactly as in that
engine's own plan: the worm's spine spans 95% of its length ([13](13-sapper-leviathan.md)); two booms' strike paths
pass within 1.5 blocks in one strike window ([14](14-crane-foreman.md)); the Harrier climbs past its stall line
after a quarry above it ([15](15-iron-harrier.md)). Each is already a lever with several roads. The Concord adds that
the three stand in three places (at the end of its reach, under its booms, over its head), so a group splits its work,
and that coupled, each engine covers another's weakness (below), so the group has to undo the cover first or pay
for working under it.

Siblings: the three engines it is made of. Their verbs are kept, not repeated: each is a road to this boss's verb,
and none of them ends the fight alone. Nobody else on the ladder is taken apart, and nobody else puts itself back
together in front of you.

## Who it is

The order built the three to be one. The Long Siege's last wall was too high to climb, too thick to pull down and too
deep to undermine, so the order yoked its last heresy to its best machines: the worm carries and digs, the crane
rides its collar and drives it with its booms where the goad-hand used to sit, and the scout perches on the crane's
mast and tells both where to strike. They called the yoked engine the Concord. It took the wall in a night and was
never coupled again: the three were parted and sent to their own hangars, each with the coupling order on its last
work card. The Second Starfall woke all three. Bring them their couplings and they will keep the order. Ledger
margin, in three hands: "It carries." "It drives." "It sees." Under them: "Take it apart."

## Summon and arena

**Where.** The **Muster Yard**, one per world, on the nearest valid ground to the middle of the three hangars (the
Leviathan's under the Stonewood Barrens, the Foreman's yard at the Erg's edge, the Harrier's shaft under the Tusk
Steppe), so the yard sits on real geography between them and the three hangar roads meet in it
(`docs/lore-generation.md`: every event leaves a site; the Concord's night is in the Founding Record). The yard is
sealed by a Cast Lock keyed to all three hangars: it opens when the last of the three engines falls.

**How it is called.** Each engine drops its **coupling** on every kill: the Leviathan its **yoke pin**, the Foreman
its **slew ring**, the Harrier its **jess shackle**. All three set into the **muster dais** at the yard's head call
it. The yard's three bays open together and the three engines wake in them (each with its own summon clip,
untargetable), then converge on the cradle in the middle and couple (the Concord's `couple` clip, 160 ticks,
untargetable, no damage): the worm coils into the cradle, the crane steps onto its collar and its feet lock, the
Harrier circles once and settles on the mast. Repeat summons take one new set of couplings.

**Shape.** A round sunken yard 72 blocks across, floor 12 below grade, walls of range stone (Foundry-stone rules),
open to the sky. The floor is three sectors, each its engine's own ground, so each road has its place:

| Sector | Floor and furniture | Built for |
| --- | --- | --- |
| The spoil third | Spoil 3 deep over plate, diggable (the Leviathan's yard rules), with two bait hooks on the wall | Drawing the worm out to the end of its reach |
| The work third | Sand over range stone, four girder stacks and two standing gantry frames (5 high) | Cover from the booms, and lines to cross them over |
| The flight third | Three galleries stepped up the wall (6, 12 and 18 above the floor), a heat vent under each, and the beacon mast | Getting something above the stall line |

The **cradle** in the middle is a raised ring 11 across. The Concord's reach is the Leviathan's chained reach from
the cradle (its chain is anchored there), so the spoil third is the only ground where its lunge can run to full
stretch; the booms reach the work third from wherever the worm carries the crane; the stall line is the yard's rim,
24 above the floor, marked by the Harrier's red lamp row as in its Eyrie.

**Arena rule and anti-cheese.** The Leviathan's chain is the leash: the Concord never leaves the yard, and the yard
resets and heals it if the yard empties for 200 ticks (a snapshot restores trenches, stacks, frames and bait hooks
over 200 ticks). Only the spoil third is diggable; placed blocks there are loose spoil. Damage from outside the rim
is refused. Anyone above the rim for 40 ticks who is not the Harrier's quarry draws a Stoop with the normal tell.
Hollow seals the yard with the Harrier's iris.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy.** The worm's body and the crane's feet
trample placed blocks, and the Wrecking Swing breaks them. The girder stacks, gantry frames, galleries, vents, the
beacon mast, the cradle and any dug trench are spared, so every coupling's road stays open; the yard restores in 200
ticks (the rule above). **At rest** the three engines idle in their bays: the worm's plates rasp as it breathes, the
crane's lamp sweeps, the Harrier preens a wing. **In the fight** its couplings vent steam as they strain, a puff at
each, no damage, never hiding a coupling.

## Model

**Silhouette:** the Sapper Leviathan's ringed body, 30 blocks of it, coiled and rearing; on its collar, where the
goad-seat was, the Crane Foreman with its booms spread over the worm's head like a second set of jaws; on the mast's
top, the Iron Harrier folded on a perch bar, its lamp eye looking where the group stands. About 14 blocks tall at
rest with the Harrier perched.

**As built (#2074, an agent default, Ian may overrule): the three engines are yoked, not grafted.** The Leviathan, the
Foreman and the Harrier in the fight are the three bosses' own entities, drawn by their own models and fighting with
their own attacks, parts and clips; the Concord sets each in its place every tick (the worm chained at the cradle, the
crane on its collar, the Harrier on the mast). So every part keeps its look, skin, crack zones and clips with no
second copy of them, a boom struck off stays off through the Split and the recouple, and no model is grafted from
three rigs. The Concord's own model (`tools/textures/boss_drafts/concord_engine_rig.py`) is the **coupling
hardware** between them:

```
root
  bedplate            COUPLING 1: the plate under the crane's footing, its locking ring
    bolt_0..3         its four bolts down into the collar; they drop out when it springs
    bolts_glow        their collars, lit while an overreach has bared them
    bedplate_glow     its lamp
  reins               COUPLING 2: the yoke bar before the crane
    rein_l / rein_r   the two control chains down to the worm's jaw hinges
    reins_glow        its lamp
  perch               COUPLING 3: the perch bar at the mast's top
    perch_clamp, jess its clamp, the jess line coiled beside it
    perch_glow        its lamp
  f_hoist_0..3        the yard's hoist chains, shown only in summon, couple and split
```

What is given up by not grafting: the crane's feet do not fold onto the collar and the worm's goad-seat is not left
out; the crane stands on the bedplate over the collar as it is. A grafted single model stays possible later without
changing the fight.

**Parts** (`ConcordRig.PARTS`): the three couplings are the Concord's zones. The reins and the perch clang (they are
sprung by levers, never by blows); the bedplate's bolts take blows only while an overreach has bared them. The
engines' zones are their own.

**GeoModel duties** (`ConcordEngineGeoModel`): a coupling's lamp is on while locked, flickers through its relock, off
while sprung or cold; the hoists show only in `summon`, `couple` and `split`; the sheared bolts are hidden; the whole
of it is hidden while the engines are apart. The Harrier needs no hiding: it is always its own entity.

**Retired (#3459):** the old `siege_loom`, `cannon_walker` and `drill_abbot` models (and the Abbot's `lay_brother`),
their sheets, particles, drafts and `bosses.BOSSES` entries are removed; no code named them. Plans 13 to 15 of the old
trio keep their history. The old `concord_engine` model is replaced by the hardware above.

## Animations

The Concord's own clips are few, because each engine keeps its own under its prefix (`concord_engine_moves.py` copies
them through `renamed`): every Leviathan clip plays on `l_`, every Foreman clip on `f_`, every Harrier clip on `h_`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `summon` | the dais | 100 | the three bays open; each engine's own summon clip plays in its bay |
| `couple` | after `summon`, and at the recouple | 160 | the worm coils into the cradle, the crane steps onto the collar and locks its feet, the Harrier circles and perches; the three coupling lamps light in turn |
| `idle` | loop | 60 | the worm breathes, the booms hang and sway, the Harrier's head turns with its lamp |
| `walk` | moving | 40 | the worm's travel clip; the mast sways against it |
| `bedplate_spring` | coupling 1 sprung | 40 | the collar plates part, four bolts shear in a line of sparks, the crane lurches and catches itself on two booms |
| `reins_spring` | coupling 2 sprung | 40 | two booms lock crossed, the control chains snap taut and part, the worm's head swings free |
| `perch_spring` | coupling 3 sprung | 40 | the Harrier tumbles onto its back on the jess, the line runs out and tears the perch clamp off the mast |
| `relock_*` (three) | a sprung coupling's 400 ticks run out | 60 | the part ratchets home and its lamp relights |
| `stagger` | any coupling sprung | 30 | the whole engine shudders; whichever parts are loose hang |
| `split` | 60% | 120 | the couplings left throw open together; the Harrier takes off last |
| `finisher_*` | finisher | 28 | the Foreman's hook lifts the held player to the Leviathan's maw (Fed to the Worm) |
| `death` | 0% | 200 | the couplings burst one after another; the Harrier falls first, the crane topples across the worm, the worm uncoils and lies still |

Bespoke particles (`boss_particles/concord_engine.json`): `coupling_steam`, `bolt_spark`, `rein_link`; everything
else is thrown by the three engines' own sets. No vanilla stand-ins.

## Attacks

Every attack is one of the three engines' own, by name, tell and damage as in its plan. The `MusterDirector` keeps
one wind-up at a time across all three and 40 ticks between tells. What is new is who chooses the target while they
are coupled: **each engine covers another's weakness**, and springing a coupling takes that cover away.

| Coupling | Locks | While it is locked | Sprung by | Sprung, for 400 ticks |
| --- | --- | --- | --- | --- |
| **Perch** | the Harrier to the mast | **It sees.** The Harrier's lamp marks a player every 200 ticks, and the Leviathan lunges at the mark, not at the warmest thing: bait and servants don't draw it | **Stall the Harrier.** On its sorties (a Stoop or a Bomb Run every 300 ticks, flown on the jess) it still climbs after the highest quarry; past the rim it stalls, tumbles, and the jess tears the perch out | The Harrier lies floored on the yard as in its own fight (its weak belly up), no marks are called, and the worm goes back to the warmest thing in reach |
| **Reins** | the Foreman's booms to the worm's jaws | **It drives.** The crane checks every lunge: the worm stops at 80% of its reach, so it can never be stretched | **Knot the booms.** Two-Hand and Three-Hand strike at their chalked targets; cross two strike paths and the booms foul and pull the reins apart | The booms hang locked and bare their hoses (the Foreman's weak point), no boom attacks come, and the worm lunges to its full reach |
| **Bedplate** | the crane's feet to the worm's collar | **It carries.** The worm carries the crane wherever its body goes, so the booms reach the whole yard, and its Yard Sweep clears the ground under them | **Make the worm overreach.** A lunge drawn to 95% of its length parts the collar's ring-plates and bares the bolts; 2% of the bar in hits on them shears them | The crane is thrown and stands where it fell, reaching only its own ground; the worm's raw collar seam is open (the Leviathan's weak point) |

**The order the group finds.** The bedplate can't be reached while the reins hold (the worm never stretches), and the
reins are far easier with the perch out (no lamp marks pulling the lunges through the booms' lanes). A first group
springs perch, reins, bedplate. A skilled one knots the booms under a marked lunge and takes the reins first.

### Phase 1: the Concord (100% to 60%)

Coupled. The Leviathan's Lunge, Yard Sweep and Retch; the Foreman's Bucket Scoop, Torch Sweep, Hook Cast, Wrecking
Swing and Two-Hand; the Harrier's sorties (Stoop, Bomb Run) and its lamp marks. Each sprung coupling staggers the
whole engine 30 ticks and opens its engine's weak point at ×1.5 for 400 ticks, then relocks (`relock_*`, 60 ticks:
the tell to step back). A coupling sprung three times goes **cold**: it stays locked and unlit for the rest of the
phase, so one road can't carry the fight. With all three sprung at once the engine hangs open for 200 ticks at ×2.5
(the fight's big window), and the Split comes early if the bar is under 70%.

### Transition: the Split (at 60%)

The horn. The couplings left throw open (`split`, 120 ticks, untargetable): the worm dives into the spoil third, the
crane walks to the work third, the Harrier flies to the flight third. The bar's remaining health is handed to the
three in equal shares, shown as three pips under the one bar.

### Phase 2: the Muster (60% to 30%)

Three engines under one bar, each on its own ground with its own phase 2 kit (the Leviathan's Breach, Surface Strike
and Coil; the Foreman's Three-Hand, Ram, Stride and Girder Drop; the Harrier's Twin Stoop, Bomb Carpet and Grapnel
Drag), one wind-up at a time between them. Each takes damage as in its own fight, by its own verb. An engine whose
share is spent lies **spent** in its third: it is out of the recouple, and its share is gone from the bar.

### Phase 3: Recoupled (30% to 0%)

The horn again, and every engine still standing turns for the cradle (160 ticks, the `couple` clip). The group can
**keep one out** by its own verb at the right moment: a Harrier floored by a stall when the horn ends does not perch;
a Foreman with two booms knotted can't lock its feet; a Leviathan caught at full stretch recoils to its anchor and
comes to the cradle too late to carry anyone. Whatever reached the cradle couples and fights on as phase 1 at a
quarter faster, with only the couplings it has; whatever was kept out or spent lies in its third, and the heart's
multiplier counts it: each missing engine adds ×0.25 to damage on the rest. If nothing couples, the last engine
standing fights alone to the end.

## The memorable moment

**The recouple.** The horn, and three engines that have been fighting apart turn and make for the middle of the yard
at once. The group has 160 ticks and three different jobs in three places: something above the rim over the flight
third, two chalked players crossing under the booms, bait at the far end of the spoil. Whatever it lets through comes
back together in front of it, piece by piece, the way it did at the start; whatever it kept out lies in its third,
smoking. Every group fights a different phase 3, and it chose which.

## Difficulty and fairness

- Every attack is one of the three engines' own, with its own tell; nothing new has to be learned except what each
  coupling covers, and the lamps show that: a lit coupling is cover, a dark one is a window.
- One wind-up at a time; 40 ticks between tells; no blow twice on one player within 40 ticks.
- The roads are in different places on purpose, and none needs more than two players: one high over the flight third,
  two crossing in the work third, one at the bait in the spoil.
- Cold couplings stop one road from carrying the fight; three roads keep any group's strengths useful.
- **Why each death is the player's.** A lamp mark is called before the lunge it draws; chalk shows who each boom
  hunts; the red lamp row shows the stall line. A lunge through the booms' lanes is always a marked player who walked
  there.
- **The hardest combination and its way out.** Phase 3 with all three back: a lamp-marked lunge down the spoil, a
  Three-Hand in the work third and a Twin Stoop over it. The director never lets the lunge's lane and a boom's lane
  overlap, and the ground under the collar, between the crane's feet, is safe from all three.
- **Solo.** Sorties come every 400 ticks, Two-Hand is the largest boom strike, and a firework or a thrown lure above
  the rim counts as the quarry (the Harrier's own rule), so one player can spring each coupling. **Eight.** Marks are
  called on two players, the bedplate's bolts take 2% of the bar a group of four would face.

## Adds

None of its own. In the Muster the three engines are the adds; the Leviathan's lice and the Harrier's merlins come
with them as in their own fights, two at a time at most across the yard.

## Resonance modes

**Dissonant:** the recouple comes twice (at 45% and at 20%), cold couplings warm in 900 ticks, and Adrenaline is on.
Dissonant-only Tinkers modifier: **Concord** (armour): for each other member of your company within 8 blocks, you take
4% less damage (12% at most). Drops only from a Dissonant Concord.
**Hollow counter: use the same road twice and it guards it.** A coupling sprung twice in a row by the same road (the
same bait hook, the same two players crossing, the same quarry over the rim) is guarded the next time: the crane
drops a girder across that hook's lane, the booms hold one arm back from the crossing, or the Harrier ignores that
quarry for one sortie. Same tells, marked red.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| The three engines' Tinkers materials (carbide teeth, nethersteel plate, chiavellite) | Half of each engine's first-kill count | A third of each engine's repeat count |
| Trophy part: **the coupling ring**, a Tinkers shield frame with its own model | One | Never |
| Apotheosis gem at the boss's level (mythic-eligible) | One per player, epic or better | One, rolled |
| Exile Core coins | 3 diamond beads per player | 1 diamond bead |
| Concord modifier (Dissonant and Hollow only) | One | One, 25% chance |

No core (the three engines' cores already go into the Stellar Cannon's frame), no finished gear and no new material:
every material in it already has its role.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.concord_engine.muster` | Three tones at once: the worm's groan, the crane's whistle, the Harrier's horn |
| `boss.concord_engine.couple` | A deep clank and a rising hum as each coupling locks; the three lamps come up in turn |
| `boss.concord_engine.spring` | A coupling bursting open: a steel bang and a hiss of steam |
| `boss.concord_engine.relock` | A ratchet run and a clank home |
| The rest | The three engines' own sounds |

## Checked against the ladder

- **Verb unique:** nobody else is taken apart or puts itself back together; the three engines' verbs are roads here,
  not repeats, because none of them ends this fight alone.
- **Lever, several roads:** each coupling inherits its engine's roads (bait, servants, illusions and contraptions for
  the overreach; swaps, marked servants and blinks for the knot; climbing, wings, jetpacks, updrafts, flying servants,
  levitation and fireworks for the stall).
- **Finite and fair:** tells at the rung 9 minimum (20 ticks) or longer, one wind-up at a time, cold couplings.
- **No new material, no XP, no emeralds.**

## Finisher

**Fed to the Worm** ([finishers.md](finishers.md)): the Foreman's hook lifts the held player and the Leviathan takes
them from it. The way out is any one coupling sprung while they hang: the engine staggers and the hook lets go. Needs the bedplate locked (the crane on the collar); otherwise the engine that holds the player uses
its own finisher (Taken Under, Clamshelled, Stooped On).

## Build plan

Build issue: [#2074](https://github.com/cybersicilian/exilecraft/issues/2074). In this order:

**Built (written, not compiled, never booted; #2074):**

- **Rules:** `libs/exile-rules` `boss/ConcordRules` with `ConcordRulesTest`.
- **The coupled-bosses primitive:** `boss/concord/Muster`, an engine's yoke. Each of the three engines holds one;
  idle, it changes nothing. Yoked, the engine asks it whether it may start a blow, whom the worm hunts, how long a
  knot or a floored Harrier holds and who is in the fight; it tells it when its lever is pulled; and it never dies of
  its own. The hooks are in `SapperLeviathanEntity`, `LeviathanChain`, `LeviathanChained`, `CraneForemanEntity` and
  `IronHarrierEntity`.
- **`ConcordEngineEntity`** (on `PartedBoss`): the one bar, the couplings and the stages (call, coupling, coupled,
  splitting, the Muster, recoupling, alone). Coupled, each engine is held whole and what it lost each tick is passed
  to the bar (by the bared engine's multiplier and the missing thirds'); at the Split each engine's health becomes
  its share; an engine whose share is spent lies in its third. Lamp marks, sorties, the rim's stoop, the crane thrown
  when the bedplate springs, the empty-yard reset, Hollow's guarded road, and Fed to the Worm (`ConcordFinisher`).
- **`MusterDirector`:** calls the three out of their bays, keeps one wind-up at a time with 40 ticks between tells,
  marches them into the cradle, hands out the Split's shares, and decides who reached the recouple. Nothing is
  despawned and made again: the same three entities go through the couple, the Split and the recouple.
- **`ConcordYard`, `MusterDaisBlock`, `ConcordRegistry`, `ConcordRig`, `ConcordGameTest`;** client
  `ConcordEngineGeoModel` and `ConcordClient`.
- **Data:** the entity type, four stand-in sounds, lang, the loot table (and its gem table), the bestiary page, the
  call-table entry, the flag, the finisher's row, the ledger rows; the Muster Yard (`tools/structures/muster_yard.py`,
  `structure/muster_yard.nbt`, its jigsaw structure, pool, set and biome tag); the **Concord** modifier in Exile
  Tinkers (`ConcordModifier`, its crystal recipe and lang); the coupling hardware's rig, baked.
- **The three couplings** as items (`yoke_pin`, `slew_ring`, `jess_shackle`), one from every kill of their engines.

**Left:** a first compile and a play check of all of it; the art (the dais's own texture and model, the hardware's
skin judged in game, the four sounds, a reveal scene); whether the crane's hook, in its Fed to the Worm clips
(`shared_*`, lent the Concord's beats by `finisherPartners`, #3459), lines up with the grip point in game; a boss share is not written because it has no core to pay per player (its gems and coins roll
once a fighter on the first kill, as its engines' do).

**Depends on:** the three engines' fights compiled (#2999, #3000, #3001). Their levers now tell the Concord
themselves (`Muster.lever`).

**New shared primitive: coupled bosses** (several boss entities that hand one fight and one bar between them), which
the Echoes and the Hundredcar's cut trains could use too.

**GameTests:** each coupling springs only by its own condition; a locked reins caps the lunge at 80% of reach, so the
bedplate cannot spring; with the perch out the worm takes the warmest thing, not the mark; a cold coupling does not
spring; the director never lets two wind-ups overlap; the split hands the bar's remaining health to the three in
equal shares; an engine kept out of the recouple never joins phase 3, and the heart's multiplier counts the missing
thirds; all three kept out leaves the last engine alone.

## Open questions

Defaults applied (recorded in `docs/progression/DESIGN-CALLS.md` § "The Concord Engine" and § "The Concord Engine
re-planned for the new trio"), Ian to confirm:

1. **Where it sits.** Default: an optional Act 9 capstone, open once all three engines have fallen in the world; it
   gates nothing. Other options: (b) the real rung 9 boss, with the three as its rung's first wave; (c) a Recurrence
   or Afterlight encounter only.
2. **What it opens.** Default: nothing beyond its drops. If it should open something, the obvious slot is a CelesTech
   or Act 10 Reach shortcut.
3. **The name.** *The Concord Engine, Threefold Colossus*, or Ian's own.
4. **Which coupling covers what** (new with the re-plan). Default: the table in § Attacks (the Harrier's marks steer
   the worm, the crane's reins check its reach, the worm carries the crane). The simpler alternative: no cover, each
   coupling springs by its verb in any order, as the old plan had it.
5. **Yoked engines or one grafted model** (new with the build). Default: the three engines stay their own entities
   and models, yoked by the Concord, whose own model is the coupling hardware (§ Model). The other option is the
   plan's first form: one model grafted from the three rigs with the engines' attacks borrowed onto one entity.
6. **Where the yard stands.** Default: one Muster Yard as a landmark in the Stormglass Erg's hangar row (the same
   placement as the Raising Yard, its own salt), not placed "between the three hangars": the landmark placement has
   no way to ask for the middle of three other structures.
7. **Dissonant's second Split.** The plan gives two recouples (45% and 20%) and no second Split. Default: the
   recoupled body splits again at 30% of the bar.
