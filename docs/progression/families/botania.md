# Botania family: Botania 1.21.1-457-SNAPSHOT

Audited 29 Nov 2026 against [../magic-roots.md](../magic-roots.md) ("The Resonant Art", #382), which is binding. Botania's
job: a working garden. Flowers turn fuel, water, leaves, food and lava into Resonance (Botania's mana; 100 mana = 1 R),
spreaders carry it as light, and the mana pool is the pack's one single-item infuser. It opens at Act 3. Maintain the [ledger](../ledger/botania.csv) and datapack directly.
[Regional Supplies](../variant-supplies.md) covers petal sources and their checks. Run
`python3 tools/progression/petals.py` to generate the alternative flower and mushroom recipes.

## What was checked

- All 1230 ids (1102 items, 880 blocks), 1436 recipes (518 shaped, 340 shapeless, 238 stonecutting, 152 mana infusion,
  45 petal apothecary, 20 brew, 16 orechid, 16 runic altar, 15 elven trade, 10 pure daisy, 8 marimorphosis, 3 orechid
  ignem, 1 terra plate and 34 special types), 997 loot tables (block drops, chest and mob injections, the Gaia rewards,
  the Dice of Fate, the Loonium tables and mob equipment), the 16 global loot modifiers, the 4 biome modifiers and their
  features, the Gaia and Loonium config data, the 5 multiblock templates (lexicon previews, not worldgen), the data maps
  (fuel, compost, strippables), and the common config class in the jar (`NeoForgeBotaniaConfig$Common`).
- Ars Nouveau 5.13.5's `ars_nouveau:enchanting_apparatus` recipe format (reagent, up to 8 `pedestalItems`, `sourceCost`).
- Pack tags: `#c:dusts/resonium` (Core salts + amethyst stand-in), `#c:ingots/steel`, `#c:storage_blocks/steel`,
  `#c:ingots/platinum`, `#c:ingots/prometheum`, `#c:nuggets/terrasteel` all resolve.

## The act ladder

| Act | What opens |
| --- | --- |
| 0 | Mystical flowers, petals from matching wildflowers, petal blocks and dyes, shimmering mushrooms from caves or dyed caps, floral fertilizer; black lotus in chests; the lexicon |
| 3 | Petal apothecary (Resonium), Pure Daisy, livingrock and livingwood, mana spreader and pool (Resonium), diluted pool, pulse spreader, turntable, detector; Endoflame, Hydroangeas, Munchdew, Gourmaryllis; Hopperhock, Rannuncarpus, Bergamute, Manastar, motifs; mana powder, string, pearl, managlass, manaweave cloth; alchemy catalyst; mana tablet (hook) |
| 4 | Manasteel (steel in a pool), runes on the apparatus (fire needs Nether brick), mana quartz and the quartz decor, Thermalily, Agricarnation, Jaded Amaranthus, Clayconia, Marimorphosis and its eight stones, Jiyuulia; mana lens and the carrier lenses; void, splitter, pump, hourglass; cirrus amulet, ring of correction, hand of ender, trinket case, monocle, sextant; band of mana (hook) |
| 6 | Mana diamond, sin runes, terrasteel (apparatus, 5000 Source), elementium, Resonant Pixie Dust, dragonstone, alfglass, dreamwood, elven quartz (apparatus, terrasteel nugget); elven spreader, fabulous pool, shimmerrock and shimmerwood, bifrost, mana pylon, prism, spectral platform; goddess charm, third eye; mana mirror and greater band (hook) |
| 7 | Conjuration catalyst (a Nether Star): pool item doubling |
| 8 | Gaia pylons (platinum), the Gaia ritual and Guardian (normal and hard), gaia spirit and ingot, gaia spreader; Orechid, Orechid Ignem, Loonium (platinum); ender essence (Pure Daisy on End stone) |
| 9 | Flügel Tiara (prometheum) |

## What the data pack and config change

The Botania overrides live in `datapacks/exile-progression/data/botania/`.

- **Petals.** A short Mystical Flower gives two, a tall one four. Combine two wildflowers of one dye colour
  for two petals on the stump. Use three for yellow to keep two sunflowers available for seeds. One blue
  bloom and green dye make two cyan petals. Seven common mushrooms take dye for any of the sixteen
  Shimmering Mushrooms. Each can fill a matching petal slot in the Petal Apothecary.

- **367 recipes off.** Every recipe that makes or needs a cut id (computed from the ledger), all 16 runic altar, 16
  elven trade, the terra plate and 20 brew recipes, 10 special recipes of cut items, the emerald Orechid outputs, the
  ore doublings of the conjuration catalyst, and the alchemy catalyst conversions that make a rationed resource
  (ghast tear to pearl, flint and gunpowder, redstone and glowstone, blaze rod to wart, chorus, name tag, leather, sand,
  red sand, andesite and the stone, Nether stone, crop, sapling, log, fish, berry, fungus and stem cycles, ice, soul
  soil, cactus and slime). Kept transmutations: petite flowers, block deconstruction, vanilla flower and froglight
  cycles, shrubs, vines and lily pads.
- **Recipe Overrides.** Mana spreader (adds Resonium), mana pool and diluted pool (Resonium), all 15 petal
  apothecaries (Resonium stem); Munchdew, Gourmaryllis, Hopperhock, Rannuncarpus (their runes become Resonium, Act 3);
  Orechid, Orechid Ignem, Loonium and the gaia pylon (add platinum, Act 8); Flügel Tiara (prometheum for elementium,
  Act 9); conjuration catalyst (a Nether Star); alchemy catalyst (a cauldron for the cut brewing stand); manasteel ingot
  and block (steel, not iron); the Spectator (amethyst for emerald); the tools banner pattern (manasteel ingot for a cut
  tool). The Bifrost block takes alfglass and Resonant Pixie Dust.
- **Resonant Pixie Dust** comes from the enchanting apparatus. Bifrost, Conjuration Catalyst, Gaia Pylon,
  Loonium, Orechid, Orechid Ignem, Spectral Platform, Starfield Creator and Warp Lens require this dust.
  Village Pixie Dust remains in `#c:dusts/pixie` and works in Ice and Fire’s Ambrosia.
- **23 apparatus recipes** in `recipe/apparatus/` (`ars_nouveau:enchanting_apparatus`, conditioned on `botania` and
  `ars_nouveau`): the 16 runes (reagent livingrock, the altar's ingredients on pedestals, Source = mana / 100),
  terrasteel (manasteel + mana pearl + mana diamond, 5000 Source), elementium (two manasteel + terrasteel nugget),
  Resonant Pixie Dust, dragonstone (each + a terrasteel nugget), and alfglass, dreamwood logs and elven quartz (seven + one and a
  nugget, makes eight).
- **Loot.** The dungeon chest injection loses its manasteel ingot (an Act 4 metal in Act 0 loot; its weight goes empty).
  The hard Gaia reward loses the ancient wills and the Dice of Fate. Gaia II's wither skeletons hold a stone sword, not
  the cut elementium sword.
- **Gaia config data** (`config/gaia/{normal,hard}.json`): `allowEquipmentDrops = false` for every spawned mob, so the
  fight hands out no vanilla gear.

Config `pack/config/botania-common.toml` (verified against the jar's config class): `manaEnchanter = false`,
`relics = false`, `enderPickpocket = false`. Nothing else in Botania's config is a progression lever.

## Cuts and what replaces them (full list in the ledger and cuts.md)

| Cut | Why | Replaced by |
| --- | --- | --- |
| Runic altar, terra plate, Alfheim portal (gateway core, natura pylon), elven trade, elven lexicon | Shape has one assembler | Ars enchanting apparatus, recipes moved here |
| Entropinnyum, Kekimurus, Narslimmus, Rafflowsia, Rosa Arcana, Shulk Me Not, Spectrolus, Dandelifeon | Draw keeps five generating flowers | Endoflame, Hydroangeas, Munchdew, Gourmaryllis, Thermalily |
| Bellethorne, Dreadthorne, Hyacidus, Heisei Dream, Medumone, Tangleberrie, Labellia, Bubbell, Fallen Kanade | Mob grinders, numbers or gimmicks | Iron's Spells, Tinkers, husbandry by hand |
| Daffomill, Exoflame, Spectranthemum, Pollidisiac, Tigerseye, Vinculotus, Solegnolia | A machine or another flower does the job | Create fan and logistics, the fuel table, breeding, Jiyuulia |
| All 14 rods, the livingwood avatar | Utility verbs are Ars glyphs, combat is Iron's | Ars Nouveau and Iron's Spells |
| Sparks, augments, spark tinkerer; corporea (network and its decor); red string blocks; luminizers | Duplicate the carrier or item networking; luminizers are flight | Spreaders; AE2 and Create logistics; vehicles |
| Brewery, brews, brew vials and flasks, managlass vial, incense, tainted blood pendant | Exile Core owns alchemy | `exile_core:cauldron` (#63) |
| Manasteel, elementium, terrasteel, manaweave tools and armour; terra blade, shatterer, truncator; bows, chakrams, star and thunder callers, mana blaster, vitreous pickaxe, soulscribe, slingshot, ancient wills, temperance stone | Gear is Tinkers | Tinkers (gear family) |
| Aura bands, far reach, chordata, mantle, nimbus, cloaks, sashes, girdle, greater magnet ring | Numbers | Core stats, Tinkers traits, ParCool |
| Magnet ring, pyroclast and crimson pendants, snowflake pendant, dexterous motion, invisibility cloak, diva charm, fairy ring | Another mod owns the verb | Neo Vitae sigils, ParCool, Iron's Spells |
| Relics (Odin, Thor, Loki, King's Law, Flügel eye, Grisaia) and the Dice of Fate | Numbers, weapons, other verbs | Gaia's other rewards (`relics = false`) |
| Mana enchanter, fluxfield, manatide bellows | One enchanting and one power system; numbers | Apothic Enchanting; Crafts and Additions |
| Crafty crate and patterns, open crate, force relay, halos, black hole talisman, resolute ivy, spellbinding cloth | Machines and other mods do it | Create crafter, chutes, contraptions; Storage Drawers; Gravestone; CEI grindstone |
| Cocoon of Caprice, life aggregator and imbuer, fel pumpkin | Mob farms in a box, an early blaze source | Breeding; spawners stay put; Nether blazes |
| Astrolabe, Shard of Laputa, horns and drums, world seed, viruses, vuvuzela | World-shaping verbs are Ars'; novelties | Ars glyphs |
| Lenses: bore, weight, damaging, entropic, kindle, flash, force, influence, messenger, paintslinger, celebratory | A lens should change how a burst carries, not make the spreader a tool | Create machines, Iron's Spells |

Hidden (not cut): creative pools, the infrangible platform, technical blocks (fake air, mana flash, solid vine, buried
petals, bifrost bridge, cellular block), Garden of Glass items (pebble, living roots), the storm lens and four nameless
easter-egg items.

## Hooks needed (each ready to become an issue under #382)

1. **Resonance Bridge: mana items on the body bar.** What: Botania mana-item requests from a player draw on Iron's pool;
   then cut the mana tablet, band of mana, greater band of mana and mana mirror. Why: magic-roots.md Hold, one bar.
   Where: Exile Core compat, Botania adapter. Done when a full mana tablet is not needed to use a mana-costing item.
2. **Resonance Bridge: pool fluid face.** What: mana pools expose Liquid Resonance (100 mana = 1 mB) to Create pipes.
   Where: Exile Core compat. Done when a Create pump fills and drains a pool.
3. **Garden XP.** What: planting and harvesting mystical and garden flowers trains Farming; a generating flower's first
   run pays Arcana once; making a flower in the apothecary trains Arcana. Where: Core XP adapter (#99). Done when each pays.
4. **Endoflame pollution.** What: each Endoflame burn adds pollution like a furnace burning the same fuel. Where: Core
   pollution. Done when a running Endoflame raises local pollution.
5. **The lexicon stays a book (settled).** The Lexica Botania is kept as Botania's guide, shelved in the Wake Hall
   library (`exile/library/mod_guides.json`) and placeable as a book (DESIGN-CALLS, 1 Dec library); guide books stay
   until the Ledger holds them (rule 11), as Ars' notebook does. #45 (lore books) closed without moving its pages, so
   the lexicon row is `keep` and the dungeon injection keeps it.

## Requests to other families

- **README (lead):** add `| \`botania\` | botania |` to the Families table in `docs/progression/README.md`. Without it
  `build.py --coverage botania` and `check_holes.py --family botania` don't map the namespace (both were run here with
  the family patched in; see Verification).
- **Ars family:** the apparatus is Act 4 (magic-roots.md ladder); Botania's runes and Act 6 materials rely on it. Ars'
  imbuement recipes moving to `botania:mana_infusion` live in your folder.
- **Gear:** carry these verbs as Tinkers modifiers if wanted: terra shatterer's area mining, terra truncator's tree
  felling, the elementium pixie-on-hit, the crystal bow's no-ammo shot, manaweave's mana discount (a number, probably not).
- **Vanilla:** `minecraft:emerald` is a gem only, mined in mountains at Act 2 (rule 8, 2026-11-29); the Orechid's emerald
  outputs stay off, since an ore from stone is an ore generator (rule 5). Botania's Loonium structure configs
  live in `data/minecraft/config/loonium/` (your namespace): nothing needs changing there now.
- **Fuel table owner:** Botania's data map gives the blazing mesh 24000 ticks (nine blaze rods give 21600) and wooden walls
  300. Fold them into the one fuel table or override them.
- **Nature:** mystical flowers and shimmering mushrooms generate in Botania's own biome tag lists; check they sit well
  beside Dynamic Trees and Serene Seasons (the Agricarnation should respect season and soil).
- **Materials:** confirm `#c:ingots/platinum` and `#c:ingots/prometheum` stay the Act 8 and Act 9 metals.

## Design calls (each with the default applied)

1. **Runic altar catalysts.** Botania's season and sin runes keep two runes as catalysts; the apparatus consumes every
   pedestal. Default: catalysts dropped, each rune is its own ingredients on livingrock. Option: add the catalyst runes
   as consumed pedestals (roughly doubles rune cost).
2. **The elven materials' Act 6 gate.** Without the portal, a terrasteel nugget on every elven apparatus recipe holds
   them at Act 6. Option: an echo shard or a diamond instead.
3. **Hopperhock and Rannuncarpus.** Kept at Act 3 per the brief (rule 9 in the earlier draft); the new magic-roots.md
   only says functional flowers stay where each has a job of its own. The Rannuncarpus overlaps the Create deployer
   (one block, one spot) but places over an area. Default: both kept.
4. **Which functional flowers stay.** Kept: Pure Daisy, Hopperhock, Rannuncarpus, Agricarnation, Jaded Amaranthus,
   Clayconia, Marimorphosis, Bergamute, Jiyuulia, Manastar, Orechid, Orechid Ignem, Loonium. Everything else cut.
5. **Lenses.** Kept the lenses that change how a burst carries (velocity, potency, resistance, efficiency, bounce,
   gravity, magnetizing, phantom, redirective, warp, tripwire, flare); cut the ones that turn the spreader into a tool.
6. **Cirrus Amulet.** Double jump is a passive verb no other mod gives (ParCool has none; Ars' leap is a cast). Kept;
   the Nimbus (triple jump) is cut as a number.
7. **Alchemy catalyst.** Kept with the conversions listed above off. Option: cut it and the petite flowers with it.
8. **Mana pearl at Act 3.** An ender pearl (Act 1) in a pool. It sits in the alchemy catalyst, phantom ink, abstruse
   platform and halos; the runes still wait for manasteel (Act 4).

## Verification

- `python3 tools/progression/build.py --index <index> --check`: 0 errors. With the botania family patched in
  (`build.families_from_readme` plus `botania`), `--coverage botania` lists no uncovered id.
- `check_holes.py --family botania` (same patch): 2 empty-tag reports, both NeoForge common tags the content index does
  not carry (`#c:ingots/gold` in the alchemy catalyst, `#c:bricks/nether` in the fire rune). NeoForge registers both at
  runtime; Ars' own apparatus recipe trips the same `#c:ingots/gold` report. No cut-made, cut-used or missing-item holes,
  here or in any other family's recipes naming a Botania id.
- `datapacks/tools/check_datapacks.py`: OK.

Unverified (needs a dev instance): the apparatus accepts these recipes in its 1.21.1 format as written; Loonium mobs
don't drop their equipment; the Extrapolated Bucket's job (the jar gives no description; kept at Act 6); Botania beta
tick cost (upstream #5080).

## 2026-12-01: weave pass (#1403)

- **Lens Clip cut.** Its one use is `ManaBlasterClipRecipe`, which fits it to the cut Mana Blaster; composite lenses
  are glued with `#botania:lens_glue` (a slime ball or a honey bottle), not the clip, so the composite lens row's gate
  now says so. Its recipe is removed in `recipe_rules/weave_worlds.json`.
- Verbs recorded for the purpose audit: infestation spores (sown: turn dirt and grass to mycelium) and the Pink
  Wither (made with the Pinkinator, not met).

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

- **The tiny potato is the pack's one** (Quark's merged into it, quark.md). It is first reached at Act 1 now: Quark's
  heart recipe makes it from a potato and a stoneling's heart of diamond, and the mana pool still does at Act 3.
- **Dry grass** is a grass block here and a wild grass plant in Blooming Nature: one name, two things (a rename
  went to the pass coordinator).
