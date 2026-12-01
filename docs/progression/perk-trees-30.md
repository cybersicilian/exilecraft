# Perk trees for the 30 skills (draft for #547)

Draft, 2026-11-29, for Ian's review. It fills in [skills-30.md](skills-30.md): every new or changed skill's moves or
fixed unlocks, its flat bonus and its three branches. Skills that don't change keep their rows in the skills tab
([04-skills-and-perks.md](../handoff/design-doc/04-skills-and-perks.md)) and aren't repeated here: Logging, Fishing,
Exploration, Trade, Agility, Engineering, Alchemy, Cooking, Construction and Tailoring. Once Ian approves, this folds
into the skills tab and this file goes.

The rules are the skills tab's. Every node is a verb: something you can now do, build, see or choose. No node repeats
another skill's node, a feat, a fixed unlock, a combat-classes item or a spellcraft school rank ([spellcraft.md](spellcraft.md)
§6). Columns are the skill level each node needs. The free root isn't shown. Key: **carried** (moved from an old
skill, unchanged), **new**.

## Fight

Fight skills teach a move at 20, 45 and 70 instead of a grid ring.

### Warrior (was Blades, Blunt, Polearms)

Trained by every melee weapon in hand. The move depends on the weapon you hold:

| Level | Sharp (swords, daggers, axes, scythes) | Blunt (maces, hammers, quarterstaves) | Polearm (spears) |
| --- | --- | --- | --- |
| 20 | Lunge | Overhead slam | Haft strike |
| 45 | Guard stance | Spin | Long thrust |
| 70 | Combo finisher | Ground pound | Spear plant: swing around a planted spear |

Flat bonus: +50% melee damage; +20% attack speed.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Sharp | Riposte: a parry opens a free strike (carried) | Bleed: cuts bleed (carried) | Cleave: hits strike a second target (carried) | Execution: finish a staggered foe with a takedown (carried) | Swordsaint: parries reflect projectiles (carried) |
| Blunt | Heavy Hand: charged swings stagger (carried) | Drop Strike: smash from ledges and walls, not only falls (carried) | Sunder: armour you break stays broken until it's repaired (carried) | Shatter: shields break (carried) | Earthsplitter: the smash cracks the ground in a line (carried) |
| Polearm | Brace: set a spear against a charge (carried) | Mounted: fight from a mount or vehicle (carried) | Pin: a thrust pins a target (carried) | Charge: a running thrust that carries you through the line (carried) | Dragoon: a leaping strike from above (carried) |

