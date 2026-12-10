# conlang: fantasy-language translators, compiled by hand

Give it a vocabulary list and a few grammar lines; it writes a transformer that translates English into the
language. No training: every weight is written by the program from the language's spec (weight-space
programming), so the same English always reads the same way and every choice can be traced to a head or a unit
(`translate --explain`). It is the Urun translator (`tools/urun/wsp`) made general: Urun is now one spec among
others (`adapters/urun_adapter.py`), and compiling it reproduces the hand-built Urun network.

```bash
python3 tools/conlang/conlang.py new mytongue.txt          # a starter list
python3 tools/conlang/conlang.py ask mytongue.txt --text "The king built the hall."   # what it still lacks
python3 tools/conlang/conlang.py translate mytongue.txt -g "The king built the hall."
python3 tools/conlang/conlang.py check examples/tazhri.txt   # the list's [examples] against the network
python3 tools/conlang/conlang.py back examples/tazhri.txt "Ta mak rh* dovar."   # back into English; _ and * mask letters
python3 tools/conlang/conlang.py learn mytongue.txt "The blaze took the throne."   # coin what it lacks, write it in (--dry to look)
python3 tools/conlang/conlang.py edit mytongue.txt "oak = dru (noun)" --drop "elm"   # change a list, keeping its comments
python3 tools/conlang/conlang.py pack mytongue.txt mytongue.conlang   # the .conlang v2 bundle (sections, hashes, scores)
python3 tools/conlang/conlang.py verify mytongue.conlang      # hashes, requirements, derived sections rebuilt the same
python3 tools/conlang/conlang.py info mytongue.conlang        # its sections and scores
python3 tools/conlang/conlang.py studio mytongue.txt          # Conlang Studio, the builder page (studio/README.md)
python3 tools/conlang/conlang.py save mytongue.txt out.npz   # the weights, with their sha256
python3 tools/conlang/conlang.py urun                        # parity with the Urun rule translator
```

Every verb takes a list (`.txt`), a `.json` spec or a `.conlang` bundle. A bundle is a zip of sections, one folder
each, registered in `sections/` (a new section is one module there: `sections/__init__.py` says what it defines);
`bundle.py` packs, opens (v1 too) and verifies them.

## The vocabulary list

One word a line, `english = word`, under `[nouns]`, `[verbs]`, `[adjectives]`, `[adverbs]`, `[pronouns]`,
`[determiners]`, `[conjunctions]`, `[prepositions]`, `[names]` (fixed names, `Sunken Foundry = Dunla Hosash`) or
with the class inline (`oak = dru (noun)`). A preposition can be a word (`under = sab`) or a case (`in = @loc`).
`[examples]` lines (`English => translation`) are golden checks. A `.csv` (`english,word,pos`) or a `.json` spec
also loads. Grammar is `# key: value` lines:

