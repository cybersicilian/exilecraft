# The compatibility matrix: Problems

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Problems

### Unplaced mods (21)

- `alpinewhispers` (ledger family letsdo)
- `bakery` (ledger family letsdo)
- `beachparty` (ledger family letsdo)
- `bloomingnature` (ledger family letsdo)
- `brewery` (ledger family letsdo)
- `camping` (ledger family letsdo)
- `candlelight` (ledger family letsdo)
- `decocraft` (ledger family decor)
- `farm_and_charm` (ledger family letsdo)
- `furniture` (ledger family letsdo)
- `hearth_and_timber` (ledger family letsdo)
- `herbalbrews` (ledger family letsdo)
- `legendary_monsters` (ledger family bosses)
- `lilis_lucky_lures` (ledger family letsdo)
- `lilis_pottery` (ledger family letsdo)
- `meadow` (ledger family letsdo)
- `smoker` (ledger family letsdo)
- `superbwarfare` (ledger family warfare)
- `wildernature` (ledger family letsdo)
- `wok_and_bowl` (ledger family letsdo)
- `yungsbridges` (ledger family bosses)

### Part links with no recipe (5)

- `irons_spellbooks:spells` ← `chemlib:elements`: silver in the Ironbound Tome (the Field tome stand-in); cobalt and platinum rebind the Grimoire and Codex (no recipe of the consumer takes a part of the supplier)
- `irons_spellbooks:scribing` ← `chemlib:elements`: silver in uncommon ink (no recipe of the consumer takes a part of the supplier)
- `irons_spellbooks:wards` ← `chemlib:elements`: silver in the five crafted ward rings (no recipe of the consumer takes a part of the supplier)
- `complicated_bees:apiary` ← `chemlib:elements`: silver (stand-in for the Royal Comb) (no recipe of the consumer takes a part of the supplier)
- `autumnity:pumpkins` ← `minecraft:redstone`: a redstone torch (Act 1) (no recipe of the consumer takes a part of the supplier)

### Orphans (1)

- `exile_core:racks`: dead end: nothing takes from it and it is no leaf

## Where everything sits

Subsystems per pillar and act.

| Pillar | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Survive | 24 | 9 | 2 | 4 | 1 | 1 |  |  |  | 2 |  |  |
| Settle | 18 | 9 | 4 | 1 | 1 |  |  |  |  | 1 |  |  |
| Build | 36 | 14 |  | 3 | 2 | 6 |  | 1 |  |  |  |  |
| Make | 9 | 15 | 1 | 5 | 6 | 1 |  | 6 | 5 | 1 |  |  |
| Power | 4 | 9 | 1 | 5 | 2 |  |  | 4 | 1 | 1 | 1 |  |
| Store | 6 | 2 |  | 4 | 2 |  |  | 2 | 1 | 2 |  |  |
| Move | 8 | 2 |  | 6 | 4 | 8 |  |  | 2 | 1 |  |  |
| Magic | 1 | 3 | 2 | 11 | 2 | 6 |  |  |  |  |  |  |
| Fight | 11 | 13 | 4 | 5 | 2 | 5 | 1 |  | 2 | 1 | 1 |  |
| Explore | 33 | 8 | 3 | 3 | 9 | 4 | 2 | 2 | 4 | 1 | 1 |  |

## Which family takes from which

Declared links between families (row takes from column).

