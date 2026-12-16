# The Arc Tyrant

**Rung / act / level band:** a Reach boss, between rungs 9 and 10 (Act 10, the Stormwire), monster level 90 in the
85-95 band. **Fight:** 5-8 minutes (target 6.5 for four on-band players), 3 phases. **Status:** new.
**Signature verb:** earth its landing. When it commits to a jump, the stepped leader shows which spire it is riding
to, and you throw that spire's breaker before the stroke lands, so it lands on earth and drains.

What the verb is not: the Gale Orrery's lightning is a marked spot on the ground that a bolt hits (dodge the circle).
The Arc Tyrant never strikes a spot from the sky. All its current runs along conductors you can see (spires, the
floor busbars, water, players), and the fight is about changing the circuit, not leaving a circle. The Ender Dragon is
winched down by a sustained crank, and the Slag Regent's dampers are a tug of war. This is one switch, thrown in a
window of 30 to 40 ticks, after the boss has committed and before it arrives.

## Who it is

The star that carried current fell through the world and out the other side, and current cannot rest. It made the
Stormwire so it would always have somewhere to go: copper spires a hundred blocks tall, struck a thousand times a
day. The old order built the Switchhouse to meter it. It sat in their meter house and called itself king, because in
the Stormwire everything that runs, runs through it. It fears one thing, the earth, which takes current and gives
nothing back. The Key of Current is the fuse in its crown.

## Summon and arena

**Where.** The Ring Main is the open roof of the Strikefields' keeper's hall under the Reach's permanent storm (no
citadel shield or mid-boss; cut under the lean Reach redraft, #2286 / #3303).

**Call.** Fit a Fulgurium fuse plate into the Master Switch at the throne spire's base and hold use for 40 ticks to
close it (a knife switch, heavy `breaker_throw` clack). Arrival takes 120 ticks, and the boss can't be hurt while it
happens. A real bolt hits the throne spire, then the ten coil rings light from the bottom up, one every 10 ticks.
The Tyrant pulls itself out of the arc at the top, the six outer spire caps flash in turn, and the boss bar fills.

