# The Scintillant Sands and the ziggurat

Ian, 2026-12-01: a DCSS-style ziggurat. A desert biome with a mystical dune interior, glittering and crystal-strewn,
in eternal twilight: the **Scintillant Sands**. At its centre stands a haunted, abandoned **ziggurat**, a 27-floor
dungeon run. Its blocks can't be broken or placed while it stands. Each floor is smaller, harder, more hazardous and
richer than the last. When a floor's monsters and challenges are all defeated, the party may leave (and never come
back: the ziggurat is then an empty ruin that can be demolished) or climb on. A death inside costs that player
everything they carry, for good, and the ziggurat ceases to exist. Later the same day: the floors need not all be
fights; they can be parkour, puzzles and so on, still harder each floor (§ Trials).

Code: Exile Frontier `ziggurat/` (game side) and `libs/exile-rules` `ziggurat/ZigguratPlan`, `ziggurat/ZigguratRun`,
`ziggurat/ZigguratTrials`, `ziggurat/GlyphPanel`, `ziggurat/ParkourCourse`, `world/PatchInterior` (pure rules, JUnit
tested). Issue #1560; follow-ups #1556 (first boot and GameTest), #1557 (pack rosters), #1558 (prefab
loot), #1559 (biome icon and art).

## Done when

1. `cd libs/exile-rules && ../../gradlew test` passes the plan, run, trials and patch-interior tests.
2. `./gradlew :exile-frontier:runGameTestServer` passes `ZigguratGameTest`: a raised ziggurat refuses a break and a
   place; sealing wakes floor 1 with monsters and a ward; killing them and shattering the ward lights the Egress Stone
   and opens the stair; leaving abandons it (unprotected, emptied); a death inside clears the dead player's
   inventory and removes the ziggurat; floors 2 to 4 carry their seed's trials (glyph panel, sinking sand and plate),
   and pressing the glyphs to all-lit or standing on the plate passes them.
3. In a world (`/exile_frontier ziggurat raise` or `/locate biome exile_frontier:scintillant_sands`), the Sands show
   violet glittering dunes and crystals under a dusk sky, and the ziggurat stands at the heart of the patch.
   Unattended: `cd mods/exile-lens && ../../gradlew runClient -PlensTour=ziggurat -PlensWithFoundry` (after
   `tools/game-slot/build.py :exile-wilderness:jar`) shoots the Sands, the raised ziggurat, floor 1 gathering, sealed,
   awake and cleared, and floors 2 to 4 woken, stepped on and cleared (`tours/ziggurat.json`). Keep the client window
   untouched while it runs: a key press in it (F3, flying up) takes the spectator out through the roof, which abandons
   the climb, as it should.

Operator commands: `/exile_frontier ziggurat raise` (where you stand), `info` (state, floor in play, its monsters and
wards), `visit <floor>` (stand in that floor's room beside its Egress Stone) and `clear` (the floor in play is
cleared as if beaten, for checking a climb without fighting it). The builder logs each raise's ticks and work time.

## The Scintillant Sands

- **Biome** `exile_frontier:scintillant_sands`. TerraBlender gives it the desert's slots in Frontier's region; the ring
  layer keeps it to the Frontier ring (Acts 3 to 4) and guarantees it twice there (`rings/overworld.json`).
- **Ground**: the `dune_sea` feature turns each column's top to scintillant sand over sandstone and heaps it into dune
  ridges (up to 7 blocks), fading at the biome's edge, so it needs no surface rule.
- **Scintillant sand** glitters (a twinkling glint particle above open faces). It is a look of sand, tagged as sand
  (glass, concrete powder, anything sand does), not a new material.
- **Glimmer crystals** grow on the dunes: amethyst-cluster-like, light 8, dropping themselves. A found light for the
  twilight; no shard, so no material role to collide with (the gemstone work may adopt it later).
- **Eternal twilight** (client): inside the Sands the sky, sun, stars and light are drawn at dusk (time of day 0.258,
  just after sunset), eased in and out over three seconds at the edge. Only the client's picture changes; the
  server's day goes on (spawns, crops and clocks are unchanged).
- Ambient glints drift in the air; husks, spiders and skeletons walk the dunes at night.

## The ziggurat

