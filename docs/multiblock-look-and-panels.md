# Multiblocks with a look of their own, and screens that work

**Status: decided by Ian's cards, 2026-12-06, to build:** look kit (all seven rules) [#2546](https://github.com/cybersicilian/exilecraft/issues/2546), [#2547](https://github.com/cybersicilian/exilecraft/issues/2547), [#2548](https://github.com/cybersicilian/exilecraft/issues/2548), [#2550](https://github.com/cybersicilian/exilecraft/issues/2550); machine panels, plate in the world plus a Dusk panel [#2552](https://github.com/cybersicilian/exilecraft/issues/2552); Works [#2553](https://github.com/cybersicilian/exilecraft/issues/2553); screen audit [#2554](https://github.com/cybersicilian/exilecraft/issues/2554); Ledger actions [#2555](https://github.com/cybersicilian/exilecraft/issues/2555); station and room panels [#2556](https://github.com/cybersicilian/exilecraft/issues/2556). Mockup:
[media/gui/multiblock-look-mock.html](media/gui/multiblock-look-mock.html) (render:
[multiblock-look-mock.jpg](media/gui/multiblock-look-mock.jpg)).

Ian, 2026-12-06: "Multiblocks need to carry a stronger aesthetic as well, and I really would like more functional UIs
in general."

## Where it falls short today

Measured in `mods/` on 2026-12-06:

- **Forming changes nothing you can see.** One formed machine has a model of its own, the trip-hammer forge, and it is
  built from vanilla textures (`bricks`, `iron_block`, `brown_wool`, `magma`, `dark_oak_planks`). The kiln (1³ to 5³),
  the bloomery (3 to 8), the greenhouse and the curing chamber draw their frame blocks back where they stood
  (`FormedMasterRenderer`'s fallback). Twenty-four formed machines are planned (docs/multiblocks.md), and as it stands each
  would look like the pile of blocks it was built from. (Since 2026-12-15 all of these have models, and the forge, kiln,
  bloomery, greenhouse and curing chamber are sculpted: § "The pipeline as built".)
- **No machine has a screen.** docs/multiblocks.md § Rules held says a formed machine is used "with no sneak modes and
  no screen". Exile's mods have 19 screens, none of them a machine's. You can't see a machine's buffers, rate, upgrades,
  recipe or why it stopped except through the cue kit's brief tells (docs/diegetic-tells.md).
- **Nothing shows the whole base.** With dozens of machines, the only way to find the stalled one is to walk to each.

## Part 1: the machine look kit

Every formed machine is a modelled thing you'd recognise from across a valley, and forming it is an event.

| Rule | What it means | Checked by |
| --- | --- | --- |
| **1. Its own art** | A formed model draws from its own texture sheet, designed by vanilla's rules (docs/sprite-style.md, `tools/textures/README.md`), never from `minecraft:block/*` and never a recolour | `tools/multiblocks/look_check.py --check` fails on a vanilla texture in `models/formed/` |
| **2. One look per era** | Four eras share a palette, trim and joinery, so a machine's age reads at a glance (table below) | The sheet names its era; the check reads the palette |
| **3. A silhouette and a moving part** | Each machine has a signature part you can name from 30 blocks: the hammer arm, the heddles, the ladle gantry, the orrery, the bore head. It moves while the machine works | Listed per machine in `exile/multiblocks/*.json` `form.signature` |
| **4. State on the body** | Idle, working, starved, blocked and hot each look different: fire and glow by heat, smoke or steam by load, fluid in sight-glasses, what it holds standing in it. Stopped is still, with its why-mark | `FormedDressings` per machine |
| **5. Forming is an event** | A strike plays about 1.5 s: the frame's blocks draw in, dust and a clank, the model settles. Breaking plays it back | `FormService` |
| **6. Upgrades are bolted on** | An upgrade that counts shows as a fitted part on the model (a second bellows, a gear housing, a gauge); the core grade changes the trim | `MachineUpgrades.read` drives the dressing |
| **7. Its own sound and particles** | Each machine has its own working loop and its own particles, as bosses do, never vanilla stand-ins | Sound and particle ids per machine |

**As built, the framework ([#2547](https://github.com/cybersicilian/exilecraft/issues/2547)).** One state per machine,
`FormedBody` on its master (`multiblock/form/`), sent to every client near: the `MachinePanel.Kind` its panel source
reports (read with the plate), the why-mark a stopped one wears (wanted thing: missing; starved: empty; blocked: full;
hot: heat), when it formed, the upgrades that count (as offsets) and its core grade. A machine with no panel source
sets its state through `body().set(...)`. `form/client/FormedBodyRenderer` draws it: forming plays for 30 ticks (each
cell's own dust from the server, the frame drawing in, the model dropping and settling, a clank); `FormPlayback` runs
it backwards when a master leaves the world (not when its chunk unloads); working and hot glow; working moves the
signature part and plays the machine's loop; hot smokes; stopped is still with its why-mark over the machine; each
counted upgrade gets a bracket of trim where it meets the frame; the plinth band's material follows the grade's era
(`formed/trim_<era>`: a rope lashing, an iron hoop, hazard paint, a glowing seam; brackets are
`formed/bracket_<era>`: a pegged joint, a brass fitting, a bolted flange, a gilt corner; #2614). Per machine, two keys of the `form` block (`FormLook`):

```json
"signature": { "part": "hammer", "model": "exile_core:formed/trip_hammer_forge_arm", "pivot": [8, 13.5, 9],
               "axis": "x", "motion": "lift", "swing": -20, "cycle": "period", "beat": "struck" },
"working": { "sound": "exile_core:machine.trip_hammer_forge", "particle": "exile_core:forge_spark", "every": 20 }
```

`motion` is `lift` (up over a beat, down on it), `spin`, `rock` or `slide` (to and fro along the axis, `swing` pixels); `cycle` and `beat` name keys of the machine's own
data (ticks per beat, time of the last). The sound plays by its `sounds.json` name; the particle must be a registered
type. Machine-specific looks beyond these (sight-glasses, contents, steam) stay `FormedDressings`. GameTest:
`FormGameTest.aFormedBodyTakesEachStateAndUnforms`.

### The models as built

Every definition that forms names a model ([#2550](https://github.com/cybersicilian/exilecraft/issues/2550) and the
per-machine issues after it). `tools/multiblocks/formed_models.py` writes them from each definition's own pattern, so a
model always fits its frame, and writes the look keys into the form block (the generators that write definitions call
it, so a regenerated definition keeps its look). Most are cuboid models in the era's sheet. A sculpted machine
leaves that tool (below, § "The pipeline as built"): the trip-hammer forge, kiln, bloomery, greenhouse and curing
chamber so far.

- **Body** (`formed/<id>`): each replaced cell in its part's shape (walls, posts, fences, rails, tables), the control
  part's face in the era's plate tile (a clay hatch, a brass gauge, a pressure dial, a star port), kept cells left to
  their real blocks. The sheets have no glass, so glazing is drawn as mullions and a tank as its frame, which also lets
  what stands inside show. A model's elements must lie within -16..32 pixels, so a frame wider than three blocks is
  authored small about its own centre and drawn at size by `"body": { "scale": 2.3334, "at": [8, 56, 56] }`
  (`FormLook.Body`; `at` in pixels from the controller cell's corner, as a pivot). Every element is cut at block edges
  and takes its tile at 16 pixels a block, so a scaled model keeps the sheet's grain.
- **Signature** (`formed/<id>_<part>`): authored about its pin, with a `scale`. A fourth `motion`, `slide`, moves the
  part to and fro along its axis by `swing` pixels (a press ram, a basket, a chute gate).
- **Dressings** (`"dress"`, `FormLook.Dress`): state on the body in data, drawn after the model has settled:

```json
"dress": [
  { "model": "exile_core:formed/kiln_3_fire", "when": ["hot"], "lit": true },
  { "model": "exile_core:formed/grain_silo_5_grain", "level": "silo.count", "of": 13824, "base": 0 },
  { "model": "exile_core:formed/latex_works_dry", "when": ["key:hanging", "!until:dry_at"] },
  { "model": "exile_core:formed/field_gantry_5_carriage", "slide": "row", "axis": "z", "step": -16 }
]
```

  A dressing shows while every `when` holds: a state (`working`, `starved`, `blocked`, `hot`, `idle`, or `stopped`),
  `key:<path>` (a number of the machine's data that is not 0, or a compound or string that is not empty; dots go into
  compounds), `until:<path>` (game time is before that number), any of them turned round by a leading `!`. `level`
  draws it as high as that number over `of`, up from `base`; `slide` moves it that number of `step` pixels along
  `axis`; `lit` draws it full bright. Looks that need more (the bloomery's sinking charge, the curing chamber's cuts)
  stay `FormedDressings` in Java.

| Machine | Signature | State on the body |
| --- | --- | --- |
| Kiln (1 to 5, mirrored) | chimney damper rocks | firebox fire while firing or hot |
| Bloomery (3 to 8) | bellows boards pump | the sinking charge (`BloomeryShaftDressing`) |
| Curing chamber | smoke cowl turns | cuts on the chains (`CuringChamberRenderer`) |
| Grain silo (5, 7, 9) | chute gate lifts | grain up the sight slit (`silo.count`) |
| Fish weir | basket rises and dips | the catch in the basket (`basket`) |
| Spring House | dipper swings | ice on the basin (`frozen`) |
| Windmill | sails (its own model) | — |
| Greenhouse (5, 7, 9) | ridge louvre rocks | stove fire while `burns_until` is ahead |
| Milking parlour | pail swings on the rail | fodder in the troughs (`fed`); full pails while milking or the rack is full |
| Abattoir | hook trolley runs the rail | carcasses on the hooks while butchering or the bin is full |
| Stoneworks yard, lumber factory | saw blade spins | the piece on the bed |
| Biogas digester | stirrer crank turns | load up the sight tube (`load`) |
| Evaporation tower (4, 6, 8) | steam cowl turns | brine in the stages (`brine.amount`) |
| Trip-hammer forge | hammer arm lifts | (hand-made model, #2548) |
| Power loom | heddle frames shed | warp from beam to beam (`loom.count`) |
| Great cauldron | ladle rocks on its gantry | firebox glow |
| Gas-wash plant | drum wheel spins | gas in the sight-glass (`gas.amount`) |
| Field gantry (5, 9, 13) | winch drum turns | the carriage over the row it works (`row`) |
| Observatory | telescope pans | eyepiece alight |
| Deep Bore | bore head spins | lens in its ring (`lens`); the beam while boring |
| Latex works | press ram strikes | sheets on the racks, pale while drying, amber once dry (`hanging`, `dry_at`) |
| Grand assembly | press ram strikes | work lamp |
| Teleporter pad | halo ring turns | key in the socket (`key`); coils alight on a send |
| Reclaimer | press ram strikes | sludge in the tank (`sludge`) |
| Dissolving plant | agitator turns | acid in the sight tube (`acid.amount`); crystal alight |
| Fusion reactor | containment coil turns | plasma ring while `lit` |
| Daylight breeder | collector slats tilt | tritium vial (`tritium`) |
| Sintering furnace | press ram strikes | hearth alight |
| Cloning vat | incubator hoop rises and falls | sample on the reader (`sample`); the clone as tall as it is grown (`grown`) |
| RBMK (3 to 19; `hbm:formed/rbmk_<n>`) | — (the rods are the columns' own) | coping alight when hot; console lamp |

Still owed (art, not code): a working loop and particles of its own for each machine (rule 7; only the trip hammer
names them, #2614), and tiles for what the sheets lack: glass, water and brine, grain, milk, fish, meat, and a fire
for the Mill sheet (the dressings above stand in with the nearest tile of the era).

### The four eras

| Era | Acts | Materials | Trim | Example |
| --- | --- | --- | --- | --- |
| **Hearth** | 0-2 | Timber, wattle and daub, fired brick, rope, rawhide | Lashings, pegged joints, soot | Kiln, bloomery, fish weir, grain silo |
| **Mill** | 3-5 | Oak frames, iron straps, brass fittings, riveted copper | Rivets, banded hoops, painted lettering | Power loom, great cauldron, greenhouse, evaporation tower |
| **Foundry** | 6-7 | Steel plate, cast iron, glass gauges, pipe runs | Bolted flanges, hazard paint, pressure dials | Trip-hammer forge, gas-wash plant, Deep Bore, observatory |
| **Star** | 8-10 | Ceramic, gilt conduit, crystal, light | Inlay, glowing seams, no visible fasteners | Fusion reactor, teleporter pads, cloning vat |

**Pipeline:** a ChatGPT concept per machine (the docs/structures-from-models.md flow), modelled in Blender, exported as one baked
JSON body plus GeckoLib only for the moving parts (docs/bosses/README.md pipeline), texture sheet fitted to 16 px per
block. The trip-hammer forge is redrawn first as the proof.

**The pipeline as built (#2550, 2026-12-15).** A sculpt is a script, the source of truth, in `tools/multiblocks/sculpts/<machine>.py`:
boxes in model texels from `tools/blender/sculpt.py`, each with its era tile per face and at most one game turn
(±22.5° or ±45° about one axis). `sculpt.py` cuts every box at the block edges, so each face takes its tile one texel a
texel and the sheet's grain runs on across the machine (no mixels); a small detail (a dial, a fire door, a hub) can show
the middle of its tile instead. `blender -b --python tools/multiblocks/sculpts/run.py -- <machine>` builds the sculpt in
Blender, reads the models back out of the meshes (`block_export.read`, so a hand edit in the scene exports the same way)
into `models/formed/`, and renders four views to `docs/media/formed/<machine>.png` (`tools/blender/model_look.py`, which
also renders any block model from the command line). `python3 tools/multiblocks/sculpts/run.py --check` needs no Blender:
it fails on a missing model, a mixel, a missing tile, or a machine that `formed_models.py` still makes. A sculpted
machine leaves `formed_models.py`'s `MACHINES`; its form block (`model`, `body`, `signature`, `dress`) is kept.

The trip-hammer forge is the first: a cast-iron A-frame gantry with raking struts and knee braces, the hazard-painted
fulcrum beam carrying the helve's pillow blocks, the cast hearth with its fire door and coals, a centrifugal blower with
its duct and pulley, the cam wheel and tappet, a quench tank and an air gauge (49 elements); the hammer is a banded helve
with a pin boss, tappet plate, head and die (9). Not yet done for it: a ChatGPT concept sheet (the brief is written in
the sculpt's docstring instead), and GeckoLib, which the hammer does not need (`FormLook`'s `lift` moves it).

![The trip-hammer forge, sculpted](media/formed/trip_hammer_forge.png)

The kiln, bloomery, greenhouse and curing chamber followed (2026-12-15) as **families of sizes**: one module per
machine (`sculpts/kiln.py` and the rest, sharing `sculpts/_family.py`) reads each definition's pattern, so every size
fits its frame. They are authored in blocks at true size (`sculpt.Part`, `sculpt.octagon`) and shrunk into the model's
bounds by `sculpt.Frame`, and the definition draws them at that scale (`FormLook.Body`). UVs keep their true size, so
`block_export.check` judges them at their drawn scale. `run.py` writes the models, the form block's look keys and
`sculpts/forms.json`, which `formed_models.py` re-applies when a generator rewrites a definition. Kiln: an octagonal
bottle kiln, its damper rocking. Bloomery: a battered lashed shaft, its bellows pumping. Greenhouse: a pitched oak
glasshouse, its lantern louvres rocking. Curing chamber: a half-timbered smokehouse under thatch, its cowl turning.
`look_check.py` counts the bodies still to sculpt.

![The kiln, sculpted (size 5)](media/formed/kiln.png)
![The bloomery, sculpted (size 8)](media/formed/bloomery.png)
![The greenhouse, sculpted (9x9)](media/formed/greenhouse.png)
![The curing chamber, sculpted](media/formed/curing_chamber.png)

## Part 2 · Machine Controls

Point at a dial to read its value and unit on the machine. Point at the handle to see the current setting
and the one a click will choose. Use the plate with an empty main hand. The sliding handle switches between
**Run** and **Hold** directly. The upper stop runs, subject to the signal rule. The lower stop holds. Use the
rest of the plate for a closer look. Small plates keep the entire target for opening. The machine and the
world keep running while the plate is open. Hand operations, such as pumping the bellows and tapping the
taphole, still work at their parts.

### Reading the Plate

The lamp on a formed controller and the mark on its open plate carry the same symbol. The plate keeps the
machine’s material, dial order and switch direction. Its small drawing shows the frame from the southeast.
The diamond marks the controller. Point at a port, an upgrade or a job, or focus it with Tab, to mark its
location on the drawing. A fault with a known position is marked even before selecting the part.

The state mark and the reason stay above the selectors. When there is a location to show, select
the reason to look at the affected block. Select again to return immediately. **Run** and the redstone
setting stay within reach on every page that has them.

| View | What to look for | Action |
| --- | --- | --- |
| **Work** | Dials with exact figures, stock and capacity, work or recovery time, one job’s costs and yield, and output by minute | Load, reclaim, take finished goods, choose a supported recipe or operate a setting |
| **Ports** | Resource, part, direction or fitting condition, and signed X, Y, Z offsets from the controller | Sort by a heading, or select a line to mark the block on the actual build |
| **Jobs** | Products, stages, time and the cause of a stop | Filter to stopped orders or locate the current station |
| **Setup** | Core grade, effective slots including extenders, effects and trade-offs, upgrades above grade, open sites and crew | Locate a fitted block, preview open sites, assign or release a worker |

Only available views appear. Wide windows keep **Work** alongside the selected detail view. Each view keeps
its own scroll position. Left and right switch pages. Up, down, Page Up, Page Down, Home and End scroll.
Tab and Shift+Tab move focus. Enter activates a control and Space uses its secondary action.

Choose an item on the belt or use its hotbar key. Select an unlocked inventory slot to swap with the hand.
The **Inventory** latch (**Pack** on small screens) folds or unfolds the pack rows. Select an empty input to load it. On a filled
input, a click takes a stack if the machine permits it and a right-click adds the held stack. Shift-click
locks or unlocks a buffer when the machine supports that action. A faint item is a recipe guide. A filled
well shows the actual stack, including its components, charge, durability, rarity and item card.

### Drawing and Integration

**Dusk** supplies the common warm ground, gilt hairline, cream type and 18-pixel wells. The same four
materials in `Dusk` supply both the world face and the open plate. `DialFace` draws the same gauge in
the world, on a screen and in a Ponder lesson. `MachineSketch` projects the original blocks already synced
for unforming. It keeps the rotated offsets, so it needs no client recipe table or world scan.
Use `DuskSlots` for a slot in a
custom view. A native screen can opt into the same wells with `DuskSlots.register`. The adapter in
`exile-tinkers` waits for Mantle to position and cull slots and preserves the centers of empty pattern
slots. It leaves item transfer, tool selection and modifier details to their owners. Recipe samples use
the same `GhostIcons.drawSample` veil as native item hints.

`MachinePanelSource` or `MachineHost` supplies readings and declares the actions each buffer supports. A
declared capability and an action are separate contracts. The server checks the current host, player,
reach and live buffer permissions before acting. The paired panel channel uses protocol 3. A full open
establishes the baseline for ordered band updates. Crew availability belongs to one viewer. The Ledger
uses the same product list as the plate. See [Fittings and Inspection](multiblock-fittings.md) for the
connection contract and [#3821](https://github.com/cybersicilian/exilecraft/issues/3821) for paired checks.

### Station Hosts

The trip-hammer forge, kiln, bloomery, greenhouse and curing chamber use the same plate. The kiln’s plate is
over its hatch. Hold shuts the damper. The bloomery’s plate is on the front of its bellows ring. Hold shuts
the tuyere. The greenhouse stove carries its plate. Hold banks the stove and Vent opens the roof. On the curing
chamber the plate stands left of the door. Take chooses most-cured or cured-only for an empty hand.

IE's kept machines are not
FormedMachines, so they have their own host ([#2588](https://github.com/cybersicilian/exilecraft/issues/2588),
`compat/ie/IeFurnacePanel`): the **coke oven, blast furnace and improved blast furnace** carry a plate on the block a
hammer forms them from (the middle of the front) and open the panel from it. Their gauges are progress, the creosote
tank (coke oven) or the fuel's burn (blast furnaces), and the output; Flow takes and puts their stacks; Run/Hold and the
redstone rule stop IE's tick where it is (`MultiblockMasterPanelMixin`); Upgrades read the furnace's own blocks. A block
entity host's plate lives in the synced `exile_core:machine_plate` attachment (`BlockPlates`) and is drawn by
`HostPlateRenderer`. A formed machine reads its plate again as it loads, so one formed before its definition named a
control part gets a plate without re-forming. The **excavator** and **sample drill**
([#2591](https://github.com/cybersicilian/exilecraft/issues/2591), `compat/ie/IeExcavatorPanel`, `IeSampleDrillPanel`)
join them. The excavator's plate stands outward on the cell of IE's own redstone control (template 0,1,5); its gauges
are power, the vein under the wheel (what is left) and the wheel's swing to its next bucket, Recipe shows the vein's
ores, and a hold skips IE's tick and stills the wheel (`ExcavatorStateAccess`). The drill's plate is on its bottom
block's front; its gauges are power, the core's progress and the vein, shown only once the core is up so the drill
still names it; Flow holds the finished core (a click takes it), and a hold skips its tick (`SampleDrillPanelMixin`).
Starting a core stays the hand's use on the drill.

Crew ([#2583](https://github.com/cybersicilian/exilecraft/issues/2583)): a machine's crew works its **work cell**, the
first kept cell that is a station (the kiln's hatch, the bloomery's hearth; `MachinePanelSource.workCell` may name
another, or none). A hand put there works the station's verbs from its Work Crates, as at any station
(docs/station-work.md). The band shows a chip per hand working it (a click sends them back to their own work), then a
"+" chip per free townsperson within 16 blocks whom you could order (a click hires them there for your character). Both
go through Exile Command's WORK and RELEASE path, the roster's own, by Core's `api/CrewAccess`. A machine with no work
cell says it runs without hands.

Hosts ([#2556](https://github.com/cybersicilian/exilecraft/issues/2556)): the kit reads a `MachineHost`
(`multiblock/panel/`), never a formed machine directly, so anything can show the panel. A formed machine is one through
`FormedHost`, which reads its `MachinePanelSource` as before. A single block's panel keeps its settings and record in a
block entity attachment (`BlockEntityHost`), so no block entity needs a field for it. The kit finds the host at the
panel's cell again on every refresh: a block entity that makes its own (`MachineHost.Hosted`), else a finder registered
with `MachinePanels.addHost`, which is how another mod's machines join (IE's, [#2588](https://github.com/cybersicilian/exilecraft/issues/2588)).
As built: the **ladder benches** (workbench, engineering bench, grand assembly table) open theirs from a slate on the
bench's flank (`StationPanel`): State is the tier the room carries and what the next tier on that block lacks (its
workroom, or a part, ghosted at the bench); Recipe is what lies on the grid, else the last recipe, which a click lays
out again; Upgrades the bench's own four slots; Crew the bench; Record the crafts. The **kitchen** opens its panel from
the plate on the Cook's Table's front edge (`KitchenPanel`): the dish cooking or waiting (a click takes it), the dishes
the kitchen makes (a click puts one on the board), Run/Hold (Hold stops townsfolk starting dishes), Crew, Record. What
the room is stays on its room card (`house/RoomFacts`, #2454).

Plates on single-block hosts ([#2589](https://github.com/cybersicilian/exilecraft/issues/2589)): a plate can be smaller
than a machine's and sit on a part of the block (`MachinePlates.Mount`: scale, rise, inset), and a click counts only
on the plate itself. The bench's slate shows its tier and grid, read again whenever its tier is; the Cook's Table's
plate shows the dish's clock (moved on each second while it cooks), the appliance kinds and the dishes. Plates are
saved with the block entity, and any use or placing of a host reads its plate again, so one shows from the first
touch. The **smithy** (Exile Tinkers' `forge/SmithyPanel`, registered as a finder): a Tinkers' anvil on the smithy
ladder has a plate on the heel of its top showing the tier, the piece's heat and how much of the part is drawn; State
is the part forged, a piece too cold or too hard for the anvil, else what the next tier lacks; a click lifts the
piece; Record counts finished parts. The **lab** (`workshop/WorkshopPanel`, on any workshop table): a plate on a free
side of the Chemist's bench shows the batch, the appliances busy and the products waiting; Flow takes a waiting
product, Recipe starts a batch as the rack's card does, Run/Hold stops townsfolk starting batches, Record counts
batches finished. The **carpenter's shop** (`crafting/CarpenterShopPanel`): its hub, Chipped's carpenter's table, has
no block entity, so its panel state and plate live in the chunk (`multiblock/panel/CellHost`, the synced
`exile_core:machine_cells` attachment). The plate on the table's front shows the stations served, the shelves lent and
the room's size; Recipe lists each station's last recipe, a click laying one set out at that station.

### Works: one table for the base

A **Works** page in the Ledger (Ian's "tables over cards") lists every machine you own: name, place, state, rate,
what it lacks. Sort and filter by column (a reversible filter, applied at once), and one click on a row marks the
machine in the world with a beam or opens its panel if it's in reach. It reads from the same data the panel does.

As built ([#2553](https://github.com/cybersicilian/exilecraft/issues/2553)): the **Works** page sits in the Home chapter
(`ledger/client/WorksPage`) and shows once you own a machine. It is one table across the spread: the left page has
state, machine, place and what it makes; the right page has rate (output per minute over the Record's last five
minutes), what it lacks (the why-mark's wanted stack, else the why in red), upgrades fitted of slots, mark and panel.
It is sorted by state at first: starved, blocked, too hot, idle, working. A click on a column head sorts by it, and a
second click reverses it. The search line finds name, place, state, why, made and lacking items; filters are state
(or all stopped), within 128 blocks, and mine. A click on a row opens the panel within the panel's reach, else turns
the machine's beam on or off (`multiblock/works/client/WorksBeam`: a gilt column seen through walls, for you alone,
out after five minutes or when you get there). The index (`multiblock/works/WorksIndex`, world saved data) keys each
machine to its owner's character: forming (`FormService`) and placing a block that hosts a panel claim it, and opening
the panel of one nobody owns adopts it (machines from before the page). Housemates see each other's machines. A
machine whose chunk isn't loaded shows what was last seen of it; one whose cell is read loaded with no host left
drops off.

### Functional, in general

The rule for every screen from here: **a readout comes with its control**. If a screen tells you something you'd act
on, the act is one click from where it's shown. Today's gaps, to audit screen by screen once Ian picks: a Ledger recipe
that can't become a plan or a pinned shopping list; a bestiary page that can't track the creature; a town page that
can't assign a worker.

Ledger actions, as built ([#2555](https://github.com/cybersicilian/exilecraft/issues/2555)): a recipe slip's margin
puts it on the Plan (as before) and, one below, pins what the Plan lacks to the screen as a shopping list (a paper slip
at the right edge: the goals, then each thing still to gather with how many; a tick when nothing is lacking;
`ledger/client/PinnedList`, worked out by the same `PlanSheet` the Plan page reads). The Plan page's title carries the
same pin. A Bestiary page's eye, by the creature's name, tracks it: every one within 64 blocks wears a gilt eye over its
head, seen through walls, for that player alone (`bestiary/client/BestiaryTrack`). The town page does not exist yet
([#753](https://github.com/cybersicilian/exilecraft/issues/753)); its assign control lands with it, and meanwhile the
Command Post roster assigns.

#### The audit (2026-12-07, [#2554](https://github.com/cybersicilian/exilecraft/issues/2554))

Every Exile screen and Ledger page, asked one question: does what it shows sit one click from its act? A thing drawn
on a Ledger page opens what makes it through one seam, `LedgerRecipes.making(stack)` with the tip line
`LedgerRecipes.makingTip()`; a place goes to the Works beam (`WorksBeam.toggle`).

| Screen or page | Shows | Its control | State |
|---|---|---|---|
| Creation | species, background, looks, points | every pick edits in place | holds |
| Register (world list) | characters | Wake and Retire on each row | holds |
| Look | the look kit | each part edits in place | holds |
| Exile inventory | slots, blocked slots | a blocked slot says what opens it; the Ledger button | holds |
| Pack inventory | the pack's slots | the slots | holds |
| Hold (vehicle) | load, weight | the rows are the hold | holds |
| Shop | wares and prices | a tile trades | holds |
| Pocket (pickpocket) | their pockets | a slot takes | holds |
| Lock pick | the pins | the pick | holds |
| Talk | lines | numbered answers | holds |
| Name tag, House name | the name | the field | holds |
| Trial | the fight record | copy | holds |
| Deck crossing | the crossing | nothing to act on | holds |
| Tactical (Command Post) | the roster | assign on each row | holds |
| Atlas | landmarks | a list row brings its place to the middle | holds |
| Letter | the letter | none: a letter can't be answered yet | filed: answering is [#1698](https://github.com/cybersicilian/exilecraft/issues/1698) |
| Reckoning Board | the next boss | none: no way to find or track it | open (see the report on #2554) |
| Ledger: Recipes, Plan | recipes, goals | Plan, pin, more and less | holds (#2555) |
| Ledger: Bestiary | creatures | the eye tracks | holds (#2555) |
| Ledger: Keys, Packs, Game, Settings | settings | edit in place | holds |
| Ledger: Works | machines | a row opens the panel or marks the machine | holds (#2553) |
| Ledger: Brews | brews | bookmark, brew, card | holds |
| Ledger: Company | members | a member opens | holds |
| Ledger: Diary | days, places | a place opens the Places page | holds |
| Ledger: Library | books | reread | holds |
| Ledger: Self, Growth | attributes, perks | the draft link; Growth holds the picks | holds |
| Ledger: Body | a sickness's cure | was a drawn item; now a click opens what makes it (not the town healer, who is found) | fixed |
| Ledger: Home room | furnishings, "one more would" | was a tooltip; now each piece, and each missing one, opens what makes it | fixed |
| Ledger: Processes | inputs, outputs, stations | was a tooltip; now each opens what makes it | fixed |
| Ledger: History | which way a trailed site lies | was words; now a click stands the beam on the site | fixed |
| Ledger: Meals | what a meal gives | none needed: it is a record | holds |
| Ledger: town page | workers | not built | filed: [#753](https://github.com/cybersicilian/exilecraft/issues/753) |

## What this changes in earlier rules

- docs/multiblocks.md § Rules held: "no screen" becomes "parts for the hand verbs, the control part for the panel".
- docs/feedback.md: a machine panel is a Dusk screen (or its skeuomorphic skin, below), not paper.
- Ian, 2026-11-30, already asked for "skeuomorphic interactive menus" for machine settings. The open choice is
  how much of the panel is drawn as the machine's own brass plate and how much as a flat Dusk screen.

## Ian's picks (cards, 2026-12-06)

1. **Look kit:** all of it: own art in four eras, a silhouette and a moving part, state on the body, forming as an event
   with upgrades bolted on.
2. **Panel skin:** the machine's plate stands on it in the world for a glance (seen by everyone near), and using it
   opens the full panel as a flat Dusk screen.
3. **Works:** yes.
4. **Functional, in general:** all four: machine panels, an audit of every screen, Ledger actions, and panels for
   unformed stations and workshop rooms too.

Order: the framework (#2546, #2547) and the panel kit (#2552) first, proved on the trip-hammer forge (#2548); then the
other formed models (#2550), station and room panels (#2556), Works (#2553), and the audit and Ledger actions (#2554,
#2555).
