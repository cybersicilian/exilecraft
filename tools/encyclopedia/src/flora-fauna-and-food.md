This tab lists the living world and the food made from it: every plant and animal species by region and act, what each one feeds, and the whole culinary system (Ian, 28 Nov 2026). It is the source for species, ingredients, dishes, kitchens and preservation, and for each food's calories and nutrients. It follows the Design tab's rules for climate, soil, genetics, calories, the stomach and spoilage. It follows the Materials tab for every chemical. Exile Core owns the tables: one flora table, one fauna table and one food table, all JSON. Exile Frontier owns the custom biomes and the creatures that live only there.

**This is a first draft.** Numbers are starting values to tune in playtests.

## Every species feeds a system

Each species in the pack has to feed at least two of the systems below. Anything that feeds none is cut, or retextured into something that does.

| System | What a species gives it |
| --- | --- |
| Meals | Calories and the four nutrients (carbs, protein, fat, vitamins) |
| Alchemy | A plant extract or animal reagent with properties (restorative, stimulant, toxic, volatile) |
| Genetics | A genome with alleles worth breeding (yield, climate range, temperament, colour) |
| Tinkers | A binding, handle, bowstring, fletching or modifier ingredient |
| Industry | Latex, oil, wax, fibre, tannin, glue, dye |
| Trade | Goods that townsfolk buy, priced by the economy thread |
| Soil | Manure, bone meal, fish meal, compost |

## Flora and fauna by region

Climate is the band in which a species thrives, given as temperature (cold, cool, mild, warm, hot) and rain (dry, moderate, wet). Outside its band a crop grows slowly or not at all, and a wild species thins out. Vanilla mobs stay but take on the jobs listed here. "Ours" marks species added by Exile Core or Frontier.

### Temperate lowlands: plains, forests, meadows, rivers (Act 0)

