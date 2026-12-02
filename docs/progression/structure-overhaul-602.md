# Structure overhaul #602: remaining work

[Issue #602](https://github.com/cybersicilian/exilecraft/issues/602) tracks the whole overhaul and its visual acceptance. Ian decided on 29 November that kept decor may appear in any ring, and third-party structures should receive processor swaps. The issue's original description predates those decisions and the work below.

## Done criteria

- Every in-scope structure has its decor reviewed in a running pack, with a screenshot and result recorded on #602; placements contain no decor the ledger hides or cuts.
- The third-party swap mechanism and per-mod rules work for actual template placement, preserve functional block state and block entities, and do not change unrelated placements.
- Palette validation catches forbidden entries including any fallback that can actually be placed; the rules tests, `buildMods`, and `check_furniture.py` pass. Touched Java files stay under 600 lines.

## Verified on 2 December

- Core loads shared palettes; Wilderness landmarks and the Foundry use them. FoundryBuilder and FoundryLabyrinth are 445 and 421 lines respectively. #1198 records the Foundry's outstanding tour.
- Ian's Macaw overlap decisions are recorded in closed #594. #583 has catalogue rows but remains open for in-game checking. Its eventual findings can change the available palette.
- `python3 -I tools/decor/check_decor_palettes.py` reports 11 palettes, 0 problems, and `python3 tools/progression/check_furniture.py` reports 0 violations.
- The palette checker skips fallback entries for the ledger check. Twenty fallback entries currently resolve to IDs marked cut, hide or merge by the generated ledger. `DecorPalette.pick` can choose a fallback when all non-fallback entries are unavailable. Therefore the check does not establish that all actual placements obey the ledger. Some cuts or merges may be non-decor uses of a vanilla block: resolve each against the ledger's intended meaning before replacing it, and avoid substituting an unusable block for a functional station. Builder-supplied fallback states also need auditing.
- No `decor_swap` processor was found in the Core world code. Some third-party pools already have processors, including Explorify's farmstead, so preserve existing processor behavior when integrating swaps.

## Execution order

1. Audit palette and builder fallbacks against the generated ledger, repair violations with suitable available blocks, and add a regression check that covers every placeable fallback. Check template variable substitutions and the absent-mod path. Run the palette and furniture checks.
2. Inventory each in-scope structure's placement path and existing processor lists. Prove the interception point on one representative jigsaw template and one non-jigsaw structure before generalizing: never swap player-placed templates or unrelated worldgen. Preserve orientation, waterlogging, multipart blocks, block entities, loot and existing processors. Add deterministic tests for rule matching, fallback, and state safety.
3. Add per-mod rules using surviving decor, then verify coverage of every named mod and remaining Wilderness builders. Keep the third-party templates unchanged. Run the combined build and rules checks through `tools/game-slot/build.py`.
4. In a new world with the pack installed, use the game slot and Exile Lens to tour each structure and record screenshots and ledger compliance on #602. Include the Foundry, Wake Grove, rebuilt vanilla structures as they land, and third-party placements. Track failures in #602 or the existing linked look issues; do not close on static checks alone.

The 29 November boot pause in the issue text is superseded by the current `AGENTS.md` game-slot rules. No tour or build was run during this assessment.