| Takes from → | accessories | aether | ars | bosses | botania | brewing | computers | create-core | create-power | decor | depths | exile | fauna | fishing | food | gear | goety | guns | late-tech | magic | materials | nature | nether | pastimes | quark | storage | twilight | undergarden | vanilla | vehicles | vitae | weathering | wiring |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| **accessories** | · |  |  |  |  |  |  |  |  |  |  | 2 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 2 |  |  |  |  |
| **aether** |  | · |  |  | 1 |  |  |  |  |  |  | 4 |  |  |  | 2 |  |  |  |  |  |  |  |  | 1 |  |  |  | 1 |  |  |  |  |
| **ars** |  |  | · | 2 | 2 |  |  | 1 |  |  |  | 4 |  |  |  |  |  |  |  | 1 | 3 |  |  |  |  | 2 |  |  |  |  |  |  |  |
| **bosses** |  |  |  | · |  |  |  |  |  |  |  | 4 |  |  |  | 2 |  |  |  |  |  |  |  |  |  |  | 1 |  | 5 |  |  |  |  |
| **botania** |  |  | 1 | 1 | · |  |  | 1 |  |  |  | 3 |  |  |  |  |  |  |  |  | 5 |  |  |  |  |  |  |  | 4 |  |  |  |  |
| **brewing** |  |  |  |  |  | · |  |  |  |  |  | 5 |  |  | 2 |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |  |
| **computers** |  |  |  |  |  |  | · | 6 | 3 |  |  | 5 |  |  |  | 1 |  |  | 1 |  | 2 |  |  |  |  |  |  |  |  |  |  |  |  |
| **create-core** |  |  |  |  |  |  |  | · | 4 | 1 |  | 32 |  |  |  | 1 |  |  |  |  | 5 |  |  |  |  |  |  |  | 15 |  |  |  |  |
| **create-power** |  |  |  |  |  |  |  | 12 | · |  |  | 10 |  |  | 1 |  |  |  | 2 |  | 5 |  |  |  |  |  |  |  | 5 | 1 |  |  | 1 |
| **decor** |  |  |  |  |  |  |  | 21 |  | · |  | 22 |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  | 44 |  |  |  |  |
| **depths** |  |  |  |  |  |  |  |  |  |  | · | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 5 |  |  |  |  |
| **exile** |  |  |  | 7 |  |  |  | 2 | 2 | 12 | 2 | · | 24 | 1 | 1 | 6 |  |  | 3 |  | 1 | 3 |  |  | 5 | 1 | 4 |  | 7 |  | 1 |  |  |
| **fauna** |  |  |  | 10 |  |  |  |  |  |  |  | 5 | · |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 15 |  |  |  |  |
| **fishing** |  |  |  |  |  |  |  | 1 |  |  |  | 2 |  | · |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 2 |  |  |  |  |
| **food** |  |  |  |  |  |  |  | 8 |  |  | 3 | 47 | 3 |  | · | 2 |  |  |  |  | 1 | 7 |  |  |  |  | 1 |  | 20 |  |  |  |  |
| **gear** |  |  |  | 8 |  |  |  | 2 |  |  |  | 21 | 2 |  |  | · |  |  |  |  | 1 |  |  |  |  |  | 2 |  | 9 |  |  |  |  |
| **goety** |  |  | 2 | 1 |  |  |  |  |  |  |  | 4 |  |  |  |  | · |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |
| **guns** |  |  |  |  |  |  |  | 1 |  |  |  | 6 |  |  |  | 1 |  | · |  |  |  |  |  |  |  |  |  |  | 2 |  |  |  |  |
| **late-tech** |  |  |  |  |  |  |  | 9 | 5 |  |  | 17 |  |  |  |  |  |  | · |  | 8 |  |  |  |  | 3 |  |  | 2 | 1 |  |  |  |
| **magic** |  |  |  | 2 |  |  |  | 8 |  |  |  | 7 |  |  |  | 2 |  |  |  | · | 4 |  |  |  |  |  | 1 |  | 3 |  | 1 |  |  |
| **materials** |  |  |  |  |  |  |  | 7 |  |  |  | 13 |  |  |  | 1 |  |  |  |  | · |  |  |  |  |  |  |  | 2 |  |  |  |  |
| **nature** |  |  |  | 4 |  |  |  | 2 | 1 |  |  | 9 |  |  |  |  |  |  |  |  | 2 | · |  |  |  |  |  |  | 10 |  |  |  |  |
| **nether** |  |  |  | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | · |  |  |  |  |  |  |  |  |  |  |
| **pastimes** |  |  |  |  |  |  |  | 1 |  |  |  | 5 |  |  |  |  |  |  |  |  | 1 |  |  | · |  |  |  |  | 1 |  |  |  |  |
| **quark** |  |  |  |  |  |  |  |  |  |  |  | 4 | 4 |  |  |  |  |  |  |  | 1 | 2 |  |  | · |  |  |  | 24 |  |  |  |  |
| **storage** |  |  |  |  |  |  |  | 4 | 1 |  |  | 12 |  |  |  |  |  |  | 4 |  | 3 |  |  |  |  | · |  |  | 2 |  |  |  |  |
| **twilight** |  |  |  |  |  |  |  | 1 |  |  |  | 5 |  |  |  | 2 |  |  |  |  |  |  |  |  |  |  | · |  | 3 |  |  |  |  |
| **undergarden** |  |  |  |  | 1 |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |  | 1 |  |  |  |  |  |  | · | 1 |  |  |  |  |
| **vanilla** |  |  |  |  |  |  |  | 1 |  |  |  | 9 |  |  |  |  |  |  |  |  |  | 5 |  |  |  |  |  |  | · |  |  |  |  |
| **vehicles** |  |  |  | 2 |  |  |  | 21 |  | 1 |  | 38 |  |  | 1 | 3 |  |  | 1 |  | 5 |  |  |  | 1 |  | 2 |  | 10 | · |  |  |  |
| **vitae** |  |  | 3 |  | 1 |  |  |  |  |  |  | 2 |  |  |  | 1 |  |  |  | 1 | 2 |  |  |  |  | 2 |  |  |  |  | · |  |  |
| **weathering** |  |  |  |  |  |  |  |  |  | 3 |  | 5 |  |  |  |  |  |  |  |  |  | 3 |  |  | 1 |  | 1 |  | 8 |  |  | · |  |
| **wiring** |  |  |  |  |  |  |  |  | 2 |  |  | 4 |  |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  |  |  |  |  |  | · |

