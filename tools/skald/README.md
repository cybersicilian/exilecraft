# Skald

The quest language: quests, triggers, conditions, cues and patches. The design is in
[docs/quest-script.md](../../docs/quest-script.md); the epic is [#1722](https://github.com/cybersicilian/exilecraft/issues/1722).

## What is here (P0, #1723)

| Path | What |
| --- | --- |
| `curve/ir.curve` | The IR's meaning in Curve: three-valued conditions (`eval`), learning facts (`learn`, `le`), flow (`ends`), overlays (`patch_ask`) |
| `curve/LAWS.curve` | The laws. **Ian owns this file.** L1 to L6 and L10 are drafted in its header; the formal ones are `neg_neg`, `de_morgan` (L3), `learn_keeps` (L2) and `commute` (L6, per key) |
| `curve/PROOF.curve` | Their proofs |
| `curve/skald.mjs`, `skald.d.mts`, `receipt.json` | The module Curve emits from the proofs, its types and the receipt that ties them to the sources |
| `src/core/` | The compiler, which knows no game: `lex` (lines and indentation), `parse` (LL(1)), `syntax` (the tree), `lower` (IR tables, stable paths, content hash), `ir`, `check` (asks the Curve module), `compile` |
| `src/vocab/realm.ts` | `exile.realm`, exilecraft's vocabulary: a stub until P1 |
| `src/cli.ts` | `bun src/cli.ts check <file>...` and `bun src/cli.ts build <file> [-o out.json]` |
| `samples/` | The sample from the design (`heirlooms.skald`), its frostmarch patch, and the same quest as S-expressions and JSON |
| `bench/` | The syntax comparison: `syntax.ts` (parse time, same IR), `tokens.py` (token counts) |
| `receipt.py` | CI's check that the module still matches its sources (Python, no Curve or Bun) |

## Run and test

```sh
cd tools/skald
bun install                        # typescript and bun-types
bun test                           # the sample compiles, its IR passes the Curve checks, each check fails on a bad sample
bun run typecheck                  # tsc --strict, no emit
bun src/cli.ts check samples/heirlooms.skald
python3 receipt.py --check         # the module matches curve/receipt.json (CI runs this and --self-test)
```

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
