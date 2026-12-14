# Endgame family: notes

Mods: Draconic Evolution 1.21.1-3.1.4.633 (`draconicevolution`, with Brandon's Core `brandonscore` and CodeChicken Lib
`codechickenlib`) and Re:Avaritia 1.4.5 for NeoForge 1.21.1 (`avaritia`), added 2026-12-11 by packwiz (CurseForge), with Avaritia Integration 1.1.1 (`avaritia_integration`, its AE2, Botania, Create, Mystical Agriculture and Tinkers add-ons on, Act 9+: `pack/config/avaritia/integration/load_rules.json`).
MC Endgame (`mcendgame`) is Fabric only and is not in the pack: its loop is rebuilt in Exile Legends as **Haunts**
(Ian's card, 2026-12-11). Calls: [design-calls-endgame-1211.md](../design-calls-endgame-1211.md). Ledger:
[ledger/endgame.csv](../ledger/endgame.csv).

## Placement

| Act | What |
| --- | --- |
| 2 | Haunts: the Haunt Lantern rekindles a cleared delve; omens, magpies, Former Selves (#3240, #3242) |
| 8 | End draconium; fusion crafting (draconium and wyvern injectors); the Energy Core, pylons and crystals; capacitors; the mob grinder |
| 9 | Awakened draconium (the Dragon's heart); draconic injectors; the Chaos Guardian on its island, an optional hunt |
| 10 | Chaos shards open the chaotic tier and the reactor |
| post | **All of Re:Avaritia and Avaritia Integration, the pinnacle** (Ian, 2026-12-14). After the Hollow Star: its Nullium fuses the Neutronium Compressor and the first table, so the singularities, the table chain, Blaze Cube, Crystal Matrix, Neutronium, the collectors and the add-ons' machines all follow the final boss (Engineering 80). The Starseed, fused from every singularity, opens the Recurrence. After the Recurrence: Infinity, its reward and a Tinkers material (#3246), and everything made of it (Engineering 90). Haunts deeper than the cap |

## What the data pack and generator change

- `data/draconicevolution/neoforge/biome_modifier/{overworld,nether}_draconium_ore.json`: `neoforge:none` (End only).
- `data/exile_core/exile/recipe_rules/draconicevolution.json`: the cut gear, modules, dislocators, magnets, spawner,
  disenchanter, celestial manipulator, generator, chest and redstone pieces, by output and id.
- `data/exile_core/exile/recipe_rules/avaritia.json`: Re:Avaritia is Act 9+ (Ian, 2026-12-11); removed are its vanilla-style
  gear, creative items, the 63 `minecraft:` recipes and four others that mint rarities, the chests and the compressed
  tables (no vanilla chest or crafting table), and the recipes the pack makes its own way (compressor, Starseed, Infinity
  ingot). `data/avaritia/recipe/*_table.json` start the table chain at a fusion craft. Engineering gates:
  `exile_core/exile/recipe_skills/avaritia.json` (80, after the Hollow Star) and `avaritia_act10.json` (90, the Infinity tier, after the Recurrence). Both the first table's fusion craft and the compressor's take four Nullium dust, the Hollow Star's drop (2026-12-14).
- `tools/progression/generators/endgame/endgame.py` writes `data/avaritia/singularities/*` (40 pack metals at 4,096
  ingots; the jar's non-pack defaults off) and `data/exile_core/recipe/endgame/{neutron_compressor,starseed}.json`
  (fusion crafting). Rerun it after the metal list changes (a new crop or ingot tag), then `build.py --write`.
- Avaritia Integration: `data/avaritia_integration/tinkering/materials/{stats,traits}/infinity.json` (our stats, trait `exile_tinkers:endless`), Blaze Cube, Crystal Matrix and Neutronium visible at Act 9, `recipe_rules/avaritia_integration.json`.
- Exile Compat's `assets/avaritia/lang/en_us.json`: the Infinity Catalyst is named the Starseed.
- Advancements: Act 8 tab `draconium`, `fusion`, `energy_core`; Act 9 `awakened`, `chaos_guardian`;
  Act 10 `draconic_reactor`, and after the Hollow Star `singularity`, `extreme_table`, `starseed` (all optional).

## Open

- [#3240](https://github.com/cybersicilian/exilecraft/issues/3240) Haunts; [#3241](https://github.com/cybersicilian/exilecraft/issues/3241)
  set pieces (DCSS-style vaults); [#3242](https://github.com/cybersicilian/exilecraft/issues/3242) magpies and Former
  Selves; [#3243](https://github.com/cybersicilian/exilecraft/issues/3243) the last Iteration.
- [#3244](https://github.com/cybersicilian/exilecraft/issues/3244) Hollowing; [#3245](https://github.com/cybersicilian/exilecraft/issues/3245)
  Shielded, Undying, Linked; [#3246](https://github.com/cybersicilian/exilecraft/issues/3246) Infinity as a Tinkers
  material.
- [#3247](https://github.com/cybersicilian/exilecraft/issues/3247) the in-game check (not booted yet), DE's config
  file, the art pass. [#1114](https://github.com/cybersicilian/exilecraft/issues/1114): the compressor now does its
  singularities and fusion its Starseed.
- The Core progression file (`exile/progression/endgame.json`) and the hidden-from-viewers tag need a content index
  run (`tools/progression/index_pack.sh`, then `regen.sh`) with the new jars.
