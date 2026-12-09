# Conlang culture: classes, registers, respect, idioms and aphorisms (#2176)

Ian, 2026-12-04: "We need other sociolinguistic features as well that tie into the language's culture (class-based
figures of speech, terms of respect, aphorisms, etc.)" This is principle 4 of the conlang project
([conlang.md](conlang.md)), the Culture lane. The code is `tools/conlang/culture/`; the `.conlang` module is
`tools/conlang/sections/culture.py`.

A language's culture is one section of its list file family. It says who speaks to whom (classes), how speech changes
with that (registers), how people are named and greeted (address), and what they say (idioms, aphorisms, oaths). The
translator applies the registers both ways; the idioms and aphorisms are sentences in the language's own words and
grammar, so they translate both ways too.

## Ian's calls (by card, 2026-12-04)

- **Classes:** each language lists its own social classes, each with a rank. A language that names none takes the
  shared default (below). The translator only compares ranks.
- **Levels:** each language declares its own register levels (two to five), each picked by the rank gap between
  listener and speaker.
- **What a level changes:** all four kinds, each a switch a language uses or leaves off: pronouns, honorific and
  humble affixes, word swaps (a high and a low word), and particles and titles.
- **First languages:** Tazhri carries an authored culture, Varr a generated one.

## The sections

All of them are optional. With none, a language has no culture and the register does nothing.

### `[culture]`: the seeds

```text
[culture]
environment = steppe        # steppe forest mountain coast desert marsh underground river tundra
livelihood = herding        # farming herding fishing mining smithing trade raiding hunting scholarship
values = honour, kin        # honour kin thrift learning cunning strength hospitality silence order
faith = ancestors           # ancestors sky stars sea fire none
hierarchy = steep           # flat steep caste
generate = yes              # fill what the lists leave empty (default yes); "no" keeps only authored lines
per_class = 2               # generated sayings per class (default 2)
```

The seeds feed the generator (below). A seed outside the lists is kept and reported by `check`; the generator then
draws on the others.

### `[classes]`: who speaks

```text
[classes]
king = 4 | rule, war
priest = 3 | faith
builder = 2 | craft
carter = 1 | work, trade
beggar = 0 | low
```

`name = rank | domains`. A higher rank is a higher station. Domains say what a class talks about, and the generator
draws its sayings from the matching seeds: `rule`, `war`, `kin` from values; `faith` from faith; `craft`, `trade`,
`work` from livelihood; `land`, `low` from the environment.

**The default classes**, when a language lists none: ruler 4 (rule, war), priest 3 (faith), artisan 2 (craft, trade),
commoner 1 (work, kin), outcast 0 (low). A `flat` hierarchy squeezes them to ranks 2, 2, 1, 1, 0.

### `[registers]`: how speech changes

Levels are listed with the gap they answer to, `gap = listener rank - speaker rank`. The first level whose condition
holds is the one used, so list the narrow ones first.

```text
[registers]
exalted = above 2           # gap >= 2
deferent = above            # gap >= 1
plain = equal               # gap == 0
curt = below                # gap <= -1
beggar -> priest = deferent           # a pair the gap alone doesn't settle: speaker -> listener
exalted.pronoun.you = vosar           # pronoun swap: a level's "you", "your", "i", "me", "my"...
exalted.word.hall = palath            # word swap: the native word for an English lemma at this level
exalted.word.see = conor
exalted.humble = -um                  # on the finite word when the speaker is the subject ("I", "we")
exalted.particle = +eth               # a word at the sentence's end (+x) or start (x+)
exalted.vocative = yes                # the listener's title (from [address]) opens the sentence
deferent.pronoun.you = vos
deferent.honorific = -ri              # on the finite word when the listener is the subject ("you")
curt.pronoun.you = tu
curt.word.see = gaz
curt.particle = ha+
```

`verb = -x` adds a polite ending on the finite word whoever the subject is.

Conditions: `above`, `above N` (gap >= N), `equal`, `below`, `below N` (gap <= -N), `any`. A level with no rules
still names a level (it is the plain speech of its range). Affixes use the list file's notation (`-x` suffix, `x-`
prefix, `+x` particle after, `x+` particle before). Swapped words go into the lexicon before the network is compiled,
so they take endings, agreement and order like any word; affixes, particles and titles are added after.

The **finite word** is the one that carries person, else the modal or copula, else the first verb; what the network
glosses tells which.

### `[address]`: titles, greetings, farewells, kin terms

```text
[address]
title.king = Rhunar | high king
title.beggar = Tu | you there
stranger = Sarovan | road-guest | how to address someone whose station is unknown
greet.deferent = Ved ma dovar ohov. | We see your hall. | a greeting to a superior
greet.plain = Haz sar. | Keep the road. | hello, and goodbye
farewell.curt = Ost. | Stand. | goodbye, to an inferior
kin.father = athon | old one
```

`key = native | literal | meaning`; the meaning may be left off when the literal says it. `title.<class>` names a member
of that class and is the vocative a level with `vocative = yes` uses. `greet.<level>` and `farewell.<level>` are said at
that level; `stranger` is how to address someone whose class is unknown; `kin.<relation>` are kin terms.

### `[idioms]`, `[aphorisms]`, `[oaths]`: what people say

```text
[idioms]
Ta mak on dovar ni sar. | He built the hall in the road. | to get in everyone's way | carter, builder | stand in the way; get in the way
[aphorisms]
Mak bor kelen dovar. | Many stones build the hall. | small things add up | builder, carter | every little helps
[oaths]
oath: Ved kelen ath nimin. | The old stones see the word. | I swear it | all | I swear; I swear it
curse: Sa na haz ir dovar ohov. | They will not keep your hall. | may your house fall | beggar, carter | damn you
euphemism: Nani on sub tirr. | He sleeps under the oak. | he died | all | he died; he passed away
```

