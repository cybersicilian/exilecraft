# Recipe rules

How the pack removes recipes (decided 2026-11-29, `docs/decisions.md`; chosen over CraftTweaker, #606).

## The rule files

Exile Core reads every `data/<any namespace>/exile/recipe_rules/**.json` from the server's data and applies them inside
the recipe load (`mixin/RecipeManagerRulesMixin`, `crafting/rules/RecipeRuleFiles`). Each file holds up to four lists of
ids or globs, where `*` is any run of characters, `/` included, and nothing else is special:

| List | Matches | When |
| --- | --- | --- |
| `remove` | recipe ids: `botania:mana_pool`, `enderio:*`, `botania:runic_altar/*`, `*:*_from_bark` | before parsing, exactly what a `neoforge:false` override of that id did |
| `remove_types` | recipe type ids: `tconstruct:part_builder` | after parsing |
| `remove_outputs` | result item ids: `oritech:*_dust` (whatever the recipe's `getResultItem` reports) | after parsing |
| `keep` | recipe ids | never removed by any rule, from any file |

All files' lists are merged; there is no order between files. Both passes run before the recipe load returns, so no
other mod's reload listener and no client sync sees a removed recipe. The server log says what each load did:
`Exile recipe rules: N files (...); removed X recipes by id and Y by type or output`.

**A rule beats a data pack file at the same id.** A `neoforge:false` file could be overridden by a later data pack; a
rule can't. To bring a removed recipe back (or replace it with our own at the same id), add it to `keep` or drop the
rule.

**Rules need Exile Core.** Without Core on the server nothing applies them and every removed recipe comes back.
`pack/tools/export.sh` ships Core with the data pack; `pack/tools/boot-test.sh` copies our built jars
(`./gradlew buildMods`, `mods/*/dist`) into the server it boots (`BOOT_OURS=0` leaves them out).

## Where they come from

- Exile Core's own: `mods/exile-core/src/main/resources/data/exile_core/exile/recipe_rules/exile_core.json` (vanilla's
  brewing stand and cauldron).
- The progression ledger's: `datapacks/exile-progression/data/exile_core/exile/recipe_rules/progression/<namespace>.json`,
  generated. Generators still write removal files (a recipe file whose conditions hold `neoforge:false`);
  `python3 tools/progression/recipe_rules.py fold --index DIR` moves each into its namespace's rule file and deletes it.
  With a content index (`tools/progression/index_pack.sh`) it writes `ns:*` or `ns:dir/*` where every recipe the index
  knows under that prefix is removed and none of ours lives there, so a mod update's new recipes there stay removed. A
  namespace whose jar the index lacks stays as exact ids. `regen.sh` folds after `fixup_datapack.py`, and
  `regen.sh --check` (or `recipe_rules.py check`) fails while a removal file is left unfolded. A removal file left
  unfolded still works; folding only tidies.
- Removing a recipe by hand: add its id (or a glob) to a rule file rather than writing an override file.

## Tools that read recipes

`tools/progression/recipe_rules.py` reads the rules the way Core applies them. After laying the data pack over the jars'
recipes, a reader calls `recipe_rules.load().drop(recipes)`: `world.py` (and so `check_holes.py`, `check_weave.py`),
`consolidate.py`, `tools/encyclopedia/plant_uses.py`, `tools/wiki/build.py`, `tools/beverages/gen_beverages.py` and the
materials generator's `chem_sources.py` do.

## Tests

- The matcher is pure Java in `libs/exile-rules` (`recipes/RecipeRules`, `recipes/IdPatterns`); `RecipeRulesTest` and
  `tools/progression/test_recipe_rules.py` both run `libs/exile-rules/src/test/resources/recipe_rules_cases.txt`, so Core
  and the tools agree on what a rule removes.
- `RecipeRulesGameTest` (Exile Core) checks a real recipe load: Core's rule file removes the brewing stand and cauldron
  and a recipe no rule names stays.
- `fold` refuses to write rules that would catch a recipe it should keep or miss one it should remove.

## Open

- #607: whether cut items lose every recipe by output (`remove_outputs`); 575 recipes still make cut or merged items.
- #632: the boot after the wave confirms the log line's counts with Core in the pack.
