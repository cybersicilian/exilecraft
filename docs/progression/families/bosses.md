# Bosses family: notes

> **2026-11-29: L_Ender's Cataclysm left the pack.** Ian's "Cataclysm" meant the Terraria Calamity mod. Its 226 ledger rows,
> datapack overrides, c: tag entries and furniture/food rows are gone; rung 5 keeps Mowzie's, and the boss-ladder rework
> adds our own Frontier bosses there. Cataclysm notes below are history.

Mods: L_Ender's Cataclysm 3.33 (`cataclysm`), Mowzie's Mobs 1.8.2 (`mowziesmobs`), Incendium 5.4.4, Amplified Nether 1.2.16,
Nullscape 1.2.14, Terralith 2.6.2, Tectonic 3.0.28, Lithostitched 1.8.1, the YUNG's set (Better Dungeons, Mineshafts,
Strongholds, Desert Temples, Jungle Temples, Ocean Monuments, Witch Huts, Nether Fortresses, End Island, Bridges, Extras),
Create: Let The Adventure Begin 4.1.1 (`create_ltab`), Lootr 1.11.38, Immersive Portals 6.0.7. Ledger:
`docs/progression/ledger/bosses.csv` (361 rows; every Cataclysm, Mowzie's, Lootr, Immersive Portals, Incendium and LTAB
id covered, `build.py --check --coverage bosses` clean).

## What was checked

- Every item and block of Cataclysm (308), Mowzie's (84), Lootr (10) and Immersive Portals (5): act, gate, gear or not.
- Every loot table of Cataclysm (chests, archaeology, all 41 mobs), Mowzie's (chests, 20 mobs), Incendium (all 155 of its
  own), the YUNG's set (45), LTAB (16) and Lootr's elytra frame: 178 overridden, 102 already fit (no gear, no emerald,
  nothing above their act) and are left alone. Terralith's 48 tables go unused with its structures off.
- Every recipe of Cataclysm (210), Mowzie's (12), Terralith (6), Incendium (1 of its own) and LTAB (1, in `create:`).
- Every Cataclysm and Mowzie's structure, its biome placement and its structure set, against the act rings on PR #105
  (`rings/overworld.json`, docs/worldgen.md "The world in rings").
- Installed configs: `cataclysm-common`, `mowziesmobs-common`, `lootr-common`, `immersive_portals.json`, `terralith.json`,
  `tectonic.json` and every YUNG's toml and JSON selector. Keys set were checked against the installed defaults.

## The boss ladder (Mowzie's, Iron's Spells, Incendium, vanilla)

