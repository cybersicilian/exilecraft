# back: a conlang into English, by a hand-written transformer

Ian, 2026-12-03: "alright, can we write a translator that goes the other way?" and "I should like this to again, be
general for my conlang construction".

This is the reverse of `conlang.py`'s compiler. Give it any spec the compiler takes (a vocabulary list, a `.csv`,
a `.json`, or `urun`) and it writes a transformer that reads that language back into English. **Every weight is
written by the program from the spec's grammar lines.** Nothing is trained or fitted. The spec's grammar decides,
for example, which way a modifier looks for its noun, where a clause ends, and which case marks an object.

Translate a sentence back into English:

```bash
python3 tools/conlang/back/reverse.py examples/tazhri.txt "Ta mak rhun ath dovar mor keli."
```

Round-trip the spec's `[examples]`:

```bash
python3 tools/conlang/back/reverse.py examples/tazhri.txt --check
```

Round-trip any English lines (one per line, or a fixtures `.json`):

```bash
python3 tools/conlang/back/reverse.py urun --check tools/urun/wsp/cases/practice.txt
```

See what every attention head picked:

```bash
python3 tools/conlang/back/reverse.py urun --explain "Einhar teru sel ruk marut piraka."
```

Save the weights and print their SHA-256:

```bash
python3 tools/conlang/back/reverse.py urun --save /tmp/urun-back.npz
```

Run these from `tools/conlang/`, or give the spec's full path. `conlang.py back SPEC "text"` does the same.
Writing the weights and checking draw a progress bar on stderr (`CONLANG_QUIET=1` silences it).

## The check: a round trip

A conlang sentence has many English readings. Urun drops articles, so "the oak" and "an oak" are the same word.
So the check does not compare against a reference English sentence:

1. Take an English line.
2. Put it into the language with the forward network.
3. Read that back into English with this network.
4. Put the result into the language again.

The line passes when step 4 gives exactly the sentence from step 2. The printed `back:` line shows the English, so
a reader can judge it too.

## How it works

The analyser (`analyse.py`) and the English speller (`english_out.py`) stay outside the weights. Everything between
them is in the weights. The speller only says English's own choices: a lone owner goes in front ("the hall of the
prince" is said "the prince's hall", "the kings' halls"), which reads the same in every language (#2195).

- **Analyser.** It reads each word back into its root and endings by asking the language's own speller
  (`words.inflect`) which root and endings spell the word, so it can never disagree with the forward direction.
  It also does the following:
  - folds particles (`ta+`, `+x`) onto their word;
  - reads an article said as an ending (Vessan *kung-en*, the king) as part of the word, and an article said as a
    word (Vessan *ena*, Ostrak *ta*, Lirenna *lo* or *sa* by gender) as a word of its own that joins its noun's
    phrase, as a determiner does;
  - reads a gender mark on an agreeing word (Lirenna *grand-a*, *vell-o*) as part of the word. English has no
    gender, so the mark only has to be recognised, not translated;
  - reads a person ending on the finite word (Varr *dar-ek-im*, I built). In a language that drops subject
    pronouns, it puts a silent subject at the front of the sentence holding the pronoun the ending names ("I",
    "she" for a feminine third singular). The network says it only when the clause has no subject of its own;
  - reads number words as figures;
  - puts fixed names and unknown words into slots. An unknown word still sheds its endings when its stem is a
    coined word, and an unknown stem sheds a comparative or superlative ending (Tazhri *kurhol-ul* reads as
    "more <kurhol>", or "mightier" once the list has `mighty = kurhol`);
  - keeps a word's readings together when the language spells two roots the same way (Urun "marut" is great-ACC
    or chestnut-ACC), so the network can pick by context.
- **Complement clauses** ("the king said that the queen slept"). `clauses.py` finds each one from the
  language's complementizer (Sarn *+ke* on the clause's last word, Lirenna *ke+* on its first) and the spec's
  `complement` place: a clause marked at its end starts at its subject, the last bare noun phrase before the mark,
  so "king [queen [he slept ke] knew ke] said" nests. The network reads each clause on its own, and the English
  says the complement after its main clause's words with "that" in front. The decoder also says which source word
  each English word comes from, which is how it knows where the main clause ends.
