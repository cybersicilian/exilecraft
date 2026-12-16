# Diegetic tells: clearer without leaving the world

**Status: decided by Ian (2026-12-06), to build:** layer 1 [#2540](https://github.com/cybersicilian/exilecraft/issues/2540), 2 [#2541](https://github.com/cybersicilian/exilecraft/issues/2541), 3 [#2542](https://github.com/cybersicilian/exilecraft/issues/2542), 4 [#2543](https://github.com/cybersicilian/exilecraft/issues/2543), Ponder scenes (layer 5) [#2544](https://github.com/cybersicilian/exilecraft/issues/2544). Mockup: [media/gui/diegetic-tells-mock.html](media/gui/diegetic-tells-mock.html)
(render: [diegetic-tells-mock.jpg](media/gui/diegetic-tells-mock.jpg)).

Ian, 2026-12-06: "For all the diegetic processes we need a clearer way to communicate information while still
preserving the cool factor."

## Where clarity breaks today

Measured in `mods/` on 2026-12-06:

- **Refusals don't say why.** 286 refusals in all: 240 are a bare `Cue.no` (knock and dust); only 46 are `Cue.want`
  with a ghost of what's missing. The reason nearly always exists, in a code comment beside the call ("already carved",
  "choose a line first", "only a town's ground takes its dead", "banned").
- **State is hidden until you act.** `Cue.glance` (55 calls) draws the brass dial for 2.2 s after a click, then it's
  gone. Looking at a working kiln tells you nothing.
- **What next is never shown.** The process card (`hints/HintTip`) is one paragraph, shown once or on H. A player halfway
  through a five-step process can't see which step they're on.
- **Figures have no home.** Temperatures, times left and counts live in Jade lines or nowhere.

## The proposal: four layers on the cue kit

No HUD, no chat, no sentences at rest. Each layer is a thing in the world, and each adds depth only when the player asks.

| Layer | Trigger | What shows | Built on |
|---|---|---|---|
| 1. **Why-marks** | A refusal | The knock, plus one brass mark from a fixed set of 14 (below). The first time a player meets a mark, its two-word name shows under it; after that, the mark alone. `MISSING` keeps the ghosts, `UNSKILLED` adds the skill icon and level | `Cue.no` |
| 2. **Tells at rest** | Crosshair rests on a working thing within reach | The dial (how far, how hot) and one **next-step mark** (the verb to do next: pump, stir, fuel, tap, take, wait), held while you look, folded when you look away | `Cue.glance`, `Cue.show` |
| 3. **Step strip** | First meeting, H, or **stuck** (refused the same way 3 times in 60 s) | The process card as a row of step icons, the current one lit (read live from the block), only that step in words | `HintTip`, `HintCards` |
| 4. **Sneak-look slip** | Sneak while looking | A paper slip: one icon + figure per line. Lines your skills can't read show `?` and the skill that reads them | Look-at rules (`LookAtRules`) |

### The 14 why-marks

One meaning each (icons before words). The Ledger keeps the legend on a page in the Craft chapter.