Frontier keeps Acts 1 to 4 (Tolling Ring, Splinter Matriarch, Mossback Engine, Foundry Keeper); nothing here drops an
act-opening core before Act 5, so no Frontier role is doubled. A boss on act N is fought with act N-1 gear: its locator eye
needs act N-1's material, and its core is what act N's tech (or the next boss's summon) asks for.

| Act (band) | Boss or mini-boss | Where (ring) | Summon or gate | Drops: what it unlocks |
| --- | --- | --- | --- | --- |
| 3 (20-28) | Naga (mini) | coastal cliffs (any ring) | none | Naga Fang: Venom modifier (gear) |
| 4 (28-36) | Ferrous Wroughtnaut (mini) | Wrought Chamber under the Frontier and Hardlands rings | enter the chamber | steel, iron blocks, silver coins; core is a hook |
| 4 | Maze Mother (Aquamirae, mini) | the Ice Maze's deep water, deep frozen and deep cold oceans (any ring) | none | abyssal amethyst: Tinkers material candidate (#347); depths family |
| 5 | The Dead King (Iron's Spells) | Catacombs | the phylactery | necrotic bone (Tinkers material); core and trophy part are hooks |
| 5 | Echo of Tyros (Iron's Spells) | the Citadel, Nether | the Cinderous Soulcaller | blazing bone (Tinkers material), pyrium trophy metal; core by hook 1 (cinder essence is now blaze powder) |
| 5 | Elder Guardian (vanilla) | ocean monuments | none | the vanilla family's drops; monuments are an Act 5 structure here |
| 5 | Frostmaw | Hardlands open snow | wake it | cobalt, blue ice, disc; core is a hook |
| 5 | Umvuthi, the Sunbird | Umvuthana Grove, Hardlands savannas | enter the grove; Sun's Blessing for 7 gold coins | gold, cobalt; core is a hook |
| 5 | Tongbi, the Sculptor | Monastery, Hardlands peaks | a Bluff Rod, then the climb | cobalt, amethyst; core is a hook |
| 5 | Ghost of Captain Cornelia (Aquamirae) | the Ice Maze | the Shell Horn (maze captains on frozen pirate ships), blown near maze water | Frozen Key (opens the frozen chest), cobalt, treasure pouches, gold coins; her Tidepiercer is cut (Frontier's CutDrops) |

| 5 | Forgotten Guardian (The Undergarden, mini) | the Undergarden's catacombs, below the deep mine | the Descent (Act 4) | the forgotten ingot, the Undergarden's core: Tinkers material (#616); gold coins, the Relict disc; undergarden family |
| 6 (45-55) | Ignis | Burning Arena, Nether | Eye of Flame; Burning Ashes on the Altar of Fire | Ignitium: the Wither altar's summon (request), Tinkers material |
| 6 | Scylla | Acropolis, warm ocean | Eye of Storm (cobalt) | Essence of the Storm: Stormcall modifier or lightning focus |
| 6 | The Hovering Inferno (Incendium, mini) | Forbidden Castle, Nether | none | Act 5 materials (its named vanilla weapons are gone) |
| 6 | The Warden (rung 6) | Ancient City | the Sculk Tuning Bell (Frontier hook) | the Heart of the Deep, which is the Echo Heart: it lights the Otherside portal (Deeper and Darker, #328) |
| 6 | Stalker (Deeper and Darker, mini) | the Otherside's ancient temples | none | soul crystal: Tinkers material candidate (#347) |

The Cataclysm bosses that held Acts 5 to 8 (Netherite Monstrosity, Ancient Remnant, Maledictus, Ignis, Scylla, the
Harbinger, the Leviathan, the Ender Guardian) left with the mod. Their gear verbs have new sources (#541,
`combat-classes.md` finding 1): Act 6's verb is **Hushed**, an echo shard trait (the Warden's act); **Withering** comes
from a wither skeleton skull at the worktable (Act 7); **Enderite** is an outer-End ore through the ore table, with
**Displace** as its trait (Act 8); **Cursed** and Ignitium are cut.

Every boss drops coins of its act (silver 4, gold 5 to 7, platinum 8) and its music disc. Cataclysm's own respawner stays
on, so a group of four can each refight a boss; Lootr keeps chests per player.

## What the data pack, configs and Core data change

Data pack `datapacks/exile-progression/data/<ns>/`:
- **189 loot tables** (wave 2 added Mowzie's thatch block, which now drops Quark's thatch; wave 3 added 9 merged decor block drops and the Coral Golem) (cataclysm 27, mowziesmobs 14, incendium 85, betterdungeons 7, betterdeserttemples 9,
  betterjungletemples 3, betterfortresses 7, betterstrongholds 9, yungsextras 2, create_ltab 14, lootr 1). One rule set for
  all of them: every vanilla, Cataclysm and Mowzie's tool, weapon, armor piece, horse armor, fishing rod, trim and
  netherite template becomes the table's act material (a `c:` tag entry, so Almost Unified picks the item); emeralds become
  coins at 100 copper an emerald (`coin_worth.py`); experience bottles and spawn eggs go; enchanted books become books and enchant functions are stripped;
  any item above the table's act becomes that act's material. Bosses get hand-written tables (the core, coins, disc).
  Black steel drops become steel, ancient metal becomes bronze. Incendium's armour-stand tables are empty.
  Act per table: Cataclysm prison and pyramid 5, acropolis 6, amethyst nest 2; Incendium 4 (villages, pipeline, kitchens)
  and 5 (labs, reactor, sanctum, castle, treasure, artifacts); dungeons, witch huts 1; desert and jungle temples, YUNG's
  extras 3; fortresses and strongholds 4 (matching vanilla's tables in the same structures); LTAB 0 to 4 by tier and biome.
- **80 recipes removed** (Mowzie's thatch since wave 2; 13 more in wave 3): Cataclysm gear, smithing templates, weapon fusion and its anvil, gear-to-nugget smelting, black
  steel and ancient metal conversions; Mowzie's blowgun, dart, spear, Naga dagger and the grottol-to-diamond smelt and
  blast; Terralith's six alternate redstone and slab recipes; Incendium's elytra upgrade.
- **12 recipes rewritten** to act materials: the six locator eyes above, both Abyssal Sacrifice recipes, the Netherite
  Effigy, the Belt of Beginner and the black steel fence and wall (now steel decor).
- **6 biome tags**: Cataclysm's `has_structure/` tags put the Cursed Pyramid set in Hardlands deserts, the Frosted Prison
  set in Hardlands snow, the Ancient Factory under the Outlands ring (not every cave), and add Incendium's fire biomes to the
  Burning Arena and Soul Black Smith. Mowzie's `has_mowzie_structure` gains the Terralith biomes its config whitelists.

Configs (`pack/config/`): `mowziesmobs-common.toml` (each boss structure whitelisted to its ring's biomes; Umvuthi's trade
is 7 gold coins; the ice crystal can't be stolen), `terralith.json` (custom structures off, #40), `immersive_portals.json`
(vanilla nether and end portal modes, no mirrors, no datapack portals, wand off in survival, no update checks),
`bettermineshafts-neoforge-1_21.toml` (ore deposits off: one ore distribution), and YUNG's selectors
(`betterstrongholds/neoforge-1_21/{armorstands,itemframes,ores}.json`, `betterdeserttemples/neoforge-1_21/{armorstands,
itemframes}.json`, `betterfortresses/neoforge-1_21/itemframes.json`): stands empty, frames hold no weapons, no emerald ore
piles. Cataclysm and Lootr configs are unchanged (defaults fit).

Exile Core data: `foods/cataclysm.json` (crab meat, blessed crab meat, lionfish), `foods/mowziesmobs.json` (Luminous
Jelly), `furniture/cataclysm.json` (four trophies, the void lantern).

## Cuts (the ledger has the full list)

| Cut | Replaced by |
| --- | --- |
| 51 Cataclysm weapons, armor, shields and the shoulder cannons; 2 smithing templates; the Mechanical Fusion Anvil and weapon fusion | Tinkers and Apotheosis (gear family); the ideas go on as modifiers and materials, below |
| 21 Mowzie's gear: wrought axe and helm, Sol Visage, the six masks, Geomancer set and staff, Earthrend Gauntlet, ice crystal, spear, blowgun, darts, Naga dagger | Tinkers and Apotheosis; Sand Rake by Chipped sand variants |
| Black steel (ingot, nugget, block), ancient metal (ingot, nugget, block) | merged into steel and bronze |
| Terralith structures and their loot | artificer ruins and Commons villages (#43, #44) |
| Terralith's alternate redstone recipes, Incendium's elytra upgrade | wiring (#22); Exile Tinkers wings |
| Immersive Portals' wand, command stick, helper and its nether portal block | the Descent doorway only (#48) |
| Mineshaft ore deposits | `datapacks/exile-ores` |

## Hooks needed (each can become an issue)

1. **Boss cores for Mowzie's four and Iron's two.**
   What: core items for Frostmaw, Umvuthi, the Sculptor, the Wroughtnaut, the Dead King and Echo of Tyros, plus a Tinkers
   trophy part for the Dead King. Why: every boss drops a core; these bosses drop only gear or nothing core-like. Where: new
   items (Frontier or Exile Tinkers), then `data/mowziesmobs/loot_table/entities/*.json` and magic's
   `data/irons_spellbooks/loot_table/entities/{dead_king,fire_boss}.json`. Done when each drops its core and a recipe of
   its act needs it.
   **Landed, unbuilt (2026-12-09, #114):** six Frontier items (`frostmaw_core`, `umvuthi_core`, `sculptor_core`,
   `wroughtnaut_core`, `dead_king_core`, `tyros_core`) and share files in `exile-progression` (`data/{mowziesmobs,irons_spellbooks}/exile/boss_shares`),
   so Core's BossShares pays each core once per player. Left: real art (textures are copies of the Ember), the Dead King's
   Tinkers trophy part, and recipes of each act that need its core.
2. **Structure starts follow the rings.**
   What: `data/exile_wilderness/rings/structures.json`, a minimum ring per structure, checked in the structure-start hook
   Frontier uses for the Foundry exclusion. Why: oceans and caves pass the ring filter, so the Sunken City (Act 8),
   Acropolis (6), monuments (5) and the Amethyst Nest (2) can sit by spawn. Where: Exile Wilderness. Done when the Lens
   survey shows each in its ring. The file's contents are drafted in "Ring edits" below. Landed for D&T and Trek (#618):
   the file holds the three entries from "Requests"; the Cataclysm and monument rings below wait on their rows.
   **Landed:** `rings/structures.json` (`RingStructures`) now holds 142 structures, monuments and ancient cities in the
   Hardlands (2e209c52). The Sunken City, Acropolis and Amethyst Nest left with Cataclysm (#541).
3. **Ring-scaled loot.**
   What: biome tags per ring (`#exile_wilderness:ring/<name>`, generated from `overworld.json`) and a Core loot modifier
   that adds a pool by ring. Why: dungeons and mineshafts sit under every ring, so their tables are capped at Act 1.
   Where: Exile Wilderness (tags), Exile Core loot rules (#16). Done when a Hardlands dungeon chest rolls Act 5 materials.
   **Landed:** the `exile_wilderness:ring` loot condition (`world/rings/InRing`); `tools/progression/structure_loot.py`
   writes each overworld chest with one copy of its pools per act behind it, so a chest rolls by the ring it stands in.
4. **Tinkers gear in loot chests.**
   What: the Apotheosis-to-Tinkers bridge adds an affixed Tinkers gear pool to the chests that lost vanilla gear (today
   those slots give act materials). Where: gear family (#6). Done when the bridge adds the pool.
   **Landed (gear family, #119, #2503):** Apotheosis' affix loot entries name Tinkers items, built of the world tier's
   metal (`AffixLootBuildMixin`), and `scrub_gear_loot.py` rebuilds tables' swords and armour as Tinkers builds.
5. **Wing membrane in the End-ship frame.**
   What: `lootr:chests/elytra` gives platinum and shulker shells until Exile Tinkers has a wing membrane. Where: Exile
   Tinkers, then that table. Done when the frame holds a membrane.
   **Landed (#936):** the frame is a Lootr chest and the table leads with `exile_tinkers:wing_membrane`.
6. **Boss refights and second cores.**
   What: decide whether a refight (Cataclysm's respawner, the phylactery) pays a second core; today it does. Where:
   Frontier or Core boss data. Done when the rule is set.
   **Rule set (2026-11-29, DESIGN-CALLS bosses 9):** once per player; a refight pays only the repeat table. What is
   left is the per-player record of cores taken (a Core loot condition), filed as its own hook.
   **Landed (#889):** Exile Core's `combat/BossShares` reads `data/<ns>/exile/boss_shares/*.json` (`boss`, `core`,
   `per_player`). The core is taken out of the boss's own drops and paid to each player present (within 48 blocks,
   or the killer) who has not had it, marked theirs to pick up; the set is saved on the player (`exile_core:boss_cores`,
   kept through death). `per_player` names a loot table rolled once per player present (gems, coins). The four built
   Frontier bosses have share files; any other boss gets its core rule by adding one.
7. **Ancient Factory and Harbinger tour check.**
   What: the factory's start is underground; with its tag on Outlands surface biomes it must still find a start; check
   the Harbinger's wake item. Where: world generation's Exile Lens tour. Done when the tour finds a factory and wakes it.
   **Void:** the Ancient Factory and the Harbinger were Cataclysm's, which left the pack (#541).

## Requests to other families

- **materials** (the Cataclysm half is void since it left): add `cataclysm:black_steel_ingot/nugget/block` to `c:ingots|nuggets|storage_blocks/steel`, and
  `cataclysm:ancient_metal_*` to the bronze tags, so Almost Unified folds them; add `c:ingots/scorchsteel` for
  `exile_frontier:scorchsteel_ingot` (the Eye of Monstrous needs it, or that recipe has no input); check that
  `oritech:biosteel_ingot` should be in `c:ingots/steel` (it is today); turn on Almost Unified's loot unification so the
  `c:` tag entries in loot drop the one item.
- **gear**: Enderite (8, outer-End ore, trait Displace) and the Hushed echo shard trait (6) replace the Cataclysm
  materials (#541); modifiers Venom (Naga Fang), Frostbreath (Frostmaw), Thousand Metals (Wroughtnaut), Solar Flare (Umvuthi), Earthrend
  (Sculptor), Rallying (Umvuthana masks); the gear roll for loot chests (hook 4).
- **vanilla**: Incendium overrides `minecraft:entities/wither` (it drops a named netherite sword), `entities/ghast`,
  `entities/silverfish` and every `blocks/*_log`; LTAB overrides `minecraft:chests/abandoned_mineshaft`,
  `bastion_treasure`, `buried_treasure`, `village/village_cartographer` and both fishing tables (adding Create items);
  Nullscape overrides `blocks/amethyst_block`; Incendium also replaces vanilla's comparator, dispenser, dropper, lever,
  observer, piston and repeater recipes. All are `minecraft:` files, so they are yours. Vanilla potions in these tables
  were left as they are (your call with alchemy). (The Ignitium altar request left with Ignis.)
- **late-tech / storage**: withdrawn (R3: the AE2 controller keeps the Nether Star; Withering is gear's modifier, from a wither skeleton skull).
- **create-core**: remove `create:potion_of_luck1` (LTAB's Luck IV mixing recipe; it sits in `create:`'s namespace).
- **world generation**: hooks 2, 3 and 7; the ring review below; strongholds at Act 4 (Frontier ring minimum, matching vanilla); the batch edit list at the end of these notes.
- **food**: food-table rows for the crab meat, lionfish and Luminous Jelly are in Core's `foods/`; adjust as you like.

## Ring review (PR #105, `rings/overworld.json`)

**Acts per ring.** The draft fits the ladder with one shift. Wake (0 to 600) = Act 0. Settling (600 to 1,500) = Acts 1 to 2.
Frontier (1,500 to 2,700) = Acts 3 to 4. Hardlands (2,700 to 3,900) = Act 5 only: it is where every Overworld boss of
Act 5 now lives (Ancient Remnant, Maledictus, Frostmaw, Umvuthi, the Sculptor). Act 6 is the Deep Dark, which is
under every ring, so Act 6 needs no ring of its own. Outlands (3,900 to 5,000; world generation renamed it, Acts 7 to 9) = the Harbinger's factory (Act 7). Mark the Hardlands "5 to 6" with Act 5 as its bosses' act.

**Biomes in the wrong ring for what sits on them.**
- `minecraft:savanna` is in Settling, but Umvuthi's groves and Cataclysm's koboletons spawn on any `#c:is_savanna`. I moved
  the grove to Hardlands savannas by config and cut the koboleton's drops to Act 1; no ring change needed.
- `minecraft:desert` is in Frontier (Acts 3 to 4), which suits YUNG's desert temples, but Cataclysm's Cursed Pyramid is Act 5:
  I retagged it to Terralith's unlisted deserts (ancient sands, desert spires, desert canyon, gravel desert), which the ring
  file allows only from Hardlands out. Keep those four out of any inner ring.
- `minecraft:stony_peaks` and `jagged_peaks` (Frontier) match `#c:is_mountain/peak`, the Sculptor's default; whitelisted to
  Hardlands peaks instead.
- `minecraft:snowy_plains` (Hardlands) is right for the Frosted Prison and Frostmaw.
- `minecraft:mushroom_fields` in Reaches is fine (no boss content there).
- Oceans, beaches and caves are ring-agnostic by design, which puts the Sunken City, Acropolis, monuments, the Naga, deeplings
  and the amethyst nest anywhere: hook 2 fixes structures; mobs are levelled by Exile Core's monster level.

**The four Reaches as quadrants of the outer ring?** The design makes each Reach a whole dimension of Nether or End size,
with three or four biomes, a citadel, eight to twelve mobs and its own ores (whats-in-the-pack.md "The four Reaches"). A
quadrant of a 1,100-block ring is about 3 million square blocks before the Voronoi wander, a fraction of one Nether, and it
would share Overworld climate, sky and mobs. Recommendation: keep the Reaches as dimensions (Act 10). Use the outer ring's
four quadrants for each Reach's **gate**: the Gearward's kinetic gate in the windswept and skyland quadrant, the Kiln's foundry
gate by the volcanic crater and caldera, the Stormwire's power gate in the cloud forest and haze mountain, the Prism's optics
gate in the amethyst canyon and mirage isles. That gives the outer ring its Act 10 purpose without shrinking the Reaches.
This is design call 1 below.

**Frontier's Dissonance and the Starfall craters.** Neither belongs in the outer ring. The Dissonance is Act 2 (the Splinter
Matriarch, Shardglass) and spreads slowly, so it should start in the Settling ring (its seeds there) and creep outward,
faster after the Second Starfall. Starfall craters are Act 1 events after the Tolling Ring; place them in the Wake and
Settling rings, with the Second Starfall (Act 9) allowed to drop them anywhere, including the Outlands ring.

## Design calls

1. **Reaches: dimensions or quadrants of the outer ring.** Settled by world generation (22df525): the Reaches are Act 10
   dimensions and the outer ring is the Outlands (Acts 7-9). Applied here: the Harbinger's factory is the Outlands' boss
   content; the four Reach gates may sit in its quadrants.
2. **Mowzie's boss gear: cut or keep as boss charms.** The ice crystal, Sol Visage, Earthrend Gauntlet and staves are each a
   unique verb. Options: (a) cut, carry each idea on as a Tinkers modifier (rule 6); (b) keep them as non-Tinkers boss
   trophies. Recommend (a). Default applied: cut, and the gear family is asked for the modifiers.
3. **Cataclysm accessories** (Belt of Beginner, Sticky Gloves, Blazing Grips, Berserker Soul Amulet, Ring of Grudged, Chain
   of Soul Binding, Vitality Ankh, Necklace of the Desert, Unbreakable Skull, Sandstorm in a Bottle, the Elokosa paws).
   They overlap the "our own accessories" plan. Options: (a) keep them as found accessories of their act in Curios slots;
   (b) cut them for ours. Recommend (a) until ours exist. Default applied: kept.
4. **Black steel and ancient metal.** Options: (a) merge into steel and bronze; (b) keep each as its own Tinkers material.
   Recommend (a): neither brings a verb. Default applied: merged (needs the materials family's tags).
5. **Terralith structures off.** #40 already says so; recorded here because it also drops Terralith's spires and glacial
   huts, which fit the look. Default applied: off; world generation may want a few back as our own ruins.

## Wave 2

- **Requests done.** Vanilla's `desert_eye` and `abyssal_sacrifice` emerald inputs swapped for the act's coin (both
  recipes, gen_recipes.py); `terralith:dispenser_alt` removed (one of Terralith's 6 removals); Mowzie's `thatch_block`
  merged into `quark:thatch` (recipe removed, block drops `quark:thatch`, ledger `rb`); monuments moved to Act 5 so the
  Elder Guardian is an Act 5 boss; YUNG's strongholds and fortresses moved to Act 4 to match vanilla's tables.
- **R3 applied.** No AE2 change from bosses. The AE2 controller keeps the Nether Star; Withering is gear's modifier,
  now from a wither skeleton skull, and Cursed is cut (Cataclysm left, #541).
- **Dead King and Echo of Tyros (magic's request).** Their loot tables are in `irons_spellbooks`, magic's namespace, so I
  did not write them. Ledger hook rows `mob:irons_spellbooks:dead_king` and `mob:irons_spellbooks:fire_boss` (Act 5) record
  the cores. Pools for magic to paste into `irons_spellbooks/loot_table/entities/`:
  - `dead_king.json`, add:
    `{"rolls":1,"entries":[{"type":"minecraft:item","name":"tconstruct:necrotic_bone","functions":[{"function":"minecraft:set_count","count":{"min":4,"max":8}}]}]}`,
    `{"rolls":1,"entries":[{"type":"minecraft:item","name":"exile_commons:sapphire_bead","functions":[{"function":"minecraft:set_count","count":{"min":8,"max":14}}]}]}`;
    keep arcane essence. The core and the Tinkers trophy part wait on hook 1.
  - `fire_boss.json`, add:
    `{"rolls":1,"entries":[{"type":"minecraft:item","name":"tconstruct:blazing_bone","functions":[{"function":"minecraft:set_count","count":{"min":4,"max":8}}]}]}`,
    `{"rolls":1,"entries":[{"type":"minecraft:item","name":"irons_spellbooks:pyrium_ingot","functions":[{"function":"minecraft:set_count","count":{"min":2,"max":4}}]}]}`,
    `{"rolls":1,"entries":[{"type":"minecraft:item","name":"exile_commons:sapphire_bead","functions":[{"function":"minecraft:set_count","count":{"min":8,"max":14}}]}]}`;
    keep `betrayer_signet`. No interim core: magic merged cinder essence into blaze powder in wave 3, and blaze powder is
    an Act 4 commodity, not a trophy, so Tyros's core waits on hook 1 (boss cores) like the Dead King's.
- **Holes:** `check_holes.py --family bosses` reports zero.
- **Generator:** `tools/progression/generators/bosses/` (`gen_loot.py`, `gen_recipes.py`, `gen_ledger.py`, `lt.py`); run
  gen_loot, gen_recipes, gen_ledger from the repository root.

## Ring edits to overworld.json

For `mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json` (Outlands naming, 22df525):

1. `_comment`: give the act mapping as wake 0, settling 1-2, frontier 3-4, hardlands 5-6, outlands 7-9 (Reaches are Act 10
   dimensions, not a ring).
2. `hardlands` land biomes: add `terralith:ancient_sands`, `terralith:desert_spires`, `terralith:desert_canyon`,
   `terralith:gravel_desert` (Cursed Pyramid, Ignis's Act 5-6 desert), `terralith:wintry_lowlands`,
   `terralith:snowy_shield` (Frosted Prison), `terralith:savanna_badlands`, `terralith:savanna_slopes` (Umvuthi's grove).
   Anchor at least one of each group so the three bosses are guaranteed.
3. `outlands`: keep its current biomes unchanged; the Ancient Factory's `has_structure` tag (Harbinger) lists them.
4. `settling`: when Frontier registers a Dissonance biome, add it here (it starts in Settling and spreads outward). No such
   biome exists yet (Frontier has only `exile_frontier:verdigris_wilds`).
5. Starfall craters: Wake and Settling only for the first Starfall; the Second Starfall (Act 9) may use any ring.
6. Proposed minimum rings (a new `rings/structures.json`, or wherever world generation keeps structure rings):
   `cataclysm:sunken_city` outlands; `cataclysm:acropolis` hardlands; `cataclysm:amethyst_nest` settling;
   `minecraft:monument` and YUNG's monuments hardlands; strongholds frontier (Act 4, matching vanilla's tables);
   `mowziesmobs:wrought_chamber` frontier; `cataclysm:ancient_factory` outlands.

## Wave 3: consolidation

`consolidate.py` listed 13 lookalikes and 1 chain for bosses; after this wave it lists 4 lookalikes, 0 chains, 0 deadends,
and each is handled below. Generators: `gen_loot.py` (`DECOR_MERGE`, Coral Golem), `gen_recipes.py`, `gen_ledger.py`.

**Merged (11).**
- Cataclysm's lone pillars go into Chipped's pillar sets (pillar, top, curly, fine, ornate): `blackstone_pillar`,
  `end_stone_pillar`, `obsidian_pillar`, `stone_pillar`. `polished_sandstone` (structure-only, no recipe) goes into
  `chipped:polished_sandstone`. Chipped owns chisel variants and has the fuller family.
- Cataclysm's stone tiles set (`stone_tiles`, `_slab`, `_stairs`, `_wall`) goes into Supplementaries'
  (`supplementaries:stone_tile*`). It is the same four-block set; Supplementaries' is in more recipes (bricks to tiles at the
  stonecutter).
- For all 9 decor merges: the recipes that make the loser are off (12 recipes), and the block drops give the survivor
  (slabs drop 2 when double), so Cataclysm structures and old worlds hand out the survivor.
- Crystallized Coral and Crystallized Coral Fragments go into the Coral Chunk (the coral fold below).

**Folded (1 chain, 2 routes into 1).** The Leviathan's summon had two recipes: one with Coralssus's Coral Chunk, and one
with Crystallized Coral (4 Coral Golem fragments). That is one job with two routes at one act, and the craft step adds no
verb. Now:
- `abyssal_sacrifice2` (Coral Chunk) is the one recipe; `abyssal_sacrifice` is off.
- The Coral Golem drops a Coral Chunk 1 time in 4 (the same rate as four fragments), and looting raises it.
- For old items, the fragment recipe now makes a Coral Chunk from 4 fragments, and 1 Crystallized Coral converts to 1 Coral
  Chunk.

**Cut (0).** Wave 1 already cut every Cataclysm and Mowzie's gear piece, the templates and the fusion anvil, and wave 2 cut
Mowzie's thatch.

**Kept, with reasons.**
- `cataclysm:obsidian_bricks`, `polished_obsidian`, `polished_end_stone`: same name as Chipped's, but Cataclysm's are the
  fuller family. Each has slab, stairs and wall (obsidian bricks also chiseled and trap bricks), and Cataclysm's
  structures place them. Chipped's are lone blocks. Request below.
- Music discs: each is a different song and a boss trophy (9 Cataclysm, 1 Mowzie's). Same name, different job.
- `cataclysm:quartz_brick_wall` against `ae2:quartz_brick_wall`: AE2's is certus quartz bricks, a different stone and look.
- `cataclysm:chiseled_stone_brick_pillar`, `purpur_wall`, `purpur_tiles*`, `chiseled_purpur_block`, `prismarine_brick_fence`
  and `_wall`, the chorus wood set, frosted stone bricks and the Azure Seastone family: no twin anywhere in the pack; they
  complete vanilla families or are boss-structure stone.
- Lootr's suspicious sand and gravel share the names Sand and Gravel. They are Lootr's per-player archaeology blocks, a
  different job, and are never offered.
- Mowzie's five Elokosa paws: one charm per moon phase, each active only on its own phase. They are a set, not duplicates.
- Terralith adds no blocks or items (the index has none), so there is no Terralith decor to merge; its 6 recipes are already
  off. Incendium, Nullscape, Amplified Nether, Tectonic, Lithostitched and YUNG's add no decor blocks.
- Beyond the script I found no second wrench, meter or guide book, and no other two-route recipe, in these mods.

**Requests.**
- **decor (Chipped):** hide `chipped:obsidian_bricks`, `chipped:polished_obsidian` and `chipped:polished_end_stone`, with
  `cataclysm:obsidian_bricks`, `cataclysm:polished_obsidian` and `cataclysm:polished_end_stone` as replaced_by (the WAVE3
  rule that hides Chipped copies of other blocks; Cataclysm has the fuller family). Also consider merging
  `dndecor:stone_pillar` and `dndecor:blackstone_pillar` into Chipped's, as bosses did with Cataclysm's.
- **decor (Supplementaries):** none needed; its stone tiles stay as the survivor.
- **magic:** noted: Tyros has no interim core now that cinder essence is blaze powder. Hook 1 gives both of Iron's bosses
  their cores.

## Legendary Monsters

Legendary Monsters 2.2.4 (`legendary_monsters`, NeoForge 1.21.1) adds 13 structures with side bosses and mini-bosses from
Act 2 to Act 8. None is a ladder rung and none drops an act-opening core. As with Mowzie's, each boss on act N is fought
with act N-1 gear: its locator eye needs act N-1's material. All generated files come from
`tools/progression/generators/bosses/legendary_monsters.py`, which writes `datapacks/exile-progression/data/legendary_monsters/`
(123 files). Ledger rows are at the end of `ledger/bosses.csv`, and the config is `pack/config/legendary_monsters-common.toml`.

**What was checked (from the jar).**
- All 277 items and blocks, the 36 mob entities (counting the Obliterator's two clones) and the 13 structures, with their
  biome tags and structure sets.
- All 76 loot tables (28 entity, 8 chest and the Ender Anchor's block table are overridden), the 158 recipes (64 off, 13 rewritten, 81 kept),
  the 4 biome modifiers, and the `c:entity_type/bosses` tag (the Obliterator, Cumulonimbus and the Possessed Paladin).
- Config: the mod registers one spec, `ModConfig$MobConfig`, as COMMON. Key names were read from the class bytes. The mod
  has no key for party scaling or block griefing: boss block breaking follows the `mobGriefing` game rule.

| Act (band) | Boss or mini-boss | Where (ring) | Summon or gate | Drops: what it unlocks |
| --- | --- | --- | --- | --- |
| 2 (12-20) | Ancient Guardian (mini); Ambusher and Spiky Worm mobs | Ancient Stronghold, Settling dark forests and taigas | Eye of Many Ribs (iron) | silver, lead, silver coins |
| 3 (20-28) | Dune Sentinel (mini); the Bomber roams deserts | Ruined Pyramid, Frontier deserts | Eye of Sandstorm (electrum) | bronze, silver coins |
| 3 | Cumulonimbus (boss); Hovering Hurricane and Stratling | Cloudy Temple, Frontier peaks and cherry groves | Eye of Air (electrum) | bronze, lapis, silver coins, disc "Advance" |
| 4 (28-36) | Overgrown Colossus (mini) | Mossy Temple, Frontier jungles | Eye of Moss (bronze) | steel, moss, silver coins |
| 4 | Lava Eater (mini) | its nest, Nether wastes and Incendium volcanic deltas | Eye of Magma (bronze) | blaze rods, magma cream, silver coins |
| 4 | Warped Fungussus (mini) | its nest, warped forests (spacing 24) | none | warped wart, shroomlight, a few silver coins |
| 5 (36-45) | Frostbitten Golem (mini) | Frostbitten Temple, Hardlands snow forests | Eye of Frost (steel) | cobalt, packed ice, gold coins |
| 5 | Skeletosaurus (mini) | Skeletosaurus Nest, Nether | Eye of Bones (Scorchsteel) | dinosaur bones (Skeletosaurus Egg: a Skeloraptor mount), cobalt, netherite scrap, gold coins |
| 6 (45-55) | Withered Abomination (mini) | Soul Fortress Remains, Nether | Eye of Soul (cobalt) | diamond, gold coins |
| 7 (55-65) | Possessed Paladin (boss); the Haunted Knight and Guard duo, the Beheaded and Resurrected Knights (minis); Fractured mobs | Collapsed Kingdom under the Outlands (the Harbinger's old slot) | Eye of Ghost (echo shard) | nickel, certus, gold coins, disc; the knights drop the Somber Key halves |
| 8 (65-75) | Chorusent (mini); Choruslings | Ancient Tower Remains, the End | Eye of Chorus (nickel) | platinum, chorus fruit, diamond chips |
| 8 | Shulker Mimic (mini) | Shulker Tower, the End | Eye of Shulker (nickel) | shulker shells, platinum, diamond chips |
| 8 | Annihilation Pursuer (mini); Flameborn, Flame Drifter and Wandering Eye mobs | Space Station, the End | Eye of Annihilation (nickel) | Eye Crystal, platinum, diamond chips |
| 8 | The Obliterator (boss) | Space Station | an Eye Crystal in the Teleport Machine | platinum, diamond chips, disc |

**Data pack.**
- *Loot.* Every mob table is rewritten by hand except the Fractured Apostle's (book and paper). Each drop has its own
  player-kill pool, plus a money pool by worth (it grows with the boss's act; the coins follow the amount, never the act). Crafting drops whose only
  use was cut gear become the act's material, given as `#c:` tags.
- *Chests.* All 8 chest tables are rewritten by the bosses rule set: gear, templates and horse armour become the act's
  material, emeralds become coins, experience bottles go, and discs move to their bosses. Enchanted golden apples stay
  only in the Act 7 chests. The unused `abandoned_crypt` table is kept in line.
- *Recipes.* 64 recipes are off: every weapon, armour piece, shield, tool and smithing template, the Enderitium chain, the
  summoners and the Totem of Moss, the warpers, the Ender Anchor, the Tesseract, the Bottle of Annihilation, the
  cut-drop conversions, the shard route to chiseled sandstone and the enderstone self-smelt.
  - The 12 eyes keep their themed item and now need act N-1's material (pattern ` # / MEM / # `).
  - The Annihilation Lantern is now 2 enderstone and 2 eyes of ender, making 4.
  - The decor sets, Soul Candle, Skeletosaurus Egg and Somber Key keep the mod's recipes.
- *World.*
  - Seven structure biome tags are replaced with ring biomes. Terralith ids are listed with `required: false`.
  - Enderitium ore no longer generates (`neoforge:none`). The enderstone deposit stays.
  - Warped Fungussus nests are spread to spacing 24 and separation 12 (the mod's are 7 and 5).
  - The Ender Anchor placed in the Space Station breaks to cobbled enderstone.

**Config (fair fights).** Projectile immunity is off for every mob that has the key, including the Obliterator's first
phase, and Cumulonimbus now takes projectile damage. Ranged is a combat class, and a boss that silently ignores arrows
reads as cheating. Damage caps, phase resets, the leash home and the Obliterator's anti-air check stay as the mod sets
them: each is visible and has an answer. The Somber Key's damage multiplier is 0, so it is a key and not a weapon (check
this in game).

**Cuts.**
- All gear (rule 6), with Tinkers modifier candidates for the gear family:
  - Axe of Lightning: Thunderstrike. The Great Frost: ice spikes. Frostbitten Shield: Rime (freeze on block).
  - Shulker Shield: levitate the attacker. Chorus Blade: Blink. Mossy Hammer and Chestplate: Overgrowth.
  - Monstrous Anchor: Anchorfall (leap and stun). Fiery Jaw: fire breath and push. Fiery Boots: fire trail.
  - Soul Great Sword: a healing AoE parry. Withered Scythe: a reaping charge. Withered Ribcage: wither thorns.
  - Dinosaur Bone Club: a shockwave ring. Golden Halberd: Bleeding. Atom Splitter: a beam.
  - Wand of Clouds and the Tesseract: Iron's Spells spells instead.
- Enderitium: replaced by platinum, because it has no verb (material-roles C9).
- Summoners and the Totem of Moss: summoning is Iron's Spells'. The Guard, Knight and Mossy Golem are cut with them.
- The entity warpers (travel), the Ender Anchor (a second respawn anchor) and the Tesseract.
- The guide book and spawn eggs are hidden. The Teleport Machine stays as the Space Station's piece.

**Hooks.**
- The Stratling's trades are hardcoded (diamond, an emerald block, enchanted books, the Cloud Rod and the disc). An Exile
  Core hook must replace or block them.
- Party-size health scaling: the mod has no key, so Exile Core's `combat/PartyScaling` scales its bosses
  (`#exile_core:party_scaled`, DESIGN-CALLS bosses 8).

**Near-collisions.**
- Cumulonimbus and the Gale Orrery (rung 5) share a storm theme, but the verbs differ: laser, charge and falling clouds
  against finding the lee.
- The Overgrown Colossus and the Mossback Engine (Act 3) share moss. They are kept an act apart.
- The Frostbitten Golem and Frostmaw are both Act 5 ice. Frostmaw keeps the open snow, and the temple takes the snow
  forests.
- The Obliterator's damage adaptation reads like Resonance's Hollow counter.
- Not yet checked: whether the Lava Eater overlaps the Foundry Keeper's quench verb.

**Requests.**
- *gear:* the modifier candidates above.
- *decor:* done (#642). The polished diorite pillar is hidden for Create's palette pillar and chiseled diorite for
  Stoneworks' (their six recipes are off); the ancient dripstone set and the Soul Candle have no twin and stay.
- *food:* done (#642): Infected Chorus Fruit has a poisoned fruit row (`exile_core/exile/foods/legendary_monsters.json`).
- *materials:* note in `material-roles.md` that Enderitium is cut for platinum (C9).
- *taxonomy:* Systema rows for the 36 mobs (proposed in the hand-off report; not written here).

## 2026-11-29: structure mods (Dungeons and Taverns, Explorify, Trek, Moog's Voyager Structures)

The bosses family owns structure mods. These four have no items or blocks of their own, so coverage is clean by
construction; every structure, loot table and notable mechanic still has a row (398 rows, `mod` = namespace). The
generator is `tools/progression/generators/bosses/structures/gen_structs.py` (its README says how to run it); it reads every structure, set, template pool and `.nbt` template
from the jars and reuses the vanilla family's loot rules (`generators/vanilla/vanilla_loot.py`).

**What was checked.** 389 structures (D&T 96 with its three `minecraft:` ones, Trek 133 plus 7 `minecraft:` overrides,
Explorify 23, Moog's 130), their sets and spacing, their biomes resolved through every jar's tags to rings
(`rings/overworld.json`; water biomes count only when a structure has no land biome, since they follow the land's climate),
the loot tables, spawners, entities and traders inside their templates, and every `minecraft:` path they ship.

**Acts.** A structure's act is its earliest ring's act (Wake 0, Settling 1, Frontier 3, Hardlands 5, Outlands 7); Nether
structures Act 4 (D&T's Nether Keep and Piglin Donjon 5), End 8. Ring floors, written as a biome tag
`<ns>:exile_ring/<path>` (the structure's own biomes from that ring outward, optional entries) and the structure pointed
at it:

| Structure | Act | Floor |
| --- | --- | --- |
| Combat shrine tiers 1 and 2, shrine tower | 1, 2, 2 | Settling |
| Combat shrine tiers 3 and 4, Creeping Crypt, Toxic Lair, Badlands miner outpost | 3, 4, 3, 3, 3 | Frontier |
| Combat shrine tier 5, Lone Citadel, Stray Fort | 5 | Hardlands |
| Illager camp, hideout and manor, witch villa | 1, 2, 2, 2 | Settling |

Oceans and caves pass any biome filter, so these wait on hook 2 (rows say `hook`): Trident Trial Monument Act 5
(Hardlands), Conduit Ruin Act 2 (Settling), Trek's Sunken City Act 3 (Frontier); D&T's undead crypt, underground house
and deepslate camp sit under every ring and are held to Act 1 like YUNG's dungeons (hook 3).

**Duplicates cut (one structure per job; set entries removed or the set at frequency 0).**
- Villages, Ian's "villages off": Trek's eight and D&T's birch, jungle and swamp villages. Vanilla villages stay until
  Commons settlements generate (#131).
- Wells (D&T 6, Trek 3, Moog's 15) to our Old Well; witch huts (D&T mangrove, Explorify mangrove, Trek witch tower) to the
  Hedge House; igloos (Moog's 3, Trek igloo village) to the Trapper's Lodge; outposts (Trek desert and jungle outposts and
  its four `minecraft:pillager_outpost_*`, Moog's small pillager tower) to the Hollowed Watch; pyramids (Trek's two,
  Explorify badlands) to the Reliquary; campsites (Explorify, Moog's 3, Trek 5) to the Cold Camp; apiaries (Trek beehive
  house, Moog's bee dome, D&T bee-keeper remnant) to our Apiary.
- Kept the better of two: D&T firewatch towers over seven lookout towers; D&T taverns over Explorify's; D&T End ship over
  Explorify's wreck; D&T crypts over Explorify's mausoleum; D&T graveyards over Trek's; Moog's stalls over Trek's; vanilla
  shipwrecks over Moog's small ship; YUNG's jungle temples over Trek's Maya temple; D&T's manor and the vanilla mansion
  over Trek's pillager mansion; YUNG's strongholds over Trek's `stronghold_big`; YUNG's dungeons over Trek's eight
  monster rooms.
- Moog's 17 static and dead trees (Dynamic Trees owns trees), three floating islands (worldgen rule 2), Moog's crimson
  enchanting-table shrine (the table is held back).
- Kept for the Lens tour: Trek's medium and rare sets (75 now adopted as landmarks, #158), D&T's shrines, crypts, Nether
  and End sets, Explorify's settlements, ruins and supply caches, Moog's houses, lanterns, log piles and novelties.

**`minecraft:` collisions and who wins.** World data packs load above every mod jar, alphabetically (exile-ores,
exile-progression, exile-world); between jars, mod order decides, which is not fixed.

| Path | Theirs | Ours | Winner |
| --- | --- | --- | --- |
| `structure_set/villages` | Trek adds 7 villages | exile-world lists only vanilla's 5 | exile-world (data pack); Trek's villages also get `biomes: []` in `trek:` so it holds as mod data too |
| `structure_set/pillager_outposts` | Trek, frequency 0.2 plus 6 variants | Exile Wilderness (mod), frequency 0 | mod order: request a copy in exile-world; Trek's desert and jungle outposts get `biomes: []` |
| `structure_set/end_cities` | Trek, vanilla 20/11 | none; Nullscape's 26/18 | mod order: request |
| `structure_set/strongholds` | Trek adds `stronghold_big` | none | Trek: request a reset |
| `structure/pillager_outpost`, 4 new outpost structures and 9 template pools | Trek | outposts off (frequency 0) | inert while the set is off |
| `placed_feature/monster_room(_deep)` | Trek, count 0 | none | Trek; harmless (YUNG's dungeons) |
| `structure/village_taiga`, `structure_set/woodland_mansions` | D&T widens biomes, adds its manor | none | D&T; fine |
| `tags/enchantment/{treasure,on_mob_spawn_equipment}` | D&T adds its enchantments | exile-progression `replace: true` | ours: D&T's drop out (wanted) |
| `tags/function/load` | D&T | exile-world | merge: both run |
| 19 `loot_table/chests/...`, `archaelogy/...` | D&T new paths | none | D&T: act fixes requested (below) |

**Loot.** 325 of the 390 tables change (D&T 204, Trek 89, Moog's 29, Explorify 3); the rest were clean. Rules: vanilla
gear to Tinkers casts (387), emeralds to coins at 100 copper an emerald (145), XP bottles to copper coins (33), enchanted books to
books (127), brewed potions dropped (200), out-of-act materials swapped down the vanilla chain (353) or dropped when the
ledger puts them above the act (205), hidden or cut items dropped (87, arrows among them). Casts follow the ledger: sand
casts from Act 1, gold casts from Act 2 (82 gold casts became sand; Act 0 tables lose the slot). Mob equipment tables are
emptied, as the vanilla family does for trial chambers. Trial keys and D&T's keyed vault keys stay at any act (they open
the structure's own vaults); exploration maps stay. No new coin pools.

**Hooks (each can become an issue).**
8. **Commons trades for structure traders.** What: D&T's tavern quest trader and remnant villagers, Trek's trader camps and
   trading posts sell for emeralds. Where: Exile Commons townsperson and caravan merchant (#25, #26, #29). Done when their
   trades use coins or are replaced by Commons merchants.
9. **Placed cut blocks and fixed gear.** What: templates place crafting tables, furnaces, brewing stands, enchanting
   tables, emerald and diamond blocks, and armour stands or item frames holding vanilla gear. Where: a Core
   structure-template pass or processor lists per mod. Done when a Lens tour of each finds none.
10. **Hook 2 entries:** `nova_structures:trident_trial_monument` hardlands, `nova_structures:conduit_ruin` settling,
    `trek:overworld/rare/sunken_city` frontier.

- **world generation:** `datapacks/exile-world/data/minecraft/worldgen/structure_set/pillager_outposts.json` at frequency 0
  (today only Exile Wilderness's mod copy holds it against Trek's); `strongholds.json` back to vanilla's single entry;
  `end_cities.json` pinned to Nullscape's 26/18; hook 2 entries above; `minecraft:stronghold_big` and the four
  `minecraft:pillager_outpost_*` structures from Trek given `biomes: []`; decide whether Trek's Terralith-only biome tags
  should include Exile Frontier's biomes (#573).
- **vanilla:** take the 17 D&T `minecraft:` tables (mansion, fortress, jungle and swamp village houses, archaeology); the
  rewritten files are in `tools/progression/generators/bosses/structures/request_minecraft_loot/`. Also: `vanilla_loot.py` gives gold casts from
  Act 1 and sand casts at Act 0, while the ledger puts them at Acts 2 and 1.
- **gear:** Tinkers modifiers to carry D&T's player enchantments (ghasted, gravity, outreach, photosynthesis, wax wings,
  antidote, traveler), if any are worth keeping.
- **docs and roster:** verdicts for the four mods in `pack/ROSTER.md` and `docs/worldgen.md` (#573 item 7); adopt D&T's,
  Explorify's and Moog's larger structures in `landmarks/adopted.json` (#158).

**Lens tours (checks to run in game).**
1. Every kept structure against the palette and "no floating junk": D&T, Trek medium/rare, Explorify, Moog's (#569, #573).
2. `/locate structure trek:village/plains` and `nova_structures:village_birch` find nothing; vanilla villages still do.
3. `/locate structure minecraft:pillager_outpost` and `trek:overworld/medium/desert_outpost` find nothing.
4. A shrine survey: no combat shrine in Wake; tier 5 only past 5400 blocks.
5. Spacing: no Trek or D&T structure inside the Foundry's 512 blocks (none is in `exile_frontier:allowed_near_foundry`),
   and Trek's sets (24/30/48/16/96 chunks) do not crowd YUNG's or D&T's.
6. Open one chest of each D&T, Trek and Moog's table kind through Lootr: no vanilla gear, emeralds, XP bottles, enchanted
   books or brewed potions; coins only where emeralds were.

**Design calls (default applied).**
- D&T's birch, jungle and swamp villages: cut with Trek's under "villages off" (default), or keep as vanilla-village
  variants until Commons settlements.
- Coins: only emeralds and XP bottles become coins in these tables (default); the vanilla family also adds a coin pool to
  every chest, which here would mean about 300 more coin sources.
- Mob equipment in D&T's shrines, citadel and keep: emptied like trial chambers (default), or Tinkers gear once hook 4
  lands.
- Trek's many snowy and icy pieces resolve to Wake through broad biome tags (Terralith shrublands); kept at Act 0
  (default) rather than floored to Hardlands. The Lens survey decides.

## 2026-12-01: weave pass, the purpose audit's structures (#1403)

The purpose audit (`tools/progression/check_purpose.py`) listed 177 structures of this family with no job. All are
settled in `ledger/bosses.csv`:

- **Scenery on purpose** (`verb:` on the row): Moog's log piles, lantern posts, boulders, statues and follies (35),
  Explorify's two guide posts, six common Trek scraps, three D&T remnants, Create LTAB's cave rig and jungle well
  (salvage sites: their Create parts are Act 0 to 1), four of Moog's End landmarks, and Additional Structures as a
  whole on its glob row (124 of its 198 hold no chest; fitted in #589: chests by ring, sets thinned, 28 sites adopted). `docs/worldgen.md` "Storytelling through
  the world" wants this set dressing.
- **Additional Structures duplicates cut** (rule 1, one structure per job, as the 29 Nov pass cut the same kinds
  from Moog's, Trek, Explorify and D&T): its wells (to our Old Well), camps (Cold Camp), the two small pyramids (the
  Reliquary) and its static palms, dead trees and cacti (Dynamic Trees). Each set is at frequency 0 in
  `datapacks/exile-progression/data/additionalstructures/worldgen/structure_set/` (`wells`, `camps`, `pyramids`,
  `trees`). Not booted.
- **Never generated** (`hide`): `additionalstructures:tomb_4` and `trek:nether/common/nether_pillar` are in no
  structure set.
- **Mowzie's Elokosa**: the jar registers `elokosa_howler` and `elokosa_follower_howler`; the ledger's
  `mob:mowziesmobs:elokosa` named neither, so the follower had no level band. The row is now the follower's. Both
  roll `mowziesmobs:entities/elokosa` (the moon paws).

Open, for an issue each: fixed chest contents that the loot rules can't reach (Goety's Royal Tribute holds a
`minecraft:diamond_hoe`; Moog's lamp chest holds bread and charcoal), Moog's End Manuscript Shrine and Astral
Hideaway with empty chests and bare lecterns, and the same-kind pairs still standing (Additional Structures' villager
statues, rocks, fossils, log scraps and Nether pillars beside Moog's and Trek's; its `meteor` beside Frontier's
craters) stay as set dressing by default: Ian's look at them in game (#589's play-check) is the only thing that would
cut one, as a frequency-0 set like the wells.
