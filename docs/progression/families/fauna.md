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
| Bestiary | A page per mob (196): act, level, habitat, drops, weaknesses and resistances. Weaknesses come from the Systema: undead (Necrota) take fire, bony genera blunt; ender (Vacua) take blades and resist ranged; Nether (Inferna) take cold and resist fire; creepers (Plantae) and walking fungi (Fungi) take fire; golems (Machinae) take blunt and resist blades; clockwork and engines (Automata) take lightning and resist blades on pages written from now on (the built engines keep the weaknesses their fights were designed with); fae (Fae) take blades, for cold iron; dragons (Draconia) take cold and resist fire; insects, spiders and crustaceans blunt; reptiles cold; birds ranged; fish lightning. A cold epithet (glacialis, nivalis...) adds fire weakness and cold resistance, a hot one (deserti, ignifluus...) the reverse; a Nether habitat adds fire resistance | `mods/exile-core/.../data/<ns>/exile/bestiary/` |
| Progression ledger | Every mob a `mob:` row with its act and level band; every item a call | `ledger/fauna.csv` |
| Gear rule | 40 cut rows: the mods' weapons, armour and tools, plus the dimensional carver (travel rules), animal dictionary (one bestiary), transmutation table, capture net, knapsack and three pearls. 29 recipes are switched off and the cut items leave 12 loot tables | `datapacks/exile-progression/data/<ns>/{recipe,loot_table}/` |
| Tinkers | Five cut gear verbs become alternative inputs to Tinkers' own modifiers: crocodile scutes for Turtle Shell, spiked scutes for Thorns, rocky shells for Knockback Resistance, froststalker horns for Frost Walker, and lost tentacles for Grapple (replacing the squid grapple) | `datapacks/.../tconstruct/recipe/tools/modifiers/fauna/` |
| Food and calories | 46 foods with calories and nutrients, scaled to vanilla's rows (raw meat and fish carry food poisoning) | `exile_core/exile/foods/{naturalist,alexsmobs,enderzoology}.json` |
| Hides and Tailoring | Naturalist's hide and fur, Alex's kangaroo hide, bison fur and bear hair join `exile_core:hides` | `datapacks/.../exile_core/tags/item/hides.json` |
| Alchemy | Real drops in front of the roster's vanilla placeholders: scorpion poison gland (scorpion venom), Naturalist fat (polar bear fat), elastic tendon (deer sinew), five wild meats (raw meat) | `exile_core/exile/alchemy_ingredients/roster.json` |
| Jars and cages | 50 critters added to the Bug Collector's Bible's table, so Supplementaries jars and cages take them: 12 in jars, 25 in cages, 13 as young in cages. Naturalist's capture net is cut and its 14 net-only critter items hidden: one catching verb | `tools/guides/critters.json`, then `gen_bug_bible.py` |
| Spawns | Ten duplicate animals have one spawn: `neoforge:remove_spawns` (which runs after every add) takes out Naturalist's blobfish, catfish, elephant, komodo dragon and rhino (Alex's are richer), Alex's tiger (Naturalist's has four coats), and Naturalist's butterfly, caterpillar, rat and crab (Bok's butterflies, the settlement rat and Friends&Foes' crab cover them) | `datapacks/.../naturalist/neoforge/biome_modifier/exile_fauna_dedupe.json` |
| Enchantments | Ender Zoology's and Alex's eight enchantments are on no table, trade or loot, because the vanilla family's enchantment tags replace every jar's lists | rows only |

