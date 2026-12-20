# Gemstones

Ian, 2026-12-01: "Gemstones - we need to flesh out this system substantially. Emeralds, diamonds, etc." His four
calls, made by question card (the options and defaults are in
[design-calls-gemstones.md](progression/design-calls-gemstones.md)):

1. **Every gem is a mineral.** Apotheosis's socket gems were abstract (Ballast, Breach, Warlord). Each becomes a real
   mineral whose lore fits its bonus: Breach is Diamond, Warlord is Ruby, Guardian is Sapphire, Earth is Emerald. The
   spell gems are the quartz family.
2. **Cut any stone.** A mined diamond, emerald, amethyst shard or corundum crystal goes on the lapidary wheel and
   comes off a socket gem. Gems are not only drops.
3. **A big catalogue.** 79 gems: Apotheosis's 23 renamed, 13 spell gems and 43 new combat gems, each with its own
   verb and its own home.
4. **All four extras:** ruby lasers and sapphire glass, gem pockets, gem critters and gem staves.

A fifth call came after, in chat: "For gems that are useful for other things; we should be able to fabricate / lab-grow
them." See [Grown stones](#grown-stones).

This page is the system. The roster, one row per gem, is [progression/gems.json](progression/gems.json), checked by
`tools/progression/check_gems.py`, which writes the readable table [progression/gems.md](progression/gems.md). How
stones are cut, set and made into jewels stays in [gemcutting-and-jewelry.md](gemcutting-and-jewelry.md). The work
is umbrella [#1517](https://github.com/cybersicilian/exilecraft/issues/1517).

## What a gem is

Every gem is a mineral with six things, all in the roster:

- **A home.** Where it forms, on the pack's map: a biome, ring, rock, depth or dimension, chosen by real geology where
  the pack has the place (emerald in mountain stone, sapphire in corundum, peridot in basalt, celestine in the
  Saltcrust Flats' evaporites, lonsdaleite in the Second Starfall's craters). Its act is the act its home opens.
- **A formula.** It goes in the makeup, so the tooltip shows it and the Chemist's Chart counts its elements.
- **A rough.** What the lapidary wheel takes: the mineral's bulk item where the pack has one (diamond, emerald,
  amethyst shard, a Quark corundum cluster, lapis, rose quartz, Goety's jade, Alex's Caves amber and pearl), a
  rockhounding specimen (beryl crystal, malachite, pyrite cube, quartz point, geode nodule, fossil), a block (obsidian,
  Quark jasper, fulgurite), or else the uncut gem itself.
- **A cut.** `facet` stones follow the purity ladder of patterns; `cabochon` stones (opaque, or with a play of light)
  are domes at every purity; `whole` stones (pearl) are set as found.
