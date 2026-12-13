# Urun by a hand-written transformer

Ian, 2026-12-03: "could you do a light weight space program to create a transformer model to translate into a
fantasy language?"

This is a transformer that translates English into Urun, the precursor tongue (`../urun.py`, `docs/urun.md`).
**Every weight is written by hand** from Urun's grammar (weight-space programming). Nothing is trained or fitted:
no gradients, no optimizer, no data-driven values. The rule translator in `../grammar.py` is the reference the
network is checked against, and the tongue file
(`mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json`) is the network's lexicon. Change a
word there and the next build of the weights says it.

```bash
python3 tools/urun/wsp/urun_wsp.py -g "Einhar planted the great oak beside the road."
```

```bash
python3 tools/urun/wsp/urun_wsp.py --fixtures
```

This network is frozen as the first proof (19/22 golden, no complement clauses). Urun's parity figure is the general
compiler's, which has complement clauses (21/22 golden, 33/35 practice on 2026-12-04; #2177 was the two figures
mixed up, not a regression):

```bash
python3 tools/conlang/conlang.py urun tools/urun/tests/fixtures.json
```

```bash
python3 tools/urun/wsp/urun_wsp.py --compare tools/urun/wsp/cases/practice.txt
```

```bash
python3 tools/urun/wsp/urun_wsp.py --explain "The colliers burned the rods in the pits."
```

```bash
python3 tools/urun/wsp/probe.py "Two carts took the charcoal." R_n m_num hmN o_pl @key
```

```bash
python3 tools/urun/wsp/urun_wsp.py --save /tmp/urun-wsp.npz
```

The commands, in order: translate one sentence with its gloss; score the rule translator's golden cases; score a
practice file; print what every attention head picked; read named features from the residual stream (`@` reads a
one-hot as an index); write the weights to a file with their SHA-256.

## What it is

A plain transformer (`nn.py`: residual stream, softmax attention, ReLU MLPs, one cross-attending decoder head) with
an encoder of six blocks. `nn.py` knows nothing about Urun. `program.py` and `order.py` write the weights:

| Block | Heads (what each attends to) | MLP (what it writes) |
| --- | --- | --- |
| A | previous token; next token | word readings: is "cut" a verb or a noun here, "near" an adjective or a preposition, "her" an owner or an object |
| B | nearest verb to the left; nearest verb to the right | clause cuts (a comma or joining conjunction with a verb on each side); governors |
| C | the clause opener; whether the clause's verb came already; outer governor (verb or preposition); inner governor (the case it gives); the noun an "of" hangs on; nearest noun-or-governor; next token | "X and Y" inside a phrase |
| D | the noun a modifier belongs to; the "of" a word sits under | modifiers keyed on their noun |
| E | a noun's modifiers; its phrase's determiner; the word before (dates); the clause's negation, tense auxiliaries, copula, main verb, modals, subject; the question mark | root, plural, derivation, tense, case, negation; whether the word is said; its sort key |
| F | count of said words with a smaller key in the clause; count in earlier clauses | the two counts, read off 1/(n+1), summed and one-hot |
| decoder | output position t attends to the word ranked t | copies root and endings |

The weights are written in three native forms:

- **Bilinear score tables**: one-hot position or key on both sides, with B = 2000 for a condition met, a recency
  slope of 20 per position, and -1e5 for a masked position. Every softmax is saturated, so each attention picks
  exactly one token, or takes an exact average when it counts.
- **Boolean ReLU units**: AND(literals) = ReLU(Σ positive - Σ negated - (n-1)), with OR as a sum of exclusive terms.
- **Exact numeric ReLU pieces**: steps that read a count off 1/(n+1), and hats that turn an integer into a one-hot.

Word order is a sort. Each said word gets a key: zone (subject, places, objects, verb group) × anchor (its own
place, its noun's, or the owner noun of its "of" phrase) × offset (of-phrase < owner < count < noun < adjectives <
determiner < postposition). The rank head counts the keys below each word, and the decoder reads the words out by
rank. `order.py`'s docstring has the offsets.

The tokenizer and detokenizer stay outside the weights:

- **Tokenizer** (`vocab.py`): the reference's own morphological analysis. Each word gets its lemma, subword marks
  (past, plural, 's, -ing, -ly) and its lexicon classes.
- **Slots**: names, figures and words the lexicon lacks fill slots. Their text is fixed outside the network: a
  name is copied, a figure is said in twelves, an unknown word is coined.
- **Detokenizer**: joins endings by Urun's sound rules (`lang.Urun.affix`).

Word choice, readings, clause structure, case, tense, agreement and order are all in the weights.

## Size

d_model is 3,669. The network has 6 encoder blocks with 29 attention heads and 16 MLP sublayers, plus a one-head
decoder. There are 67.9 million float32 weights, almost all zeros: `--save` writes them as a 349 KB `.npz`. They are
rebuilt from the program on every run, and nothing is stored in the repository.

## How it was checked

- **Contract** (2026-12-03): pass = the network's Urun is identical to the rule translator's on the same sentence.
  - **Practice:** `cases/practice.txt`, `cases/practice2.txt` and the reference's `tests/fixtures.json`, all
    debugged against.
  - **Held-out:** `cases/heldout.txt`, frozen before any weight was written (sha256 `3d4efa98…`) and scored once,
    after the weights were frozen.
- **Results:** see the table under "Results" below. The weights' SHA-256 is printed by `--save`.

## What it doesn't do

These are outside the fragment the weights cover, and they stay outside it: this network is frozen as the first
proof and is not extended (#2149 closed on that, 2026-12-13). Urun's coverage grows in the general compiler,
`tools/conlang`, which already has complement clauses; a construction still missing there is the compiler's work.

- "that"-clauses ("told him that the hall would open"), and clauses with two verbs and no conjunction.
- "Here lies X" (subject after the verb), and apposition with commas ("Einhar, woodward of the order").
- Participle phrases after a noun ("bells not yet cast"), and adjectives after their noun ("left the cant uncut").
- Infinitives ("to make frames").
- Sentences longer than 31 tokens, or with more than 12 names, figures and unknown words.

## Results (2026-12-03)

Inputs: grammar.py `2a518786…`, lang.py `d3d4bf4c…`, urun.json `c6e4a9ef…` (sha256).

| Round | Weights (sha256) | Practice | practice2 | Golden (`tests/fixtures.json`) | Held-out |
| --- | --- | --- | --- | --- | --- |
| 1 | `52d03a52…` | 19/20 | 13/15 | 19/21 | **9/12**, scored once on the frozen weights |
| 2 | `11554a43…` | 19/20 | 13/15 plus 11/12 on the old held-out (spent) | 19/22 (one case added) | none left unseen |

The held-out set's three misses sent round 2 back to the grammar:

- **"in the dark wood"**: a word the lexicon also lists as a noun keeps its noun root, `mokan`.
- **"went below and …"**: a preposition with no noun after it is an adverb, `hosa`.
- **"left the hazel long"**: an adjective after its noun. Left out of this frozen network; the general compiler's to take.

Every difference left is a construction listed above under "What it doesn't do". Next held-out: write a fresh file
before the next round of edits.

```text
In the autumn of year 59 the order buried Einhar under his first oak.
Kavgurlomta yenun koral Tam han ruk unta hos Einharut golka.
kavgurlom-ORD year-GEN autumn-LOC Tam his oak first under Einhar-ACC bury-PAST.
```