| Species | Kind | Climate | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Emmer wheat | Crop (wild grass at first) | Mild, moderate | Grain, straw | Meals (carbs); straw for thatch and bedding; genetics (yield, cold) |
| Barley | Crop | Cool to mild | Grain | Meals; malt for ale and ethanol |
| Flax | Crop | Mild, moderate | Fibre, linseed | Industry (linen, bowstrings, linseed oil for finishes); meals (fat) |
| Cabbage, onion, carrot | Crops (Farmer's Delight) | Mild | Vegetables | Meals (vitamins) |
| Wild berries (bramble, bilberry) | Wild shrub | Mild, moderate | Berries | Meals (vitamins); dye (purple); mead and wine |
| Yarrow | Wild herb (ours) | Mild | Leaves | Alchemy (restorative: stops bleeding); the first bandage poultice |
| Meadowsweet | Wild flower (ours) | Mild, wet | Flowers | Bees' flower; alchemy (restorative, pain relief) |
| Oak, birch, beech | Trees | Mild | Logs, bark, nuts | Wood species traits; tannin from oak bark; acorns and beechnuts as feed and flour |
| Cow | Livestock | Mild | Beef, hide, milk, manure | Meals (protein, fat); leather bindings; dairy; soil |
| Sheep | Livestock | Cool to mild | Mutton, wool, manure | Meals; wool for cloth and furniture; soil |
| Pig | Livestock | Mild | Pork, lard, manure | Meals (fat); lard for cooking and soap; soil |
| Chicken | Livestock | Mild | Eggs, poultry, feathers | Meals; fletching for arrows |
| Red deer | Wild (ours) | Cool to mild | Venison, antler, hide | Meals; antler handles (Tinkers, Act 0); trade |
| Rabbit | Wild | Mild | Meat, fur | Meals (lean protein); fur lining (cold modifier) |
| Trout, carp | River fish | Cool to mild water | Fish, bones, scales | Meals; fish meal for soil; bait |
| Earthworm, beetle | Bugs from digging and logs | Any soil | Bait | Fishing bait; chicken feed |

### Cold: taiga, snow, mountains (Acts 0 to 1)

| Species | Kind | Climate | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Rye | Crop | Cold to cool | Grain | Meals (dense bread); whiskey |
| Potato, turnip | Crops | Cold to cool | Tubers | Meals (carbs); starch for glue |
| Lingonberry, cloudberry | Wild shrubs | Cold | Berries | Meals (vitamins); preserves |
| Spruce, pine | Trees | Cold to cool | Logs, resin, pine nuts | Pitch and turpentine (industry); torch fuel; meals (fat) |
| Lichen | Wild (ours) | Cold, any rain | Lichen | Dye (yellow, green); alchemy (restorative); goat feed |
| Goat | Livestock | Cold, mountains | Meat, milk, horn | Cheese; horn handles and bow limbs (Tinkers) |
| Elk | Wild (ours) | Cold | Meat, large hide, antler | Meals; heavy leather; antler |
| Polar bear, wolf | Wild | Cold | Fat, fur, fangs | Fur lining; fangs as a serrated modifier ingredient |
| Salmon, char | Cold-water fish | Cold water | Fish, roe | Meals (fat, protein); roe as bait and a delicacy for trade |

### Warm and wet: jungle, swamp, mangrove (Acts 1 to 2)

| Species | Kind | Climate | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Rubber tree | Tree (ours) | Hot, wet | Latex (tapped), logs | Raw rubber for belts; vulcanized rubber (Act 1); Tinkers grips |
| Rice | Crop (Farmer's Delight) | Warm, wet paddies | Grain, straw | Meals (carbs); rice wine and vinegar |
| Sugarcane | Crop | Warm, wet | Cane | Sugar; molasses; ethanol |
| Cocoa, coffee (ours) | Crops | Hot, wet | Beans | Meals; stimulant (alchemy) |
| Banana, mango (ours) | Fruit trees | Hot, wet | Fruit | Meals (vitamins, carbs); genetics (fruit trees) |
| Pitcher plant | Wild (ours) | Warm, wet | Digestive fluid | Alchemy (toxic, corrosive); a tanning accelerant |
| Reed | Wild | Any, wet | Reeds | Paper; thatch; bowstrings at Act 0 |
| Frog | Wild | Warm, wet | Legs, skin slime | Meals; alchemy (toxic, from tropical frogs) |
| Water buffalo (ours) | Livestock | Warm, wet | Meat, milk, hide | Dairy; heavy hide; draught for vehicles |
| Catfish, eel | Swamp fish | Warm water | Fish, oil | Meals (fat); fish oil (lamp fuel, finishes) |
| Swamp mosquito (ours) | Pest | Warm, wet |  | Carries swamp fever (sickness); bats and frogs keep it down |

### Arid: desert, savanna, badlands (Acts 1 to 3)

| Species | Kind | Climate | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Millet, sorghum (ours) | Crops | Hot, dry | Grain | Meals (carbs); genetics (drought tolerance to cross into wheat) |
| Cactus, prickly pear | Wild | Hot, dry | Pads, fruit, water | Meals; green dye; water when no other source |
| Date palm (ours) | Tree | Hot, dry | Dates, fibre | Meals (carbs, dense); rope |
| Agave (ours) | Wild | Hot, dry | Sap, fibre | Sisal rope; syrup; ethanol |
| Saltbush (ours) | Wild | Hot, dry, salty | Leaves, ash | Soda ash (glass flux); goat feed |
| Camel | Livestock (ours) | Hot, dry | Milk, hide, fibre | Carries loads (vehicles); dairy |
| Scorpion | Wild (ours) | Hot, dry | Venom, chitin | Alchemy (toxic); a poison modifier ingredient |
| Armadillo | Wild | Warm, dry | Scutes | Armour plating modifier ingredient |

### Coasts and ocean (Acts 0 and up)

| Species | Kind | Climate | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Kelp | Sea plant | Cool to mild sea | Kelp | Meals (vitamins); soda ash and iodine (chemistry); no longer belt material |
| Samphire (ours) | Coastal plant | Mild, salty | Shoots | Meals; soda ash |
| Cod, mackerel, sardine | Sea fish | Mild water | Fish, oil | Meals (protein, fat); fish sauce (fermented) |
| Tuna, swordfish | Deep sea fish | Warm water | Fish, bill | Meals; a bill as a piercing modifier ingredient |
| Crab, lobster (ours) | Shellfish (traps) | Coastal | Meat, shell | Meals; shell lime (calcium carbonate) |
| Oyster (ours) | Shellfish | Coastal | Meat, pearls | Meals; pearls as Apotheosis gem bases (trade) |
| Seal (ours) | Wild | Cold coast | Blubber, pelt | Lamp oil; fur lining |
| Squid, glow squid | Wild | Sea | Ink, glow ink | Black dye, writing ink; glowing dye |

### Story regions (Frontier biomes)

| Species | Region | Act | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Starmoss (ours) | Starfall craters | 1 | Glowing moss | Alchemy (Resonium trace: restorative + Resonance); light |
| Crater beetle (ours) | Starfall craters | 1 | Starglass-dusted shells | A shimmer modifier ingredient; trade |
| Waxen and verdigris bees | The Waxen Hollow | 2 | Combs, wax, royal jelly | Bees and genetics (Design tab) |
| Chime lily (ours) | The Dissonance, once purified | 2 | Bulbs | Tuned solution for the Harmonizer; alchemy (stimulant) |
| Shardling (ours) | The Dissonance | 2 | Shardglass chips | Shardglass; spider silk bowstrings |
| Cogvine (ours) | Verdigris Wilds | 3 | Coiled vine | Springs for Create (springvine rope); Cogvine Anklet |
| Copperleaf fern (ours) | Verdigris Wilds | 3 | Fronds | Verdigris dye; alchemy (toxic: copper salts) |
| Steam toad (ours) | Verdigris Wilds | 3 | Hot skin oil | Heat resistance modifier ingredient; meals |

### Underground (Acts 4 to 6)

| Species | Region | Act | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Glow berries, cave lichen | Lush caves | 4 | Berries | Meals; light |
| Blind cave fish (ours) | Underground lakes | 4 | Fish | Meals; fishing goal for the Descent |
| Truffle (ours) | Under oak roots, found by pigs | 4 | Truffles | Meals (a luxury: a big variety bonus); trade |
| Sculk bloom (ours) | Deep Dark | 6 | Echo pollen | Echo resonators; alchemy (Resonance) |

### The Nether (Acts 4 to 7)

| Species | Region | Act | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Crimson and warped fungi | Nether forests | 5 | Caps, stems | Meals (broths); hyphae fibre |
| Ember pepper (ours) | Crimson forest | 5 | Peppers | Spice; meals (vitamins); Warm Belly dishes |
| Ash wheat (ours) | Basalt deltas, after the Nether rework | 5 | Grain | The Nether's staple; bread for long trips |
| Hoglin | Nether forests | 5 | Meat, hide, tusk | Meals (protein, fat); a tusk serrated modifier |
| Strider | Lava seas | 5 | String, meat | Saddles; lava fishing bait |
| Magma cube, blaze | Nether | 4 to 7 | Cream, rods | Heat ladder fuels and alchemy (volatile), as in Materials |
| Lava eel (ours) | Lava seas | 6 | Eel, fire oil | Lava fishing; fire oil (Blazing fuel booster) |

### The End, space and the Reaches (Acts 8 to 10)

| Species | Region | Act | Gives | Feeds |
| --- | --- | --- | --- | --- |
| Chorus fruit | Outer End | 8 | Fruit | Meals (popped chorus is a dense ration base); teleport alchemy |
| Void lichen (ours) | Outer End islands | 8 | Lichen | Radiation resistance flask; dye |
| Starbarley (ours) | Sealed greenhouses | 9 | Grain | Space rations; grows in any climate under glass |
| Algae vat culture | Space stations | 9 | Algae | Oxygen; protein paste |
| One signature species per Reach | Each Reach | 10 | Its own ingredient | Frontier designs them; each gives one top-tier dish ingredient and one reagent |

### The wild-animal mods, species by species (fauna wave 1, #339)

Naturalist, Critters and Companions and Hybrid Birds (`docs/progression/families/fauna.md`). Climate is read from
where each mod spawns the animal (`tools/progression/generators/fauna/spawns.json`); what it gives is its ledger
note (`species.py`). Alleles are listed only for the animals bred as livestock; the rest are wild or tamed. The
seven species switched off for another mod's animal are not listed.

| Species | Mod | Act | Climate | Gives and feeds | Alleles (bred) |
| --- | --- | --- | --- | --- | --- |
| Deer | Naturalist | 0 | Cold to mild, moderate | The design's red deer: venison (meals), antler (Act 0 Tinkers handle), leather; rawhide strips; herd animal | - |
| Boar | Naturalist | 0 | Mild to warm, dry to moderate | Wild pig: pork, fat (lard, soap), hide; rawhide strips; herd animal. Charges when hit | - |
| Brown Bear | Naturalist | 0 | Cool to mild, moderate | Fur (cold lining). Neutral, mauls when provoked; eats honey and berries | - |
| Black Bear | Naturalist | 0 | Cold to mild, moderate | Fur. Shy; raids beehives | - |
| Songbird | Naturalist | 0 | Cold to hot, dry to wet | Feathers (fletching) | - |
| Firefly | Naturalist | 0 | Cold to warm, moderate to wet | Glow goop (light, alchemy); caught in a jar | - |
| Hedgehog | Naturalist | 0 | Cool to mild, moderate | Eats garden pests; morsel | - |
| Mole | Naturalist | 0 | Mild, moderate | Digs up dirt and fur; the farm pest that shows where soil is loose | - |
| Snail | Naturalist | 0 | Cold to warm, dry to wet | Snail shell (dyeable block; shell lime), slime | - |
| Snake | Naturalist | 0 | Cold to hot, dry to wet | Tooth, morsel; venom bites | - |
| Lizard | Naturalist | 0 | Cold to hot, dry to wet | Drops its tail when hit (lizard tail: meals); bone meal | - |
| Tortoise | Naturalist | 1 | Cold to hot, dry to wet | Scutes (the armour plating modifier the design gives armadillos); lays eggs | - |
| Alligator | Naturalist | 1 | Cold to warm, wet | Tooth; nests guarded; swamp predator | - |
| Capybara | Naturalist | 1 | Cold to warm, wet | Bushmeat, fur; other animals ride on it | - |
| Jungle Scorpion | Naturalist | 1 | Warm, wet | Poison gland (alchemy: toxic; the poison modifier ingredient) | - |
| Desert Scorpion | Naturalist | 1 | Hot, dry | The design's scorpion: poison gland (alchemy: toxic; poison modifier) | - |
| Komodo Dragon | Naturalist | 1 | Warm to hot, dry to wet | Bushmeat, hide; venomous | - |
| Elephant | Naturalist | 1 | Warm, dry | Bushmeat, hide; rawhide strips; herd animal. Candidate draught animal for vehicles (#30) | - |
| Giraffe | Naturalist | 1 | Warm, dry | Bushmeat; eats from treetops; rawhide strips; herd animal | - |
| Zebra | Naturalist | 1 | Warm, dry | Leather, bushmeat; rawhide; herd animal | - |
| Rhino | Naturalist | 1 | Warm, dry | Bushmeat, hide; charges; rawhide; herd | - |
| Hippo | Naturalist | 1 | Warm, dry to wet | Territorial in water; rawhide; herd | - |
| Lion | Naturalist | 1 | Warm, dry | Fur, tooth; hunts the herds | - |
| Tiger | Naturalist | 1 | Cold to hot, dry to wet | Fur, tooth; stalks | - |
| Ostrich | Naturalist | 1 | Warm, dry | Drumstick, feathers, ostrich egg | - |
| Vulture | Naturalist | 1 | Warm to hot, dry | Circles where something died: a Chronicle/bestiary cue. Feathers | - |
| Mammoth | Naturalist | 1 | Cold, moderate | The design's elk-sized cold game: mammoth meat, fat, fur; rawhide; herd | - |
| Ant | Naturalist | 1 | Warm, dry to wet | Carries food to the hill; the queen ant is an alchemy reagent | - |
| Bass | Naturalist | 0 | Cold to warm, wet | Fish (meals); bait | - |
| Catfish | Naturalist | 1 | Cold to warm, wet | The design's catfish: fish oil | - |
| Piranha | Naturalist | 1 | Warm, wet | Fish; bites in schools | - |
| Clam | Naturalist | 0 | Mild, wet | Clam meat (meals); shell lime | - |
| Starfish | Naturalist | 0 | Mild, wet | Decor block; bucketable | - |
| Jellyfish | Naturalist | 0 | Mild, wet | Slime; stings | - |
| Ray | Naturalist | 0 | Mild, wet | Crab meat | - |
| Anglerfish | Naturalist | 1 | Mild, wet | Fish, glowstone dust | - |
| Blobfish | Naturalist | 1 | Mild, wet | Fish | - |
| Giant Isopod | Naturalist | 1 | Mild, wet | Bone meal | - |
| Great White Shark | Naturalist | 1 | Warm, wet | Tooth; the open-water threat | - |
| Whale | Naturalist | 1 | Mild, wet | Fat (lamp oil, the design's blubber), fish | - |
| Otter | Critters and Companions | 0 | Mild, wet | Opens fished clams for pearls (the design's oyster pearls: trade, Apotheosis gem bases) | - |
| Ferret | Critters and Companions | 0 | Mild, moderate | Hunts chickens and rabbits; digs up loot when fed | - |
| Koi | Critters and Companions | 0 | Mild, wet | Fish; a school gives luck (Fishing) | - |
| Dragonfly | Critters and Companions | 0 | Mild to warm, wet | Wings (jumping spider taming); a pet that wears armour | - |
| Leaf Insect | Critters and Companions | 0 | Mild to warm, moderate to wet | Ambient; dances to music | - |
| Stick Bug | Critters and Companions | 0 | Mild to warm, moderate to wet | Ambient | - |
| Ladybug | Critters and Companions | 0 | Mild to warm, moderate to wet | Garden helper | - |
| Roly-Poly | Critters and Companions | 0 | Mild to warm, moderate to wet | Ambient; bait | - |
| Acorn Weevil | Critters and Companions | 0 | Mild to warm, moderate to wet | Companion that throws dirt | - |
| Stag Beetle | Critters and Companions | 0 | Mild to warm, moderate to wet | Hard-hitting companion | - |
| Jumping Spider | Critters and Companions | 1 | Mild to warm, moderate to wet | Silk: the design's spider silk bowstrings, silk lead | - |
| Red Panda | Critters and Companions | 1 | Warm, wet | Scares off neutral predators | - |
| Shima Enaga | Critters and Companions | 0 | Cold, moderate | Feathers | - |
| Sea Bunny | Critters and Companions | 0 | Mild to warm, wet | Slime (a bottle of it) | - |
| Dumbo Octopus | Critters and Companions | 1 | Mild to warm, wet | Gives a drowning player an air bubble | - |
| Goose | Hybrid Birds | 0 | Cool to mild, moderate to wet | Livestock: goose, eggs, feathers (down for bedding) | egg yield, down, temperament |
| Turkey | Hybrid Birds | 0 | Cool to mild, moderate | Livestock: fattened on wheat for more meat; the Friendsgiving bird (turducken) | fattening rate, size, plumage |
| Rooster | Hybrid Birds | 0 | Mild, moderate | Chicken meat, feathers; waking near one gives Rooster's Calling | egg yield, climate range, plumage |
| Guinea Fowl | Hybrid Birds | 1 | Warm, dry | Livestock: up to four keets per breeding | egg yield, heat range, plumage |
| Peacock | Hybrid Birds | 1 | Warm, wet | Feathers (dye, decor); eggs | plumage (dye), temperament |
| Swan | Hybrid Birds | 0 | Mild, wet | Ambient; eggs, feathers | - |
| Puffin | Hybrid Birds | 0 | Cold to cool, wet | Puffin meat: food on cold coasts | - |
| Seagull | Hybrid Birds | 0 | Cool to warm, wet | Follows anyone holding fish; drops fish | - |
| Pelican | Hybrid Birds | 0 | Mild to warm, wet | Follows anyone holding fish | - |
| Albatross | Hybrid Birds | 1 | Mild, wet | Ambient over open sea | - |

### Wild populations

Exile Core's wild populations (#21) hold every wild species to these rules; until they land, the mods' own spawning
stands.

1. **A region keeps a count per species**, seeded from its spawn weight there. Kills, captures (jars, cages, leads)
   and taming draw it down; animals bred in pens and their young are not counted.
2. **It regrows toward its cap only inside its climate band.** One band step out, spawns and regrowth halve; two
   steps out, the species does not spawn. Seasons move the band (a cold-band animal thins in summer lowlands).
3. **Predators regrow at half the rate of prey,** so a hunted-out wolf or lion range stays empty longer.
4. **Herds hunted below half draw wolves** to the farms nearby (Exile Legends' `#exile_legends:herd_animals`, live).
5. **Finite early (rule 5):** before Act 7 a region hunted to zero refills only from neighbouring regions, a few
   animals a season; mob farms in a box wait for Act 7.
6. **Pens are bounded** by the Feeding Trough's breeding cap and a nearby player, not by the wild count.

## The culinary system

Food comes in four tiers (Ian, 28 Nov 2026): raw, campfire, cooked and complex. Each tier needs more from the one before it: a complex dish is built from intermediates (dough, stock, sauce, pastry) and from lower-tier ingredients, so a good meal is a small production chain. The kitchen is something you build in the world, an idea taken from Cooking for Blockheads (which has a NeoForge 1.21.1 build). We build our own version in Exile Core, so it reads stockpiles, finite water, spoilage and the room scanner. Cooking for Blockheads itself is not in the pack.

### The four tiers

| Tier | What it is | Made at | From | Density | Example |
| --- | --- | --- | --- | --- | --- |
| Raw | Food eaten as found | Nowhere | Harvest, forage, catch | 1.0× | Berries, an apple, a carrot; raw meat and fish risk food poisoning |
| Campfire | One raw ingredient plus fire, smoke, drying or salt | Campfire, drying rack, salt pan (Act 0) | One raw ingredient | 1.25× | Roast meat, skewered fish, jerky, ash flatbread, herb tea |
| Cooked | One technique on raw or processed ingredients, at a kitchen station | Stove, oven, pot, pan, fryer (Act 1 and up) | Two to three ingredients, or one intermediate | 1.5× | Bread, porridge, boiled eggs, fried potatoes, simple soup |
| Complex | A dish assembled from at least one intermediate and other ingredients, often in several steps | A built kitchen with a Cook's Table (Act 1 and up; most from Act 3) | Intermediates plus raw, campfire or cooked ingredients | 2.0× | Meat pie, chowder, curry, lasagne, layered cake |

Density multiplies a food's nutrients per calorie. Higher tiers also balance better, because they combine ingredients. Only campfire, cooked and complex foods count as dishes for the meals variety bonus and for variety hearts. A complex dish counts twice towards variety hearts.

Table effects come from dishes. Every complex dish carries one, and a cooked dish can carry one from Cooking 60. A table effect is a work verb, never a bigger number: Steady Hands (no wobble in the forging game), Green Thumb (replant as you harvest), Taut Line (a fishing line that never snaps), Warm Belly (no chill from weather). The Skills and perks tab lists them.

### Intermediates

Intermediates are the parts of a complex dish. They aren't eaten on their own (most give nothing, a few give little), and they spoil on their own clock, so a kitchen makes them in batches and uses them up.

| Intermediate | Made from | Technique | Station | Act | Used in |
| --- | --- | --- | --- | --- | --- |
| Flour | Grain | Milling | Quern, then Create millstone | 0, 3 | Dough, batter, roux, pastry |
| Dough | Flour, water, yeast, salt | Kneading | Prep table | 1 | Bread, pizza, dumplings, pasta |
| Pastry | Flour, lard or butter, water | Rubbing in | Prep table | 1 | Pies, tarts, pasties |
| Batter | Flour, eggs, milk | Whisking | Prep table | 1 | Pancakes, fried fish, cakes |
| Stock | Bones or vegetables, water | Simmering | Pot | 1 | Soups, stews, risotto, sauces |
| Broth | Stock, meat or fungus | Simmering | Pot | 1 | Chowder, crimson broth, noodle soup |
| Butter, cream | Milk | Churning | Churn, then Create mixer | 1, 3 | Pastry, sauces, cakes |
| Cheese | Milk, rennet, salt | Curdling, then ageing | Cheese press, cellar | 1 | Pies, pasta, risotto |
| Cured meat | Meat, salt | Salting, then hanging | Larder, cellar | 1 | Sausages, ham, stews |
| Pickles | Vegetables, vinegar, salt | Pickling | Jar, barrel | 1 | Sides; complex dishes need a sour ingredient |
| Oil, lard | Seeds, nuts, pig fat | Pressing, rendering | Hand press, pot; Create press | 1, 3 | Frying, pastry, dressings |
| Sugar, syrup | Cane, beets, agave | Pressing and boiling | Pot; Create | 1, 3 | Cakes, preserves, glazes |
| Roux | Flour, butter | Cooking | Pan | 1 | Sauces, chowder |
| Sauce base | Tomato or roux, stock, herbs | Reducing | Pan | 3 | Pasta, curry, roasts |
| Pasta, noodles | Dough, eggs | Rolling, cutting | Prep table, then Create press | 3 | Pasta dishes, noodle soup |
| Spice mix | Peppers, seeds, herbs | Grinding | Mortar, then Create millstone | 5 | Curries, sausages, smoked meats |
| Custard | Eggs, milk, sugar | Gentle cooking | Pan | 3 | Tarts, cakes |
| Starmoss essence | Starmoss, stock | Resonance infusion | Resonance cookery | 7 | Resonant dishes |

Processed goods that are also ingredients in their own right, such as salt, vinegar, ale, wine, mead and yeast, are made as before, and their chemistry is on the Materials tab.

### Building a kitchen

A kitchen is a set of appliances you place next to each other. Touching appliances, counters and cupboards join into one kitchen, and the Cook's Table at its heart reads all of them. The appliances are:

| Appliance | What it does in the kitchen | Act |
| --- | --- | --- |
| Cook's Table | The hub. Its work surface shows, in the world, every dish you know and can make from what the kitchen holds, as the crafting stations' surfaces do. Without one, each station works alone. | 1 |
| Counter, cupboard | Join appliances together; cupboards hold ingredients | 1 |
| Larder | Holds food at cellar rate; joins the kitchen to a nearby stockpile | 1 |
| Ice box, then cold room | Hold food at 25%, then 10% | 1, 3 |
| Sink | Water for any recipe; draws from a cistern or pipe, so it is finite before Act 7 | 1 |
| Stove, oven, pot, pan | The cooking techniques | 1 |
| Prep table | Kneading, rolling, cutting and assembling: where intermediates and complex dishes are made. It takes bench attachments (a mandoline, a rolling pin rack) that add dish families | 1 |
| Churn, cheese press, barrels, jars | Dairy and fermenting | 1 |
| Spice rack, mortar | Spice mixes; spiced dishes | 5 |
| Smokehouse | Smoked meats and fish (a small multiblock) | 5 |
| Create appliances | The millstone, press, mixer and fryer join the kitchen when they touch it, so a Create kitchen can make intermediates automatically | 3 |
| Resonance cookery | Infused dishes whose table effect lasts a whole day | 7 |

**What a complex dish asks of the kitchen.** A complex dish lists the appliances it needs. A meat pie needs a prep table and an oven, and the Cook's Table runs every step from what the kitchen holds: it makes the pastry, stews the filling, assembles the pie and bakes it. Each step takes time and calories, as all crafting does. Missing an appliance, you make each step by hand at its own station.

**Kitchen and home.** The room scanner already rates kitchens. Each different appliance in the kitchen adds to the room's value, so a full kitchen raises the home multiplier as well as the food.

**Cooking and the kitchen grid.** The prep table's grid is the kitchen's grid. Cooking levels 20, 45 and 70 buy its rings 4, 5 and 6, like any station's. Bigger complex dishes need a bigger grid, so they come with Cooking skill.

### Dishes by tier

Calories and nutrients are per serving. Nutrients run from 0 to 30, as in Eco.

| Dish | Tier | Act | Needs | Calories | Carbs | Protein | Fat | Vitamins |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Berries, apple, carrot | Raw | 0 | Nothing | 80 | 4 | 0 | 0 | 6 |
| Raw fish | Raw | 0 | Nothing (poisoning risk) | 200 | 0 | 8 | 2 | 1 |
| Roast meat | Campfire | 0 | Meat | 400 | 0 | 12 | 8 | 0 |
| Skewered fish | Campfire | 0 | Fish | 300 | 0 | 12 | 4 | 2 |
| Ash flatbread | Campfire | 0 | Flour, water | 350 | 12 | 2 | 0 | 0 |
| Jerky | Campfire | 0 | Meat, salt (drying rack) | 250 | 0 | 14 | 2 | 0 |
| Herb tea | Campfire | 0 | Herbs, water | 30 | 0 | 0 | 0 | 8 |
| Baked potato | Campfire | 0 | Potato | 250 | 10 | 2 | 0 | 4 |
| Bread | Cooked | 1 | Dough | 500 | 16 | 4 | 1 | 0 |
| Porridge | Cooked | 1 | Grain, milk, honey | 450 | 14 | 4 | 4 | 2 |
| Vegetable soup | Cooked | 1 | Stock, two vegetables | 450 | 8 | 3 | 1 | 12 |
| Fried eggs and potatoes | Cooked | 1 | Eggs, potato, lard | 700 | 10 | 8 | 10 | 2 |
| Pancakes | Cooked | 1 | Batter, honey | 600 | 16 | 4 | 6 | 0 |
| Beef stew | Complex | 1 | Stock, beef, two vegetables, roux | 1,000 | 8 | 18 | 10 | 14 |
| Meat pie | Complex | 1 | Pastry, stewed meat, onion | 1,200 | 12 | 16 | 14 | 6 |
| Fish chowder | Complex | 1 | Broth, fish, potato, cream, roux | 1,000 | 10 | 16 | 12 | 8 |
| Ploughman's board | Complex | 1 | Bread, cheese, pickles, cured meat | 1,100 | 12 | 14 | 14 | 8 |
| Honey cake | Complex | 1 | Batter, butter, honey | 800 | 18 | 4 | 10 | 2 |
| Pasta with tomato sauce | Complex | 3 | Pasta, sauce base, cheese | 1,000 | 18 | 8 | 8 | 14 |
| Lasagne | Complex | 3 | Pasta, sauce base, beef, cheese, roux | 1,400 | 16 | 18 | 14 | 12 |
| Sausages and mash | Complex | 3 | Sausages (cured meat, spices), potato, butter, gravy | 1,300 | 12 | 16 | 16 | 4 |
| Fruit tart | Complex | 3 | Pastry, custard, fruit | 900 | 16 | 4 | 10 | 10 |
| Smoked ham with greens | Complex | 5 | Smoked ham, greens, sauce base | 1,100 | 4 | 20 | 12 | 12 |
| Ember curry | Complex | 5 | Spice mix, meat, ember pepper, rice, stock | 1,400 | 16 | 16 | 10 | 16 |
| Crimson broth | Cooked | 5 | Crimson fungus, stock | 600 | 6 | 8 | 3 | 12 |
| Truffle risotto | Complex | 5 | Rice, stock, truffle, cheese, butter | 1,200 | 18 | 8 | 14 | 8 |
| Resonant consommé | Complex | 7 | Starmoss essence, stock | 600 | 4 | 10 | 2 | 20 |
| Feast platter | Complex | 7 | Six distinct complex dishes (grand kitchen) | Serves 4 | Varies | Varies | Varies | Varies |
| Ration brick | Complex | 9 | Starbarley dough, protein paste, fat, vitamin mix | 2,000 | 18 | 18 | 18 | 18 |
| Reach delicacies | Complex | 10 | One signature Reach ingredient each | 1,500 | Frontier sets |  |  |  |

Dishes from Farmer's Delight and the Create food addons get rows in the food table and a tier by these rules: one ingredient over fire is campfire, one technique at a station is cooked, and anything assembled from an intermediate is complex. Where two mods add the same food, there is one row.

**Why the tiers matter.** A day of roast meat is all protein and no vitamins: about 0.7×. Cooked bread, porridge and soup reach about 1.2×. A rotation of four or five complex dishes reaches 2.0× and fills variety hearts twice as fast.

### Kitchens by act

| Act | Kitchen | What it adds | Tiers it makes |
| --- | --- | --- | --- |
| 0 | Camp | Campfire, drying rack, quern, salt pan | Raw, campfire |
| 1 | Hearth kitchen | Cook's Table, stove, oven, pot, pan, prep table, larder, ice box, sink, churn, cheese press, barrels (Farmer's Delight blocks join in) | Cooked; first complex dishes |
| 3 | Create kitchen | Millstone, press, mixer, fryer and the cold room join the kitchen and make intermediates automatically | Most complex dishes |
| 5 | Spice kitchen | Spice rack, mortar, smokehouse | Spiced and smoked dishes |
| 7 | Grand kitchen | A multiblock with Resonance cookery | Feasts and infused dishes |
| 9 | Space kitchen | Sealed, with algae vats and a greenhouse | Rations |

### Preservation and storage

The Design tab's spoilage rules hold (batch day, stages, storage rates). This table gives each food group's base life at a warm room's rate, before salting, smoking, pickling or canning:

| Food group | Fresh for | Rotten after |
| --- | --- | --- |
| Raw fish | 1 day | 3 days |
| Raw meat, milk | 2 days | 5 days |
| Fruit, soft vegetables | 3 days | 8 days |
| Cooked dishes | 3 days | 8 days |
| Root vegetables | 6 days | 20 days |
| Bread | 4 days | Never rots; stops at Stale |
| Cheese, jerky, smoked meat | 15 days | 60 days |
| Grain, flour, salt, sugar, honey, canned goods | Never spoils | Never |

### Food-variety hearts

Variety also raises your maximum health, as Spice of Life does. This lives inside Exile Core, so there is one food system:

- Every 8 distinct dishes you have ever eaten adds half a heart, up to 10 extra hearts.
- Only campfire, cooked and complex dishes count, not raw food or intermediates. A complex dish counts twice, so a built kitchen is the way to build health.
- Colorful Hearts draws the extra hearts in their own row, in the UI kit's colours, beside First Aid's limb display.
- The Ledger's food page lists each dish you have eaten and the ones you haven't. A lunchbox Curio eats the most varied food in it for you.

Max health from variety is permanent. The meals multiplier comes from recent meals and changes daily. The two never count the same thing twice.

## How this ties in

- **Climate and soil:** every crop row above has a climate band and a soil mix in the flora table. Rotating crops by their nutrient needs is how a field stays healthy.
- **Genetics:** crops, fruit trees, livestock and bees all use the one genome. Breeding targets are yield, climate range, temperament and taste (better taste raises a dish's quality).
- **Chemistry:** salt, lye, vinegar, ethanol, sugar and fats are the Materials tab's rows, made the Materials tab's way. No food mod gets its own salt or oil.
- **Economy:** cooks, taverns and farmers' markets price food in the act's coin. Luxuries (truffles, oysters, roe, Reach delicacies) are the best trade goods.
- **Sickness and the body:** food poisoning from raw and spoiled food; swamp fever from mosquitoes; healing dishes for limbs.
- **Skills:** Farming grows it, Fishing catches it, Cooking makes it, and nothing else trains from food.

## Redundancy check

- One food table, so one value per food, whichever mod adds it. Duplicate foods from food mods are merged into one.
- Kelp stops being belt material, and raw rubber takes its place (the Materials tab).
- One sweetener chain: sugar from cane or beets, honey from bees. Both are real, and they do different jobs (sugar for baking, honey for mead and preserving).
- Fish meal, bone meal and compost each feed one soil nutrient, as the Design tab says.
- The meals multiplier and variety hearts read different windows (recent vs ever), so they never double count.
