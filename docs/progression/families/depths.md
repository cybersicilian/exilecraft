# Depths family: notes

Mods: Aquamirae 7.2.13 (`aquamirae`, with its library Fragmentum 5.4.0), Deeper and Darker 1.4.1 (`deeperdarker`).
Approved by Ian on 2026-11-29 (`docs/inspiration/2026-11-29-games-and-mods.md`, Part 6): Aquamirae is the oceans'
content at Acts 3 to 5 (#327), and Deeper and Darker's Otherside is the Warden's realm at Act 6 (#328).
Ledger: `docs/progression/ledger/depths.csv`. Generator: `tools/progression/generators/depths/gen_depths.py --index DIR`,
where DIR holds `index_jars.py` output for the two jars. It writes the ledger, the data pack files below, the
bestiary pages and the `cut_from_drops` tag, and reuses the bosses family's loot rules (`bosses/gen_loot.py`).

## Licences

- **Aquamirae and Fragmentum: Obscuria Modding License 1.3** (https://obscurialithium.github.io/license/, read
  2026-11-29). Modpacks on Modrinth or CurseForge are allowed, and so are runtime changes: mixins, data packs, configs
  and compatibility layers. Re-hosting the jar, publishing a modified jar, and presenting the mod under another name
  are not. packwiz downloads the jar from Modrinth, so we never re-host it. The pack's rename rule therefore applies
  only to in-game names, through our own resource pack. The mod list, the roster and the credits keep the name
  "Aquamirae", and no asset of it is reused outside the pack.
- **Deeper and Darker: AGPL-3.0-only.** Modpack use, configs and data packs are fine. A fork would have to publish its
  source.

## The Ice Maze, Acts 3 to 5

The maze is Aquamirae's biome modifier on deep frozen and deep cold oceans (`ice_maze_biomes`, default kept: it is offshore water, reached by boat). Oceans follow the terrain, not the act rings
(`rings/overworld.json`), so the maze is ring-agnostic, like Mowzie's Naga. Its acts come from depth and from
what each part pays out, and the loot overrides hold each table to its act's materials:

| Act | What | Gate | Pays |
| --- | --- | --- | --- |
| 3 | Surface: ice walls, arches, pirate ships, outposts and camps; Scuttler, Shellback, Spinefish, Maw, Golden Moth | a boat out over deep cold water | fin, esca, sharp bones, logbook, pirate pouches, silver coins |
| 4 | Deep water and the pirate shelters; Anglerfish, Eel, Abyssal Scyphoid, Tortured Soul; the Shipbreaker encounter; **Maze Mother** (mini, band 28-36) | diving and holding the ice | angler fang, abyssal amethyst, Ship Graveyard Echo (the Echo Compass), treasure pouches |
| 5 | **Ghost of Captain Cornelia** (boss, band 36-45) and the frozen chest | the Shell Horn (maze captains on frozen pirate ships) blown near maze water; her Frozen Key opens the chest | the Frozen Key, cobalt, treasure pouches, gold coins, a disc; paintings and the maelstrom vestige from the chest |

Changes:
- **All gear cut** (gear rule): the Terrible, Salvager and Abyssal sets, every weapon, the smithing templates and the Rune of
  the Storm. Recipes are off and the gear is out of every loot table, replaced by the table's act materials. Salvager
  diving gear goes to Create's copper diving gear, which is one diving system. Captain Cornelia drops her Tidepiercer in code
  (`dropEquipment`), where no data pack reaches, so Exile Frontier's `CutDrops` strips any item tagged
  `exile_frontier:cut_from_drops` from a mob's drops. The generator fills that tag with every cut gear id of both mods.
- **Materials kept** for Exile Tinkers (#347): fin, sharp bones, angler fang, abyssal amethyst and maelstrom vestige. Their
  weapons' verbs (Tidepiercer, Dreadwake, Greed, Storm Rune) are listed there as modifier ideas.
- **One jar** (#314): the Golden Moth is a row in `tools/guides/critters.json`, so it joins `supplementaries:jar_catchable` and the Bug Collector's Bible, and Aquamirae's Golden Moth Jar is merged
  into the Supplementaries jar.
- Foods in `exile_core/exile/foods/aquamirae.json`. Lamp and paintings in `exile_core/exile/furniture/aquamirae.json`.
- Config: `pack/config/deeperdarker-common.toml` sets `snapperDropLimit = 0`, so Sculk Snappers drop no enchanted books. Aquamirae's config keeps its defaults: the Shell Horn works only in the maze, and Shipbreaker griefing is off.
- Loot overrides: ship_2, frozen_chest, both stashes, the three maze-pillager tables and Cornelia's table (custom).

## The Otherside, Act 6

The Otherside portal stands in every Ancient City. It is lit with the Heart of the Deep, which Deeper and Darker
adds to the Warden's drops (its `warden_heart_from_warden` loot modifier). The gate is therefore killing the Warden, rung 6. The
Heart of the Deep *is* rung 6's Echo Heart: one item, renamed in the style pass, both the core and the key. The
Otherside stays small and is not a pillar, because the Reaches are the big dimensions (Ian's call in Part 2).

Changes:
- **Gear cut:** Resonarium and Warden tools and armour (and their trim models), the Sonorous Staff (Iron's eldritch
  school carries the sonic boom), the Soul Elytra (Exile Tinkers wings), the resonarium plate and both templates. The four
  loot modifiers that add templates to vanilla chests are set never to fire. The carapace and the Heart of the Deep
  modifiers stay.
- **Sculk transmitters cut** for `create:redstone_link`, which is one wireless-redstone block (the one-mod rule). The
  colouring recipe is off, and the temple's secret chest gives Act 6 materials in their place.
- **Enchantments** (Catalysis, Reverberation, Sculk Smite, Volume) are already out of every pool: the vanilla family's
  enchantment tags are `replace: true` lists that do not name them. Gear verbs go through Tinkers modifiers.
- **Drops given Tinkers verbs** (#347, worktable modifiers in Exile Tinkers): resonarium is Sonic Ward (armour that
  takes a fifth off the Warden's boom per piece), sculk bone is Echolocation (a helmet that lights moving creatures),
  soul crystal is the ingredient of Tinkers' Soulbound in the echo shard's place. The reinforced echo shard is cut (its
  gear is gone and the echo shard has Hushed); the warden carapace keeps the ancient compass. Alex's Caves' heavyweight
  (Wrecking), corrodent teeth (Burrowing) and shadow silk (Shrouded) and Aquamirae's abyssal amethyst (Abyssal Sight)
  are the same kind of modifier; `material-roles.md` has each verb.
- **Sculk still spreads without XP** (#1491): a sculk catalyst listens for a mob's death game event and reads the
  mob's XP reward (`getExperienceReward`) itself, then marks it consumed, so no orb is ever made. Rule 8 cancels orbs
  as they join the level (`VanillaXpRemoval`), after that point, so catalysts and ancient cities spread as in vanilla.
  A kill beside a catalyst therefore feeds the sculk, not a nearby Experience Lantern. GameTest:
  `VanillaXpRemovalGameTest.sculkCatalystSpreadsOnAMobDeath`.
- **Sculk hears machines** (#1487, verb: *listen for a machine*): a running machine sends the game event
  `exile_core:machine_hum` every two seconds, so a sculk sensor beside it fires, and a calibrated sensor set to
  frequency 14 reads it as a wireless, in-world signal (14 is otherwise only entity placing, lightning and teleports,
  so footsteps don't swamp it). Create machines in `#exile_core:machine_hum` hum while they turn (press, mixer,
  millstone, crushing wheel, saw, drill, fan, deployer, pump, arm, crafter, the steam engine's shaft; shafts, cogs and
  belts stay quiet); an Oritech machine hums while it reports itself at work. The event is in
  `#minecraft:warden_can_listen`, so in the Deep Dark a running machine draws the Warden. Wool hides a machine as it
  hides any vibration. Code: Exile Core `compat/MachineHum`, from `mixin/compat/create/SmartTickerMixin` and
  `mixin/compat/oritech/OritechHumMixin`; frequency in `data/neoforge/data_maps/game_event/vibration_frequencies.json`.
- **Ores:** the Otherside's gloomslate and sculk-stone ores drop vanilla raw ores and exist only in that dimension, so
  `exile-ores` stays the one Overworld ore table.
- Building blocks (echo and bloom woods, the gloomslate, sculk stone and grime palettes, soundproof glass) are decor
  under rule 6. Wood goes to the carpentry bench and stone to the masonry table, with its matching stone.
- Loot overrides: the five ancient-temple chests and crystallized amber. Vanilla diamond gear, templates and the
  enchanted golden apple become Act 6 materials.

## Overlap checked (the one-mod rule)

| Job | Owner | Settled |
| --- | --- | --- |
| Weapons and armour | Tinkers and Apotheosis | Both mods' gear is cut |
| Diving gear | Create | Salvager set cut |
| Wireless redstone | Create's redstone link | Sculk transmitters cut |
| Bug jars | Supplementaries jar (#314) | Golden Moth Jar merged; moth is jar_catchable |
| Fishing | Tide 2 (#322) | Spinefish and the Otherside angler fish are mobs with fish drops, not a second fishing system. Tide may add them to its catch tables |
| Ocean bosses | the boss ladder | Maze Mother (Act 4 mini) and Cornelia (Act 5) sit beside Mowzie's Naga (3) and the Elder Guardian (5). Cataclysm's ocean bosses left the pack, so nothing is doubled |
| Sculk and the Warden | vanilla, rung 6 | The Otherside is past the Warden, not a second Deep Dark |
| Big dimensions | the Reaches | The Otherside is one small Act 6 dimension |
| Magic | Iron's Spells | Sonorous Staff cut |

## Bestiary

Every Aquamirae and Deeper and Darker mob has a page in Exile Frontier (`data/aquamirae/exile/bestiary/`,
`data/deeperdarker/exile/bestiary/`), with lore and behaviour lines in Frontier's `en_us.json`. Maze Mother, Captain
Cornelia and the Stalker are `boss` pages. The Shipbreaker is a scripted encounter, not a registered entity, so it has a
mechanic row and no page.

## Open

- #347: Exile Tinkers materials and modifiers from the kept drops.
- Style pass: rename and retexture to the style guide, including Heart of the Deep -> Echo Heart. For Aquamirae this
  must happen in our resource pack only (licence above).
- `niveis_tear` and `dead_sea_scroll` have no recipe or tooltip that shows their use. Check them in play.

## 2026-11-29: Alex's Caves Continued (#574) and two holes

Mod: Alex's Caves Continued 1.1.3 (`alexscaves`, LGPL-3.0; CodxLib is already in the pack). Ian approved the plan in
#574. Generator: `tools/progression/generators/depths/gen_alexscaves.py`, called by `gen_depths.py` (one run writes
all three mods). 342 ledger rows cover all 598 ids, plus 43 mobs, 14 structures, the 6 biomes and the mechanics.

### Acts by depth and payout

The six cave biomes follow the terrain, not the act rings (`docs/biomes.md`). As with the Ice Maze, each cave's act
comes from how deep and hard it is and from what it pays out. The loot overrides (26 tables) hold each table to that
act's materials. `alexscaves_biome_generation` keeps its defaults.

| Act | Cave | Mobs (band) | Pays | Boss |
| --- | --- | --- | --- | --- |
| 2 | Primordial Caves | dinosaurs, Trilocaris (12-20) | meat, eggs (husbandry), tough hide, heavy bone, amber, pewen | **Luxtructosaurus**, Act 4 (28-36), woken by an ominous catalyst thrown into a volcano; Atlatitans appear after it |
| 3 | Magnetic Caves | Teletor, Ferrouslime, Notor, Boundroid (20-28) | neodymium, galena iron, scrap metal, telecores | **Magnetron** (mini, 3) |
| 4 | Abyssal Chasm | Deep Ones, deep fish, Mine Guardian (28-36) | pearls, sea glass, mussels, Deep One barter | **Hullbreaker**, Act 5 (36-45): immortal embryo, enigmatic engine |
| 5 | Candy Cavity | Licowitch, Caniac, Gumbeeper... (36-45) | sweets, gelatin, radiant essence, the Conversion Crucible | **Gum Worm** (mini, 5), called by a gobthumper |
| 6 | Forlorn Hollows | Underzealot, Watcher, Vesper, Corrodent (45-55) | guano and fertilizer, occult gems, pure darkness | **Forsaken** (6), made by an Underzealot ritual |
| 8 | Toxic Caves | Nucleeper, Brainiac, Raycat, Gammaroach (65-75) | uranium, sulfur, radon, fissile cores | **Tremorzilla** (8): a legendary tame. Its egg takes a tremorsaurus egg, the Hullbreaker's embryo and the Luxtructosaurus's shard, and a nuke hatches it |

Players find caves with cave tablets (vanilla structure loot, kept). The spelunkery table turns a tablet into a cave
map (Exploration). The Cave Compendium and Codex are hidden and out of loot (rule 4: the Ledger).

### For the bosses family (`docs/bosses/` belongs to another session)

All six have `mob:` rows here with bands. Their loot is custom, Cornelia-style: the boss's own prize, an act
material and coins (Luxtructosaurus: tectonic shard, blaze rods, silver; Hullbreaker: embryo, engine, cobalt, gold;
Forsaken: pure darkness, diamond, gold; Gum Worm: sweet tooth, gold; Magnetron: coins, since it drops its heart of
iron in code). Each needs an epic-and-fair plan. Two ocean bosses now share Act 5 with the Elder Guardian (Cornelia
and the Hullbreaker); the bosses family should check that the verbs don't collide.

### One uranium

Before this mod the pack had one uranium chain: Oritech's ore and raw uranium (`c:ores/uranium`,
`c:raw_materials/uranium` and `c:storage_blocks/raw_uranium` point at Oritech through Almost Unified priority
overrides), ChemLib's ingot, nugget, dust, plate and block, Create's crushed uranium and Tinkers' molten uranium. TFMG
has none, and New Age's thorium is cut. Alex's Caves ships its own tags on those same `c:` tags, so it merges in and
adds no second uranium:
- `alexscaves:uranium` merges into `oritech:raw_uranium`, `uranium_shard` into `chemlib:uranium_nugget`, and
  `block_of_uranium` into `chemlib:uranium_metal_block`.
- Six recipes are off. Shard to raw and raw to shard would dupe through crushing: nine ChemLib nuggets would make a
  raw uranium that crushes to 1.75 ingots. The raw-uranium block pair and ore-to-raw smelting are off too.
- `radrock_uranium_ore` becomes the Toxic Caves' uranium deposit: Act 8, Mining 55, `hook` on the Act 8 mining tier.
- AC's Irradiated effect never lands on a player: each second it would have lasted doses Core's radiation sickness by
  its level, so the pack has one radiation status (`mechanic:alexscaves:irradiated`, built in #2953).
- No `material-roles.md` row changes: uranium stays "fission fuel". Neodymium is new, with its own verb, polarity:
  magnets push or pull up to 27 metal blocks, and the Magnetic Caves' crystals supply it. Nickel keeps "coils and
  motors".

### Changes

- **Config** `pack/config/alexscaves-general.toml`: the nuke breaks no blocks (`nuke_max_block_explosion_resistance =
  0`), and Tremorzilla's beam breaks no blocks either. Drowned never wear the cut diving suit. Cabin maps are not sold
  for emeralds. AC's enchantments stay out of loot. Sugar Rush no longer changes the server tick rate, and the
  Totem of Possession can't take over players.
- **Gear cut** (rule 6, 34 rows): club, spears, primordial, diving, hazmat, gingerbread and darkness armour,
  ortholance, sea staff, conches, gauntlet, resistor shield, seeking and burrowing arrows, dreadbow, desolate dagger,
  frostmint spear, sugar staff, shot gum, raygun, rainbounce boots and the polarity trim. Recipes are off, the gear is
  out of every table, and it is added to `exile_frontier:cut_from_drops`. Each cut row's notes carry the
  Tinkers-modifier idea.
- **One-mod cuts:** the magnetic quarry and smasher (Create's drills do the job), the Sack of Sating (the backpack
  feeding upgrade), the confection oven (a mob army from redstone, rule 5), the polymer plate (replaced by
  `#c:plates/plastic`) and crafted amber monoliths (they respawn animals, rule 5; the generated ones stay).
- **Recipes rewritten:** the nuclear furnace component now takes `exile_core:blast_furnace`. The hazmat block and
  remote detonator take plastic plates. The candy cane hook and gobthumper take a candy cane in place of the cut
  sharpened cane.
- **Kept with a verb:** magnets and the maglev rail (polarity), the tesla bulb, holocoder and projector, the
  submarine and drain, the floater, the Conversion Crucible and biome treats (biome change, Alchemy), the totem
  (Summoning), the beholder (Exploration) and the nuclear furnace (Act 8). The nuclear furnace is a faster smelter for
  blasting recipes only, which rule 1 allows; it burns uranium rods.
- **Foods:** 47 entries in `exile_core/exile/foods/alexscaves.json`, with each cave's dishes at the kitchen (Cooking
  at the act's level). The food family should review the numbers; the accdelight auditor owns the Delight add-on.
- **Furniture:** 58 rows in `furniture/alexscaves.json`: radon lamps (Act 8), cave paintings (Act 2), tesla bulb,
  magnetic light, projector, spelunkery table, idol, beholder, altar, gingerbarrel and torches.

### Holes fixed in the family

- `aquamirae:oxygen_tank` is a lang name with no registered item: it gets a `hide` row.
- Deeper and Darker: the 14 Create crushing recipes for gloomslate and sculk-stone ores no longer output
  `create:experience_nugget`. The two emerald crushing recipes and the four emerald smelting and blasting recipes are
  off. The emerald ores are cut, since their replacement would be coins and coins are never made, and their two ore
  features are `no_op`, so they no longer generate.

### Systema names proposed (for `tools/bestiary/`, another session's)

Trilocaris primordialis, Subterranodon volans, Vallumraptor velox, Grottoceratops speluncae, Relicheirus falcatus,
Tremorsaurus rex, Atlatitan aeternus, Luxtructosaurus ignifer, Teletor magneticus, Ferrogelus magneticus, Notor
volitans, Ferrobotus catenatus, Magnetronus ferrivorus, Myctophum lucernum (lanternfish), Bathypterois tripodis
(tripodfish), Scotoplanes porcellus (sea pig), Bioluminaria gossamera, Minaguardia abyssalis, Bathyanthropus
abyssalis / eques / magus (Deep One, knight, mage), Carinifrangus abyssalis (Hullbreaker), Zingiberanthropus glacitus,
Caniacus saccharinus, Saccharicornis candidus, Caramellum cubicum, Gummicreepus displodens, Gummiursus gelatinus,
Dulcipiscis gelatinus, Glycyrrhiza venefica (Licowitch), Gummivermis colossus, Tenebrolepis gloomi, Vespertilio
umbrarum, Corrodens subterraneus, Zelotes subterraneus, Spectator occultus, Desertor tenebrarum (Forsaken),
Nucleocreeperus fissilis, Felis radians, Blatta gammaradians, Radiobranchus viridis, Encephalomys mutatus,
Tremorzilla atomica.

### Design calls (default applied)

1. **Subterranodon flight at Act 2.** A tamed Subterranodon flies, two acts before any other flight. Default: keep.
2. **Two limestones.** AC's limestone is Primordial terrain beside Create's (Quark's was cut as a duplicate).
   Default: keep it as the cave's palette.
3. **Submarine vs the vehicles family.** Default: keep it as the chasm's own vehicle.
4. **Nuclear furnace.** A faster smelter for blasting recipes beside Exile Core's blast furnace. Default: keep at Act 8.
5. **Candy Cavity at Act 5.** The candy biome sits in the band of the Overworld bosses. Default: Act 5.

### Requests to other families

- materials: no Almost Unified change is needed. Record the AC merges in `materials.md`, and add neodymium (Act 3,
  polarity) to `material-roles.md`.
- gear: put `alexscaves:radrock_uranium_ore` in the Act 8 mining tier tag. Tinkers material and modifier candidates:
  tectonic shard, heavy bone, tough hide, heart of iron, heavyweight, telecore, neodymium, shadow silk, pure darkness,
  corrodent teeth and sweet tooth, with the modifier ideas in the cut rows. Each is ruled, built or declined, in gear.md § "Cut gear ideas
  from the weave pass" (#623).
- late-tech: done (#2953): `alexscaves:irradiated` doses Core's radiation sickness in its stead, one radiation status.
  The hazmat set is cut for Tinkers lead lining.
- food: review `foods/alexscaves.json`. Have candy-block bites read the table (`mechanic:alexscaves:edible_terrain`).
- bosses: plans for the six bosses above. Bestiary pages in Exile Frontier for the 43 mobs.
- fishing: Tide could add lanternfish, tripodfish, radgill and sweetish fish to its cave catch tables (#322).
- nature or fauna: the Gloomoth as `supplementaries:jar_catchable` (bug collecting).
- vehicles: confirm the submarine (design call 3).
- pack: `packwiz refresh` so that `pack/index.toml` lists `config/alexscaves-general.toml`.

### Checks to run in a game (through `tools/game-slot`)

- The biome injection with Tectonic, Terralith and Lithostitched: do all six caves generate?
- A nuke and Tremorzilla's beam break no blocks.
- The nuclear furnace assembles with the pack's blast furnace in the recipe.
- No drowned wear diving gear.
- The Magnetron drops its heart of iron.
- The Gum Worm comes to a gobthumper.
- The boot test runs clean with the new recipe and loot JSON.

## 2026-12-01: weave pass (#1403)

- **The submarine is built in place, not crafted.** `EnigmaticEngineBlockEntity.attemptAssembly` turns an enigmatic
  engine cased in `#alexscaves:submarine_assembly_blocks` (copper blocks) and depth glass into a submarine, and
  abyssal ruins hold wrecks to repair with copper. Nothing makes or drops the `alexscaves:submarine` item (a broken
  submarine drops copper ingots), so the item row is `hide` and the engine's row carries the verb.
- `deeperdarker:dampens_vibrations` is a tooltip's lang key, not an item (`hide`).
- Structures marked as scenery on purpose: the Candy Cavity's soda bottle (a soda source) and the Ice Maze's spiral.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

Nothing merged. What the 17 shared names are:

- **Pearl.** Alex's Caves' pearl (mussels, the abyssal ruins, Deep One barter, the altar; Act 4) and Critters and
  Companions' river pearl (otters open clams; Act 0) share `#exile_core:nacre` and `#c:raw_materials/pearl`. One is a
  trade good and the other an abyssal commodity, and the otter's drop is code, so they stay two; a rename is proposed.
- **Sulfur.** Alex's Caves' sulfur block grows sulfur buds on its faces (`SulfurBlock`, a random tick) and breaks to
  dust; TFMG's is a deposit to crush. Different jobs under one name.
- **Limestone.** Three stones: Create's (the masonry family and a chemistry input), Alex's Caves' (Primordial
  terrain, 10 blocks, about 830 states) and Meadow's (23 blocks). The recorded call keeps the cave's palette.
- **Candy cane.** The Candy Cavity's is a block that generates there and that the Candicorn's and Licowitch's code names; Create
  Confectionery's is the crafted sweet at Act 3. Merging would hand the cavity's ingredient out two acts early.
- **Metal barrel** is a storage container (its own block entity and chest menu) and the waste drum's shell; Chipped's is a look of the vanilla barrel.
  The cinder block, the ice cream blocks, caramel (a drop against a fluid) and the fiddlehead are different things.
- `deeperdarker:linked` is a lang key, not an item.
