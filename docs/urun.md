# Urun, the precursor tongue

Ian, 2026-12-03: "Inside of the Grove of Einhar, I'd like to seed an abundance of emergent lore. Some in readable,
some in a fantasy language (create a program that translates into Urun - the precursor language) so players can
develop linguistics, etc."

Urun (literally "of the word") is the order's high speech. Bells, boundary stones, tallies and oaths were cut in it
before the Starfall, and the order's Cant and the Starwatch's Vigil both grew out of it. Nobody living speaks it. It
is a written tongue the player reads off stones, posts, tallies and pages, first by matching it against texts that
say the same thing in plain words and then by its rules, which hold everywhere.

It is a real language, not a cipher. A word means one thing wherever it is cut, and an ending does the same job on
every word. A player with a notebook can work it out without the skill, and the Linguistics skill
([languages.md](languages.md)) helps by showing the words the character knows.

## The language

| Feature | Rule | Example |
|---|---|---|
| Word order | Subject, then places and times, then object, then verb (SOV) | *Einhar rukut piraka*: Einhar oak-ACC plant-PAST, "Einhar planted the oak" |
| Articles | None | *bara*: "the hall", "a hall" |
| Case endings | On the last word of a phrase: `-t` object, `-n` of, `-l` in/at/on, `-k` from, `-r` to, `-s` with/by | *borul*, in the frame; *Einharun Hun*, Grove of Einhar |
| Joins | A one-consonant ending after a consonant takes `u`; a vowel ending after a vowel takes `y` | *ruk* + *t* = *rukut*; *kurla* + *im* = *kurlayim* |
| Plural | `-im`, not used after a number | *rukim*, oaks; *tai ruk*, two oak |
| Owners | Before what they own, in the genitive | *dunimun borim*, the bells' frames |
| Adjectives | After their noun | *dalo nesa*, the near cant |
| Places | Small words after the noun: *hos* under, *hal* over/up, *sel* beside, *tor* before, *bek* after, *gir* round, *ve* for | *ruk hos*, under the oak |
| Verbs | `-ka` past, `-ri` future, `-o` command, `-ash` done-to (participle), `-an` the doing (gerund), `ma-` not | *golash eka*, was buried; *makeso*, do not cut |
| "To be" | Nothing in the present; *eka* was, *eri* will be | *Dunimun borim ruk eka*: the bells' frames were oak |
| Speaking to someone | The one spoken to bare, after the verb, last, with no comma | *Onrot vahayo ummak*: safe-ACC keep-IMP daddy, "Keep safe, daddy" |
| Questions | *ne* at the end | *Nek dunimut dunri ne?* Who will ring the bells? |
| Said or known | The clause, then *ya*, before the verb | *... perari ya hat urka*: told him that (the hall) would open |
| Derivation | `-ur` one who does, `-la` place of, compounds head-last | *hunur* woodward (wood-one), *dunla* foundry (bell-place), *rukpip* acorn (oak-seed) |
| Numbers | In twelves: *un tai rin kav mas sef ol dus nev pel lom*, *gur* a dozen, *mog* a gross; `-ta` makes an order | 14 *gurtai*, 59 *kavgurlom*, 60 *masgur*, 200 *mogkavgurdus*; year 59 *kavgurlomta yen* |

Names stay as they are and take endings (*Einharun*, of Einhar). The order's own places have Urun names: *Dunla
Hosash* (the Sunken Foundry), *Ishbara* (the Wake Hall), *Ishteru* (the Wake Road), *Einharun Hun* (Grove of Einhar),
*Silkat* (the Starfall), *Masgur Yenim* (the Sixty Years), *Tam* (the order).

Twelves are the point of the numbers. The colliers' tallies give the years in figures, and the cant posts give the
same years in Urun, so the first thing a reader works out is how the order counted.

## The translator

`tools/urun/` turns English into Urun. It reads the tongue file the game ships
(`mods/exile-core/src/main/resources/data/exile_core/exile/tongues/urun.json`: sounds, grammar, names, lexicon and
coined words), so the tool and the game share one source.