| Mark | Means | Extra beside it |
|---|---|---|
| `MISSING` | needs a thing | ghost of it (today's `want`) |
| `WRONG_TOOL` | wrong tool or hand | ghost of the right tool |
| `HEAT` | needs heat, or too hot | — |
| `WET` | rain, flood, too wet | — |
| `FULL` | full, take out first | — |
| `EMPTY` | fuel, water or stock out | dial at zero |
| `UNSKILLED` | skill too low | skill icon + level |
| `PLACE` | wrong place: town ground, room, biome, depth | — |
| `TIME` | wrong hour or season, cooldown, once a day | — |
| `OWNED` | not yours: owner, claim, law | — |
| `BUSY` | already working | dial |
| `CHOOSE` | set it before use | — |
| `DONE` | already done (carved, full-grown, sealed) | — |
| `TURNED` | a person refuses (banned, shunned, enough gifts) | — |

## Layer 1, landed (2026-12-06, not compiled)

`cue/Why.java` holds the 14 reasons and remembers per player which marks they have met (`why_met` attachment, kept
through death). `Cue.no(player, pos|Vec3|Entity, Why[, stacks...])` and `Cue.no(player, Why)`; `Cue.want` is `MISSING`.
The client draws the mark (`cue/client/WhyMark`) with the ghosts to its right and, the first time, the name on a dusk
strip (`exile_core.why.*`), held 3 s instead of 1.8 s. All 240 bare refusals in mods/ now name their reason;
`tools/cue/check_bare_refusals.py` fails on a new bare one. Art: `tools/cue/why_drafts/` (prompt, draft, sheet), fitted
by `tools/textures/whole_icons.py` (sheets may now fix their ramps, so the set shares one brass) into
`assets/exile_core/textures/cue/why/`. The legend is the Ledger's **Marks** page in the Craft chapter
(`ledger/client/MarksPage`): the 14 marks with their names on the left, the one picked large on the right with a plain
line on what it means and what answers it (`exile_core.ledger.marks.*`). Still open on #2540: a look in game.

## Layer 2, landed (2026-12-07, not compiled)

Every half second the server reads where each player's crosshair rests (`cue/Tells`). On a block within reach that is a
station (`Workables`) or a `cue/Tell`, it sends that player alone a reading; looking away sends a fold. The next step
is the station's own `Workable.next()`, the one townsfolk read, so every station gets a next-step mark with no per-block
code: `Load` shows ADD (FUEL when it wants fuel) with ghosts of what goes in, `Stroke` shows WORK with the tool, `Take`
shows TAKE with the thing, `Wait` the clock beside the dial, and `Blocked` the brass MISSING mark. A block entity
implements `Tell.dial()` to add its dial (gauge, share, what it holds); the first seven mirror their click glances:
blast furnace (heat), kiln hatch (fill, then progress once lit), pit kiln (fuel, then heat), crank sawmill, workshop
appliances, charcoal pit (progress) and crucible (fill). The client (`cue/client/TellRenderer`) draws the dial on the
left and the steel verb mark (`cue/verb/*.png`, `tools/cue/verb_drafts/`) on the right, pops in and out, lingers 0.9 s
past the last reading, and steps aside while a click glance or refusal stands at the same block. Steel says "do this",
brass says "it won't". Three more since: the cook's table (progress, with the dish), the clay mould (heat while it
cools, then TAKE the casting; ADD a crucible while empty) and the forging anvil's workpiece (heat toward working heat,
then WORK with a hammer; while too cold, WORK bare-handed: lift it to heat it), each with a slip line.

