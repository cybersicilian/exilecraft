# Fauna family: the wild and hostile mob mods

Pass of 29 Nov 2026. Mods: Alex's Mobs Continued 2.3.0 (`alexsmobs`), Naturalist 2.0.7, Friends&Foes 5.0.5,
Ender Zoology 21.1.4, Enderman Overhaul 2.0.3, Creeper Overhaul 4.0.6, Variants&Ventures 1.0.30, with CodxLib and
Resourceful Config. Ledger: `ledger/fauna.csv`. Every one of the seven mods' 671 item and block ids has a row
(`build.py --coverage fauna`: none missing).

## One source

`tools/progression/generators/fauna/fauna_table.py` holds every call; `gen_fauna.py --index DIR` writes the ledger
and every file below from it, and `--check` reports anything stale. DIR is a content index of the seven jars
(`tools/progression/index_jars.py`). The scientific names are not in the table: they are the Systema's
(`tools/bestiary/species.csv`), and the generator refuses to run if a mob has none.

## How each system takes the mobs

| System | What the fauna family adds | Where |
| --- | --- | --- |
| Bestiary | A page per mob (196): act, level, habitat, drops, weaknesses and resistances. Weaknesses come from the Systema: undead (Necrota) take fire, bony genera blunt; ender (Vacua) take blades and resist ranged; Nether (Inferna) take cold and resist fire; creepers (Plantae) and walking fungi (Fungi) take fire; machines and golems (Machinae) take blunt and resist blades; fae (Fae) take blades, for cold iron; dragons (Draconia) take cold and resist fire; insects, spiders and crustaceans blunt; reptiles cold; birds ranged; fish lightning. A cold epithet (glacialis, nivalis...) adds fire weakness and cold resistance, a hot one (deserti, ignifluus...) the reverse; a Nether habitat adds fire resistance | `mods/exile-core/.../data/<ns>/exile/bestiary/` |
| Progression ledger | Every mob a `mob:` row with its act and level band; every item a call | `ledger/fauna.csv` |
| Gear rule | 40 cut rows: the mods' weapons, armour and tools, plus the dimensional carver (travel rules), animal dictionary (one bestiary), transmutation table, capture net, knapsack and three pearls. 29 recipes are switched off and the cut items leave 12 loot tables | `datapacks/exile-progression/data/<ns>/{recipe,loot_table}/` |
| Tinkers | Five cut gear verbs become alternative inputs to Tinkers' own modifiers: crocodile scutes for Turtle Shell, spiked scutes for Thorns, rocky shells for Knockback Resistance, froststalker horns for Frost Walker, and lost tentacles for Grapple (replacing the squid grapple) | `datapacks/.../tconstruct/recipe/tools/modifiers/fauna/` |
| Food and calories | 46 foods with calories and nutrients, scaled to vanilla's rows (raw meat and fish carry food poisoning) | `exile_core/exile/foods/{naturalist,alexsmobs,enderzoology}.json` |
| Hides and Tailoring | Naturalist's hide and fur, Alex's kangaroo hide, bison fur and bear hair join `exile_core:hides` | `datapacks/.../exile_core/tags/item/hides.json` |
| Alchemy | Real drops in front of the roster's vanilla placeholders: scorpion poison gland (scorpion venom), Naturalist fat (polar bear fat), elastic tendon (deer sinew), five wild meats (raw meat) | `exile_core/exile/alchemy_ingredients/roster.json` |
| Jars and cages | 50 critters added to the Bug Collector's Bible's table, so Supplementaries jars and cages take them: 12 in jars, 25 in cages, 13 as young in cages. Naturalist's capture net is cut and its 14 net-only critter items hidden: one catching verb | `tools/guides/critters.json`, then `gen_bug_bible.py` |
| Spawns | Ten duplicate animals have one spawn: `neoforge:remove_spawns` (which runs after every add) takes out Naturalist's blobfish, catfish, elephant, komodo dragon and rhino (Alex's are richer), Alex's tiger (Naturalist's has four coats), and Naturalist's butterfly, caterpillar, rat and crab (Bok's butterflies, the settlement rat and Friends&Foes' crab cover them) | `datapacks/.../naturalist/neoforge/biome_modifier/exile_fauna_dedupe.json` |
| Enchantments | Ender Zoology's and Alex's eight enchantments are on no table, trade or loot, because the vanilla family's enchantment tags replace every jar's lists | rows only |