| key | values | Urun | example `tazhri.txt` |
|---|---|---|---|
| `order` | S, V, O, X (places, adverbs) in any order | SXOV | VSOX |
| `np` | `of owner num N adj det`, reordered, with `art` anywhere if articles are words | of owner num N adj det | det num N adj owner of |
| `adposition` | pre / post | post | pre |
| `case_on` | phrase_end / head | phrase_end | head |
| `verb_group` | `mod cop V` reordered | V cop mod | mod cop V |
| `plural_with_count` | yes / no | no | yes |
| affixes: `plural past future imperative participle gerund comparative superlative adverb ordinal negative` | `-x` suffix, `x-` prefix, `+x` particle after, `x+` particle before | `-im`, `-ka`, `ma-` ... | `-en`, `ta+`, `na+` |
| `case.NAME`, `role.object/possessor/time/recipient` | an affix; which case each role takes | acc gen loc all ... | gen only |
| `copula.present/past/future`, `modal.can/must` | words (present may be left out) | eka, eri; pa, tel | vai, vesa; pot, deb |
| `question` | word and `start`/`end` | ne end | ku start |
| `article.definite`, `article.indefinite` | a word (placed at `art` in `np`, or beside det) or an ending (on the word that bears the case, before the case) | none | none (`vessan.txt`: -en and ena; `ostrak.txt`: ta, last) |
| `genders`, `gender.default`, `gender.ending.X`, `gender.CLASS`, `agree`, `gender_on_noun` | the classes; a noun's class from the list (`queen = reine (f)`), an ending rule or the default; the mark agreeing words take; which kinds agree (adj det art num); whether nouns show their own mark. `article.definite.f` gives an article a form per gender | none | none (`lirenna.txt`: m f, -o -a, lo/sa) |
| `person.1sg` ... `person.3pl`, `person.3sg.f`, `pro_drop` | the subject's person and number on the finite word (the modal word, else the copula word, else the main verb; never an infinitive, imperative or participle), after the tense; a form per gender; `pro_drop: yes` leaves out a subject pronoun when a word agrees. A noun subject is 3sg, or 3pl when plural or joined by "and"; English "you" is read as singular | none | none (`varr.txt`: -im -ir -a/-e -um -ur -an, pro-drop) |
| `dual`, `person.1du/2du/3du` | an ending for two ("two kings", "both kings", "we two"); the verb's dual person falls back to the plural | -ad; -wa, -ka (Hesk) | none |
| `aspect.progressive`, `aspect.perfect` | endings on the main verb ("was building", "has built") | -ir, -an (Hesk) | none |
| `evidential.direct/inferred/reported` | an ending on the finite word, cued by an adverb (plainly, apparently, reportedly) | -ze, -mos (Hesk) | none |
| `object.complement`, `role.complement` | "left the hall empty": the adjective `after` the object as its own word, or in the object's `phrase`; and the case it takes | after, ess (Hesk) | phrase (Urun) |
| `complement`, `complementizer` | where a clause of saying or knowing goes: `S`, `X`, `O` or `V` puts it inside the main clause just before that part, `end` after it; the complementizer in affix notation, on the clause's last word (`+x`, `-x`) or first (`x+`, `x-`), whether the English says "that" or not | O, +ya | end, none (`sarn.txt`: V, +ke; `lirenna.txt`: ke+) |
| `wh.at` | a question word English fronts ("what did the king build?", "where did he sleep?"): `in_situ` says it where its answer would go (the object's place, with the object case; a place's), `front` first in its clause. Back into English the question word is fronted again, with do-support; a question adverb (`where = ...` under `[adverbs]`) reads back too (#2955), and in a language with no object case a fronted question word with another bare phrase before the verb reads as the object (#2956) | in_situ | in_situ (`hesk.txt` in situ, `varr.txt` front) |
| `relative.place`, `relative.mark` | a relative clause ("the king who built the hall", "the hall that the king built"): `after` its noun's phrase or `before` it; the relative pronoun is never said, and the mark, in the complementizer's notation, goes on the clause's first (`x+`, `x-`) or last (`+x`, `-x`) word (a bare word: beside the noun). Read back into English with who or that restored (`back/clauses.py`, #2957) | after, none | after, none (`hesk.txt`: before, -ne; `lirenna.txt`: after, ki) |
| `link`, `glide` | sandhi vowels | u, y | none |
| `base`, `digits`, `places`, `zero`, `join` | numbers in any base | 12, gur mog | 10, dek |

Words the list lacks are coined from the language's own sounds (counted from its words, or a `sounds` table in
JSON), the same on every machine. A coined word starts with the opening syllable of the language's words nearest
in meaning (`embed/semantics.py`, a 0.7 MB nano embedding distilled from nomic-embed-text by `embed/distill.py`;
`# families: no` turns it off), so "flame = aver" makes "blaze" a-... `learn` writes coined nouns, verbs,
adjectives and adverbs into the list under their class, so later coinages hear them; closed-class words (by, upon)
are left for you to give.

## How the network works