**Where.** When a player first stands in a Sands patch, the server samples the biome map on a 16-block grid around
them (off the main thread), finds the patch's deepest point (`PatchInterior`) and, if the patch is deep enough to
hold it (48 blocks from any edge), records a site there; else it records the patch as barren. Sites are at least 512
blocks apart. Then the chunks around the site load and the ziggurat rises from the sand, a few layers a tick
(about three seconds).

**Shape** (`ZigguratPlan`). A stepped sandstone pyramid on a plinth: 27 floors of 6 blocks (slab plus five of
headroom), each one block a side smaller inside than the one below, from 61x61 at the foot to 9x9 at the apex; nine
terraces outside, stepping in three blocks every three floors, with parapets. 163 blocks tall plus an apex shrine.
Floor 1's gate faces south. Each floor's stair up stands in a corner across the room from the last one's landing,
and the slab over its top steps is sealed by **ziggurat seals** (glyph stone, unbreakable) until the floor is cleared.
The **Egress Stone** stands at each floor's centre.

**Floors.** Laid out when built from the ziggurat's seed: a hall of pillars, a cloister, or cross walls; soul
lanterns and glimmer crystals for light, fewer from floor 13 and none from floor 24; cobwebs, skulls and drifts of
sand for the haunting; and hazards, one at the foot to ten at the apex: soul sand (1), cobwebs (2), magma (5), soul
fire (8), lava basins (11). Each floor also has its trials (below), built into the room with it.

## Trials

Not every floor is a fight (`ZigguratTrials`). Each floor draws from three kinds, from its seed:

- **Combat**: the floor's monsters and wards (§ The run). Done when none is left.
- **Parkour** (the sinking floor): the floor's slab is **sinking sand** everywhere but its islands (the landing, the
  stair up, the centre), and a line of cut-sandstone stones leads from the landing's island to a **trial plate** on
  the open floor's deepest point (`ParkourCourse`). Sinking sand holds monsters and items up but pours away under a
  player, who drops to the floor below (about six blocks) and climbs back to try again. The gaps widen (one block to
  floor 7, two to 15, three above) and from floor 5 some stones stand a block higher, never across a long jump.
  Done when a party member stands on the plate: the sand then sets to smooth sandstone. The sand glows faintly, so
  on dark floors (where nothing can be placed) the unlit stones stand out. Only floors 2 to 21: the rooms above are
  too small for a course.
- **Glyphs** (the puzzle wall): a panel of **glyph tiles** in the north wall, 3x3 to floor 7, 4x4 to 16, 5x5 above,
  scrambled from the seed (`GlyphPanel`: all lit, then pressed at random, more presses higher). Pressing a tile flips
  it and its four neighbours; done when every glyph burns. Only the party can press, and only while it is the floor in
  play. The three columns in front of the panel are kept clear.

Floor 1 always fights; so do the champion floors (9, 18, 27), first. Floors 2 to 4 show one of each kind; from floor 10
a floor stacks two trials, from 19 three. The floor clears when all its trials are done, in any order. No title card
names them (docs/feedback.md): a floor wakes with its sound, and the Ledger's Diary says what each kind asks the first
time a player meets it (`exile/hints/ziggurat.json`). A parkour
floor has no pillars, haunting or hazards, only its lanterns; a combat-and-parkour floor raises its monsters on the
sand (they walk on it) and its wards only on solid floor, where they can be struck.

**Protection** (`ZigguratProtection`). While it stands (dormant, gathering or running) nothing in its bounds can be
broken or placed by anyone but a creative player: block breaks, placements and item use against it, buckets (six
blocks out), fire, explosions, pistons, flowing fluids, mob griefing and mobs breaking blocks are all refused. Ender
pearls, chorus fruit and endermen can't teleport through its walls or between its floors. Players who are not in the
party are put out at the foot if they get inside a running ziggurat, and a party member who gets above the floor
they've reached is put back on it. While a climb runs, a chunk ticket keeps the whole ziggurat loaded, so every
monster is counted.

**The run** (`ZigguratRun`).

1. *Gathering*: stepping through the gate starts it. The gate stays open ten seconds so a party can follow; then it
   seals and floor 1 wakes. If everyone steps back out first, it sleeps again.
2. *A floor wakes* when a party member reaches it: its trials begin, and on a fighting floor its monsters rise (a theme per floor, drawn from
   `data/*/exile/ziggurat_themes/*.json`), and its wards. Monster count grows with the floor and the party (never more
   than the room holds); health +12%, damage +6% and armor +1/3 a floor; Exile level from Act 3's foot (20) to 100 at
   the apex. Floors 9, 18 and 27 add a champion with a boss bar, scaled for the party. Mobs carry no gear drops.
