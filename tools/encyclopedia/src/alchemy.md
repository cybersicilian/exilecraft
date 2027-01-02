This tab is the alchemy roster and how you brew it (Ian, 28 Nov 2026). It brings in every effect from Terraria's potions and the roles their ingredients play, as our own adaptation. The names, art and lore are ours, and the ingredients are our flora, fauna and elements. Brewing is done by hand on a cauldron in the world, taking inspiration from Potion Craft's map. This tab is the source for every brewed consumable, its effect, ingredients and act, and for how brewing works. The chemistry it rests on (properties, reagents, elements) is on the Materials tab. The herbs and creatures are on the Flora, fauna and food tab.

**This is a first draft.** Durations and strengths are starting values.

## Three brews, one job each

Terraria has one kind of potion for everything. We split the same effects across three brews, so no job is done twice and each brew has its own rhythm. Food stays separate.

| Brew | Job | How it's used | Limits |
| --- | --- | --- | --- |
| Flasks (Exile Core, already planned) | Healing, mana, and combat boosts during a fight | Charges, refilled by kills, as in Path of Exile | Five flask slots on the belt |
| Draughts | Utility, senses, movement and the environment, for minutes at a time | One drink, 3 to 8 minutes | Tolerance: up to 3 draughts at once, 4 at Alchemy 60 |
| Coatings | A weapon effect for a number of hits | Rubbed on a blade, head or arrows | One coating per weapon |
| Dishes (food, not alchemy) | Table effects, nutrition | Eaten | The stomach |

Effects that already belong to another system are merged there instead of added:

- **Healing and mana potions** become the life and mana flasks.
- **Damage and defence potions** become flask properties.
- **The well-fed buff and drinks like ale** stay food.
- **Ore sense, creature sense and danger sense** raise the ranges that Mining, Exploration and the Delver perks already give, so there is one sense system with a temporary boost on top.

Healing never stacks with itself: flask charges replace potion sickness.

## Brewing by hand: the cauldron map

Alchemy is a bench of physical tools, and the cauldron's liquid surface is the recipe. There is no screen: everything happens on the tools in front of you.

**The rig (Act 0 to 1):**

- **Cauldron over a fire.** Its surface shows the brew map. A marker (a floating bubble) starts at the centre.
- **Mortar and pestle.** Grinding an ingredient longer lengthens its path. Unground, an ingredient moves the marker a short way; fully ground, much farther.
- **Paddle.** Stirring moves the marker along the paths of the ingredients you've added, one at a time.
- **Water ladle.** Each ladle pulls the marker straight back toward the centre, for fine corrections.
- **Salts.** A pinch rotates the marker around the centre. They come from the Materials tab's chemistry: sea salt, rock salt, saltpeter, alum.
- **Bellows.** Pumping heat while the marker sits on an effect brews that effect into the liquid. You can stack up to four effects on one brew by reaching the nodes in turn.
- **Vials and flasks** are cast in glass at the smeltery, then filled from the cauldron.

**The map.** The four directions are the four alchemy properties from the Materials tab: restorative (north), stimulant (east), toxic (south) and volatile (west). Every ingredient's path heads mostly toward its properties, so chemistry is the map. Effect nodes sit across the map. Landing near a node's centre makes a strong brew, and the edge makes a weak one. Dark curdle patches, from toxic and volatile excess, spoil the brew into sludge if the marker crosses them.

**Bases open bigger maps:**

| Base | Act | The map |
| --- | --- | --- |
| Water | 0 | Small. Basic draughts and the first life flask |
| Tincture (ethanol, from the still) | 2 | Wider: most draughts and the flask properties |
| Oil (rendered fat, seed oil) | 2 | Coatings only |
| Resonant base (water charged with Resonium) | 7 | The outer ring opens. Six far regions, one per fantasy element: Resonium, Tensium, Pyrrhium, Fulgurium, Prismium, Nullium. The strongest effects sit there, and you reach them only with that element's reagent |

**Learning the map.** The map is fogged at first. Alchemy levels clear it in rings (at 1, 20, 45 and 70). Brewing a node for the first time writes it into the Ledger. A brew you've made once is saved as a recipe card, and a recipe card can be repeated without steering, by hand or by machine.

**Automation (Act 3 and up).** A Create basin over a heater, fed by a mechanical arm, repeats a recipe card: it grinds, adds, stirs and heats in order. It's faster than by hand, never better. Steering a new brew is always done by hand, which is the part that trains Alchemy. The alembic and still (Act 2) make tinctures and essences, and Resonance machines (Act 7) charge bases.