Cut from the old trees: Footwork, Disarm, Perfect Parry, Chain, Whirlwind, Concuss, Shockwave, Aftershock, Crater,
Meteor, Sweep, Wall of Spears, Vault, Skewer, Hold the Line (Sentinel's 20 move covers it). Juggernaut goes to
Sentinel. Rogue and Javelin go to Throwing.

### Sentinel (was Defense)

Trained by taking hits in armour, blocking, and holding a foe's attention. Moves: 20 guard with any weapon; 45
shield-edge parry; 70 shield slide. Flat bonus: +30% armour efficiency; +30% block strength.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Shieldwall | Shield Up: raise a shield mid-roll (carried) | Bash: a shield shove (carried) | Bulwark Stance: a stance that blocks arrows from every side (carried) | Rebuff: blocking a heavy hit staggers the attacker (new) | Aegis: one block a minute negates any hit (carried) |
| Plate | Heavy Frame: heavy armour doesn't stop you sprinting (carried) | Anchor: no knockback while you stand still or swing (carried, with Unstoppable) | Field Maintenance: tighten straps to restore broken armour once a fight (carried) | Iron Grip: wield a two-handed hammer in one hand, so a shield goes with it (carried) | Iron Will: armour can't be broken below half (carried) |
| Vanguard | Cover: block for an ally beside you (carried) | Interpose: dash to an ally within four blocks and take the hit meant for them (new) | War Cry: a shout that turns every foe within eight blocks onto you, once a fight (new) | Hold Fast: while you block, allies within three blocks can't be knocked down or back (new) | Thin Line: once a fight, for ten seconds no foe can get past your reach (new) |

War Cry is active and area-wide. The Challenge gorget (Act 3) is passive, on one blocked attacker. They stack.

### Archery

Unchanged except that guns leave it: bows, crossbows and slings. Moves, flat bonus and the Marksman, Volley and
Trapper branches stay as written in the skills tab.

### Gunnery (new)

Trained by firing guns in combat: Iron's Arms and Create: Gunsmithing. Moves: 20 walk while reloading; 45 aim down
the sights (crouched: no sway); 70 a roll finishes a reload. Flat bonus: +50% gun damage; +30% reload speed.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Pistoleer (flintlocks, revolvers) | Snap Shot: fire the instant you draw a pistol from the hotbar | Fan the Hammer: a revolver empties its cylinder in one wide burst | Two Guns: a pistol in each hand, fired in turn | Point Blank: a shot at arm's length staggers | Last Round: a sidearm kill loads one round back into it |
| Long gun (arquebus, rifles) | Rest: rest the barrel on a block for no sway and no recoil | Windage: the sight shows how the wind will push your round | Crippling Shot: a leg hit drops a foe to a crawl | Through and Through: a round passes through wood, glass and leaves | One Shot: a rested, fully aimed shot kills an unaware foe below your level outright (never a boss) |
| Heavy (blunderbuss, gatling, launchers) | Hip Brace: fire heavy guns while walking | Spin-Up: a gatling stays spun for a few seconds after you let go | Suppress: foes under sustained fire won't advance toward you | Shell Shock: a launcher's blast deafens foes, and they lose track of you | Backblast: a launcher's recoil throws you back, and the blast behind you knocks foes down |

### Channeling

Casting foci and tomes, and the spellcraft circles. Moves and flat bonus unchanged. Healer leaves for Warding, and
Spellwright takes its place.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Evoker | Overtone (carried) | Echo (carried) | Bank Shot (carried) | Spell Fusion (carried) | Beam: hold a staff's cast past full to release it as a beam (carried; renamed from Overchannel, which is spellcraft's evocation Master verb) |
| Battlemage | Spellblade (carried) | Staff Parry (carried) | Plated Casting (carried) | Rune Strike (carried) | Storm Within (carried) |
| Spellwright (new) | Palm: tap to skip a wand's next card and hold it for a later cast | Next Card: see the cards left in a wand's deck and the one coming up | Field Shuffle: reorder a wand's deck at any campfire or bed, without the Arcana bench | Reprise: when a deck runs out, its last card casts once more for free | Grand Deck: a staff's full charge plays its whole deck at once |

Field Shuffle only reorders. Editing a deck anywhere stays the ender Expert rank and the Sanctum.

### Warding (new; the Healer)

