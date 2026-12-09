[← Friendsgiving 2027 design bible (index)](../01-design.md)

## What the pack removes, and what replaces it

Each removal has a replacement that fits the rest of the pack, so nothing leaves a hole. Exile Core does most of the replacing, with config and data packs for the rest.

| Removed | Replaced by | Notes |
| --- | --- | --- |
| Vanilla XP: orbs, levels, the XP bar | Exile Core skill XP and player level | Nothing drops orbs. The bar shows the skill you last trained. |
| XP costs (enchanting, anvils, Apotheosis) | Resonance, a fuel made by Arcana machines | The bridge turns Apothic Enchanting's level cost into Resonance. Anvils lose XP costs; repair is Tinkers repair. |
| Mending, Bottle o' Enchanting, the grindstone's XP | Tinkers repair and Smithing perks | Mending leaves the enchantment pool. |
| Create: Enchantment Industry's liquid XP | Liquid Resonance | Same machines; the fluid comes from Resonance machines, not from mobs. |
| Vanilla tools, weapons and armor | Tinkers gear with Apotheosis on top | As the plan's gear rule says. |
| Emerald trading (the emerald stays as a gem) | Copper, silver and gold coins and diamond chips | The villages thread owns prices. Create: Numismatics' own coins are hidden; its machines stay, on the four coins (#507). |
| Chests holding blocks | Stockpiles and storehouses for blocks; chests for everything else | See "Storage" below. |
| Infinite water and lava sources | Finite fluids, wells and pumps | See "Finite world" below. |
| Free automated farms | Farms that need soil, feed, space and upkeep | See "Finite world" below. |
| A full inventory from the start | An inventory that grows with the acts | See "Inventory" below. |
| Nether portals | The Descent under the Sunken Foundry | As the plan says. |
| Chunk loaders (Mekanism's anchor upgrade, FTB Chunks force-loading, any Create chunk-loading addon) | Towns and Outpost Deeds, paid for by the economy | The villages thread owns it. A town keeps its area loaded by tier; a Scribe's Outpost Deed binds a remote chunk for daily coin upkeep. Unlocks once a town reaches village tier with a Scribe (about Act 2). |

### Storage

Placeable blocks take real space, as in Eco. Chests, barrels, shulker boxes, placed backpacks, Create vaults and AE2 cells hold only items you can't place. A worn backpack is carried inventory and carries blocks, like your own rows. Blocks go in two places:

- **Stockpiles.** A marked floor area where blocks stack as real blocks, a few high. Small stockpiles come at Act 0, and bigger and taller ones come with Construction levels.
- **Storehouses.** Multiblock warehouses from Act 3 that hold blocks densely, but still take up floor space in proportion to what they hold.

AE2 and Create reach blocks only through a stockpile or storehouse: an AE2 storage bus or a Create funnel on one. AE2 still indexes and autocrafts blocks, but they always sit somewhere in the world. This is the villages thread's proposal, and we keep it, with two additions from Ian (28 Nov 2026). Drawers count as stockpiles: Storage Drawers holds blocks densely, and every drawer needs Resonium to make, which gates the space it saves, so drawers arrive at Act 3 with refined Resonium. Compacting drawers, the conversion upgrade and the void upgrade are allowed. And from Act 7, Resonium-tuned AE2 cells can hold blocks too.

**Storage grows with the acts.** Each step lets you hold more and reach it from further away. Blocks are always in the world somewhere.

| Act | Blocks | Items | Craft from nearby |
| --- | --- | --- | --- |
| 0 | Small stockpiles, 2 high | Baskets and wooden crates | Storage within 4 blocks of the station |
| 1 | Bigger stockpiles, 3 high (Construction) | Iron-bound chests | 6 blocks |
| 3 | Storehouse multiblocks; Create funnels and belts on stockpiles | Create vaults | 10 blocks, and anything on the same storehouse |
| 4 to 5 | Create logistics (packagers, frogports) between storehouses | Create logistics | Any storehouse linked to the station |
| 7 | AE2 storage buses on stockpiles and storehouses | AE2 drives and cells; Resonium cells hold blocks | The whole AE2 network, from a linked station |
| 9 | Dimensional storehouses (space tier), still holding real blocks | AE2 quantum links | Across dimensions |

### Crafting

Crafting happens at physical stations, as in Eco, and each station belongs to a skill. The vanilla crafting grid stays, but each station has its own grid, inlaid on its work surface, and that grid is a progression of its own (see The grid, below). Beside the station hangs a rack of recipe cards. Cards you can make right now, from your inventory and the storage in reach, light up; cards you're one ingredient short of show dimmed. Look at a card and its ghost fills the grid; click it to pull the items in, and sneak-click to fill as many as you can afford. Picking a card happens on the station itself, not in a menu (see Skeuomorphic first).

| Station | Skill | Makes |
| --- | --- | --- |
| Workbench (Act 0) | Construction | Basic tools' handles, baskets, the first stations |
| Carpentry bench | Construction | Wood parts, furniture, frames |
| Masonry table | Construction | Cut stone, bricks, chiseled blocks |
| Loom and tailoring table | Farming | Cloth, rope, bandages, backpacks and their upgrades |
| Kitchen stations (Farmer's Delight) | Cooking | Meals |
| Forge, anvil and Tinkers stations | Smithing | Gear, through the forging step |
| Engineering bench | Engineering | Create parts, machine parts, multiblock controllers |
| Arcana bench | Arcana | Resonance parts, flasks, enchanting materials |
| Survey desk | Exploration | Maps, bestiary pages, survey tools |

How skills shape it:

- **Levels unlock recipes.** A recipe needs its station, its act's materials, and a skill level.
- **Levels make crafting better.** Higher levels cut craft time and material cost, as Eco's do, and give a chance of better quality where quality exists (Tinkers parts, furniture value, meal nutrients).
- **Stations improve too.** Upgrade modules from later acts speed stations up and cut costs, and a station in a good room works faster, so the home score matters here too.
- **Every craft trains its skill.** Crafting is a main source of skill XP, multiplied by meals × home like everything else.

**Other mods' recipes.** Every shaped and shapeless recipe in the pack is assigned to a station, by mod and output tag, in one data file; a test fails if any recipe has no station. Create's own machines (presses, mixers, mechanical crafters) still work, since they are physical stations already.

**Automation versus hand crafting.** Create's mechanical crafters and Oritech's assemblers work recipes at their base cost, with no skill bonus. Early on, crafting by hand with a good skill level beats automation; later, upgraded machines catch up and win on volume. Automation stays possible but never trivial, as the finite-world rules want.

Exile Core builds the station menu and craft-from-nearby, since no existing mod does both with stations and skills. EMI stays as the recipe viewer, and it shows each recipe's station and skill level.

**Crafting in the world, not in menus.** The menu is for choosing what to make. Making it should happen in the world, with Minecraft's own tricks wherever they fit:

- **Stations are built, not crafted.** The bigger stations are multiblocks you assemble from blocks and parts: a carpentry bench is a sawhorse, a bench and a tool rack placed together; the forge is a stone hearth, a bellows and an anvil in reach; the Arcana bench is a lectern, a Resonance coil and a glass focus. A station that's missing a piece still works, but slower and with fewer recipes, so building it out is an upgrade path you can see.
- **Things happen on the block.** Items placed on a station show on it, and the work is animated: the saw cuts, the hammer falls, the loom shuttles. Tinkers casting, Create's deployers and the forging step already work this way, and our stations follow suit.
- **In-world recipes.** Some recipes are actions, not menu picks: dropping items into a cauldron of liquid Resonance, quenching a hot blade in a water trough, a lightning rod striking a prepared copper frame, beacon-style pyramids that tune what stands on them, and boss summons built as small altars from placed blocks.
- **Structures as recipes.** Rituals and multiblocks check their shape in the world, as Ars Nouveau's rituals and Immersive Engineering's multiblocks do, and the Ledger shows a ghost outline of what to build.

This also makes crafting part of building: a good workshop is a room full of real, working stations, and that room's quality speeds them up.

#### The grid

Every crafting grid starts small and grows one cell at a time, so the cells you own decide which recipe shapes you can make.

- **Your own grid is one cell.** The 2x2 grid in your inventory becomes 1x1. It handles one-ingredient recipes. The first of those turns a log into a crafting stump.
- **Every station's grid starts at 2x2 and can grow to 6x6.** It grows in rings: ring 3 completes the 3x3, ring 4 the 4x4, and so on up to 6. Ring n holds 2n − 1 cells, so the full 6x6 is 36 cells.
- **You buy cells one at a time.** A new cell must touch one you already own. A recipe fits when its shape, slid anywhere on the grid or mirrored, lands only on owned cells. Buying three cells across the top lets you make wide recipes such as beams and rails. Buying three down the side lets you make tall ones such as tools and poles. You choose which comes first, and you get both in the end.
- **The station sets the cap.** The bigger the grid, the more sophisticated the multiblock it needs.

| Grid | Largest | Built as | From |
| --- | --- | --- | --- |
| Your inventory | 1x1 | Always there | Act 0 |
| Crafting stump | 3x3 | A log, crafted in your own grid | Act 0 |
| Workbench | 4x4 | A multiblock: bench, sawhorse and tool rack | Act 1 |
| Skill stations (carpentry, masonry, loom, forge, Arcana bench, survey desk) | 4x4, or 5x5 when fully built | Their multiblocks, above | Acts 1 to 5 |
| Engineering bench | 5x5 | A multiblock with a Create-driven vice and press | Act 4 |
| Grand assembly table | 6x6 | A large multiblock with powered parts, rated in kW | Act 7 |

**What a cell costs.** Each cell costs coins, and the cells of higher rings also need the station's skill level and a part from that station's act:

| Ring | Coins | Skill level | Part |
| --- | --- | --- | --- |
| 3 | A few copper | None | None |
| 4 | Silver | 20 | One part from the station's act |
| 5 | Gold | 45 | One part from the station's act |
| 6 | Platinum | 70 | One part from the station's act |

Ring 3 is within reach on the first day. Rings 4 to 6 come with technology and progression. A station keeps its cells when it is broken and moved, because they are stored on its controller.

**Recipes grow with the rings.** A recipe's size marks its tier:

- Act 0 to 1 basics fit in 2x2 or 3x3.
- Act 2 to 4 machines need ring 4.
- Act 5 to 7 work needs ring 5.
- Gear from the Reaches and the Stellar Cannon need ring 6.

Bigger recipes also ask for more distinct parts, and each act's recipes are designed so that two or three cell layouts are worth building. Most third-party recipes keep their own 3x3 shapes. Their key items (machines, multiblock controllers, gear parts) are rewritten into larger patterns in one recipe file per mod. Exile Core's `exile_core:shaped` recipe type allows up to 6x6, and EMI shows each recipe's shape and whether your grid fits it.

**Automation follows the same shapes.** Create's mechanical crafters already build any shape physically, so every large recipe is also registered as mechanical crafting, at base cost. A Factorio-style assembler takes a pattern, and its grid must be at least the recipe's ring. The rules live in `CraftGrid` in `libs/exile-rules`, with tests.

#### Broken, not gone

Nothing breaks into nothing. When an item's durability runs out, it stays in your inventory, marked broken, and does nothing until it is repaired. Tinkers' tools already work this way, and Exile Core extends it to everything else that wears out: accessories, implants, armor, shields, shears, fishing rods, vehicle parts and flasks (a broken flask is cracked and empty). A vehicle that is wrecked stays in the world as a wreck, which you can repair or salvage.

Repair happens at the station of the item's skill:

- Metal goes to the forge and anvil (Smithing).
- Cloth and leather go to the loom (Farming).
- Implants, machines and vehicle parts go to the engineering bench (Engineering).
- Resonant items go to the Arcana bench (Arcana).

Repair uses the item's own materials, so chemistry decides what each fix needs, and it trains the skill. Repairing a broken item, rather than a worn one, takes a little off its maximum durability. A high skill level reduces the loss and, at the top, removes it.

### Production lines and research (Factorio on top of Create)

Automation and progression after the first acts work like Factorio, built on Create's physical machines: you design production lines, ratios and throughput matter, and research is fed by what your factory makes.

1. **Learn by hand first.** Crafting an item by hand at its station enough times (fewer with a higher skill) writes its pattern into your Ledger. Without a pattern, a machine can't make it. Hand-forging and skill stations always come first, so automation is earned.
2. **Assemble with machines.** Patterns go into assemblers: Create's mechanical crafters and deployers, our Assembler multiblock, and later Oritech's assemblers. Inserters are Create's mechanical arms, belts and chutes, and long-haul logistics are Create's trains, as in Factorio. Machines work at base cost, as the crafting section says.
3. **Research with science.** The Artificer's Lab, a multiblock, consumes research kits that your lines produce, one kind per act: brass kits (Act 1), Shardglass kits (2), gearwork kits (3), foundry kits (4), echo kits (6), star kits (7), seal kits (8) and orbit kits (9). Research unlocks machine upgrades, faster assemblers, productivity and speed modules (Eco's upgrade modules), and automated versions of each act's recipes.
4. **Bosses gate tiers; research fills them in.** A boss core opens an act, and research inside that act turns its hand recipes into lines. Research never skips a boss.
5. **Ratios are visible.** Every machine shows its rate, and the Ledger has a factory planner that totals inputs, outputs, stress and pollution for a selected area, so you can balance a line the Factorio way.
6. **Pollution comes with scale.** Lines pollute in proportion to throughput, and depletion limits raw input, so a bigger factory needs scrubbers, recycling and new ground. As in Factorio, heavy pollution draws attacks: hostile raids from the region's monsters, tuned with the Terraria-track thread.
7. **AE2 comes late.** AE2 autocrafting arrives at Act 7 and uses the same patterns, so it organizes a factory you've already built rather than replacing it.

### Wiring instead of redstone

Most vanilla redstone content goes, and a Terraria-style wiring system replaces it.

- **Wires live inside blocks.** You lay wires with a wrench through any block, in four colours (red, blue, green and yellow), and they're hidden unless you hold the wrench or wear a wiring lens. Colours don't mix, so four circuits can share a wall.
- **Triggers, actuators and logic.** Triggers are levers, buttons, pressure plates, timers, sensors and Create's readers. Actuators toggle a block between solid and passable, and any wired machine, door, piston or lamp responds. Logic gates and gate lamps work as in Terraria.
- **Redstone is the hidden carrier.** Under the hood a wire carries a redstone signal, so vanilla doors and pistons and Create's redstone-reading blocks respond without changes, and Minecraft's own tricks still work where they fit.
- **Removed:** redstone dust, repeaters, comparators and observers, plus hoppers in favour of Create's funnels and chutes. Redstone ore stays as an ore, and the dust is a crafting material for wire and electronics.
- **On the map:** the wrench, red wire and switches at Act 1; all four colours, timers and actuators at Act 3; logic gates and Create's redstone links as wireless wiring at Act 4; and compact circuit boards later, with [Create: Circuit Board](https://github.com/cubypig/Create-Circuit-Board) (NeoForge 1.21.1) as a candidate.

No 1.21.1 mod does Terraria's in-block wiring, so Exile Core builds it. Power stays separate: FE runs on the energy wires, and rotation runs on Create's shafts.

**Energy wires.** FE has one carrier: energy wires on Ender IO's conduits, in the same four colours (red, blue, green and yellow). All four share one block and never join, so four power networks can run through one wall, hidden behind facades and shown by the wrench like signal wires. They arrive at Act 3 with Crafts & Additions' first electricity, carry 10,000 FE/t each, and replace Oritech's and CelesTech's cables; the rest of Ender IO (its machines and its item, fluid and redstone conduits) is cut. Signal wiring stays Exile Core's own, above.

### Vehicles

Vehicles carry goods and do work, as in Eco, and you build them yourself. There's one vehicle family: animal-drawn carts from [AstikorCarts Redux](https://modrinth.com/mod/astikorcarts-redux) early on, then vehicles built block by block on [Create Aeronautics](https://modrinth.com/mod/create-aeronautics) (NeoForge 1.21.1, 1.3.3), which builds cars, trucks, planes and airships as physical contraptions. [Create: Vehicle Surplus](https://github.com/PhlompfDev/CreateVehicleSurplus) (MIT) adds fuel tanks, a differential and a gearshift transmission. Create Aeronautics uses its own Simulated Project License, which we check before it goes in.

| Act | Vehicle | Does |
| --- | --- | --- |
| 0 | Hand cart (planned) | Carries a small stockpile of blocks; costs calories to push |
| 1 | AstikorCarts Redux animal and supply carts | Larger loads, pulled by livestock that needs feed |
| 1 | Mounts and pack animals | A plain saddle anyone crafts (leather over cordage, a copper nugget); tamed, chested donkeys, mules and llamas count as nearby storage; [Horseman](https://modrinth.com/mod/horseman) keeps a horse where you leave it; a horse walking a [Create Horse Power](https://modrinth.com/mod/create-horse-power) mill turns a shaft before water wheels |
| 3 | Steam tractor (built on Aeronautics) | Pulls work heads: plow, seeder, harvester |
| 4 | Skid steer and excavator | A digging bucket and a loader, for moving earth and mining |
| 5 | Create trains | Bulk haulage between storehouses and towns |
| 7 | Trucks and cranes on diesel or FE | Fast long-haul, lifting heavy loads |
| 8 | Airships | Cross the map and reach the Starfall craters |
| 9 | CelesTech rockets | Orbit and the Moon |

**Skills, not a new skill.** Engineering sets a vehicle's top speed, fuel use and how much its frame can carry. Each work head uses the skill of its job: a plow trains and scales with Farming, an excavator bucket with Mining, a crane with Construction. Body and attributes matter too: a hurt arm slows a crane operator, and a heavy load drains stamina on a hand cart.

**Vehicles follow the rules.** Cargo beds hold blocks as a moving stockpile, and cargo boxes hold items. Engines burn fuel and pollute in proportion to work. Work heads deplete the soil and the ground like your own hands do. Vehicles show on the factory planner and count as stations for craft-from-nearby when parked.

### Inventory

Your inventory grows with the acts, so carrying more is something you earn. The growth is the backpack (Ian, 28 Nov 2026: "Backpacks can be accessories, we do like Sophisticated Backpacks"): one Sophisticated backpack, worn in the Curios back slot, is the one system that grows what you carry. It takes the back, not the chest, so Tinkers armour still goes on the chest; the back holds a backpack or wings, not both. Pocket perks open more of your own rows too.

| When | Slots | From |
| --- | --- | --- |
| Act 0 | Hotbar plus one row (18) | Your start |
| Act 1 | A second row (27) | The Backpack (9 slots): leather, string, iron and the Tuned Core, sewn at the loom |
| Act 4 | A third row (36, vanilla's full inventory) | The Iron Backpack (18 slots, 2 upgrade slots), made with the Keeper's Crucible |
| Act 7 | A fourth row (45) | The Diamond Backpack (27 slots, 4 upgrade slots): brass and a Nether Star |
| Act 9 | A fifth row (54) | The Netherite Backpack (36 slots, 6 upgrade slots): Prometheum and dimensional pockets |

The copper and gold backpacks fold into the next tier, and stack upgrades are cut: a bigger stack is a number, not a verb. A backpack is crafted only; none come in chest loot or on mobs. Only the worn backpack runs its upgrades. With it on, the inventory key opens the backpack's own screen, with your body (armour, offhand, your own grid, accessories) above its rows.

**Upgrades** (Ian's rulings, #95 and #1369). Each is a verb, and its advanced version is folded into the base one. Kept: pickup, filter, deposit, restock, refill, magnet (Act 3), tank and pump (finite fluids), jukebox, tool swapper, void (Act 4) and compacting (Act 3, paid in Resonium as drawers are). The crafting upgrade is your own grid, 2x2 as made and 4x4 upgraded, sized by the same CraftGrid rules as the stations. The feeding upgrade picks the most varied food, so it respects calories and meal variety. The smoking upgrade burns fuel from the one fuels table in MJ. Cut: smelting, auto-smelting and blasting (the hearth is the one smelter), anvil, smithing and stonecutter (stations stay physical), alchemy, battery (Oritech stores power), experience pump, mob catcher, everlasting (the gravestone keeps your things), inception and infinity.

Curios slots (accessories) grow separately, from 3 to 6, as the plan says. Exploration and Construction perks add a few slots that hold only one kind of thing, like a block slot or an ore slot, so skills matter too. A worn backpack is carried inventory, so it carries blocks. A placed backpack follows the chest rule: it holds only items you can't place.

### Finite world

The early world runs out, so where you settle, what you mine and how you farm all matter. Nothing becomes infinite before Act 7.

- **Ore depletes.** Veins are finite. The endless veins from Create: Ore Excavation and AE2 matter condensing come in Hardmode (Act 8).
- **Fluids are finite.** The water and lava source game rules are off, and Create's pumps don't treat large bodies of water as infinite. Water comes from rain collectors, wells dug down to an aquifer, and rivers that do drain. An endless well, powered by a Nether Star, arrives at Act 7.
- **Soil wears out.** Each farmland block has fertility that crops use up. Fertilizer, compost and crop rotation bring it back, and Create can automate that chain, but only once you've built it.
- **Farms take upkeep.** Animals need feed, space and room to breed. Mobs that die without a player nearby drop only their basic loot (no coins and no gear), so a mob farm gives materials, not progress. Create harvesters and deployers work, but they run into the soil and feed limits like you do.
- **Pollution.** Burning fuel, smelting and ore processing add air pollution to the region, and ore processing leaves tailings. Air pollution slows crops and lowers village mood, and tailings left on the ground pollute the soil around them. Scrubbers and filters come at Act 3, with better ones later, and tailings can be reprocessed or buried in a lined landfill.
- **Garbage.** Meals, packaging and broken parts leave garbage, as in Eco. Garbage needs a place to go: a landfill, a compost heap or a recycler (Create crushing wheels, later Oritech machines). Garbage left in a home lowers its home score.

Exile Core owns pollution and garbage as world systems, and the villages thread reads them for village mood and needs.

