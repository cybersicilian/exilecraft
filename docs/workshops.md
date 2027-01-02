# Workshops: a room is the machine

The kitchen's Cook's Table rule (Cooking for Blockheads), made general for every craft (#1120). A workshop is a table
plus the appliances, counters and storage that touch it, or touch one that does, or stand anywhere in the same room
(Ian, 2026-12-06: "count blocks connected to other blocks (within reason) or in the same room"). The table reads the whole room, so
building the room is the progression. The recipe rack stands on the table for choosing (no screen opens); the work happens at the
appliances (docs/workshops-in-the-world.md).

## The rule

- **Appliance kinds come from block tags.** A block is in the workshop when it is in `exile_core:workshop/<domain>/appliances`
  (the kitchen keeps its older `exile_core:kitchen/...` prefix). Its kinds are the `exile_core:workshop/<domain>/<kind>`
  tags it is in, so any mod's block joins by tag alone. A joined block in no kind tag is a counter.
- **Touching or the same room.** A block joins when it touches the table or a joined block (faces, edges, corners),
  or when it stands in the table's room: its open space, or set in its floor, walls or ceiling. The room counts only
  when it is enclosed within 1,024 open cells (`WorkshopScanner.ROOM_MAX_VOLUME`); out in the open or in a bigger hall
  the touching chain alone does. A room-joined block brings in whatever touches it, and the domain's `max_blocks` still
  caps the whole.
- **Heat is a kind.** In a domain with `"heat": true`, a lit block (a campfire, a furnace) or one the heat ladder calls
  hot adds the `heat` kind while it burns.
- **Storage is a kind.** Chests and shelves in `.../storage` lend their items, as does the worker's inventory.
- **A recipe lists the kinds it needs.** A room missing one cannot make it. Each kind beyond the first makes the work
  faster (`speed_per_kind`, floored at `min_time_factor`).
- **Batch Time.** Every worker can use a stocked and equipped room. The recipe’s `ring` describes
  complexity. At level 99, practice saves 20% of the work on simple recipes and 40% at complexity 8.
  A physical crafting grid still needs its full footprint, tier and inlaid cells.
- **Use the table.** Right-click to stand up the recipe rack: lit cards can be made now, dimmed ones are one ingredient
  short; a pick starts the batch, a sneaking pick one batch per idle appliance (#1157). Use the retort standing on the
  top with an empty hand to make the last recipe again (#1842). The retort hops on its stand as a batch starts (a moving part). The work takes calories and time, and the worker earns XP in the recipe's skills
  (or the domain's).
- **The appliance works the batch** (#1156). A batch goes to an idle Core appliance of a kind the recipe needs; the
  appliance shows its first ingredient while it works and its products when done (#1161: the tub's crystals, the
  cupel's flash), until they are taken by hand, by a funnel or hopper, or into an *out* Work Crate touching the
  appliance or the table. A batch whose appliances are all other mods' blocks stays on the table and pops out on top.
- **Strokes speed it** (#1158). Using an appliance with a batch in takes `stroke` of its whole time off (twice that
  with an item in `exile_core:workshop/<domain>/tools`). A batch left alone still finishes in its full time.
- **The world speeds it** (#1159). The scanner adds condition kinds that start with `@`: `@water` on an appliance
  touching water, a filled water cauldron or a sink (`exile_core:water_sources`: Macaw's kitchen sinks, #2187),
  `@heat/<rung>` on a burning one. A domain's `boosts` turn conditions (and kinds such as `vent`, a chimney or hood)
  into time or smoke factors of at most 1. Conditions don't count as kinds
  for `speed_per_kind`.
- **Townsfolk work it** (#1160). The table is a `work/Workable` station: the lid sample of an *out* crate touching it
  names the order, *in* crates touching it lend ingredients, a stroke starts or speeds a batch, and finished products
  go to the out crate.

## Where it lives

| Piece | Path |
| --- | --- |
| Pure rules (flood fill, check, time) | `libs/exile-rules/.../rules/Workshop.java` (tested in `WorkshopTest`) |
| Domains | `exile/workshops/<domain>.json`: `skill`, `skills`, `heat`, `max_blocks`, `speed_per_kind`, `min_time_factor`, `yield_stat`, `stroke`, `boosts` |
| Recipes | `exile/workshop_recipes/<domain>/*.json`: `result`, `ingredients`, `needs`, `ring`, `seconds`, `calories`, `xp`, `first_xp`, `byproducts`, `smoke`, `perks`, `skills` |
| Tables and Core's own appliances | `workshop/Workshops.java`: a new workshop is one `table(...)` line |
| Table behaviour | `workshop/WorkshopTableBlockEntity.java` (plans batches, the rack host, the townsfolk station); scanning in `WorkshopScanner.java` |
| Appliances | `ApplianceBlock` (its `Look`: working and done particles, sounds), `ApplianceBlockEntity` (the batch, products, funnel output), `Batch`, `client/ApplianceRenderer` |
| The rack | `WorkshopRack.java` on the stump's `crafting/client/CardRack` and `RackPayloads`, through `crafting/RackHost` |
| Progression guard | `tools/progression/check_workshops.py` against `docs/progression/workshops-baseline.json` |
| Recipe viewer | one kind of recipe page per table (`CorePages`), with the kinds as tooltips (`exile_core.recipes.workshop.<domain>.kind.<kind>`) |

A recipe whose result or byproduct item is missing is skipped, so a domain can name optional mods' items. `smoke` is
air pollution added to the chunk per batch. `perks` maps a skill node id to `half_time`, `half_smoke` or `one_more`,
applied when the worker holds that node. `yield_stat` is a skill bonus: the chance of one more of the first result.

## Workshops today

| Domain | Table | Kinds | Skill |
| --- | --- | --- | --- |
| kitchen | Cook's Table | the kitchen's appliances (docs/kitchen-by-hand.md) | Cooking |
| lab | Chemist's Bench | `tub` (leaching tub), `hearth` (roasting hearth), `retort`, `cupel` (cupel hearth), `electrolysis` (the electrolysis cell, Act 3, #2294), `heat`, `power` (an electric appliance whose FE wire covers its draw), `storage`, `vent` (a chimney or hood) | Chemistry (docs/progression/chemistry-early.md) |
| apothecary | the Alchemy bench is the hub (Ian, 2026-12-03) | `cauldron`, `rack` (Twilight Forest's drying racks), `bench` (the Alchemy bench), `storage` (the reagent shelves) | Alchemy |
| carpenter | none: Chipped's carpenter's table is the hub | `bench` (the carpenter's table), `grid` (the crafting stumps and the workbench), `storage` | Construction |
| textile | none: Chipped's loom table is the hub | `loom` (the loom table), `vat` (Amendments' dye cauldron), `bench` (Let's Do's sewing kit), `storage` | Tailoring |
| arcana | none: the Arcana bench (a grid station) is the hub | `bench`, `grid` (the Arcana bench), `desk` (Iron's inscription table and scroll forge, Ars' scribe's table), `lectern`, `light` (candles), `storage`; bookshelves are counters | Arcana |

The smithy fits the same rule when it comes.

**Rooms around grid stations** (`crafting/StationRooms`): a workshop file with `grid_hub` serves the grid stations
tagged `workshop/<domain>/grid`. A station standing in a room that has the hub kind, or that is the hub, reads every
shelf of the room from its recipe rack. The carpenter's shop (hub: Chipped's carpenter's table) and the Arcana study
(#1185; hub: the Arcana bench itself, which owns magic's grid recipes, `exile/stations/arcana_bench.json`) use it.

**The apothecary** (#1184, `alchemy/Apothecary`, `alchemy/ApothecaryBench`) is Alchemy's multiblock station. Its hub
is the Alchemy bench (Ian, 2026-12-03, by card: "Bench is the hub"; it was the cauldron until then): the room is what
touches the bench, or touches a block that does, or stands in its room, by the same tags and fill (`Apothecary.room`). It has no
workshop recipes, and the cauldron and the bench stay hands-on: brewing is unchanged. Each part adds one thing, and
every help needs the bench in the room:

- **Cauldron:** the bench, used with an empty hand, stands up a recipe card per remembered brew (#1220) whose base a
  fresh cauldron of the room holds: bookmarks first, lit when the makings are in the pack or on the shelves, dimmed
  when not. A pick brews it there (the recipe card's own repeat); a sneaking pick fills every fresh cauldron of that
  base.
- **Shelves** (chests, barrels, crates, cabinets): a repeat, from the bench or at the cauldron, takes what the pack
  lacks off them; a brew held at the bench with no finisher in the off hand stands up a card per finish it can still
  take, and a pick takes the finisher off the shelves (a finisher in the off hand works as before).
- **Drying rack:** herbs it dried (item tag `exile_core:workshop/apothecary/dried`) pay Alchemy XP when taken, as
  much as a finish at the bench. Herbs hung up already dry pay nothing.

With nothing to list, the bench puffs dust at each part it found and shows what it still wants (a cauldron, a rack, a
chest), or, when the room is whole, the parts it has. The bench and the clay cauldron are both Act 0, so needing the
bench gates nothing. There is no still: Ian kept it cut (#762, #1082), and tincture fills from Create's ethanol.

**The carpenter's shop** (#1187, `crafting/CarpenterShop`) is a room with no table of Core's and no workshop recipes,
around Chipped's carpenter's table. The stumps and the workbench join it by tag, and so do chests, barrels and cabinets.
Its one help: at a stump or workbench in a shop, the recipe rack reads every shelf of the room, however far along the
wall, as well as the storage in the station's reach. Furniture and planks are made where and as before, and
Construction is paid per ingredient by the station, as before.

**The textile room** (#1188, `workshop/TextileRoom`) is a room with no workshop recipes, around Chipped's loom table
(#2413: the vanilla loom is cut). The table's top is Chipped's carving menu; a click on a side opens the banner loom
(`world/TableSides`), and each pattern woven pays Tailoring as before. The mason table's sides cut stone the same way
(#2411). Amendments' dye cauldron, Let's Do's sewing kit and storage join the room by tag. Its one help: an item dyed by hand at a dye vat in a room with a loom pays Tailoring
XP (the act `exile_core:dye_vat`, through `mixin/DyeVatMixin`). Mixing dye into the water pays nothing.

## Reuse and limits

The rules class knows no domain, block or mod, so another project can lift `Workshop` and the scanner's contract (kinds
from tags, a flood fill capped at `max_blocks`). Project-specific: the tag prefix, the calorie cost, Exile's skills and
the pollution ledger. The kitchen keeps its own table entity for grades and stamps, on the same rules; it has the rack,
and its batches stay on the table because its appliances are other mods' blocks.