Carriers: gate 314, material 214, part 195, place 144, host 108, hook 102, drop 71, power 51, fluid 14, trade 8, carry 7

## Survive

| Act | Mod | Subsystem | Role | Takes from | Feeds |
| --- | --- | --- | --- | --- | --- |
| 0 | Alex's Mobs Delight | Dishes from Alex's Mobs drops (`amcdelight:dishes`) | Gives Alex's Mobs meats a kitchen: every dish sits at its source mob's act, and the fats merge into Naturalist's one fat. | `alexsmobs:creatures` (drop); `farmersdelight:kitchen` (gate); `exile_core:food` (hook) | leaf |
| 0 | Create | Create foods: flour, dough, honey, chocolate, sweet roll, builder's tea (`create:food`) | Milled flour and mixed chocolate, honey and tea: Create's foods, with calories and spoilage from Core's table. | `minecraft:farming` (material); `exile_core:food` (hook) | `createaddition:cakes` |
| 0 | Duckling | Ducks and the quackling (`duckling:ducks`) | The pack's one duck (Hybrid Birds' and Naturalist's merge here, #614): river ducks give duck meat and eggs; the rare swamp quackling fishes and trades its catch (coins once #640 lands). | `minecraft:terrain` (place) | `exile_core:food`; `exile_frontier:bestiary` |
| 0 | Enhanced Celestials | Lunar events (blood, blue, harvest and super moons) (`enhancedcelestials:lunar_events`) | Random overworld nights change the night: a blood moon doubles monster spawns and blocks sleep, a harvest moon gives better harvests; the blue moon's chest luck is emptied (fit: #613). | `minecraft:mobs` (host); `minecraft:farming` (host) | leaf |
| 0 | Exile Core | Body: calories, stomach, continence, sickness, adrenaline (`exile_core:body`) | Hunger is calories and a stomach, waste is a meter, sickness and adrenaline change what the body can do: the need every food and medicine mod answers. | `exile_core:food` (hook); `exile_core:alchemy` (hook); `exile_core:climate` (hook) | `simplehats:hats`; `firstaid:limbs`; `ftbultimine:veinmining`; `paraglider:shared_wheel` |
| 0 | Exile Core | Climate (`exile_core:climate`) | Temperature from season, biome and altitude reaches the body; shelter and clothing answer it. | `sereneseasons:seasons` (hook); `weather2:storms` (hook) | `exile_core:body` |
| 0 | Exile Core | Food: calories and spoilage (`exile_core:food`) | Every food item has calories and a spoil time from one table, so every food mod's dishes are comparable. | `minecraft:farming` (material); `exile_core:stations` (gate); `mowziesmobs:creatures` (drop); `twilightforest:drying` (material); `twilightforest:dimension` (drop); `naturalist:animals` (drop); `alexsmobs:creatures` (drop); `tide:fishing` (drop); `spawn:creatures` (drop); `species:creatures` (drop); `duckling:ducks` (drop) | `botania:mana`; `brewinandchewin:keg`; `create:food`; `exile_core:body`; `exile_legends:hazards`; `exile_scp:gut`; `farmersdelight:kitchen`; `farmersdelight:feasts`; `garnished:nuts`; `garnished:kitchen`; `garnished:far_cuisine`; `create_confectionery:chocolate`; `createcafe:drinks`; `expandeddelight:pantry`; `kaleidoscope_cookery:wok`; `vinery:winery`; `oceansdelight:dishes`; `amcdelight:dishes`; `accdelight:dishes`; `culturaldelights:kitchen`; `culturaldelights:drinks`; `complicated_bees:products` |
| 0 | Exile Core | Hints (`exile_core:hints`) | Contextual first-time tips in the Ledger, fired by what the player touches. | `exile_core:ledger` (hook) | leaf |
| 0 | Exile Core | Backgrounds and starter kits (`exile_core:kits`) | A background picks a starting kit and skill lean, so each player starts on a different verb. | root | leaf |
| 0 | Exile Core | The Ledger (`exile_core:ledger`) | The one guide book: hints, the bestiary and recipes in one place; every mod's guide or quest book is hidden in its favour. | root | `exile_core:hints`; `exile_core:act_staging` |
| 0 | Exile Core | Skills (21) (`exile_core:skills`) | Every verb levels a skill and every skill gates a tier: the one progression clock under all the mods. | root | `aether:dimension`; `ars_nouveau:glyphs`; `brewinandchewin:keg`; `brewinandchewin:keg`; `computercraft:computers`; `computercraft:turtles`; `computercraft:colour`; `create:kinetics`; `create:processing`; `create:fluids`; `create:steam`; `create:contraptions`; `create:logistics`; `create:vaults`; `create:packages`; `create:trains`; `create:palette`; `create:signals`; `create_connected:kinetics`; `create_connected:storage`; `create_connected:controls`; `gnkinetics:gears`; `petrolsparts:gearing`; `createcasing:encased`; `createaddition:rolling`; `createaddition:power`; `light_bulb_addon_create_crafts_and__addions:fittings`; `light_bulb_addon_create_crafts_and__addions:high_voltage`; `createdieselgenerators:burner`; `createdieselgenerators:engines`; `create_new_age:solar`; `createhorsepower:horse_crank`; `chiselsandbits:bits`; `dndesires:fan_processing`; `bits_n_bobs:kinetic_extras`; `alexscaves:caves`; `alexscaves:tech`; `exile_core:stations`; `exile_core:alchemy`; `magnumtorch:ward_torch`; `animal_feeding_trough:trough`; `tide:fishing`; `seeddelight:forage`; `delightfulcreators:kitchen`; `farmersdelight:kitchen`; `farmersdelight:crops`; `farmersdelight:feasts`; `garnished:nuts`; `garnished:kitchen`; `garnished:far_cuisine`; `create_confectionery:chocolate`; `createcafe:crops`; `createcafe:drinks`; `rightclickharvest:harvest`; `expandeddelight:crops`; `expandeddelight:pantry`; `kaleidoscope_cookery:wok`; `vinery:vineyard`; `vinery:winery`; `culturaldelights:crops`; `culturaldelights:kitchen`; `culturaldelights:woods`; `tconstruct:tools`; `tconstruct:smeltery`; `apotheosis:affixes`; `apothic_enchanting:enchanting`; `parcool:moves`; `ftbultimine:veinmining`; `goety:necromancy`; `goety:altar`; `goety:spells`; `irons_artifice:guns`; `cgs:heavy_guns`; `oritech:machines`; `oritech:power`; `oritech:atomic`; `oritech:reactor`; `celestech:space`; `celestech:refining`; `celestech:stellar`; `celestech:implants`; `celestech:drones`; `rocketnautics:titanium_ore`; `rocketnautics:alloy`; `rocketnautics:rockets`; `irons_spellbooks:spells`; `irons_spellbooks:scribing`; `irons_spellbooks:portals`; `create_enchantment_industry:enchanting`; `tfmg:industry`; `tfmg:concrete`; `tfmg:metalwork`; `alloyed:alloys`; `create_mechanical_extruder:extruder`; `dynamictrees:trees`; `complicated_bees:bees`; `complicated_bees:mellarium`; `butterflies:bugs`; `mysticalagriculture:resource_crops`; `autumnity:maple`; `exposure:photography`; `immersive_melodies:instruments`; `ae2:certus`; `ae2:network`; `ae2:spatial`; `extendedae:addons`; `megacells:bulk`; `storagedrawers:drawers`; `sophisticatedbackpacks:backpacks`; `minecraft:farming`; `minecraft:fishing`; `create_hypertube:tubes`; `railways:trains`; `railways:locometal`; `create_train_parts:train_parts`; `bellsandwhistles:train_dressing`; `createrailwaysnavigator:navigator`; `pantographsandwires:catenary`; `pantographsandwires:masts`; `createbigcannons:artillery`; `creategbd:turrets`; `paraglider:glider`; `paraglider:shared_wheel`; `create_jetpack:jetpack`; `simulated:vehicles`; `simulated:sensors`; `simulated:autopilot`; `aeronautics:propellers`; `aeronautics:propellers`; `aeronautics:smart_propellers`; `aeronautics:airships`; `offroad:wheels`; `offroad:earthworks`; `horseman:riding`; `astikorcartsredux:carts`; `neovitae:blood`; `immersive_weathering:soils`; `enderio:conduits` |
| 0 | Exile Legends | Vermin, seeps and heat (`exile_legends:hazards`) | Rats at open food, seeps that flood tunnels, fire and lava that read a material heat table: the world pushes back on careless building. | `exile_core:food` (hook); `exile_core:fire` (hook) | leaf |
| 0 | Farmer's Delight | The kitchen: cutting board, stove, cooking pot, skillet (`farmersdelight:kitchen`) | The pack's hand kitchen before Create: raw cuts on the cutting board at Act 0, then soups, salads, sandwiches and drinks in the pot and skillet at Act 1; every other food mod builds on its intermediates. | `farmersdelight:crops` (material); `minecraft:farming` (material); `minecraft:fishing` (material); `minecraft:workshop` (gate); `tconstruct:tools` (gate); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | `brewinandchewin:keg`; `seeddelight:forage`; `delightfulcreators:kitchen`; `farmersdelight:feasts`; `garnished:kitchen`; `create_confectionery:chocolate`; `expandeddelight:salt`; `expandeddelight:pantry`; `kaleidoscope_cookery:wok`; `oceansdelight:dishes`; `amcdelight:dishes`; `accdelight:dishes`; `culturaldelights:kitchen`; `paraglider:updrafts` |
| 0 | First Aid | Per-limb health and medicine (`firstaid:limbs`) | Damage lands on a body part, only the torso is fatal, and Core applies the injury penalties; painkillers, injectors and the Act 3 defibrillator treat it until Core's draughts take over. | `exile_core:body` (hook); `exile_core:stations` (gate) | `neovitae:blood` |
| 0 | GraveStone | Graves and obituaries (`gravestone:graves`) | On death your items go into a grave where you fell, with an obituary: the pack's one keep-your-stuff rule (Twilight's charms of keeping are cut to it). | `exile_core:stations` (gate) | leaf |
| 0 | Immersive Weathering: Renewed | Frost, icicles and thin ice (`immersive_weathering:cold`) | Cold shows on the world: frost on grass and glass, icicles under eaves, thin ice on still water that breaks underfoot. Gap: #510: snowfall-driven frost and icicles read Exile Core's Sky. | `sereneseasons:seasons` (hook); `minecraft:terrain` (place) | leaf |
| 0 | Immersive Weathering: Renewed | Charred wood and soot (`immersive_weathering:fire_marks`) | Fire leaves marks: wood it touches chars, chimneys and fires coat nearby walls in soot, and scraping soot off is a lung-sickness exposure. | `exile_core:fire` (hook) | leaf |
| 0 | Minecraft | Fishing (`minecraft:fishing`) | Fish from any water at Act 0, with fishing loot set to the act: the early protein that needs no field. | `exile_core:skills` (gate) | `farmersdelight:kitchen`; `oceansdelight:dishes`; `culturaldelights:kitchen` |
| 0 | Ocean's Delight | Squid, fugu, stuffed fish, guardian dishes (`oceansdelight:dishes`) | The sea's kitchen: squid tentacles cut with the dagger and fugu at Acts 0-1, guardian and Elder Guardian dishes once the monuments open at Act 5. | `minecraft:fishing` (material); `minecraft:mobs` (drop); `farmersdelight:kitchen` (gate); `exile_core:food` (hook) | leaf |
| 0 | Seed Delight | Rosehips, cherries, pinecones and seed dishes (`seeddelight:forage`) | Forage cut on the board from rose bushes, cherry leaves and spruce saplings, cooked with acorns, sunflower seeds and pine nuts into jams, teas, pies and nut dishes. | `minecraft:farming` (material); `crittersandcompanions:animals` (material); `spawn:creatures` (material); `alexscaves:caves` (material); `farmersdelight:kitchen` (part); `exile_core:skills` (gate) | leaf |
| 0 | Serene Seasons | Seasons, crop fertility, the calendar (`sereneseasons:seasons`) | The one season clock: eight-day sub-seasons that decide which crops grow (every crop in the pack is tagged), what the climate is, and when greenhouses matter; read on the calendar and, from Act 1, the brass season sensor. | root | `exile_core:climate`; `farmersdelight:crops`; `garnished:nuts`; `createcafe:crops`; `expandeddelight:crops`; `vinery:vineyard`; `culturaldelights:crops`; `dynamictrees:trees`; `autumnity:food`; `minecraft:farming`; `immersive_weathering:cold` |
| 0 | Tide (our fork) | Fishing (`tide:fishing`) | The one fishing engine: catches by water, biome, depth, weather, time and moon, the minigame and crates; Fishing opens each kind of water by level. | `exile_core:skills` (gate); `minecraft:terrain` (place) | `exile_core:food`; `create_integrated_farming:roosts` |
| 0 | The Twilight Forest | Drying racks and banisters (`twilightforest:drying`) | The pack's one drying rack, in every wood from Act 0: meat to jerky, mud to clay, barked hides to leather and raw hides to rawhide strips, treated to tanned leather; banisters and hollow logs for every vanilla wood ride along. | `minecraft:wood` (material); `minecraft:farming` (material); `exile_core:stations` (gate) | `exile_core:food`; `twilightforest:travellers_gear` |
| 0 | Weather, Storms & Tornadoes | Storms, tornadoes, sandstorms and wind (`weather2:storms`) | The pack's one weather engine: what the weather is (storms, tornadoes, sandstorms, wind); Exile Core decides what it does. | `minecraft:terrain` (place) | `exile_core:climate`; `immersive_weathering:sand_and_lightning` |
| 1 | Autumnity | Foul berries, maple syrup, pumpkin bread and foul soup (`autumnity:food`) | Autumn foods: maple syrup (the pack's one syrup, the topping for Supplementaries' pancakes), pumpkin bread, and foul berries whose Foul Taste lets you eat past full. | `autumnity:maple` (part); `autumnity:biomes` (place); `minecraft:farming` (material); `sereneseasons:seasons` (gate); `exile_core:stations` (gate) | leaf |
| 1 | Brewin' and Chewin' | The keg, ferments and cheese (`brewinandchewin:keg`) | Fermenting is its verb: beer, mead, spirits and cheese in the keg at Act 1, warmer brews with the heating cask at 4; drinks are fluids that pour through Create. | `farmersdelight:crops` (part); `exile_core:fire` (hook); `exile_core:skills` (gate); `minecraft:farming` (material); `farmersdelight:kitchen` (gate); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 1 | Create Crafts & Additions | Honey and chocolate cakes (`createaddition:cakes`) | Cakes from a Create dough base filled with honey or chocolate by spout. | `create:food` (part) | leaf |
| 1 | Cultural Delights | Keg drinks: cola, ginger beer, spirits, cocktails, vinegar and pickles (`culturaldelights:drinks`) | CD's own drinks, moved from its vat to the one fermenter (Brewin' and Chewin's keg): a cold keg chills, a warm keg distils. Beer, vodka, mead, rum, wine and cider are other mods' drinks. | `culturaldelights:crops` (material); `minecraft:farming` (material); `exile_core:stations` (gate); `exile_core:food` (hook) | leaf |
| 1 | Cultural Delights | World dishes: tacos, burritos, curries, rolls, toasts, muffins and the oven (`culturaldelights:kitchen`) | Mexican, Japanese, Indian, British and American dishes from the new crops on Farmer's Delight's stations, plus a brick oven for its own bakes; complex plates carry table effects. | `culturaldelights:crops` (material); `farmersdelight:crops` (material); `minecraft:farming` (material); `minecraft:fishing` (material); `farmersdelight:kitchen` (gate); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 1 | Create: Dreams & Desires | Milkshakes (`dndesires:milkshakes`) | Five milkshakes mixed in a Create mixer from sugar, snow and a flavour: a cold Act 1 drink. | `minecraft:farming` (material); `create:processing` (gate) | leaf |
| 1 | Expanded Delight | Juicer, casks, jams, cheese and dishes (`expandeddelight:pantry`) | Two verbs no other kitchen has: the juicer presses fruit into juice, and casks age milk into cheese wheels; jams and dishes build on them. | `expandeddelight:crops` (material); `expandeddelight:salt` (material); `farmersdelight:kitchen` (part); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 1 | Kaleidoscope Cookery | The wok, stockpot, steamer, teapot and rice bowls (`kaleidoscope_cookery:wok`) | The in-world cuisine: stir-fry in a wok with oil and the kitchen shovel, simmer under a stockpot lid, steam buns, brew tea; on any Farmer's Delight heat source, for its own dishes only. | `farmersdelight:kitchen` (gate); `farmersdelight:crops` (material); `expandeddelight:crops` (material); `create:processing` (material); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 1 | Let's Do Vinery | The fermentation barrel, wine and its ageing, cellar furniture (`vinery:winery`) | Ageing is its verb: wine is made in the barrel and grows stronger with age on the bottle; it never spoils. The keg stays the one fermenter for everything else. | `vinery:vineyard` (material); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 2 | Alex's Caves Delight | Cave cuisine from Alex's Caves (`accdelight:dishes`) | The underground kitchen: each dish opens with its cave (Primordial 2 to Toxic 8), so a meal tells you how deep you have been. | `alexscaves:creatures` (drop); `alexscaves:caves` (place); `farmersdelight:kitchen` (gate); `exile_core:food` (hook) | leaf |
| 2 | Farmer's Delight | Complex dishes and feasts (`farmersdelight:feasts`) | Pies, pastas, roasts and placed feasts assembled from kitchen intermediates; the only dishes that carry a table effect (steady hands, green thumb, taut line) through Core's food table. | `farmersdelight:kitchen` (part); `complicated_bees:products` (material); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 3 | Create Confectionery | Chocolate, caramel and sweets (`create_confectionery:chocolate`) | Cocoa crushed and pressed into chocolate and caramel fluids in a heated mixer, then bars, candies, glazed berries and marshmallows: the pack's one molten-sugar line, which Cafe's drinks also draw on. | `create:processing` (part); `farmersdelight:kitchen` (part); `minecraft:farming` (material); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | `create_confectionery:decor`; `createcafe:drinks` |
| 3 | Create Cafe | Coffee, boba, milk teas and iced coffees (`createcafe:drinks`) | The pack's drinks: beans roasted and milled, boba from tapioca, teas and iced coffees filled by the spout; drinks, not meals, in the food table. | `createcafe:crops` (material); `create:processing` (part); `create_confectionery:chocolate` (fluid); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook); `twilightforest:dimension` (material) | leaf |
| 3 | Delightful Creators | Farmer's Delight by Create: soup fluids, assembled dishes, the mechanical cutter (`delightfulcreators:kitchen`) | The Act 3 machine rung of the hand kitchen: the mixer makes soups as fluids, the spout bowls them, sequenced assembly builds Farmer's Delight's dishes and the mechanical cutter runs the board's cuts on a belt. | `farmersdelight:kitchen` (part); `create:kinetics` (power); `create:processing` (part); `exile_core:skills` (gate) | leaf |
| 3 | Garnished | Create nut kitchen: cracking, garnish, glazes, pastries (`garnished:kitchen`) | Nuts cracked on the millstone, coated in garnish, honey or chocolate and baked into pastries: the Act 3 kitchen that runs on Create machines rather than the pot. | `garnished:nuts` (material); `create:processing` (part); `chemlib:elements` (part); `farmersdelight:kitchen` (part); `exile_core:stations` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 4 | Garnished | Nether and End cuisine (`garnished:far_cuisine`) | The only dishes made from Nether and End flora (sepia fungus, crimson tusk, soul roots, chorus, ender jelly), so food keeps a new verb in each later dimension. | `minecraft:nether` (place); `minecraft:end` (place); `create:processing` (gate); `exile_core:skills` (gate); `exile_core:food` (hook) | leaf |
| 5 | Aether Addon: Enhanced Extinguishing | Torches and lanterns go out in the Aether (`aether_enhanced_extinguishing:extinguishing`) | A torch or lantern placed in the Aether becomes its extinguished block instead of being refused, so light there has to come from ambrosium. | `aether:dimension` (place) | leaf |
| 9 | CelesTech | Implants (`celestech:implants`) | The one implant system: augments fitted at the implant table, including the hermetic seal that is the pack's one way to breathe in vacuum; the fork makes them Exile Core stats in body parts (hook 5). | `chemlib:elements` (part); `celestech:stellar` (part); `exile_core:skills` (gate) | `rocketnautics:vacuum_gear` |
| 9 | Create Cosmonautics | Anchor boots and the space helmet (`rocketnautics:vacuum_gear`) | Staying on a ship in zero g and breathing in vacuum, until a Tinkers anchor modifier and CelesTech's hermetic seal take the jobs (ledger hooks). | `rocketnautics:alloy` (part); `celestech:implants` (hook) | leaf |
