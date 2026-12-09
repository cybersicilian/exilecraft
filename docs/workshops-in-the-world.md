# Workshops in the world

Ian, 2026-11-30: every craft's station is a Cooking-for-Blockheads room (the workshop mechanism, `exile_core/workshop`,
docs/workshops.md): a table, and the appliances touching it. Asked where those rooms could be more diegetic, he took
all six shared changes below, and added: "let's make sure that it doesn't affect early game (or any, but early game in
particular) progression".

Today the table does the work and the appliances only stand there: right-click steps through ghosts of what the room
can make, sneak-click starts it, a progress gauge runs, and the products pop out on the table. The six changes turn
that round. **The room sets the conditions; the work happens at the appliances.** One build in the mechanism serves
every workshop (the kitchen, the Chemist's lab, and the apothecary, Arcana study, smithy, carpenter's shop and textile
room to come).

## The progression guard

The changes are additive. None of them may make anything harder to reach, at any act, and Act 0 to 2 least of all.

1. **Nothing new is required.** Each change removes a cost, adds a second way, or speeds work up. No recipe gains an
   ingredient, an appliance, a tool or a block it has to have.
2. **The old way keeps working.** A table with no rack still steps through ghosts on right-click. A water bucket still
   counts where touching water now also does. A batch whose appliance is another mod's block (Farmer's Delight's stove)
   stays at the table as it does now.
3. **Strokes speed, never gate.** A batch left alone finishes in the time it takes now. Each stroke takes time off.
4. **Heat stays as it is.** Recipes that need heat still take any lit fire; a hotter fire (furnace, bellows) only
   speeds them.
5. **Smoke control is optional.** A chimney or hood lowers the pollution a smoky recipe makes. Nothing needs one.
6. **The kitchen's dishes are unchanged.** It gains the rack, the done signals and workers like every workshop.