3. **Wards** are the floor's challenges: crystal obelisks, one at the foot to six at the apex, that pulse every two
   seconds until shattered by strikes (3 at the foot to 7 at the apex; arrows count): searing (sets you alight),
   shroud (darkness), grave (raises a minion every ten seconds, three at most), leaden (slowness and fatigue), hex
   (wither).
4. *Cleared*: every trial of the floor done (for combat: no monster of the floor left and no ward standing). The stair's seal crumbles, the Egress Stone lights,
   and a reward chest appears by it, from loot band 1 to 9 (one per terrace; the apex has its own).
5. *Leave or climb*: using the lit Egress Stone takes every party member inside out to the foot. With Exile Portals
   installed the lit stone also holds a window (one wide, two high, facing the reward chest) that shows the Sands
   from the foot, looking away from the ziggurat; stepping onto the stone and through it is the same as using it
   (`ZigguratEgressWindow`, #1577). Either way the ziggurat is **abandoned**: seals gone, monsters and wards gone,
   every chest emptied, protection off, never run again. Climbing
   the stair wakes the next floor, and the stones below go dark: you are committed until it is cleared. A party that
   gets out another way (every member still online is outside the walls) has **forsaken** it: it is abandoned just
   the same.
6. *Death*: a party member who dies inside loses everything in their inventory (main, armor, offhand) for good: it is
   deleted before any drop or grave. Everyone else inside is put out at the foot, and the ziggurat **collapses**:
   every block goes, its plinth to scintillant sand, its chests with their contents. It is gone for good.

**Admin**: `/exile_frontier ziggurat raise` raises one at your feet; `/exile_frontier ziggurat info` reports the
nearest one's state.

## Decisions (recorded in DESIGN-CALLS.md)

- The Sands are a Frontier-ring biome (Acts 3 to 4), so floor 1 is a fair Act 3 fight and the climb runs past Act 10;
  a party can bail early or push. One line in `rings/overworld.json` moves it.
- One ziggurat per Sands patch (deep enough), at its heart; the Sands are guaranteed twice in the ring and also take
  some desert slots, so a world has a few. A spent ziggurat is spent for everyone.
- The ziggurat is built in place from code when its patch is first entered, not as a worldgen structure: it then sits
  at the patch's true centre, needs no structure placement and works in worlds made before it. It rises in about
  three seconds with a rumble, which reads as part of the haunting.
- Multiplayer: the gate's ten seconds make the party; the Egress takes the whole party out; one death collapses it
  for all (the others are put out alive with their things).
- Hazards are blocks and wards, not redstone: nothing to loot or wire, nothing to break while it stands.
- Rosters are the pack's monsters with the vanilla ones kept as a base (#1557): each roster line may carry its own
  `min_floor`, so a theme deepens as the climb passes the acts its monsters belong to (three floors an act: floors
  1-3 Act 3, 4-6 Act 4 ... 19-22 Act 9, 23-27 Act 10), and `champions` lists crowns by first floor (the deepest one
  reached is crowned on 9, 18 and 27; a tie goes to the later line). Ids a pack lacks are skipped, so the vanilla
  lines stand in when a mod is out. Each pack monster's ledger row names the theme and floor it rises from.
- Trials: combat, parkour and a glyph puzzle, all built from the seed into the room and judged in place, with no
  new item or mechanic outside the ziggurat. Parkour falls are a floor down, not death, since death costs everything;
  the panel is Lights Out because it is always solvable from a scramble of presses and reads at a glance.
- No new masonry: the ziggurat is the vanilla sandstone family, so an abandoned one demolishes into sandstone, with
  no valuable block in its walls.

## First boot (2026-12-02, #1556)

`ZigguratGameTest` passes 3/3 (the wall check had read `zg.baseY` before the builder sited the plinth). The Lens tour
showed the Sands at dusk, the ziggurat standing (28 ticks, about 2 s of builder work, logged per raise), the gate
sealing after 10 s, floor 1 waking with 5 monsters and a ward (Lens worlds start Peaceful, so the tour sets Normal),
floors 1 to 4 cleared in turn, a glyph panel on floor 2, cobwebs on floor 3 and floor 4's sinking sand dropping a
player a floor. Left for hand play (glyph presses, the plate, leaving, a death, room light): #1886.