`native | literal | meaning | classes | english`. `classes` is a comma list or `all` (the default). `english` is the
English idiom or saying it answers to, `;` between several; translating any of them gives the native line. In
`[oaths]` each line starts with its kind: `oath`, `curse`, `insult` or `euphemism`.

**Authored lines always win.** A generated line is dropped when an authored line has the same meaning for the same
class, or the same English.

## Translation

- **Forward with a register** (`speaker:listener`, both class names): the level is picked, its word and pronoun swaps
  go into the lexicon, the network runs, then the affixes, particle and vocative are added. A whole sentence that is a
  known English idiom, aphorism or oath (its `english`, its literal, or its meaning) becomes the native line.
- **Back:** a line that is a known idiom, aphorism, oath or greeting reads as its literal gloss and meaning. Otherwise
  the level's particles, titles and affixes are taken off and its words mapped back, the level is named, and the plain
  text goes to the reverse translator.
- The hook: `Culture.level(speaker, listener)` gives the `Level`; `culture.register.forward_spec(level, spec)` (compile
  that), `register.dress(level, pairs, english, spec)` on the network's (word, gloss) pairs, and
  `register.undress(culture, text, spec)` before the level's own reverse network (`forward_spec(level)`, so its swapped
  words read). `Culture.saying(english)` and `Culture.reading(native)` find a known saying either way. `culture.Tongue`
  does all of it (`say`, `read`); the translation lane wires it into `conlang.py translate --register` and `back`, and
  until then `python3 tools/conlang/culture/cli.py` does both. A coined word is the same whatever line came before:
  each line coins from the same state.

```bash
python3 tools/conlang/culture/cli.py show examples/tazhri.txt
python3 tools/conlang/culture/cli.py translate examples/tazhri.txt --register carter:king "You saw the hall."   # Rhunar, ta conor vosar palath eth.
python3 tools/conlang/culture/cli.py translate examples/tazhri.txt --register all "You saw the hall."          # every pair
python3 tools/conlang/culture/cli.py back examples/tazhri.txt "Makar, ta vedri vos dovar eth."                # You saw the hall. [deferent]
python3 tools/conlang/culture/cli.py generate examples/varr.txt            # what the seeds make (--write puts it in the list)
python3 tools/conlang/culture/cli.py check examples/varr.txt               # classes, levels, every saying both ways
python3 tools/conlang/culture/test_culture.py                             # both examples, registers, determinism
```

## The examples

- **Tazhri** (authored, `generate = no`): road-builders and carters under a high king. Five classes (king, priest,
  builder, carter, beggar), four levels (exalted, deferent, plain, curt) using all four kinds of change, titles,
  greetings, three idioms, four aphorisms and one of each oath kind. "You saw the hall." is *Ta ved ol dovar.* between
  equals, *Makar, ta vedri vos dovar eth.* from a carter to a builder, *Rhunar, ta conor vosar palath eth.* from a carter
  to the king, and *Ha ta gaz tu dovar.* from the king to anyone below him.
- **Varr** (generated): only the seeds (mountain, mining, strength and kin, ancestors, caste). The generator gives the
  five default classes, four levels with coined pronouns, endings and particles, a title per class, two sayings per
  class and the people's oath, curse, insult and euphemism, every one translated by Varr's own network.

## The generator

Seeds -> motifs -> sayings, the same on every machine (every pick is a sha256 of the language's seed, the class and a
count; no `random`).

1. **Motifs.** Each seed value gives words for slots: a beast, a place, a food, a danger, a prize, an elder (who is
   revered), a growth (a plant), a small thing, a tool (`culture/motifs.py`). Herding gives sheep, milk, crook, flock,
   wolf; ancestors give ancestor, grave, bone; steppe gives horse, plain, wind, grass, dust.
2. **Sayings.** A table of meanings every people has a saying for (patience pays, pride falls, many hands, hard times
   end, greed loses all, know your place...), each with an English template over the slots, the English idioms it
   answers to, its kind (idiom, aphorism, oath, curse, insult, euphemism) and the domains that say it.
3. **Per class:** `per_class` meanings whose domains match the class's, slots filled from the seeds that class draws
   on. Plus one oath, curse, insult and euphemism for the whole people.
4. **Native text** is the language's own translation of the literal, by its network, so every generated saying is
   built from its words and grammar and reads back. A word the lexicon lacks is coined from its sounds, as anywhere.
5. **Classes and levels**, if the list gives none: the default classes (above), and levels by hierarchy: `flat` two
   (plain, familiar), `steep` three (deferent, plain, familiar), `caste` four (exalted at gap 2 too). A generated level
   coins its pronoun, its polite ending and particle from the language's sounds.

`cli.py generate --write` writes the generated lines into the list as authored ones, to edit by hand.

## The `.conlang` section

`culture/` in the bundle: `culture.txt` (the list's culture sections verbatim: the source, lossless) and `culture.json`
(the resolved culture, authored and generated lines with their native text, for loaders that don't run Python, like
the game). `requires: ["lexicon", "grammar"]`. `check` reports unknown seeds, classes a line names that aren't listed,
levels no gap reaches, and sayings whose native text no longer reads back.

## In the game (later, #1724)

NPC speech picks its level by speaker and listener standing (a townsperson's class against the player's standing in
town); Linguistics reveals an idiom's meaning (below a threshold the literal shows, above it the meaning). The
Peoples' naming cultures (`docs/naming.md`) and faction data seed the classes. That work is its own issue, under #1724.
