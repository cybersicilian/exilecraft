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
- (Fixed on 5 December, below.) The palette checker skipped fallback entries for the ledger check. Twenty fallback entries currently resolve to IDs marked cut, hide or merge by the generated ledger. `DecorPalette.pick` can choose a fallback when all non-fallback entries are unavailable. Therefore the check does not establish that all actual placements obey the ledger. Some cuts or merges may be non-decor uses of a vanilla block: resolve each against the ledger's intended meaning before replacing it, and avoid substituting an unusable block for a functional station. Builder-supplied fallback states also need auditing.
- No `decor_swap` processor was found in the Core world code. Some third-party pools already have processors, including Explorify's farmstead, so preserve existing processor behavior when integrating swaps.

## Done on 5 December: fallbacks and the placement audit (step 1)

- **Which fallbacks place.** No builder passes `vars`, so each palette resolves with its own vars only. Against the pack's 417 jars (`block_ids.py`), 8 of the 20 ledger-removed fallbacks were really placed, because their role had nothing else (workbench, forge, trough and the basins in the three capital palettes). The other 12 stood only where their decor mod was missing.
- **All 20 replaced with what the ledger names:** `minecraft:crafting_table` became `exile_core:workbench` (the rustic desk became `minecraft:cartography_table`, as in the other desks), `minecraft:blast_furnace` became `exile_core:blast_furnace`, the empty `minecraft:cauldron` became `exile_core:cauldron`, `minecraft:brewing_stand` (flask shelf) became `minecraft:decorated_pot`, and `minecraft:copper_bulb` (orrery) became `minecraft:lodestone`. The two water basins stay `minecraft:water_cauldron`: Exile Core turns any vanilla cauldron into its Cauldron when used and keeps the water (`AlchemyEvents.convert`), so the cauldron family may stand in structures.
- **The checker is strict now.** `tools/decor/check_decor_palettes.py` checks fallbacks against the ledger like any other entry. A fallback may be vanilla or `exile_core:` (the palette loader's own mod, so always present). The checker also reads the Wilderness and Frontier builders' Java for any `Blocks.X` the ledger cuts, hides or merges. Exceptions live in `PLACED_OK` (infested bricks in the Sealed Gates, bedrock in the layer seams), each with its reason. A reverted fallback was confirmed to fail it.
- **Landed on main on 10 December, with the strict checks as warnings.** By then the ledger also cut the vanilla workstations (cartography table, anvil, grindstone, smoker, smithing table, loom, stonecutter, fletching table) and the vault, so the fallback-ledger check and the builder scan report 42 placements. They print as `WARN` and fail only with `--strict`, so `regen.sh --check` stays green until each gets its pack replacement; the remaining failure (Foundry Deep's `exile_frontier:lit_resonance_crystal` fallback) predates this work. Main's standing-block (`UPRIGHT`) check is kept.
- **Java placements fixed.** The Foundry's casting bench uses Exile Core's blast furnace hearth. The lit copper bulbs (Descent landing pad and shaft lights, Wake Hall pods, mended Wake bays) became `FoundryBuilder.LAMP`, an ochre froglight: a full block that glows unpowered, as the bulbs did. Copper bulbs are cut and a placed one breaks into nothing. The Survey Post's cold lamp is an unlit candle; the Aerie's bulbs (hall and floor), the sky and lake buildings' bulbs and the cannon's crown bulbs became copper grates. The Hedge Hut's desk is Exile Core's alchemy bench on main (#3198), so the branch's cartography-table fallback was not taken. The froglight is a look call for the tour (step 4).
- Not yet covered: blocks placed by id strings or tags in Java (only `Blocks.X` is read), and Core's own builders. Builders' `decor(..., fallback)` states apply only when a style's palette is missing, and every one passed the Java check.

## Execution order

1. ~~Audit palette and builder fallbacks~~: done on 5 December (above).
2. Inventory each in-scope structure's placement path and existing processor lists. Prove the interception point on one representative jigsaw template and one non-jigsaw structure before generalizing: never swap player-placed templates or unrelated worldgen. Preserve orientation, waterlogging, multipart blocks, block entities, loot and existing processors. Add deterministic tests for rule matching, fallback, and state safety.
3. Add per-mod rules using surviving decor, then verify coverage of every named mod and remaining Wilderness builders. Keep the third-party templates unchanged. Run the combined build and rules checks through `tools/game-slot/build.py`.
4. In a new world with the pack installed, use the game slot and Exile Lens to tour each structure and record screenshots and ledger compliance on #602. Include the Foundry, Wake Grove, rebuilt vanilla structures as they land, and third-party placements. Track failures in #602 or the existing linked look issues; do not close on static checks alone.

The 29 November boot pause in the issue text is superseded by the current `AGENTS.md` game-slot rules. No tour or build was run during this assessment.