**Sludge.** A brew that crosses a curdle patch becomes sludge, which gives one random effect from the map when drunk, good or bad. It's a gamble, and sometimes a deliberate one.

## Finishing: splash, lingering, longer, stronger

Once a brew is bottled, you can finish it by mixing in another alchemical ingredient at the finishing rack beside the cauldron. Each finish changes the brew's form or strength, and most have a trade-off. Each vial has four finishing slots. Bring the ingredients and choose a compatible sequence.

| Finish | Added ingredient | What it does | Trade-off | Act |
| --- | --- | --- | --- | --- |
| Sealed (longer) | Beeswax | Lasts 50% longer | Slightly weaker | 1 |
| Concentrated (stronger) | Distilled in the alembic | One strength grade higher | Lasts half as long | 2 |
| Splash | Black powder (saltpeter, sulfur, charcoal) | Throw it to hit everyone in a small area | Weaker on each target | 1 |
| Lingering | Sulfur and resin | Thrown, it leaves a cloud for 30 seconds | Much weaker per second | 4 |
| Stabilised | Alum | Doesn't count against draught tolerance | Lasts a third less | 3 |
| Quick (flasks) | Quicksilver, a drop | The flask acts instantly instead of over 2 seconds | One fewer charge | 2 |
| Deep (flasks) | A larger cast flask body | One more charge | Slower to drink | 3 |
| Tacky (coatings) | Pine resin | Lasts twice as many hits |  | 1 |
| Resonant | Resonium dust | Doubles the effect's radius for splash and lingering | Costs a Resonium dust | 7 |
| Gilded (draughts) | Gilt, brushed once a day from a living gilded critter | Drinking it doses every player within 6 blocks too, outside their tolerance | Everyone's dose lasts half as long | 1 |

Finishes stack in the order you add them, and the ingredient list on the vial's tooltip shows each one. The same finish can't be added twice.

## The Alchemy skill

Brewing gets its own skill, Alchemy, split from Arcana (Arcana keeps Resonance machines, enchanting and spells). The full tables are on the Skills and perks tab. How the skill shows up at the cauldron:

- **Precision.** Effect nodes catch the marker from farther away as you level, and the Steersman perks give finer stirring and a preview of where salts will turn the marker.
- **A bigger map.** The fog clears in rings at levels 1, 20, 45 and 70. Each far region clears once you've used its fantasy element's reagent.
- **Potency.** At level 60 brews come out one grade stronger. At 99, a dead-centre landing makes a masterwork with double duration.
- **Finishing.** Experienced finishers can save reagents. Four slots are available from the first vial.
- **Tolerance** rises from 3 draughts at once to 4 at level 60.
- **XP.** Steering a new brew gives full XP. Repeating a recipe card by hand gives a little, and machines give none. Finishing gives a little.

## Keystone herbs

Terraria's potions lean on seven herbs, each blooming under its own condition. Ours do the same job: each draught needs one keystone herb, and each herb blooms only in its climate and at its moment. Gathering them means knowing the world.

| Herb | Grows in | Blooms when | Path heads | Act |
| --- | --- | --- | --- | --- |
| Sunwort | Temperate meadows | At noon in full sun | Restorative, then stimulant | 0 |
| Nightlace | Warm, wet forests and swamps | At night | Stimulant, curving toward volatile | 1 |
| Flickerroot | Caves, on moss | Blinks between bloom and bud every few minutes | Stimulant, in a zigzag | 1 |
| Rainleaf | Deserts and savanna | While it rains | Restorative, long and straight | 1 |
| Frostspine | Snow and taiga | The morning after a frost | Restorative, curving toward toxic | 1 |
| Gravebell | The edges of the Dissonance | Under a full moon | Toxic, then volatile | 2 |
| Cinderbloom | Near lava in the Nether | By day, beside lava | Volatile, short and strong | 4 |

All seven are wild at first and can be farmed and bred with the one genome (Farming), so a line can be bred to bloom more easily.

## Secondary ingredients

The second ingredient in a brew gives it its character. These are existing species and materials, never new single-use drops:

| Role | Ingredients (from the other tabs) |
| --- | --- |
| Movement and the body | Rabbit feet, frog legs, cactus water, deer sinew, cogvine, steam toad oil |
| Senses and light | Glow berries, glow ink, starmoss, blind cave fish eyes, Prismium dust (late) |
| Water and air | Kelp, salmon roe, swordfish bill, eel slime |
| Fire and cold | Ember pepper, lava eel fire oil, blaze powder, polar bear fat, lichen |
| Poisons | Scorpion venom, pitcher plant fluid, copperleaf, mercury, arsenic |
| Mind and luck | Truffles, pearls, chime lily, sculk bloom, coffee beans |
| Earth and building | Bone ash, quicklime, crater beetle shells, armadillo scutes |
| The far regions | One reagent per fantasy element (Materials tab) |