## Calls and checks (DESIGN-CALLS fauna, issue #426)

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
- **Froglights and scutes (#1481, design-calls-vanilla-systems item 4):** any frog in `#exile_wilderness:frogs`
  (vanilla's and the tree frog) that eats a small slime or a magma cube leaves the froglight of its climate:
  warm pearlescent, cold verdant, temperate ochre (`exile_wilderness` frog_variant tags `warm`, `cold`,
  `temperate`; loot modifiers `froglight_from_slime`, `froglight_from_magma_cube`). Slimes make it an Act 1 light.
  The armadillo scute's one role is the wolf armor's plates (armour for a pet; the armour's row is the gear
  family's). Brushing a grown armadillo trains Husbandry and Farming (`exile_core:brush`, `event/SkillActs`).
- **Which duplicate stays:** the dedupe list above is a default; swapping one is a one-line change in the table.
- **Hunt trophies (#299):** nothing per species. Core's `HuntBanners` makes every species' banner from its spawn
  egg's colours, so all 196 pages' mobs have one.
- **Client and spawn check** (vanity slots, a worn cloak, mobs in their biomes, the dedupe in a real world, ETF
  retextures): on the 0.2.0 playtest checklist (#672) and the consolidated boot (#632).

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
  them. The seven switched-off Naturalist pages (duck, turkey, dragonfly, crab, butterfly, caterpillar, rat) are kept
  for spawn eggs and kin; their lines say which mod's animal is the pack's one (2026-11-29, #426), and a world that
  cannot spawn them hides them (#710).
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
| Turkey | Hybrid Birds (its goose lays eggs, its turkey fattens, and the turducken); Autumnity's placed roast turkey is the dish (Ian, 2026-11-29, #657) | Naturalist, WilderNature | Naturalist's own `blacklist/blacklist_<mob>` biome tags take `#minecraft:is_overworld`; WilderNature's by `wildernature/neoforge/biome_modifier/one_turkey.json` |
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

### Settled (#339, 2026-11-29)

- **Design rows:** every kept species has its row (climate band, what it gives, alleles for the bred poultry) and the
  wild-population rules are written, in the encyclopedia's Flora, fauna and food tab
  (`tools/encyclopedia/src/flora-fauna-and-food.md`, "The wild-animal mods, species by species").
- **Gear calls:** antler is Tinkers' bone material (`#tconstruct:bones`); a tooth is 4 points of Sharpness beside
  quartz (`tconstruct/recipe/tools/modifiers/fauna/sharpness_tooth.json`); a scorpion gland melts to 500 mB of
  venom, so venombone carries the poison; fur stays a Tailoring hide (`#exile_core:hides`); the tortoise drops
  vanilla's turtle scute, already the Turtle Shell input. Pearl necklaces are Curios necklaces and Exile Tinkers'
  accessory category takes them (#143). The grappling hook's range from Agility waits on its own issue.
- **Second wave, defaulted lean (one animal per niche):** Meadow's stock came in with the Let's Do fit (#582), and
  Spawn is fauna wave 3's (#644); Friends & Foes is in the hostile pass. Environmental is not taken: its deer and duck
  double animals the pack has, and its yak and reindeer fill the cold-grazer niche the mammoth and Alex's moose
  already hold (DESIGN-CALLS fauna 5).
- **Checks:** the client play check is on the 0.2.0 playtest checklist (#672); Core's food-row and bestiary load
  check is on the consolidated boot (#632). Boot test deferred to #632.
- Art (Entity Texture Features retextures) stays with the playtest.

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
  potion, tide monk) are hidden or gated; limpet ore shells are switched off for good (`mechanic:species:limpet_ores`,
  all 18 files under `species/gameplay/limpet_ores/`, Alex's Caves uranium included, point at a missing mod, which
  Species skips), so limpets keep plain shells. Act 7's renewable ores are Mystical Agriculture's crops (#644). Unstable heliostone drops only itself (its loot gave raw ores and diamonds every eruption).
- Loot: in every fauna mod's own tables (mob drops, gameplay tables, rewards; wave 1's mods too since #644), emeralds
  become copper coins at ten to the emerald and XP bottles and vanilla gear leave (`LOOT_SWAP`). Chest, archaeology and
  pot tables belong to `tools/progression/structure_loot.py`: `gen_fauna.py` neither writes nor prunes a table that
  carries its mark.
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

### Wave 3 leftovers, settled (#644)

- Spectralibur Chamber: still hands over the cut sword (rule 9) until gear's summoning modifier exists (#623); the Core
  hook that swaps the reward lands with it.
- Limpet ores: off for good (DESIGN-CALLS fauna 1).
- Older mods' loot: wave 1's namespaces joined `LOOT_SWAP_NAMESPACES` (iceologer, illusioner, cave creeper and cave and
  desert endermen pay coins; the rascal's reward and the seal's junk lose vanilla gear). Their structure chests were
  already `structure_loot.py`'s.
- The Fracture: a page (above).
- Spawn's islands and Ant Gardens: Blueprint is on main (`pack/mods/blueprint.pw.toml`); the look on the Lens tour is on
  the playtest checklist (#672).

### Gotchas

- `gen_fauna.py --check` still reports stale files: wave 1's `gen.py` rows and Naturalist pages, Species' hand rows in
  `fauna.csv` and two food files are not in its table (#515). Run it, then keep only the files your change meant to touch
  (#644 did so); don't commit a whole run blind.
- Mobs and loot have not been checked in a client.

## Species and Animal Feeding Trough (weave pass, 2026-11-29)

Ian added both on 2026-11-29 (`docs/decisions.md`; #578 for Species' gear). Ledger: 120 Species rows and the trough mechanic (the block is in food),
hand-added to `ledger/fauna.csv` (neither generator knows them yet: `gen_fauna.py` must carry them, as with #484).
`build.py --coverage fauna`: none of the 133 Species ids or the trough left uncovered. No Species animal duplicates one
another mod owns (the Mammutilation is an undead remnant, not Naturalist's mammoth), so no spawn is removed.

| System | What changes | Where |
| Acts and bands | 21 mobs on the family's habitat ladder: forests, rivers and beaches Act 0; caves, taiga, badlands, swamp and the dig-site hatchlings Act 1; snow, the cruncher and the tougher night mobs (droul, quake, spectre, fracture) Act 2; the wraptor Act 5 with the other Nether mobs. Band = act x 10 | `mob:species:*` rows |
| Gear (rule 6) | Crankbow, Ricoshield and Harpoon cut (Tinkers crossbow, traveller's shield, javelin); their 4 enchantments go nowhere. Spectralibur is a `hook` until the gear family has a summoning modifier (rule 9). Cranktrap (a placed trap), Deflector Dummy, Smoke Bomb, Wicked Swapper and the Wicked Mask (a disguise, no armour) stay | `species/recipe/{crankbow,ricoshield,harpoon}.json` off |
| Recipes | Iron and redstone by tag in the cranktrap and Birtday Cake; arrows from a werefang cut (Tinkers arrows); leather smelted from frozen meat cut (the drying rack tans) | `species/recipe/` |
| Loot | Libra chest: no XP bottles, a plain book instead of a Scattershot book. Dig site rare finds: no raw gold (Act 2 in an Act 1 site). Wraptor coop kept (gold, netherite scrap, wither skull are Act 4-5) | `species/loot_table/` |
| Rockhounding | Limpets keep plain shells: every ore entry is off (finite early, rule 5; #644 ruled the shells stay off, since Act 7's renewable ores are Mystical Agriculture's) | `species/gameplay/limpet_ores/` |
| Food | Ghoul tongue (never eat, like rotten flesh), cracked wraptor egg, Birtday Cake slice, monster meal. Birt eggs are already `#c:eggs` | `exile_core/exile/foods/species.json` |
| Furniture | Birt dwelling and potted trooper (decor), hopelight, speclight, chaindelier and wicked candle (lamps), ghoul, bewereager and quake heads (trophies), the four fossil mounts (museum trophies, value 5) | `exile_core/exile/furniture/species.json` |
| Husbandry | The Feeding Trough is the one trough (Quark's is cut): a wooden frame, peg, four slabs, chute and two iron ingots at the carpentry bench, Husbandry 10, Act 1. Animals eat from it and breed while a player is near; Core's population caps (#21) are its bound | ledger rows |

The fauna holes `check_holes.py` reported are closed: dropbear-claw flint and steel, barnacle trident, Naturalist's
duck cooking, cake and pumpkin pie, and snail-slime slime balls are off; the chorus on a stick takes any
`#c:tools/fishing_rod` (as the carrot on a stick does) and the frontiersman's cap is sewn on `#c:leathers`.

Not done here (requests in the pass report): bestiary pages (done since: the Fracture, *Fractor discophagus*, has a page
with habitat `minecraft:overworld`, since it breaks out with a 1-in-100,000 chance where a block is broken or a portal
lights, #644); jars and cages rows (`tools/guides/critters.json`); Alchemy reagents; frozen meat into `#exile_core:raw_hides`;
the bewereager head in `#neoforge:heads`; the station assignments; Tinkers inputs (werefang for Quick Charge, kinetic
core for Reflecting).

Design calls (defaults applied): the trough stays though Quark's was cut as a free farm; limpets keep plain shells
(#644); tamed wolves still turn into bewereagers at full moon (`tamedWolvesTransform`, the mod's default); the Wicked Mask
stays as a disguise; Spectralibur stays as the chamber's prize until its modifier exists.

## Purpose audit, 1 Dec 2026 (#1403)

Every flagged fauna item and mob has a call (`check_purpose.py`; the uses below were read in the mods' jars).

- **Verbs written:** ancient dart (a tamed capuchin throws it), mungal spores
  (a Mungus sheds them and breeds on them), the potted flutter (its bucket), Spawn's dodo translator and bottle of
  flies; the leaf insect, ant, hamster, iguana, marine iguana, seal, snail, sunfish and treeper (jarred or caged,
  tamed, bred, ridden or bucketed: each row says which); the octopolis.
- **Hidden:** `alexsmobs:halo` (a render prop), `alexsmobs:insulated_with_fur` (a tooltip's lang key) and
  `alexsmobs:warped_mixture`: Alex's Mobs 2.3.0 ships no recipe for it. The Warped Mosco is still reached, because a
  crimson mosquito that feeds on a Mungus turns into one.
- **Cut:** the komodo spit bottle and the poisonous essence. Both exist only for brews Alex's Mobs registers on the
  brewing stand, which the pack cuts for the alchemy bench. The bottle's recipe is off in
  `recipe_rules/weave_living.json`.
- **Loot:** the barracuda dropped nothing and has no other job, so it gives fish meal as bone meal
  (`spawn/loot_table/entities/barracuda.json`). Naturalist's clam (a duplicate that never spawns) gave the hidden
  `naturalist:clam_meat`; its table now gives `spawn:clam` (`naturalist/loot_table/entities/clam.json`).

## Pillars pass (2026-12-01, #1403)

- **Grappling hook:** kept, with its verb (thrown, it sticks, holds you on its line and pulls you in on a second
  use). ParCool's hook (gear) is the same job with a fuller swing behind Agility 60; Core is wired to both, so which
  stays is a call for Ian (gear's notes have the facts).
- **Same name, different thing:** Species' ichor is the youth potion's base, bottled from the Mammutilation; Tinkers'
  ichor is a slime.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

`consolidate.py`'s list for fauna: 46 shared names or tags and one dead end. Same thing twice, now one:

- **Catfish and blobfish.** Naturalist's two mobs lost their spawns to Alex's on 29 Nov (#426), but their raw catfish,
  cooked catfish, blobfish and two buckets stayed `keep` with no source. They are `merge` rows onto Alex's. The cooked
  catfish recipes are off; the cooked blobfish stays and is cooked from Alex's blobfish (overrides in
  `data/naturalist/recipe`, since a cooking recipe's ingredient cannot be re-pointed by a swap, #1624); the two mobs'
  tables give Alex's fish if one comes from a spawn egg.
- **Silk.** Critters and Companions' silk is Bok's Butterflies' (nature's row; the earlier call shared a `c:silk` tag
  no recipe read). The jumping spider and the silk cocoon drop it, the grappling hook and silk lead take it, and the
  1-to-2 string recipe is off. Lost: the hook's anvil repair with silk, which names the old id in code.
- **Clam chowder.** Spawn's is Crabber's Delight's. Spawn's pot recipe stays and gives Crabber's chowder from a cooked
  clam, onion, potato and milk, so the pack's clam animal still makes it; its two grid recipes are off.
- **Fish bones.** Alex's are Tide's fish bone (as Crabber's became on 29 Nov): the skelewag drops it, the pupfish
  locator takes it, the bone meal recipe is off.
- **Bronze.** Mobs of Mythology's ingot and block are `merge` rows onto Alloyed's (Almost Unified already unified
  them; the rows said `keep`). The automaton's table and the two block tables name Alloyed's outright, the cut bronze
  block (uncraftable once its only input was unified) merges into Alloyed's cut bronze, and the gear's recipe takes
  `#c:ingots/bronze`. `bronze_block_cut` is a stray item model, not an item: `hide`.
- **Fish oil.** Alex's is Wilder Nature's (#1650): the bald eagle takes Wilder Nature's oil
  (`alexsmobs/tags/item/bald_eagle_tameables.json`), and the bottle-and-four-blobfish recipe is off, since Wilder
  Nature's two-fish press already takes blobfish (`#minecraft:fishes`).
- **Bananas feed the apes.** `#alexsmobs:bananas` held only Alex's banana; Fish of Thieves' and Oritech's are in it.

Not merged, with the reason: Alex's banana (the leaf drop and the gorilla's foraging name it in code); the river
pearl beside Alex's Caves' pearl (Act 0 trade good against Act 4 abyssal goods; the otter's drop is code); the two
sombreros (Core's vanity tag is built on Alex's, Simple Hats' comes from its bags in code); the maracas (each plays
with its own mob); Spawn's sunflower, a crop that turns with the sun, beside vanilla's and Blooming Nature's.
The dead end, the automaton gear, already had its verb (`AutomatonEntity` names it with taming and healing).
The shared names that are different things, and the choices left for Ian, are in the pass's report.

## Sunflower and banana, 1 Dec 2026 (#1403, Ian's cards)

Two of those choices came back by card; they supersede the banana and sunflower lines above.

- **Spawn's sunflower is the seed crop** ("Vanilla's, Spawn's as a crop"). Spawn replaced vanilla's sunflower patch
  with its own in every biome that lists it: the biome modifier `spawn:replace_sunflowers` (type
  `spawn:replace_feature`), on while its config `vanilla_changes.sunflower_replacement` is true, the default; the pack
  ships no `spawn-server.toml`. The data pack switches the modifier off at its own id
  (`data/spawn/neoforge/biome_modifier/replace_sunflowers.json`, `neoforge:none`), so sunflower plains grow vanilla's
  sunflower (Blooming Nature's side is in letsdo.md) and nothing places Spawn's. It stays, with rows of its own:
  `spawn:sunflower` (verb: grow; it turns with the sun and sets seeds each morning, picked by hand) and
  `spawn:sunflower_seeds` (verb: plant). The first seeds come from Spawn's own recipe, two vanilla sunflowers for
  three seeds; after that the crop feeds itself. It still shares vanilla's name "Sunflower": the rename is the
  coordinator's (the report proposes one).
- **The banana is Alex's** ("Alex's Mobs' banana"). `alexsmobs:banana` has its own row and the pack's food row;
  Fish of Thieves' and Oritech's merge into it (food.md, late-tech.md). Gorillas and capuchins take it natively
  (`#alexsmobs:bananas`, which the jar fills from `#c:crops/banana` and `#c:fruits/banana`); the pack's addition to
  that tag stays only so a banana of a merged id already held still feeds and slices. Alex's loot modifier
  `alexsmobs:banana_drop` already sheds a banana from `minecraft:blocks/jungle_leaves` (one in 200 by its default
  config, never with Silk Touch or shears), so the pack's jungle leaves table lost its own banana pool (vanilla.md).
  The pack's jungle canopy is Dynamic Trees leaves with their own loot table, and `#alexsmobs:drops_bananas` holds only
  `minecraft:jungle_leaves`, so the leaf drop and the gorilla's foraging rarely fire: the banana plant is the source.
