# Multiblocks: which working blocks are built from parts

Ian, 2026-12-05: "Immersive blocks become multi blocks?", then "this is the immersive engineering shit". He means
Immersive Engineering's way of building a machine. You lay out a frame of ordinary blocks in a set shape and strike it
with a hammer. The frame becomes one modelled, animated machine, and you work it by its parts. This page lists the
pack's diegetic working blocks and says, for each, whether it stays one block, becomes a formed multiblock, or climbs
from one block to a multiblock by tier. It also says which framework does the forming.

See [Fittings and inspection](multiblock-fittings.md) for fitting positions, specialist parts, hand strokes and structure checks.

Status: **decided** by Ian's card, 2026-12-05 (`docs/progression/design-calls-multiblocks.md`): the Exile
form step; the five ladder top tiers plus the built kiln and the bloomery; the Engineer's Hammer as the forming tool;
the trip-hammer forge first.

## Multiblocks by act

Start with one full layout. Before adding a size, identify what changes in play using the
[multiblock size principle](progression/README.md#multiblock-size).

Count each native formed family once when it enters progression. Variations with a shared
`form.group` (sizes, mirrored layouts and reactor grids) share one place. The minimum for
act *a* is **2 + ⌈a / 2⌉**, including Landfall at zero. Other technology mods and unformed
buildings add to what players can use.

| Act | Minimum | Formed families | New hand-fed machines |
| --- | ---: | ---: | --- |
| 0 | 2 | 2 | Sifter |
| 1 | 3 | 4 | [Ritual Cairn](crafting-stations.md#heartblood-circle) |
| 2 | 3 | 3 | — |
| 3 | 4 | 4 | Pulp Beater, Glazing Lehr |
| 4 | 4 | 5 | — |
| 5 | 5 | 5 | Ballast Breaker, Soul Winnower, Cinder Bath, Quartz Splitter |
| 6 | 5 | 5 | — |
| 7 | 6 | 7 | Relay Stripper, Soul Condenser |
| 8 | 6 | 6 | Descent Rig, Horizon Scope, Pearl Recovery, Charge Retort, Void Anchor |
| 9 | 7 | 7 | Vacuum Freezer |
| 10 | 7 | 7 | Escapement Mill Works, Ember Chimney, Storm Ground Works, Prism Veil Works, Starfire Temper Works |

The Act 7 [Catalytic Plant](catalytic-plant.md) uses power and Liquid Resonance to grow batches from a reusable sample.

The act Ledger describes each machine’s job. Hover a plan cell, material or key for its
source. Select the item to inspect its recipes. A working part goes in the controller
cell. Optional fittings go outside the finished machine.

**First screen on Landfall.** Save two flints from the Wake Hall barrels. Knap a Knife Blade
and a Pick Head with a Loose Stone. Shape a stump with the blade. Whittle one handle and
use two lengths of Cordage for a Tool Binding. Assemble the pick on the stump and mine
two cobblestones. Set a fresh oak log between them and use it with an empty hand while
standing to peel it. Above it, set a Sifter Mesh between two logs. For the screen, lay
two sticks above two more lengths of Cordage in the free square of the stump.

Strike the complete frame with a Loose Stone. With the gauge full, use three gravel on
the Sifter for one flint. The screen takes two seconds to reset before upgrades.

| Feed per Stroke | Catch |
| --- | --- |
| 3 Gravel | 1 Flint |
| 2 Coarse Dirt | 1 Gravel |
| 3 Sand | 1 Loose Stone with Exile Tinkers |
| 2 Mud | 1 Clay Ball |

Use the material in your main hand or load the inlet with one kind at a time.
The tray holds a single kind of catch. Clear it before switching products.
A short load stays in the inlet. The crank spends only the material in your hand.
See the
[materials and working faces](../tools/multiblocks/README.md) for the other parts.
Open a control plate with an empty hand to see the cost, result and recovery gauge.

The Ritual Cairn keeps the placed altar above its nine-block base. Four empty pots become
chalices for blood storage. The cairn reads the six wells, channels Resonance and gains power over
complete 5×5, 7×7, 9×9 and 11×11 foundations. Touch the basin for patterns and a live plan.

Each hand-fed frame has one default `form.process` in its multiblock JSON. Use its `input` with
at least `cost` in the main hand. A stroke pays out `count` of `output` or grants `effect`
for `seconds`. The machine then recovers for `recovery` ticks modified by work speed.
Existing Run/Hold, signal settings, upgrade slots and output records apply. A successful
stroke earns `exile_core:worked_frame` credit for the operator. The new goals wait for the
act root and are optional. Material dependencies still determine when a frame can be used.
The two Lens machines reclaim or grind dust. The Starfire alloy and clean-room steps remain.

Edit the pattern and mechanism in the definition, then run
`python3 tools/multiblocks/hand_models.py` to regenerate the body and moving part.
Add the objective in `tools/advancements/tabs` and run `python3 tools/advancements/gen.py`.
Verify with `python3 -B tools/advancements/test_act_multiblocks.py`,
`python3 -B tools/multiblocks/hand_models.py --check` and
`python3 -B tools/multiblocks/look_check.py --check`. The server test is
`HandProcessGameTest`. [#3716](https://github.com/cybersicilian/exilecraft/issues/3716)
tracks the combined pack check.

## What the pack has today

| Framework | Where | What it does | What it lacks |
| --- | --- | --- | --- |
| Exile Core multiblocks | `exile/multiblocks/*.json` (storehouse, factory hall); rules `libs/exile-rules/.../multiblock/MultiblockPattern`; `MultiblockControllerBlockEntity`, `MultiblockWatcher` | Data patterns with tags, any facing, add-on slots, a controller that rechecks the shape when a block nearby changes | **No forming.** The blocks stay as they are, nothing turns into one model, and the controller keeps watching its shape |
| Workshop rooms | `workshop/WorkshopScanner`, `exile/workshops/*.json` | A hub plus whatever touches it, kinds by tag, any shape, flood fill on use | A room, not a machine: no shape and no single model, on purpose |
| Station ladders | `exile/station_ladders/*.json`, `crafting/tier/` | The tier rises in place. Tier 4 needs parts touching the station | Tier 4 has no shape of its own: it reads as a bench with things next to it |
| Kiln and blast furnace | Core `pottery/`, `smelting/` | Built from walls of any size (1³ to 5³), a shaft of any height, glow on the bricks | Variable size on purpose |
| Immersive Engineering | the `immersiveengineering` jar; kept: coke oven, blast furnace, improved blast furnace, excavator, sample drill (DESIGN-CALLS § Immersive Engineering) | Hammer forming, one model per machine, the frame given back when broken | Its API ties each machine to IE's NBT templates and Java logic classes, and IE starts at Act 3 |
| Create, Oritech | their jars | Create machines are single blocks that the player composes into lines. Oritech has its own machine frames | Not ours to change (rule 1) |

## The proposal in one line

**Give Exile Core's multiblock patterns an IE-style form step, and use it only where a machine has a fixed,
recognisable shape: the top tier of each artisan ladder, plus the processing machines the processing-tiers session
defines.** Rooms stay rooms, hand-work stays one block, and IE keeps forming its own kept machines.

### How forming works (the framework)

1. **Data first.** A definition in `exile/multiblocks/` gains an optional `form` block: the forming tool (a tag), the
   formed model, and a name for each pattern key (`"A": "anvil"`, `"B": "bellows"`). Patterns, tags, facing and
   add-on slots stay as they are.
2. **Strike to form.** Use a forming tool on any block of a complete shape and it forms. On an incomplete shape the
   cue kit's `want` ghosts show the missing blocks where they go, the same ghosts every station uses.
3. **One machine.** The frame's blocks become invisible `formed_part` blocks. Each keeps the block it was (state and
   block-entity data) and where its master stands, in a small block entity that never ticks; the master, at the
   controller, holds the machine's data. A part that was glass or another see-through block lets light through, and a
   part that was a wall keeps the dark in. Interior cells (keys that match only air or anything) and `"keep"` keys
   are never replaced, so a kiln's hatch or a greenhouse's door stays the real block and keeps working. The master draws one model: a baked model for the still body, and
   GeckoLib only for the parts that move (the trip hammer's arm, the loom's heddles).
4. **Point at the part.** A use on the formed machine goes to the part under the crosshair. Its pattern key names the
   part, through the Part kit (`part/`, #1842). The step files' `part` field (`exile/station_steps`, docs/
   crafting-stations.md) is the same name, so a player, a townsperson and the Spacetime simulation drive the same
   parts. No sneak modes. The form block's `"control"` key (`"control": "shaft"`, or `{ "part": "shaft", "face":
   "south" }`) names the control part: its first cell carries the machine's plate (gauges in the world, everyone near
   sees them), and an empty hand on that cell opens the machine panel (`multiblock/panel/`, `ui/client/machine/`,
   #2552). The machine's behaviour fills the panel by implementing `MachinePanelSource`.
5. **Break to unform.** Breaking any part gives back every frame block except the one broken, which drops. This is
   IE's rule, so nothing is lost.
6. **Keep working at the built tier.** A tier-4 station whose shape is unformed or broken works as tier 3 (crafting-stations.md
   rule 6). Forming adds the top tier. Any builder can complete the shape and run it with the right supplies.

**Any hammer forms** (Ian, 2026-12-05: "I am not a fan of the engineer's hammer being needed, let's just make it any
hammer, and then get rid of the engineer's hammer"). The tag `#exile_core:forming_hammers` takes every hammer tag
(`#c:tools/hammer`, `#exile_core:tools/hammer`, the hammerstones), so the Act 0-1 kiln and bloomery form with the hammer a
player already has. **The Engineer's Hammer is cut.** Immersive Engineering's kept machines (coke oven, blast furnaces,
excavator, sample drill) form with any hammer too, through `compat/ie/AnyHammerForms`, which hands a hammer click to
IE's own multiblocks after Exile's form step has passed on it. An unformed kiln, bloomery or tier-4 station keeps working
as before.

**Why not IE's own API.** Writing each machine against IE's API needs a Java logic class and an NBT template per
machine, and a hard dependency on IE in Exile Core for machines that open before IE does. It also leaves the step
files and the Spacetime side unable to name its parts. Exile's patterns are already data, tested in `exile-rules`, and
read by tag. Forming is the one piece they lack. IE's five kept machines stay IE's. Its hammer is one of the forming
tools, and its look (one model, the frame given back) is the reference.

**Performance** (docs/performance.md). A formed machine is cheaper than the same frame left loose. One block entity
ticks, and only when its behaviour asks to; the parts never tick. The watcher stops tracking it, because only breaking one of its own parts can change
it. The still body is one baked model, and only moving parts animate, culled by distance. Forming is used for a
handful of top-tier machines per base, not for every bench.

## Modular expansions

Build the complete frame first. Select **Expandable only**, choose a machine and open its addition in the
[construction book](machine-services.md#construction-data-and-previews) for layer drawings, materials
and repeat distances. Keep the front of the drawing toward you. Count from the controller, including
its height. Expansion blocks stay in the world. Joined machines each need their own formed controller.
The first missing or unloaded section ends a run. A detached section becomes useful again when reconnected.

| Machine | What one addition does | Limit |
| --- | --- | --- |
| Windmill | A wool frame adds one block of sweep radius and 25% speed. Two courses of tower add 10% speed. Clear the disc and expose the hub to sky. | 2 frames and 3 tower sections |
| Storehouse | A loft or wing adds half the racked capacity. The original stockpile handles deposits and withdrawals. Take surplus out normally after downsizing. | 3 of each |
| Spring House | A lined shaft adds up to half the local groundwater rate. Humidity and nearby water cap the gain. The roof collects rain once. | 3 shafts |
| Fish Weir | A wing in running water adds one roll per lift. Every catch draws from the basket’s fishing grounds. | 3 wings |
| Curing Chamber | Each loft adds 9 chains with 4 hooks apiece. Use the panel for upper floors. Each floor uses its own climate. Dismantling a loft releases its cuts inside the chamber. | 3 lofts |
| Milking Parlour | Each pen adds four adults per round before upgrades, with troughs and a gate for the young. All pens use one rack. | 3 pens |
| Biogas Digester | Each vessel adds 64 feed capacity and one digestion job before upgrades. Allow an extra warm-up cycle per vessel. | 3 vessels |
| Gas Wash Plant | A rear pipe connects separate drums. Each uses local power and needs its own acid fitting to draw acid. | 3 links each way |
| Deep Bore | A gearbox links drills. An empty head uses the nearest fitted lens. Each needs its own laser, spoil output and well. | 3 links each way |
| Catalytic Plant | A copper-backed pipe shares Liquid Resonance and power. Each chamber keeps its own sample, feed, catalyst, research checks and output. | 3 links each way |
| Daylight Breeder | Each sunlit row converts one lithium per cycle. Two sunlit rows supply one standard fusion ring during daylight. | 5 rows added |
| Fusion Reactor | Stack rings above the base. Each ring costs one share of ignition and fuel and adds one share of power and buffer. Relight after changing the stack. | 2 rings added |
| Teleporter Pad | A deck adds three lanes. Leave the corresponding spaces free at the destination. Larger bodies cost more at both ends. Empty boats and minecarts require decks on both pads. | 3 decks |

Patterns live in `exile/bays/<machine>.json`. Coordinates use X right, Y up and Z toward the front.
`start` locates the first layer’s upper left and `step` offsets each repeat or the next controller.
Spaces are unrestricted. Explicit air must remain empty. Keys name exact blocks. Keep functional positions
in sync with their behaviour when changing a pattern, especially pen gates, chains, deck lanes and collectors.

## Plans: one viewer for every multiblock

Ian, 2026-12-05: "we do need a standard way to go ahead and actually start facilitating multiblock management - some
sort of blueprint viewer (ooh, can we use minetorio's blueprint system?)". Then, by card: **plans from Act 1**.
Issue [#2376](https://github.com/cybersicilian/exilecraft/issues/2376).

**J → Home → Multiblocks** opens a searchable list from Landfall through your current act.
Choose a machine by name or purpose, then use the size arrows and mirror switch where available.
Read the diagram from the bottom layer up, with the front facing you. Scroll over the diagram
to change layers. Hover a symbol for alternatives, the number to carry and a supply tip. Select it to open recipes. Blank spaces are unrestricted.
Leave cells marked **Leave clear** open unless using a listed alternative.

1. **Build by hand.** Select **Hologram**, face into the build and aim at the centre of its front edge.
   Press the journal key to pin, or sneak and press it to cancel. A double outline marks a blocked cell.
   The guide shows the lowest unfinished layer and accepts matching alternatives. Remove it with × beside
   Hologram. It is private. Large builds show nearby cells and a footprint. Use × to clear a guide
   that extends beyond your view. All guides clear when you disconnect or change worlds.
2. **Build with drones from Act 6.** Choose **Build with drones**, aim the hologram and press the journal key
   to order the build. Sneak and press it to cancel. Already pinned the layout? Stand by its front edge
   and select **Send to pin** in the journal. Both work with empty hands. A chime confirms the order.
   Hover the mark by the machine name for the job count or the reason an order failed.
   A supplied roboport in range sends construction drones to the missing blocks. Clear obstructions and
   fill unsupported cells such as water by hand. Strike the finished frame with a forming hammer where indicated.
3. **Act 6 upgrades Home → Multiblocks to Home → Blueprint.** The same machine list, size and
   mirror controls stay available. Hover icons for names and controls. The grid and cube switch
   between the current layer and an isometric view of the whole build, even on earlier guides.
   Drag the model to orbit or tilt, scroll to zoom at the pointer and right-drag to pan when zoomed in.
   Use ▼ / ▲ or Shift-scroll to hide or restore one top layer. Drag the layer bar to cut straight
   to a floor. The counter shows visible layers out of the total. Click the zoom percentage to reset
   the camera and restore the roof. The grid remembers its own layer. The pin and drones always use
   the full build. Dense previews group nearby blocks above 4,096 models (≈), keeping separate
   samples for each height so hidden roofs stay hidden. The grid and construction stay exact.
   Use **Copy code** to export to MineTorio.

   **Organize.** Click a saved build’s icon or the folder tool. Pick a new icon from its materials,
   your hotbar or the journal. Choose a folder or type a name and click **+** to create it and move
   the build. **Unfiled** moves it out. Empty folders disappear. Use the dropdown to filter and
   the star beside a build to favorite it. The star beside the dropdown filters favorites.
   These settings follow workbench edits and stay private to your server account.
   Old paper plans open the bookmarked machine. There is no paper plan recipe or held item requirement.
4. **Copy a structure.** Choose **Copy build**. Aim at opposite corner blocks and press the journal
   key at each. Sneak and press it to cancel. Both corners are included. Stay near the build while
   the server checks it. Protected or unloaded cells cancel the copy. A double outline marks a box
   beyond MineTorio's 512 wide, 512 deep or 64 high limits. Up to 1,048,576 placed blocks and 4,096
   distinct block states fit in one design. Air does not count. The server reports skipped cells.
   Copied layouts preserve orientation and leave empty spaces alone. Add fluids, unsupported machine
   parts, doors, beds and double slabs by hand. Containers start empty and powered blocks start fresh.
5. **Draw or edit.** Craft a Blueprint Workbench with four planks, two paper,
   blue dye and an electron tube. Use it, then choose **New blueprint** or **Edit** on a ◆ saved build.
   Paint with hotbar blocks. Right drag erases and middle click picks. Lighter cells show support below.
   Change layers above the palette. Use the four arrows under the grid to move the 16-block window.
   Save to the journal or confirm deletion. New drafts trim empty margins. Copies retain the selected box.
6. **Share a build.** In Blueprint, choose **Share** and search for a player on this server.
   **●** sends immediately to an online player. **○** queues an offer
   in their journal for their next login, even if you leave the server. Both players need Act 6
   and the selected layout unlocked. Offline offers wait for the recipient to reach that Act.
   Look for ◆ on Blueprint. A page turn signals a live offer.
   Choose **Save copy** for a private design, **Open** for the exact built-in size and mirror, or
   **Decline**. Offers survive logout. Changing or deleting the original withdraws an unsaved design.
   A saved copy stays yours. Sharing never starts construction or changes a pinned hologram.
   To prevent spam, you can have eight unanswered offers per recipient and send once per second.
   These limits apply only to outgoing offers. Your saved library has no design-count limit.

   Across servers, choose **Copy code** and send the resulting MineTorio M1 text to another player.
   The recipient copies that text and uses **Paste code** under Blueprint in Act 6. This imports one
   independent design, including its name, without granting access to either library. No blocks are
   placed until the recipient orders construction. Codes require compatible blocks in both packs.
7. **Extend the guide.** Add a definition to `exile/multiblocks`. Set `act` for the first act
   (defaults to `upgrades.act`). Sizes share `form.group`, with a `_mirrored` suffix on alternate layouts.
   Supply `<namespace>.multiblock.use.<group>` in the language file, using the definition path for
   ungrouped builds. Run `python3 -B tools/tests/test_multiblock_journal.py`.

Exile Core's `ConstructionPlans.resolve` selects the same blocks for the journal and MineTorio.
`FrameGuide` sends eligible layouts and alternatives only when the page opens.
`ConstructionOrders` sends the definition ID, site, facing and a preview consistency check.
`DroneOrders` resolves the server blueprint again, checks the act, reach and build rights, and posts
up to 32 missing ghosts per tick per player. Matching blocks and existing jobs stay in place.
Run `PlanGameTest` with MineTorio to check rotation, empty hands, stale requests, conflicts and robot pickup eligibility.

The optional `LedgerBlueprints` adapter keeps MineTorio out of Core. The server stores a separate
`data/exile_blueprints_<UUID>.dat` in the overworld for each owner, with no design-count cap.
The offline picker remembers account UUIDs and last login names in overworld saved data.
On upgrade it matches existing player data files against the local profile cache. Players without
a cached name appear after their next login. The server checks unlocks at delivery and acceptance.
Existing player-tag pages migrate on access. Unresolved legacy pages stay in the old tag.
Opening the journal sends names in batches and fetches geometry only for the selected design.
`Places` encodes the same delta offsets and palette indices as MineTorio. Uploads carry bounded
geometry only. The server validates every palette and offset, assigns a fresh revision, and resolves
orders against the authenticated player's own library. A workbench edit also checks the old revision,
reach and hotbar. Capture and drone preflight run in batches. Run `PlanGameTest` with MineTorio and
check two UUIDs, live and offline offers, migration, restart, copy codes and supplied roboports on a remote server (#3716).

## Block by block

Recommendation key: **One block** stays a single block. **Room** stays a workshop room (hub and what touches it).
**Pattern** stays an unformed Exile pattern. **Tier → formed** means tiers 1 to 3 are one block, upgraded in place,
and tier 4 is a formed multiblock. **IE** stays IE's own formed machine. **Elsewhere** is owned by another session.

### Hand-work and Act 0 (one block)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Knapping surface, carving | 0 | One block | The work is the hand on the piece. A frame would add nothing | — |
| Crafting stump | 0 | One block | Ian's card: the stump keeps its grid as it is | — |
| Clay forming, crucible and moulds | 0 | One block | Hand-shaped and portable. Finite early (rule 5) | — |
| Salt pan, drying rack, rod holder | 0 | One block | One verb each, placed anywhere in the camp | — |
| Pit kiln, charcoal pit | 0 | Pattern (as now) | A pit or a pile of any size, sealed by hand. Not a fixed shape | Core `pottery/` |

### Joinery (crafting-stations.md, #2136)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Workbench, engineering bench (tiers 1-3) | 1-4 | One block | General crafting on a grid, upgraded in place | crafting `tier/` |
| Grand assembly table (tier 4) | 7 | **Tier → formed** | A long table with a press and an arm over it. The press and the deployer become one shape that strikes a whole bill at once, not two blocks set next to it | Exile form |

### Smithy (#2132, #1186)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Stone and steel anvils, quench trough | 1-5 | One block | Tinkers' forge steps are hand strikes on one anvil | Exile Tinkers |
| Assembly bench, gunsmith's vise, grindstone, fletching table | 1 | One block | Hand-work at one place each | Exile Tinkers |
| Trip-hammer forge (tier 4) | 7 | **Tier → formed** | The clearest IE-style machine: hearth, bellows, a shaft and a hammer arm in one frame. Rotation drives the arm | Exile form, Create shaft input |
| Blast furnace (Exile bloomery) | 1 | **Formed** (Ian's card) | One template per shaft height, the tallest that matches forms. The formed model draws the glow by heat and shows the charge going down the shaft. The parts are the throat (charge), bellows (pump) and taphole (tap). Unformed it works as today | Exile form |

### Textile (#2135, #1188)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Loom table, floor loom, spinning wheel | 1-4 | One block | Hand strokes at one station | Chipped, Core |
| Power loom (tier 4) | 6 | **Tier → formed** | A frame of beams, heddles and a beam roll, driven by rotation. It reads as a loom from across the room | Exile form, Create shaft input |

### Apothecary (#2134, #1184)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Alchemy cauldron, clay cauldron, Alchemy bench | 0-1 | One block | The 3D brew map on the liquid is the work | Core `alchemy/` |
| Great cauldron (tier 4) | 6 | **Tier → formed** | Today "a ring of three cauldrons". Formed, it is one big copper vat on a brick firebox with a gantry ladle: one brew map, three times the batch | Exile form |

### Arcana (#2130, #1185)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Arcana bench, scribe's desk | 1-5 | One block | Hand inscription at a desk | Core |
| Observatory (tier 4) | 7 | **Tier → formed** | Put the crystal above the Orrery Mount and leave the sky clear. Read the dial for the moon phase before starting a night working. | Exile form |

### Rooms (stay rooms)

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Cook's Table kitchen, full kitchen | 1-4 | Room | Its appliances are Farmer's Delight's and others', each worked by hand. A formed kitchen would hide them | `workshop/` |
| Chemist's lab, full lab (tub, hearth, retort, cupel) | 0-6 | Room | Each appliance is its own hand verb (stir, rake, pull). The room is the machine | `workshop/` |
| Carpenter's shop, textile room, study | 1-5 | Room | Any shape the player builds. Ian: every process has its own workroom | `workshop/`, `StationRooms` |
| Clean room | 6 | Room | A sealed room of any size | Core clean room |

### Storage, industry and town

| Block | Act | Recommendation | Why | Framework |
| --- | --- | --- | --- | --- |
| Built kiln | 1 | **Formed** (Ian's card; the hatch is a kept cell, so its block entity keeps firing) | One template per size, 1³ to 5³, so the size is still the player's choice: the largest that matches forms. The model's bricks glow by heat. The parts are the hatch (load), firebox (fuel) and flue. Unformed it works as today | Exile form |
| Storehouse | 2 | Pattern (as now) | Any wall block may be a rack, and the inside is the stockpile. Forming would hide both | Exile pattern |
| Factory hall | 9 | Pattern (as now) | Ports anywhere in the shell, any shell material | Exile pattern |
| Coke oven, blast furnace, improved blast furnace, excavator, sample drill | 4-6 | IE | Already IE's formed machines | IE |
| Create machines, Oritech machines | 2-9 | As they are | Create's lines are the player's own multiblock. Oritech keeps its frames | Create, Oritech |
| Sawmill to factory, and the other tiered processing machines | 1-9 | **Elsewhere** (processing-tiers session) | That session sets which machines scale from one block to a formed multiblock. It should use this same form step, so the pack has one framework | Exile form |
| Spring House | 1 | **Formed** (Ian, 2026-12-11; #475 step 5) | GregTech's primitive water pump: a Rain Cistern in a stone curb with a pipe spout, posts and a roof. Endless water set by humidity, the one exception to the Act 7 rule. The cistern is its basin, so nothing is doubled | Exile form |
| Larder, ice house, smokehouse, well (designed, not built) | 1-5 | **Elsewhere** (food-systems session, #475) | Each could be formed from birth. Its owner decides | Exile form |
| Market stall, trade post, Work Crates, Town Ledger, turrets, wires, scrubber | 0-8 | One block | One verb each, placed many times | — |

**Seven conversions:** the top tiers of the joinery, smithy, textile, apothecary and Arcana ladders, plus the built
kiln and the bloomery (Ian's card, 2026-12-05). No new station: each gets a shape for something that already exists,
with its own verb. The rest stay as they are.

## Mekanism and Industrial Foregoing, formed

Ian, 2026-12-05, while this was being decided: "we also want industrial foregoing types [blocks] but I want you to make
multiblocks out of them", then "let's also consider mekanism ... I want you to multiblockify it, and of course, I want
it to be all part of the progression, either be its own tier or something like that - preserved in a way that gives
everything its unique place".

Both mods were audited job by job against the ledger, the way Immersive Engineering was (DESIGN-CALLS § Immersive
Engineering). Ian then chose by card:

- **Native, no jars.** Every machine below is built on the form step (#2298) and named for what it does, not for the
  mod that inspired it. Mekanism's assets may be reused where its license allows. Neither jar comes in. IF's machines
  run from screens and would add about 90 items to cut. Mekanism's separate gas network clashes with the pack's rule
  that gases are fluids.
- **Mekanism's ore chain is Act 6's own tier**, between Create's x2 (Acts 1-6) and Oritech's Act 7 chain. The
  processing-tiers session owns the ore ladder; its issue lands where those tiers say.
- **All four Mekanism set pieces** and **every IF-style machine offered**, including a second pass over the families
  first marked for cutting ("let's revisit those 35 families"). Asked again after the orchestration session recorded
  "borrow designs, earlier cuts stand", Ian chose "All 17 stand".

| Machine | Act | Its one verb | Inspired by | What stays beside it | Issue |
| --- | --- | --- | --- | --- | --- |
| Fish weir | 2 | Trap the fish of a river, by biome and season | IF marine fisher | Fishing net, crab trap, Tide | [#2354](https://github.com/cybersicilian/exilecraft/issues/2354) |
| Grain silo | 2 | Hold one crop in bulk, kept from rot, read on a gauge | IF black hole unit | Drawers, Create vaults. Keeps food by the existing rule: a container with its own factor in `Spoilage.rate(Storage, Container)` | [#2355](https://github.com/cybersicilian/exilecraft/issues/2355) |
| Milking parlour | 3 | Take a herd's produce without slaughter | IF rancher, feeder, baby separator | Husbandry's lower tiers (#316); reads the fed-today trough rule (#2357) | [#2350](https://github.com/cybersicilian/exilecraft/issues/2350) |
| Abattoir | 4 | Butcher penned livestock in bulk, no XP | IF mob crusher | Hunting by hand | [#2352](https://github.com/cybersicilian/exilecraft/issues/2352) |
| Biogas digester | 4 | Rot waste into methane | IF bioreactor | Diesel's biofuels, Biomass | [#2356](https://github.com/cybersicilian/exilecraft/issues/2356) |
| Stoneworks yard | 4 | Dress rubble into building stone in bulk | IF stonework factory | Masonry table, Create milling | [#2358](https://github.com/cybersicilian/exilecraft/issues/2358) |
| Evaporation tower | 5 | Distil brine up a heated tower (lithium) | Mekanism thermal evaporation | Salt pan, heated-mixer salt | [#2341](https://github.com/cybersicilian/exilecraft/issues/2341) |
| Gas-wash plant | 6 | Wash ore with gas: x3 with oxygen; its Act 7 grade takes acid for x4 (#2490 M10: one plant, not two) | Mekanism ore chain | Create x2, Oritech's Act 7 chain; the one ore ladder is processing-ladders.md § Ore | [#2340](https://github.com/cybersicilian/exilecraft/issues/2340) |
| Field gantry | 6 | Reap and resow a whole plot in one pass | IF plant gatherer and sower | Create harvester (reaps only) | [#2353](https://github.com/cybersicilian/exilecraft/issues/2353) |
| Deep Bore | 7 | Fit a cut gem or [material sample](catalytic-plant.md#extraction-with-the-deep-bore) to draw ore, crystals or fluid | IF laser drill, fluid laser | Oritech deep drill (Act 8, pure ore) | [#2347](https://github.com/cybersicilian/exilecraft/issues/2347) |
| Latex works | 7 | Cure plantation latex into plastic | IF latex processing | Oritech refinery | [#2351](https://github.com/cybersicilian/exilecraft/issues/2351) |
| Fusion reactor and daylight breeder | 9 | Ignite and hold a plasma, with tritium bred by the local sun | Mekanism fusion, solar neutron activator | CelesTech star power, Oritech fission | [#2342](https://github.com/cybersicilian/exilecraft/issues/2342): written (`power/fusion`), not compiled |
| Dissolving plant | 9 | Dissolve and recrystallise Moon ores into new metals (tungsten powder, aluminium) | Mekanism dissolution and crystallizer | No ore multiplier; sintering the tungsten into carbide is #1080's | [#2343](https://github.com/cybersicilian/exilecraft/issues/2343) |
| Teleporter pads | 9 | Send a body between two built pads, at a high power cost | Mekanism teleporter | Roads, trains, airships | [#2345](https://github.com/cybersicilian/exilecraft/issues/2345) |
| Greenhouse | 3 | Hold a climate: crops inside grow out of season, safe from frost and storms. One ladder (#2490 M8): lamps 6 (grow room LIT), sealed and filtered 7, sealed in vacuum 9 with hydroponic trays as its Act 9 upgrade part, grow without soil (#2348; IF hydroponic bed, plant fertiliser) | Ian's ask | Soil farming; the Simple Greenhouses trial (#872) is cut; the trays are the Acts 8-9 answer of the late food problem (#2359) | [#2381](https://github.com/cybersicilian/exilecraft/issues/2381), [#2348](https://github.com/cybersicilian/exilecraft/issues/2348) |
| Reclaimer | 9 | Reclaim waste into fertiliser, soil and water | IF sewer, composter, sludge refiner | — | [#2349](https://github.com/cybersicilian/exilecraft/issues/2349) |
| Cloning vat | 10 | Grow livestock or a critter from a genome | IF mob duplicator, via genomics | Breeding | [#2360](https://github.com/cybersicilian/exilecraft/issues/2360) |

**Defaults, not on the cards** (each can be reopened):

- **Osmium's verb:** contacts and pivots that never wear, the opposite of graphite's contacts, which do (#1507).
- **Fission:** Oritech's reactor stays Act 8's.
- **Food through the suit:** IF's meat feeder and Mekanism's nutritional liquifier become one small station (not a
  multiblock), part of space rations (#926).

**Upgrades are not cut** (Ian, 2026-12-05, after these cards: "implicit to all multiblocks I want you to go ahead and
allow them to be upgraded, sort of like oritech's system"). Every multiblock, formed ones included, takes Oritech-style
upgrades through its controller. See `docs/progression/design-calls-upgrades.md` (built by the multiblock-upgrades
session). That reverses this page's first cut of IF's range, speed and efficiency addons and Mekanism's upgrades.

**Cut** (no formed version):

| Cut | Rule |
| --- | --- |
| Enchantment machines, essence, resourceful furnace | No XP (rule 8) |
| Infinity tools, MekaSuit, Meka-Tool, jetpacks | No vanilla-style gear (rule 6); Tinkers, prefabs and implants own gear |
| Wither builder | It would farm a progression boss |
| Mekanism factory tiers | Stat tiers (rule 2): the formed frame is the tier |
| Mycelial and pitiful generators, Mekanism's generators, boiler, turbine, induction matrix | One fuel table (rule 7); power is the power ladder's |
| QIO, transporters, pipes, black hole controller | AE2, Create logistics |
| Digital miner, Mekanism crushers, sawmill, smelter, combiner, infuser, electrolytic separator, chemical plants, SPS | Each job has an owner (rule 1), or the combiner makes ore (rule 5) |
| Mob detector, stasis chamber, dissolution chamber, fermentation, potion brewer, spores recreator, fluid extractor | Each job has an owner (rule 1) |

## Order of work

| Issue | Piece | Blocked on |
| --- | --- | --- |
| [#2298](https://github.com/cybersicilian/exilecraft/issues/2298) | **The form step** in Exile Core: pure rules in `exile-rules` (form, unform, part lookup by key), then the `formed_part` block, the master's renderer, `#exile_core:forming_hammers`, and the hammer's ledger row moved to Act 1 | — |
| [#2299](https://github.com/cybersicilian/exilecraft/issues/2299) | **Trip-hammer forge**, the proof. Its parts are the plainest (hearth, bellows, shaft, arm), and the smithy's step file names them already | #2298 |
| [#2300](https://github.com/cybersicilian/exilecraft/issues/2300) | Power loom: written (`power_loom.json`, `workshop/PowerLoom`), not compiled | — |
| [#2301](https://github.com/cybersicilian/exilecraft/issues/2301) | Grand assembly table | #2298 |
| [#2302](https://github.com/cybersicilian/exilecraft/issues/2302) | Great cauldron: written (`great_cauldron.json`, `alchemy/GreatCauldron`), not compiled | — |
| [#2303](https://github.com/cybersicilian/exilecraft/issues/2303) | Observatory: written (`observatory.json`, `crafting/Observatory`), not compiled | — |
| [#2305](https://github.com/cybersicilian/exilecraft/issues/2305) | Built kiln, sized 1³ to 5³ | #2298 |
| [#2306](https://github.com/cybersicilian/exilecraft/issues/2306) | Bloomery, sized by shaft | #2298 |
| [#2381](https://github.com/cybersicilian/exilecraft/issues/2381) | Greenhouse, 5x5 to 9x9 at Act 3 | #2298 |
| [#2376](https://github.com/cybersicilian/exilecraft/issues/2376) | **Plans**: every multiblock as a MineTorio blueprint page, placed as ghosts and built by hand from Act 1 | #2298 for the formed machines only; the storehouse proves it now |

The seventeen Mekanism- and IF-style machines (table above) are each blocked on #2298 too.

Each machine needs a formed model and a GameTest that forms it, works one part and unforms it. Every definition that
forms now names a model (#2550): `tools/multiblocks/formed_models.py` writes each machine's still body, its signature
part and its state dressings from the definition's own pattern, as cuboid models in its era's sheet
(docs/multiblock-look-and-panels.md § The models as built), and `tools/multiblocks/look_check.py --check` fails a form
block with no model. A sculpted model from the 3D-models pipeline (docs/bosses/README.md) can replace any of them
later by taking its machine out of that tool. None has been seen in a client yet.

### Where the code is (2026-12-05)

The form step, the trip-hammer forge, the kiln, the bloomery and the greenhouse are written. They have been compiled
but not yet booted or GameTested.

| Piece | Code |
| --- | --- |
| Pure rules: which placement a strike matches, what is missing, which cells are parts, kept or interior | `libs/exile-rules/.../multiblock/form/` (`FormSpec`, `FormLayout`, `FormSearch`), tested by `FormSearchTest` |
| The `form` block of a definition | `exile_core/multiblock/form/FormTable` (its own reload listener, beside `MultiblockTable`) |
| Strike, form, ghosts, uses by part | `FormService`, `FormEvents`; unform in `FormUnform`; blocks `FormedPartBlock`, `FormedMasterBlock` (base `FormedBlock`, which holds the `clear` light state) |
| Behaviours | `FormedBehaviour`, registered by definition id in `FormBehaviours`; `KeptUse` hands a part's use to a kept block |
| Old shape scans | `FormedParts.originalState` reads a formed cell as the block it was (the kiln's and bloomery's scans use it) |
| Drawing | `multiblock/form/client/FormedMasterRenderer`, models under `assets/exile_core/models/formed/`, written by `tools/multiblocks/formed_models.py`; a body wider than three blocks is drawn at the form block's `"body"` scale, and `"dress"` draws state on it (`FormLook.Body`, `FormLook.Dress`) |
| The hammer tag | `data/exile_core/tags/item/forming_hammers.json`; IE's own machines through `compat/ie/AnyHammerForms` |
| Trip-hammer forge | `trip_hammer_forge.json` (a Create Shaft, Blaze Burner, Encased Fan, two stacked Hammer Trunnions, Gearbox and Mechanical Press on the Heavy Engineering frame); `exile-tinkers/forge/trip/TripHammerForge`; Create speed through `compat/KineticSpeed`. The anvil stands in front of the frame as a real anvil, so hand smithing runs unchanged |
| Kiln and bloomery | `tools/multiblocks/gen_kiln_bloomery.py` writes `kiln_1..5` (plus mirrored even sizes) and `bloomery_3..8`; `pottery/KilnForm`, `smelting/BloomeryForm`. Both have a formed model in the Hearth sheet (#2550: the kiln's chimney, damper and firebox fire; the bloomery's lashed stack and bellows), drawn brighter while the machine works or runs hot; `multiblock/form/FormedGlow` (#2305) lights the frame's own bricks only where a model is missing. `pottery/KilnFormGameTest` forms a 3³ kiln, fires a load through the hatch and firebox, unforms it and fires it by hand. The bloomery's charge is drawn sinking down its shaft while it works (`smelting/client/BloomeryShaftDressing`, from the kept hearth's synced charge; #2306), and `smelting/BloomeryFormGameTest` forms a three-high shaft, charges it at the throat, pumps it at the bellows ring, taps it at the hearth and unforms it (both written, not run) |
| Grand assembly table (#2301) | `grand_assembly.json` (the Grand Assembly Table between a Steel Block and a Gearbox. A Mechanical Press stands over the steel end and a Deployer over the gearbox); joinery.json's tier 4 is `"formed": "exile_core:grand_assembly"`, so the table stands at tier 4 only formed; `crafting/GrandAssemblyForm` (an empty hand on the press or arm works the grid's whole batch). `BenchTierGameTest.theGrandTableIsAMultiblock` forms it, inlays a ring 6 cell and unforms it to tier 3. Written, not compiled |
| Grain silo (#2355) | `tools/multiblocks/grain_silo.py` writes `grain_silo_5/7/9` (5x5 timber tower: roof Silo Meter fills, base chute draws, plate over the chute); `exile_core/food/silo/` (`GrainSilo`, `SiloStore`: one grain kind as a count, sealed by `Spoilage.Storage.SEALED`; `SiloPanel`: fill and age, Flow take/put/lock); grains are `#exile_core:silo_grains`. Written, not compiled |
| Fish weir (#2354) | `fish_weir.json` (a V of stakes across kept water cells, barrel controller, Weir Tripline above the barrel); `exile_core/fishing/weir/` (`FishWeir`: a lift every 2 min of Tide's roll through `NightLines.roll`, river fish only, from the chunk's `TrapWater` stock, in flowing water or a river biome; `WeirBasket`; `WeirPanel`: basket, stock, next lift, Run/Hold). Written, not compiled |
| Stoneworks yard (#2358) | `stoneworks_yard.json` (two Stone Feed Beds, mechanical saw controller, two mason tables on Metal Girders with an Andesite Casing plate; a kept Create shaft behind the saw is the drive; plate in front of the saw); `exile_core/stoneworks/` (`StoneYard`: a cut of 4 blocks at 16 RPM or more, faster with the drive; `StoneDressing`: the definition's rubble map, then the mason table's stonecutting recipes by Form; `YardStore`; `YardPanel`: Form bricks/polished/tiles, Run/Hold, Flow and Recipe). #2600: while it has work the yard loads its drive with 8 stress units per RPM (`compat/FormedStress` plus the `FormedStressMixin` on Create's kinetic block entity), so a weak drive overstresses and stalls; funnels, chutes and hoppers feed the bed and take from the tables (`YardItems`, on the general `multiblock/form/FormedItemFaces`). Written, not compiled |
| Lumber mill (#2332) | `lumber_factory.json` (two Sawhorses and two crafting stumps around the Mechanical Saw in an Andesite Casing frame with timber supports with a Saw Arbor behind the saw); `exile_core/lumber/` (`LumberMill`: a cut of up to 4 logs every 5 s, 400 FE a log, each cut to the panel's Plan by `Milling`, planks, slabs and sticks from the log's own recipes at the crank sawmill's yield plus sawdust, stacked on the tables by species; `MillPanel`: Plan boards/slabs/sticks/mixed, Run/Hold, Flow and Recipe; `MillItems`). The general pieces: `multiblock/form/FormedEnergyFaces` (FE faces on formed cells, with `Charge`, FE kept in the machine's data) and `multiblock/form/FormedStock` (a bed of one kind plus an output table; the yard's `YardStore` has the same shape). Rules: `rules/work/Lumber.LUMBER_MILL`, `rules/work/CutPlan`. Written, not compiled |
| Machine shop (#2337) | `machine_shop.json` (a bar rack of two bench vises, the crank drawing bench as the lathe (controller), two barrel bins on Steel Pillars with a Cut Steel plate; a Lathe Spindle behind the lathe is the power part; plate in front of the lathe); `exile_core/stock/` (`MachineShop`: a pass of up to 8 pieces every 5 s, 600 FE a piece, shared among the parts of the panel's Plan by `Machining`, plates, rods, wire and screws from the press's and rolling mill's own recipes and the filing rung; `ShopPanel`: Plan plates/rods/wire/screws/kit, Run/Hold, Flow and Recipe; `ShopItems`). An Enderic Laser above the lathe lets the rack accept plates and rods. Rules: `rules/work/Stock.MACHINE_SHOP`, `rules/work/PartsPlan`. Written, not compiled |
| Biogas digester (#2356) | `biogas_digester.json` (an Iron Sheetmetal or Industrial Iron shell with a Copper Casing controller. Keep the intake and outlet chests accessible. A Mechanical Pump, two Digester Valves and green glass serve the tank); `exile_core/power/digester/` (`BiogasDigester`: draws feed from the hatch, a unit every 20 s into 250 mB of ChemLib methane and sludge, bone meal every 4; `DigesterFeed`: composter chance or `#exile_core:digester_feed`, the definition's `properties.digester`; `DigesterPanel`). #2600: digestion runs at full pace at 30 °C and slows to a tenth at 5 °C or below (the room or climate at the valve, `RoomClimates`); unformed, the undigested load drops as rot. Written, not compiled |
| Milking parlour (#2350) | `milking_parlour.json` (a 5×2 stall row with three feeding troughs, a chest for the pails, a fence gate and a Milk Manifold above the front corner post); `exile_core/food/husbandry/parlour/` (`MilkingParlour`: a round every 30 s, fed adults only by `Livestock.fed`, one pail a day a milker through its own `mobInteract` with a fake hand, shearing through NeoForge `IShearable` with the rack's shears, eggs gathered from the stalls, the young put out past the creep gate; `ParlourPanel`: pails, herd fed, next round, Flow put/take). Written, not compiled |
| Abattoir (#2352) | `abattoir.json` (a 3×3 working floor inside two courses of Metal Girders. The rear chest sits between two cutting boards under three Carcass Trolleys. The controller is at the front right); `exile_core/food/husbandry/abattoir/` (`Abattoir`: a kill every 30 s of an adult `#exile_core:livestock` on the floor, never named, tamed, leashed or ridden, by `genericKill` so its own loot drops and no XP; `properties.abattoir.cuts` adds bone and fat; `AbattoirPanel`: stock, bin, next kill, Flow take). Written, not compiled |
| Field gantry (#2353) | `tools/multiblocks/field_gantry.py` writes `field_gantry_5/9/13` (a plot 5 wide; girder rails, seven Planter Carriages, a kept Create shaft drive and a kept chest either side of the brass-casing head, the controller with the plate); `exile_core/soil/gantry/` (`FieldGantry`: a row a pass at 16 RPM or more, ripe crops reaped by their own drops and resown from one seed, empty cells sown from the bin; `GantryCrops` (#2606): `CropBlock`s, `#exile_core:gantry_crops` (nether wart, `#minecraft:crops`, `#c:crops`), picked plants from `#exile_core:harvest/on_use` (berry bushes stay), and stems' fruit; a cell beside a stem is left bare; `GantryPanel`: row, bin, drive, Flow take). Written, not compiled |
| Reclaimer (#2349) | `reclaimer.json` (a glass settling tank, composter drum, three Reclamation Augers, Mechanical Press, two chests and a Fluid Tank on a smooth stone base. An Industrial Iron Block carries the front plate); `exile_core/soil/reclaimer/` (`Reclaimer`: draws the inlet, settles `#exile_core:sewage` into water, presses one product a cycle; `ReclaimerSpec`: `properties.reclaimer`; `ReclaimerPanel`: solids, water, charge, next, Press fertiliser or soil, Flow put). #2606: each pressing spends a quarter laser over a cycle from the charge an Enderic Laser keeps at the valve (`FormedBeams`, four pressings held); settling needs no power. Uncharged, the valve shows a missing mark with a laser arm's ghost, so reclaimers formed before this ask for a laser. Its tank pipes to any water tank in a sealed greenhouse's beds, which the hydroponic loop reads; toilets reach the inlet by hopper. Written, not compiled |
| Hydroponic trays (#2348) | No template of their own: `exile_core:hydroponic_tray` blocks stand in a formed greenhouse's beds (`greenhouse/HydroponicTrayBlock`, `HydroponicTrays`: registered by `RegisterEvent`, a crop on an unfed tray doesn't grow, a stage spends a dose; stems and `#exile_core:hydroponic_plants` stand in a tray too, #2632); `HydroponicLoop` runs from `GreenhouseBehaviour.serverTick` every 200 ticks, only sealed in vacuum, and doses trays from any water tank and fertiliser container in the beds. Written, not compiled |
| Deep Bore (#2347) | `deep_bore.json` (girder legs, Brass Casings and a Mechanical Drill under Tinted Glass. Keep the chest and tank at the foot accessible. Aim the laser at the Primitive Machine Core between two Drill Couplings in the roof); `compat/FormedBeams` (one beam sink for the formed master, by definition; the master is in `#oritech:laser_powered`); `exile_core/geo/bore/` (`DeepBore`: a cut spends its charge, lens set and taken at the lens; `BoreSpec`: `properties.deep_bore`, lenses by Apotheosis gem id or exact sample item; `BorePanel`). |
| Cloning vat (#2360) | `exile/multiblocks/cloning_vat.json` (a 3×3 vat three high. Preserve two air cells behind the iron door. Fit Culture Diffusers at both rear corners of the base. Use Sapphire Glass for the walls and place the roof Lumen Lens between the Resonance Coil and Basic Machine Core); `critters/vat/` (`CloningVat`: a sample on the reader, a netted critter or a `gene_swab` from `Genomes`, livestock and critters only; 8 `#exile_core:clone_feed` a clone, 12 steps of `STEP_FE` beam charge through `compat/FormedBeams`; born a baby in the vat; `VatPanel`; `CloningVatGameTest`). Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Teleporter pads (#2345) | `exile/multiblocks/teleporter_pad.json` (a 5×5 pad four high. Fit four Transit Resonators along the sides of the centre gem and Phase Windings at its four diagonals. Leave two layers of air clear over this square. The rear Resonance Coil receives the beam. Place the Logic Gate Lamp and Arcane Core at the front feet); `teleporter/` (`TeleporterPad`: any item set in the socket is the key, and two pads in one world keyed alike (item and name) pair through `PadIndex`, the world's saved list of keyed pads, a third on the key crossing them; a use on the pad sends every living body on it, never bosses, to the same place on the far pad; the sender pays `SEND_BASE_FE` (20 s of laser) a body plus `FE_PER_BLOCK` (a tick of laser) a block, the far pad `CATCH_FE` (5 s) a body, both from their beam charges through `compat/FormedBeams`, efficiency upgrades lowering both; `PadPanel`: charge, sends held, trip, Run/Hold; `TeleporterPadGameTest`). Same-world only, no portable teleporter. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Latex works (#2351) | `exile/multiblocks/latex_works.json` (a 5×3 base with Cauldron controller, fence racks, a Mechanical Press over a Depot with a Press Platen behind the press, a water tank and input and output chests); `latex/` (`LatexWorks`: hang a batch a rack cell from 4 latex and 250 mB water, dry `dry_ticks`, press a plastic sheet each for `fe_per_sheet` (1,000 FE) from the copper power block behind the press, each latex's bowl back into the output barrel (#2618); `properties.latex_works`; `LatexPanel`; `LatexWorksGameTest`). Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Evaporation tower (#2341) | `tools/multiblocks/evaporation_tower.py` writes `evaporation_tower_4/6/8` (3x3: steel sheet or block base around a kept hearth, copper-casing inlet valve as controller, glass stages over an open shaft, a Vapour Riser above the inlet, steel grate cap with the outlet pump); `exile_core/chemistry/evaporation/` (`EvaporationTower`: a cycle a second boils `Evaporation.rate` of the brine held, 25 mB a stage a heat rung, a salt a bucket and a lithium dust every four to the outlet; `TowerHeat`: Exile's `Heat` or Create's burner heat at the hearth; `TowerFaces`; `TowerPanel`: brine, heat, outlet, Run/Hold, Flow). The general pieces: `multiblock/form/FormedFluidFaces` (fluid faces on formed cells, with `Tank`, one fluid kept in the machine's data, in, out or both) and `multiblock/form/FormedTableFace` (a `FormedStock` table as a give-only item face). Rules: `rules/work/Evaporation`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Power loom (#2300) | `power_loom.json` (warp beam, casing frame controller, cloth beam, three Loom Heddles over them, a kept Create shaft behind); textile.json's tier 4 is `"formed": "exile_core:power_loom"`, so the loom table stands at tier 4 only against it; `workshop/PowerLoom` (yarn on the warp, a pass of 2 bolts at 16 RPM or more by `properties.power_loom.weaves`, the cloth beam a `FormedStock` table, 4 su per RPM while it has work); `workshop/PowerLoomGameTest`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Great cauldron (#2302) | `great_cauldron.json` (a kept Cauldron vat with a terracotta controller on the west, over a refractory firebox round a kept campfire, under an iron-bar gantry with a chain ladle); apothecary.json's tier 4 is `"formed": "exile_core:great_cauldron"`; `alchemy/GreatCauldron` (the vat bottles `properties.great_cauldron.batch` times the vials, read in `AlchemistCauldronBlockEntity.bottle`; the firebox feeds the hearth, the ladle ladles); `alchemy/GreatCauldronGameTest`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Observatory (#2303) | `observatory.json` (an Orrery Mount flanked by Resonance Stone and an Arcane Pedestal, with a Scry Crystal above the mount and a Daylight Detector over the Resonance Stone); arcana.json's tier 4 is `"formed": "exile_core:observatory"` beside the ritual brazier and the open sky; `crafting/Observatory` (the orrery reads the moon; the telescope refuses the night workings with the time mark by day, the missing mark under a shut sky; the workings stay `SkyWorkings`'); `crafting/ObservatoryFormGameTest`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Dissolving plant (#2343) | `dissolving_plant.json` (a Fluid Tank with a Reactor Energy Port above it, the Acid Impeller controller and two stacked Acid Sight Glass blocks); `chemistry/dissolving/DissolvingPlant` (ore on the washer; each dissolving takes `acid_mb` of `#c:hydrochloric_acid` from the tank's fluid face and `fe` from the port, and lays one dust on the column, a give-only item face: wolframite or tungsten ore to `chemlib:tungsten_dust`, bauxite to `chemlib:aluminum_dust`, by `properties.dissolving_plant.dissolves`; one for one, no multiplier); `DissolvingPlantGameTest`. The Moon's ores that feed it are #943's. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Sintering Furnace (#3294) | `sintering_furnace.json` (5×5 refractory rim around nine Sintering Elements, a front Sintering Die, industrial glass, a Reactor Energy Port over a Fluid Valve on the left, a Chute on the right and a Mechanical Press below the Gearbox); `smelting/SinteringFurnace` (powder on the press; each batch spends `argon_mb` of `#c:argon` and `fe` from the port to fire `properties.sintering_furnace.recipes` — 2 `superbwarfare:raw_cemented_carbide_powder` + 100 mB argon + 48,000 FE -> 2 `superbwarfare:cemented_carbide_ingot` — onto the chute, a give-only item face; drops the single-block CelesTech arc furnace route); `SinteringFurnaceGameTest`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Fusion reactor and daylight breeder (#2342) | `fusion_reactor.json` (a 5×5 ring with its centre clear. The Injection Lens sits between Lead Glass windows in front, the two Resonance Coils face each other across the rear half, and Accelerator Rings flank the rear wall between motors. Use the Fluid Valve on the left for fuel and the Reactor Energy Port on the right for power) and `daylight_breeder.json` (the Solar Collector between a Flux Shutter and a Silver Block, a Lumen Lens over the collector and two Daylight Detectors exposed to the sky); `power/fusion/FusionReactor` (an Enderic Laser fills its beam charge through `compat/FormedBeams`; an empty hand on the laser port lights the plasma for `ignite_fe` with tritium at hand; lit, it draws one tritium from the breeder against the fuel port every `burn_ticks`, makes `fe_per_tick` into a buffer and gives it out of the power port, pushed and pulled; out of tritium the plasma goes out) and `power/fusion/DaylightBreeder` (lithium, `#c:dusts/lithium` or `#c:ingots/lithium`, on the blanket breeds one tritium every `breed_ticks` while `LocalSky` puts the sun over the collectors and the sky over them is open); `FusionGameTest`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Curing chamber | `curing_chamber.json` places the Drying Beam in the centre of the 5×5 spruce roof above nine chains. The door stays usable. Each chain takes four cuts. Check the climate before adding a loft. |
| Catalytic plant | `catalytic_plant.json` uses the Sample Prism in the lower centre. Put the Catalyst Window at top right. Put the Chute above the prism. Face the wall with the LV Coil above the Fluid Tank on the left and the Mechanical Pump under the window on the right. See the [wall diagram and batch table](catalytic-plant.md#assembly). |
| Gas-wash plant (#2340) | `gas_wash_plant.json` (Scrubber Packing under an LV Coil, the Scrubber Drum controller under a Mechanical Pump and the Chute outlet on the right. The optional acid fitting uses a separate pump); `chemistry/gaswash/GasWashPlant` (raw ore or ore in the drum, `#c:raw_materials` or `#c:ores` that smelts; each wash takes `gas_mb` from the manifold's fluid face and `fe` from the port and lays its smelted metal on the chute, an item face: x3 with `#c:oxygen`, x4 with `#c:hydrochloric_acid` with an Oritech pump on the outer end of the manifold. The drum plate shows gas, charge and yield. Gas can be recovered through the manifold after removal. `properties.gas_wash`); `GasWashPlantGameTest`. Formed model, signature and dressings from `tools/multiblocks/formed_models.py` (not seen in a client). Written, not compiled |
| Greenhouse | `tools/multiblocks/greenhouse.py` writes `greenhouse_5x5/7x7/9x9` (a kept cauldron cistern in the front wall); rule `exile-rules/Greenhouse`; `exile_core/greenhouse/` (`Greenhouses.climate` is the one hook crops ask, from `FieldWater.frostHolds` and the Serene Seasons fertility mixin). `GreenhouseParts`: the cistern wets dry bed farmland, smoke at a lit stove, and the house judges the grow room's LIT, SEALED and FILTERED from its own beds and doors (`GrowRooms.installFormed`), so the Act 6 and 7 rungs need no room scan; `GreenhouseLadderGameTest` forms it by a real strike (#2381). Written, not compiled |

## Rules held

- **Skeuomorphic first, point at the part:** a formed machine's hand verbs are used at the part you look at, with no
  sneak modes. Its **control part** (a plate on the model, gauges in the world) opens its panel (Ian, 2026-12-06,
  docs/multiblock-look-and-panels.md, #2552). Every formed machine has its own art in its era's look (#2546).
- **One mod per job:** IE keeps its kept machines, Create its contraptions, rooms their rooms. The form step is one
  framework that serves every consumer.
- **Lean:** five tiers that already exist get a shape, and no new stations are added.
- **Soft gates:** an unformed tier 4 works as tier 3.
- **Performance:** formed machines tick one block entity and stop shape-watching.


### Sintering Furnace Materials

Face the die from the south. Set the power port directly above the argon valve on your left. Collect the ingots from the chute on your right. Leave the ram chamber clear.

| Part | New Construction |
| --- | --- |
| Refractory lining | Fireproof Bricks or Reinforced Blast Bricks |
| Supports | Metal Beams or Heavy Engineering Blocks |
| Modular supports | Duratium Machine Frames |
| Window | Industrial Glass |
| Hearth | Nine standard or tuned Sintering Elements |

Each element holds a graphite core between electrum leads. Build the die at the Grand Assembly Table. Place the sensor and processor between the magnetic coils, with a radiator on each side of the die plates. The sensor and radiators are crafting ingredients. They do not add a separate fluid port.

The modular Fusion Reactor also uses Duratium Machine Frames. The Machine Shop and Lumber Factory accept Steel Machine Frames or higher.

## Battery Ratings

The weakest base frame determines the tier. Each completed bank, including the controller, adds the same
capacity and transfer rate. The first eligible frame grade is tier one. Each higher grade adds one more
share of the starting capacity and rate to **every** bank. Capacity fittings can increase storage further.

| Battery | Frame | Banks | Capacity per Bank | Rate per Bank per Tick | Full Build Capacity | Full Build Rate per Tick |
|---|---|---:|---:|---:|---:|---:|
| Flywheel | Brass | 2 | 8,000,000 SU-ticks | 2,048 SU | 16,000,000 SU-ticks | 4,096 SU |
| Flywheel | Bronze | 3 | 16,000,000 SU-ticks | 4,096 SU | 48,000,000 SU-ticks | 12,288 SU |
| Flywheel | Steel | 4 | 24,000,000 SU-ticks | 6,144 SU | 96,000,000 SU-ticks | 24,576 SU |
| Flywheel | Cobalt | 5 | 32,000,000 SU-ticks | 8,192 SU | 160,000,000 SU-ticks | 40,960 SU |
| Flywheel | Duratium | 6 | 40,000,000 SU-ticks | 10,240 SU | 240,000,000 SU-ticks | 61,440 SU |
| Electrical | Bronze | 4 | 1,200,000 FE | 1,000 FE | 4,800,000 FE | 4,000 FE |
| Electrical | Steel | 5 | 2,400,000 FE | 2,000 FE | 12,000,000 FE | 10,000 FE |
| Electrical | Cobalt | 6 | 3,600,000 FE | 3,000 FE | 21,600,000 FE | 18,000 FE |
| Electrical | Duratium | 7 | 4,800,000 FE | 4,000 FE | 33,600,000 FE | 28,000 FE |
| Laser | Cobalt | 8 | 4,800,000 FE | 4,000 FE | 38,400,000 FE | 32,000 FE |
| Laser | Duratium | 9 | 9,600,000 FE | 8,000 FE | 86,400,000 FE | 72,000 FE |

Each direction has its own allowance, shared across all ports. At 20 ticks per second, a fully supplied
flywheel charges or discharges in about 3 minutes 15 seconds. Electrical and laser storage take one minute.
The flywheel draws the available spare stress up to its rating. A 32 RPM shaft reaches full intake with
enough stress capacity. A 16 RPM shaft reaches half the rating. The output turns at 32 RPM until its final
partial tick. At 200 SU-ticks per FE, a full Duratium flywheel holds 1.2 million FE of mechanical work
before conversion losses. A 16,384 SU source at 32 RPM takes about 12 minutes 12 seconds to charge it.

The electrical bank can charge and supply a load at once. The face rating and
the cable or machine on the other end can limit each transfer. A stock Enderic Laser supplies 128 FE of light
per tick. At that rate a full Cobalt reservoir takes 4 hours and 10 minutes to fill, and Duratium takes 9 hours
and 22 minutes 30 seconds. The reservoir spends only the light the destination accepts.