**The arena** (a disc of radius 30, all distances from the throne spire's centre):

| Feature | Where | Size | Role |
| --- | --- | --- | --- |
| Throne spire | centre | 3×3 column, 48 tall, ten glowing coil rings at 8, 12, ... 44 | Its seat; the Crown Charge |
| Outer spires A-F | radius 24, bearings 0°, 60°, ... 300° | 3×3 column, 24 tall, 5×5 terminal cap | Its perches |
| Breaker stands | radius 18 on each spire's radial, 4 blocks clockwise of it | 2×2 dry platform, 1 high, a knife switch and a lamp post | You throw them |
| Causeways | from the centre plate to each stand | 1 wide, dry | A dry route to every stand |
| Spokes | each spire's radial, radius 3 to 23 | 1-wide copper busbars set flush in the floor | Live walls from phase 2 |
| Charged Flats pools | the six wedges between spokes, radius 8 to 21 | 1 deep, three 2×2 raised copper islands each | Live Water |
| Centre plate / outer walk | radius 0-8 / radius 25-30 | dry charged copper | Always-safe ground |
| Parapet | radius 30 | 3 high, unbreakable | The edge |

**Current runs only on the wheel.** Every arc in the fight travels along a ring chord between adjacent spires or
along a spoke between a spire and the throne. A jump to a spire that isn't adjacent goes spire to throne to spire, two
strokes along two spokes. Players can learn the whole map of where current can ever be.

**The breakers.** Use a stand's knife switch (a 10-tick throw, `breaker_throw`) and its spire is grounded: the cap's
lamps go from blue-white to dull copper and its earth strap glows orange. A breaker springs back to live after 100
ticks. Its ratchet clicks five times in the last 25 ticks (`breaker_return`). The Tyrant only picks live spires when a
leader starts. A spire grounded at the moment the return stroke lands earths it.

**Wiring (the Reach's own verb, for groups who prepare).** Before the call, a group can lay Fulgurium wire (the
wiring's top tier) between the terminals of two stands. Each stand has one terminal, so stands link in pairs at most.
A linked pair throws and springs back together. Wire laid before the call is exempt from the placed-block rule. A
Busbar Lash lane or a Landfall that crosses a wire burns it through, and sparks run along it for 20 ticks first.

**Arena rule and anti-cheese.**
- **Leash.** The Tyrant can only stand on the seven spires or ride between them, so it never leaves radius 24. A player
  past radius 34, or more than 30 blocks above the floor, is out of the fight. If no player is in for 200 ticks, the
  Tyrant returns to the throne and heals to the top of its current phase.
- **Placed blocks** inside radius 30 charge up: they crackle for 60 ticks, then pop and drop as items. You can't build
  pillars, walls or bridges over pools.
- **Digging.** The floor is three layers of charged copper plate, unbreakable while the fight runs.
- **Flying.** Exile Tinkers wings work. A player within 4 blocks of its perch gets **Side Flash**: 20 ticks of
  its claws opening toward them with a dry buzz, then 25% and a 6-block push away. Wings are a skill route to extra
  hits, not a way around the fight.
- **Falls.** Fall damage inside the arena is capped at 30% (the copper net under the roof catches you).
- **Hollow** seals the parapet. Arcs run along its top, and touching it does 20% and pushes you back in.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The floor is charged copper and placed
blocks pop (the rule above); only a Busbar Lash or a Landfall burns wire, as Wiring says. **At rest** it conducts a
storm over the throne spire, arcs crawling up its coil rings. **In the fight** lamps and torches players set within 8
of its perch flicker before each strike. The spire caps and the breaker lamps never flicker; they keep showing live or
grounded.

## Model

**Silhouette:** a gaunt crowned conductor: a toroid crown over a stacked porcelain-insulator neck, a copper coil for a
chest, long flat busbar arms ending in spark-gap claws, and no legs. Below the waist an arc tail tapers down and clasps
the spire cap. About 7.5 blocks tall perched (120 px), rendered at scale 1.
Each claw's prong has a knuckle half way down (`*_hook_*`, 2026-12-16): the outer halves hook in as the prongs open.

**Part tree** (w×h×d in pixels; pivots y down from the root at the tail tip, as vanilla does):

| Part | Parent | Boxes (px) | Pivot |
| --- | --- | --- | --- |
| `tail_3` | root | 4×18×4 arc (glow only) | (0, 0, 0) tip |
| `tail_2` | tail_3 | 6×20×6 arc (glow only) | (0, −18, 0) |
| `tail_1` | tail_2 | 8×20×8 arc (glow); 12×3×12 copper collar at its top | (0, −20, 0) |
| `skirt` | tail_1 | 18×4×14 bell terminal; 14×2×10 lip under it | (0, −20, 0) waist |
| `chest` | skirt | 22×26×14 coil core; five winding ridges 24×2×16 every 5 px | (0, −6, 0) |
| `yoke` | chest | 40×4×6 shoulder busbar | (0, −26, 0) |
| `neck` | chest | 4×12×4 rod; insulator skirts 10×2×10 at 2, 6 and 10 px up | (0, −28, 0) |
| `head` | neck | 10×10×10 capacitor can; eye slit 6×1×1 (glow); spark-gap jaw 8×2×2 | (0, −12, 0) |
| `crown` | head | posts 2×6×2 ×4; ring of 8 segments 10×4×4 at radius 12, octagon | (0, −10, 0) |
| `left_arm` / `right_arm` | yoke | busbar 8×32×4; shoulder insulator 8×6×8 | (±20, 0, 0) |
| `*_forearm` | arm | busbar 6×28×4; elbow insulator 8×4×8 | (0, 32, 0) elbow |
| `*_claw` | forearm | palm 8×4×6; prongs 2×14×2 ×2, 6 px apart; tip balls 3×3×3 (glow) | (0, 28, 0) wrist |

At rest the arms hang beside the tail, inside the body's hitbox. They swing out only in the lash and recoil, and those
hits come from the drawn floor shapes, not from the arms. **Crown mask:** a synced 8-bit `CROWN` mask hides crown
segments (the Tolling Ring's `bellShown` pattern). It loses one segment each time it is earthed in phase 3, so the
group can see how close the Crown Charge is to failing for good on its death.

**Texture:** 256×128 Box UV and a 256×128 glow sheet. **Palette (the Stormwire's storm blue):** bright copper
#C8743A, dark copper #6B3A1E, verdigris #4F9C8A, brown-glaze porcelain #7A4B2A with white-glaze bands #E7E9E4, storm
slate #2B3A55. **Glow layer:** the tail, the eye slit, the claw tips and the lit crown segments, all in Resonance
blue-white #CFE3FF (its current is Resonance). Earthed, the glow sheet's alpha drops to 25%.

**One entity, not multipart.** It is either 24 blocks up on a cap, where only ranged reaches it, or slumped at a
spire's foot. Per-pose dimensions cover both: perched 3.0×7.5 blocks, earthed 3.0×4.0 (the tail folds flat along the
floor and the chest drops to 1-2.6 blocks up, in sword reach). `refreshDimensions` runs on each state change.

```
          _[]_[]_[]_          <- crown ring (glow when charging)
             [==]             <- capacitor head, eye slit
             _||_             <- insulator neck
       ====[======]====       <- yoke
      ||   |~~~~~~|   ||      <- coil chest, busbar arms
      ||   |~~~~~~|   ||
      ||    \____/    ||      <- bell skirt
      ><      ||      ><      <- spark-gap claws
              ||              <- arc tail (glow)
              \/  on the spire cap
```

## Animations

Entity events from 70 on (`Keys` builders); synced data: `PHASE`, `STATE` (perched, leading, riding, earthed,
crowning, falling), `PERCH` (0-5 outer, 6 throne), `LEADER` (target spire bitmask), `CROWN` (8-bit),
`RINGS` (0-10), `HUNTED` (entity id).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle (perched) | STATE perched | 40 loop | Tail segments sway ±6°, out of phase; crown turns 2° a tick; claws open and close 4° |
| leader | event 70 | 40 / 35 / 30 | Torso leans 15° toward the target; both arms reach toward it, claws spread 20°; crown spins ×3 |
| ride | STATE riding | 6 | Model hidden; the arc line carries it (synced seed, so every client draws the same path) |
| landfall | event 71 | 20 | Lands crouched, arms slam onto the cap, tail lashes 30° |
| earthed_fall | event 72 | 20 | Arms clamp the spire, the tail folds flat 90°, the torso slumps 30° forward; the glow dims |
| earthed_idle | STATE earthed | 30 loop | Arms jerk 5° every 6 ticks, sparks drain into the floor |
| swat | event 73 | 15 + 6 | One claw draws back 70° with sparks between its prongs, then slams forward |
| recoil | event 74 | 20 + 5 | Crown segments relight one by one; arms fling out 80°; the tail snaps straight |
| lash | event 75 | 25 + 10 | One, two or three arm strokes rise overhead, claws together, then fling down and forward |
| trip | event 76 | 30 | One claw points at a breaker stand; a thin arc crawls toward it |
| charged_air | event 77 | 40 | Arms spread wide, every claw tip sparking |
| crown_charge | STATE crowning + RINGS | 400 | Both hands grip the crown overhead; the crown spins faster with each lit ring |
| grand_fall | event 78 | 60 | Flails, crown tilts, tail whips; the server drops it 48 blocks in 40 ticks; slams on landing |
| ground_fault | event 79 | 20 | Dissonant: the tail folds flat and the body hugs the floor, arms forward like a runner |
| death | event 80 | 80 | Crown segments drop one by one, arcs gutter out, it slumps, the tail fades |

## Attacks

Damage is a share of an on-band player's health (Exile Core's per-limb health, summed). **Hit grace:** after any
boss hit a player is immune to boss damage for 10 ticks (20 after a knockback). No single hit is above 40%.

**The hunted.** It hunts the player who dealt it the most damage in the last 200 ticks (ties go to the nearest). A
copper-green crackle crown floats over that player's head, and they hear a private `hunted` buzz when it moves to
them. **The jump rule** never changes: it jumps to the live spire nearest the hunted player, never the one it is on.

**Ride the Arc (every phase).** Tell: the **stepped leader**, a faint crooked blue-white line that grows along the
wheel from its cap to the target cap over the leader time, with `leader_hiss` ticking at each step. The target cap
hums, and its stand's lamp blinks. Once the leader starts, the target is fixed. Effect: the return stroke, a 6-tick
blinding arc along the path, and it arrives. **If the target is grounded at the stroke:** it is **earthed**. It
slides down the spire in 20 ticks and lies clamped at the spire's foot, taking ×1.5 damage. Its Live Water stops,
and the breaker stays held until it breaks free. **If the target is live:** **Landfall**, a discharge from the cap down
the spire into a ring of radius 4 around the spire's foot (its base coils glow through the whole leader), 25%.
**Backfeed:** if, at the moment a leader would start, no live spire is left to jump to, it doesn't jump. Instead every
thrown stand sparks for 25 ticks with a rising whine, then anyone within 2 blocks of a thrown stand takes 25%, and the
breakers kick back to live. Grounding everything is punished, never rewarded.

**Earthed (every phase).** It can only swat and break free.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Spark Swat (every 40 ticks) | Claw draws back, sparks between prongs, `swat_crack`; 15 | A 90° cone 4 deep in front; it turns only 3° a tick | Hit it from the sides and back | 20% |
| Recoil (at the end) | Crown relights segment by segment, `recoil_whine` rises; 20 | Pulse of radius 5, 5-block knockback; it rides back up its own spire | Step out to 5 | 15% |

### Phase 1: the Spire Forest (100% to 70%, about 2 minutes)

It jumps every 240 ticks (leader 40), and earthing pauses the count. Earthed lasts 160 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Ride the Arc / Landfall | Stepped leader to the target cap; base coils glow; 40 | Earthed, or a Landfall ring of radius 4 | A lineman at the target's stand throws it; nobody stands at that spire's foot | 25% (Landfall) |
| Busbar Lash (every 100 ticks) | Arm raised; a lane 2 wide and 18 long drawn in green-blue sparks on the floor from its spire's foot toward the hunted player, `busbar_hum`; 25 | An arc runs the lane in 6 ticks | Step sideways out of the lane | 20% |
| Live Water (every 300 ticks) | The pool in front of its spire glows faint and ripples outward, `water_fizz`; 30 | That pool is live for 60 ticks | Get onto an island, a causeway or dry plate; a Grounding band halves it | 8% a second in the water |

**Transition at 70%: the Ring Main closes (100 ticks, can't be hurt).** It rides to the throne top, and six arcs run
from the throne to every cap at once. Then they run down the six spires into the floor, and the spokes light one by
one, with a `spoke_rise` note for each. Two stay live. If the Tyrant is earthed at 70%, the scene waits for its recoil.

### Phase 2: the Ring Main (70% to 35%, about 2.25 minutes)

It jumps every 200 ticks (leader 35). Earthed lasts 140 ticks. **Arena change:** two opposite spokes are live at a
time, as walls of arcs 2 high. Touching one does 20% and throws you back the way you came. The pair moves on every
200 ticks, and the next pair brightens 40 ticks before. Each live pair splits the floor into two halves of three
stands each. You go around a live spoke, by the centre gap (radius 2-3) or the outer walk, never through it.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Ride the Arc: the Sag | The leader is drawn low, 2 blocks over the floor along its chord or spoke; 35 | The return stroke sags along that line, a lane 2 wide | Be off the leader's line; no stand is ever under one (its centre is 3.2+ blocks from every line) | 30% |
| Landfall and motes | Base coils glow; 35 | Landfall as before, plus 2 Arc Motes from the cap | Earth it, and there are no motes | 25% |
| Twin Lash (every 100 ticks) | Both arms raised; two lanes at ±20°, `busbar_hum` ×2; 25 | Two arcs run their lanes | Stand in the V between them or outside it | 20% |
| Live Water (every 260 ticks) | As phase 1; 30 | One pool, and a live spoke next to it doubles it | Islands and causeways | 8% a second |
| Live Spokes | The next pair brightens, `spoke_rise`; 40 | Two walls move | Route around them | 20% on contact |

**Transition at 35%: the first Crown Charge** (see "The memorable moment").

### Phase 3: the Crown (35% to 0, about 2.25 minutes)

It jumps every 180 ticks. Earthed lasts 120 ticks, and each earthing costs it one crown segment.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Forked Leader | Two leaders grow at once to the two live spires nearest the hunted player; 30 | It lands on whichever is live. It is earthed only if both are grounded at the stroke | Two linemen, two stands (18 or more blocks apart); or a wired pair | 25% Landfall each live cap, Sag 30% |
| Charged Air (every 240 ticks) | Each charged player crackles with sparks, a rising buzz on them; 40 | An arc jumps between every two charged players within 6 blocks | Spread to 6+ blocks; a Grounding band means you never charge | 15% a link, at most 30% |
| Fan Lash (every 100 ticks) | Three lanes at −25°, 0, +25° drawn; 25 | Three arcs | The gaps are 2.5 blocks wide at 8 out | 20% |
| Live Water (every 240 ticks) | Two opposite pools glow; 30 | Two pools live for 60 ticks | Causeways and islands | 8% a second |
| Crown Charge (every 1,200 ticks) | The throne's rings light one per 40 ticks | See the memorable moment | Latch all six breakers | 40% if it fails |

Live spokes keep moving (every 160 ticks). **During a Crown Charge every spoke and pool goes dead**, because it pulls
all current up into the throne. The set piece is the race, not the dodging.

## The memorable moment

**The Crown Charge, first at 35%.** It climbs the throne and grips its own crown. The sky goes black, the spokes and
pools go dark, and the throne's ten coil rings start to light, one every 40 ticks, each on a rising note
(`crown_ring`, ten steps of a scale). Every breaker **latches** while the charge runs: once thrown, it stays grounded.
The group runs the circle. Six stands at radius 18 are about 19 blocks apart, roughly 65 ticks of sprinting between
neighbours. Four players can latch six in about 200 ticks if they split the ring, and a wired pair counts as one
throw. **The Trip:** at 100, 200 and 300 ticks it points a claw at one latched stand. That stand's handle glows white
and crackles for 30 ticks, then the Trip kicks it back to live and does 20% and a 3-block knockback to anyone on it.
Someone has to go back and throw it again. From 360 ticks on, it does no more trips.

**If all six are latched when the tenth ring lights: the Grand Earthing.** The whole charge goes to ground through
six spires at once, six pillars of white light and six booms (`grand_earth`), then silence. The Tyrant falls the full
48 blocks down the throne and lies earthed at its foot for 300 ticks, taking ×2 damage. The throne stays standing,
but its coil rings and crown and all six spire caps go dark: the whole Ring Main is dead and quiet while it lies there,
and they relight from the bottom up as it rises.

**If they fail: the Crown Discharge.** At the tenth ring everything live discharges: every spire's foot, every pool,
every spoke. Everyone who isn't standing on a latched stand takes 40%. It is survivable at full health, and every
latched stand is a safe square, so a half-done charge still saves half the group. The Tyrant doesn't fall, and it
tries again after 900 ticks instead of 1,200.

**How it's built:** a `CrownCharge` timer on the entity, synced as `RINGS`. The breakers' latch is a state on the
`CircuitSwitch` block entity. The Tyrant's fall is a scripted 40-tick drop down the throne's axis, and the dark arena is
a lit/unlit block state on the coil rings and caps, so it is the same every time and the GameTest can check it.

## Difficulty and fairness

**First attempt (four players, on band).** Groups usually die in phase 2 or at the first Crown Charge. The common
deaths: the lineman runs to the spire's foot instead of its stand and eats Landfall. Someone sprints to a stand across
a Sag line. A clumped group at one stand dies to Charged Air while a Trip kicks them off. The first Crown Charge fails
because two players went the same way round. Each of these has a tell of 25-40 ticks and a fixed rule.

**Mastery.** A skilled group calls the hunted player's position, so the lineman is already near the right stand
before the leader starts. It pre-grounds two or three spires to funnel the jump onto a stand it has covered, without
grounding all of them (Backfeed). It wires two pairs before the call, so the Crown Charge takes four throws, and it
splits the ring two and two. It earths three jumps out of four, against about one in three on a first try. Earthed
time is about 55% of its damage, so a skilled group finishes near 5 minutes and a scraping win near 8.

**Why deaths read as yours.** The jump rule never changes, and the leader always draws the exact path and target. A
stand is never inside Landfall (its centre is 7.2 blocks from the spire's, against a ring of radius 4) or under any line
on the wheel (its centre is 3.2 or more blocks from every line, against a lane 2 wide).
Every hazard runs on conductors drawn on the map. Nothing comes from off screen without its sound, and the leader's
hiss and the trip's crackle are positional.

**The melee and ranged split.** Ranged hits it on its perch, and melee hits it earthed, kills motes and throws
breakers. Neither role has an attack aimed only at it.

**Hardest combination (phase 3):** a Forked Leader while Charged Air ticks, a pair of live spokes and a Fan Lash.
**Way out:** the fork's two stands are 18 or more blocks apart, so the two linemen are never inside Charged Air's 6
blocks of each other. The forked targets are always two spires whose stands are on the same side of both live spokes
as a causeway from the centre plate (the scheduler picks pairs that pass this check). Fan Lash lanes start at its own
spire's foot, and every stand's causeway stays out of them by at least one lane gap. The `WayOut` GameTest checks
every case.

## Adds

**Arc Motes** (phase 2 on, two per live Landfall). Ball lightning 0.75 blocks across: a 6×6×6 px core box inside a
10×10×10 glow shell, a 32×32 sheet, `mote_hum`. They drift toward the nearest player at 0.12 blocks a tick, and at
0.25 over water or a live spoke. One hit pops one. Touching you does 15% and pops it. Walking one into a thrown stand
grounds it. Cap: 2 / 4 / 6 for one / four / eight players. An earthed jump spawns none, so the adds punish misses
only.

## Resonance modes

**Dissonant: Ground Fault, at 12%.** Phase 3 forks to three spires instead of two, and the Crown Charge trips at 80,
160, 240 and 320 ticks. At 12% it comes down the throne and runs the floor as a ground arc, at 0.5 blocks a tick along
the spokes. The spoke it will take next glows bright for 25 ticks (`spoke_rise`, pitched up). It runs out to a spire's
foot and back to the hub. If that spire is grounded when it arrives, it is earthed for 100 ticks. If not, Landfall.
Earth it three times to finish it. **Dissonant-only Tinkers modifier: Return Stroke** (an armor modifier). The next
hit you land within 60 ticks of taking electric damage adds that damage back, up to 20% of your max health.

**Hollow: earth it and it hunts you.** The player who threw the breaker that earthed it becomes the hunted for the
next 400 ticks, over the damage rule, so its next jump and lash come their way. A group with one dedicated lineman
gets that lineman killed. Rotate linemen, and let the last one move off after each earthing. The parapet seals.

## Drops

| Drop | First kill | Repeat kill |
| --- | --- | --- |
| Key of Current (for the Stellar Cannon) | 1 per world | none |
| Fulgurium ingots: Tinkers head, binding and armor metal. Its one role is **lossless**: energy-weapon modifiers on it spend no FE on a miss, and its charge never drains while carried | 8 | 3 |
| Tyrant's coil (trophy gun lock, Ranged): a gun charged under lightning or at a spire fires a beam that jumps along metal | 1 | by the shared trophy rule |
| Apotheosis gems | 1 ancient, 1 mythic | 1 mythic |
| Diamond beads | 20 | 12-16 |
| Stormwire fuses (the Reach's token) | 4 | 2 |
| Return Stroke modifier | Dissonant only | Dissonant only |

## Sound

`arc_tyrant.ambient` (a 60 Hz mains hum under a coil buzz), `.leader_hiss` (dry ticking crackle, one per step),
`.return_stroke` (a whip crack into close thunder), `.landfall` (a splash of static and a deep thud), `.earthed`
(a falling zap that ends in a heavy breaker-trip clunk), `breaker_throw` (knife switch clack), `breaker_return`
(five spring ratchet clicks), `.busbar_hum` (a rising transformer whine), `.lash` (a tearing crack along the floor),
`.water_fizz` (hiss and pops), `.swat_crack`, `.recoil_whine`, `.spoke_rise` (a struck busbar's ring),
`.crown_ring` (ten rising tones), `.trip` (a sizzle and a pop), `.grand_earth` (six booms, then a second of silence),
`.charged_air` (a buzz that sits on each player), `.mote_hum`, `.hunted` (private, a short buzz in the ear),
`.side_flash`, `.death` (the mains hum winding down to nothing over 80 ticks).

## Build plan

**Classes** (Exile Frontier, `boss/arc_tyrant/`; each under 600 lines):
- `ArcTyrantEntity`: phases and `STATE` as synced data, the jump scheduler and hunted rule, earthing, transitions,
  drops, Resonance hooks, per-pose dimensions.
- `ArcTyrantAttacks`: lash, Live Water, Charged Air, Swat, Recoil, Side Flash, as `Telegraph` records.
- `SpireWheel`: the arena's graph (seven nodes, six ring edges, six spokes), path for a jump, the Sag lane, Live
  Spokes rotation, the pool sectors, and the way-out check the scheduler uses for forks and lashes.
- `CrownCharge`: rings, trips, latch, the Grand Earthing (the Tyrant's fall, the arena going dark), and the failed
  Discharge.
- `SpireBreakerBlock` and its block entity (a `CircuitSwitch`), `MasterSwitchBlock`, `ArcMoteEntity`.
- Client: `ArcTyrantModel`, `ArcTyrantAnimations`, `ArcMoteModel`, renderers with glow layers, and `ArcLine`
  particles drawn from a synced seed so every client sees the same crooked leader.

**Data:** loot tables (first kill and repeat), `sounds.json` and OGGs, lang, the bestiary entry, the Ring Main as
structure NBT in the Switchhouse, Exile Tinkers definitions for Fulgurium (lossless) and Return Stroke, the
Capacitor's Plate, and a `bosses.csv` ledger row.

**Reused:** `Resonance` (modes, `bossFell`), the built leash and heal-at-home pattern, the timed-hazard lists (Slag
Regent's `Wave`, the Orrery's `Strike`), the Tolling Ring's shown-part mask for the crown, `Keys`, `FoundryData`
flags, `Sky` to hold the storm, Exile Core's Adrenaline, per-limb health and the Grounding band. The pack's wiring
supplies the Fulgurium wire.

**Shared boss primitives** (so this class stays thin):
- `FrontierBoss` base (synced phase, bar, flags, thresholds) and `BossArena` (leash, placed-block crumble, the
  unbreakable floor, the fall cap, the Hollow seal), as the other plans name them.
- `Telegraph` with `GroundMarks` (lane, ring, cone, line) and `BossHitGrace`.
- `PerchGraph`: nodes and edges a boss travels along (the Matriarch's `RailGraph` is the same thing; merge them).
- `CircuitSwitch`: a player-thrown switch block with a throw time, spring-back, latch, linking and a boss-readable
  state. The Capacitor's mats, the Slag Regent's dampers and the Reach machines can share it.
- `HuntTarget`: a damage-recency target with a visible mark and a Hollow override.
- `PoseDimensions`: entity size by synced state.
- `WayOut`: given hazard shapes and walk budgets, prove every player has a reachable safe cell (the Escapement's
  `SafeCell`; merge them).

**Riskiest unknown first (spike).** Before the fight code, check that a particle arc 40-50 blocks from the camera
reads clearly at GUI scale 3 under the default shader and in the storm's rain, and that a 35-tick leader is legible
from across the arena. Fallback: draw the leader as a thin emissive box-strip entity instead of particles.

**GameTests:**
1. A breaker thrown during the leader earths it. One thrown before the leader starts removes that spire from targeting.
2. With every other spire grounded at leader start: Backfeed, and the breakers return to live.
3. Geometry: every stand's centre is 3.2 or more blocks from every wheel line and outside every Landfall ring.
4. `WayOut` over 500 seeded phase-3 states (forks, spokes, pools, lashes): every player reaches a safe cell, and both
   fork stands are reachable.
5. Crown Charge: six latched at ring 10 gives the Tyrant's fall, ×2 for 300 ticks and a dark arena that
   relights; five gives the Discharge to everyone off the stands; a trip unlatches its stand and its wired partner.
6. Hit grace: Sag and lash on one tick deal one hit.
7. Thresholds at 70% and 35% (and 12% in Dissonant) fire once, after any earthing in progress ends.
8. Leash: with no player in for 200 ticks it returns to the throne and heals to the top of its phase.
9. Placed blocks crumble at 60 ticks; wire laid before the call survives.
10. Hollow: the earthing lineman becomes the hunted; Standard keeps the damage rule.
11. Drops: the first kill gives the key, a repeat kill doesn't.

**Bestiary page:** name and sketch; "the Stormwire, the Switchhouse roof, level 90"; drops; "weak to the earth";
lore line: "It cannot stand still, and it cannot stand on the ground."

**Scaling.** Health ×(1 + 0.75 × (players − 1)). A first guess for four is about 18,500: the built Slag Regent's 1,400,
×8.3 for the level gap (1.045^48), ×1.6 for the longer fight. Tuned in playtest. **Solo:** no forks, the Crown Charge
runs 800 ticks with trips every 200, Charged Air is off, motes are capped at 2. **Duo:** the charge runs 600 ticks.
**Eight:** charge 400 ticks with trips every 60, Forked Leaders fork to two pairs, and the lashes add a fourth lane.
Tell lengths are the same for every group size.

**Built, slice 2 part 1 (#3146, not compiled).** It now follows the phase: jumps every 240, 200, then 180 ticks, and
earthed 160, 140, then 120. The lash is one lane, then the Twin Lash (±20°), then the Fan Lash (−25°, 0, +25°). From
phase 2 a jump between two spires sags along their chord (a lane 2 wide, 30%), and a missed earthing throws two Arc
Motes (`ArcMote`, capped 2/4/6). In phase 3 Charged Air (`TyrantCharge`) arcs between charged players within 6 blocks.

**Built, slice 2 part 2 (#3146, not compiled).** The rest of the fight but its wiring and its modes:

- **The wheel** (`TyrantWheel`), laid about its centre when the fight starts and taken up when it ends. Six spires
  (lightning-rod columns under 3 × 3 copper caps) on the ring slice 1 set (radius 12, caps 24 up, not yet the plan's
  24), and the throne at the centre, 36 up. By each spire a **breaker stand**: a 2 × 2 copper platform 5.5 blocks in
  toward the centre and 3 clockwise of its spoke (3.2 blocks clear of every Sag chord), with a knife switch (a vanilla
  lever) and a lamp (a copper bulb, lit while live). Throwing the lever grounds the spire for 100 ticks (the throw is
  instant, not the plan's 10 ticks); the ratchet clicks five times in the last 25; it can't be pulled back by hand; it
  holds while the Tyrant lies earthed at that spire.
- **Earthing is the breaker now.** It picks only live spires as a leader starts, and a spire grounded as the stroke
  lands earths it. Slice 1's stand-in (a player at the spire's foot) holds only where a stand has no switch.
- **Sags run on the wheel:** along a neighbour's chord, or down one spoke to the throne and out along the other
  (slice 1 drew any chord). No stand is within 2 blocks of either.
- **Backfeed:** with every other spire grounded it does not jump; each thrown stand whines 25 ticks, then 25% within
  2 blocks of it, and the breakers kick live.
- **The Ring Main closes at 70%:** 100 ticks on the throne's top when nothing hurts it, the six spokes sounding one by
  one. From then two opposite spokes are live walls (20%, thrown back the way you came), moving on every 200 ticks
  (160 in phase 3), the next pair brightening 40 ticks before.
- **Live Water** every 300, 260, then 240 ticks: the wedge clockwise of its spire glows 30 ticks, then any water in
  it is live 60 ticks, 8% a second, doubled beside a live spoke in phase 2; two opposite wedges in phase 3. The wheel
  lays no pools: on a dry floor it only glows.
- **Forked Leader** (phase 3, leader 30; phase 2's is 35): two leaders to the two live spires nearest the hunted. It
  is earthed only if both are grounded; else it lands on the live one, with Landfall down each live one.
- **Each phase-3 earthing breaks a crown segment.**
- **The Crown Charge** (`TyrantCrown`), first at 35%, then every 1,200 ticks (900 after a failure): it sits the
  throne, the Ring Main goes dark, ten rings light 40 ticks apart, thrown breakers latch. Trips at 100, 200 and 300
  ticks (30 tell; 20% and 3 blocks to anyone on the stand; it goes live). All six grounded at the tenth ring: the
  **Grand Earthing**, 300 ticks at the throne's foot taking double. Otherwise the **Crown Discharge**, 40% to everyone
  not on a grounded stand.
- Sounds: every `entity.arc_tyrant.*` event the fight plays has a vanilla stand-in in `sounds.json`.
- GameTests: `ArcTyrantGameTest` (the stands' places against the chords and spokes, the spoke pairs, the wedges, the
  leader by phase, where a forked stroke lands, the crown's rings and its end).

**Built, the leftovers (#3453, not compiled).**

- **The pools are the Spire Forest's own (Ian, 2026-12-13, #3485).** The wheel no longer digs them: they are built
  once into the Strikefields hall's floor (`SpireForestPools`, the same cells, the Lineman's alcove kept dry), where
  the Master Switch calls the Tyrant, and stay. A Tyrant called onto any other floor fights on a dry wheel. The next
  bullet is the wheel as first built.
- **Pools, causeways and parapet** (`TyrantWheel`), laid with the wheel and taken up with it. Every radius is the
  plan's against this wheel's ring of 12 (the plan's is 24): each wedge's floor from radius 4.5 to 10.5 is dug one
  deep and flooded, but for the spokes' busbars, a dry causeway one wide from the centre plate to each stand, and
  three 2 × 2 islands a wedge; a copper parapet 3 high rings it at radius 15. A cell is dug only where the floor is a
  plain whole block and the pool about it holds its water, and the floor is put back as it was when the fight ends.
  Nothing the wheel laid can be dug out by a player while it stands (`TyrantGuard`).
- **Wiring in pairs** (`FulguriumWireBlock`, `exile_frontier:fulgurium_wire`, three Fulgurium ingots for twelve): a
  run laid on the floor before the call from beside one stand to beside another links the two when the wheel goes up.
  A stand has one terminal, so stands pair at most. A linked pair throws, springs back and trips as one. A Busbar Lash
  lane or a Landfall across the run sparks it 20 ticks and burns it through at the cells it crossed. Laid before
  the call, it is never noted by the placed-block rule (below); laid once the wheel is up, it pops like any block.
- **The black sky** (`TyrantSky`, `client/TyrantSkyClient`): through a Crown Charge the players in the fight are sent
  a full storm of their own and the fog fades to black; both come back when the charge ends.
- **The Grounding band** (`exile_tinkers:grounding_band`, an armour modifier: four Fulgurium ingots and a chain, one
  upgrade slot; dearer by Ian's answer of 2026-12-13, #3485: five inputs, so it is fitted at the Tinker's Anvil). It answers Exile Core's `Grounding`: Live Water does half, Charged Air never charges the wearer (no
  link to them or through them), and a Strikefields sky strike fizzles. Its icon is the lead lining's until it has
  its own.
- **Dissonant**: phase 3 forks to three spires; the Crown Charge trips at 80, 160, 240 and 320; at 12% the **Ground
  Fault** (`TyrantFault`): it comes down the throne and runs a spoke at 0.5 blocks a tick, the spoke glowing 25 ticks
  first, out to the spire's foot. Grounded as it arrives, it lies earthed 100 ticks; live, Landfall, and it runs
  back. It cannot be hurt while it runs, keeps its last point of health while earthed, and the third earthing
  finishes it (the kill is the lineman's). Touching the arc as it runs is a live spoke's 20%.
- **Hollow**: the player nearest a breaker as it is thrown is its lineman; when that breaker earths the Tyrant they
  are hunted for 400 ticks over the damage rule. The parapet is sealed: arcs run its top, and coming within 1.2 blocks
  of it takes 20% and throws you back in.
- Sounds: the new events have vanilla stand-ins. GameTests: the pools against every spoke, causeway, stand and
  island; wire pairing; the modes' forks, Trips, Ground Fault and hunted lineman.

**Built, the last leftovers (#3459, not compiled).**

- **The Master Switch and the fuse plate** (`MasterSwitchBlock`, `FusePlateItem`, `TyrantRegistry`). The plate is two
  Fulgurium ingots over two copper. Hold use with it on the switch for 40 ticks (sparks jump the closing gap): the
  switch closes, a bolt that burns nothing hits the throne, and the Tyrant arrives on it in its reveal, the wheel
  centred on the throne's foot, which is the block behind the switch. One plate is spent a call; let go early and
  nothing is. The switch springs open once no Tyrant is within 64 blocks. It stands against the south face of the
  Strikefields hall's plinth (`ReachHalls.setMasterSwitch`); an older world gets it on its next visit.
  `/exile boss arc_tyrant` still calls it ahead of the caller.
- **The placed-block rule** (`TyrantPlaced`): a block a player places inside the parapet (this wheel's radius 15, the
  plan's 30) while the wheel stands crackles for 60 ticks, then pops and drops as an item (512 noted at most, kept
  with the Tyrant across a reload).
- **Return Stroke** (`exile_tinkers:return_stroke`, `ReturnStrokeModifier`), Dissonant's drop: on any armour piece,
  the next hit you land within 60 ticks of taking electric damage adds that damage back, up to a fifth of your full
  health. Electric is `#exile_core:resists/lightning`, which now holds the Tyrant's own arcs (all but its swat). The
  loot table pays its crystal on every Dissonant kill, as the drops table has it.

Art owed: the switch's and the plate's own sheets (vanilla stand-ins), the wire's and the breaker's own blocks and
models, the Grounding band's and Return Stroke's icons, and the real sounds.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Pre-grounding is allowed; Backfeed punishes grounding everything.
- Failed Crown Charge: 40% to anyone off a latched stand, and an earlier retry.
- Spires: 24-block perches, so melee waits for earthings.

The questions as the planning pass left them:

1. **Pre-grounding.** The plan lets a group throw breakers before a leader starts to funnel the jump, with Backfeed
   to punish grounding everything. That gives skilled groups a routing game. The other option: breakers lock until a
   leader starts, so the verb is pure reaction and the fight is simpler to read.
2. **A failed Crown Charge.** The plan does 40% to everyone off a latched stand and tries again sooner. The other
   options: a wipe (a hard check that makes the set piece mandatory), or no damage but it heals 5% (gentler, and
   slower to teach).
3. **Spire height and the melee share.** The plan puts perches 24 blocks up, so melee waits for earthings (about 55%
   of damage) and ranged chips in between. The other option: 12-block spires with a perch that melee with wings can
   reach, which is more even but makes Side Flash a constant tax on flyers.
