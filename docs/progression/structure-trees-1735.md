# Structure trees (#1735)

Done when every named mostly-tree template in #1735 is replaced with a Dynamic Trees species or removed from its pool, the descent hall entrance remains usable, and the building-art exception is recorded. Check the effective pack data and exercise the affected structures in a fresh world; a feature audit alone does not read NBT.

1. Obtain the exact pack-version jars and trace each named template through its effective pools or configured features, including mostly-foliage Trek medium and rare pieces. Record the parent pool, projection and jigsaw use before editing.
2. Replace optional tree-only pool elements with suitable `exile_core:species/<wood>` feature elements where their placement works; otherwise remove them, preserving the pool's other entries and fallback. Check the generated JSON against the upstream pool and the effective pack override.
3. Preserve `create_ltab:dark_forest/dark_tree` as the descent hall entrance. Inspect its NBT and implement a targeted conversion that retains the entrance and its connections; confirm the species can grow at the actual trunk location without destroying the structure.
4. Trace both Incendium huge-fungus templates through their configured features, including feature wrappers and substrate. Replace or suppress their placements without changing the rest of the castle; check the effective data.
5. Validate all named paths and other qualifying Trek pieces, then boot the full pack through the game slot and inspect representative fresh-world structures. Record what actually generated and any remaining failures on #1735; keep #1736's broader playtest separate.

2026-12-03: Building-art exception recorded in DESIGN-CALLS. No template or pool has been changed in this pass. Pack jars are absent from this worktree; an attempt to fetch the pinned Trek jar stalled before completion. Use the pinned URLs and hashes in `pack/mods/*.pw.toml`, or an accessible installed pack, to inspect exact versions. The normal static-tree audit does not inspect template NBT.
