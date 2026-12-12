# One-off generators

The scripts the 15 family auditors wrote on 29 Nov 2026 to produce their ledger rows and data pack files, kept as a
record of how the output was made. They shared one scratch folder, so names collide and some were overwritten mid-run:
treat them as reference, not as a build step. The durable sources are `docs/progression/ledger/*.csv`, the files in
`datapacks/exile-progression/` and the configs; edit those directly, then run `python3 tools/progression/build.py --index DIR --write`.

Known owners: `cc/` create-core; `mat/` materials; `lt/` late-tech; `w/` bosses; `food/` food; `storage-audit/` storage;
`vanilla-family-x7/` vanilla; `magic_*.py` magic; `gen_decor.py` decor; `gen_gear.py` gear; root `gen.py`, `rows.py`,
`rewrites.py` create-power (last writer).

`_wave1/` holds the first-pass scratch scripts from the shared scratch folder (several families' files collided there,
so they are a mixed snapshot, never to be run). Each family's scripts are in its own folder; the sections below say
which are folded (the source), retired (record only) and confirmed (still re-runnable).

## Folded: the generator is the source (#1292, #1293)

These generators reproduce their ledger CSV byte for byte. Edit a row in the generator and regenerate, never the CSV
alone; `--check` writes nothing and fails when the CSV has drifted. `check_folded.sh` runs them all (CI, and
`regen.sh --check` with the index); `ledger_rows.emit()` is the shared write-or-check. A row `pacing.py apply` moves
(notes `paced: ...`) is folded the same way: copy the paced act and level into the generator.

| generator | ledger |
|---|---|
| `twilight/gen_ledger.py` | `twilight.csv` (needs the content index for TF's names: `--index DIR`) |

## Retired: the output is kept by hand (#1293)

On 11 Dec the six family ledgers that were still folded (ars, botania, frameworks, magic, quark, vitae) joined them:
every one had been hand-edited since 7 Dec without the edit being folded back, so `check_folded.sh` failed in CI (#3390).

On 30 Nov every family script was run on a scratch checkout against the sweep's content index. These no longer reproduce
what is committed (or no longer run as written), so a run would undo later edits: the ledgers, the data pack files and
the configs have been hand-edited, pacing-moved and folded into recipe rules since. Each stops at the top with "retired:
edit ... directly" (`ledger_rows.retire()`; importing one for its tables still works). `--force-overwrite` runs it
anyway, to read the diff, never to commit it whole. Edit the output directly, then
`python3 tools/progression/build.py --index DIR --write`. The header comment of each says what a run did.

The big ones: `vanilla/vanilla_ledger.py` (848+/863- lines of vanilla.csv), `nature/nature_ledger.py` (dropped most of
nature.csv), `gear/gen_ledger.py` (60+/338-), `ars/ars_gen.py` (rewrote 21 Ars data pack files, deleted 12 and re-added
293 that `recipe_rules.py` folded).

| folder | retired scripts |
|---|---|
| `_waves/` | `fit_wave3_mods_a.py`, `fit_wave3_mods_b.py`, `fit_wave_1129d.py`, `fit_wave_1129f.py`, `fit_wave_1130_propulsion.py` |
| `aether/` | `gen_aether.py` |
| `ars/` | `ars_gen.py`, `ars_ledger.py` (retired 11 Dec: the CSV was hand-edited since, #3390) |
| `automata/` | `gen_modulargolems.py` |
| `bosses/` | `gen_ledger.py` (retired 29 Nov; `--force`), `fit_dungeons_and_taverns.py`, `gen_loot.py`, `gen_recipes.py`, `legendary_monsters.py` |
| `botania/` | `botania_gen.py`, `botania_ledger.py` (retired 11 Dec, #3390) |
| `brewing/` | `brewing_gen.py` |
| `computers/` | `computers_gen.py` |
| `create-core/` | `gen_core.py`, `gen_dp.py`, `gen_ledger.py`, `gen_ledger2.py`, `wave2.py`, `wave3.py`, `wave3b.py` |
| `create-power/` | `gen.py` |
| `decor/` | `gen_decor.py`, `gen_looks.py`, `gen_macaws.py`, `gen_roofing_stone.py` |
| `depths/` | `gen_depths.py` |
| `fauna/` | `gen.py`, `gen_fauna.py`, `spawns.py` |
| `frameworks/` | `ledger.py` (retired 11 Dec, #3390) |
| `food/` | `build_food.py`, `build_food_delights.py`, `fit_fruits_delight.py`, `fit_goetydelight.py`, `fit_kitchen_mods.py`, `fit_rusticdelight.py`, `fit_ube_miners_incubation.py`, `gen_culturaldelights.py`, `ledger_culturaldelights.py` |
| `gear/` | `gen_ledger.py`, `gen_gear.py`, `wave2_ledger.py`, `wave3_ledger.py`, `wave3b.py`, `wave2_datapack.py`, `wave3_datapack.py` |
| `goety/` | `gen_goety.py` |
| `guns/` | `guns_gen.py` |
| `late-tech/` | `gen.py` |
| `letsdo/` | `gen_letsdo.py` |
| `magic/` | `magic_gen.py`, `spellcraft_words.py`, `magic_ledger.py` (retired 11 Dec, #3390) |
| `materials/` | `gen.py`, `tags.py` |
| `minetorio/` | `gen_minetorio.py` |
| `nature/` | `nature_ledger.py`, `mystical_agriculture.py`, `nature_datapack.py` |
| `nether/` | `gen_nether.py` |
| `pastimes/` | `gen_small_families.py`, `ledger_small_families.py` |
| `quark/` | `core.py`, `datapack.py`, `ledger.py` (retired 11 Dec, #3390) |
| `storage/` | `gen.py` |
| `twilight/` | `gen_loot.py`, `gen_recipes.py` |
| `undergarden/` | `gen_undergarden.py` |
| `vanilla/` | `vanilla_ledger.py`, `act0_thinning.py`, `furnace_cut.py`, `redstone_electric.py`, `vanilla_loot.py`, `vanilla_recipes.py` |
| `vehicles/` | `gen_dp.py` |
| `vitae/` | `vitae_gen.py`, `vitae_ledger.py` (retired 11 Dec, #3390) |
| `warfare/` | `warfare_gen.py` |
| `weathering/` | `gen_weave.py` |

## Confirmed: re-running changes nothing (30 Nov)

These reproduce the committed files byte for byte on the sweep index (they replace their own rows in place with
`ledger_rows.upsert()`, or write files that are still current), so they stay runnable. They have no `--check` yet:
diff after a run. `_waves/fit_wave_1130_clay.py`, `ars/glyph_schools.py`, `bosses/fit_structure_mods.py`,
`bosses/gen_trek.py`, `depths/gen_alexscaves.py`, `fauna/book_lines.py`, `fauna/hostile_book.py`,
`food/fit_kitchen_foods.py`, `food/gen_alex_foods.py`, `food/refine_foods.py`, `twilight/gen_data.py`,
`weathering/gen_dt_leaf_piles.py`, `wiring/wiring_gen.py`. The rest of each folder is tables and helpers the scripts
import (`fauna/fauna_table.py`, `nature/mystical_crops.py`, `food/foods.py`, ...); they write nothing on their own.
