# The Siege Loom

> **Superseded (2026-12-03).** Ian found the old Act 9 trio flat and, by his cards, replaced it with a new one: this rung is now the Sapper Leviathan, [13-sapper-leviathan.md](13-sapper-leviathan.md). This plan and its model stay only until the Concord Engine is re-planned (#2074) and the old assets are retired (see the README roster).

**Rung / act / level band:** rung 9 (second wave, any order with the Cannon Walker and the Drill Abbot) / Act 9 /
monster level 80 (band 75 to 85). **Fight:** 4 minutes target (3 for a skilled group, 5 for a scraping win), 2 phases
(3 in Dissonant). **Status:** new (#563); model, skin and clips built (GeckoLib, 2026-12-03), no fight code yet.
**Signature verb:** edit its pattern: plug the holes in each punched card it hangs before the reader takes it up,
choosing what it weaves, and feed it a blank to jam it.
**Lever (a condition, #1130):** a hole is plugged when something fills it before the reader takes the card up; it
weaves only the holes left open. A player's hand is one road; a Create deployer aimed at the card, a summoned servant
told to use it, or a thrown blank (jam) are others. The card checks its holes, not who filled them.

Siblings: the Cannon Walker makes distance the danger (get under the guns); the Drill Abbot is baited into stone (bait
the bore). The Loom is the only boss that shows its next move as an object the group can change. Its walls and cells are
the threat; the card is the answer. It does not share the Splinter Matriarch's verb: nobody snaps the Loom's anchors.
Its wire walls are ordinary blocks that shears cut slowly, and the fight is won at the card.

## Who it is

The Siege Loom was built to close a breach before morning. We sent it to a broken wall with a crew of six and a crate
of cards. By first light the wall was cloth: wire woven six high, too fine to climb and too tight to cut in time. It wove
for the order through the Long Siege, and we buried it with its cards still loaded. The Second Starfall shook the
hangar awake. It has read the next card, and that card says the breach is wherever you are standing. Ledger margin:
"It only weaves what is punched. Plug the card."

## Summon and arena

- **Hangar.** The Loom Hangar is buried under the Stonewood Barrens (Outlands; the hangar row in the Act 9 plot). It
  stays sealed behind a Cast Lock until a hangar key cast from Resonant motes opens it (the Act 9 plot's rule).
  The Pilot, the Act 9 resident, is found in the hangar's crew room once the Loom falls.
- **Call.** A **pattern card**: a brass plate and a silicon processor pressed over four Resonant motes in a Create
  mechanical press. Brass is the precision-fittings metal and silicon the logic metal, per the ingredient roles. Set it
  in the card reader on the east beam and the Loom wakes. It reads your card (100 ticks, invulnerable): the card chain
  clacks, the warp sheet draws tight overhead, and the gantry rolls out of its bay.
- **Shape.** Coordinates use the hangar floor's centre: x runs along the length (east +), z across the width. The floor
  is 41 long (x −20 to +20) and 25 wide (z −12 to +12). Hangar plate walls rise 13 high. The **warp beam** is a roller in
  the east wall and the **cloth beam** a roller in the west wall. Two **runway rails** run along the tops of the long
  walls' inner ledges at y 6, and the gantry rides them.
- **The warp sheet.** Eleven glowing warp threads run the full length at y 6.5, at z −10, −8 … +10 (2 apart), from
  the warp beam to the cloth beam. Under each one is a permanent groove in the floor, so every thread's line can be
  read from the ground at all times. The sheet is the arena's ceiling. Anyone whose box goes above y 6.5 is caught in it:
  10% health per second, pulled down 1 block per second, and a loud bowed hum while it lasts. Walls are woven from the
  floor up to y 6, so nobody fits over a wall (0.5 blocks of clearance). Wings and jetpacks don't bypass the weave.
- **Arena rule (leash).** The Loom is rail-bound and cannot leave. If no player is inside the hangar box for 200
  ticks, it **rethreads**: every wall unravels, the gantry rolls to its bay, and it heals 1% of max health per second up
  to the health it had when its current phase began.
- **Digging and pillaring.** Hangar plate, the rails and the beams can't be broken while the boss bar is up (Boss
  arena primitive; a dull clank and a puff of dust, Exile Core's `Cue.no`). A player-placed block inside the box is
  wrapped in wire over 60 ticks: you can see the strands climb it, and a soft tick plays. At 60 the Loom pulls it out
  and drops it as an item. Towers and plugs don't survive, and nobody is surprised by it.
- **Wire walls.** Woven wire is a pane-model block with blast resistance 1200, so explosions do nothing to it. Shears
  break a block in 6 ticks, an edged Tinkers tool in 16, fire in 40 (burning spreads 1 block per 20 ticks). Walls
  loosen and unravel by themselves 400 ticks after they are woven (their glow fades over the last 40). They block
  players and player projectiles alike; the Loom's own attacks ignore them.
- **Hollow mode** shuts the hangar door with a woven wire curtain that can't be cut (#183's seal).
- **The Recurrence.** Called by the boss rush, the Loom raises its own frame as transient blocks around the run's
  arena: two runway walls 41 long and 7 high, the end beams and the warp sheet. It removes them afterwards. It needs a
  flat 43 × 27 footprint with 10 blocks clear above (see Build plan).

## Model

**Silhouette:** a bridge crane that is a loom. A long enamelled beam spans the hangar on two wheeled end trucks. A boxy
carriage hangs from its middle, with a heddle harness under it and a punched-card head on top. A full-width comb (the
reed) hangs off the beam's west face like a portcullis. **Size:** 25 blocks across (the beam), 8.5 blocks tall from
the harness's foot (y 3.0 at rest) to the card loop's crown (y 11.5 above the floor), and 2.5 blocks deep at the end
trucks. In the table, model x is the arena's width and model z its length (west is −z).

**Multipart, and why.** It is one `HierarchicalModel` drawn from one entity at the beam's centre, but its hurtboxes
are NeoForge `PartEntity`s. A single box 25 wide would make the empty air under the beam a hitbox, and it couldn't
tell the card's holes apart. The shuttle and the darning mites are their own entities, with their own models.

Part tree, in model pixels (16 per block). Pivots are given as offsets from the parent with y up and the root at
floor centre. The model class converts them to vanilla's y-down space; at scale 1, ground is 24.

| Part | Parent | Boxes (w × h × d px) | Pivot (x, y, z px) | Notes |
| --- | --- | --- | --- | --- |
| beam | root | 8 × (50 × 12 × 16), shared UV | (0, 128, 0) | segments at x −200 + 50i; y 8.0 to 8.75 blocks |
| truck_l / truck_r | beam | 40 × 32 × 16 cab; 2 wheels 12 × 12 × 4 | (∓192, −32, 0) | ride the runway at y 6; wheels spin with `ROLL` |
| shuttle_box_l / _r | truck | 24 × 20 × 20; lid 24 × 2 × 20; picker stick 4 × 4 × 28 | (±12, −12, 0) | lid hinges open, stick draws back |
| reed | beam | top bar 8 × (50 × 6 × 6); 25 teeth 2 × 26 × 2 at 16 px pitch; swords 6 × 40 × 6 at x ±184 | (0, −6, −20) | rest: teeth y 4.0 to 5.6; rotates on x for the beat |
| carriage | beam | housing 64 × 28 × 32 | (0, −28, 0) | slides on x with `CARRIAGE_Z`; housing y 6.25 to 8.0 |
| chute | carriage | 4 × 28 × 4 (×2) | (±50, 0, 24) | rails on the carriage's east side that the card rides down |
| card | carriage | plate 96 × 48 × 2; 11 thread holes (rows of 6 and 5, staggered like odd and even threads) and 15 cell holes (5 × 3), 8 × 8 × 2 each | (0, −28, 24) | 6 × 3 blocks, 1.5 blocks east of the harness; hangs y 1.5 to 4.5 when shown, stowed in the head otherwise |
| plug_n (×26) | card | 8 × 8 × 2 each | at its hole | brass slug; visible when that hole is plugged |
| harness | carriage | bars 72 × 6 × 8 (×2); uprights 4 × 40 × 4 (×2); 17 heddles 1 × 34 × 1 | (0, 0, 0) | hangs 52 px below the housing; foot at y 3.0 (in melee reach); lifts 52 px into the housing |
| chains | carriage | 4 × (2 × 40 × 2) | (±28, 0, ±12) | hidden in the housing, slide out for the drop |
| jacquard | carriage | head 48 × 32 × 28; 16 needles 1 × 12 × 1 | (0, 44, 0) | sits on the beam |
| card_drum | jacquard | axle 52 × 8 × 8; 6 drum faces 52 × 4 × 8 | (0, 36, 0) | turns one card per advance |
| card_loop | card_drum | 12 cards 44 × 1 × 12 | around the drum | the chain of coming cards |
| twin_carriage | beam | as carriage | `TWIN_Z` | hidden except in Dissonant phase 3 |

**Shuttle** (`LoomShuttleEntity`): body 32 × 20 × 16, two noses 6 × 16 × 12, two tips 2 × 8 × 8, so 48 px long
(3 × 1.25 × 1 blocks). Hitbox 3.0 × 1.25 × 1.0, flying at y 0.5 to 1.75. It sits higher than a jump clears, so you
step aside rather than jump. Glow strips 30 × 2 × 1 on each side. Texture 64 × 64.

**Texture:** 256 × 256 for the Loom (beam segments, reed bars and teeth share UVs), 64 × 64 for the shuttle, 32 × 32
for the mite. **Palette** (Acts 8 to 9: enamel white, chrome, deep-space violet): chipped white enamel over dark
engine-bronze where the enamel has flaked, chrome runway wheels and needles, a violet-black card chain with
brass-rimmed holes. **Glow layer** (Resonance blue-white only): punched card holes, the thread from each hole to its
target, heddle eyes, the shuttle's strips, the warp sheet, the floor grooves when lit, and woven wire's inner strands.

```
 front view, looking east along the hangar (z across)
                         [:::cards:::]
                         [ JACQUARD  ]
 =[truck]=================[ housing ]=================[truck]=  beam y 8.0-8.75, runway y 6
 ~~~~~~~~~~~~~~~~~~~~~~~~~[ harness ]~~~~~~~~~~~~~~~~~~~~~~~~~~  warp sheet y 6.5 (the ceiling)
 |||||||||||||||||||||||||[         ]|||||||||||||||||||||||||  reed teeth (west face) y 4.0-5.6
 |                        [ o o o o ]  <- card, 6 x 3, y 1.5-4.5 |
 |                        [  o o o  ]                            |
 ||_____:_____:_____:_____:_____:_____:_____:_____:_____:_____||  floor, grooves under each warp thread
 <---------------------------- 25 blocks ---------------------------->
```

**Built 2026-12-03** on the GeckoLib pipeline ([README § Building a boss's look](README.md#building-a-bosss-look-geckolib-2026-12-03)): the rig is `tools/textures/boss_drafts/siege_loom_rig.py`,
its clips, springs and effects `siege_loom_moves.py`; `bosses.py --only siege_loom` bakes them into Exile Frontier (`geo/entity/siege_loom.geo.json`, `animations/entity/siege_loom.animation.json`, `textures/entity/siege_loom.png` with its `_glowmask` and `_cracks`). It is one GeckoLib model rather than the
`HierarchicalModel` above, so the hurtbox parts can ride its bones (Monster Expansion's parts). The bones follow the
table with these changes. The beam is two girders (`girder_l` / `girder_r`), each hinged at its truck, so the death
sags the middle. The jacquard, the hoist `chain_0..3` and the `card` (`hole_0..25`, `plug_0..25`) ride a `trolley` on
the girder's top flange, and the `carriage` hangs under it. The reed has 21 dents. Clips: `idle`, `roll`, `pick_l` /
`pick_r` / `pick_both`, `beat`, `card_drop`, `card_read`, `shed`, `drop_box`, `misread`, `curtain`, `cast_off`,
`split`, `summon`, `death`. **The game's model still owes** (`SiegeLoomGeoModel`): each `hole_n` shown when `CARD`
has it punched and each `plug_n` when `PLUGGED` has it; the trolley slid on x by `CARRIAGE_Z`; `twin_trolley` hidden
until the split. The shuttle's and the darning mite's models are not built yet (#2075).

## Animations

Phase, carriage position, the card's holes and the harness state are synced data (`PHASE`, `CARRIAGE_Z`, `CARD` as a
26-bit mask, `PLUGGED` as a 26-bit mask, `HARNESS`, `ROLL`, `TWIN_Z`, `EXPOSED`). Every client draws the same card,
plugs and pose. Attacks start from entity events (Frontier's numbers from 70; ids are per entity type, so they can
repeat the Ring's and the Keeper's numbers).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | client loop | 40 | card loop ticks one card, heddles bob 1 px, reed sways 1° |
| roll | `ROLL` (speed) | loop | wheels spin, trucks rock ±1°, reed and harness lift clear (52 px) |
| pick | event 70 | 24 | one shuttle box's lid opens 90°, its picker stick draws back 60° and snaps |
| beat | event 71 | 30 + 16 | reed tilts back 35° on its swords, the beam dips 2 px, then swings forward 50° |
| card_drop | event 72 | 20 | card drum turns, card slides down the chute to hang |
| card_read | event 73 | 10 | card snaps up into the head, needles drop through it |
| shed | event 74 | 30 | harness lifts 8 px, chosen heddles rise; the thread drop itself is block and particle work |
| drop_box | event 75 | 24 + 4 + 40 + 20 | chains pay out, the carriage falls 48 px (harness foot to the floor), lies, winds up |
| misread | event 76 | 80 | needles jam half-down, the drum shudders ±10°, the carriage sags to the floor over 20 |
| curtain | event 77 | 100 | reed rises to the beam, both shuttle boxes open, the card loop runs fast |
| cast_off | `PHASE` 1 → 2 | 100 | card loop runs out (cards fall as particles), drum spins, a new violet loop clacks on |
| split | `PHASE` 2 → 3 | 60 | the twin carriage unlatches and slides off along the beam |
| death | vanilla 3, then held | 80 | needles fall out, the card loop slumps, the beam sags 6 px at centre, harness drops |

## Attacks

Damage is a share of an on-band player's health with on-band armour, the same in every mode. **Woven in** (pinned
between a moving wall and something solid) means held in place for at most 30 ticks, freed early by any hit on the
wall holding you. You then have 100 ticks of grace: you can't be woven in again or targeted by a Drop Box. Wire hits go
to Exile Core's body by limb (the shed to the legs, picks to the torso, the drop to head and torso), so the Healer's
limb wards matter here.

### Phase one: the weft (100% to 50%, about 2 minutes)

The gantry rolls along x between −14 and +17 at 0.08 blocks a tick, and stops to attack, never within 2 blocks of a
wall. A brake squeal plays 6 ticks before every stop, so a halt is always heard. Cards hang only while it is stopped.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Shuttle pass** | Brake squeal. One shuttle box's lid bangs open with a wooden clack you can place by ear, and its picker draws back. A line of blue-white sparks runs across the floor 1 block wide, 1.5 west of the beam. 24 ticks | The shuttle crosses the width in 10 ticks. A woven wall rises in its wake, floor to y 6, wall to wall, within 6 ticks. At most 4 walls stand at once, never two within 4 blocks of each other | Step off the spark line; you can't jump it. Choose your side first. Shears open a 1 × 2 door in 12 ticks | 25%, torso; knocked 1 block away from the beam |
| **Beat-up** | The reed tilts back with a ratchet, the brakes release with a clank, the wheels spin up, and the wall under the reed flashes along its length. 30 ticks | The gantry lurches 8 blocks west in 16 ticks, ramming that wall ahead of it. Players in its way are pushed, not hurt. A wall rammed into another wall or the cloth beam packs into **cloth**, a 2-block-thick layer that takes the floor away (at most 6 layers) | Be east of the flashing wall, or more than 8 blocks west with room behind you | Pinned: woven in, 15% |
| **Shed** (card) | A card drops down the chute (rattle) and hangs: a thread card, 5 or 6 holes punched. A fine glowing thread runs from each punched hole to its warp thread, and that thread's floor groove lights. Read in 60 ticks, then a 30-tick bowed hum as the threads sag | When the reader takes the card up, each still-punched thread snaps down onto its groove the whole length of the hangar. It stands as a 2-high wire fence for 100 ticks, then lifts back | Plug holes: one hit (melee or projectile) on a lit hole plugs it, its thread and groove go dark, and that thread won't fall. Or stand in a lane, not on a lit groove. Plug all of them and the Loom **misreads** | 20%, legs |
| **Drop box** | The carriage stops over a player, its chains pay out with a rattle, and its footprint (4 × 2 blocks + 0.25) shows on the floor in dust. 24 ticks | The carriage plunges to the floor, lies there for 40 ticks taking ×1.5 damage, then winds back up over 20 | Step out of the outline (2 blocks at most), then hit it | 30%, head and torso |

**Misread** (the jam): if the reader takes up a card with every hole plugged, the needles jam. A grinding stop, a
spring twang, and the carriage sags to the floor over 20 ticks (no damage) and lies there for 80 ticks taking ×1.5
damage. No attack starts while it is jammed. This is the reward the whole fight is built around.

**Cast off (50%, 100 ticks, invulnerable for the first 60).** The gantry runs to the east bay at 0.3 blocks a tick.
The card loop runs out and the cards come down like leaves. Every wall unravels in a wave from east to west, with a
cascade of descending zings. The cloth at the west end winds up onto the cloth beam and hangs from the ceiling as a
tapestry: the picture it was weaving, the old city wall. The floor comes back. A violet card loop clacks on, the warp
sheet glows brighter, and the boss bar's notches turn violet.

### Phase two: the siege pattern (50% to 0%, or to 25% in Dissonant; about 2 minutes)

The gantry is faster now (0.12 blocks a tick). The floor is read as a **cell grid** of 5 × 3 cells, each 8 × 8
(borders at x −12, −4, +4, +12 and z −4, +4). Faint lines in the plate always show the grid.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Bolt** (card) | A cell card drops: 4 of 15 holes punched for four players, always including at least one occupied cell. Glowing threads run from the holes to their cells, the marked cells' borders light on the floor, and the head's needles drum. Read in 60 ticks | When the card is read, the shuttles race the marked cells' borders and weave them shut, floor to y 6, in 10 ticks. A closed cell's walls pulse faster and faster for 60 ticks, then wind: they squeeze 3 blocks inward in 10 ticks. A wound cell becomes a **bolt**, a 2 × 2 column of cloth that stands for the phase (at most 4; the oldest unravels) | Plug the cell's hole, or walk out of a lit cell (4 blocks at most from its centre, 19 ticks at a walk). If you're shut in, shears cut a door in 12 ticks and a blade in 32, with 60 to spare. Allies can cut you out from outside | 45%, woven in |
| **Double pick** | As the shuttle pass, but two spark lines 4 blocks apart and two clacks from the same box. 24 ticks | Two passes, 20 ticks apart, weave a 4-wide lane between two walls | Step off both lines. A player hit by the first is immune to the second | 25% each |
| **Beat-up** | As phase one | As phase one. It never fires while a cell is winding | As phase one | Pinned: 15% |
| **Patterned shed** (card) | A thread card with up to 7 holes in a pattern (never two lit grooves side by side when 7 drop). Read in 50 ticks | As the shed. The lanes left between fences are 1 to 3 wide | Plug, or stand in a lane. A fence strand cuts with one edged hit (a 1-block gap) | 20%, legs |
| **Drop box, twice** | As phase one, then the second footprint shows 20 ticks after the first box winds up, over the nearest other player | Two drops | As phase one | 30% each |

**Darning mites** (adds) join after each Bolt card is read (see Adds). They climb to the hanging card and pull plugs.

**The Curtain (20% in Standard, 25% in Dissonant, once).** See The memorable moment. In Dissonant the Curtain is the
transition into phase three.

### Phase three, Dissonant only: double cloth (25% to 0%, about 1 minute)

The twin carriage unlatches (the split animation), and the beam now carries two carriages, each with its own card.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Twin cards** | Both carriages drop a card at once, a cell card and a thread card, each threaded to its targets. Read in 60 ticks | A Bolt and a shed together. Shed grooves never cross a marked cell's border | Split the group: one pair plugs each card. Jamming either one drops that carriage for 80 ticks | 45% / 20% |
| **Crossed picks** | Both boxes clack at once, at opposite ends, with two spark lines 4 apart. 24 ticks | Two shuttles cross at the same moment and weave a lane | Step off both lines | 25% each |
| **Twin drop box** | Two footprints, 40 ticks apart, never on the same player | As before | As before | 30% each |
| **Lace** | A lace card (5 × 3) drops at the east bay. Holes left *unpunched* show as gaps in a ghost outline of the coming wall. Read in 80 ticks | A wall woven with gaps 5 wide and 2 high wherever the card is not punched, rammed down the whole hangar at 0.15 blocks a tick | Plug bottom-row holes to make more gaps; stand in a gap's lane as it passes | Pinned at the west wall: 25%, woven in |
| **Beat-up** | As before | It now lurches 12 blocks | As before | Pinned: 15% |

## The memorable moment

**The Curtain.** At 20% health, the hangar's siege horn sounds: a long, low horn that fills the room for 60 ticks. The
gantry runs to the east bay, and every standing wall and cell unravels, so the arena is clear and nothing else is
going on. The reed rises up to the beam.

The **siege card** drops down the chute. It is the largest card in the fight, with all 15 holes punched (5 columns × 3
rows). A ghost of the curtain to come appears at the east end, a blue-white outline of 25 × 6 in fifteen patches of
5 × 2. Each patch is threaded to its hole. The group has **100 ticks**, and the ghost updates live as holes are
plugged:

- Plugging a **bottom-row** hole turns that column's lowest patch into a doorway 5 wide and 2 high, which a player can
  walk through.
- Plugging **all fifteen** blanks the card. The Loom misreads: no curtain at all, and the carriage lies on the floor for
  300 ticks taking ×2 damage.

When the card is read, both shuttles race back and forth six times in 40 ticks. The curtain rises, 25 wide and 6 high,
and the gantry starts to ram it west down the whole hangar at 0.1 blocks a tick (35 blocks, 350 ticks, about 17
seconds). Its doorways' edges glow. Players line up in a doorway's lane and let the curtain pass over them, and they
come out on the east side under an exposed Loom. Its carriage is down and its harness hangs slack, and it takes ×2
damage until the curtain packs into cloth at the west wall, plus another 100 ticks. Anyone who didn't find a doorway is
carried to the west wall and pinned: 35% and woven in for up to 40 ticks, and they miss the window.

Why it lands: the room's one threat, a wall the full height of the weave, comes down the whole hangar. The answer is
the verb the group has practised for three minutes, done together under a horn. A first group scrambles to plug one
door and crowds through it. A practised group blanks the card and stands over a jammed engine. Both stories get told.

How it is built: a `CurtainSequence` state on the entity. The ghost is client-side outline rendering driven by
`CARD`/`PLUGGED`. The curtain is woven wire placed as transient blocks one column per tick and moved by the same
wall-ram code as the beat-up. The doorways are the curtain's missing patches. It all reuses phase one's pieces at full
size.

## Difficulty and fairness

**A first attempt** (four on-band players, about 3 minutes in before the wipe):
- Phase one is survivable, but people get split by shuttle passes and pinned by beat-ups. They learn the floor grooves
  the hard way, from the shed, and mostly don't touch the card.
- The first Bolt kills. Groups don't know a lit cell can be cancelled at the card, and they try to cut out late.
  Meanwhile a Drop Box lands on whoever runs to the card.
- If they reach 20%, the Curtain pins half of them, because nobody plugged a bottom-row hole.
- Most deaths come from stacking: a pick (25%) after a shed (20%), then a Drop Box (30%) on a player still limping on
  hurt legs.

**Mastery:**
- A ranged player plugs from range while the melee players stand in the safe lane.
- Shed cards get blanked every time, which means misread windows of 80 ticks at ×1.5.
- Bolt cards are plugged down to empty cells, or blanked.
- Nobody is ever west of a flashing wall.
- The siege card is blanked. A skilled group finishes in about 3 minutes and loses less than a third of its health
  in total over the fight; a ragged win takes 5.

**Why each death is the player's own:**
- Every card attack shows its targets twice: the floor lights exactly what will be woven, and a thread joins each hole
  to its target. Pointing at a hole brightens its target (client-side highlight).
- The read times are 50 to 100 ticks, the longest tells on the ladder before the Reaches. This boss gives you time
  and asks for decisions.
- Every non-card attack has a 24 to 30 tick tell with its own sound, played from where the hit comes from.
- The hitboxes are the drawn boxes: the shuttle's 3 × 1.25 × 1, the carriage's footprint, the wall's blocks.
- Nothing does more than 45%, and the 45% (a wound cell) takes two mistakes in a row: staying in a lit cell for 60
  ticks, then not cutting out in another 60.
- Woven in lasts 30 ticks at most and is followed by 100 ticks of grace. A Drop Box never targets a pinned or graced
  player.
- Adrenaline's burst dodge (Dissonant, Hollow) passes through picks, drops and a cell's squeeze, but not through woven
  wire. Walls are terrain, not hits, and the fight says so the first time you try.

**Fairness director rules** (the scheduler enforces these):
1. At most two tells run at once, and never two that need opposite answers in the same place.
2. A Bolt never marks a cell a standing shed fence crosses, so you are never fenced inside a closing cell.
3. A pick line is never laid within 2 blocks of a woven-in player.
4. No beat-up while a cell is winding.
5. No Drop Box on a player inside a lit cell.
6. Hits of 25% or more on the same player are at least 60 ticks apart.
7. Each marked cell keeps at least two unmarked neighbours.

**The hardest combination**, phase two: your cell is lit on a Bolt card while a double pick's spark lines cross its
west side and a Drop Box footprint sits to the east. **The way out:**
- Rule 1 and the grid guarantee that the north or south border is clear of tells. Walk out that way (at most 4
  blocks).
- Or plug your hole from inside the cell: the card is reachable from anywhere by projectile.
- If you are shut in anyway, shears open a door in 12 ticks, well inside the 60-tick wind.

**One and eight players.** Health is ×(1 + 0.75 × (players − 1)): ×1 solo, ×3.25 for four, ×6.25 for eight.
Counts change, but tells and damage don't:

| | 1 player | 4 players | 8 players |
| --- | --- | --- | --- |
| Holes on a shed / patterned card | 3 / 4 | 5–6 / 7 | 6 / 8 (two cards hang, one per side of the carriage) |
| Cells on a Bolt card | 1 (never an occupied cell twice running) | 4 | 6, on two cards |
| Standing walls | 2 | 4 | 5 |
| Drop box chain (phase two) | 1 | 2 | 3 |
| Mite cap | 1 | 4 | 6 |

Solo, the read times go up by 20 ticks so one player can plug a card. Every card has at most 4 holes per player
present, so a blank is always possible.

## Adds

**Darning mites** (*Acarus sarcitor*): small brass mender-mites the order kept to darn torn cloth.
- **Spawning.** Two drop from the harness each time a Bolt card is read, up to the cap (4 for four players).
- **What they do.** They skitter at 0.2 blocks a tick to whichever card is hanging, climb it, and spend 30 ticks
  pulling one plug: the brass slug visibly wiggles, and a needle-zip sound plays. That hole goes lit again, and its
  thread and floor mark come back.
- **Fighting them.** With no card hanging they bite: a 20-tick rear-up, then 5%, legs. Two on-band hits kill one, and
  so does one arrow or one thrown blade. They give area and ranged players a job and guard the verb without punishing
  anyone directly.
- **Model.** Body 6 × 3 × 5 px, head 4 × 3 × 3, eight legs 1 × 1 × 4 splayed 30°, a needle tail 1 × 1 × 6 with a glowing
  eye. Texture 32 × 32, brass and chrome.

## Resonance modes

- **Dissonant.** Phase three, double cloth, at 25% (above), entered through the Curtain. The **Dissonant-only Tinkers
  modifier** is **Jamming**, a tool modifier. Five hits on the same enemy within 80 ticks jam it: its next attack's
  wind-up is held 10 ticks longer (5 against bosses), and it visibly sputters while held. No other source in the pack
  lengthens an enemy's tell.
- **Hollow.** The hangar door seals. **Counter: "Blank its cards and it hangs them in pairs."** After the group's
  second misread in a fight, every card hangs as a pair, one on each face of the carriage with the same pattern. A
  hole counts as plugged only when it is plugged on both. The tell is plain: two cards drop, with two rattles. It
  answers the dominant strategy and keeps the verb: you still plug, but now you must split up to do it.

## Drops

- **Loom Core:** one per kill, plus one for each player present on the group's first kill, so the group's tech climbs
  together. In the Act 9 spine it opens part of the CelesTech space tier. Proposed: the pressure weave for space suits
  and the airlock seal for sealed rooms (see Open questions).
- **Tinkers material: engine bronze wire**, a binding (and an armour material). 8 to 12 on the first kill, 4 to 6 after.
  Its trait is **Interlaced**: hit two different enemies within 60 ticks and a wire ties them together for 100 ticks.
  They can't move more than 4 blocks apart, and pulling against the wire slows both. No other material tethers enemies
  to each other.
- **Trophy part: the Loom's shuttle**, a throwing-blade head for the Rogue's Blades. Thrown, it flies straight and comes
  back along the same line. First kill only. Repeat kills drop it at 10%.
- **Apotheosis gems:** two per kill, rolled at mythic. On the first kill, one is ancient (ancient rarity starts at
  level 75).
- **Exile Core coins:** 3 to 5 platinum (Act 9's coin).
- **Dissonant:** the Jamming modifier item, once per world per player.
- Bosses called by the Recurrence drop nothing (`Recurrence.TAG`).

## Sound

All under `exile_frontier:boss.siege_loom.*`, positioned at the part that makes them:
- `wake`: a card reader's snap, then the warp sheet tightening like a hundred bowed strings rising together.
- `roll` (loop): steel wheels on a rail, deep and steady. `brake`: a short squeal, 6 ticks before every stop.
- `pick_clack`: hardwood on brass, sharp, from the shuttle box that's about to fire. `shuttle_run`: a fast whirr
  crossing the room.
- `weave`: wire zipping tight as a wall rises. `unravel`: a falling zing with spring rattle.
- `beat_wind`: a heavy ratchet. `beat`: the whole gantry's thud as the reed rams wire, with chains jangling.
- `card_drop`: a card rattling down its chute. `card_read`: the reader's snap and the needles dropping, like a
  typewriter carriage. `plug`: a bright brass clink, one per hole. `misread`: grinding gears, a sprung twang, then
  silence.
- `shed_hum`: a rising bowed note, 30 ticks. `shed_snap`: taut wire striking plate.
- `drop_chain`: chain paying out fast. `drop_slam`: a carriage hitting iron plate.
- `cell_pulse`: a soft tick that speeds up through a cell's wind, the countdown you can hear.
- `siege_horn`: a long, low brass horn, 60 ticks, the Curtain's call. `curtain_rise`: six shuttle runs layered into
  one roar.
- `cast_off`: hundreds of cards fluttering down, then a new chain clacking on.
- `warp_hum`: the loud ceiling-sheet note while anyone is caught above y 6.5.
- `death`: needles falling out like rain on tin, and the beam groaning as it sags.
- Mites: `mite_skitter`, `mite_unpick` (needle zip), `mite_bite`.

## Build plan

**No issue exists yet.** The Act 9 plot marks the war engines "L (needs an issue)". This plan wants one Siege Loom issue
(L), with pointers to #183 (Hollow seal, Dissonant drops), #114 (boss refights and second cores) and #14 (Frontier
art).

**Classes (Exile Frontier, `boss/loom/`):**
- `SiegeLoomEntity` (Monster): synced `PHASE`, `CARRIAGE_Z`, `TWIN_Z`, `ROLL`, `HARNESS`, `CARD`, `PLUGGED`,
  `EXPOSED`; gantry motion along x on the rails; phase thresholds; boss bar; death sets `boss/siege_loom` in
  `FoundryData` and calls `Resonance.bossFell`, as the built bosses do.
- `LoomCards`: card kinds (thread, cell, lace, siege) and pattern generation under the fairness rules, plug and unplug,
  misread. Pure logic with no world access, so it is unit-testable.
- `LoomWeave`: walls, cells, cloth and bolts as transient wire blocks; weave, ram, wind and unravel; wire-wrapping
  player-placed blocks.
- `LoomScheduler`: the attack table and timers, which read data and apply the fairness director's rules.
- `LoomPart` (`PartEntity`): carriage, harness, card holes (one part per hole, active only while lit), trucks and
  beam. The trucks and beam clang with no damage; a grey spark and a dull ring teach that once.
- `LoomShuttleEntity` (fixed-line projectile), `DarningMiteEntity`, `PatternCardItem` (summon, as `StormLensItem`
  and `KindledCrucibleItem` do), `WovenWireBlock` (pane), `HangarPlateBlock`.
- Client, on the art branch's pattern: `SiegeLoomModel` (`HierarchicalModel`, hole and plug parts shown from the
  masks), `SiegeLoomAnimations` (with `Keys`), `LoomShuttleModel`, `DarningMiteModel`, renderers with glow layers, the
  card-thread and ghost-outline renderer, and a large culling box (the beam is 25 wide). Pose it in
  `tools/model-preview/`.

**Data:**
- `data/exile_frontier/boss/siege_loom.json`: per attack, the tell ticks, read ticks, damage share, limb, cooldown
  and exclusions, plus the per-player count table, so tuning is data, not code.
- Entity types, `sounds.json` and .ogg slots, lang (names, the defeat line, the Ledger margin), the loot table, the
  pattern card recipe (Create pressing), the hangar structure template and its structure set in the Stonewood Barrens
  (worldgen thread), the `#c:bosses` tag (so Adrenaline sees it), and a bestiary JSON for the Loom and for the mite.

**Reused:**
- From the built bosses: `Resonance.dissonant/hollow`, phase as a synced int and the `ServerBossEvent` handling
  (`SlagRegentEntity`), and the telegraph-then-strike lists (the Regent's `Wave`, the Orrery's `Strike`).
- `Recurrence.LADDER` gains the Loom.
- Cast Locks for the hangar.
- From Exile Core: `ExileBody.hurt` for limb hits, `Cue.no` for refused breaks, and Adrenaline.

**Should become shared boss primitives** (the same names the sibling plans use):
1. **Telegraphed strike** (line, footprint, cell; tell ticks, sound, particles, damage share, limb).
2. **Fairness director**: the seven rules above as data, per-player threat budget and grace windows.
3. **Boss arena**: bounds box, leash and rethread heal, unbreakable arena blocks while the bar is up, the placed-block
   policy (wrap and pull here, cracking for the Matriarch), Hollow seal, snapshot and restore.
4. **Multipart hitboxes** with per-part damage multipliers, including no-damage clang parts.
5. **Group scaling** (the health formula and a per-boss count table).
6. **Dwell tracker** (Hollow triggers).
7. **Transient blocks** (new): blocks a boss places, with an owner, an expiry and cleanup on death or reset. The Regent's
   fires and the Keeper's pours are the same thing.
8. **Restraint** (new): a hold with a maximum length and a grace window afterwards. The Mossback's vines and the
   Consort's swallow need the same rule.

The card itself (an interactive tell) stays in `LoomCards` until a second boss wants it.

**GameTests** (structure with dummy players, `boss/loom/`):
- A pick lays a wall exactly 1.5 west of the beam, wall to wall, y 0 to 6, 34 ticks after `pick` (24 + 10). The shuttle's
  damage box equals its model box (3 × 1.25 × 1).
- Plugging every hole of a hung card causes a misread. One unplugged hole doesn't. A mite's unplug relights the hole
  and its floor mark.
- A Bolt never marks a cell with fewer than two unmarked neighbours, nor one a shed fence crosses (10 000 seeded
  patterns).
- A wound cell does 45% only to players inside after 60 ticks closed. Shears from inside open a door in 12 ticks.
- Woven in ends by 30 ticks. No Drop Box or second pin lands within the next 100.
- Two hits of 25% or more on the same player are never under 60 ticks apart (seeded 20-minute scheduler run).
- A player above y 6.5 takes 10% a second. No gap over a wall is taller than 0.5 blocks.
- A placed block is wrapped and dropped by 60 ticks. Hangar plate can't be broken while the bar is up.
- No player inside for 200 ticks: walls unravel and the Loom heals to its phase-start health, never above it.
- Curtain: plugging a bottom-row hole makes a 5 × 2 doorway that a player passes through unhurt. A blank siege card
  gives 300 ticks of ×2.
- Phase reaches the client: `PHASE` is 2 below 50% and 3 at 25% only in Dissonant. Hollow pairs cards only after two
  misreads.

**Bestiary page:** the Siege Loom, *Machina textrix obsidens*: hangar and level 80; drops; then the weaknesses (cards
can be plugged, a blank card jams it, it is exposed after the Curtain); then the lore line. A diagram of the cell grid
and the two card kinds. The ledger (`docs/progression/ledger/bosses.csv`) gets its row.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Material: engine bronze wire binding with Interlaced (settles C8).
- Loom Core opens suit pressure weave and the airlock.
- Walls: real woven-wire blocks.

The questions as the planning pass left them:

1. **Its Tinkers material.** Material-roles call C8 is open on engine bronze. (a) Engine bronze wire is the Loom's
   binding with Interlaced, which settles C8 for engine bronze by giving it a verb (recommended). (b) Take C8's own
   option (a): engine bronze becomes aluminium's alloy, and the Loom drops a new "loomwire" with the same trait. (c)
   Keep engine bronze as a loot-only row with no trait.
2. **What the Loom Core opens inside the space tier.** The roster gives all three cores "Late tech, the CelesTech
   space tier". (a) The suit's pressure weave and the airlock seal for sealed rooms, the "woven" part of space
   (recommended). (b) Rocket heat-shield cloth. (c) The Stellar Cannon frame's rigging. Whichever is picked, the Walker
   and Abbot plans should take the other parts.
3. **Walls as blocks or as entities.** (a) Real woven-wire blocks (recommended): shears, blades and fire work as
   players expect, and hitboxes are exact, but a busy fight changes about 2,000 blocks (a 25 × 6 wall is 150). (b)
   Collision entities drawn as wire: cheaper on the server, but cutting and burning need custom handling and they read
   less like the world.
