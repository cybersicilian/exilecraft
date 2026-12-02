# Undergarden family: notes

Mod: The Undergarden 0.9.6 (`undergarden`, NeoForge 1.21.1, no dependencies). Approved by Ian on 2026-11-29
(`docs/inspiration/2026-11-29-games-and-mods.md`, Part 6: "a deep layer below the deep mine. It needs a rung or act, a
gate and a core"), #331. Ledger: `docs/progression/ledger/undergarden.csv`. Generator:
`tools/progression/generators/undergarden/gen_undergarden.py --index DIR`, where DIR holds `index_jars.py` output for
the jar. It writes the ledger, the data pack files below and `exile_core/exile/foods/undergarden.json`, and reuses the
bosses family's loot rules (`bosses/gen_loot.py`). Bestiary: `bestiary.py` and `bestiary.json` next to it (22 pages in
Exile Core, acts read from the ledger). Systema names: `tools/bestiary/species.csv` (22 rows, 11 new genera).

## Licence

**All Rights Reserved** (Modrinth, read 2026-11-29). packwiz downloads the jar from Modrinth, so we never re-host it.
Configs, data packs and resource packs are ours. No asset of it is reused outside the pack, and the mod keeps its
name in the mod list and credits.

## Act, gate and core

| | What | Why |
| --- | --- | --- |
| **Act** | **4** for the dimension (band 28-36); **5** for its catacombs, the Forgotten and the Forgotten Guardian (band 36-45) | Act 4 is when the deep mine (#321) is worked and steel is made. Its metals (cloggrum, froststeel, utherium) sit at Act 4, and forgotten metal sits beside Act 5's netherite and cobalt |
| **Gate** | The **Catalyst**, now steel, an ender pearl and stone (copper became `#c:ingots/steel`), used on a frame of **deepslate or depthrock masonry**. `undergarden:portal_frame_blocks` is replaced: stone bricks no longer work | You build the way down at the bottom of the deep mine, from the stone found there. Frontier's Nether lockout cancels `PortalSpawnEvent`. The Catalyst makes its portal itself (`UndergardenPortalShape`), so the lockout doesn't touch it |
| **Core** | The **forgotten ingot**: the Forgotten Guardian's drop (custom table: 1-2 ingots, 4-12 nuggets, 4-8 gold coins, one in ten the Relict disc) | It is the layer's prize: an Exile Tinkers material (#616) and the Crumbling Catalyst, a second way home |

The Forgotten Guardian is an Act 5 mini-boss beside the Overworld bosses, not a rung (design call 1).

## Changes

- **All gear cut** (gear rule): cloggrum, froststeel, utherium, forgotten and ancient tools and armour, the battleaxes,
  the cloggrum shield, the slingshot, the spear and the forgotten upgrade template. Recipes are off, and loot tables
  give the table's act materials in their place. Their verbs go to Exile Tinkers (#616): Shatter (froststeel; Chill was Tinkers' Freezing), Rotbane
  (utherium against `#undergarden:rotspawn`), and one for forgotten metal (its tools check `c:bosses`).
- **Enchantments** Longevity, Ricochet and Self Sling go with the slingshot. They are not in the enchanting tags,
  which are `replace: true` lists.
- **Materials kept:** cloggrum (building metal only: bars, tiles, lanterns, the Crumbling Catalyst; design
  call 2), froststeel, utherium, regalium, rogdorium and forgotten metal.
- **Ores:** they are Undergarden-only, so `exile-ores` stays the one Overworld ore table. Its coal, iron and gold ores
  drop vanilla's, which is fine at Act 4. Its **diamond ores are not generated**
  (`placed_feature/undergarden:diamond_ore` places none), because diamond is an Act 6 material. The checker
  (`datapacks/tools/check_datapacks.py`) accepts a placed feature with a count of 0 that names a jar's own feature.
- **Loot overrides:** the catacombs (Act 5), both depleted-mine chests, the forgotten vestige's pot, the mysterious pot
  (diamonds become act materials) and the Forgotten Guardian (custom). The other 19 mob tables and the Denizen camp
  had nothing to change.
- **Foods:** 19 rows in `exile_core/exile/foods/undergarden.json`, copied from the vanilla rows they resemble (stews as
  mushroom stew, the gloomgourd pie as pumpkin pie, raw meat and fish with their 0.1 poison, rotten blisterberries
  and goo as `never`).
- **Building blocks** (grongle, smogstem, wigglewood and ancient-root woods; depthrock, shiverstone, tremblecrust and
  dreadrock palettes) are decor under rule 6. Wood goes to the carpentry bench and stone to the masonry table, at
  Construction 28 (36 for ancient root).
- **The infuser is cut** (rule 1: Botania's mana pool is the pack's one single-item infuser). Its four recipes are
  `botania:mana_infusion` recipes now: utherium from a utheric cluster (3,000 mana), the rogdoric gronglet and the
  Denizen totem stand on a **rogdorium block** (purifying), and the utheric gronglet on a **utherium block**
  (corrupting). So rogdorium keeps a role: it is the purifying catalyst. The pool is Act 3, so nothing moves later.
- **The cloggrum bucket is cut** for `minecraft:bucket` (rule 1, one bucket). It was a second bucket system: water,
  lava, milk and mobs. Virulent mix has its own bucket item.
- **Spawn gear is Tinkers** (design call 6). Tinkers' own mob equipment
  (`datapacks/exile-progression/data/undergarden/tinkering/mob_equipment/`, written from `SPAWN_GEAR`) swaps it
  at spawn. The Forgotten carry a steel-on-bone pickaxe, broad axe, sword or hand axe in place of their forgotten
  and cloggrum weapons, and wear steel plate armour in place of ancient and cloggrum armour. Denizens carry a wooden
  Tinkers sword or hand axe in place of vanilla's, and a stone-tipped Tinkers javelin in place of the spear. They
  throw it through Exile Compat's `DenizenSpears` mixins, since the mod's goal checks for its own spear. Every cut
  Undergarden gear id, the spear included, is in `#exile_frontier:cut_from_drops/undergarden`,
  so Frontier's `CutDrops` strips it from drops. The depths generator's `cut_from_drops` tag includes every family's
  sub-tag.
- **Kept as they are:** utheric
  infection and virulent mix (hazards), Dwellers ridden with an underbean on a stick, Minions built from a carved
  gloomgourd, the Denizen mask (a head-slot cosmetic with no armour), boats and music discs.

## Overlap checked (the one-mod rule)

| Job | Owner | Settled |
| --- | --- | --- |
| Weapons, tools, armour | Tinkers and Apotheosis | All Undergarden gear cut |
| Mob spawn gear | Tinkers' mob equipment | The Forgotten's and Denizens' gear swapped for Tinkers builds; Denizens throw a Tinkers javelin (Exile Compat mixins) |
| Ores | `exile-ores` (Overworld) | Undergarden ores exist only there; diamonds off |
| Single-item infusing | Botania's mana pool | Infuser cut; its recipes are mana infusions over rogdorium or utherium blocks |
| Buckets | `minecraft:bucket` | Cloggrum bucket cut |
| Big dimensions | the Reaches | The Undergarden is a small Act 4 layer, like the Otherside at Act 6 |
| Trading | Exile Commons coins | Stoneborn trades are in code: #617 |
| Underground hazards | the deep mine's firedamp (#321) | Utheric infection is the layer's own hazard, kept |
| Riding | vanilla and Create vehicles | Dwellers are animals, like horses |

## Open

- #616 (landed): Exile Tinkers materials froststeel (Shatter), utherium (Rotbane) and forgotten metal (Homeground); the
  Forgotten's pickaxe and broad axe heads in `SPAWN_GEAR` are forgotten metal. Cloggrum stays a building metal.
- #617: Stoneborn trades in coins and acts; regalium's job.
- Boot test deferred to #632 (boot tests paused by Ian, 2026-11-29).
- A full `tools/progression/regen.sh` from an installed pack. This change took only the Undergarden's outputs from an
  older index: its hidden ids were merged into the hidden tag, and its row into `coverage.md`.
- Style pass: the Undergarden's "Catacombs" share a name with Iron's Spells' Catacombs (the Dead King). Rename one in
  our resource pack.
- In play: the cloggrum bucket (merge it into the vanilla bucket if that can carry virulent mix), the Forgotten's
  tool check, and the Stoneborn.

## 2026-12-01: weave pass (#1403)

The Gwib and the Nargoyle dropped nothing (their jar tables are empty), so neither had a job. Each now has a table
in `datapacks/exile-progression/data/undergarden/loot_table/entities/`: the Gwib drops raw gwibling, 1 to 3, cooked
when it dies burning (the gwibling's own fish, more of it); the Nargoyle drops leather, 0 to 2, as the dweller and
gloomper do. Not booted.