```bash
python3 tools/urun/urun.py -g "Einhar planted the oak."
```

- `-g` prints the gloss under the Urun (`Einhar oak-ACC plant-PAST.`); `--json` prints the aligned words lore files
  hold (`[urun, english lemma, gloss]`); `--word oak` prints every form of a word; `--number 59` a figure in twelves.
- A word the lexicon lacks is **coined** from Urun's sounds, always the same, never a root already in use. `--learn`
  keeps it in the tongue file's `coined`, so later lexicon edits can't change it. Add a word to `lexicon` when it
  matters to the story (a compound or a reused root says more than a coined one).
- `--check` checks the lexicon (Urun's letters only; one root, one meaning unless listed in `shared`) and the
  fixtures in `tools/urun/tests/fixtures.json`, and that the books and inscriptions it writes are current.

**In the game.** The same translator runs in Java (`libs/exile-rules`, package `urun`: `Urun`, `UrunTranslator`,
`GroveTally`), so Legends can write Urun from a world's own names
([#3462](https://github.com/cybersicilian/exilecraft/issues/3462)). It is a line-for-line port and is held to the
Python: `python3 tools/urun/vectors.py` writes `libs/exile-rules/src/test/resources/urun_vectors.json` (the fixtures,
everything the Grove cuts, every Urun lore book, the lines Legends writes, figures and coined words), and `UrunTest`
must write each the same. Change the Python first, write the vectors again, then change the Java until the test passes;
`vectors.py --check` says when the file is stale. Both take names of the text's own (`proper`), kept whole as written.

The parser is made for plain written sentences, the pack's own voice. It handles subjects, objects, places, times,
"of", lists with "and", apposition ("Einhar, woodward of the order"), passives, "there was", commands, questions,
"to" + verb, "that" + what was said, and the one spoken to ("Keep safe, daddy", `Translator._vocative`). Relative clauses without "that" ("the oak he planted") and long nested
sentences come out muddled: write them as two sentences, then check the gloss.

## In the game

- **Books.** A lore book with `"tongue": "urun"` keeps its English as `source` and its pages as glossed Urun
  (`Einhar rukut|oak piraka|plant.`), written by `urun.py --write`. `Tongue.hear` reads a glossed line in Urun's own
  order: each word the reader knows shows as the word of ours it stands for, a nearly known one as a guess, the rest
  as cut. Reading teaches Urun like any foreign book, and the Cognates perk carries study between Urun, the Cant and
  Vigil (kin both ways).
- **Stones and posts** carry Urun on signs, cut in its own letters (the `exile_core:urun` font,
  [urun-script.md](urun-script.md)), from `exile_frontier/grove/inscriptions.json`, whose `script` says how each line
  is cut: `plain` in our letters, `loose` one rune per letter, `bound` a consonant and its vowel in one rune (as all
  Urun text is cut; `grove.py` wraps it at 26 of our letters a line). They are for the player's own working out: the
  name stone pairs a plain name with a cut one, and Hodd's two boards in the lodge pair ten loose letters with ours
  and show *ka ke ki ko ku* bound.
- **The Grove of Einhar** holds the first texts ([grove-of-einhar.md](grove-of-einhar.md) § Lore): a word list,
  plain texts that say what Urun ones say, and fourteen posts whose years count in twelves.

## Where it lives

- Language data: the tongue file above (`grammar`, `names`, `lexicon`, `coined`; `sounds` also feed the game's
  `Tongue`). Urun is listed with the other tongues ([languages.md](languages.md)), kin to the Cant and Vigil.
- Translator: `tools/urun/lang.py` (endings, joins, numbers, coined words), `grammar.py` (English parsed and set in
  Urun order), `urun.py` (the command), `grove.py` (the Grove's inscriptions and the books it rewrites),
  `tests/test_urun.py` (run `python3 tools/urun/tests/test_urun.py`).
- Game: `libs/exile-rules` `names/Tongue` (glossed lines), Exile Frontier `foundry/GroveLore` and `EinharsGrove`.