- **Relative clauses** ("the king who built the hall", #2957). `clauses.relatives` finds each from
  `relative.mark`: from a mark on the clause's first word (Lirenna *ki*) it runs through its own verb group up to
  the next, where the host resumes; from a mark on its last word (Hesk *-ne*) it runs back through its verb group
  and the phrases before it, taking a bare phrase only when the clause has no object of its own and the host keeps
  a bare subject. `clauses.gap` says which role the unsaid pronoun had (an object of its own or no bare phrase: the
  subject; else, without an object case, the role the order puts on that side of the verb). The network reads the
  host without the clause, and the clause on its own with "who" (subject) or "that" (object) put back where the
  order puts that role; English says it, pronoun first, after the host noun. A mark on the far edge (a clause
  after its noun marked on its last word, or before it marked on its first) is read only roughly, and a language
  with no mark can't show where a relative clause is.
- **Question words** (#2955, #2956). A question adverb in the list (`where = ...`) reads back fronted with
  do-support. Where `wh.at: front` and there is no object case, a question word with another bare phrase before
  the verb is the object ("Elav lo rev facit?", What did the king build?), when the order puts S before V before O.
- **Speller.** It spells the English: irregular forms, plurals, "does" or "do", "was" or "were".

The network has seven parts:

| Block | Heads (what each attends to) | MLP (what it writes) |
| --- | --- | --- |
| A | previous token; next token | readings: is "kur" the noun "fire" or the verb "burn"? An adjective after a noun, or a noun of its own ("in the deep")? The verb group. Whether the word says "the" or "a". |
| B | neighbours' readings; a verb before or after; the nearest noun on each side | clause cuts (a conjunction with a verb on each side; the end of the verb group in a verb-last language, its start in a verb-first one); each modifier's noun, looked for on the side the spec's `np` template puts it; dates ("year 59") |
| C | the clause opener; on each noun, what its phrase holds (the case on its bearer, an adposition, a determiner, an owner, a count, adjectives, a date, an article) | the phrase's role from its case |
| D | members read their noun; a bare phrase earlier or later in the clause; the clause's verb, copula, modal and question; the clause opener | subject, object or place (bare phrases in the order the spec says S and O come); a place said before the subject; agreement |
| E | a member reads its noun's role, a word under "of" its owner's; the clause's subject; whether the clause has a complement | a predicate adjective ("the hall was not empty"); English zones; the word that opens each phrase in English, which takes the case's preposition, "the" or "a", a question's auxiliary and a comma; verb forms and auxiliaries ("did not cut", "will plant", "is cut"); the English lemma for the chosen reading; the sort key |
| F | `keys.block_f` with English as the target spec | rank |
| decoder | output position t reads the word ranked t | lemma, form, agreement, auxiliary, "not", preposition, article, date |

English is a spec like any other here: order SVOX; noun phrase det owner num adj N of; prepositions; verb group
mod cop V. So word order comes from the forward compiler's own `keys.key_table`, and only the reading side is new.

**Size.** For Urun, d_model is 3,379 and there are 51.5 million float32 weights. For Tazhri, d_model is 2,658 and
there are 34.9 million. Almost all of them are zero. The weights are rebuilt from the spec on every run, and none
are stored in the repository.

## Results (2026-12-04)

Pass means the round trip is exact.

| Set | Round trips | Role |
| --- | --- | --- |
| Tazhri `[examples]` | 10/10 | practice |
| Vessan `[examples]` ("the" an ending, "a" a word; SVOX) | 8/8 | practice |
| Ostrak `[examples]` ("the" a word last in its phrase, carrying the case; no "a") | 3/3 | practice |
| Lirenna `[examples]` (two genders; adjectives, determiners and articles agree; *ke+* complements) | 11/11 | practice |
| Varr `[examples]` (verb agreement, dropped subject pronouns, SXOV) | 12/12 | practice |
| Sarn `[examples]` (complement clauses inside a verb-last main clause, closed by *ke*; two deep) | 8/8 | practice |
| Osvtest `[examples]` (OSXV, head-final, tense and negation prefixes, base-8 numbers joined with "-") | 18/18 | practice: four misses fixed on 2026-12-04: stacked prefixes; hyphen-joined numbers; a pronoun recipient said as "gave her the gold"; and "hezesha", which spells both he-zesha (planted) and hezes-ha (build-LOC), now reads as the one whose endings fit the root (case on a noun, tense on a verb), the same on every run |
| Urun `tools/urun/wsp/cases/practice*.txt` | 32/35 | practice |
| Urun `tools/urun/tests/fixtures.json` | 20/22 | practice |
| **Urun `cases/heldout-urun.txt`** | **11/12** | held out: frozen before any weight was written (sha256 `5d06df5a…`), scored once on the frozen weights (`fbd20ebc…`) |
| **Tazhri `cases/heldout-tazhri.txt`** | **8/8** | held out: frozen the same way (sha256 `04099779…`, weights `eee773b0…`) |

The held-out miss was a bug, not a missing construction. The analyser named the future copula `cop_future` while
the network reads `cop_fut`, so "The hall will be empty." came back without "will". It was fixed after scoring, and
the practice sets were rechecked with no regressions. Both held-out sets are now spent: write fresh ones before the
next round.

**Articles.** A language with articles says which one it means, and the English follows it. A language with only
one article leaves the other bare, so a bare phrase reads as the article it lacks ("a" in Ostrak, which has only
"the"; no "a" before a plural). A language with neither, like Urun or Tazhri, gets "the" on every common noun, since
the round trip can't tell "the oak" from "an oak".

## What it doesn't do (yet)

These are tracked in [#2158](https://github.com/cybersicilian/exilecraft/issues/2158).

- **Reported speech without a complementizer**, participle phrases ("bells not yet cast", "left the cant uncut"),
  infinitives, and "Here lies X, …" with apposition.
- **"There is a grave under the oak"**: a subject after a place in a verbless clause.
- **A name as an owner without a genitive ending** (Urun "Einhar ruk", Einhar's oak).
- **Coordinated noun phrases with one shared case.** A bare "X and Y" takes one role (Varr "Har ta hrein", the
  king and the queen), but with a case only on the last conjunct, the words come back right only when the round
  trip doesn't depend on the case. A coordinated subject in the present doesn't yet take plural agreement.
- **Word choice where a root has several English words.** It takes the lexicon's first: Urun *teru* comes back as
  "way" rather than "road", *dalo* as "part" rather than "cant". "Went cold" comes back as "cool went", which still
  round-trips but reads badly.
- **"a" and none in a language without articles.** Urun and Tazhri phrases always come back with "the" ("of the
  stone" where the source meant "of stone"). Mass nouns and first mentions would need a rule the spec doesn't give.
- **Coined words.** They come back as `<word>` unless the spec's `coined` table names them; `conlang.py learn` writes
  a text's coinages into the list.
- **Size limits.** Sentences longer than 31 words, or with more than 12 names, figures and unknown words.
