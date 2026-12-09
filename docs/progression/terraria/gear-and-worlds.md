# Terraria audit, wave 2: gear catalogue and world modes

**Owners:** **Core** (accessories, combinations, HUD plate, vanity, alchemy, characters), **Tinkers** (prefab sets),
**Frontier** (Resonance, cryopods), **Commons** (town), **vehicles** (mounts as vehicles, carts, airships), **fauna**
(ridden and kept animals), **Terramity** (fairies), **pack** (lang, configs). Lenses are rule 13's.

**Summary:** 85 rows: 57 covered, 11 partial, 4 gap, 13 skip.

Wave 2 of the 2026-11-30 audit ([README.md](README.md)). That wave's [player-power.md](player-power.md) mapped classes,
armor, reforging, accessories, mounts, pets and vanity at the verb level; this slice goes to the item level (every
accessory tree, each info gadget, each movement accessory, set bonuses by tier and class, each mount's verb, pets and
light pets, carts) and adds the world and meta mechanics it left out (seeds, modes, death, luck, the shimmer pool,
achievements, loadouts, the culmination weapon). Rows that player-power already settles are referenced, not repeated
(`PP` = that file, row named). Read-only pass; every covered or partial row cites a repo file read for it. We take verbs
and shapes only: Terraria names sit in the Source and Thing columns, never in a proposal.

`AC` = `docs/progression/ledger/accessories.csv`; `combo/` = `datapacks/exile-progression/data/exile_core/recipe/combo/`
(27 recipes); `DC` = `docs/progression/DESIGN-CALLS.md`; `CC` = `docs/progression/combat-classes.md`.