Seven encoder blocks and a one-head decoder, described in `program.py`: A reads neighbours and word readings, B
finds clause cuts and governors, C places each word (clause, after the verb or not, governor, case), D finds
phrase heads, E decides each word (root, endings, said or not) and its sort key, R gives a relative clause's words
their noun's key (`relative.py`), F ranks the keys; the decoder
reads words out by rank. A language's grammar is only which weights are written: the zone order comes from
`order`, the slot order in a noun phrase from `np` (`keys.py`), the case bearer from `case_on` and the template
(`program.bearers`), roots from the lexicon. `words.py` spells the result (endings, sandhi, numbers, coining).

## Measured (2026-12-03)

- Urun through the general compiler: 32/35 practice lines and 19/22 golden fixtures identical to the rule
  translator, the same lines the hand-built network misses (complement clauses, "not yet cast", "left ... uncut").
- Urun held-out (12 lines, frozen, sha256 3d4efa98...), evaluated once: 10/12. Misses: "the dark wood" (the network
  uses the adjective *mok*, the reference the noun *mokan*) and "left the hazel long" (read as a state adjective).
- Tazhri, a second language with hand-written expected lines (verb-first, prepositions, particles): 10/10.
- Osvtest (`examples/osv-test.txt`, Ian's test language): object first (OSXV), head-final, hissing sounds, eight
  cases, base 8, tense prefixes: 18/18 hand-written expected lines. It found one bug the Urun order hid: a leading
  auxiliary ("Did the king see") counted as the verb, so the subject joined the objects; now only the verb that
  ends a verb group (`vmark`) starts what comes after the verb.
- Articles (2026-12-04): Vessan (definite ending, indefinite word) 8/8 and Ostrak (article word last, carrying
  the case) 3/3, hand-written lines.
- Gender (2026-12-04): Lirenna (two genders by list, ending rule and default; adjective and determiner
  agreement; gendered article words; a predicate adjective agrees with the subject) 9/9 hand-written lines.
- Verb agreement (2026-12-04): Varr (six person endings, a feminine 3sg, pro-drop; the person lands on the modal,
  the copula or the verb; "the king and the queen" is plural; a subject after a fronted place phrase or after a
  leading auxiliary or modal still counts) 12/12 hand-written lines.
- Complement clauses (2026-12-04): Sarn (verb-final, the clause inside the main one before its verb, closed by
  +ke; with and without "that", nested two deep, followed by an "and" clause) 8/8, and Lirenna (ke+ before an
  after-placed clause) 2 more lines. A clause starts at "that" with a verb on each side and a new phrase next, or,
  after a verb of saying or knowing (english.REPORT), at a phrase whose noun has a finite verb next ("told him the
  hall would open"). Ranking nests: a clause's words from the complement's place on wait for it.
- Relative clauses (2026-12-09): Hesk (before its noun, -ne on the clause's last word) 5 lines and Lirenna (after,
  opened by ki; the pronoun takes its noun's gender) 5 lines. A relative pronoun opens a clause whose words get
  their own clause and keep a link to the host clause (`relative.py`); the host resumes at the next verb group, and
  ranking slots the clause before or behind the host noun's phrase (block R copies the noun's sort key).
  Since #2964: commas around the clause are dropped as it is read; two relatives in one host clause follow their
  nouns' order, not English's (x_sib; `osv-test.txt`); a finite verb right after "was old" is still a verb. Hesk
  and Lirenna 8 lines each. Since #3028: a complement clause inside a relative one ("the king who said that the
  queen slept built the hall"): the host resumes after the complement's verb, the complement ranks inside the
  relative, and a last-word mark goes on the complement's last word when the complement ends the clause (Hesk 2
  lines, Lirenna 1). Not read back into English yet.
- Spelled-out numbers equal their digits ("one hundred and forty-four" = 144, "two dozen" = 24) for 0-9999 in four
  spellings each: `python3 tools/conlang/tests/test_numbers.py`.

A progress bar on stderr shows compiling (each block) and checking (each line): `CONLANG_QUIET=1` silences it,
`CONLANG_PROGRESS=1` forces it in a pipe. There is no training to wait for; compiling is the whole build.

## Masked words: partial readings

Hide what you don't know of a word and `back` reads what is left: `_` is one unknown letter, `*` (or `…`) any
number of them.

```bash
python3 tools/conlang/conlang.py back examples/osv-test.txt "Theshes thusa hehe*."
python3 tools/conlang/conlang.py back examples/varr.txt "Har d_vu da*."
```

Each masked word is matched against every root and ending the language has, spelled by its own speller, so a
reading can never disagree with the forward direction (`mask.py`). The report gives, per masked word, how many
readings fit and what they all share ("always hall; always case acc"), the likeliest few, and then English lines.
A set of endings that fits many roots (or a root the lexicon lacks) keeps the root blank and keeps the English
ending: "The king ___-ed the hall" (`hehe*` is some verb in the past, one of 6). The blank is read as a noun, a
verb or an adjective, whichever can carry its endings and most of the fitting roots are. Endings are tried in the order they
fit the word's place, learned from the language's own `[examples]` (`mask.Usage`: each ending by whether the word
is first or last and by the endings of the words either side, so Osvtest's first word takes an object's -es and
Varr's last word a person). A line marked `=` translates forward to the very
words it was read from: a reading the language would actually say. A mask with fewer than two letters reads only
as an unknown word. `python3 tools/conlang/tests/test_mask.py` hides each word of every golden line (first two
letters and `*`, then one letter as `_`) and counts how often the true English stays among the lines.

## Sentence structure by example

Say how a sentence moves with English words in the language's order, and let the grammar be found
(`structure.py`). A list's `[structure]` section holds an English sentence and its mock-up:

```text
[structure]
The old king built a great hall.  =>  king old hall-ACC great PAST build
The king did not see the stone.   =>  king stone-ACC NEG-see-PAST
```

Endings are tags in capitals, as the gloss writes them: `hall-ACC` a suffix, `NEG-see` a prefix, a capital word
alone (`PAST`) a particle. A mock with no tags compares word order only. The search compiles and checks whole
candidates over the switches (order, np, adposition, case_on, verb_group, question, complement, and suffix, prefix or
particle for each ending a mock shows) until every gloss matches its mock; what no switch can say is listed, word
by word, as an oddity a new rule would have to cover.

A mock may be typed in plain words: `suggest.py` reads the English line (a small decision list over its parse:
tense, negation, number, person, case; a word after "did" or "will" is the verb even when the lexicon lacks it)
and suggests each word's tags, spelled as the gloss spells them, with "did", "not" and unsaid articles dropped; a
tag the language has no ending for yet is named, not written. The same parse scores every candidate switch by how
many word pairs of the mocks it puts in order (subject before object, adjective after noun, prefix or suffix), so
the search compiles the likely switches first and stops at the first that matches every mock.

```bash
python3 tools/conlang/conlang.py structure examples/kesh.txt            # the switches found, and the oddities
python3 tools/conlang/conlang.py structure examples/kesh.txt --apply    # and write them into the list
```

## A seed in, a .conlang out (`seed.py`)

Every grammar switch comes from the seed list: stated as a `# key:` line, or inferred from what the list holds
(Ian, 2026-12-04; [#2199](https://github.com/cybersicilian/exilecraft/issues/2199), docs/conlang.md principle 5).
`seed.py` infers what the seed leaves out, compiles the result (the WSP build: weights written, not trained) and
packs it, with an `inference/` section recording each switch's source and the seed itself.

```bash
python3 tools/conlang/seed.py mytongue.txt                 # infer, compile, write mytongue.conlang
python3 tools/conlang/seed.py mytongue.txt --dry           # infer and report only
python3 tools/conlang/seed.py mytongue.txt --codify        # write the inferred switches into the seed as lines
python3 tools/conlang/seed.py mytongue.txt --watch         # build again each time the seed is saved
python3 tools/conlang/tests/test_infer.py [--full]         # the rule, the speed premise, recovery
```

Three sources, in order of trust:

- **stated:** a header line; never overridden.
- **word list:** `of = @gen` names a case, `queen = reine (f)` a gender, `the = lo` / `a = ena` the articles,
  `was = vai` the past copula, `can = pot` a modal, `one = un` ... `ten = dek` the digits, base and place words
  (`infer/lexical.py`).
- **examples:** the probe network marks, with a stand-in ending each, which switches go on which word; each
  `[examples]` translation is matched against it by root, and what is left on a word (`rhun-en`) or alone beside
  it (`ta mak`) proposes values. A greedy, consistent split picks endings that share a word (`dar-ek-a`,
  `dar-ek-an`: past `-ek`). The search then tries the proposals and each switch's small domain (word orders,
  pre/post, the flags) with the compiler and keeps a value only when the examples read better (`infer/search.py`).
  `[structure]` mock-ups count too.

What nothing shows keeps its default and is listed ("not shown by the seed: copula.future, modal.can"), so a line
or an example can be added. Values the examples can't tell apart (two noun-phrase orders that say every example
the same) are settled by whichever the search met first; add an example that separates them if it matters.

A switch is found only if a Route in `infer/routes.py` says how: adding a switch to `spec.DEFAULT_GRAMMAR` means
adding its Route too (an ending needs only `ending=True`), and `tests/test_infer.py` fails until it is there.
The search is fast because the network never reads an ending's sound or form, only whether it is there: grammars
that differ only in endings share one compiled network and are just re-spelled (the test checks this premise).

## Not yet expressible (the switches to add next)

A "that"-less clause whose subject is two nouns joined ("said the stone and the hall were old" reads as two clauses). It needs a new spec switch plus the units that read it; [#2154](https://github.com/cybersicilian/exilecraft/issues/2154). Landed from that list: a complement clause inside a relative one (#3028, 2026-12-09); comma-set relatives, two relatives out of English order and a verb after a predicate adjective (#2964, 2026-12-09); relative clauses read back (#2957), question adverbs read back (#2955) and a fronted question object without case (#2956), 2026-12-09; relative clauses forward (`relative.place`, `relative.mark`, #2204, 2026-12-09; relative.py; examples/hesk.txt before, lirenna.txt after); question words (`wh.at`, #2203, 2026-12-09; examples/hesk.txt in situ, varr.txt front); on 2026-12-04: dual, aspect, evidentials, object complements, coordinated pronouns ("he and I" = 1pl) and a long fronted place phrase, all with golden lines (examples/hesk.txt, varr.txt, lirenna.txt).

## Register (speaker and listener)

`speak.say(spec, english, speaker, listener)` and `speak.read(spec, native)` are the register hook: with a culture section they go through its level for the pair (culture/), and with none they are the plain networks. Test: `python3 tools/conlang/tests/test_register.py`.

## Culture: classes, registers and sayings

A list may carry a culture: `[culture]` seeds, `[classes]` with ranks, `[registers]` (levels by the rank gap between
listener and speaker, each changing pronouns, words, endings, a particle or a title), `[address]`, `[idioms]`,
`[aphorisms]` and `[oaths]`. Whatever the list leaves out is generated from the seeds, the same on every machine,
each saying translated by the language's own network so it reads back. It packs as the `culture/` section. The schema
and how to write it: [docs/conlang-culture.md](../../docs/conlang-culture.md) (#2176).

```bash
python3 tools/conlang/culture/cli.py translate examples/tazhri.txt --register carter:king "You saw the hall."
python3 tools/conlang/culture/cli.py back examples/tazhri.txt "Rhunar, ta conor vosar palath eth."
python3 tools/conlang/culture/cli.py show examples/varr.txt      # what Varr's seeds made
python3 tools/conlang/culture/test_culture.py
```