Blocks whose state lives elsewhere tell through a source (#2624, not compiled). `Tells.tellAt` asks, in order, the
block entity (a `Tell`), the block (a `Tell.Source`, which reads its own state), then the registered sources; a
made-up reading is a `Tell.Reading` (dial, next step, slip lines). Formed machines register one
(`FormService.tellAt`): it finds the part under the crosshair, as a use does, and asks the behaviour's
`FormedBehaviour.tell(machine, part)`. Wired: biogas digester (tank fill), fish weir (stakes: fish stock; basket: TAKE
the catch), greenhouse (stove: burn left, FUEL while it has room), grain silo (hatch fill), milking parlour (rail: herd
fed), abattoir (pen stock), stone yard (saw speed; tables: TAKE), field gantry (row), reclaimer (tank solids), trip-hammer
forge (forge and bellows: hearth heat); and as block sources: salt pan (water, or ADD a bucket), pickling crock (brine,
or cure time once sealed), pottery storage (slots used), hydroponic tray (nutrient water), scrubber (air), landfill
(fill), turret (rounds, or the brass mark without a muzzle), sawhorse (sawing progress, read off the worktop with
`Worktop.worked`). A formed machine whose behaviour gives no tell for the part looked at falls back to its panel
(`FormTells.fromPanel`, #2627): the first plate gauge is the dial, every gauge a slip line, and the panel's state gives
the step (starved with a wanted thing: ADD it; blocked: the brass mark at its spot). That covers the latex works, deep
bore, kiln form, cloning vat, curing chamber and bloomery form, and every other part of the machines above. Left on
click only: glances made by items or events (mortar, campfire fuel, keg temperature), which have no block to look at. Still open on #2541: a look in game, and the FUEL mark, which reads more like an eject sign than a flame at
16 px.

## Layer 3, landed (2026-12-07, not compiled)

Each tell carries its step's key (`Tells.key`: `load:<what>`, `stroke` or a named `stroke:<what>`, `take`, `wait`,
`blocked`); a named stroke a map doesn't list lights what `stroke` does. A process in the
registry maps those keys to its numbered steps (`"lit"`, docs/process-registry.md), so the card lights a step from data
alone. A card by a block whose tell is standing folds its numbered list to a strip (`1 · 2 · 3 · 4`, done steps dim, the
current one gold) and says only that step in words; the lit step holds when the player glances off the block
(`HintCards.Card.relight`). **Stuck rule:** `cue/Stuck` counts refusals per player, and the third equal `Why` at one
block within 60 s stands that block's cards again, as H does (`HowTo.stuck`). The cauldron, which is no station, now
says its next step itself (`Tell.next()`: water, ingredient, paddle, bellows on an effect not yet brewed, bottle). Lit maps so far: blast furnace, kiln, pit
kiln, cauldron, cook's table, crucible (its moulds), crafting stump, salt pan, forge workpiece and lab; the other
processes have no block that says a next step yet. Named strokes light their own steps (#2627): the cauldron's
bellows (`stroke:bellows`, step 4), the crucible's lift (`stroke:lift`, step 3, beside `blocked` with no fire under it
and `load:charge`), and the forge's heating (`stroke:heat`, step 2, the workpiece too cold to hammer). Still open: a
look in game, and the forge's quench step, which happens away from the anvil.

2026-12-16: also lit are the ten hand stations, drying rack, charcoal pit, salt pan, pickling crock, keg and bow drill, and
each block's own card shows its process's steps (`cards`, docs/process-registry.md). `audit.py` counts the processes that
light no step; they are [#3556](https://github.com/cybersicilian/exilecraft/issues/3556).

## Layer 4, landed (2026-12-07, not compiled)

Sneaking while a tell stands adds the slip: a strip of Ledger paper under the dial, one icon and figure per line
(`cue/client/SlipPaper`). A block entity lists its lines with `Tell.figures()`; each names a look-at table line
(`exile_core:slip_heat`, `slip_time`, `slip_fuel`; `slip_count` and any other `exile_core:` id are always read), so the
same rules and Observation's bonus decide who reads it (`LookAtTable.known`, shared with the Jade panel, docs/look-at-panel.md).
The server sends a figure only for a line the player reads; an unread line goes as its icon alone and the client shows a
faded ? and the reading skill's icon. Lines so far: blast furnace (heat in °C, fuel, ore, ingots waiting) and kiln
(pieces against room, then fuel against need or time left once lit); since then the pit kiln (pieces, then fuel or
time left), crucible (molten mB against room, pieces still melting), charcoal pit (logs, time left), crank sawmill
(turns against a batch), workshop appliances (time left, goods waiting), cook's table, clay mould, forging workpiece,
and every formed machine through its panel's gauges. Still open on #2543: a look in game.

## Shape in code (reusable, not per block)

- `cue/Why.java`: the enum above; `Cue.no(player, pos, Why, stacks...)`. Bare `Cue.no` stays for one release, then a
  check (`tools/cue/check_bare_refusals.py`) fails new bare calls. The 240 call sites are a mechanical sweep: most
  comments already name the reason.
- `cue/Tell.java`: an interface a block entity implements: `gauge()` (kind and share), `next()` (a verb mark and an
  item), `figures(player)` (slip lines, each with the skill that reads it). Blocks that already call `Cue.glance` get it
  first; the renderer polls the block under the crosshair, server-checked, a few times a second.
- Process hints gain `"steps": [{ "icon": ..., "line": ... }]` and a `step` read from the block's `Tell.next()`.
- Stuck detection lives in `Cue`: three equal `Why` at one block in 60 s fires the card again.
- Art: why-marks and verb marks are 16 px icons under docs/sprite-style.md, stamped on a brass token; the slip uses the
  Ledger paper.

## What stays the same

Knock sound, dust, ghosts, the dial's look, `made` popups, cards seen by everyone near, H. Successes stay sound and
motes. Bubbles stay dialogue only.

## Layer 5: Ponder scenes for every process

Ian, 2026-12-06: "let's also use Create's ponder mechanism to help communicate shit too." This lifts the cohesion
table's "Conditional" on Ponder (docs/handoff/design-doc/02-whats-in-the-pack/01-goals-and-the-cohesion-rule.md):
a process gets an animated Ponder scene, the deep explanation behind the four quick layers.

- **What a scene shows:** the process built in miniature and worked step by step, in the same order and with the same
  step icons as the card's step strip (layer 3), so the card and the scene teach one sequence. Each why-mark the process
  can give shows once in the scene, where it would happen (the crucible knocked with `HEAT` on a cold fire).
- **How it opens:** on a screen, Ponder's stock "hold W" over the item. In the world W walks, so the How-to key does
  it: tap H stands the cards again (as now), **hold H** while looking at the block, or while its card stands, opens its
  scene (the card's foot reads `H again · hold H watch`). The Ledger's Craft chapter lists every scene.
- **Look:** Ponder's screen as it is for now; a Dusk skin is a later pass.
- **Code:** one client `PonderPlugin` in Exile Core (`compat/ponder/ExilePonderPlugin`), registered only when Ponder is
  loaded; it already compiles against Ponder (the `createPonder` task in `mods/exile-core/build.gradle`). Scenes are
  data, not a method each: `assets/exile_core/ponder/scenes.json` lists each scene's plate, ground and beats (what a
  beat shows, digs, sets, hides, where it points, the hand's item, click and sneak, smoke), and one storyboard
  (`compat/ponder/ProcessScene`) plays any of them. Beat N is card step N and says that step's line, so the scene can't
  drift from the card: `tools/diegetics/gen_ponder.py` writes each scene's structure NBT beside the JSON and copies
  the card lines, in order, to `exile_core.ponder.<scene>.text_<N>`; `--check` fails when beats and steps disagree or an NBT is
  stale, a set block would not be seen, or a pack block is unknown. Tags group them by family (hand, metal, food,
  science, storage, power, town). A scene may name a mod it `requires`; without it the scene is left out. Other Exile
  mods add theirs to the same JSON.
- **Why-marks:** a beat may carry `why` (a `cue/Why` mark, where, and a say line). After the step it shows the brass
  mark where the knock would come and, in red, the mark's two-word name and the line (the crucible on a cold fire,
  the workpiece too cold to hammer, the kiln with a gap, rain on the salt pan and salt line, the vise below
  Gemcutting 20).
- **Hold H** (`hints/client/HowToKey`): a tap stands the cards as before, now on release; held 8 ticks it opens the
  looked-at block's process scene, or the block's own Ponder scene (Create's machines), or else the scene of the newest
  process card still standing. A card whose process has a scene reads `again · hold to watch` at its foot.
- **Ledger:** the Processes page (Craft chapter) marks a process with a scene ▶, filters to them, and its detail has
  "Watch it done", which opens the scene.
- **First scenes:** the processes whose cards are thinnest (#1885): blast furnace, forge and quench, charcoal pit, pit
  kiln, crucible and moulds, built kiln, cooking pot, keg; then knapping, alchemy cauldron, stockpile. **In (#2544,
  #2631, 2026-12-07, not yet compiled or watched):** 42 of the 53 processes. Still without one: cooks table, textile,
  factory, storehouse (rooms and multiblocks), genomics, critter net, paint, explosives (no block of their own),
  tanning, coppice, toll post; and every scene still wants a look in game
  ([#2636](https://github.com/cybersicilian/exilecraft/issues/2636)).

## Ian's picks (2026-12-06, by card)

1. **All four layers.**
2. **Tells at rest show only to the looker.** Process cards and world boards stay shared with everyone near.
3. **A why-mark shows its two-word name the first time** a character meets it, then the mark alone; the Ledger keeps
   the legend.
