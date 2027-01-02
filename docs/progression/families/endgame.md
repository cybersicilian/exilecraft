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
| 8 | End draconium; fusion crafting (draconium and wyvern injectors); the Energy Core, pylons and crystals; capacitors; the mob grinder; the Neutronium Compressor and every metal's singularity |
| 9 | Awakened draconium (the Dragon's heart); draconic injectors; the Chaos Guardian on its island, an optional hunt |
| 10 | Chaos shards open the chaotic tier and the reactor; the Starseed, fused from every singularity, opens the Recurrence |
| post | Infinite Potential from the Recurrence, melted and cast into Infinity for Tinkers (#3246); Haunts deeper than the cap |

## The Recurrence

After the first victory, crouch and fit an Infinity Ingot to a side of a woken charger. The west face calls two bosses together in the open arena. The north face gives later bosses an attack from an earlier rung. The east face opens the strongest phases. Start the run at that same charger. Use an empty hand while crouched to recover the ingots between runs.

The arena pays 1, 2, 3 or 5 Infinite Potential for zero, one, two or three challenges. Each melts into enough Molten Infinity for one ingot. The Starseed is spent on victory and returned on a failed run.

A woken, empty charger accepts a Starseed by hand or through its item input after the Archon's Key sets the
pods. The machine uses the same seven fights and consumes one seed per clear. A machine starts the run without a party. The fight waits when its arena stops ticking. A lost or stopped run returns its seed.
Melt each Infinite Potential into 90 mB of Molten Infinity and use the existing
Tinkers ingot cast for one Infinity Ingot. See [#3872](https://github.com/cybersicilian/exilecraft/issues/3872).

## What the data pack and generator change

- `data/draconicevolution/neoforge/biome_modifier/{overworld,nether}_draconium_ore.json`: `neoforge:none` (End only).
- `data/exile_core/exile/recipe_rules/draconicevolution.json`: the cut gear, modules, dislocators, magnets, spawner,
  disenchanter, celestial manipulator, generator, chest and redstone pieces, by output and id.
- `data/exile_core/exile/recipe_rules/avaritia.json`: Re:Avaritia is Act 9+ (Ian, 2026-12-11); removed are its vanilla-style
  gear, creative items, the 63 `minecraft:` recipes and four others that mint rarities, the chests and the compressed
  tables (no vanilla chest or crafting table), and the recipes the pack makes its own way (compressor, Starseed, Infinity
  ingot). `data/avaritia/recipe/*_table.json` start the table chain at a fusion craft. Engineering gates:
  `exile_core/exile/recipe_skills/avaritia.json` (65, Act 9) and `avaritia_act10.json` (75, Act 10).
- `tools/progression/generators/endgame/endgame.py` writes `data/avaritia/singularities/*` (40 pack metals at 4,096
  ingots; the jar's non-pack defaults off) and `data/exile_core/recipe/endgame/{neutron_compressor,starseed}.json`
  (fusion crafting). Rerun it after the metal list changes (a new crop or ingot tag), then `build.py --write`.
- Avaritia Integration: `data/avaritia_integration/tinkering/materials/{stats,traits}/infinity.json` (our stats, trait `exile_tinkers:endless`), Blaze Cube, Crystal Matrix and Neutronium visible at Act 9, `recipe_rules/avaritia_integration.json`.
- Exile Compat's `assets/avaritia/lang/en_us.json`: the Infinity Catalyst is named the Starseed.
- Advancements: Act 8 tab `draconium`, `fusion`, `energy_core`, `singularity`; Act 9 `awakened`, `chaos_guardian`;
  Act 10 `draconic_reactor`, `starseed` (all optional).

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