**What changed since wave 1.** Terra Curio (a port of Terraria's own accessories) came into the pack on 2026-11-30
(#1296, #1298): 24 of its items kept for a verb, its duplicates merged into Artifacts and Tide, its stat-only ones cut
and 14 of its workshop combinations remade on the crafting stump. So most of Terraria's accessory catalogue is now in
the pack under Terraria's own names, which is the main finding below (thin spot 1).

## 1. Inventory and mapping

### Movement accessories

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Boot tree (Hermes, Flurry, Sailfish, Dunerider; Spectre, Lightning, Frostspark, Terraspark; Rocket Boots, Aglet, Anklet of the Wind) | Run fast, then fold run, jump, ice and lava into one pair | covered | Running shoes Act 1; combos `amphibian_boots`, `wavestrider_shoes`, `wayfarers_treads`, `skyhopper_boots`, `skyborne_boots` (`combo/`); speed-only pieces cut by rule 2, rocket boots cut (flight waits for the jetpack, Act 4) (`AC`) | none | Core |
| Terraria | Jump bottles (cloud, sandstorm, blizzard, tsunami, fart) | Jump again in the air | covered | Cloud in a Bottle Act 2; the other four merged as colours of one jump (`AC`, rule 1) | none | Core |
| Terraria | Balloons (shiny red, bundle, honey, sharkron, pufferfish, the eight horseshoe balloons) | Jump higher; fold a jump and a balloon | covered | Bunny Hoppers, Helium Flamingo (Act 2); skyborne combo; balloon combos cut as more of the same (`AC`) | none | Core |
| Terraria | Horseshoes (lucky, obsidian) | Take no fall damage | covered | Lucky Horseshoe, Act 3 pyramids (`AC`); `obsidian_horseshoe` combo; Steampunk prefab boots stop falls (`DC` gear 10) | none | Core |
| Terraria | Climbing (claws, shoe spikes, tiger gear, frog webbing, frog gear, master ninja gear) | Cling, slide and wall-jump | covered | ParCool climb, wall run and wall jump by Agility (`docs/progression/families/gear.md` hook 10); all six cut for it (`AC`) | none | Core |
| Terraria | Dashes (tabi, the eye shield's ram, black belt, master ninja gear) | Burst sideways; dodge a blow | covered | The one roll with Adrenaline's burst (#1474) (PP "Dash accessories"); black belt cut (dodge %, rule 2) | none | Core |
| Terraria | Wings (about 45: feather, angel, demon, leaf, fairy, bat, bee, butterfly, harpy, bone, flame, frozen, ghost, beetle, spooky, tattered, festive, steampunk, the hoverboard, five boss wings, four celestial, about 15 developer wings; the jetpack; Soaring Insignia; Celestial Starboard) | Fly for a time; a few also hover, swim fast or fly forever | covered | Back slot holds wings (`docs/accessories.md`); first wings from the Gale Orrery, Act 5; slime wings Act 8; jetpack hover pack, Act 4 (`docs/progression/families/vehicles.md`); insignia and starboard cut (`AC`) | none: the 45 differ by numbers (rule 2); hover is the jetpack's verb, endless flight the airships' | gear, vehicles |
| Terraria | Swimming (flippers, diving helmet and gear, jellyfish and arctic diving gear, frog flipper, inner tube) | Swim, breathe, float | covered | Flippers, snorkel, `diving_kit` combo; inner tube floats you (`AC`); Prismarine prefab Tideborn (`DC` gear 10) | none | Core |
| Terraria | Body-change shells (Neptune's Shell, Moon Charm, Moon Shell, Celestial Shell) | Become merfolk in water, a beast at night | covered | Both kept (`AC`), `moon_shell` combo; Exile Core forms (`Core/forms/Forms.java`) | none | Core |
| Terraria | Water and lava walking (walking boots, obsidian walking boots, lava charm, lava waders, molten charm, obsidian rose, skull roses) | Walk on water or lava; shrug off lava for a while | covered | Aqua-Dashers, Strider Shoes, Obsidian Skull, `molten_skull` combo (`AC`); `nether-heat` roads (`docs/progression/problems.json`) | none | Core |
| Terraria | Odd movement (ice skates, flower boots, fairy boots, magiluminescence, step stool, flying carpet, gravity globe, hand warmer) | Skate, grow flowers, glow, stand higher, hover, flip gravity, walk on powder snow | covered | Ice skates (workbench), flower boots (moss), gravity globe (shulkers, Act 8) kept; stool, carpet, glow-speed and warmer cut for scaffolding, the glider, rule 2 and snowshoes (`AC`) | none | Core |

### Combat accessories

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Emblems and stat stones (warrior, ranger, sorcerer, summoner, avenger, destroyer; sun, moon and celestial stone; eye of the golem; shark tooth necklace) | More damage or crit | skip | Cut (`AC`); PP "Class emblems" | Stat-only (rule 2) | n/a |
| Terraria | Melee gloves (feral claws, power, titan, mechanical and berserker's gloves, fire gauntlet, magma stone) | Swing on its own, hit harder back, set foes alight | covered | Feral Claws, Power Glove, Pocket Piston, Fire Gauntlet kept; `brawlers_gauntlet` combo; magma stone merged into the gauntlet (`AC`) | none | Core |
| Terraria | Quivers and scopes (magic, molten and stalker's quiver; rifle, sniper and recon scope) | Waste less ammo; see further | covered | PP "Ranged accessories"; the six cut as numbers (`AC`) | none | Core |
| Terraria | Mana kit (mana flower, magnet flower, arcane flower, mana cloak, celestial cuffs, celestial magnet, celestial emblem) | Drink mana by itself; pull stars from afar | partial | PP "Magic accessories": the worn flask (#1176) | none beyond #1176 | Core |
| Terraria | Summoner kit (pygmy necklace, papyrus scarab, necromantic scroll, hercules beetle, the four sentry-class pieces) | More minions or sentries | skip | Summoning level sets the warband cap (PP "Summoner accessories") | Stat-only (rule 2) | n/a |
| Terraria | Yoyo kit (yoyo glove, counterweights, strings, yoyo bag) | Throw two; a counterweight follows a hit | partial | Rides the yoyo verb: Tether on the chakram (#542 comment; PP "Yoyos") | none until #542 lands | Tinkers |
| Terraria | Retaliation pieces (star cloak, bee cloak, honey comb, star veil, bone glove, volatile gelatin, spore sac, stinger and sweetheart necklaces) | A hit taken or dealt calls something down on the foe | covered | Star cloak (Act 2), honey comb, bone glove kept; `bee_cloak`, `star_veil`, `sweetheart_necklace` combos (`AC`, `combo/`) | none: gelatin and spore sac would be two more of one verb | Core |
| Terraria | Aggro pieces (putrid scent, flesh knuckles, the hero shield) | Shed the foes' attention, or draw it for your party | covered | Both kept; `hero_shield` combo (`AC`). A real party role, since the pack is played in company | none | Core |

### Defensive accessories

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Immunity tree (cobalt and obsidian shields; ankh charm from armor polish, vitamins, bezoar, bandage, blindfold, megaphone, nazar, fast clock, trifold map, pocket mirror; ankh shield) | One worn item ignores a whole set of ailments | covered | Antidote Vessel absorbs eight merged immunities; `obsidian_shield`, `guardian_locket` combos; ankh shield cut as a combination (`AC`) | none | Core |
| Terraria | Team shields (paladin's shield, frozen turtle shell, frozen shield, hero shield) | Take part of your teammates' harm; a shell below half health | covered | Paladin's shield from the Ender Dragon (Act 8), frozen turtle shell kept; `frozen_shield` combo (`AC`) | none | Core |
| Terraria | Recovery and grace (band of regeneration, shiny stone, charm of myths, philosopher's stone, cross necklace, panic necklace, brain of confusion) | Heal while still; longer grace after a hit; run when hurt; slip a blow | covered | Shiny stone, cross and panic necklaces, brain of confusion kept; band cut for the stone (`AC`); potion-cooldown pieces are flask charges (PP "Healing potions") | none | Core |
| Terraria | Truce pieces (royal gel) | A family of monsters leaves you be | covered | Royal gel kept (`AC`) | none | Core |
| Terraria | Boss-only accessories (one per boss in the harder modes: the eye shield, worm scarf, brain, hive pack, bone glove, demon heart, gelatin, spore sac, shiny stone, gravity globe) | Each boss pays one unique accessory | partial | Trophy parts per player (PP "Per-player treasure bags"); the kept Terraria pieces drop from mobs, the Dragon's shield from a boss (`AC`) | none: trophy parts are the boss's pay; extra slots come at milestones (storage hook 9) | Frontier |

### Information accessories

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Watches (copper, tin, silver, tungsten, gold, platinum) | Read the clock | covered | Tide's pocket watch; the six metals merged (rule 2) (`AC`) | Feeds a HUD gauge (#1174) | Core |
| Terraria | Position (depth meter, compass, GPS = watch + depth + compass) | Know where you are | partial | Tide's depth meter; the compass merged into the held brass compass (`AC`); our `gps` combo is pocket watch + depth meter, with no heading (`combo/gps.json`) | With #1174, a brass compass carried anywhere adds the heading row, so the fused gadget needs no compass part. Act 1, knowledge | Core |
| Terraria | Nature readouts (weather radio, sextant, fisherman's guide, fish finder) | Read weather, moon and the fishing | covered | Tide's three gauges, `anglers_almanac` combo (`combo/`) | none | Core |
| Terraria | Creature readouts (radar, lifeform analyzer, tally counter, R.E.K. 3000) | Know what is near and how many you have killed | covered | The one radar is Create Things and Misc's handheld (`DC` § radars); analyzer and counter kept, `rek_3000` combo (`AC`) | none | Core |
| Terraria | Treasure and numbers (metal detector, stopwatch, DPS meter, Goblin Tech) | Best ore near; your speed; your damage per second | partial | Metal detector (the Warden, Act 6), stopwatch, DPS meter kept, `goblin_tech` combo (`AC`, #1298); PP "DPS meter" skips the same item under "no expository on-screen text" (`docs/HANDOFF-REBUILD.md` principle 6) | Settle the conflict (call 4) | Core |
| Terraria | All-in-one (PDA, Cell Phone with the mirror's recall, the shellphone that switches between home, spawn, sea and underworld) | One gadget for every reading | covered | `pda` chains four combos (`combo/pda.json`); recall is Frontier's pod Recall (PP "Magic Mirror"), so the phone stays cut (`AC`) | none | Core |
| Terraria | How readouts show (text lines stacked by the minimap) | Carried knowledge, always shown | partial | Terra Curio and Tide draw their readings as text; `HudPlate.gauge` rows exist (`docs/handoff/hud-and-inventory.md`); carry-anywhere is #1174, kept and not built | Widen #1174: every worn or carried reading becomes a gauge row, icon plus figure, words on hover; the mods' own text off. Acts 1 to 6, knowledge | Core |

### Fishing, building, prefixes

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Fishing kit (high test line, tackle box, angler earring, tackle bags, lavaproof hook and bag, the 1.4.4 bobbers) | Keep the line; spare bait; fish in lava | covered | Tide fishing in water, lava or the void; lava fish at Fishing 60 with a lavaproof hook (`docs/progression/ledger/fishing.csv`); earring cut (rule 2) | none | Tide |
| Terraria | Builder kit (toolbelt, toolbox, extendo grip, brick layer, cement mixer, paint sprayer, architect gizmo pack, hand of creation, treasure magnet, ancient chisel, encumbering stone, ruler, mechanical lens) | Reach and place further and faster; see wires | covered | Construction's perks (`AC` notes); magnet and chisel merged into Artifacts' attractor and digging claws; paint and the ghost coat seen with a wrench (`docs/dyes.md` § Paint) | none | Core |
| Terraria | Accessory prefixes (warding, arcane, lucky, menacing, quick, violent and the rest) | Chase a better roll | covered | Apotheosis accessory affixes (`docs/accessories.md` § Affixes) | none | Tinkers |

### Armor sets and set bonuses

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Ore sets (copper to platinum; cobalt to titanium; their numbers bonuses) | Wear the tier's metal | covered | Tinkers plate per material, each with its trait (`docs/progression/ledger/gear.csv`; rule 11) | none | Tinkers |
| Terraria | First sets (wood, mahogany, boreal, palm, ash, cactus, flinx coat, pumpkin) | Armor before metal | covered | Travelers' armor Act 0 (`gear.csv`); Wooden prefab designed: catches arrows (`DC` gear 10) | Build with #1007 | Tinkers |
| Terraria | Class sets that add numbers (jungle, ancient cobalt, necro, meteor, molten, bee, spider, obsidian, fossil, mining, gladiator, ninja; the class headgear of the hardmode ores) | Class damage, mana, speed, minion slots | skip | Archetype comes from the weapon (PP "Class-swap headgear") | Stat-only (rule 2) | n/a |
| Terraria | Sets whose hits spawn help (palladium, titanium, orichalcum, spectre, chlorophyte, beetle, nebula) | A hit heals you, sheds shards, drops petals or feeds a crystal | covered | Tinkers traits; Vampiric Glove, Star Cloak, Bone Glove (`AC`); manyullyn Insatiable (`docs/progression/material-roles.md`) | none | Tinkers |
| Terraria | Stealth and dodge sets (shroomite, vortex, hallowed, shinobi, crystal assassin, solar flare) | Stand still to vanish; dodge the next blow; charge a shield and dash | covered | Rogue's Stealth (#185); Hushed (Act 6, `gear.md`); the roll and Adrenaline (#1474); Divine's Aegis (`DC` gear 10) | none | Tinkers, Core |
| Terraria | Guardian and sentry sets (stardust, valhalla, apprentice, squire, monk, huntress, tiki, spooky) | A guardian or sentry stands with you | covered | Constructs and sentries (`CC`; `Core/combat/Warband.java`) | none | Core |
| Terraria | Element sets (frost, forbidden, turtle) | Attackers burn or freeze; call a sandstorm; thorns and aggro | covered | Robe prefab Spellward (attackers catch fire), Tinkers thorns, flesh knuckles (`DC` gear 10, `AC`) | none | Tinkers |
| Terraria | Full-set bonus | Commit to one set for its gimmick | partial | Prefab gimmicks are traits born on each piece, so levels add as pieces are worn; Bone's guise asks the full set. Built: Divine, fur and Hexalia's five (`exile_tinkers/prefab/Prefabs.java` SETS); designed, not built: Wither, Warrior, Heavy, Prismarine, Robe, Wooden, Bone, Steampunk (`DC` gear 10, #1007) | Finish #1007 (consistency: every designed set whole) | Tinkers |
| Terraria | Vanity sets (about 250 pieces, costume and developer sets) | Look like something else | covered | Core Vanity, eight places and a cloak (`Core/vanity/Vanity.java`); Simple Hats; cosmetics (`docs/characters.md` § Clothes page) | none | Core |
| Terraria | Dyes (about 100: plain, bright, black, silver, flame, gradient, strange; hair dyes) | Recolour what you wear | covered | Nine dye slots, 64 mordanted and effect dyes, rare dye plants (`docs/dyes.md`); mounts, pets and the glider later (#1538). PP "Dyes on gear" (partial) predates it | Note in PP: the row is now covered | n/a |

### Mounts

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Speed mounts (bunny, wolf, painted, majestic and dark horse, velociraptor, rat, tree, golf cart, roller skates, pogo stick) | Ride faster | covered | Horse Act 0, elephant (carries a chest) Act 1, camel (two seats) Act 3 (`docs/progression/ledger/fauna.csv`, `vanilla.csv`); Horseman (`pack/ROSTER.md`); Riding skill | none | fauna |
| Terraria | Leaping and dashing mounts (basilisk, unicorn, goat, the chillets, slime) | Leap high, charge, stomp | covered | Arborix, a running, leaping bird with jump and call keys, Act 2 (`docs/progression/ledger/hunt.csv`); basilisk Act 3 (`fauna.csv`) | none | fauna |
| Terraria | Short flight (pigron, bee, winged slime, reindeer) | Fly for a while | covered | Pegasus Act 2 (`fauna.csv`); moas glide, Act 5 (`docs/progression/ledger/aether.csv`) | none | fauna |
| Terraria | Endless flight (UFO, broom, pixie, bat, fishron, pirate ship) | Fly as long as you like | covered | Hot-air balloons Act 4, levitite airships Act 8 (`vehicles.md`); endergrade Act 8 (`fauna.csv`) | none | vehicles |
| Terraria | Water and lava mounts (turtle, flamingo, lava shark) | Ride over water or lava | covered | Seal surfs Act 2; strider Act 4; dwellers in the Undergarden (`fauna.csv`, `undergarden.csv`); built boats Act 3 | none | fauna |
| Terraria | Drill mount | Mine while you fly | covered | Built vehicles with a borehead and rock cutting wheel, Act 4 (`vehicles.md`) | none | vehicles |
| Terraria | Hovering book | Hang in the air | covered | Jetpack hover pack, Act 4 | none | vehicles |
| Terraria | Fighting mounts (scutlix, santank) | Shoot from the saddle | covered | Cannons on built vehicles (Act 3); Polearm's Mounted perk (PP "Mounts"); Goety's warg and cerberus (`goety.csv`) | none | vehicles |
| Terraria | Mount called from a pocket item | Summon a ride anywhere | skip | Our mounts are kept animals (husbandry); Horseman's horn binds a horse (`ROSTER`) | A pocket mount would undo keeping one (rule 1) | n/a |

### Pets and light pets

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Critter pets (about 35: bunny, penguin, turtle, lizard, puppy, kitten, parrot, eyeball spring, zephyr fish, companion cube, sapling, the shark pup and the rest) | A companion that follows you | covered | Tamed wolves, cats and parrots; Critters and Companions' ferret, red panda and beetles; Kobeko (`ROSTER`); Petting skill (`docs/progression/skills-niche.md`); the Loyal Beasts boon (`docs/characters.md`) | none | fauna |
| Terraria | Boss pets (about 20, from the hardest mode) | A trophy that follows you | skip | Relics are the bosses slice's; the Hollow relic was not kept (#1167) | A boss pet is a look on a trophy (rule 2) | n/a |
| Terraria | Light pets (shadow orb, crimson heart, fairy bell, wisp, flickerwick, suspicious tentacle, fairy princess, the jack o' lantern pets) | A light that follows you | gap | Fairies in three colours, jarred, follow glow berries (`mods/terramity/FORK.md`); the fed fairy that follows its keeper (#1176, kept, not built) | Build #1176 and give each colour one sense from `Core/alchemy/SenseVerbs.java`: pink lights the ground under it, blue glints the nearest ore once a minute, green marks a hidden creature. Act 1, husbandry (call 5) | Terramity, Core |
| Terraria | Treasure lantern (magic lantern) | A light that shows treasure | partial | Sense draughts; the metal detector (`AC`) | Folds into the blue fairy above | Terramity |
| Terraria | Faelings (critters the shimmer turns to light) | A critter that is a light | covered | Fairies kept and jarred (`mods/terramity/FORK.md`) | none | Terramity |

### Minecarts

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Carts and track (the minecart, about 30 cosmetic carts, booster, pressure-plate and bumper track, hammered junctions) | Ride laid track fast; switch and stop | covered | Core carts (hook #30), Steam 'n' Rails trains Act 5 (`vehicles.md`); cosmetic carts are looks | none | vehicles |
| Terraria | Self-driving carts (mechanical cart, digging molecart that lays its own track) | A cart that drives itself or lays track | partial | Trains run on fuel and schedules (`pack/config/railways-server.toml`); nothing lays rail | none: laying track stays the build lens's work | vehicles |

### World and meta

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Classic, Expert, Master | A harder world fights differently | covered | Resonance: Standard, Dissonant (a third phase at a quarter), Hollow (each boss learns a counter), set at the Wake Hall panel (`mods/exile-frontier/.../boss/Resonance.java`); Adrenaline in the two harder modes | none | Frontier |
| Terraria | Journey difficulty slider | Turn difficulty at any time | covered | Raise any time; lower only while no boss has fallen since the last change (`Resonance.java`) | none | Frontier |
| Terraria | Journey research and duplication | Hand in enough copies, then make it free | skip | Research by study and teardown (#22); doubling only at Act 7 (Botania's conjuration catalyst, `docs/progression/ledger/botania.csv`); PP "Journey mode duplication" | Breaks finite early (rule 5) | n/a |
| Terraria | Journey power menu (time, weather, god mode, spawn rate, reach, freezing the spread) | Creative toggles | skip | Operator commands; weather and time through magic and machines | A menu of toggles is not diegetic (rule 4) | n/a |
| Terraria | Softcore death | Death costs money | covered | GraveStone keeps half the purse in the grave (`pack/ROSTER.md`) | none | pack |
| Terraria | Mediumcore death | Walk back to your body for everything | covered | GraveStone: the full inventory waits where you fell; the cryopod wakes you and counts an Iteration (`docs/handoff/frontier.md`); Death Grip, Rootless (`docs/characters.md`) | none | Frontier |
| Terraria | Hardcore death | One life, then the character is gone | gap | Characters per account with a register (`docs/characters.md`); no one-life sleeper | A "one pattern" box on the creation sheet: the pod keeps no copy, a death ends that sleeper (grave open to all, obituary in the Chronicle), the account picks another at the register. Per character, so one server holds both kinds. Act 0, people (call 3) | Core, Frontier |
| Terraria | Luck (biome torches, ladybugs, the garden gnome, luck potions, coin luck) | Your surroundings tilt your drops | covered | Vanilla luck: rose gold's Luck trait (`DC` luck C4), the lucky affix, `gamblers_regalia` combo, the blue moon, glowworm bait (`DC`) | none: luck is a number with many roads already | n/a |
| Terraria | The torch god and biome torches | Torches match the place | skip | PP "Torch God's Favor" | No verb (rule 2) | n/a |
| Terraria | Shimmer: transmuting | Drop a thing in, get its kin | covered | Botania's alchemy catalyst over a mana pool, Act 3 (`botania.csv`) | none | magic |
| Terraria | Shimmer: decrafting | Undo a recipe | partial | Tinkers melts metal tools; grindstone salvage (#413), broken items (#37), the Salvaging Table (`DC` gear 7); combinations can't be taken apart (`docs/accessories.md`) | none: salvage keeps a loss, unlike the pool | gear |
| Terraria | Shimmer: permanent upgrades (vital crystal, aegis fruit, arcane crystal, ambrosia, gummy worm, galaxy pearl, aegis crystal) | Small permanent stats | skip | PP "Vital Crystal..." | Stat-only (rule 2) | n/a |
| Terraria | Shimmer: phasing (submerged, you sink through blocks to the next open space) | Sink through solid ground | gap | The Ender school's Blink moves sideways and up (`docs/progression/spellcraft.md` § 6); nothing sinks | **Sinking draught:** for its span you sink slowly through stone, unable to act, until air opens below; it stops above any fluid. One more road down to the Deep (#1170). Act 5, alchemy | Core (alchemy) |
| Terraria | Shimmer: coin luck and shimmered townsfolk | Spend coins on luck; a new look for a resident | skip | Coins can't be made or broken (rules, `docs/progression/README.md`); looks are seeded (town slice) | Coin sink with no verb (rule 2) | n/a |
| Terraria | Achievements (about 120: explorer, collector, slayer, challenger) | Record what you did | covered | Act and trade tabs, record only, bespoke toast (`docs/progression/advancements.md`) | none | Core |
| Terraria | Equipment loadouts (three kits of armor, accessories, vanity and dyes) | Swap a whole kit in one press | gap | Nothing; `Core/trial/Loadouts.java` is the boss-trial tool, not the player's | **Kit swap at an armour stand:** sneak-use a Tinkers armour stand with an empty hand and your armour, shield, accessory pool and vanity rows swap with what it holds (the stand keeps a pool of its own). One kit per stand, at home. Act 0, gear (call 2) | Core |
| Terraria | The culmination sword (built from ten earlier swords) and its tree (the evil-ore blade from four swords, the true blades, the blade of the land) | One weapon remembers the whole road | partial | Starforge transfer; Lineage (#1175, kept) (PP "Zenith") | none beyond #1175 | Tinkers, Frontier |
| Terraria | Seed: the worthy world | Everything harder, new boss moves | covered | Hollow Resonance | none | Frontier |
| Terraria | Seed: the drunk world | Both evils, a muddled map | skip | One designed globe (`docs/globe.md`); the Dissonance is the one spreading evil (#13) | A second world layout splits the design | n/a |
| Terraria | Seed: the bees' world | One biome everywhere | skip | As above | As above | n/a |
| Terraria | Seed: the survival crossover | Darkness bites, hunger, harsher survival | covered | Hunger, cold, exposure and the Deep's air and light (#1170): the pack is this seed by default | none | Core |
| Terraria | Seed: the anniversary world | A party world | covered | Festivals (#1181) | none | Commons |
| Terraria | Seed: the trap world | Traps everywhere | covered | Trap turrets (#1197), the trap pyramid (#1196) | none | Core, Wilderness |
| Terraria | Seed: the remix world | The world upside down; dig down to the hard part | covered | The layered globe: Undergarden, Nether and Core below (`docs/globe.md`) | none | Frontier |
| Terraria | Seed: the everything world; 1.4.5's 38 combinable seeds | Pick your own world rules | skip | One server world, played in company; Resonance is the one dial | Toggles would split testing and balance (rule 10) | n/a |

## 2. Thin spots, ranked

1. **Terraria names in the pack.** Act all, no new verb. Thirteen of our own combinations carry Terraria item names in
   Core's lang (`gps`, `pda`, `goblin_tech`, `rek_3000`, `hero_shield`, `frozen_shield`, `obsidian_shield`,
   `obsidian_horseshoe`, `moon_shell`, `star_veil`, `bee_cloak`, `sweetheart_necklace`, `amphibian_boots`), and about
   fifteen kept Terra Curio and Artifacts items do too (the paladin's shield, star cloak, Neptune's shell, royal gel,
   shiny stone, brain of confusion, putrid scent, flesh knuckles, gravity globe, cloud in a bottle, feral claws, obsidian
   skull and others). Rename them in Core's lang overrides with names from our world and plain one-line tooltips. Size
   S. Owner Core, pack. Done: a list of Terraria accessory names grepped against every shipped lang file finds none, and
   that grep runs in `tools/` with `--check` (call 1).
2. **Readings become gauges.** Acts 1 to 6, verb "carry once, read always" (#1174, kept). Widen it: Terra Curio's and
   Tide's text readouts draw as `HudPlate.gauge` rows, icon and figure, words on hover; a carried brass compass adds
   heading, so the `gps` combo is whole. Size S-M. Owner Core. Done: with a watch, depth meter and compass anywhere in
   the bag, three icon rows show and no text line does.
3. **Kit swap at an armour stand.** Act 0, verb "swap a whole kit". The one gap in the gear catalogue with daily use:
   divers, miners and fighters change kit often, and in company a shared hall of stands serves everyone. Size S-M.
   Owner Core. Done: one sneak-use swaps armour, shield, pool and vanity rows both ways, and nothing is lost or duplicated
   (call 2).
4. **Finish the prefab sets.** Acts 0 to 7, eight designed sets (Wooden, Wither, Warrior, Heavy, Prismarine, Robe,
   Bone, Steampunk) not built; consistency asks every designed set whole. Size M. Owner Tinkers (#1007). Done: all eight
   plans in `prefab_plans/` and in `Prefabs.SETS`, each with its one trait.
5. **Fairies that light and sense.** Act 1, verb "a light that follows you". Build #1176, one sense per colour. Size S.
   Owner Terramity, Core. Done: a fed fairy follows across a day's play and its colour's cue shows (call 5).
6. **One-pattern sleepers.** Act 0, verb "one life". A checkbox on the creation sheet, per character, so the server
   needs no mode. Size S-M. Owner Core, Frontier. Done: a one-pattern sleeper's death leaves an open grave and an
   obituary, and the register offers a new sleeper (call 3).
7. **The DPS meter.** Ledger and PP disagree. Size S. Owner Core, pack. Done: one rule in both files (call 4).
8. **Sinking draught.** Act 5, verb "sink through solid ground". One draught verb in `DraughtVerbs`, a third road to
   the Deep beside the shaft and the vehicle drill. Size S. Owner Core (alchemy). Done: drunk over stone above a cave,
   you settle into the cave and nothing breaks.
9. **Accessories by act in loot.** Artifacts rolls any artifact in any chest (#418, `docs/accessories.md` § Known
   limits), so the ladder in `AC` is not what a player finds. Size S. Owner Core, pack. Done: Act 0 chests hold only
   Act 0-1 accessories.

## 3. Calls for Ian (ruled 2026-12-04: [README.md](README.md) § Wave 2)

1. **Terraria names.** (a) Rename every Terraria-named item and combination (ours, Terra Curio's, Artifacts' borrowed
   ones) in lang; (b) rename only our combinations; (c) keep the source mods' names. **Recommended: (a).** It is the
   audit's own rule (verbs and shapes, never names), lang only, and Terra Curio would otherwise be a Terraria shelf in
   the middle of our world.
2. **Equipment loadouts.** (a) Kit swap at an armour stand, at home; (b) two kits in the inventory, swapped by a key
   outside combat; (c) none. **Recommended: (a).** Diegetic, fewer clicks than changing piece by piece, and a stand
   room is a thing to build; (b) is fewer clicks still but a hidden second inventory.
3. **One-life characters.** (a) None: the pods always rebuild you; (b) a per-character "one pattern" box on the
   creation sheet; (c) a server-wide hardcore setting. **Recommended: (b).** It fits the Iteration story (a sleeper
   whose pattern was lost), and players who want it can have it beside friends who don't.
4. **The DPS meter.** (a) Cut it, and Goblin Tech's fused gadget keeps the stopwatch and the metal detector; (b) keep it
   as a gauge row, icon and figure (your 2026-12-02 icons rule allows a figure). **Recommended: (b),** once #1174 draws
   it; the boss trials already give you the real numbers.
5. **Fairy senses.** (a) A fed fairy is light only; (b) each colour adds one sense (light, ore glint, hidden creature).
   **Recommended: (b).** Three verbs from one creature, reusing sense code; no dynamic-light mod.