## The full roster

Each row is one Terraria effect and our counterpart. The counterpart column is for checking coverage. Players never see Terraria's names.

### Flasks (merged: healing, mana and combat)

| Terraria effect | Ours | What it does | Key ingredients | Act |
| --- | --- | --- | --- | --- |
| Healing potions (four tiers) | Life flask (four tiers) | Heals over 2 seconds; limbs first, worst first | Sunwort, yarrow; better bases at each tier | 0, 2, 5, 8 |
| Mana potions (four tiers) | Mana flask (four tiers) | Restores mana | Nightlace, chime lily | 2, 4, 6, 8 |
| Restoration potion | Twin flask | Heals and restores mana, less of each | Sunwort, Nightlace | 4 |
| Potion sickness | Flask charges | Flasks refill from kills, so healing can't be spammed |  | 0 |
| Wrath | Fury property | Your attacks can't be interrupted | Ember pepper | 2 |
| Rage | Keen property | Weak points glow on every foe you see | Coffee beans, Flickerroot | 2 |
| Ironskin | Iron property | Absorbs the next hit that would break a limb | Quicklime, armadillo scutes | 1 |
| Endurance | Steadfast property | No knockback or stagger | Frostspine, deer sinew | 4 |
| Regeneration | Mending property | Health regenerates while active | Sunwort, honey | 1 |
| Lifeforce | Vigor property | Fight on a broken limb without its penalty | Truffle, Sunwort | 5 |
| Magic Power | Arcane property | Casts are instant | Chime lily | 3 |
| Mana Regeneration | Flow property | Kills refund mana | Nightlace, starmoss | 3 |
| Archery | Fletch property | Arrows fly flat, with no drop | Chicken feathers, Rainleaf | 1 |
| Ammo Reservation | Thrift property | Arrows that hit return to the quiver | Rainleaf, reed | 2 |
| Summoning | Legion property | Broken constructs fight on for a few seconds before they rewind | Sculk bloom | 6 |
| Titan | Heft property | Knocks foes into walls, stunning them | Goat horn, Frostspine | 3 |
| Thorns | Bramble property | Attackers take damage | Cactus, bramble berries | 1 |
| Inferno | Smolder property | Nearby enemies catch fire | Cinderbloom, lava eel fire oil | 5 |

### Draughts (utility, senses, movement, the world)

| Terraria effect | Ours | What it does | Key ingredients | Act |
| --- | --- | --- | --- | --- |
| Swiftness | Hare's draught | Sprint without spending stamina | Sunwort, rabbit foot | 0 |
| Featherfall | Thistledown draught | Slow fall | Sunwort, chicken feathers | 0 |
| Night Owl | Owl-eye draught | Night vision | Nightlace, glow berries | 1 |
| Shine | Lantern draught | You glow, lighting the way | Flickerroot, glow ink | 1 |
| Spelunker | Prospector's draught | Mining's vein sense reaches 20 blocks and shows through stone | Flickerroot, crater beetle shell | 1 |
| Hunter | Tracker's draught | Shows creatures nearby, with their bestiary stage | Nightlace, blind cave fish eye | 2 |
| Dangersense | Wary draught | Traps, gas pockets and unstable ground glow | Gravebell, starmoss | 2 |
| Mining | Quarry draught | Break blocks one tier above your tool | Flickerroot, quicklime | 1 |
| Builder | Mason's draught | Place blocks in mid-air, with nothing beside them | Sunwort, bone ash | 1 |
| Gills | Kelp draught | Breathe underwater | Rainleaf, kelp | 0 |
| Flipper | Otter draught | Swim fast | Rainleaf, salmon roe | 1 |
| Water Walking | Strider's draught | Walk on water | Rainleaf, eel slime | 2 |
| Obsidian Skin | Ember-hide draught | Lava and fire immunity; adds to the heat-resistance stat | Cinderbloom, steam toad oil | 4 |
| Warmth | Hearthblood draught | Resistance to cold; adds to the cold-resistance stat | Frostspine, polar bear fat | 1 |
| Gravitation | Tensile draught | Flip your gravity at will | Tensium reagent, cogvine | 10 |
| Invisibility | Veil draught | Invisible to most creatures; armour still shows | Gravebell, glow ink | 3 |
| Fishing | Angler's draught | See fish shadows under the water | Rainleaf, earthworm | 0 |
| Sonar | Sounding draught | See what's on the hook before you reel it in | Nightlace, salmon roe | 2 |
| Crate | Wrecker's draught | Crates glow when you're near a wreck | Rainleaf, pearl | 3 |
| Battle | Lure draught | More creatures spawn near you; good for bestiary study | Gravebell, raw meat | 2 |
| Calm | Hush draught | Fewer creatures spawn near you | Meadowsweet, Frostspine | 1 |
| Heartreach | Magnet draught | Pick up items from farther away | Flickerroot, magnetite dust | 1 |
| Luck potions (three) | Fortune draughts (three) | Reroll a loot drop or a crate: once, twice, then three times by tier | Pearls, truffles, four-leaf clover (a Farming mutation) | 3, 5, 8 |
| Biome Sight | Survey draught | Shows biome borders, Dissonance spread and climate on the map | Gravebell, lichen | 2 |
| Recall | Homing draught | Returns you to your claimed home's bed | Nullium trace, Sunwort | 9 |
| Teleportation | Scatter draught | Teleports you to a random nearby surface | Nullium trace, Flickerroot | 9 |
| Wormhole | Tether draught | Teleports you to a member of your group | Nullium trace, chime lily | 9 |
| Potion of Return | Round-trip draught | Home, then a rift back to where you drank it | Nullium trace, Resonium | 10 |
| Love | Fondness draught | Animals nearby want to breed, and townsfolk warm a little | Meadowsweet, honey | 1 |
| Stink | Musk draught | Creatures target you first: a tank's tool | Pitcher plant fluid, goat milk | 2 |
| Strange Brew | Sludge | One random effect, good or bad | Any failed brew | 0 |

