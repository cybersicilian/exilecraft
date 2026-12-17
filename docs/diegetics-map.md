# Diegetic systems map

Every system in the pack that the player works **in the world** (by hand at a block, a station, a room, a multiblock, a
board or card standing in space) rather than through a flat menu; where they feed each other; and what to deepen or
add next. Ian asked for it on 2026-12-03: "map out all the diegetic systems and their points of interaction,
opportunities to deepen them, and opportunities for further systems."

Sources: the docs named in each row, the code in `mods/` and `libs/exile-rules/`, the `diegetics` test kits
(`tools/diegetics/pack/data/diegetics/function/*.mcfunction`, one creative kit per area) and the open issues as of
2026-12-03. The station ladders (`docs/crafting-stations.md`, #2129-#2136) and the economy (`docs/economy.md`,
#2123-#2131) were being written at the same time by sibling sessions; this map links to them and does not repeat them.

**Status key.** **Built**: in code, used by hand, with GameTests unless the row says not. **Part**: in code with a
named gap. **Designed**: in a doc or issue only. **Menu**: deliberately a screen (rule 4's "menus only with a
reason"), listed so the map is whole.

## 1. The shared kit

Every system below is made of these pieces. Deepening one of them deepens every system that uses it.

| Piece | Where | What it gives every system | Used by |
|---|---|---|---|
| Cue kit | Core `cue/Cue.java`; docs/feedback.md:105-134 | Refusal knock (`no`), ghosts of what's missing (`want`), brass dial (`glance`: heat, fill, fuel, water, progress), `made` (pieces gather, product pops), `say` bubbles, `read` parchment | Every station, kiln, cauldron, stall |
| WorldBoard | Core `ui/client/board/WorldBoard.java`; feedback.md:136-162 | A 6x5 pick-board standing on its block, crosshair-picked, wheel-scrolled, search plate, recipe slip, seen by everyone within 24 blocks | **Only two boards:** `CardRack` (recipes), `TallyBoard` (stockpile). Market board coming (#2123) |
| Process cards | Core `hints/` + `exile/hints/*.json` (`"tooltip": true`); feedback.md:164-184 | A how-to card standing by the thing the first time, seen by all near; H calls it back; the line goes to the Ledger Diary | 19 process entries + first steps, defence, thief, stores, law, watch, hunter, tolls. Gaps: #1885 |
| Workable + Work Crates | Core `work/Workable`, `WorkCrateBlock`; docs/station-work.md | One contract players and townsfolk run alike; crates chalked in/out, lid sample sets the order, wage paid from Payroll | Kilns, blast furnace, grindstone, fletching, grid stations, workshop tables. Not yet the Cook's Table (#1233) |
| Workshop rooms | Core `workshop/`; docs/workshops.md, workshops-in-the-world.md | A hub table reads appliances by tag; the batch sits in the appliance; strokes speed it, never gate it; world conditions (`@water`, `@heat/<rung>`, `vent`) speed it | Kitchen, Lab, Apothecary, Carpenter, Textile, Arcana. Smithy is a ladder now (#2132) |
| Station ladders | rules `station/`, Core `crafting/tier/`, `TrayWork`; docs/crafting-stations.md | Tiers that ask a higher act and skill, a parts tray with strokes and grade, upgrade in place, workroom at the top. The grid stays for general crafting; artisanal processes get their own hands-on process instead (Ian, 2026-12-03: "the crafting grid can still be used, it's just for these artisinal processes, I want something else") | Joinery built; kitchen, lab, apothecary, arcana, smithy, textile ladders filed (#2129-#2135) |
| Heat ladder | Core `Heat.at`, kiln and furnace heat rungs | One heat quantity for fire, kiln, furnace, forge, cauldron bellows | Forge, crucible, salt pan, lab hearth, cauldron |
| Part kit | Core `part/` (`Part`, `Moves`, `PartState`); #1842 | A use goes to the part you point at (lid, lever, drawer) and state is animated | Bench shelves, racks; sweep of the rest open (#1842) |
| Ledger | Core `ledger/` | The drawn journal: eight chapters, recipe viewer (Craft), Diary of hints, Home cutaway, brews remembered | **Menu** by choice (2026-12-01): the one book every system writes into |
| Surfaces framework | #38; rules `surface/`; docs/surfaces.md | Act-styled panels on block faces and held items | Part: machines and stations got a plate in the world plus a Dusk panel instead (#2552, #2556); the boards and cards above are the rest; the pure `Panel`/`Style` core is unused |

## 2. Inventory

Act is where the system first appears; skill is what its verbs train (`exile/skills/*.json`, 157 skills).

### 2.1 Act 0 hand-work

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Knapping | Lays a stone, strikes chips on an 8x8 grid with a hammerstone (wears it); sneak cycles heads; two can work one piece | `knapping_surface`, `loose_*` stones, `#exile_tinkers:hammerstones` | 0 · Smithing | flint, basalt, granite → Tinkers heads | Built (`KnapStrikeGameTest`) | Tinkers `act0/knapping/`; Tinkers README:152 |
| Whittling and carving | Holds use with a knife, sweeps a 16x16 outline | `carving`, sticks, bone | 0 · medium's skill | stick, bone → handles, gun stocks | Built | Tinkers `act0/carving/`; gun-forms.md:13 |
| Crafting stump | Knife on a log top makes the stump; lays cells; buys cells with coins; uses the side to craft; card rack from the side | `<wood>_crafting_stump` | 0 · Construction | logs → first tools and blocks | Built; 7 pack woods missing (#1468) | Core `crafting/`; Core README:321 |
| Bow drill | Drills sticks with cordage | bow drill, cordage | 0 · Firemaking | → campfire | Built | act0-first-hour.md:25 |
| Bark, drying rack, tanning | Peels bark by hand; hangs hide, meat, herbs (sun and wind speed it, rain stops it) | bark strip, drying rack | 0 · Tailoring, Cooking | hide + bark → leather; meat → jerky; herbs → tea | Built | act0-first-hour.md:22 |
| Clay forming | Lays clay, adds or pinches voxels, steps the form | `clay_forming` | 0 · Construction | clay → unfired pots, moulds, olla | Built (`ClayFormingGameTest`) | Core `pottery/ClayFormingBlock` |
| Pit kiln, charcoal pit | Fills a pit in stages, burns about a day (rain douses it); seals a log pile | `pit_kiln`, `charcoal_pit` | 0 · Pottery | unfired clay → pottery; logs → charcoal | Built | Core `pottery/`; vanilla-rework.md:16 |
| Crucible and moulds | Melts on a fire, sneak-lifts and pours, breaks the mould | `crucible`, pick/axe/blade/ingot moulds | 0 · Smithing | ore, scrap → cast heads, ingots | Built | Core `CrucibleBlock`, `MouldBlock` |
| Salt pan | Fills it, waits (fire speeds, rain stops), scrapes the salt | `salt_pan` | 0 · Cooking | brine → salt | Built | Core `food/campfire/SaltPanBlock` |
| Salt line | Sprinkles salt; rain washes it | `salt_line` | 0 · Warding | salt → undead ward | Built | chemistry-early.md:126 |
| Mineral specimens | Breaks stone by pick by hand; rare specimen drops; sets it as a block | `exile_core:pyrite_cube`, `quartz_point`, … (`SpecimenBlock`) | 0+ · Mining | stone → display specimen | Built (#315) | Core `rockhound/`; `exile/specimens/core.json` |

### 2.2 Metal, gear and gems

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Built kiln | Sneak-loads, fuels, lights; an empty hand asks what's wrong | `kiln_hatch` + `#exile_core:kiln_walls` (1³ to 5³) | 1 · Pottery | clay, sand → brick, glass; coal → coke | Built | vanilla-rework.md:16-43 |
| Blast furnace | Charges the shaft, pumps bellows, watches the glow, taps | `blast_furnace` + shaft + `bellows` | 1 · Smithing | ore + coke → metal | Built | Core `smelting/`; vanilla-rework.md:45 |
| Forge and quench | Heats on a fire, lays on an anvil, hammers pixels of the part's sprite, dunks in a bath (wait sets temper) | `workpiece`, stone/vanilla/`steel_anvil`, `quench/*.json` baths | 0-4 · Smithing | ingots → graded, tempered parts | Built | Tinkers `forge/`; Tinkers README:75-142 |
| Assembly bench | Lays parts, hammers the joint (fit grade) | `assembly` | 1 · tool's skill | parts → tools, guns, prefabs, trims | Built; jewels #684 | Tinkers `assembly/` |
| Gunsmith's vise | Clamps, lays a fitting, strikes, pries, mends with an ingot | `gunsmith_vise` | 1 · Smithing, Gunsmithing, Gemcutting | modifiers, gems → fitted gun or gear | Built | Tinkers `vise/`; guns-and-brewing.md:73 |
| Grindstone | Sets gear on the wheel, cranks | vanilla grindstone (Worktop) | 1 · Smithing | Tinkers tool → its parts | Built | Tinkers `station/Grindstone` |
| Fletching table | Lays head, shaft, fletching; preview floats | vanilla fletching table | 1 · Archery | parts → arrows | Built | Tinkers `station/FletchingTable` |
| Gun forms and relics | Forges or carves a named form; salvages raiders' parts | form rows on anvil and carving | 1+ · Smithing | → named guns | Built | gun-forms.md |
| Lapidary wheel | Sets a rough stone, grinds facet cells; past the line costs a rarity | new wheel block | 1 · Gemcutting | rough gem → cut gem | **Designed** (#683): every gem counts as cut today (`GemSetting.java:63`) | gemcutting-and-jewelry.md:39 |
| Gem finds | Picks pockets, finds nests, catches gem critters | crystal nests, gem critters | 0-10 · Mining | → rough gems | Designed (#1512-#1514) | gemstones.md:67 |

### 2.3 Food and drink

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Prep table and handwork | Lays an ingredient on a cell, strokes it with a tool (pestle, rolling pin, knife) | `prep_table`, `mortar_and_pestle`, kitchen tools | 0 · Cooking | grain → flour; nuts, spices | Built; tray ladder #2129 | kitchen-by-hand.md:40-68 |
| Cook's Table kitchen | Builds the room; picks a card; the board recooks the last dish | `cooks_table` + tagged appliances | 0 · Cooking | ingredients → dishes | Built; not Workable (#1233) | workshops.md:60 |
| In-world vessels | Loads one by one, stirs, ladles or pours | Farmer's Delight pot, Brewin' keg (`HandFed`) | 1 · Cooking, Fermentation | → dishes, drinks | Part: pot built, keg by hand, kettle and barrel to come (#1097) | kitchen-by-hand.md:70 |
| Mod stations | Cuts, rolls, churns, smokes, ages cheese | cutting board, baking mat, bowl, smoker, cheese cask | 0-2 · Cooking | — | Part: Cooking XP still to hook on mat and board | kitchen-by-hand.md:24 |
| Larder, ice box, smokehouse | Cures, chills, smokes | — | 1-5 · Preserving | → kept food | **Designed** (#706, #84, #1402, #980) | kitchen-by-hand.md:33 |

### 2.4 Science and magic

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Chemist's lab | Picks a card at the bench; stirs the tub, rakes the hearth, sets a flask under the retort, pulls the cupel | `chemists_bench`, `leaching_tub`, `roasting_hearth`, `retort`, `cupel_hearth` | 0-2 · Chemistry | ash → potash; pyrite → sulfur; lead → silver; bark + vitriol → iron-gall ink | Built (#1120-#1125); shard bath #1123 | chemistry-early.md:37-125 |
| Chemist's Chart and flame test | Dusts the hearth by a fire, reads the flame; looks at a square on the chart | wall chart | 0+ · Chemistry | sample → element known | Built (#1122) | Core `chemistry/ChemistsChart` |
| Alchemy cauldron | Steers the brew's marker across a 3D map on the liquid: ingredients path it, paddle stirs, ladle pulls to centre, salt rotates, bellows brew a node; bottles; writes a card | `cauldron`, `clay_cauldron`; paddle, ladle, bellows, recipe card | 0 · Alchemy | herbs, salts, reagents → brews | Built; flask body and two draughts placeholder | Core `alchemy/`; rules `alchemy/AlchemyCauldron` |
| Apothecary bench | Applies a finish (brew in main hand, finisher in off hand); takes remembered-brew cards | `alchemy_bench` + cauldrons, drying racks, shelves | 0 · Alchemy | brew → finished brew | Built 2026-12-03; ladder #2134 | workshops.md:74 |
| Keystone herbs | Grows a herb that blooms only on its condition | `KeystoneHerbBlock` | 1+ · Alchemy, Gardening | → keystone reagent | Built | Core `alchemy/KeystoneHerbBlock` |
| Brew shelf, set-down bottles | Shelves 64 brews as 3D bottles; sneak sets one on a block | `brew_shelf`, `set_down_brews` | 0 · Alchemy | — | Built; look #686 | DESIGN-CALLS.md:1638 |
| Arcana study | Grid hub; writes logic cards; desks, lectern, candles | `arcana_bench` | 1+ · Arcana | → foci, scrolls, logic cards | Built hub (#1185); deck editing #1518; ladder #2130 | workshops.md:65 |

### 2.5 Storage and logistics

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Stockpile and tally board | Plants stick posts, ropes them with cordage, stacks blocks; picks counts on the corner post's board | `stick_post`, `stockpile_pile`, `TallyBoard` | 0 | blocks-only storage | Built; client look #1737 | Core `storage/`; feedback.md:161 |
| Recipe card rack | Stands from a bench side; picks a recipe, it is laid out from storage within 4 blocks (8-16 with a Drawers controller) | `CardRack` | 0 | recipe → laid-out cells | Built; look #1737, #1874 | feedback.md:136 |
| Racks and shelves | Points and puts; empty hand takes | `weapon_rack`, `armour_rack`, bench shelves (six places) | 0-1 | — | Built (#1862); more tables #1863 | Core `GearRackBlock` |
| Crates, baskets, hide sack | Empty hand stands its tray up (take a picture, sneak for the stack); use with something in hand puts it in | `<wood>_crate`, `basket`, `hide_sack`, `bound_chest` | 0-1 | items-only storage | Built (#167) | Core `storage/BoxTray`, `client/TrayBoard` |
| Ammo stores | Refills worn ammo with an empty hand; turrets draw from neighbours | `arrow_rack`, `ammo_crate`, `munitions_rack` | 0-3 · Archery, Gunnery | → ammo | Built | ammo-and-turrets.md |
| Storehouse | Rings the desk to recount | `storehouse_controller` | 0 · Logistics | — | Built | Core `multiblock/storehouse/` |
| Station work and Work Crates | Assigns a worker at the Command Post, chalks crates in/out, sets the lid sample | `work_crate` | 1 · worker's trade | crates ↔ station | Built (#687-#693) | station-work.md |
| Golem automata | Slots a Resonance cell, winds it from mana; golem keeps its post | tuff, copper, iron, nautilus golems | 0-3 · Engineering | 1 R/min → carry, press, guard | Built | automata.md |
| Pack animals | Loads a mammoth or llama pack | — | 1+ · Husbandry | — | Part (#1715) | — |

### 2.6 Land and life

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Field water | Farmland parches or is watered from still water nearby | — | 0 · (Hydrology named, unpaid) | water → growth | Part: the dry rule only; ditch, olla, drip line, cistern, dew cairn, well designed (#475) | irrigation-and-water.md |
| Genomics | Plants checkerboards, reads lines with the loupe (parchment readout), names a seed | `breeders_loupe` | 0+ · Farming | seeds, bees → bred lines | Built for crops and bees; breeding page #1012 | genomics.md; `mods/exile-genomics` |
| Husbandry | Breeds, shears, milks (vanilla verbs pay acts) | — | 0 · Husbandry | — | **Designed** as a station (#316) | — |
| Critter net and gilding | Nets a critter into an item; brushes gilt | `NettedCritterItem`, `GiltBrushing` | 0+ · Exploration, Naturalist | critter → netted critter, bestiary study | Built | Core `critters/` |
| Terrarium room | Keeps netted critters in jars and tanks | jars, tanks | 0-1 · Curating | → room bonus, collection | **Designed** (#1181, #1480) | — |
| Fishing rod holder, night lines | Sets a rod in a holder overnight | `rod_holder` | 0 (the catch: Fishing 70, Night Lines) · Fishing | → fish | Built | Core `fishing/RodHolderBlock` |
| Coppice, rubber tapping, spore paper | Cuts a coppice stool; taps a rubber log; lays spore paper | `CoppiceStool`, rubber log | 0-2 · Logging, Foraging | → poles, latex, spores | Built | `mods/exile-wilderness` |

### 2.7 Power, industry and defence

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Energy wires | Places colours; wrench cycles a side's mode; facades hide them; breaker trips, thrown back by hand | `wire_bundle` (4 colours), `breaker`, facades | 3-4 · Engineering (unpaid) | FE | Built; look #1252 | wiring-conduits.md |
| Factory buildings | Builds a 7x7 shell, wrenches ports, walks in through the doorway | `factory_controller`, `factory_port` | 9 · Engineering (unpaid) | — | Built, not checked in game (#712); no GameTest | factory-buildings.md |
| Clean room | Seals a room with clean materials and filter fans | `exile/clean_room` | 6+ · Engineering | gates AE2 inscriber, CelesTech implant table | Built | Core clean-room mixins; #450 |
| Scrubber, landfill | Sets a scrubber against pollution; fills a landfill | `ScrubberBlock`, `LandfillBlock` | 3+ · Waste Management | — | Built | Core `pollution/`, `garbage/` |
| Thrown explosives | Throws, sticks, bounces, snuffs, buries as a mine | 13 charges × 3 casings | 1-4 · Throwing, Siegecraft | → blasts | Built (#1957) | explosives.md |
| Turrets and base defence | Fills a turret's neighbours; rings the bell; sets coping; the drum tells of a dig | turrets, `alarm_bell`, `barbed_coping`, `listening_drum`, `bound_chest`, boom | 0-8 · Sentinel | — | Built; trap mode #1197; damper, storm lens designed | invasions-and-defense.md:408 |
| Command Post | Plans at a table | `CommandPostBlock` → `TacticalScreen` | 1+ · — | — | **Menu**; plan table cards #1930 | `mods/exile-command` |

### 2.8 Town, money and law

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Money beads | Sets a pile on a block (it glows); deposits on a Town Ledger; sneak puts them back in the purse | garnet, topaz, sapphire, diamond beads; piles | 0 | — | Built | Commons `world/CoinItem` |
| Town Ledger | Reads the town in the book; withdraws from the drawer | `town_ledger`, `charter` | 0 · (none) | — | Built (no GameTest by hand) | Commons `world/TownLedgerBlock` |
| Market stall | Points at a tray to hear its price; beads on the counter buy with change; holds goods to it to sell; stolen goods knocked back | `market_stall` | 0 · Trade (unpaid) | beads ↔ goods | Built; haggle call #2126 | Commons `world/MarketStallBlock` |
| Trade post | Pipes or holds goods in; the beam tips; takes proceeds from the dish | `trade_post` | 3+ · Trade (unpaid) | factory output → beads | Built | Commons `world/TradePostBlock` |
| Townsfolk shops | Right-click opens the shop window | — | 0 · Trade | — | **Menu** (`ShopScreen`); counters #26 | townsfolk-and-merchants.md:89 |
| Notice and census boards | Notice board: sheets drawn on its own cork, pointed at to read, used to take on and again to hand in, wheel turns pages (#3580). Census board: use stands a WorldBoard; its cards are residents' faces, pointed at to read their line | `exile_legends:notice_board`, `exile_legends:census_board` | 0 | jobs, census | Built as WorldBoards (#2146); one board #1365 | Legends `reeve/NoticeBoard`, `folk/CensusBoard` |
| Houses and beds | Claims a house by bed; house answers with a bell and warm trace; Realtor walks the rooms | beds, furniture | 0 · Property | → home multiplier | Built | houses.md |
| Lockpicking, pickpocketing, locks | Lifts from behind; works a lock-pin minigame; fits a lock | lockpick, locks, padlocks | 1+ · Lockpicking, Criminal | — | Built; pick is a **Menu** (`LockPickScreen`, paper by choice) | docs/crime/ |
| Toll posts | Pays or smuggles past | `TollPost` | 2+ · Smuggling | — | Built; counts packs #1940 | crime/realm.md |
| Memorials and headstones | Carves with a chisel | memorial, chisel | 0 · Masonry | — | Built | `mods/exile-legends` |
| Companies gesture | Sneak + Ledger key at a player; holds a banner | banner | — | — | Built, not booted | companies.md |

### 2.9 Looks

| System | Player does | Blocks and items | Act · skill | In → out | Status | Source |
|---|---|---|---|---|---|---|
| Textile room | Weaves at the loom; dyes at the vat | loom hub, Amendments dye vat | 1 · Tailoring, Dyeing | cloth, dyed goods | Built; no spinning wheel, mordants, sewing (#1188, #985, #1809); ladder #2135 | workshops.md:100 |
| Paint | Paint pot, roller, sprayer, soap on blocks | paint pot, roller | 2+ · Dyeing | — | Built (#1555) | dyes.md:130 |
| Wearable dyes | Puts dye in a gear's dye slot | `wearable_dye` | 0-8 · Dyeing | — | **Menu** (inventory slots); the vat is the hand part | dyes.md:53 |
| Implants, accessories | Uses the item to fit; accessories combine on the stump | optic, core, servo; Curios | 7-8 | — | Part: mirror block designed (#240) | implants.md; accessories.md |

## 3. Points of interaction

### 3.1 The graph

Arrows read "feeds": a material, a tool, or a place. Labels name what passes. Dashed arrows are designed, not built.

```mermaid
flowchart LR
  subgraph A0["Act 0 hand-work"]
    KN[Knapping] ; CV[Carving] ; ST[Stump] ; BD[Bow drill]
    BK[Bark and drying rack] ; CF[Clay forming] ; PK[Pit kiln] ; CR[Crucible and moulds]
    SP[Salt pan] ; SL[Salt line] ; SPEC[Mineral specimens]
  end
  subgraph MET["Metal, gear, gems"]
    KL[Built kiln] ; BF[Blast furnace] ; FG[Forge and quench] ; AS[Assembly bench]
    VS[Vise] ; GS[Grindstone] ; FL[Fletching] ; LW[Lapidary wheel]
  end
  subgraph FOOD["Food"]
    PT[Prep table] ; CK[Cook's kitchen] ; VE[Vessels] ; LA[Larder]
  end
  subgraph SCI["Science and magic"]
    LAB[Chemist's lab] ; CH[Chart and flame test] ; CA[Alchemy cauldron] ; AP[Apothecary bench]
    KH[Keystone herbs] ; AR[Arcana study]
  end
  subgraph STO["Storage and work"]
    SK[Stockpile and tally] ; RK[Card rack] ; CT[Crates and baskets] ; WC[Work Crates]
    GO[Golems] ; AM[Ammo stores]
  end
  subgraph LAND["Land and life"]
    FW[Field water] ; GE[Genomics] ; NET[Critter net] ; TE[Terrarium] ; HU[Husbandry]
  end
  subgraph IND["Power and industry"]
    WI[Wires] ; FB[Factory buildings] ; TU[Turrets]
  end
  subgraph TOWN["Town and money"]
    CO[Money beads] ; TL[Town Ledger] ; MS[Market stall] ; TP[Trade post] ; SH[Shop screen]
    NA[Artisans at work]
  end
  subgraph LOOK["Looks"]
    TX[Textile room] ; DY[Dyes and paint]
  end

  KN -- blade --> ST
  KN -- blade --> CV
  KN -- heads --> AS
  CV -- stocks --> AS
  BD -- fire --> PK
  BD -- fire --> FG
  CF -- unfired forms --> PK
  CF -- moulds, crucible --> CR
  CF -. olla .-> FW
  CF -- clay cauldron --> CA
  PK -- charcoal --> CR
  CR -- cast heads --> AS
  KL -- coke --> BF
  BF -- ingots --> FG
  FG -- parts --> AS
  AS -- guns --> VS
  GS -- salvaged parts --> AS
  FL -- arrows --> AM
  LW -. cut gems .-> VS
  SPEC -. rough stones .-> LW
  BK -- leather --> TX
  BK -- tannin --> LAB
  LAB -- sulfur, nitre --> TU
  LAB -- iron-gall ink --> AR
  LAB -- reagents --> CA
  LAB -. mordants .-> DY
  CH -- elements known --> CA
  SP -- salt --> CA
  SP -- salt --> SL
  SP -. salt cure .-> LA
  KH -- keystones --> CA
  CA -- brews --> AP
  PT -- flour, spices --> CK
  PT -- mortar --> CA
  GE -- bred crops --> PT
  GE -- hardiness --> FW
  FW -- growth --> GE
  NET -. critters .-> TE
  HU -. hides, milk .-> BK
  HU -. animals .-> GE
  ST -- stands --> RK
  SK -- stock --> RK
  CT -- stock --> RK
  WC -- orders --> KL
  WC -- orders --> BF
  WC -- orders --> GS
  WC -- orders --> LAB
  GO -- carry --> SK
  WI -- power --> FB
  FB -- output --> TP
  TP -- beads --> CO
  MS -- beads --> CO
  CO -- deposit --> TL
  CO -- cell purchase --> ST
  CO -- wages --> WC
  TX -- cloth --> DY
  AM -- ammo --> TU
  SH -. becomes counters .-> MS
  WC -- worker runs the station's steps --> NA
  NA -. watched: craft XP .-> PT
  NA -. watched: craft XP .-> FG
  NA -. watched: craft XP .-> LAB
```

The Office board (§ 8) draws the same graph with one sticky per system.

### 3.2 Hubs: what many systems share

| Hub | Kind | Systems that share it |
|---|---|---|
| Fire and heat (`Heat.at`) | quantity | bow drill, pit kiln, crucible, salt pan, forge, kiln, blast furnace, lab hearth, cauldron bellows, workshop `@heat` |
| Clay | material | clay forming → pit kiln, built kiln, crucible, moulds, clay cauldron, olla (designed), storage jars |
| Salt | material | salt pan → salt line, alchemy (rotates the brew), kitchen, larder (designed), brine quench bath |
| Bellows | tool | blast furnace, alchemy cauldron (brews a node); a Create deployer can pump the furnace |
| Hammer and hammerstone | tool | knapping, forging, assembly fit, vise seating, prep-table strokes |
| Money beads | material | stump cells, wages, market stall, trade post, Town Ledger, fees, toll posts |
| Ink and paper | material | lab's iron-gall ink → Iron's scrolls; paper → alchemy cards, recipe slips, logic cards |
| Water | quantity | field water, salt pan, quench baths, workshop `@water`, dye vat, kitchen |
| Recipe card rack | surface | stump, workbench, engineering and grand assembly benches, Arcana bench, Cook's Table |
| Work Crates | logistics | every Workable station; haulers, Create funnels |
| Process cards | surface | every station listed in § 1 |
| **Smithing** | skill | knapping, crucible, blast furnace, forge, grindstone, vise (seven systems) |
| **Cooking** | skill | prep table, Cook's Table, vessels, mod stations, salt pan, drying rack |
| **Alchemy** | skill | cauldron, apothecary bench, keystone herbs, brew shelf |
| **Construction** | skill | stump and grid benches, clay forming, carpenter's shop |
| Artisans at work | townsfolk, stations, skills | NPC artisans act out each station's real steps in the world; a player who watches gains XP in that craft, scaled by the artisan's skill and the player's own skill at watching or learning. An existing direction (Ian, 2026-12-03), not an opportunity of this map: `npc-economy` builds it, `crafting-stations` supplies the replayable step data. It joins every Workable station to the economy and the skills |

### 3.3 Isolated or loose ends

These systems feed nothing or are fed by nothing, which is where new links pay most.

| System | Why it is loose | Nearest join |
|---|---|---|
| Mineral specimens | A display piece only; the lapidary wheel that would cut rough stones does not exist | Lapidary wheel (#683), rockhound kit (#983) |
| Critter net and gilding | Ends at the bestiary; no keeping, pinning or use | Terrarium (#1181), specimen case (new, § 5) |
| Field water | A rule with no hand verb and no XP | Irrigation verbs (#475), Hydrology |
| Genomics | No block of its own; reads only through the loupe | Breeding page (#1012), husbandry (#316) |
| Wires, factory buildings | Pay no skill though Engineering says they train it | Skill hooks (new, § 5) |
| Market stall, trade post, Town Ledger | Pay no skill though Trade says buying and selling train it | Skill hooks (new, § 5) |
| Shops | The one trade surface that is still a screen | Counters (#26), market board (#2123) |
| Wearable dyes | Dye slots live in the inventory screen | A mirror or dresser (#240), the vat |

## 4. Deepening each system

Each line is a small addition on a system we already have. "Issue" names where it lives; #2145-#2148 were filed
with this map.

| System | Deepen by | Links it adds | Issue |
|---|---|---|---|
| Knapping | The swing animation (`HammerWear.java:29`) | — | #1760 (stump/Act 0 checks) |
| Clay forming | Olla for irrigation | Field water | #475, #2147 |
| Stump and benches | The grid stays for general crafting; each artisanal family gets its own process, tiers and workroom | Every hand station | #2129-#2136, #723 |
| Forge | Tongs; melt purity as flaws on the anvil; folding and profiles; cast blanks | Crucible purity → forge | #300, #304, #302, #301 |
| Smithy | Ladder from anvil to trip hammer; quench trough and bellows as a room | Bellows hub | #2132, #1186 |
| Lapidary | Build the wheel; specimens and gem finds feed it | Specimens, vise, jewels, laser ruby rod | #683, #684, #1516 |
| Kitchen | Keg, kettle, barrel by hand; stir verb; larder, ice box, smokehouse; Cooking XP on mat and board | Salt pan, lab (lye, pickle, saltpetre) | #1097, #706, #980, #1402, #169 |
| Cook's Table | Make it Workable | Work Crates | #1233 |
| Lab | Shard bath; glass batches; corrosion; soil chemistry | Arcana, kiln glass, field water, dyes | #1123, #984, #982, #979 |
| Alchemy | Hand-made reagents for the stand-ins; keystone herbs everywhere; vertical moves in the brew | Lab, herbs | #1127, #1310, #1219 |
| Arcana | Edit a wand's deck on the worktop; lectern, inkwell, moon phase | Lab ink | #1518, #2130 |
| Storage | Shelves under more tables; the storehouse's Act 6 verb | — | #1863, #1589 |
| WorldBoard | Market board; notice board; plan-table cards | Town, Command Post | #2123, #2146, #1930 |
| Process cards | The processes still without a card (forge, quench, blast furnace, charcoal pit, pot, keg, crime) | — | #1885 |
| Field water | Ditch, olla, drip line, cistern, dew cairn, well; Hydrology pays | Kiln (olla), bronze, soil | #475, #2145 |
| Genomics | Breeding page, mutations, flavour gene; livestock on the shared genome | Kitchen dish quality, husbandry | #1012-#1016, #316 |
| Critters | Terrarium room; buckets keep variants; pinned specimens | Curating, bestiary, dyes, alchemy | #1181, #1480, #2148 |
| Rockhounding | Assay kit (acid fizz, streak plate); surface samples | Lab acids, lapidary | #983, #792 |
| Textile | Spinning wheel, mordants, drying line, sewing | Lab mordants, tanning | #1188, #985, #1809, #2135 |
| Dyes | Mordants fix and shift; boss dyes; Dyer | Lab, bosses, townsfolk | #985, #1539, #1537 |
| Wires | Signal wiring; lasers; Engineering pays for wiring and wrenching | Factory, lasers | #22, #1104, #2145 |
| Factory | Ports with roles; in-game check | Trade post | #449, #712 |
| Shops and stall | Counters replace the shop screen; haggling call; price slips; Trade pays | Economy, crime | #26, #2126, #2125, #2145 |
| Defence | Trap-mode turrets; damper, storm lens, pitch arrows, spotter's glass | Lab, fletching | #1197 |
| Implants, looks | Mirror block for implants, accessories and dye slots | Dyes, cosmetics | #240 |

## 5. Further systems

Missing systems that fill a gap or join a loose end, each built on pieces we have. Systems already filed elsewhere are
listed so the map is whole; this pass filed only the ones with no issue.

| System | What the player does | Built from | Joins | Issue |
|---|---|---|---|---|
| **Specimen case** (bug collecting) | Nets an insect, pins it on a board in a case; a full drawer of a family is a collection | `CritterNet`, `SpecimenBlock`, legends `DisplayCase`, bestiary studies | Critters → Curating, Collector, bestiary; insect dyes (cochineal, kermes) and reagents | #2148 |
| **WorldBoard notice board** | Reads posted jobs and census lines on a standing board, picks one to take it | `WorldBoard`, `NoticeBoardBlock`, Commons jobs | Town jobs, quests, the one-board call | #2146 (with #1365) |
| **Skill hooks for unpaid hand verbs** | Wiring, wrenching, factory ports, stall and trade-post deals, irrigation pay the skills their files name | `ExileXp.award`, `act_xp` rows | Engineering, Trade, Hydrology | #2145 |
| **GameTests for untested hand systems** | — | GameTest holders | WorldBoard picks, factory building, Town Ledger by hand | #2147 |
| Terrarium room | Keeps critters in jars and tanks; a room type | `RoomType`, critter net | Curating, Leads | #1181, #1480 |
| Rockhound's kit | Fizzes acid, scratches a streak plate on a specimen | Lab acids, specimens | Lapidary, Mining | #983 |
| Larder and curing | Salts, smokes, pickles in a cool room | Salt pan, lab lye, room scan | Preserving | #706, #980 |
| Sewing | Sews cloth and leather into gear at the textile room | Loom, tanning | Tailoring | #1809 |
| Husbandry pens | Breeds on the shared genome | Genomics | Husbandry, Naturalist | #316 |
| Mirror or dresser | Changes looks, dye slots, implants in front of a mirror | `LookPage` (already apart from the creation sheet), dyes | Looks, cosmetics | #240, #1743 |
| Instrument case | Carried instruments feed the HUD; canary cage, Davy lamp | Cue kit | Mining, Exploration | #1174, #321 |
| Photography | Film, developer, fixer from the lab | Lab silver | Photography skill | #987 |

## 6. Ranked opportunities

Value: how many systems a change joins or how often a player meets it, against rule 4 (skeuomorphic first), rule 2
(verbs) and rule 9 (never leave a hole). Cost: S (data or one class), M (a block and its tests), L (a family of
blocks). Ranked by value over cost.

| Rank | Opportunity | Value | Cost | Why | Issue |
|---|---|---|---|---|---|
| 1 | Skill hooks for unpaid hand verbs | High | S | Five built systems train nothing the skill files promise; one line each plus act rows | #2145 |
| 2 | Lapidary wheel | High | M | The one hole in the gem chain: every gem counts as cut; joins specimens, vise, jewels | #683 |
| 3 | ~~Crate and basket trays~~ | — | — | Built: `BoxTray` (#167); the card rack already reads boxes as item handlers | #167 |
| 4 | Shop counters for townsfolk | High | M | The last trade screen; the market stall already does it by hand | #26 |
| 5 | Process cards for the rest | High | S | Forge, quench, furnace, charcoal pit, pot, keg teach by words today | #1885 |
| 6 | Irrigation hand verbs | High | M | Field water is a rule with no verb; joins kiln (olla), Hydrology | #475 |
| 7 | WorldBoard notice board | Medium | S | Third board on a built kit; also settles the one-board call | #2146 |
| 8 | GameTests for untested hand systems | Medium | S | Five built systems have no test; regressions go unseen | #2147 |
| 9 | Specimen case for insects | Medium | S-M | Gives the critter net an end; joins Curating, dyes, alchemy | #2148 |
| 10 | Mordants | Medium | S | Joins the lab to dyes and textiles | #985 |
| 11 | Station ladders | High | L | Every family's tier verbs (sibling session) | #2129-#2136 |
| 12 | Larder and curing | Medium | M | Joins salt, lab and kitchen | #706, #980 |
| 13 | Terrarium room | Medium | M | Keeps critters; Curating | #1181 |
| 14 | Rockhound's kit | Medium | S | Joins the lab to specimens and the wheel | #983 |
| 15 | Husbandry pens | Medium | L | Animals on the genome | #316 |

## 7. Gaps found while mapping

- **No `diegetics` GameTest batch.** `diegetics:*` is a creative kit pack for looking by hand, not a test. The
  automated tests are the per-mod GameTest holders.
- **Systems built with no GameTest:** WorldBoard picking, process cards, the factory
  building, the Town Ledger and market stall by hand. Filed with the ranked list.
- **Screens kept on purpose:** the Ledger, the lockpick, the Command Post, wearable dye slots, Satiscraftory's brass
  panels, Oritech and Manifold machines. Each stays a menu under rule 4's "with a reason"; the shop screen is the one
  meant to go (#26).
- **Menus cut where the hand does the job (Ian, 2026-12-06: "remove unnecessary menus").** Crafting tables, the
  Tinkers crafting station and enchanting tables join `world/RetiredStations` (ghosts point at the stump and the
  arcana bench); the Tinker Station no longer builds or lists arrows (`ToolPlans.offStation`; the bench fletches).
  Still in a menu until a hand path exists: the Tinker Station's repair, modifiers, part swap, armour and renaming
  (#2559), the Part Builder and Modifier Worktable (#2560), three Let's Do vessels (#2561), crates and baskets (#167).
  Key-opened screens for cut features are unbound in `pack/tools/keybinds/keybinds.py` (REMAP, "no menus"). Every
  hand-worked block of ours has a how-to card, held there by `tools/pack-audit/howto_coverage.py` (CI).
- **Skill table drift:** `docs/progression/README.md:87-98` still says 21 skills; the data holds 157.

## 8. Office copies

Composite holds an Office copy under the exilecraft project (folder Exilecraft/Design): the doc "Exilecraft:
diegetic systems map" (`o-ff6f9cfe7fb7`) and the board "Exilecraft: diegetic systems graph" (`o-ebf1f83887e7`), one
sticky per system with what it feeds.
