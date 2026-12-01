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

`ars/ars_ledger.py` is kept current: it is the source of `ledger/ars.csv`'s Ars Nouveau rows (the Ars add-ons' rows
are `_waves/fit_wave3_mods_a.py`'s and keep their bytes). Edit a row there and regenerate; `ars_ledger.py --check`
fails when the CSV has drifted from it (#1292).
