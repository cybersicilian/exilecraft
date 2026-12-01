# One-off generators

The scripts the 15 family auditors wrote on 29 Nov 2026 to produce their ledger rows and data pack files, kept as a
record of how the output was made. They shared one scratch folder, so names collide and some were overwritten mid-run:
treat them as reference, not as a build step. The durable sources are `docs/progression/ledger/*.csv`, the files in
`datapacks/exile-progression/` and the configs; edit those directly, then run `python3 tools/progression/build.py --index DIR --write`.

Known owners: `cc/` create-core; `mat/` materials; `lt/` late-tech; `w/` bosses; `food/` food; `storage-audit/` storage;
`vanilla-family-x7/` vanilla; `magic_*.py` magic; `gen_decor.py` decor; `gen_gear.py` gear; root `gen.py`, `rows.py`,
`rewrites.py` create-power (last writer).

`_wave1/` holds the first-pass scratch scripts from the shared scratch folder (several families' files collided there,
so they are a mixed snapshot). Each family's current generator is in its own folder: run that one.

## Folded: the generator is the source (#1292, #1293)

These generators reproduce their ledger CSV byte for byte. Edit a row in the generator and regenerate, never the CSV
alone; `--check` writes nothing and fails when the CSV has drifted. `check_folded.sh` runs them all (CI, and
`regen.sh --check` with the index); `ledger_rows.emit()` is the shared write-or-check. A row `pacing.py apply` moves
(notes `paced: ...`) is folded the same way: copy the paced act and level into the generator.

| generator | ledger |
|---|---|
| `ars/ars_ledger.py` | `ars.csv`'s Ars Nouveau rows (the add-ons' rows are `_waves/fit_wave3_mods_a.py`'s and keep their bytes) |
| `botania/botania_ledger.py` | `botania.csv` |
| `frameworks/ledger.py` | `frameworks.csv` |
| `magic/magic_ledger.py` | `magic.csv` |
| `quark/ledger.py` | `quark.csv` |
| `twilight/gen_ledger.py` | `twilight.csv` (needs the content index for TF's names: `--index DIR`) |
| `vitae/vitae_ledger.py` | `vitae.csv` |

## Retired: the output is kept by hand (#1293)

These no longer reproduce what is committed; a run would undo later edits. Each stops at the top with "retired: edit
... directly" (`ledger_rows.retire()`); `--force-overwrite` runs it anyway, for reading the diff, never for committing
it whole. Edit the CSV (or the data pack files) directly, then `python3 tools/progression/build.py --index DIR --write`.

| generator | hand-kept output | drift when last run (30 Nov) |
|---|---|---|
| `ars/ars_gen.py` | `datapacks/exile-progression/data/ars_nouveau/`, `pack/config/ars_nouveau*` | 21 files rewritten, 12 deleted, 293 re-added that `recipe_rules.py` folded |
| `bosses/gen_ledger.py` | `ledger/bosses.csv` | Cataclysm left the pack (retired 29 Nov; `--force`) |
| `gear/gen_ledger.py` | `ledger/gear.csv` | 60+ / 338- lines |
| `nature/nature_ledger.py` | `ledger/nature.csv` | 172+ / 1080- (drops most rows) |
| `vanilla/vanilla_ledger.py` | `ledger/vanilla.csv` | 848+ / 863- |