`tools/progression/check_workshops.py` holds this. For every workshop recipe it works out the *need act*: the latest
act among its table, its appliance kinds, its ingredients and any world block it requires, each at its earliest by the
ledger. It fails when a recipe's need act is later than its result's act (`late`) or later than in
`docs/progression/workshops-baseline.json` (`raised`). On main it already finds three kitchen dishes placed before their ingredients and a Cook's Table
with no ledger row ([#1162](https://github.com/cybersicilian/exilecraft/issues/1162)); they are recorded in the baseline as they stand. Each change lands with the check passing and the baseline
unchanged. Rewrite the baseline only with Ian's say-so.

## The six changes

| # | Change | Builds on | Done when |
|---|---|---|---|
| [1](https://github.com/cybersicilian/exilecraft/issues/1156) | **The batch sits in the appliance.** Leaching liquor in the tub, a glowing charge on the hearth, a flask under the retort's spout. Products come out of the appliance that made them. The table plans and checks. Only Core's appliances hold batches; another mod's appliance leaves the batch at the table (guard 2). | Workshop scan, a block entity and renderer per Core appliance | A lab batch shows in its appliance and comes out of it; a kitchen dish still comes out of the Cook's Table |
| [2](https://github.com/cybersicilian/exilecraft/issues/1157) | **A recipe rack on the table.** Lit cards are what the room can make now, dimmed ones are one ingredient short. Picking a card lays the ingredients out on the table's grid, so what is missing shows. Fewer clicks than stepping through ghosts, which stay as the fallback. The rack is the stump's, so it is already at hand in Act 0. | `crafting/RecipeRack` | A rack beside a workshop table lists its recipes; picking one lays it out and starts it |
| [3](https://github.com/cybersicilian/exilecraft/issues/1158) | **One stroke verb per appliance.** Stir the tub, rake the hearth, pump bellows at the fire, tap the retort. Bare hands always work; the alchemy paddle or the bellows strike harder. Strokes cut the time left (guard 3). Skills and perks act on strokes. | `food/kitchen/Handwork` strokes, the alchemy paddle and bellows | Stirring a tub batch finishes it sooner; leaving it alone finishes it in today's time |
| [4](https://github.com/cybersicilian/exilecraft/issues/1159) | **The world as conditions.** A tub touching water or a filled cauldron stands in for a water-bucket ingredient (the bucket still works). Heat comes in rungs from `heat/Heat`; a hotter rung is faster. Candles light the Arcana study. A chimney or hood carries a smoky recipe's smoke up and lowers its pollution. | `heat/Heat`, irrigation, `pollution/PollutionData` | Potash runs with the tub in water and no bucket; a furnace under the hearth is faster than a campfire |
| [5](https://github.com/cybersicilian/exilecraft/issues/1160) | **Townsfolk and Create can run it.** Each Core appliance is a `work/Workable` station: offer the inputs, stroke, take the products. Work crates touching the room feed it and take the products, so a hired worker or a Create line runs the code a player runs. | `work/Workable`, work crates, haulers (docs/station-work.md) | A townsperson works a lab batch from a crate to a crate |
| [6](https://github.com/cybersicilian/exilecraft/issues/1161) | **Done shows in the world.** The cupel's silver flashes when it is ready, crystals crust the tub's rim, quicksilver beads in the receiving flask, steam stops. These replace the progress glance as the main signal; the glance stays for a look at the time left. | `cue/Cue`, the appliance renderers from 1 | Each Core appliance shows a finished batch without a gauge |

## As built (2026-11-30)

All six are in the mechanism (docs/workshops.md § The rule), the lab uses each, and the kitchen has the rack.
`WorkshopWorldGameTest` covers the batch in the appliance and taken by hand, a left batch keeping its time and strokes
taking time off, water halving the tub's time, the rack's lit and dimmed cards, and a townsperson working an order from
an *in* crate to an *out* crate. The Cook's Table is a townsfolk station too
([#1233](https://github.com/cybersicilian/exilecraft/issues/1233)): an *out* crate's lid sample orders the dish,
a stroke starts it from the *in* crates, and the dish waits on the table, graded at the worker's Cooking level, until
the worker takes it into the *out* crate (`CooksTableWorkGameTest`). By design the kitchen's batches stay on the Cook's
Table (its appliances are other mods'); Core's appliances still wear placeholder models (#1189).

## Per workshop

What each room adds on top of the six, for when it is built. Each keeps the guard: other mods' blocks join as
appliances by tag before Core makes one (rule 1), and no existing hands-on station is folded into a table.

| Workshop | Hands-on work | Built on |
|---|---|---|
| Chemist's lab (art: [#1189](https://github.com/cybersicilian/exilecraft/issues/1189)) | Stir the tub as the liquor boils down, then scrape the crystals. Rake the roasting hearth. A flask under the retort. Pull the cupel when it flashes. The flame test (#1122) at the lab's fire, the shard bath (#1123) in the tub. | ChemLib's items |
| [Apothecary](https://github.com/cybersicilian/exilecraft/issues/1184) | The alchemy cauldron stays as it is: hands-on already (paddle, ladle, bellows, the brew map). As built: the Alchemy bench is the hub (Ian, 2026-12-03; until then the cauldron was). Its rack lists the remembered brews the room's fresh cauldrons can follow, and a pick brews one there; Twilight Forest's drying racks dry herbs in the room for Alchemy XP; the shelves lend a repeated brew its makings and a held brew its finish. No still: it stays cut (#762, #1082). | Core's cauldron and Alchemy bench, Twilight Forest's drying rack |
| [Arcana study](https://github.com/cybersicilian/exilecraft/issues/1185) | A lectern and open tome, an inkwell filled with the lab's iron-gall ink, candlelight, quill strokes to scribe; some workings at night or under a moon phase seen through a window. | Ars Nouveau's scribe's table and apparatus by tag |
| [Smithy](https://github.com/cybersicilian/exilecraft/issues/1186) | Anvil strikes, a quench trough, bellows at the forge, the grindstone. Tinkers owns smelting, casting and building tools, so the smithy adds only hand steps Tinkers lacks; whether it is a room of its own is Ian's call. | Tinkers, the blast furnace's bellows |
| [Carpenter's shop](https://github.com/cybersicilian/exilecraft/issues/1187) | A sawhorse (saw strokes for planks), a lathe on a Create shaft, a glue pot over heat. As built: Chipped's carpenter's table is the hub (no table of Core's); the stumps, workbench and shelves join by tag, and the rack at a stump or workbench in the shop reads every shelf of the room. No sawhorse, lathe or glue pot yet (each a new requirement). | Chipped's carpenter's table, the stumps and workbench |
| [Textile room](https://github.com/cybersicilian/exilecraft/issues/1188) | A spinning wheel by crank, treadle or Create; a loom where the cloth grows a stroke at a time; a dye vat that shows its colour, with mordants from the lab; a drying line. As built: the vanilla loom is the hub (no table); Amendments' dye cauldron is the dye vat (it shows its colour already), and dyeing there in a room with a loom pays Tailoring. No spinning wheel, mordants or drying line yet (each a new block or requirement). | The vanilla loom, Amendments' dye cauldron, Chipped's loom table, the Tailoring skill |
