# Skald

The quest language: quests, triggers, conditions, cues and patches. The design is in
[docs/quest-script.md](../../docs/quest-script.md); the epic is [#1722](https://github.com/cybersicilian/exilecraft/issues/1722).

## What is here (P0 #1723, P1 #1970, P2 to P7 #1722)

| Path | What |
| --- | --- |
| `curve/ir.curve` | The IR's meaning in Curve: three-valued conditions (`eval`), learning facts (`learn`, `le`), flow (`ends`), overlays (`patch_ask`) |
| `curve/LAWS.curve` | The laws. **Ian owns this file.** L1 to L6 and L10 are drafted in its header; the formal ones are `neg_neg`, `de_morgan` (L3), `learn_keeps` (L2) and `commute` (L6, per key) |
| `curve/PROOF.curve` | Their proofs |
| `curve/skald.mjs`, `skald.d.mts`, `receipt.json` | The module Curve emits from the proofs, its types and the receipt that ties them to the sources |
| `src/core/` | The compiler, which knows no game: `lex`, `parse` (LL(1)), `syntax`, `lower` (IR tables, stable paths, content hash), `ir`, `check` (the gates, asked of the Curve module), `laws` (P2: L4, L5, L10, the static `Checks`, V10 and the coverage report), `patch` (P5: contexts, conflicts, `ir:patch_ask` picks each value), `sim` (P4: the interpreter), `explain`, `fmt`, `compile` |
| `src/core/vocabulary.ts` | The vocabulary file format (`skald.vocabulary/0`) and its reader |
| `vocab/exile.realm.json` | `exile.realm`, exilecraft's vocabulary, as data, held to the Java enums by `SkaldVocabularyTest` and `bun test` |
| `src/vocab/realm.ts` | Loads that file and supplies the `player.tag` gate rule |
| `src/emit/java.ts`, `src/emit/ts.ts` | The emitters (P3, P4): a package as a Java class of typed IR constants and compiled conditions, and as a TypeScript module with a typed `simulate()` |
| `src/vectors.ts` | The vector corpus (P3): conditions, flows, overlays, plays, firings and patches, answered by the Curve module and the interpreter, for JUnit to run against Java |
| `src/project.ts` | What this repository builds: the packages, the samples, the fixtures the corpus plays, and where each generated file goes |
| `src/cli.ts` | `check [--coverage]`, `build`, `fmt [--check]`, `explain`, `sim`, `patch apply|diff`, `pack`, `gen [--check]` |
| `packages/` | The pack's own packages: `recovery.skald` (P6: the Recovery archetype, equal to `Arcs.recovery`) and `seasons.skald` (the `bad_harvest` rumour). Each has its IR file beside it |
| `gen/` | Generated TypeScript modules of the packages |
| `samples/` | The sample from the design, three patches on it, the delve quest, a file of conditions for the vectors, and the syntax comparison's other spellings. `*.ir.json` is each one's IR |
| `bench/` | The syntax comparison: `syntax.ts` (parse time, same IR), `tokens.py` (token counts) |
| `receipt.py` | CI's check that the Curve module still matches its sources (Python, no Curve or Bun) |

Generated outside this folder: `libs/exile-rules/src/main/java/.../rules/skald/gen/` (a class a package and `Packages`, the index) and `libs/exile-rules/src/test/resources/skald_vectors.json`. The Java beside them is hand-written: `SkaldIr` (records and codec), `SkaldEval` (conditions, flows, overlays), `SkaldRun` (the interpreter), `SkaldPatches`, and `story/SkaldArcs` (a script built into the questline `Arcs` builds). In play: `mods/exile-legends/.../story/SkaldPlay.java`.

## Run and test

```sh
cd tools/skald
bun install                        # typescript and bun-types
bun test                           # 63 tests: the samples compile, every law fails on a seeded sample, plays, patches, fmt, and the generated files are current
bun run typecheck                  # tsc --strict, no emit
bun src/cli.ts check --coverage packages/recovery.skald
bun src/cli.ts gen                 # after changing a package, a sample, the emitters or the fixtures: every generated file
bun src/cli.ts gen --check         # lists what is stale; exit 1
bun src/cli.ts sim packages/recovery.skald fixture.json      # { "quest", "world": { "cast", "tenor", "facts" }, "script": [{ "do", "target" } | { "wait" }] }
bun src/cli.ts explain samples/conds.skald world.json nested
bun src/cli.ts patch diff samples/heirlooms.skald samples/frostmarch.patch.skald --for culture=frostmarch
bun src/cli.ts pack packages/seasons.skald -o out            # out/data/exile/skald/seasons.json, for a datapack
python3 receipt.py --check         # the module matches curve/receipt.json (CI runs this and --self-test)
```

The Java half (`:exile-rules:test`: `SkaldIrTest`, `SkaldVectorsTest`, `SkaldRecoveryTest`, `SkaldVocabularyTest`) has not been compiled or run: no Gradle on the machine that wrote it (2026-12-13).

## What is not done

- **The new laws are not proven in Curve.** `laws.ts` and `patch.ts` decide L4, L5, L7 to L10 and V10 by asking the proven functions (`ir:eval`, `ir:ends`, `ir:patch_ask`) and sweeping; the laws themselves stay comments in `LAWS.curve` (Ian's file) until they are stated and proven with `curve`, which was not on the machine.
- **Not compiled, not seen in play.** The Java (`rules/skald`, `SkaldArcs`, Legends' `SkaldPlay`) has not met a
  compiler; `SkaldVectorsTest`, `SkaldRecoveryTest`, `SkaldIrTest` and `SkaldVocabularyTest` wait for
  `:exile-rules:test`.
- **Quests on `delve.entered` are not walked by the interpreter in play.** The event fires its triggers; the
  delve's own quest (`samples/delve.skald`) is still played by `DelveQuests`' Java.

## Key rules (L10)

`skald keys` reads Exile Core's `exile_keys/*.json`, lowers each rule's `when` into the IR's conditions
(`src/keys.ts`) and writes `pack/tools/keybinds/disjoint.json`: every pair of rules that can never apply at once,
decided by sweeping `ir:eval` over the moments a player can be in (a hand, a slot and a saddle hold one thing; a
thing that matches a pattern matches every wider one; nobody falls with their feet on the ground).
`pack/tools/keybinds/keybinds.py` reads the table and proves nothing itself; the table carries the rule files'
hash, so after editing a rule run `bun src/cli.ts keys` here, or both `keybinds.py` and `bun test` fail.

## Play side

Legends' `story/SkaldPlay` fires `season.turn` for each town and `delve.entered` the first time a player enters a
delve, and plays every cue kind: `rumour` (a town's folk tell it), `talk` (the speaker says it when next spoken
to: a town's folk, a delve's dead), `journal`, `letter`, `scene` and `sound` (the key is the scene's or sound's
id, `exile_legends:` unless it names a namespace) and `pin` (a mark on the reader's atlas). Patches are resolved
where the trigger fires, for `world`, `server`, `datapack`, and the place's `ring`, `culture`, `house` and `realm`
(a house is its name in one lower-case word). Recovery is told from `packages/recovery.skald` unless the server
runs with `-Dexile.skald.recovery=false`; a lead the script fails on falls back to `Arcs`.

## Changing the Curve sources

Run `curve guide` first. After editing anything in `curve/`, rebuild the module and its receipt from `curve/`:

```sh
curve PROOF.curve --verdict -o skald.mjs -o skald.d.mts \
  --export ir:eval --export ir:patch_ask --export ir:ends --receipt receipt.json
curve receipt verify receipt.json
```

`--verdict` must print ALL PROOFS CHECK. A law with no proof makes it fail, so a law that is not proven yet stays a
comment in `LAWS.curve`'s header, never a `law` block. Commit the module, its declarations and the receipt with the
sources; `receipt.py --check` fails in CI otherwise.

## How the checks use Curve

The compiler does not reimplement the meaning of conditions or flow. `check.ts` calls the emitted module: `ir:ends`
counts a quest's endings (overall and in each tenor), and `ir:eval` sweeps every yes/no answer to a condition's facts to
find gates that can never open, gates that always open, and whether a step's condition really requires `cast <role>`
before it uses an optional role. Checking only yes and no answers is enough because of L2 (`learn_keeps`): an answer
with unknowns that comes to yes still comes to yes once those unknowns are learned.