- **One verb.** Its socket bonus, different from every other gem's (rule 2; the checker fails on a repeated verb).
  Apotheosis's 23 keep their own bonuses. The 43 new combat gems use Apotheosis's bonus types where one fits (an
  attribute, an effect on the target, an Apothic enchantment) and a custom bonus type where none does (13 of them,
  [#1511](https://github.com/cybersicilian/exilecraft/issues/1511)).
- **Its other jobs**, where it has any (below).

**Purity is size and clarity.** Apotheosis 8.9 grades gems cracked, chipped, flawed, normal, flawless and perfect.
Those words go in front of the mineral's name ("Flawless Ruby") and say what the stone can become on the wheel.

## The families

| Family | Gems | Note |
| --- | --- | --- |
| Corundum | Ruby, Sapphire, Padparadscha, and Yellow, Green, Indigo, Violet, White and Black Star Sapphire | Quark's nine corundum colours, already placed one per climate (#949), so a rockhound travels for the set |
| Beryl | Emerald, Aquamarine, Heliodor, Morganite, Red Beryl | Mountain stone; Red Beryl in the Outlands |
| Garnet | Garnet (Nether), Spessartine, Tsavorite, Demantoid | |
| Feldspar | Moonstone, Sunstone, Labradorite, Amazonite | |
| Quartz | Carnelian, Tiger's Eye, Moss Agate, Fire Agate; the 13 spell gems | Spell gems are all quartz: quartz is the Resonance mineral |
| Opal | Opal, Fire Opal, Black Opal | |
| Carbon | Diamond, Lonsdaleite, Moissanite | The last two fall with the Second Starfall (Act 9) |
| Others | Cat's Eye, Alexandrite, Malachite, Turquoise, Chrysocolla, Rhodochrosite, Rhodonite, Purpurite, Celestine, Selenite, Hematite, Pyrite, Obsidian, Moldavite, Fulgurite, Topaz, Tourmaline, Zircon, Jade, Peridot, Spinel, Kunzite, Tanzanite, Iolite, Kyanite, Fluorite, Charoite, Autunite, Lapis Lazuli, Painite | |
| Organic | Pearl, Amber, Jet, Ammolite | Grown by living things |

**Spell gems.** Iron's Spells 3.16.4 ships the art for its 13 Apotheosis gems but not their data (checked in the
jar), so they were never in play. The pack defines them as quartzes on Iron's attributes: Citrine fire, Snow Quartz
ice, Rutilated Quartz lightning, Amethyst ender, Chrysoprase nature, Bloodstone blood, Rock Crystal holy, Aventurine
evocation, Rose Quartz cast time, Smoky Quartz cooldown, Agate mana, Jasper spell resistance, Onyx summons. They work
only in an electrum band or setting, as before (Resonance).

## Finds: where gems come from

Several roads, each a different thing to do (the many-roads principle):

| Road | What the player does | Gives | Issue |
| --- | --- | --- | --- |
| Rockhounding | Breaks the home's rock by hand with a pick, at its depth and biome | The gem's rough; purer deeper and farther out, and with Mining and Gemcutting | #1512 |
| Heartstone (Gemcutting 90) | Breaks into an ore vein's heart (an ore block still touching its ore on several faces) | That ore's own gem, one purity up: iron hematite, copper malachite, coal jet, lapis, emerald, diamond | #1512 |
| Gem pockets | Finds a small lit vug in the home's rock and mines its crystal nests | Rough of that home's gem, the best odds anywhere | #1513 |
| Gem critters | Catches or hunts a cave critter that grows its home's gem | Rough (hunted) or a living display (caught) | #1514 |
| Fighting | Kills mobs and bosses | Apotheosis's drops, unchanged, now minerals; the new kinds join by act | #1509 |
| Trade | Sells cut gems to a town's Gemcutter, buys the rough of that town's ring | Coins for gems, gems for coins (trade is a lawful coin source) | #1512 |
| Baking | Bakes amethyst in a kiln, pit or built (real heat treatment; the vanilla furnace is retired, #2409, and another mod's furnace still reads the smelting recipe) | Citrine rough | #1512 |
| Growing (Act 7 and later) | Grows a gem that has a job on Create's superheated mixer: corundum by flame fusion, emerald by flux, jade on the hot press; ultramarine for lapis's blue; diamond by the freeze chain ([Grown stones](#grown-stones)) | The same items as found ones: the infinite roads, waiting for Act 7 (rule 5) | [#1527](https://github.com/cybersicilian/exilecraft/issues/1527) |

A gem is named when found. The assay kit (#983) stays for specimens, so gems cost no extra click.

## Cut any stone

The lapidary wheel ([#683](https://github.com/cybersicilian/exilecraft/issues/683)) takes a **parcel**: four of a
mineral's bulk item, or one specimen or block. A parcel cuts one gem at the mineral's lowest purity. Higher purity
comes from finds, or from Apotheosis's own upgrade on the wheel (a second gem of the same purity, gem dust and the
rarity material), where a gem cut from a parcel counts as that second gem. So bulk stones climb the ladder by being
cut and joined: many diamonds make one fine diamond. Cutting a specimen spends the display piece.

The pattern follows purity: cracked and chipped a dome, flawed a table, normal a step cut, flawless a rose, perfect a
brilliant. Cabochon stones are domes at every purity, with more cells as they rise: the easy stones a new cutter
starts on (carnelian, malachite, pearl, ammolite and jet are found in Acts 0 and 1). Gemcutting's fixed unlock at 45
opens the step and rose patterns.

## Wearing them

Gems are set and pried at the gunsmith's vise in anything with sockets (built, #685), and set in rings, pendants and
circlets on the assembly bench (#684). Two additions:

- **Gem staves** ([#1515](https://github.com/cybersicilian/exilecraft/issues/1515)). A Tinkers tool, `exile_tinkers:gem_staff`:
  a jewel setting (the first #684 part, on head stats, forged on the `jewel_setting` row) on a wand shaft, built at the
  assembly bench by Tinkers' own tool-building recipe. Its `exile_tinkers:socket` trait makes the setting its one
  socket, and its own loot category (`jewel/GemStaffCategory`, held in either hand) takes the quartz spell gems, whose
  class is now `spell` (accessory or gem staff). The spell gem set in it picks a starter bolt of its school (Citrine a
  firebolt, Snow Quartz an icicle, Amethyst a magic missile...), at a level set by its purity, but only through an
  electrum setting (Resonance): a staff of another metal sets the gem and casts nothing. Terraria's gem staffs, on
  Iron's spells. The map is `data/exile_tinkers/exile_tinkers/gem_staff_spells/irons.json` (gem to school, school to
  bolt, purity to level 1-6 within the spell's range), read by `jewel/GemStaves`; `compat/irons/GemStaffCasting`
  writes the bolt onto the staff as its imbued spell and casts it on use, and the vise re-imbues it when it sets or
  pries a gem. `GemStavesGameTest` (with `-PwithSpells`) sets, pries and swaps gems at the vise and checks the bolt.
- **Hook verbs** ([#1511](https://github.com/cybersicilian/exilecraft/issues/1511)). A few general bonus types carry
  the verbs Apotheosis can't: an effect ward (Peridot, Selenite, Chrysocolla), a worn effect with a condition (Cat's
  Eye, Heliodor), one bonus by day and another by night (Alexandrite), Sight (Black Star Sapphire), an aura on allies
  or tamed animals (Rhodonite, Charoite), calm (Kunzite), a mount ward (Turquoise), storm call (Fulgurite) and skill
  XP (Lapis Lazuli).

**The new gems as data** (#1509). Each of the 56 new gems' bonus is a row in
[progression/gem_bonuses.json](progression/gem_bonuses.json) (its item class, bonus type and value at perfect
purity), and `tools/progression/gen_gem_data.py` writes the Apotheosis gem files
(`data/exile_tinkers/gems/<family>/<id>.json`, spell gems `gems/spell/<id>.json`) and their names; `check_gems.py`
fails when they are stale. Defaults (rule 10, not tuned): lower purities take 20, 35, 50, 65 and 80% of the perfect
value (enchantment levels round up, at least 1); an effect's duration scales, its strength and cooldown stay; each gem
drops at weight 25 (a core Apotheosis gem's is 100) on the world tiers from its act's tier on; gems from Act 7 drop
flawed and up; Rhodonite drops only in the Nether. Spell gems use `exile_tinkers:resonant`, Apotheosis's attribute
bonus counted only in an item that carries Resonance: one in `#exile_tinkers:resonant_settings` or a Tinkers build
with an `exile_tinkers:resonant` material part (electrum). They set in jewels (`exile_tinkers:accessory`) and wear
Iron's own gem art.

## Other jobs (material roles)

The bulk items keep their roles; being a gem is one job more.

| Mineral | Bulk job | Since |
| --- | --- | --- |
| Diamond | Precise cuts: the abrasive and cutting edge | before |
| Emerald | The Tinkers emerald modifier and reinforcement; the emerald block. Never money (rule 8) | before |
| Amethyst | Tunes: amethyst bronze, tuned instruments; counts as Resonium | before |
| Nether quartz | The oscillator | before |
| Rose quartz | Electron tubes | before |
| Lapis | Ultramarine, the blue of rare ink | before |
| Obsidian | Blast-proof plates | before |
| Jade (Goety) | The soul gem | before |
| **Ruby** | **The laser's gain medium**: every laser emitter takes a ruby rod ground on the wheel ([#1516](https://github.com/cybersicilian/exilecraft/issues/1516)) | new, Act 7 |
| **Sapphire** | **The beam window**: sapphire glass lets a laser beam through unburnt, so beams can enter sealed rooms (#1516) | new, Act 7 |

## Grown stones

Ian, 2026-12-01: a gem with a job besides its socket can be made. In `gems.json` every gem with an `also` carries a
`grown` road, and the checker fails a job without one. The table is in [gems.md](progression/gems.md#grown-stones).

- **The real process.** Corundum by flame fusion (Verneuil's boule): alumina alone grows colourless corundum, which is
  what real sapphire windows are, so the beam window needs no blue stone; with chromium oxide it grows ruby. Emerald by
  flux growth: beryl dissolved in molten litharge regrows green once chromium is added, since emerald is beryl
  coloured by chromium. Jade is pressed hot until it recrystallises, the high-pressure route that first made synthetic
  jadeite. Lapis is made as its pigment, not its stone: synthetic ultramarine (`exile_core:ultramarine`, Guimet's
  process with alumina and quartz in kaolin's place), which rare ink takes through `exile_core:pigments/ultramarine`.
- **One lab.** The melt routes run on Create's superheated mixer, which already runs the diamond freeze chain; jade on
  the superheated press (compacting) and ultramarine on the heated mixer. No new machine.
- **Act 7 or later** (rule 5). Superheat is reachable from Act 4 (the blaze cake), so the floor sits in the feed:
  alumina is alum spun clean in Oritech's centrifuge (Act 7), then calcined.
- **Chromium at Act 7** (Ian: "we probably need an earlier source of chromium for laser purposes"). Nickel ore carries
  chromite, as real laterite does, so washing crushed nickel (1 in 4) or spinning nickel clumps in Oritech's centrifuge
  leaves chromium oxide. Ruby and emerald grow at Act 7, beside the laser grid; chromium's act on the Chart moves from
  8 to 7.
- **Already in the pack:** synthetic diamond (the freeze chain), rose quartz (quartz with redstone), Nether quartz
  (milled diorite), obsidian (lava meets water) and amethyst (AE2's growth accelerator already speeds budding amethyst,
  which NeoForge's `c:budding_blocks` holds) are recorded, not rebuilt.
- **Same items.** A grown ruby is a ruby: it cuts on the wheel like any stone, as synthetic diamond already does.
  Purity above the lowest still comes from finds and Apotheosis's upgrade.
- **Socket-only gems stay finds.** The checker refuses a `grown` road on a gem with no job.

## Gem pockets and gem critters

**Gem pockets** ([#1513](https://github.com/cybersicilian/exilecraft/issues/1513); Terraria's gem caves). A small
crystal-lined vug in each home's rock, lit by **crystal nests**: one new block that shows its gem's rough sprite as a
cluster, gives light and drops one rough. Pockets line with existing crystal blocks where the gem has them
(amethyst, corundum) and otherwise with the home's own stone.

How it is built (2026-12-11, landed unbuilt):

- **Homes are data.** A gem's `pocket` in [gems.json](progression/gems.json) names its biome (or `#tag`), its rock
  (`in`, a block tag), its depth band (`y`), an optional `lining` (Quark's corundum for the nine corundums, amethyst
  block for amethyst, quartz block for citrine, snow, rutilated and smoky quartz) and an optional `ring` (from that
  ring outward). `tools/progression/check_gems.py` checks it and lists every pocket in gems.md.
- **Worldgen.** `mods/exile-wilderness/tools/gen_gem_pockets.py` writes a configured feature of
  `exile_wilderness:gem_pocket` (`GemPocketFeature`), a placed feature (one try in three chunks, at its depth, in its
  biome and ring) and a biome modifier for each, under `gem_pocket/<gem>`. The feature digs a squat hollow of radius 2
  or 3 only where its origin is the home's rock, the whole shell is solid (it never opens into a cave, water or a
  block entity) and 8 blocks of ground lie over it (no pocket at the surface, the Wake's included), lines the shell's
  home rock, and sets 2 to 4 nests on its walls. World update epoch 5 (`gem_pockets.json`) replays them into land
  lived in under five minutes.
- **The nest.** `exile_core:crystal_nest`, one block for every gem: an amethyst-cluster shape facing out of its wall,
  light 7, its gem in its block entity (`NestFind`: the gem's first `rough` item, or else its Apotheosis gem uncut
  at its floor). The client draws the rough's own sprite three times as a cluster. Broken by hand with a pick it gives
  one rough (an Apotheosis gem's purity rolled as a rockhounding find's is: depth, ring, Mining and Gemcutting);
  Fortune does nothing and anything else that breaks it gets nothing. It has no item.
- **Who has one.** 51 gems have a pocket home, and all 51 place. The first 23 (the nine corundums, aquamarine,
  garnet, moonstone, sunstone, labradorite, tiger's eye, moss agate, citrine, amethyst, fire opal, purpurite, topaz,
  tourmaline, zircon) came with epoch 5; the other 28, new kinds whose gem data came with #1509, joined on
  2026-12-11 with world update epoch 6 (`gem_pockets_2.json`). No pocket for a gem found in ore or as a specimen in any stone (emerald,
  diamond, lapis, malachite, hematite, pyrite, rock crystal, agate, turquoise, chrysocolla, rhodochrosite), whose rock
  is itself the rough (jasper), whose home is not rock (carnelian's gravel, opal's petrified hearts, jet, pearl,
  amber, ammolite, obsidian, fulgurite, moldavite's strewn tektites, jade's boulders, rose quartz) or is not built yet
  (black opal, lonsdaleite, moissanite, painite, autunite's radrock).
- **Check.** `GemPocketGameTest` places every registered pocket in a block of its rock and breaks a nest with a pick:
  each must dig, light and give exactly one rough of its gem. In a game, `/place feature exile_wilderness:gem_pocket/ruby`
  inside stone shows one (vanilla has no `/locate feature`).

**Gem critters** ([#1514](https://github.com/cybersicilian/exilecraft/issues/1514); Terraria's gem bunnies). One small
cave critter that grows a crystal of its home's gem on its back, tinted by the gem's colour. Hunted, it drops that
rough; caught, it lives in a terrarium and keeps its crystal. It never regrows the crystal before Act 7.
Built as the **crystalback** (*Lithosorex gemmifer*, Exile Wilderness), a pale cave shrew: it spawns in the dark on
its gem's home rock (`exile_wilderness/exile/gem_critters/gems.json`, 62 gems, rows read as rockhounding rows), and
one lives in every gem pocket of its gem (set there, kept for good, when the pocket is dug; config `critter`). It flees
players, and drops its find only to a player's kill. Diamond and emerald critters carry their socket gem uncut, never
the bulk stone. Calls in DESIGN-CALLS.md, "Gem critters: the crystalback".

## Rules it keeps

- **Rule 2, verbs.** One verb per gem, unique across the roster, enforced by the checker.
- **Rule 5, finite early.** Budding amethyst and Quark's corundum already regrow slowly (#949); four crystals to a
  parcel keeps that slow. Grown stones and critter regrowth wait for Act 7 and later.
- **Rule 8.** Emerald is a gem and never money; the Gemcutter's trade is coins for cut gems, never emeralds as coin.
- **Rule 11, material roles.** A gem's socket verb is its role in sockets; ruby and sapphire gain one bulk role each.
- **Element names are real chemistry.** The formulas bring six elements the chart lacks (boron, fluorine, manganese,
  strontium, vanadium, zirconium); each gets an isolation act or is recorded as a trace, by #371's rule (#1510).
- **Smooth the climb (rule 12).** Homes spread 4, 7, 18, 18, 14, 5, 4, 3, 3, 2 and 1 gems over Acts 0 to 10. The back
  half is thin because Acts 7 to 10 are mostly unbuilt (#1380); new places there should each bring a gem.

## Work

| Issue | What |
| --- | --- |
| [#1517](https://github.com/cybersicilian/exilecraft/issues/1517) | Umbrella |
| [#1510](https://github.com/cybersicilian/exilecraft/issues/1510) | Apotheosis's 23 gems become minerals: names, sprites, makeup; Opal's XP bonus |
| [#1509](https://github.com/cybersicilian/exilecraft/issues/1509) | 56 new gem kinds as data (30 combat, 13 spell, 13 hook): written by `gen_gem_data.py` |
| [#1511](https://github.com/cybersicilian/exilecraft/issues/1511) | Custom bonus types for the 13 hook verbs |
| [#1508](https://github.com/cybersicilian/exilecraft/issues/1508) | Rough and cut sprites, generated from colour and cut |
| [#1512](https://github.com/cybersicilian/exilecraft/issues/1512) | Finds: rockhounding rows, Heartstone, baking, drops, the Gemcutter |
| [#683](https://github.com/cybersicilian/exilecraft/issues/683) | The lapidary wheel: parcels, cut styles, purity patterns, the ruby rod |
| [#1513](https://github.com/cybersicilian/exilecraft/issues/1513) | Gem pockets and the crystal nest |
| [#1514](https://github.com/cybersicilian/exilecraft/issues/1514) | Gem critters |
| [#1515](https://github.com/cybersicilian/exilecraft/issues/1515) | Gem staves |
| [#1516](https://github.com/cybersicilian/exilecraft/issues/1516) | Ruby rod and sapphire glass for the laser grid |
| [#1527](https://github.com/cybersicilian/exilecraft/issues/1527) | Grown stones: the lab roads for gems with a job |
