# Act 10: the Reaches, redrafted lean (2026-12-05)

Issue [#2286](https://github.com/cybersicilian/exilecraft/issues/2286), step 3 of the progression plan
([../../plans/progression.md](../../plans/progression.md)). Ian sent the 29 Nov Reach cards back on #533 call 3
("rework, all of it": the themes, the signature verbs, the size of each Reach, and the names and feel;
[design-calls-acts-5-10.md](../design-calls-acts-5-10.md)). This page is the redraft: one recommended shape, with the
options beside it. **Decided by default, 2026-12-11:** Ian's 2026-12-11 push for the whole progression roadmap
(subagent lanes working toward 100%) took the recommended option on all ten decisions below, so the Reaches are built
to this page now; the calls are logged in [../DESIGN-CALLS.md](../DESIGN-CALLS.md) § "Act 10's Reaches: the redraft's
defaults" and `design-calls-acts-5-10.md` § call 3. Ian can still veto any of them; the build spec at the end of this
page names what each veto would change.

The old cards stay in [../../inspiration/2026-11-29-acts-5-onward.md](../../inspiration/2026-11-29-acts-5-onward.md)
§ "Act 10, the final act: the four Reaches" for comparison.

## What the redraft must fit

These are fixed already, by Ian's calls or by finished designs, and every option below is checked against them.

| Fixed | Where | What it asks of the Reaches |
| --- | --- | --- |
| A new kind of problem per act; Act 10's kind is **synthesis** | [signatures.md](../signatures.md) | The Reaches must each pose something; the Starlit Lens (#2284) then joins them in one build |
| Lean: one verb per piece, no new currencies, plug into systems that exist | progression plan § Rules | No currency drop, no fish, no accessory per Reach |
| No hazard rule: a hazard stays only where it earns its place | #533 call 1 | Hazards are optional per Reach |
| No citadel shields | #533 call 4 | No "kill N mobs and the mid-boss to open the citadel" |
| A resident per act | #533 call 1, #13, #1074 | Act 10's residents come from the Reaches |
| Soft gates: hard locks only from skills and bosses | progression plan § Rules | A Reach's world rule may make off-rule machines work badly, never refuse |
| One boss per age; Act 10's is the Hollow Star | [../../bosses/ages.md](../../bosses/ages.md) | The Reach bosses are the act's way to the four keys, not ages of their own |
| The Hollow Star has one phase per Reach force | [../../bosses/20-hollow-star.md](../../bosses/20-hollow-star.md) | The number of Reaches sets its phases |
| Four Reach gates, each testing one quantity (stress, heat, FE, light) | [../reach-gates.md](../reach-gates.md), #461 to #464 | A gate proves one discipline at home before its Reach opens |
| Four boss fights planned in full (about 400 lines each) | [16](../../bosses/16-escapement.md) to [19](../../bosses/19-prism-choir.md) | Keeping a theme keeps its fight |
| Story: four stars fell through the world and made the Reaches; each boss is its star's keeper gone sour; each resident is an Iteration stranded there | [../../inspiration/2026-11-29-story-acts-0-10.md](../../inspiration/2026-11-29-story-acts-0-10.md) | The themes should be the stars' |
| Magic reagents for Tensium, Pyrrhium, Fulgurium, Prismium and Nullium are built | ladder `magic.json` Act 10 `also` | Renaming the exotics renames built content |

## The size budget (pacing)

`pacing.py report`, run 2026-12-05 from the main checkout (which carries other sessions' uncommitted ledger edits, so
the numbers are close, not exact):

| Act | 7 | 8 | 9 | 10 |
| --- | --- | --- | --- | --- |
| Rows | 428 | 545 | 355 | 136 |
| Rows per level | 48 | 54 | 36 | 5 (valley) |

`pacing.py` calls an act a valley below half its neighbours' mean rows and a crowd above twice it. Act 10's only
neighbour is Act 9, so Act 10 leaves the valley at **178 rows** and turns into a crowd past **710**. "Not bloat past
its neighbours" puts the ceiling at Act 9's **355**. So the Reaches together should add about **50 to 220 ledger
rows** (items, not blocks).

A lean Reach, counted the way the ledger counts: its exotic (raw, ingot, nugget, dust: 4), its alloy (1), the parts
its rule needs (3 to 5), its focus (1), its three mobs' drops and eggs (6), the boss's key, trophy and material (3),
the resident's wares (2 or 3), and its gate's parts (2 to 4). That is **about 25 rows a Reach**: four lean Reaches
bring Act 10 to about 250, inside the band. The 29 Nov size (three or four biomes, eight mobs, citadel, mid-boss,
fish, accessory, currency) is about 80 a Reach, 450 in all: past Act 9, which is the bloat Ian named.

## The recommended shape

**Four Reaches, one discipline each.** Each Reach is the world a fallen star made, and each star kept one thing for
the old world: the hour, the hearth, the word, the way. Underneath they are the four disciplines of the player's
factory (rotation, heat, current, light), the same four the gates test. In a Reach the star's rule holds: only its
discipline works well there, so the player rebuilds a working base from one discipline alone. The Reaches pull the
factory apart into its four disciplines; the Starlit Lens (#2284) puts them back together in one build. That is why
the act's kind is synthesis.

**The signature verb of every Reach is the same kind of act: build to the Reach's rule.** The ladder already says so
(`build.json` Act 10: "in each Reach one rule changes how a base works"). Each rule is world physics, soft by the
plan's rules: machines of other disciplines run at a quarter rate, they never refuse.

**What one Reach holds**, and nothing more:

| Part | Lean card | Cut from 29 Nov |
| --- | --- | --- |
| Place | One biome, one dimension, bounded (about 2,048 blocks across) | Three or four biomes each |
| Rule (the verb) | One changed rule for how a base works | The traversal verbs (riding gears, wading glass) |
| Hazard | Only where the rule itself is the hazard | One per Reach |
| Mobs | Three: one creature worth catching or farming, one hunter, one raider drawn to a base built there (MineTorio's biter world is the model for a dense, hostile, gated place) | About eight |
| Site | The keeper's hall: the boss's arena, where the resident is found | Three structures, a citadel and a shield |
| Boss and key | The star's keeper; its key is the star's tuned heart | A mid-boss as well |
| Exotic | One element, one verb, the way to carry the rule home | Several verbs across pillars |
| Resident | One Iteration, rescued at the hall, who moves into town and repairs that exotic's gear | (kept) |
| Not here | No fish, no accessory, no currency, no mid-boss, no citadel shield | |

### The four, recommended

| | The Stillwork | The Glassmelt | The Strikefields | The Long Noon |
| --- | --- | --- | --- | --- |
| The star kept | the hour | the hearth | the word | the way |
| Discipline (its gate) | rotation (the Great Flywheel, #461) | heat (the Mega Foundry, #462) | current (the Discharge Tower, #463) | light (the Prism Array, #464) |
| Place | A plain of stopped clockwork the size of hills; the great wheels move one tooth an hour | A shallow sea of molten glass with cooled-glass shores | Flat copper-spired country under a storm that never ends (Weather2 runs storms in any dimension its config lists) | A mirror-flat salt and glass country where the sun stands at noon (a fixed-time dimension: data only) |
| Rule (the verb) | **Rotation only.** Nothing burns and no current flows; every machine runs off shafts, and power is carried and stored as motion | **Heat is free, cooling is the cost.** Every furnace runs with an empty fuel slot off the ground's heat, and every machine and body overheats unless cooled | **Current only from the sky.** No generator runs; power comes from strikes caught on rods and held in capacitors | **Power travels only as light.** Wire does not carry; beams go mirror to mirror to the machines (the laser mirrors and beam sinks the Prism Array uses) |
| Hazard | none | the heat (Core's climate), the rule's own cost | the strikes: they take the tallest conductor, and that can be you (the Act 1 Grounding band answers it) | none |
| Exotic and its one verb | **Tensium** stores motion: a spring a block wide winds from any shaft and gives it back later | **Pyrrhium** gives heat without fuel: Pyrrhium coils hold Blazing or Starfire with nothing burning (#448) | **Fulgurium** carries current without loss, at any distance | **Prismium** turns light into power, and is the Lens's crystal |
| Boss (fight kept as planned) | The Escapement: walk the stopped moment ([16](../../bosses/16-escapement.md)) | The Crucible Wyrm: ride it ([17](../../bosses/17-crucible-wyrm.md)) | The Arc Tyrant: earth its landing ([18](../../bosses/18-arc-tyrant.md)) | The Prism Choir: return the song ([19](../../bosses/19-prism-choir.md)) |
| Key | Key of the Hour | Key of the Hearth | Key of the Word | Key of the Way |
| Resident | The Horologist | The Glassblower | The Lineman | The Lens-grinder |
| Look (design.md) | brass clockwork | kiln red | storm blue | prismatic white |

Why these keep so much: the four themes are the old four forces seen from the story's side, so the four gates, the
four boss fights, the Hollow Star's four phases, the four exotic elements and their built reagents, and the Lens all
stand. What changes is how much each Reach holds, what you do there, and what it is called. The boss plans lose their
mid-boss and shield sections (the Governor, the Annealer, the Capacitor, the Occultor) and their citadels become the
keeper's hall.

**Build order.** The Strikefields first: its rule rides on systems that exist (Weather2 storms in a listed dimension,
Exile Core already hearing Weather2's bolts in `compat/weather2`, the Grounding band, the Discharge Tower's storm
road), so it is the thinnest vertical slice. Then the Long Noon (fixed time is data; the mirrors are the Array's),
the Glassmelt (the cooling side of its rule is new), and the Stillwork last (blocking fuel and current in one
dimension touches the most mods).

## The options, by decision

Each decision below is posed on #2286 with the recommended option marked.

1. **How many Reaches.** *Four* (recommended: gates, fights, the Hollow Star's phases and the story's four stars all
   stand; four lean Reaches come to about 250 rows). *Three*, with current and light joined as one Reach of signals
   (about 215 rows; drops one gate, one fight and a Hollow Star phase). *One Reach with four quarters*, one per
   discipline, sharing one dimension (cheapest to build; loses "any order, each its own world").
2. **The theme.** *Four disciplines, framed as what each star kept* (recommended). *The four forces as they were*
   (motion, heat, current, light, no story frame). *Four broken laws of nature* (a land where nothing falls, nothing
   cools, sound carries power, light has weight): new and strange, but every boss plan would need re-theming.
3. **The kind of signature verb.** *The Reach's rule: build a working base under one changed rule* (recommended; it
   is a new kind of problem and it sets up synthesis). *A way of moving* (the 29 Nov kind: ride gears, wade glass).
   *One shared verb: restart the old order's station in each Reach to push its Dissonance back* (reuses the
   Dissonance spread code; the four Reaches would play alike).
4. **The four rules.** *As above* (recommended: rotation only; free heat, costly cooling; current only from the sky;
   power only as light). *Swap the Strikefields' rule for "salvage instead of ore"* (the ladder's Build 10 draft; it
   has nothing to do with current). *Other*.
5. **The size of a Reach.** *Lean: one biome, three mobs, one hall, no mid-boss* (recommended, about 25 rows a
   Reach). *Middle: two biomes, five mobs, the hall and one outpost, a mid-boss without a shield* (about 40 a Reach,
   about 300 in all). *The 29 Nov size* (about 80 a Reach; bloats past Act 9).
6. **Hazards.** *Only where the rule is the hazard: the Glassmelt's heat and the Strikefields' strikes* (recommended).
   *None in any Reach*. *One in every Reach*, as the old cards had.
7. **The four boss fights (plans 16 to 19).** *Keep all four fights, cut their mid-bosses and citadels*
   (recommended). *Keep the fights and their mid-bosses*. *Re-plan the bosses to the new themes*.
8. **The names.** *Places: the Stillwork, the Glassmelt, the Strikefields, the Long Noon, each with what its star
   kept as its title ("the Stillwork, Reach of the Hour")* (recommended). *The stars' gifts alone: the Hour, the
   Hearth, the Word, the Way*. *Keep the old names: the Gearward, the Kiln, the Stormwire, the Prism*.
9. **The exotics' names.** *Keep Tensium, Pyrrhium, Fulgurium and Prismium* (recommended: their reagents are built
   and the Lens, ages.json and the element table use them). *Rename them with the Reaches*.
10. **The first Reach built.** *The Strikefields* (recommended, least new code). *The Glassmelt* (Pyrrhium first,
    since the Lens and Act 10's age process need it). *The Long Noon*. *The Stillwork*.

## What follows Ian's picks

1. Record the picks in `design-calls-acts-5-10.md` under #533 call 3.
2. Rewrite the ladder's Act 10 cells to the picks (`ladder/*.json`): Build (the rules), Explore, Survive (hazards
   only where kept), Move (the gear-riding cell goes if the traversal verbs go), Make, Power, Magic (each focus
   aligned to its exotic's one verb), Settle (residents found at the halls), Fight (no mid-bosses).
3. Rewrite #2284 (the Starlit Lens) if any exotic is renamed, and `ages.json`'s provisional Act 10 row.
4. Trim boss plans 16 to 19 to the picks (their mid-boss and citadel sections), and the Hollow Star's phases if the
   count changes.
5. Open one build issue per Reach, the first as a thin vertical slice (plan step 3), and add each Reach's five nodes
   to the Hollow Star tab as its ids land ([acts-8-10.md](acts-8-10.md) § Act 10).
6. Check the size with `pacing.py report` as rows land: Act 10 between 178 and 355 rows.

## Open checks

- The row estimate (about 25 a Reach) is counted by hand from the card, not from a generator. `pacing.py report` is
  the measure once rows exist.
- The names were chosen to be the pack's own. A search for clashes with existing games was not done; Ian can veto any.
- Whether Weather2 can hold a storm without a break in one dimension, and whether Core's climate can read a whole
  dimension as hot, are the two engine checks the first slices start with.

## The build spec (2026-12-11, defaults taken)

The recommended answers, 1a to 10a, made concrete. Every id below is either landed or has its issue.

### The door: the rift stabilizer (#2378)

`exile_frontier:rift_stabilizer`, a formed multiblock (`data/exile_frontier/exile/multiblocks/rift_stabilizer.json`,
behaviour `reach/RiftStabilizer`). A 7 x 7 footing of industrial iron, four crying-obsidian anchor pillars four high
at the corners of a 5 x 5 square, an iron lintel ring on top. The window (3 wide, 4 high, between the front pillars) is
the rift's place: its cells match air or any block in `#exile_frontier:rifts`, and forming keeps them as they are.
Parts: the **anchors** (crying obsidian, the eldritch-end palette's "holds a tear"), the **port** (the controller, the
lintel's back middle: an Enderic Laser fills its beam charge, as the teleporter pad's) and the **plate** (the
front-left foot).

- **Check the plate.** Crouch with both hands empty and use the front-left plate.
  One stable rift must sit inside the rotated window. A nearby tear, a brief split or two
  openings cannot choose a destination. Read the name first, then check the charge and
  your footing for the way home. An unloaded landing stays unverified. The reading spends
  no charge and places no lodestone. Stand and use the plate to check again and cross.
- **Which Reach.** The rift in the window says: a rift block leads to the Reach whose tag
  `#exile_frontier:rifts/<reach>` holds it. With no rift in the window the plate says "no rift to hold".
- **The raw rift** (#2377, only what the stabilizer needs): four blocks, `exile_frontier:<reach>_rift`, bodiless and
  unbreakable (`reach/RiftBlock`). Once the Selenarch has fallen, each player out in the overworld has one chance in 30
  a minute that a rift to a random Reach opens 32 to 96 blocks away, over the ground, towns and bases included
  (`reach/RiftEruptions`), never within 64 blocks of a Diamond Magnum Torch (`reach/RiftWards`). Left alone a rift
  closes within about an hour; crying obsidian within 3 blocks (a stabilizer's anchors) holds it open. So the play is:
  find a rift, build the stabilizer round it before it closes. The spill, seals, scars, the see-through window and the
  Act 8-9 rifts stay on #2377.
- **Holding it open** costs beam charge: each crossing pays a minute of one fully fed laser from the port's charge,
  so a Reach door is a load on the Act 9 laser grid, not a free portal.
- **Before crossing.** Stand on dry, safe footing with room to straighten up. The check uses
  your actual height and width, even while crouched. An unsupported departure keeps the charge.
- **Through.** A use on the plate sends the player to the Reach's landing; the return is the landing's lodestone
  (`reach/ReachLanding`). Use it with an empty main hand to return to the stabilizer. The arrival cue
  marks its height on a first-visit card. Keep a compass in either hand for ordinary compass use.
  An old trip or a lost marker requires a deliberate return. Crouch with both hands empty at
  a replacement lodestone at X 0, Z 0. A working original takes precedence over a second one.
  Inspecting the return never creates a block. A missing dimension or a failed transfer keeps
  the saved departure. If construction blocks the exact return, crouch with both hands
  empty at the marker to try nearby footing up to two blocks away and one level up or down.
  A missing or invalid address can use safe footing near world spawn. Bosses never go.
- **Landing space.** The stabilizer first checks two blocks south, then south, east, southeast
  and two east. The whole standing body must fit over a dry, sturdy surface, even when the
  player crouches on the plate. Leave at least two air blocks and more for tall visitors.
  Wider visitors also try the pad two east and two south. Keep magma and campfires away.
  A real crossing can restore an empty original marker cell.
  It cannot move it onto a stacked decoy, replace someone’s structure or spend charge on a
  refused transfer. In a world without an address, leave just one usable landing on the column.
- **Field sealing.** An empty main hand reads the rim. A mark can point to the missing
  opposite wool block, an unlit campfire, a shaded collector or an incomplete ground.
  Crouch with both hands empty only when ready to close it. Keep a seal in the off hand
  to inspect it safely. A main-hand seal is a commitment. An anchored door stays open.
- **Following sunlight.** In Long Noon, crouch and touch a collector with an amethyst
  shard and an empty off hand. Stand and use it in open air to see the last pulse.
  The mark follows the last receiver or the stop. The energy shown is the whole pulse.
  Each observer reads the same transfer. A stop can mean a shaded source, a turn back,
  an unloaded section, a blocked face or no further reach. Return to the collector
  to stop following it, or choose another one.
- **Soft gate.** Nothing refuses: the stabilizer is the only door, and the Reaches open in any order.

### The four Reaches as data

Each is one dimension, one fixed biome, a flat generator (lean: one biome about 2,048 blocks across, held by
`reach/ReachBounds`, which turns a player back at 1,024 blocks from the landing). Ids in `exile_frontier`:

| Reach (title) | Dimension and biome | Type | Ground | Rule (built in its own issue) | Hazard |
| --- | --- | --- | --- | --- | --- |
| the Stillwork (Reach of the Hour) | `exile_frontier:stillwork` | no weather, fixed dusk (`fixed_time` 12500) | deepslate under polished blackstone and copper (stopped clockwork) | rotation only | none |
| the Glassmelt (Reach of the Hearth) | `exile_frontier:glassmelt` | ultrawarm, fixed noon | basalt and magma under a crust of tinted glass | heat free, cooling the cost | the heat |
| the Strikefields (Reach of the Word) | `exile_frontier:strikefields` | normal sky (Weather2 storms), fixed late afternoon | stone under oxidized copper country | current only from the sky | the strikes |
| the Long Noon (Reach of the Way) | `exile_frontier:long_noon` | `fixed_time` 6000 (noon) | calcite and smooth quartz salt flat, Prismium ore in its crust | power only as light | none |

Mobs (three a Reach), the keeper's halls, the rules and the hazards are each Reach's build issue; the bosses are
already in the registry (`escapement`, `crucible_wyrm`, `arc_tyrant`, `prism_choir`) and their first kills drop the
four keys (`key_of_motion`, `key_of_heat`, `key_of_current`, `key_of_light`, registered with the Cannon, #1962).

### Prismium and the Starlit Lens (#2284)

| Step | Id | How |
| --- | --- | --- |
| Prismium ore | `exile_frontier:prismium_ore` | In the Long Noon's crust only (its biome's one ore feature); a diamond pick |
| Raw Prismium | `exile_frontier:raw_prismium` | The ore's drop |
| Prismium (the alloy) | `exile_frontier:prismium_ingot` | Chemist's lab: 4 raw Prismium and a Pyrrhium dust at a roasting hearth that stands at **Starfire** heat (`needs: hearth, @heat/starfire`): only a closed ring of Pyrrhium coils (#448) gives it |
| The Starlit Lens | `exile_frontier:starlit_lens` | AE2 inscriber, ground in a clean room (`#exile_core:clean_room_products`): Prismium in the middle, Tensium dust on top, Fulgurium dust below. Light, heat, motion and current in one build: the synthesis |

The Cannon's crown taking the lens is the Cannon's (#1962).

### The residents (#1074)

Each is a found Iteration, seated once per world near the Reach's landing the first time a player arrives (the hall
takes the seat once it exists), bound until the Reach's boss falls; talk then sets `rescued/<name>` and they go to the
Wake Hall's lodge. `reach/ReachResidents` holds the table; the townsfolk files are `exile/townsfolk/<name>.json`.

| Resident | Reach | Boss flag that frees them | Wares |
| --- | --- | --- | --- |
| the Horologist | the Stillwork | `boss/escapement` | Tensium dust |
| the Glassblower | the Glassmelt | `boss/crucible_wyrm` | Pyrrhium dust |
| the Lineman | the Strikefields | `boss/arc_tyrant` | Fulgurium dust |
| the Lens-grinder | the Long Noon | `boss/prism_choir` | Prismium dust |

Their repair verb waits on the Reach gear it would repair (each Reach's build issue).

### Advancements (Act 10 tab, `hollow_star`)

Optional nodes, each keyed on the content that landed: `rift_stabilizer` (form one), `reach_stillwork`,
`reach_glassmelt`, `reach_strikefields`, `reach_long_noon` (enter each), `prismium` (hold Prismium), `reach_residents`
(free a Reach resident). The route wiring is the parent's.