## Calls left to Ian (DESIGN-CALLS, issue #426)

- **Cosmetic hats** (decided 2026-11-29, Ian): the fedora, sombrero, novelty hat, frontiersman's cap, kimono, antler
  headdress, the three Enderman Overhaul hoods and the Wildfire's crown are **vanity only**. They are in
  `#exile_core:vanity_only` (written by `gen_fauna.py` from the `VANITY` rows): putting one on as armour moves it to
  its vanity slot, where it is drawn over the armour and gives nothing. A hood worn for looks does not calm endermen;
  a carved pumpkin still does. The vanity slots and banner cloaks are Exile Core's (`vanity/`, README "Vanity").
- **Locators** (echolocator, endolocator, strange fish finder): kept for now. They overlap the Exploration skill's
  job of finding places.
- **Totems** of freezing and illusion: kept as the Iceologer's and Illusioner's drops (one verb each, a cousin of
  the totem of undying).
- **Bosses** (decided 2026-11-29, Ian): the Void Worm and the Wildfire stay as mid-bosses (`MIDBOSSES` in the table:
  ledger kind `miniboss`, no core and no ladder rung). The Wildfire keeps its crown fragments, and the crown they make
  is a vanity trophy.
- **Which duplicate stays:** the dedupe list above is a default; swapping one is a one-line change in the table.

## Gotchas

- `build.py --index` expands every family's globs against the index it is given. Run against an index of only these
  seven jars, it rewrites every other family's `exile/progression/<family>.json`, the hidden tag, `cuts.md` and
  `coverage.md` from almost nothing. Without the full content index, run it with `--check` only after a backup, or
  merge just the `fauna` rows (what this pass did). The clean way: build twice in a scratch copy, once with the
  committed `fauna.csv` and once with the new one, and apply only the difference.