### Coatings (weapon effects for a number of hits)

| Terraria effect | Ours | What it does | Key ingredients | Act |
| --- | --- | --- | --- | --- |
| Flask of Fire | Fire oil | Hits set targets alight | Lava eel fire oil, Cinderbloom, oil base | 4 |
| Flask of Poison | Bane oil | Hits poison | Scorpion venom, copperleaf | 1 |
| Flask of Venom | Black bane | Strong poison that stops regeneration | Scorpion venom, mercury, Gravebell | 6 |
| Flask of Cursed Flames | Dissonant pitch | Hits burn with sour Resonance that spreads to the next target | Gravebell, Shardglass dust | 5 |
| Flask of Ichor | Rot oil | Hits lower the target's armour | Pitcher plant fluid, arsenic | 5 |
| Flask of Gold | Gilt oil | Kills drop more coin | Gold dust, pearl | 3 |
| Flask of Nanites | Static oil | Hits confuse | Fulgurium reagent, copperleaf | 10 |
| Flask of Party | Festival oil | Hits burst into confetti (harmless fun) | Dyes, sugar | 1 |

A coating sits on top of a Tinkers tool's modifiers and does not take a modifier slot. The Shadow branch's Poisoner perk lets daggers take two coatings at once.

### Left out or folded in elsewhere

| Terraria item | Where it went |
| --- | --- |
| Well Fed and other food buffs | Meals (Flora, fauna and food tab) |
| Tipsy (ale) | Food: ale, mead and wine are drinks with a small buff and a balance cost |
| Bottled honey | Food (honey), plus the Mending property |
| Bottled water | The water base |
| Alchemy table (saves ingredients) | Alchemy's Measured Dose perk |
| Genderchange potion | Dropped |
| Red potion | Dropped |

## How it ties in

- **Alchemy skill:** see "The Alchemy skill" above, and its perk tree on the Skills and perks tab.
- **Chemistry:** the map's four directions are the alchemy properties. Salts and bases come from the Materials tab, and the far regions are the fantasy elements.
- **Flora and fauna:** every keystone herb and secondary is a species already in the tables. No species exists only for one brew.
- **Genetics:** keystone herbs can be bred for easier blooming, and the four-leaf clover is a Farming mutation.
- **Economy:** apothecaries in towns sell common draughts. Rare ones are made, not bought.
- **The body:** the life flask heals the worst limb first. Toxic sludge can cause sickness.

## Redundancy check

- One sense system each for ore, creatures and danger. Draughts raise its range for a while and never add a second sense.
- One resistance stat each for heat and cold. Armour adds permanently and draughts add temporarily, to the same stat.
- Healing comes only from flasks (and slowly from rest, dishes and bandages). No draught heals.
- Damage and defence boosts come only from flask properties. No draught or dish raises combat damage.
- Coatings are the only temporary weapon effect, and they never take a Tinkers modifier slot.
- One brewing method, the cauldron map, for flasks, draughts and coatings. Create only repeats recipe cards.
