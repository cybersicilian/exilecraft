# Multiblock Appearance and Machine Controls

The [machine controls](#part-2--machine-controls) share their readings with the control plate in the world.
For the resource definitions and the offline texture press see [Machine Instruments](../tools/gui/machine/README.md).
[Connecting a Machine](multiblock-fittings.md#connecting-a-machine) lists the receiving and delivery parts.

The earlier [look study](media/gui/multiblock-look-mock.html) and its
[render](media/gui/multiblock-look-mock.jpg) cover the model kit. The control reference is the Sifter
and Sintering Furnace cabinet in [#3821](https://github.com/cybersicilian/exilecraft/issues/3821).

## Original Survey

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

### Using a Cabinet in the World

Walk up to the working face. You can see the state lamp, moving linkage and dials while passing.
Aim at a single panel to see the groups available on that machine. **Work** keeps the operating
face in view. **Resources** opens the input, power, fluid and output controls. **Automation**
contains automatic operation and tuning. **Diagnostics** holds **Dials** and **Checks**.
Choose a group to see its controls on the second row. Returning to a group restores the last
page you used there while you stay at the panel.
Aim at the controls to see the current product, quantity and progress. Timed batches also show
seconds remaining. On a single panel this stays under the tabs while you browse. On a joined
wall, look below the controls at the operating end.
The lower strip on a single panel names the part under your crosshair. A lit switch shows the last confirmed setting.
A machine can have permission to run and still be waiting for fuel, a signal or a clear outlet.

- Right-click any connected panel with an empty hand to enlarge the whole wall. Panels join
  along shared edges on the same machine face. Click the lever to switch between **Run** and
  **Hold**. Point at a gauge to read it. Use **More Controls** for settings and stock, then
  choose **Wall** to return. Press **Esc** to close the panel.
- Use an empty main hand. Hold **Alt** to magnify the face or to operate it while holding material.
  This lets you turn the Sifter with gravel in hand. Pointing away releases the close view.
- Use a button once. Lift a guard before pressing **Reset**. For a moving control, hold Use, move
  your aim and release over the face. A preview is a proposed setting. Wait for the latch or lamp.
- With **Alt** held, use the wheel over a dial or slider. Control selects larger steps where supported.
  Crouching leaves the face alone. Keep using ordinary tools and materials at the working parts.
- Use **Open** or a free part of the face for the full cabinet, stock, upgrades, keyboard controls and
  narration. This leaves the job running. A Tinkers station keeps its own slots and interactions.
- A commissioned defense post shows the last frame survey, ammo or fuel check, orders, recovery
  and a count of actions. Walk to a reported break to repair it. Orders belong to the Command Post.
  An empty fuel history has no readiness lamp.

### Reading With Skills

The shared mechanism and essential checks stay visible. Point at a device for the details your
character understands. Observation can reveal another discipline's interpretation earlier.
Engineering can explain reserve, losses and limits. Smithing can identify a treatment window. Alchemy
can explain a stage or a measured stability value. Mining can describe the charge or yield.
Logistics can identify the limiting supply, net throughput or estimated time left. A forecast is an
estimate based on the observed rate. A stopped or unmeasured rate cannot support a depletion time.
Players looking at the same machine can get different notes without changing its settings.

### Reading the Open Cabinet

The top rail carries the name, the state lamp and the reason. A triangle means working, two bars mean
stopped, and an exclamation points to a fault. When the machine reports a known location, press the
reason or **Locate** to see that part in the world. Press again to return early. Choose the name to
find the controller.

On **Work**, follow the job from intake to product. A dark sample shows the item the inlet expects.
A solid stack shows real stock. The engraved strip lists the cost, yield, period and any parallel jobs.
The pointer follows work or recovery. Select the recipe or rail for the full figures. When a well
contains several stacks, scroll over it or select its numbered tab.

- Pull or click **Run** or **Hold**. Turn the signal dial by clicking a label, using the wheel or dragging.
  **Always** ignores redstone. **Signal** requires power. **Invert** requires an unpowered machine.
  A dial marked **Automatic Transfers** controls transport at that station.
- On a hand machine, hold the listed material in your main hand and turn **Crank** for one stroke.
  The Sifter's rod rocks the screen during recovery. Automatic work drives the same mechanism.
  For a continuous supply, fill the inlet. The inlet and the player's hand are separate sources.
- The Sintering Furnace shows argon, energy and what one batch needs. The needle shows the level,
  the register below gives the exact reading, and the warning names the shortfall. The window glows
  while working. A cold window and a stopped pointer leave the recipe visible.
- The strip chart records output in minute bins. Its pen follows the newest bin. Point at a column to
  read its value. Total and peak cover the displayed interval. The chart uses each machine's own unit.
- **Feed** and **Eject** open or close automatic item access. Lit lamps mean open. Only supported
  controls have handles. A manual inlet or an enclosed process has a fixed label instead.
- Point at the model to highlight a port. Scroll to cycle overlapping ports, right-click to rotate
  and click to locate. Pointing at a table entry, well, job or fitted upgrade with a known position
  marks that part. A fault takes priority over the default inlet when the pointer is elsewhere.

| View | What It Shows | Direct Actions |
| --- | --- | --- |
| **Work** | The mechanism, dials, stock, recovery, batch, output history and inventory | Operate the machine, load or reclaim stock and collect products |
| **Process** | Additional supplies, stacks, queue and recipe choices | Select a recipe, order, load, collect or lock where supported |
| **Dials** | Pressure, heat, tank, flow, speed, load, net power, charge, output, cycle, signal and history | Inspect the scale, exact quantity, threshold or chart interval |
| **Checks** | Supply, outlet, ports, stage, reserve, interlocks, direction, wear and the fault tape | Page through flags and events, turn the model or locate a connection |
| **Tune** | The switches, wheels, limit stops and hand drive available here | Click, drag or step a setting, work a stroke or restore transport limits |
| **Ports** | Resource, part, connection, valve and signed offsets in world axes | Sort the table or select a row to mark the block |
| **Jobs** | Products, stages, time and the reason for a stop | Filter to stopped orders or locate the current station |
| **Setup** | Settings, grade, effective slots, trade-offs, upgrades above grade, open sites and crew | Change a setting, preview sites, find a fitting or assign a worker |

Only applicable tabs appear. Simple machines open **Process** through the rail without adding a tab.
Short tables retain the stock strip and pack. Long tables gain room for rows. **Run** and the signal
selector stay at the left. Each tab remembers its scroll position. Left and right change tabs.
Up, down, Page Up, Page Down, Home and End scroll. Tab and Shift+Tab move between actions.
Hold Ctrl while tabbing to include readings. Enter activates a control. Space uses its secondary
action where available.

Select a hotbar item or use its number key. Select an unlocked pack slot to swap with your hand.
Select an empty input to load. On a filled input, click to take a stack or right-click to add material
where available. Shift-click locks or unlocks a supported buffer. Item cards retain components, charge,
durability, rarity and modifier details. Faint upgrade examples come from the kinds and grade the
machine accepts. Select an empty socket to show fitting sites. Select a fitted block to find it.
Scroll over the sockets or choose the grade plate to see additional banks of four.

### Reading the Instruments

**Dials** follows the machine. Flow and balance show *net* change in stored mB or FE per elapsed
server tick. A dash while sampling means the first interval is still open. Simultaneous delivery
and consumption can cancel out. The pressure face names **Pollution Pressure** when measuring
the local air. The load face reports stock or the first usable inlet. Output counts recorded
products within the same window as the history pen. A hand cycle measures stroke recovery.

**Checks** compares a single batch with available supplies. An outlet lamp distinguishes a
closed gate from a full chute. Reserve compares stored energy with the recipe requirement.
Interlocks report the checks the machine exposes. Wear measures remaining durability on an
observed tool or the machine’s own wear reading. The tape records the opening state and changes
observed while the panel is open, keeping the latest twelve entries in game time. Select a long
list to advance three entries. Right-click to go back.

### Tuning a Connection

Use **Tune** to adjust a specific connection. Hover or focus a knob for its channel and step.
Drag a handle or roll the wheel to change one step. Shift takes a larger step. On **Fine Tune**
the outer rim is coarse. Select the upper or lower half of an individual digit to increase or
decrease its place. On a focused knob, Up and Down change the setting. Home and End go to
its limits. A light touch shows pressure. The latch follows the next accepted state, including
changes from a second operator. A hand drive uses the main-hand payment and the same obstruction
checks as a stroke in the world.

| Control | Effect on Direct Automation |
| --- | --- |
| Feed and Eject | Open or close item intake and collection independently |
| Feed Rate | Limit incoming items per server tick across all callers |
| Thumbwheels | Limit items removed per pull |
| Limits | Set the stock percentage that restarts intake and the percentage that stops it |
| Valve and Throttle | Limit incoming mB and FE per tick |
| Fine Tune | Bound a single tank or battery by percentage |
| Mixture | Set the item, fluid and power intake ceilings from left to right |
| Reset | Lift the cover and press again to remove custom limits. Machine mode and inventory stay intact |

Rates start uncapped. Zero closes that direction. Lowering the upper stop also lowers the
restart point if needed. Equal stops give a single ceiling. Each handler checks its shared allowance
at transfer time. A simulation spends nothing. Manual inventory operations, in-world recipes and
ports belonging to other machines keep their own rules.

### Drawing and Integration

**Dusk** supplies the warm ground, edge, gilt and shared inventory treatment. The cabinet scales with
the window. The game supplies the font, item models and item decorations. Use `DuskSlots` for a
custom view. Native screens opt in with `DuskSlots.register`. The adapter in `exile-tinkers` waits for
Mantle to position and cull slots, preserves empty pattern centers and leaves transfer and selection
to the native menu. Recipe hints use `GhostIcons.drawSample`.

`InstrumentBook` validates the resource definitions. `InstrumentDrive` follows readings and
`InstrumentPose` shares the part transform with its mechanical joints. `CabinetInput` provides
one set of targets for pointing, dragging, scrolling, keyboard use and narration. Initial pressure
gives immediate travel. Lamps, selector clicks, latching, seating and startup follow observed changes.
An unanswered request never counts as work. `MachineModel` draws the formed model with its
world rotation, or uses the station block or a projection of the synced footprint when needed.

`MachinePanelSource` or `MachineHost` supplies readings and declares available actions. The server
checks the open controller, player, reach, interaction permission and buffer rules before acting.
A full open establishes the baseline for ordered panel v4 updates, including the instrument band. A hand machine advertises its
stroke on the input buffer. Accepted upgrade kinds carry an optional item example in the hover
component. Crew availability belongs to one viewer. The Ledger uses the same product list as the plate.
Use matching Core, Frontier and Tinkers versions for the [paired checks](https://github.com/cybersicilian/exilecraft/issues/3821).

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

## Control Plate and Open Cabinet

The working parts still accept direct use. The plate gives nearby players a shared reading.
Opening it brings the instruments, stock, connections and controls together on the machine's own
Dusk cabinet. Shared instrument definitions apply to the formed machines, stations and rooms.

## Original Design Choices (2026-12-06)

1. **Look kit:** all of it: own art in four eras, a silhouette and a moving part, state on the body, forming as an event
   with upgrades bolted on.
2. **Panel skin:** the machine's plate stands on it in the world for a glance (seen by everyone near), and using it
   opens the full panel. The current cabinet follows [Machine Controls](#part-2--machine-controls).
3. **Works:** yes.
4. **Functional, in general:** all four: machine panels, an audit of every screen, Ledger actions, and panels for
   unformed stations and workshop rooms too.

Order: the framework (#2546, #2547) and the panel kit (#2552) first, proved on the trip-hammer forge (#2548); then the
other formed models (#2550), station and room panels (#2556), Works (#2553), and the audit and Ledger actions (#2554,
#2555).