Trained by healing, warding and shielding allies, and by treating wounds. Fixed at 1: Mend, a healing cast on an
ally's chosen limb. Moves: 20 mend at range (eight blocks); 45 heal while moving; 70 ward two allies at once, one per
hand. Flat bonus: +50% healing; +30% ward strength.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Mender | Radiance: bolts that hit a foe mend allies near it (carried) | Soothe: a heal calms an ally's Resonance-sickness hallucinations for a while (new) | Triage: see allies' limb health through walls (carried) | Lifeline: link to one ally, and damage past half their health splits with you (new) | Rekindle: raise a downed ally once a fight (carried) |
| Aegis | Aegis Ward: shield an ally's limb against its next hit (carried) | Threshold: ward a doorway so hostiles can't pass while you hold it (new) | Spell Ward: a ward on an ally takes the next spell that hits them (new) | Warded Rest: allies who sleep in a room you warded wake with one injury healed (new) | Sanctuary: once a fight, for ten seconds no ally within six blocks drops below one heart (new) |
| Surgeon (was Defense's Survivor) | Tourniquet (carried) | Splint Self (carried) | Second Breath (carried) | Field Surgeon (carried) | Last Stand (carried) |

### Summoning

Constructs, whips, sentries and a warband of clay soldiers (#1050: level 1 adds four, one more every ten
levels; a hostile your minion kills pays you). Other fixed unlocks and the flat bonus unchanged. Bard leaves for Performance, and Keeper
(sentries, from level 70) takes its place.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Conductor | Whistle (carried) | Formation (carried) | Baton Mark (carried) | Swap (carried) | Orchestra (carried) |
| Artificer | Rewind (carried) | Custom Chassis (carried) | Spotter (carried) | Salvage (carried) | Familiar (carried) |
| Keeper (new) | Pack Up: pick a placed sentry up whole, deck and all | Tripline: wire a sentry to a tripwire so it fires only when the wire is crossed | Relay: two sentries in sight of each other share targets | Carried Post: mount a sentry on a construct, which carries it | Standing Guard: your sentries stay out when you leave and hold the spot until you return |

### Performance (new; the Bard)

Trained by playing instruments in a fight. Fixed at 1: play a Tinkers instrument; notes on the beat fill
Inspiration; each instrument knows one song. Moves: 20 play while walking; 45 change songs mid-play without losing
Inspiration; 70 play one-handed, with a weapon in the other. Flat bonus: +50% song duration; +30% Inspiration gain.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Herald (horn calls) | Charge Call: allies who hear it sprint without stamina for a few seconds | Warning Note: every hostile within 32 blocks shows to your group for a moment | Stand Fast: allies can't be staggered for a few seconds | Shatter Note: a high call breaks the guard of glass and crystal foes | Dawn Horn: once a fight, a call that refills every ally's stamina |
| Minstrel (lute songs) | Lullaby: a song that puts animals and unalert mobs to sleep | Work Song: your group mines and fells faster while it plays | Dirge: a song that slows foes in earshot | Medley: hold two songs at once, at twice the Inspiration | Anthem: one song holds for a whole boss fight (carried) |
| Chorus (group) | Harmony: players in earshot fill each other's Inspiration | Duet: two bards' songs join into a chorus with a third effect (carried) | Call and Response: an ally's hit on the beat fills your Inspiration | Townsong: townsfolk who hear you play work faster and warm to you | Grand Chorus: with three players in one song, everyone gets every song's effect |

### Throwing (new, shared)

Trained by thrown knives, chakrams, javelins, bolas and improvised throws. Moves: 20 throw while sprinting; 45 throw
any loose block or bottle you hold as an improvised weapon; 70 throw from a slide. Flat bonus: +50% thrown damage;
+30% throw range.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Rogue | Throwing Edge: knives and chakrams come back to your hand (carried) | Stealth (carried) | Stealth Strike (carried) | Poisoner (carried) | Vanish (carried) |
| Javelin | Ricochet (carried) | Impale (carried) | Tether (carried) | Volley Throw (carried) | Thunderspear (carried) |
| Skirmisher (new) | Hobble: a thrown hit to the legs slows a foe | Quick Catch: catching a returning blade resets your attack | Dirty Fighting: a thrown handful of sand or ash blinds | Twin Throw: a knife from each hand at once | Storm of Blades: once a fight, every knife in your bandolier flies at the foes in front of you |

### Siegecraft (new, shared)

Trained by firing cannons and turrets by hand, loading munitions, setting charges and repairing defences during a
raid. A turret's own kills still train nothing. Moves: 20 turrets and cannons you placed show their arc of fire;
45 take a turret's controls and aim it yourself; 70 mark a spot, and your fire control fires there. Flat bonus: +30%
crewed-weapon reload; +30% charge strength.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Gunner (Create Big Cannons) | Ranging Shot: the first shell's landing corrects the next shot's aim | Crew Call: another player at your cannon loads while you aim | Clear Squib: knock a stuck shell out of a barrel without taking the cannon apart (Create Big Cannons' bag of grapeshot stays the only canister shot) | Counter-Battery: an enemy shell that lands near you marks where it came from | Broadside: every cannon you crew fires in one volley |
| Sapper | Breaching Charge: a charge that opens a door or wall without hurting what's inside | Fuse Lore: set a charge's delay, or wire it to a trigger | Mines: bury a charge that goes off under a hostile | Defuse: disarm raiders' charges and bombs | Undermine: a charge under a structure brings its walls down in a chain |
| Fortifier (turrets, fire control) | Field of Fire: see a turret's reach before you place it | Ammo Chain: turrets that touch share their ammo stores | Priority: choose what a turret shoots first (raiders, flyers, the largest) | Patch: repair a turret mid-raid with scrap of the metal its frame was built from | Killzone: mark an area, and every turret and sentry you own fires only into it until the raid ends |

Mining's Blast Charges stay a mining tool. The Sapper's charges are for fights and raids.

## Make

### Gunsmithing (new)

Trained by laying gun plans on the assembly bench, seating fittings at the gunsmith's vise, casting barrel blanks,
making rounds, and repairing wear and misfires (#491, #493). It rings no grid. Fixed unlocks: 1 flintlock plans;
20 read a gun's wear and misfire chance; 45 rifled barrels; 70 make rounds in batches at a Create press; 99 a
masterwork lock never misfires. Flat bonus: +2 quality grades on gun parts; 30% less wear per shot.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Bore | Choke Bore: cut a scattergun barrel for a tight or wide spread | Swivel Mount: fit a long gun to a cart, boat or wall | Twin Barrel: a gun with two barrels fires both at once or in turn | Suppressor: a baffled muzzle, so shots make no sound or flash | Hand Cannon: build a one-shot shoulder piece from a cannon blank that fires Create Big Cannons shells |
| Action | Percussion Lock: convert a flintlock to caps, which don't misfire in rain | Clockwork Feed: a wound clockwork chambers each round by itself | Safety Catch: a gun you build can't hit an ally | Field Strip: swap a fitting anywhere, without the vise | Many-Lock: a gun with two locks takes two kinds of round and switches with a tap |
| Powder | Paper Cartridges: wrap powder and ball together, a step less per reload | Metal Rounds: rounds cast of a Tinkers metal take its trait | Loads: choose a light charge (quiet, short) or a heavy one (far, more wear) | Coated Rounds: rounds take an alchemy coating, as arrows do | Resonant Rounds: rounds charged in a Resonance machine cast a spell card on hit |

### Arcana (changed)

Keeps Resonance machines, focus crystals and spellcraft writing (circles, unravelling, copying). Enchanting and
sockets leave. Fixed unlocks change at 45 (ring 5 only; Apothic tiers go to Enchanting) and 60 (read a found wand's
deck without unravelling it; enchantment affinities go to Enchanting). Flat bonus: +30% Resonance Coil output (more
FE from each mB of a coil you build); 30% chance of one more shard from a crystal cluster you break (the enchanting cost
goes to Enchanting, #1266).

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Scribe | Ink Charging (carried) | Copyist (carried) | Scrolls (carried) | Focus Cutting (carried) | Living Tome (carried) |
| Attuner | Hum (carried) | Grounding (carried) | Resonant Coupling (carried) | Charged Strike (carried) | Resonant Soul (carried) |
| Crystalwright (new) | Seed Shard: grow a new crystal from a chip of one you own | Second Fusion: a crystal you grow takes two fused cards | Twinned Growth: grow two crystals in one Resonance cycle | Flaw Reading: see a crystal's slots, draw and flaws before it finishes growing | Bichrome: grow a crystal of two schools; its casts bank marks in both |

### Enchanting (new)

Trained by enchanting at the Apothic table, turning enchantments into Tinkers modifiers at the worktable, writing
runes and handling curses. It rings no grid. Fixed unlocks: 1 enchant at the table (Act 3); 20 see a table's Eterna,
Quanta and Arcana at a glance; 45 Apothic enchanting's higher tiers (from Arcana); 60 read an item's hidden
enchantment affinities (from Arcana); 99 enchanting never rolls a curse you didn't choose. Flat bonus: enchanting
costs 30% less Resonance; +30% shelf power.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Enchanter (from Arcana) | Eterna Sense (carried) | Bridgework (carried) | Lift: move an enchantment from one item to another, one level lower (new; Socketwright went to Gemcutting) | Arcane Mending (carried) | Runesmith (carried) |
| Hexer | Read Curse: see a curse before you pick an item up | Break Curse: strip a curse at the table, losing one enchantment | Turn Curse: a cursed weapon's curse falls on what it hits instead of you | Hex Ward: a warded item can't be cursed | Curse Forge: make a cursed enchantment on purpose, a strong effect with a drawback you choose |
| Librarian | Catalogue: the Ledger lists every enchantment you've seen and where | Reroll: change an enchanting table's offers once per item | Mirror Shelf: a shelf that copies the shelf beside it | Index: a lectern linked to Apotheosis's library pulls any stored book by name | Grand Library: a room with every kind of shelf lets the table offer one enchantment you choose from your Catalogue |

### Gemcutting (new)

Trained by cutting raw gems, setting and lifting sockets, combining accessories, and rockhounding (geodes and
fossils). It rings no grid. Fixed unlocks: 1 cut common gems; 20 lift a gem from its socket without breaking it;
45 cut rare and epic gems; 70 combine three accessories at once; 99 a twinned cut carries two gem effects. Flat bonus:
+2 quality grades on cut gems; 30% less gem dust lost.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Lapidary | Cleave Rough: split a raw gem into two smaller ones | Facet Choice: choose which affix a cut favours | Recut: recut a socketed gem in place | Matched Set: gems cut from one stone, worn together, each gain a second effect | Resonant Cut: a gem cut to a Resonance pitch also serves as a crystal's fused card |
| Setter | Socketwright: add one gem socket to an item, once (from Arcana) | Swap Setting: move a gem between items, keeping both | Bezel: a socketed gem is never lost on death | Unmake: split a combined accessory back into its parts | Inlay: set a gem into furniture: it counts as decor and sheds its effect on the room |
| Rockhound | Geode Sense: geodes show on your vein sense | Crack Geode: open a geode with a hammer for its crystals whole | Fossil Hunter: Species' paleontology dig sites show on your vein sense, and brushing never cracks a find | Specimen Case: a cut stone in a display case counts for the museum and room value | Heartstone: find a vein's heart, one block that drops a crystal of that ore, cut as a gem (from Mining) |

Unmake breaks the rule that a combination can't be taken apart. As a capstone-tier perk it's a verb only a Setter has.

## Settle

### Mining (changed)

Heartstone goes to Gemcutting. Prospector's new capstone: **Lodestar**: your Vein Map marks where the act's next ore
is likely to lie in land you haven't surveyed. Everything else is unchanged.

### Farming (changed)

Crops, soil, and crop and tree breeding. Animals, bees and foraging leave. The fixed unlock at 20 changes to "see each
crop's climate range in the field" (pens and skeps go to Husbandry). Flat bonus: +25% crop and animal yield (#744); +20% crop
breeding success.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Grower | Companion Planting (carried) | Cover Crops (carried) | Cold Frames (carried) | Hot Compost (carried) | Terracing (carried) |
| Breeder | Backcross (carried) | Hand Pollination (carried) | Mutation Sense (carried) | Seed Vault: seeds kept in a seed vault never spoil and keep their line (new; Swarm Calling went to Husbandry) | Geneweaver: lock one gene so crosses can never lose it, in crops and animals (carried) |
| Orchardist (new; Fruits Delight's fruit trees, grafted at Farming 10) | Tree Sense: see when a fruit tree next flowers and fruits, and its season | Shake the Tree: strike a fruiting trunk and every ripe fruit in its crown drops | Smudge Pots: a lit pot keeps the fruit trees around it setting fruit out of season | Topworking: graft a scion onto a grown tree of the same wood and its crown turns to that fruit | Twin Graft: topwork half a crown, so one tree bears two fruits, each in its own season |

### Husbandry (new)

Trained by tending, herding and breeding livestock, milking and shearing, and keeping bees. Fixed unlocks: 1 lead and
feed livestock; 20 breeding pens and skeps (from Farming); 30 the Breeder's Loupe reads an animal's carried alleles;
45 move a hive without losing its colony; 60 the Loupe shows true-breeding animal lines; 99 a herd you raise never
takes the murrain. Flat bonus: +25% animal yield; +20% breeding success.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Herder (from Farming) | Gentle Touch (carried) | Milking Parlour (carried) | Rotational Grazing (carried) | Training (carried) | Drover (carried) |
| Apiarist | Smoker: calm a hive to take honey without stings | Swarm Calling: split a hive into a new colony when you choose (carried) | Hive Reading: hear what a hive lacks: an old queen, the wrong climate, missing flowers | Pollination Routes: bees you keep pollinate crops in range | True Queen: a true-breeding queen you keep passes her line on without a drone |
| Stockbreeder | Pedigree: animals you breed carry a three-generation card | Crossbreed: cross two breeds into a new line | Draft Line: breed horses and oxen strong enough to pull carts and contraptions | Hardy Line: a line bred in one climate lives there through winter without a barn | Wild Blood: cross a tame line with a wild animal for a breed with a wild trait |

### Foraging (new)

Trained by picking wild plants, herbs, mushrooms and berries, and by catching critters with a bug net. Fixed
unlocks: 1 forage, and the Butterflies mod's net (critters go into bottles and terrariums); 30 herbs show their potency; 45 truffles and
rare mushrooms; 60 see a wild plant's reagent role for Alchemy; 99 a picked patch regrows within a day. Flat bonus:
+30% forage; +30% net catch chance.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Gatherer | Season Sense: the Ledger shows which wild plants are in season, and where | Forage Patch: a patch you mark shows on your map with its regrowth | Wild Cutting: take a cutting from a wild plant and grow it at home | Wild Seed: wild crops you forage drop seed of a fresh line for Farming's Breeder | Rare Find: each biome's rarest herb shows itself to you once a day |
| Bug Catcher | Net Sweep: one swing of the net catches every critter in a small arc | Critter Lure: a bait jar that draws a biome's critters at night | Terrarium: a planted terrarium keeps several critters alive together, as decor | Glowkeeper: fireflies and glow critters in jars light a room | Collector: a biome's full set of critters on display counts as a museum exhibit |
| Wildcrafter | Bark Tan: strip bark from wild trees to tan hides at the tanning rack, without alum | Wild Fibre: nettle and reed spin into cordage at the loom | Poultice: chew herbs into a field poultice that treats a limb | Tinder: find tinder anywhere and start a fire in the rain | Off the Land: foraged food counts as cooked for meal variety |

### Hunting (new)

Trained by tracking and killing game animals, field-dressing a kill and mounting trophies. Cooking's Butchery still
cuts a carcass in the kitchen; Hunting is what happens in the field. Fixed unlocks: 1 tracks show in snow, sand and
mud; 20 see an animal's wariness; 45 read a track's age and the animal's size; 70 a field-dressed kill keeps for a
day; 99 every kill of a pelted beast gives its pelt. Flat bonus: +30% hide and meat from game; game notices you 30% later.

| Branch | 15 | 30 | 50 | 70 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Tracker | Spoor: game leaves tracks you can follow on any ground | Blood Trail: a wounded animal leaves a trail | Bedding Grounds: see where a species sleeps, and when | Quarry Sign: once you've found one print of a bestiary creature, its tracks show on your map | Legendary Game: each biome's legendary animal leaves signs you can follow |
| Stalker | Wind Sense: see the wind; game downwind can't smell you | Hide: a placed blind hides you from game | Still Hunt: standing still, you vanish from game | Clean Kill: a kill on an unaware animal is instant and spoils nothing | Apex: predators take you for one of their own and never strike first |
| Trophy Hunter | Field Dressing: dress a kill on the spot for a better hide | Mount: dress any game animal for the drop its Handcrafted trophy needs at the carpentry bench | Trophy Score: the Ledger scores each trophy, and the mount shows it | Hunting Lodge: a room of mounted trophies is a room type for the home score | Bounty: townsfolk post bounties on dangerous animals near town, and pay you for them |

## Backgrounds: fifteen, one per pair of skills

Thirty skills make fifteen backgrounds with a two-skill head start each, covering every skill exactly once. The ten
old backgrounds had Cooking and Agility twice.

| Background | Head start | Good trait | Flaw |
| --- | --- | --- | --- |
| Smith's apprentice | Smithing, Mining | A wider quench window | Burn-scarred: 15% more fire damage |
| Field engineer | Engineering, Construction | Starts with a Create wrench | Nearsighted: the map shows less until you make spectacles |
| Hedge chemist | Alchemy, Foraging (was Cooking) | Flasks hold one more charge | Weak lungs: lung sickness sets in twice as fast |
| Cartographer | Exploration, Agility | Starts with a charcoal map and a compass | Restless: the same bed three nights running rests you less |
| Homesteader | Farming, Cooking | Reads soil from day one | Picky eater: three disliked foods instead of one |
| Sellsword | Warrior, Sentinel | A better first sword head | Notorious: townsfolk start one step cooler |
| Fisher | Fishing, Throwing | Reads the weather a day ahead | Landsick: 10% less stamina underground |
| Woodsman | Logging, Archery | Chooses where trees fall from level 1 | Heavy-footed: mobs and sculk hear you from farther |
| Hedge mage | Channeling, Arcana | Starts with three lightning scrolls | Thin-blooded: Resonance sickness sets in sooner |
| Drifter | Tailoring, Trade (was Agility) | Starts with a bedroll and a patched pack | Rootless: a home's multiplier builds up slower |
| Gunhand (new) | Gunnery, Gunsmithing | Starts with a flintlock and a pouch of rounds | Powder-deaf: you hear mobs' footsteps from half as far |
| Chorister (new) | Performance, Warding | Inspiration starts each fight half full | Soft hands: tools wear 15% faster |
| Garrison artificer (new) | Summoning, Siegecraft | Starts with a wound construct core | Stiff: 10% less stamina |
| Jeweller (new) | Gemcutting, Enchanting | Sees gem grades from day one | Delicate: 15% more fall damage |
| Stockman (new) | Husbandry, Hunting | Starts with a herding dog | Smells of the byre: game spooks from farther |

## Perk points

30 skills × 15 branch nodes is 450 nodes. At one point per character level that's about 100, or 22%. Recommendation:
keep one point per level. A solo character is a sharp specialist, and four friends together hold about 400 of the 450,
which is the "a group of four covers each other" the skills tab wants. Raising the points would blur the classes.

## Collision check

Checked every node above against the 21-skill tab, the feats, the fixed unlocks, combat-classes.md and spellcraft §6
and §7. What it found:

| Clash | Between | Resolution |
| --- | --- | --- |
| Raising a downed ally | Warding's Rekindle (from the skills tab) and spellcraft's holy Master rank | Open: spellcraft's holy Master should change (#528's owner). Recommended: "your heals reach allies through walls" |
| Rewinding yourself | The Escapement plate (Ian approved) and spellcraft's eldritch Master rank (rewind five seconds) | Open: same owner. Recommended: the eldritch Master becomes "rewind a foe five seconds" |
| The name Overchannel | Channeling's Evoker capstone and spellcraft's evocation Master | Fixed: the capstone is renamed Beam |
| The name Twin Cast | Smithing's Founder (cast two parts at once) and spellcraft's Twin modifier | Fixed: Smithing's is now Twin Pour in the skills tab |
| The name Vault | The old Polearms Lancer node and Agility's Runner | Fixed: Polearms' Vault is cut |
| The name Bastion | Construction's Mason capstone and Sentinel's third branch in skills-30.md | Fixed: the branch is Vanguard |
| Calling animals | Exploration's Calls and Lures and a Hunting call | Avoided: Hunting has no call |
| Butchery | Cooking's Butchery and Hunting's field-dressing | Split: cuts in the kitchen, dressing in the field |
| Replant as you go | The Green Thumb table effect and wild cuttings | Different: Green Thumb replants crops; Wild Cutting brings a wild plant home |
| Gene lock | Farming's Geneweaver and an animal version | Merged: Geneweaver covers crops and animals; Stockbreeder's capstone is Wild Blood |
| Taunts | Sentinel's War Cry and the Challenge gorget | Kept both: active and area-wide vs passive and single |

## Design-rule pass (2026-11-29)

Ian's standing instruction: hold every piece to the README's "Rules every family follows". Each node was checked
against the ledgers for a mod that already does its job (rule 1) and for material picks by tier (rule 11). Changed:

| Node | Rule | Was | Now |
| --- | --- | --- | --- |
| Siegecraft Gunner 50 | 1: Create Big Cannons' bag of grapeshot already exists | Grapeshot | Clear Squib |
| Siegecraft Fortifier 70 | 11: a recipe picks metal by role, not tier | Patch with any metal of its tier | Patch with the frame's own metal |
| Enchanting Librarian 15 | 1: the anvil job is the Tinkers worktable and Apotheosis | Book Binding | Catalogue moves to 15; Index at 70 plugs into Apotheosis's library |
| Enchanting Librarian 90 | 2: one level above the cap is a number | Grand Library +1 cap | Grand Library: choose an offer from your Catalogue |
| Gemcutting Rockhound 50 | 1: Species' dig sites are the fossil source | Fossils from deep stone | Dig sites on vein sense; brushing never cracks |
| Foraging fixed 15 | The Butterflies net is Act 0 at level 1 | Net at 15 | Net at 1 (its XP moves from Farming to Foraging, #548) |
| Foraging Gatherer 70 | 1: Farmer's Delight mushroom colonies | Mushrooms on logs | Wild Seed into Farming's breeding |
| Foraging Wildcrafter 15 | 1: second dyeing routes are cut pack-wide | Dyeplants | Bark Tan |
| Husbandry Apiarist 50, 90 | 1: Complicated Bees already breeds queens and presses royal jelly | Queen Rearing, Royal Jelly | Hive Reading, True Queen |
| Husbandry Stockbreeder 70 | 1: dyeing is the one wool-colour route | Wool Colours | Hardy Line |
| Hunting Trophy Hunter 30 | 1: Handcrafted trophies at the carpentry bench | Taxidermy | Mount: the drop a Handcrafted trophy needs |
| Farming Orchardist | Ian, 29 Nov: fruit trees and grafting are a want; Fruits Delight added, grafting is the way to a tree | Five nodes on Dynamic Trees fruit; Windbreak (no storm mechanic strips fruit), Heritage Tree | Tree Sense, Shake the Tree, Smudge Pots, Topworking, Twin Graft on Fruits Delight trees |

Still to check in #547: whether Bark Tan's tanning rack exists as written (the tanning step is another family's; Smudge Pots' seasons
are Serene Seasons', which Fruits Delight's trees follow), and whether bottled fireflies already give light (Glowkeeper).
