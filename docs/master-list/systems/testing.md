# Test infrastructure

Part of the [master list](../README.md). What runs where, what each needs, and what nothing covers. Counts taken
2026-12-04 by scanning the tree.

## 0. Findings

1. **CI runs Python only.** No JUnit, no GameTest, no `cargo test`, no boot. 1,000+ GameTest methods and 367 JUnit
   classes run only when someone runs them.
2. Known GameTest failures: Legends' 19 (#1995), `RoleGameTest` (#1938), Tinkers #1839 and #1149. With `-PwithMagic` the
   congruency audit fails by design.
3. Lens tours assert nothing; every client look is a person's call.
4. `regen.sh --check` (pacing, holes, bench, duplicate recipes, roles, foods) needs a content index and a pack run, so
   it is not in CI.

## 1. CI: `.github/workflows/checks.yml`

Every push and PR, Python 3.13, no Minecraft and no Gradle, in this order:

| # | Check | Catches |
|---|---|---|
| 1 | `tools/pack-audit/action_bar.py` | action-bar or chat text in our code |
| 2 | `lang_keys.py` | missing or orphan lang keys |
| 3 | `alchemy_lang.py` | brew names without lang |
| 4 | `keeps_state.py` | block entities that lose state |
| 5 | `check.py` | redundancy (#31), family rules (#90) |
| 6 | `tools/progression/packwiz_hash.py --check` | stale packwiz hashes |
| 7 | `no_vanilla_gear.py --index --run` | vanilla gear (skipped without `EXILE_INDEX`, `EXILE_PACK_RUN`) |
| 8 | `static_trees.py --run` | non-Dynamic trees (skipped without a pack run) |
| 9 | `check_ladder.py --check` | ladder cells, status words, `by` refs |
| 10 | `tools/advancements/gen.py --check` | advancements out of date with the acts |
| 11 | `tools/skald/receipt.py --check`, `--self-test` | Skald receipts |
| 12 | `check_problems.py --check` | many-roads register (problems.json) |
| 13 | `check_gems.py --check` | gem catalogue |
| 14 | `check_dyes.py --check`, 15 `gen_dyes.py --check` | dye catalogue, generated dye data |
| 16 | `generators/check_folded.sh` | generator output folded in |
| 17 | `build.py --check`, `progression_map.py --check` | ledger build, the map data |
| 18 | `big_recipes.py --check` | big-grid recipes |
| 19 | `datapacks/tools/check_datapacks.py` | ores placed once, rich deposits in the Frontier ring |
| 20 | `recipe_rules.py check`, `test_recipe_rules.py` | recipe rules and their shared cases |
| 21 | `unittest discover -s tools/pack-audit` | pack-audit tests |

`.github/workflows/wiki.yml` (path-filtered): `tools/wiki/fetch_jars.py`, `build.py`, `check_links.py`.

## 2. Local checks not in CI

- `tools/progression/regen.sh --check` (needs `tools/progression/index_pack.sh` and a pack run): `pacing.py check`,
  `build.py --check --verify`, `gen_artifact_loot.py`, `site_loot.py`, `coin_worth.py`, `scrub_gear_loot.py`,
  `scrub_purposeless_loot.py`, `no_vanilla_gear.py`, `audit_tags.py`, `unload.py`, `check_holes.py`, `check_bench.py`,
  `check_duplicate_recipes.py`, `check_roles.py`, `check_foods.py --species`, `check_decor_palettes.py`.
- Others with `--check`: `check_workshops.py`; `tools/beverages/gen_beverages.py`; `tools/explosives/{gen,sprites}.py`;
  `tools/gui/{world_boards,ledger_sprites,recipe_sprites,body_plates,vanity_slot_icons,satiscraftory_panels}.py`;
  `tools/skills/skill_icons.py`; `mods/exile-core/tools/alchemy_map/build.py`; `tools/progression/station_recipes.py`;
  about 50 `tools/textures/*.py --check`; `check_matrix.py`, `check_weave.py`, `check_merges.py`, `check_purpose.py`,
  `act_audit.py`; `tools/tags/audit_tags.py`; `tools/progression/master_list.py --check` (this list).
- Python unit tests: `tools/pack-audit/test_*` (7), `tools/progression/test_recipe_rules.py`,
  `tools/game-slot/test_build.py`, `test_build_slot.py`, `tools/materials/test_materials.py`,
  `tools/tags/test_audit_tags.py`, `tools/urun/tests/test_urun.py`, `tools/conlang/**/test_*` (9),
  `tools/progression/canvas/test_grid_board.py`. Skald has TypeScript tests in `tools/skald/test/`.

## 3. Java unit tests (Gradle, no game slot)

Run through `tools/game-slot/build.py` (for rules alone: `cd libs/exile-rules && ../../gradlew test`).

| Module | Test classes |
|---|---|
| libs/exile-rules | 231 |
| exile-wilderness | 54 |
| exile-legends | 26 |
| exile-commons | 23 |
| manifold | 16 |
| exile-core | 9 |
| exile-command | 4 |
| exile-scp | 2 |
| satiscraftory | 2 |

Rust: `libs/exile-sim/rules/src/*_tests.rs`, `rules/tests/golden.rs` (`cargo test`, not in CI).

## 4. GameTests (GameTest slot)

`./gradlew :<mod>:runGameTestServer` with `game-slot.init.gradle` (`tools/game-slot/install.sh` once). Filter with
`EXILE_GAMETEST_BATCHES=<prefix>`. Optional mods by flag: `-PwithChemLib`, `withTwilight`, `withChipped`,
`withAmendments`, `withTide`, `withDynamicTrees`, `withBees`, `withMagic`, `withAe2`, `withSereneSeasons`,
`withMysticalAgriculture`, `withIncubation`, `withCreate`, `withFarmersDelight`, `withLetsDo` and more.

| Mod | Classes | @GameTest methods |
|---|---|---|
| exile-core | 168 | 605 |
| exile-tinkers | 40 | 96 |
| exile-frontier | 30 | 78 |
| exile-legends | 20 | 55 |
| exile-command | 11 | 51 |
| exile-commons | 12 | 29 |
| exile-wilderness | 10 | 22 |
| exile-compat | 5 | 16 |
| exile-scp | 3 | 10 |
| exile-ramps | 2 | 7 |
| exile-genomics | 2 | 6 |
| manifold | 3 | 6 |
| celestisynth | 1 | 4 |

The per-mod pages in [../mods/](../mods/README.md) name which GameTests mention each mod's namespace.

## 5. Game slot and build queue

`tools/game-slot/game-slot.sh`: one game and one GameTest server at a time (`EXILE_GAME_SLOTS`,
`EXILE_GAMETEST_SLOTS`, wait 1,800 s). `~/.cache/exile-game-slot.hold` is Ian's alone. `build-slot.sh`: two Gradle
builds per machine. `build.py <tasks>`: one rolling build per checkout; `build.py status`.

## 6. Boot test

`pack/tools/boot-test.sh` (game slot, Java 21, packwiz, network; `PACK_RUN`, `BOOT_NO_INSTALL`, `BOOT_OURS`,
`BOOT_SKIP`; port 25599; 15-minute timeout). It copies `mods/*/dist/*.jar`, so run `buildMods` first. Client:
`boot-client.sh`.

## 7. Exile Lens tours

52 tours in `mods/exile-lens/tours/`: `cd mods/exile-lens && ../../gradlew runClient -PlensTour=<name>` (game slot and
a display). Screenshots and recordings, no assertions. Film tools `tools/lens/boss-trailer.sh`, `cut.py`.

## 8. Performance

`python3 tools/perf/jfr_hot.py REC.jfr [--thread render] [--within PREFIX]`; Lens `perf.json`; `docs/performance.md`.
Budget 60 fps with shaders, 90 without, at 12 chunks; heap 8 GB hard. Before-and-after numbers #1332.

## 9. Diegetics creative kits

`tools/diegetics/pack/data/diegetics/function/*.mcfunction`, 15 kits: alchemy, apothecary, cooks_kitchen, cues,
forging, furnaces, grindstone, guns, kitchen, knapping, lab, machines, pottery, storage, stump. For looking by hand.

## 10. Covered by nothing automated

Factory building (#714); WorldBoard picking; process cards and the H key; the Town Ledger and market stall by hand;
techniques; every client look (alchemy scheme, wires, cells on golem backs, Dusk UI); the Act 0 playthrough (#164).
Umbrella: #2147.