- `gen_fauna.py` removes recipe and loot files it wrote before but no longer calls for, using its own manifest
  `written.txt`. Other sessions write into the same mod folders (the leather pass's hide recipes), so it never sweeps
  a folder.
- Lore and behaviour lines (#426): `hostile_book.py` holds them for the seven mods' 149 pages, as `book.py` does for wave 1.
  `book_lines.py` writes both tables onto the pages that exist and into Core's `en_us.json`, touching nothing else, so it
  runs without the content index (`--check` to verify). `gen_fauna.py` points its pages at the keys, so a rerun keeps
  them. Seven Naturalist pages (duck, turkey, dragonfly, crab, butterfly, caterpillar, rat) still have no lines: they
  are the species the two fauna generators disagree on (switched off, or owned by another mod), left for that decision.
- Hides are tanned on the drying rack (2026-11-29): Naturalist's hide and Alex's kangaroo hide are in
  `#exile_core:raw_hides`, their leather shortcuts (smelting, the 2x2) are cut, and any mob's leather drop becomes
  `exile_core:raw_hide`. Tailoring's Tanning Pits (leather grades) are still to come. The two recipe-cut rows are
  hand-added to `fauna.csv`; `gen_fauna.py` must carry them (#484).
- Mob spawns were not checked in a world: the dedupe relies on the remove phase running after the mods' own adds.

## Wave 1 (PR #346): Fauna family: Naturalist, Critters and Companions, Hybrid Birds

> Merged into the fauna pass above on the integration branch (2026-11-29). The two passes were made independently: where both wrote a ledger row for the same id, the fauna pass's row was kept; this wave's rows for Critters and Companions, Hybrid Birds and Hybrid API, and its Naturalist rows the pass lacked, were added. Its generator (`generators/fauna/gen.py`, `species.py`) and the pass's (`gen_fauna.py`, `fauna_table.py`) still both exist and must become one before either is rerun, or a rerun drops the other's rows.

Added 29 Nov 2026 (Ian: "More passive mobs, please, to really flesh out the content"). Ledger: `ledger/fauna.csv`, written
by `tools/progression/generators/fauna/gen.py` from `species.py`. Edit `species.py` and rerun the generator. Don't edit
the CSV by hand, because the generator overwrites it.

The generator's other inputs:
- `spawns.json`: where each species really spawns and whether it has a loot table. `spawns.py` reads these from the
  mods' own data: Naturalist's `has_<mob>` biome tags, Hybrid Birds' biome modifiers, and the pack's Critters and
  Companions spawn config. Rerun it after a boot-test install whenever one of the mods is updated, then rerun `gen.py`.
- `book.py`: each page's lore and behaviour lines. They go into Exile Core's `en_us.json` as
  `exile_core.bestiary.<namespace>.<path>.lore` and `.behaviour`. A behaviour line must say only what the mod does.
  `gen.py` stops if a species that spawns has no habitat or no lines.

### Why these three

The What's in the pack tab named Naturalist, Critters and Companions, Friends & Foes and Alex's Mobs for passive animals.
The inspiration wave (`docs/inspiration/2026-11-29-games-and-mods.md`) confirmed Naturalist as the lead pick.
- **Naturalist** (48 entities, no dependencies) is the backbone. It covers most of the Flora, fauna and food tab's wild
  species: red deer, boar, bears, scorpions, catfish, clams, whale blubber and fur. It also adds savanna herds, big
  cats, a mammoth, songbirds and fireflies.
- **Critters and Companions** adds small animals and companions that Naturalist lacks: otter, ferret, red panda,
  koi, jumping spider (its silk gives the design's spider-silk bowstrings), and tameable beetles and bugs.
- **Hybrid Birds** adds poultry as livestock (goose, guinea fowl, rooster, and a turkey you fatten) and the coast's
  birds.
- Not taken now: Alex's Mobs (no 1.21.1 build) and Friends & Foes (it has a 1.21.1 build, 5.0.5, but half of it is
  hostile, including a boss and two illagers that would need places on the boss ladder). Let's Do Meadow (the design's
  water buffalo and dairy) and Spawn (seal, tuna, sea cow) are left for a second wave. Their overlaps are listed on the
  issue. Ocean life and fishing (Hybrid Aquatic, Aquaculture) are the Ocean layer's work.

### One animal, one mod

| Animal | Kept | Switched off | How |
| --- | --- | --- | --- |
| Duck | Duckling (white and mallard ducks in rivers; Ian, 2026-11-29, #614) | Naturalist, Hybrid Birds | Hybrid Birds' by `duckling/neoforge/biome_modifier/one_duck.json`; its and Naturalist's duck meat and eggs merge into Duckling's, and the turducken takes Duckling's duck |
| Turkey | Hybrid Birds (its goose lays eggs, its turkey fattens, and the turducken) | Naturalist | Naturalist's own `blacklist/blacklist_<mob>` biome tags take `#minecraft:is_overworld` |
| Dragonfly | Critters and Companions (its wings tame the jumping spider; it wears armour) | Naturalist | as above. This loses Naturalist's froglass, which only its dragonfly drops |
| Crab | Quark (already ledgered) | Naturalist | as above |
| Rat | Exile Legends (the vermin `VerminSpawner` sends to food stores) | Naturalist | as above, with its caught rat |
| Butterfly, caterpillar | Bok's Banging Butterflies (#314: species, life cycle, bottles, the lepidopterist) | Naturalist | as above. Its caterpillar only hatches from its butterfly, so both go, with the caught items and the chrysalis (hidden) |
| Snail | Naturalist (shell block, snail eggs) | Critters and Companions | its YACL spawn config (`pack/config/`, from the boot test) |
| Cooked egg | Hybrid Birds (`hybrid_birds:eggs` now takes `#c:eggs`) | Naturalist's three egg recipes | `neoforge:false` recipe overrides |

### Cut or held for a hook

- Naturalist's knapsack is cut: Sophisticated Backpacks is the one backpack (#95).
- The spectral arrow made from glow goop is cut: it is a second recipe for one output.
- Critters and Companions' ender pearl made from a river pearl is cut: it would skip the End's gate.
- Hide still smelts to leather. When tanning lands it becomes the input to the tanning step (`hook`, #21).
- The grappling hook should get its range from Agility (#19), and the pearl necklaces belong in the Curios accessory
  group (#143). The gear family has both calls.
- Dragonfly armour is pet armour. Its tier follows the ingot's act.

### What feeds what

- Meals: 36 food rows in `mods/exile-core/.../exile/foods/{naturalist,hybrid_birds,crittersandcompanions}.json`. These
  are starting values beside vanilla's meats, to tune in playtests.
- Tinkers: the eight hoofed animals (deer, boar, zebra, giraffe, rhino, hippo, elephant, mammoth) drop rawhide strips
  (`#exile_tinkers:drops_rawhide`). Antler, tooth, fur and scorpion glands are ingredients waiting for the gear
  family's materials and modifiers.
- Legends: the hoofed animals plus capybara and ostrich join `#exile_legends:herd_animals`, so hunting them out draws
  wolves.
- Bestiary: one page per species that spawns (66), in `mods/exile-core/src/main/resources/data/<ns>/exile/bestiary/`.
  Each page has kind, act, habitat, lore and behaviour, and drops where the mod has a loot table. Twelve species
  have no loot table, so their pages list no drops: the starfish and eleven of Critters and Companions' animals.
- Jars and cages: every small species is a row in `tools/guides/critters.json`. That is the one critter table, so
  the capture tags and the Bug Collector's Bible agree. The fauna wave adds 38 rows: insects in jars; small animals
  and poultry in cages; and the young of deer, boar, capybara, zebra, ostrich, turkey, peacock and swan in baby
  cages.
- Food: there is no row for Naturalist's `cooked_fish_fillet`. 2.0.7 has a name for it but registers no item.

### Open (#339)

Boot: run 15 in `pack/BOOT-TEST.md`. Every species summons and ticks; nothing has been checked in a client yet. The
butterfly switch-off came after that run, when Bok's landed on main.

- Each species needs its row in the design document's fauna table (climate band, alleles) and wild-population rules
  (#21).
- Art: retexture to the pack look through Entity Texture Features (the inspiration wave), or leave them as they are.
- Second wave: water buffalo, seal, yak and elk, bison.

## Wave 3: Spawn and Species

Spawn 4.0.8 (`spawn`, 27 mobs) and Species 4.1 (`species`, 20 mobs) join the table the same way as the seven before
them. Their calls live in `tools/progression/generators/fauna/fauna_wave3.py` (same shapes as `fauna_table.py`, which
merges it), and their bestiary lines in `fauna_wave3_book.py` (which `hostile_book.py` merges). Coverage: every
Spawn id (315) and Species id (133) has a ledger row.

### One animal, one mod

`neoforge:remove_spawns` (`data/naturalist/neoforge/biome_modifier/exile_fauna_dedupe.json`) now also removes:

| Removed | Kept | Why |
| --- | --- | --- |
| `naturalist:anglerfish` | `spawn:angler_fish` | Lure, glowing-gift blessing, deflates on land |
| `naturalist:clam` | `spawn:clam` | Shell fragments, patterns, chowder |
| `naturalist:ant` | `spawn:ant` | Anthills, ant mounds, pupae, decomposing |
| `naturalist:snail` | `spawn:snail` | Shell, mucus, eggs, escargot |
| `alexsmobs:seal` | `spawn:seal` | Rides for fish; cold islands |
| `spawn:coastal_crab` | `friendsandfoes:crab` | F&F's claw is the pack's reach item |

The removed Naturalist items that dropped only from those mobs are hidden: anglerfish (raw, cooked, bucket), clam
meat (raw, cooked), snail shell and eggs. Their food rows stay in `foods/naturalist.json` (harmless). Spawn's crab
items (claw and claw-powered variants are cut; the bucket and crab boil are hidden). Spawn's islands place mobs with
their own `spawn:island_mob_spawns` features, which `remove_spawns` can't reach, so the three island feature files are
overridden without the crab (`OVERRIDES`, `mechanic:spawn:island_crab_spawns`). Ant and snail jar rows moved to
Spawn's ids in `tools/guides/critters.json`, keeping their gilding.

### Cut, hidden or changed

- Gear rule: `spawn:blue_footed_boots`, `species:crankbow`, `species:harpoon`, `species:ricoshield` and
  `species:spectralibur` are cut (recipes off, out of loot). Two Tinkers modifiers take the verbs back cleanly:
  `reflecting_kinetic_core` (kinetic core, broken links, kinetic core: shields) and `grapple_coil` (coil, chain, coil:
  fishing rods), in `data/tconstruct/recipe/tools/modifiers/fauna/`. Crankbow's quick charge is Tinkers' own.
- One catching verb: the casting net is cut (Supplementaries jars and cages, and buckets, stay). Buckets for fish
  stay.
- Infinite and travel rules: the Youth Potion and the unused Species items (totem of dying, gem apples, advanced
  potion, tide monk) are hidden or gated; limpet ore shells are switched off (`mechanic:species:limpet_ores`, 17
  files under `species/gameplay/limpet_ores/` pointing at a missing mod, which Species skips), so limpets keep plain
  shells. Unstable heliostone drops only itself (its loot gave raw ores and diamonds every eruption).
- Loot: in Spawn and Species chests and dig sites, emeralds become copper coins and XP bottles and vanilla shovels
  leave (`LOOT_SWAP`, 13 tables).
- Single recipes off (`RECIPE_CUTS`): second routes to TNT, slime balls, rotten flesh, bone meal, arrows, chain,
  leather and wool, and the hummingbird feeder.
- Octoduct: its dispenser (cut by the vanilla family) becomes Create's deployer (`recipe:spawn:octoduct`).

### What feeds what

- Food: 27 Spawn rows and 3 Species rows in `foods/{spawn,species}.json`, scaled beside vanilla's fish and meat;
  raw fish and meat carry food poisoning (dodo 0.3).
- Alchemy: `spawn:mucus` heads the eel slime slot and `spawn:shell_fragments` the quicklime slot.
- Jars and cages: 7 jar critters, 5 cage critters, 6 baby-cage critters.
- Bestiary: 47 pages (`mods/exile-core/.../data/{spawn,species}/exile/bestiary/`) with lore and behaviour; Systema
  names for all 27 Spawn mobs and `species:fracture` (Species' rows were already there). Dedupe partners share
  binomials (the seal is *Phoca vitulina* in both).
- Acts: beach, field and forest critters 0; islands and tide pools 2; open and deep ocean 3; the dig-site animals,
  hangers and stackaticks 1; ghoul, wicked and bewereager 2; droul, quake, spectre, mammutilation, firekeeper, spider
  crab and barbed 3; wraptor 5 (warped forest).
- Decor stays: Spawn's woods (date), reefstone, coral and heliostone sets, Species' lights and chaindeliers. Every
  Compat completes the wood sets; Chipped is the decor-variant mod.

### Gotchas

- `gen_fauna.py --check` still reports the 42 stale files it did before wave 3 (wave 1's `gen.py` rows and pages are
  not in its table). Wave 3 was generated into a scratch copy and only its additions applied; don't run it blind.
- Mobs and loot have not been checked in a client.
