# Skald: the quest language (design)

Ian, 2026-12-01: "we'll want to make almost a sophisticated scripting language of quests, triggers, cues, conditions,
etc. to support a framework while also being easily manipulatable and distribuatable across context for localized
modifications." His two conditions: the compiler into Java is written in TypeScript and can also compile to
TypeScript, and Curve does the validation.

"Skald" is a working name. Status: every phase is written and in the repo at [tools/skald](../tools/skald/README.md) (P0 #1723, P1 #1970, P2 to P7 #1722; see § Phases for what each still waits on: the Java has not been compiled, and the new laws are not proven in Curve). Epic: [#1722](https://github.com/cybersicilian/exilecraft/issues/1722).

## In short

- **One small language** for quests, triggers, conditions, cues and patches, in text files (`*.skald`).
- **One intermediate form (IR)**, defined once as Curve datatypes. The compiler's TypeScript types come from it, and so
  do Java records. Quests, conditions and patches mean what the Curve definitions say they mean.
- **A TypeScript compiler** (Bun, `tools/skald/`) reads the text, checks it with the Curve module and emits three
  things: Java for the pack's own scripts, TypeScript for tools and tests, and IR JSON for datapack overlays. All three
  run the same semantics.
- **Curve proves the checker's laws** and emits it as a guarded `.mjs` with `.d.mts`. The laws are Ian's
  (`LAWS.curve`); the proofs are ours.
- **A patch is data, not a fork.** A localized change names the part it touches and the context it is for (a ring, a
  culture, a house, a server). Two patches that don't touch the same part give the same result in either order.
- **It replaces nothing on day one.** It starts by taking over one archetype, proven against the Java it replaces.

## What exists (surveyed 2026-12-01, 6516c525)

The pack's quests are Java (`libs/exile-rules` `story`: `Hooks`, `Arcs`, `Plot`). Its conditions are spread over
about ten formats, and nothing in the mods reads the `story` package yet.

| Piece | Where | What Skald does with it |
| --- | --- | --- |
| Quest model: `Questline`, `Undertaking`, `Objective`, `Verb`, `Ending`, `Deed`, `Reward`, `Ref` | `libs/exile-rules` `story` | **Compiles to it.** Cast members are per-world ids, so a script binds roles by query and never holds ids |
| `Plot` builder (`talk`, `find`, `slay`, `recover`, `deliver`, `end`...) | `story/Plot.java` | the verb vocabulary of Skald |
| Static half of `Checks` (1-7 undertakings, at least 2 endings, distinct ending verbs, at least 2 approaches, verb and target kinds) | `story/Checks.java` | the first checker laws |
| `KeyCondition` (`All`, `Any`, `Not`, `Holding`..., with a conservative `disjoint`) | `libs/exile-rules` `keys` | the condition core, generalised. Its `disjoint` proof was duplicated by hand in `pack/tools/keybinds/keybinds.py` until L10 took it over (`tools/skald/src/keys.ts`, 2026-12-13) |
| Trigger bus `ExileHints.fire(player, trigger, subject, amount)` (about 43 call sites), advancement criteria, world flags | Core `hints`, `progress`, `world` | the trigger sources |
| `ServiceGate.Condition`, arrivals' `registerKind` | Commons | the pattern to keep: a condition explains its own refusal, and an open registry of kinds |
| Match grammar (id, `*`, `#tag`, `\|`) | Core `progress/Match` | the item and block matcher |
| `Words.letter`, Core `Talk`, `Scenes` cues, chronicle templates | Core `cue`, `scene` | the cue targets (letters with replies wait on #1698) |
| `gen.py` (JSON source to advancements, with `--check` for staleness) | `tools/advancements` | the build pattern to copy |
| `libs/exile-rules/src/test/resources/recipe_rules_cases.txt`, run by Java and Python | `libs/exile-rules` | the parity pattern to copy: one corpus, every implementation |
| TypeScript, Curve, Node in CI | none | new: a Bun toolchain and Curve, with Python staleness checks in CI |

**Gaps Skald fills:** archetypes, casting and arcs as data; one condition core; branching choices with data-driven
effects; a defined overlay order (the datapack loaders disagree today); lang text for `story.*` and `epithet.*` keys.
It needs, and does not replace, the play-side runtime (#1660).

## The language

**Surface (Ian, 2026-12-01: "something efficient for LLMs to write and for code to interpret").** Two forms, one meaning:

- **Text** for authors and models: one statement per line, the first word is the keyword, two-space indentation, no
  braces, no closing words, no optional punctuation. The grammar is LL(1), so a parser reads it in one pass without
  lookahead, and `fmt` prints one canonical spelling, so a model's edit changes only the lines it means to. Names are
  short dotted ids; ids are stable (`lost_heirloom/setup/letter`), which is also how a patch names a part.
- **IR** for code: flat tables of records indexed by integer id (conditions, beats, goals, endings, cues), content
  hashed, so the interpreter walks arrays instead of text. Every IR file can also be written as JSON with a published
  JSON Schema, so a model in structured-output mode can write a quest directly and code checks it the same way.
- A published grammar (EBNF and the GBNF form used for constrained decoding) ships with the compiler.

**Measured (P0, 2026-12-03).** The sample quest file (two quests and a trigger) in three candidate surfaces, every one
lowering to the same IR (same content hash). Tokens are Gemma 4's tokenizer, run locally (`tools/skald/bench/tokens.py`);
parse time is Bun 1.3.12 on Ian's Mac, the median of 20,000 parses into the syntax tree (`bun bench/syntax.ts`).

| Form | Bytes | Tokens | vs text | Parse, µs |
| --- | ---: | ---: | ---: | ---: |
| Indented keywords (`.skald`, the design above) | 1,558 | 434 | 1.00x | 25.5 |
| S-expressions (the same tree in parentheses) | 1,664 | 530 | 1.22x | 35.7 |
| JSON of the syntax tree, minified | 3,267 | 940 | 2.17x | 19.4 |
| JSON of the syntax tree, indented | 9,175 | 2,283 | 5.26x | 22.5 |

The indented keyword form is the cheapest for a model to write (S-expressions need 22% more tokens, JSON at least twice as
many), and every form parses in tens of microseconds, so the surface stays as designed. JSON's time is `JSON.parse` alone,
with no checking of the shape, while the text and S-expression times include the parser's checks; JSON stays the
structured-output and datapack form (IR JSON), not an authoring surface. One tokenizer was measured; another model's
tokenizer may shift the ratios but is unlikely to reorder them.

The sample follows `Arcs.recovery` (goals, deeds, rewards and endings as the Java has them), with two things Skald adds
(the letter cue and the lapse) and two it leaves out (the shape's reversal, and skipping `reach` in the site's own
land). It is `tools/skald/samples/heirlooms.skald`, and the P0 compiler reads and checks it (`bun test` in `tools/skald`).
The facts and events in `bad_harvest` are `exile.realm`'s own since P1 (#1970): `season.turn` is the world turn and
`town.fed` and `town.player` read the town's ledger (`TownView`). That edit moved each form's size by one byte; the
tokens in the table above were not measured again.

```
package exile.heirlooms 1.0
use exile.realm

quest lost_heirloom on lead HEIRLOOM_LOST
  cast
    role patron lead.patron
    role prize  lead.prize
    role place  lead.place
    role home   lead.home optional
    role site   lead.site optional
  beat setup
    cue letter patron player story.recovery.setup patron prize
    goal talk patron
  beat complication
    goal read site when cast site
    goal reach place
    goal recover prize
  choose
    road return
      goal deliver patron HEIRLOOM prize
      deed ARTIFACT_RETURNED prize patron.house
      coin home when cast home
      gain patron.house
      title CHAMPION patron.house
    road keep
      goal recover prize
      deed ARTIFACT_KEPT prize
      heirloom prize
      loss patron.house
  lapse after 12d

quest taken_heirloom on lead HEIRLOOM_TAKEN
  cast
    role patron lead.patron
    role rival  lead.rival
    role prize  lead.prize
    role place  lead.place
  beat setup
    goal talk patron
  beat complication
    goal find rival
  choose
    road steal
      goal reach place
      goal take prize
      deed ARTIFACT_RETURNED prize patron.house
      gain patron.house
      title CHAMPION patron.house
      loss rival.house
    road ransom
      goal talk rival
      goal deliver rival ENVOY_OFFER
      deed ARTIFACT_RANSOMED prize patron.house
      gain patron.house
      gain rival.house
  lapse after 12d

trigger bad_harvest on season.turn
  when town.fed town < 600
  when town.player town is no
  limit town 1 per year
  cue rumour town rumour.bad_harvest town
```

Every road is an ending. Its goals come first, and its last goal is the ending's verb, as `Ending` requires.

Added with P2 to P6 (#1722):

- **A road may have a `when`** after its tenors (`road price for debt duty when cast home`): it is offered only where
  the condition is yes. Two roads with no `when` must stay open in every tenor, so a choice is never empty (L5).
- **`variant of <quest>`** under a quest says it knowingly shares another's beats and roads; it must then differ in
  tone and in tenor (V10).
- **A goal** is `goal <verb> <role> [<carry> [<role>]]`; `deliver` and `escort` name what they carry, `take` may.
- **A cue** is `cue <kind> <to> <text key> [roles...]`; a letter names who writes it first:
  `cue letter <from> <to> <text key> [roles...]`.
- **A patch sets** a cue's `to` or `key`, a goal's `target`, a quest's `tone` or `tenor` (words joined by commas),
  its `lapse/after`, a road's `for`, and a trigger's `limit` (`once` or `<count>/<period>`); it **disables** any
  named part. A patch's version is `1.0`, `1.*`, `>=1.0` or `1.0-1.4`; a context value of `*` is every value.
- **A limit's period** is `day`, `week`, `season`, `year` or `ever`.

- **Facts and conditions.** A fact is a question with a typed answer: yes, no, or unknown (the chunk isn't loaded, the
  server can't say). Conditions are `all`, `any`, `not`, comparisons and counts over facts. A gate opens, and a trigger
  fires, only on yes; unknown never opens a gate, and `not unknown` stays unknown. A condition can explain
  itself (`explain`), as `ServiceGate` does.
- **Triggers** are `on` an event, `when` a condition, with a limit (`once`, a cooldown, a count). They start quests or
  run cues; they never change facts themselves.
- **Cues** are outputs: a letter, a talk line, a rumour, a journal entry, a scene, an atlas pin, a sound. They follow
  `docs/feedback.md` (no HUD text, chat or titles). Text is always a lang key with named roles, so the writer (#1656)
  can replace it later and nothing invents a name.
- **Deeds and rewards** are the only effects that change the world, and they come from the declared `Deed.Kind` and
  `Reward` types. A script can't invent one, and `Reward` can't express XP (house rule 8).
- **Flow is structured, with no jumps.** A quest is beats, choices and endings. There is no "go to": `retry` with a
  count is the only loop. So every way through a quest reaches an ending (or lapses), and the Curve checker sees it.
- **Vocabulary.** A vocabulary file declares the facts, triggers, verbs, cues, roles, deeds and rewards a package may
  use, with their types. The pack's is `exile.realm`, checked against the Java enums by a test, so the language core
  knows nothing about exilecraft and can serve another game or project.
  The file is JSON (`skald.vocabulary/0`; read by `tools/skald/src/core/vocabulary.ts`): `events` (one may take a
  word from a named table, as `lead` takes one of `leads`), `roles`, `roleSources`, `verbs` (with approach and
  target), `cues`, `deeds`, `rewards` (the word, the reward type it makes, and its arguments), `ranks`, `tones`,
  `tenors` (each with its tones) and `facts` (the first word, its subjects, and whether it answers yes or no, a
  number, or through a gate rule the host supplies). `exile.realm` is `tools/skald/vocab/exile.realm.json`. The
  compiler resolves every such word a package writes and reports a miss at its line (P1, #1970); `cast <role>` is
  the language's own fact. Its gate fact is `player.tag <gate>` (#2121), yes when the character passes a
  dialogue-tag gate (`soldier`, `mage|zealot !notorious`; `CharacterTags.test`); an unknown tag is a compile error.
  A fact's error is reported at the first line of its `when` group.

## Patches: localized modifications

A patch changes named parts of a package for a context, without copying it.

```
patch exile.heirlooms 1.0 for culture frostmarch
  set lost_heirloom/setup/letter/key story.recovery.setup_frost
  set lost_heirloom/lapse/after 30d
  disable bad_harvest
```

- **Contexts, lowest to highest:** package base, datapack, ring, culture, realm, house, server, world. A patch
  declares its context and the package version range it is written against. The most specific patch wins. Two at the
  same level on the same part with different values are a conflict, and a conflict stops the build and says where.
- **Ids are stable** (`lost_heirloom/setup`), so patches survive edits elsewhere in the file. A patch to a
  part that no longer exists is an error, not a no-op.
- **A patch is checked after it is applied.** A patch can't leave a quest with one ending, or a verb with no target.
  The checker runs on the result.
- **Distribution.** The compiler emits each package as IR JSON (`data/<ns>/skald/*.json`) with a content hash, so a
  datapack can carry a package or a patch. The pack's own packages compile to Java and don't need the datapack.
- **Who writes patches.** Pack authors and agents write text. Exile AI's writer (#1656) can propose a patch, which is
  accepted only if it parses, type-checks, passes the Curve checks and cites ledger facts: "rules own facts; AI
  proposes" (exile-ai.md rule 1).

## Variety: tone and tenor

Ian, 2026-12-01: "each storyline and questline should be relatively unique at least in tone and tenor; so add
protections to minimize redundancy, though the same archetypes and flavors can show up, we do want regular variety."

**Built: the rules** ([#1729](https://github.com/cybersicilian/exilecraft/issues/1729), `libs/exile-rules` `story`: `Mood`, `Tenor`, `Telling`, `Signature`, `Tellings`, `Variety`). The
director runs V1, V2, V4, V5 and V7, and V3 and V6 are pure functions (`Variety.offer`, `Variety.Memory`) nothing in
game calls yet ([#1732](https://github.com/cybersicilian/exilecraft/issues/1732)). V8 to V10 wait on the text, the writer and Skald. Laws L11 and L12 are not in `LAWS.curve`.

**In play** ([#1732](https://github.com/cybersicilian/exilecraft/issues/1732), Legends `story/`; not compiled or booted). The story ledger keeps `Variety.Memory`: each
character's last 12 on their sheet (keyed by `Characters.id`) and the world's last 48. A questline is told to a
character when a town's talk tells its hook, when what is written at its site is read, and when they take it up
(every party member awake, and one who joins later). The season's pass plans for each character awake with
`Director.planFor(w, cfg, choices, ties, memory)`; the hook a town tells, and the one a patron asks first, come
from `Variety.offer` (V3). V8: three openings a mood (`exile_legends.story.opening.<mood>.<n>`), drawn from a bag
a character empties before it refills. An heirloom laid to rest reaches the world turn as `PlayerDeed.LAID`. The
saga joins V5 ([#3456](https://github.com/cybersicilian/exilecraft/issues/3456)): its tenor (`Saga.tenor`, the first its conflict's first shape can be told in) counts as led, so
an order line with another telling free does not lead with it. The saga is in the Rust rules too
(`libs/exile-sim/rules/src/story/saga.rs`, `tests/saga.rs`). It is `Director.Config.sagaLeads`, on in play
(`Config.inPlay()`, used by Legends and the module) and off in `Config.defaults()`, which the golden plans were
printed with; turn the default on when the goldens are next regenerated.

**What repeated before.** The director used each fact once, capped an archetype at four and picked the arc's shape by
dice. Seed 2027's 17 questlines had 13 patterns of steps and roads: three Recoveries shared hook, shape and roads, and
all four Successions offered the same three roads. New words are not enough, so the roads vary too. Now each of the 17
differs from every other of its kind in its roads.

### Two axes

- **Tone** is how it feels when told: `grim`, `wry`, `tender`, `eerie`, `grand`, `bitter`, `hopeful`, `farce`. In Java it
  is `Mood`, because `Tone` is already the pace's word for an event (exile-ai.md § The pace).
- **Tenor** is the human question at stake: `duty`, `ambition`, `greed`, `grief`, `revenge`, `mercy`, `debt`, `truth`,
  `belonging`, `faith`.

They are Java enums now and vocabulary data in Skald. Each quest declares the ones it can play, and the facts pick
among them: the hook, the cast's traits (a greedy patron leans to greed), who died and the kind of place. Some need a
fact: grief someone dead or a tomb, faith a pious hand, revenge a wrong; farce is never told over the dead. **Tenor
changes play:** it selects which roads open. **Tone changes telling:** template, scene, sound and the letter's hand.

```
quest lost_heirloom on lead HEIRLOOM_LOST
  tone tender eerie wry bitter
  tenor belonging greed debt duty grief faith
  choose
    road return
    road keep for greed debt faith duty
    road lay for belonging grief faith duty
    road price for debt duty
```

These are the roads `Arcs` has: bring the heirloom home, keep it, lay it to rest in a tomb, or name a price. Every tenor
must leave two endings with different verbs; a test builds every tenor every lead allows and checks it.

### Guards

A questline's **signature** is its archetype, shape, tenor, tone, roads, hook kind, place kind and twist. Likeness is
the weighted share of parts two signatures have in common. The numbers are first drafts.

| # | Guard | Where |
| --- | --- | --- |
| V1 | No two questlines in a plan share archetype, shape, tenor and tone (the character's memory counts too) | director |
| V2 | The same archetype returns only when at least two of shape, tenor, roads, place kind and twist differ; with the same roads, both tenor and tone differ | director |
| V3 | A character's next questline differs from their last in tone **and** tenor, and from their last 3 in at least one | offer, per `Characters.id` |
| V4 | No tone or tenor takes more than a quarter of a plan, kept as the plan grows: the first four all differ | director |
| V5 | A storyline (saga, order line, figure arc) has a leading tenor no other open storyline has, and its tone moves from start to end (hopeful to bitter). Its questlines may vary inside it | director |
| V6 | Memory: the last 12 signatures of each character and the last 48 of the world weigh against a pick, less as seasons pass. A party shares a questline's memory | story ledger |
| V7 | The shape, tenor, tone and roads are chosen together, as the fitting set least like what came before (dice break ties) | `Choices`, in place of dice alone |
| V8 | A template opening is not heard again by a character until the others have been (a shuffled bag). Two openings for each tone a key declares | text |
| V9 | The writer is given the recent signatures and openings to differ from. Its text is turned down when it shares too many four-word runs with them, or when Jev answers that it is the same story told again. One rewrite, then the template | writer (#1656) |
| V10 | Two quests in a package with the same normalised flow and roads (names ignored) are an error unless one says `variant of` the other and differs in tone and tenor. Rechecked after patches, and a patch's `set tone` counts | Skald checker |

**Never leave a hole.** A small world may have nothing different left. Then the least alike is taken, it is marked as a
repeat, and `Plan.repeats` lists it so a test can watch. A lead that could only repeat something waits until every
other lead has been taken. The guards choose which facts become stories
and how they are told. They never stop an event, change the ledger or hold back a main line. The same seed and the same
memory give the same plan.

**The report.** `skald check --coverage` prints archetype by tone by tenor for a package, so a gap (nobody plays `farce`,
every Bounty is `grim`) shows before players meet it.

**Checks** (`StoryVarietyTest`). Over seeds 7, 11, 2027, 3 and 42: no repeats, at least six tones and six tenors in a
plan of 12 or more, no tone or tenor past its quarter, one leading tenor a storyline, and the plan is the same when run
twice. All 3,076 builds of a lead in a tenor and shape pass `Checks`. Over ten played years, no character meets a
signature twice in 12, and no tenor comes twice running.

## Curve: validation and support

Curve is the reference meaning. The TypeScript compiler and the Java runtime must agree with it.

- **`skald/curve/`** holds `ir.curve` (the datatypes and the meaning: condition evaluation, flow, patches) and
  `check.curve` (the checker). `LAWS.curve` states the laws; `PROOF.curve` proves them. `curve PROOF.curve --verdict`
  also checks with the Lean-proven kernel.
- **Emission.** Curve writes the checker as `skald.mjs` plus `skald.d.mts`: typed, guarded against values outside the
  types, and callable from TypeScript. The IR's TypeScript types come from there.
- **Evidence.** The emitted module is checked in with its `curve receipt` (hashes of sources and module). CI is
  Python without Node or Curve, so it checks the receipt against the files (the `gen.py --check` pattern); the proofs
  run locally before a commit and in release builds with Curve's pinned toolchain.
- **Vectors for Java.** The Curve evaluator also writes a corpus of cases (condition, facts, answer; patch, package,
  result). JUnit runs the same cases against the Java interpreter and the generated Java.

**Spiked (2026-12-01, a throwaway outside the repo; sources in [#1723](https://github.com/cybersicilian/exilecraft/issues/1723)):** a three-valued condition language with
`not not c = c` and De Morgan proven for every condition and every set of facts, and patches on different keys proven
to commute for every base. `curve PROOF.curve --verdict` passes both. The emitted module was called from Bun.

**Proven so far (P0, `curve PROOF.curve --verdict`: ALL PROOFS CHECK).** L2 for conditions (`learn_keeps`: learning facts
only turns unknowns into answers), two instances of L3 (`neg_neg`, `de_morgan`) and L6's commutation of patches on
different keys (`commute`). L1, L4, L5, L10 and the rest of L3 and L6 are drafted in `LAWS.curve`'s header for Ian's
review and are not claimed. L1 holds by construction (`eval` is total and its type has three values), but it is not
stated as a law yet.

**Laws proposed for Ian's `LAWS.curve`** (he owns the file; the first set he chose is L1 to L6 and L10, the rest follow in later phases; L11 and L12 came with § Variety and
he has not seen them):

| # | Law | Protects |
| --- | --- | --- |
| L1 | Every condition comes to yes, no or unknown for every set of facts | No crash and no missing answer at run time |
| L2 | Learning a fact never turns a yes into no or a no into yes (only unknown resolves) | Gates behave the same whether a chunk is loaded |
| L3 | The compiler's simplifications keep the answer (for conditions and flow) | What we run is what was written |
| L4 | Every run of a quest ends in an ending or a lapse | No dead ends (never leave a hole) |
| L5 | Every choice point always has a road open, or says why not | No quest waits on something nobody can do |
| L6 | Patches on different parts commute; applying a patch twice is applying it once; the empty patch changes nothing | Localized modifications are order-independent |
| L7 | A patch that passes keeps every law the base held | A patch can't break a quest |
| L8 | The most specific context wins, and a tie is a conflict | Nothing silently overrides |
| L9 | A `once` trigger fires at most once; a cooldown holds | Cues don't spam |
| L10 | Two checked conditions called disjoint can't both be yes | Replaced `keybinds.py`'s hand-written proof (`skald keys` writes the table it reads) |
| L11 | The picker never repeats a signature inside its memory when another fitting one is left | Variety (§ Variety) |
| L12 | The picker returns a questline whenever a lead passes the checks | Variety never leaves a hole |

## The compiler (TypeScript)

`tools/skald/` runs on Bun and `tsc --strict`, with files under 600 lines and no `any`, in the house style. `core/`
knows the language only; the pack's vocabulary is data, and its Java emitter is the one exilecraft-specific piece.

- **Front:** lexer and parser (position-keeping, so errors point at lines), `fmt` (keeps formatting stable), `resolve`
  (names against the vocabulary) and `check` (calls the Curve module).
- **Middle:** normalised IR (one spelling for each meaning), then patches resolved for a context.
- **Emitters**, each a small module that reads only the IR:

  | Target | Output | For |
  | --- | --- | --- |
  | Java | Generated sources: IR as typed Java constants and compiled conditions, in `libs/exile-rules` beside `story`, with a staleness check (`--check`) | The pack's own scripts, run by the Java interpreter |
  | TypeScript | A module of typed IR with a `simulate()` | Tools, tests and previews |
  | IR JSON | `Tree`'s form (the record codec in `RULES realm/codec`) | Datapack packages and patches |

- **CLI:** `skald check`, `fmt`, `build`, `explain <condition>` (why it is yes, no or unknown), `sim` (play a quest
  against a fixture world) and `patch apply|diff`.
- **Parity.** Every case runs on Curve, TypeScript and Java and must agree. Java parity is the first test of the Java
  emitter, then one migrated archetype (below).

## Reuse and what stays exilecraft's

The core (language, IR, checker, patch algebra, emitters) knows no game. The exilecraft parts are the vocabulary
(`exile.realm`), the Java emitter's target types and the host ports (how a fact is read, how a cue is played). Another
project supplies those. Assumptions: facts are read on the server, scripts are trusted only when they pass the
checker, and unknown is a first-class answer.

## Phases

Riskiest first. Each names how it is checked.

| Phase | What lands | Done when |
| --- | --- | --- |
| P0 (done 2026-12-03, #1723) | Spike in the repo: `skald/curve` with the IR, the condition algebra, the flow and the patch laws (L1 to L6, L10 drafted for Ian), a compiler that turns a small `.skald` file into IR, the emitted module, and a syntax comparison (tokens and parse time of three candidate surfaces on the same quest) | `curve PROOF.curve --verdict` passes for the drafted laws that are proven (an open law is reported, never claimed); `bun test` checks the sample; the emitted module matches its receipt; the comparison table is in the doc |
| P1 (written 2026-12-13, #1970; the Java half not compiled) | Vocabulary `exile.realm` as data (tones and tenors with it), resolved by the compiler; its parity test against the Java enums (`SkaldVocabularyTest`); `Tree` codec for IR in Java (`rules/skald/SkaldIr`, `SkaldIrTest`) | A test fails when a `Verb`, `Deed.Kind`, `Reward` or `Role` has no vocabulary entry, and an IR file round-trips through Java. `bun test` (32) and `tsc --strict` pass; the two JUnit classes wait for `:exile-rules:test` |
| P2 (written 2026-12-13, #1722) | The checker's laws in `tools/skald/src/core/laws.ts`: L4 (a quest lapses, has 1 to 7 beats, each with a goal), L5 (two roads always offered in every tenor; a road's deciding goal is unconditional; a choice with none open says why), the static half of `Checks` (roads by different verbs and two approaches, a goal's target and carry), L10 (`disjoint`, by sweeping `ir:eval`, with numbers on one fact held to one number), the near-duplicate check (V10, `variant of`) and `skald check --coverage` | `bun test`: a seeded sample fails each check with a readable message. **Not done:** the laws are decided by the proven functions but are not themselves stated and proven in Curve (no `curve` on the machine; `LAWS.curve` is Ian's, #1971). `keybinds.py` no longer has a `disjoint` of its own: `skald keys` (`src/keys.ts`) lowers each key rule's `when` into the IR's conditions, sweeps `ir:eval` and writes `pack/tools/keybinds/disjoint.json`, which the Python reads and `bun test` holds current |
| P3 (written 2026-12-13, #1722; Java not compiled) | The Java emitter (`src/emit/java.ts`: a class a package under `rules/skald/gen`, IR constants and compiled conditions), the Java interpreter (`SkaldEval`, `SkaldRun`), and the vector corpus (`skald_vectors.json`, written by `skald gen` from the Curve module's answers) | `SkaldVectorsTest` runs the corpus against the interpreter and the compiled conditions; `skald gen --check` is the staleness check. Waits for `:exile-rules:test` |
| P4 (done 2026-12-13, #1722) | The TypeScript emitter (`gen/<package>.ts`: typed IR, typed casts, tenors, acts and roads, `simulate()`, `fire()`), the interpreter (`sim.ts`), `skald sim`, `skald explain`, `skald fmt` | `bun test` plays Recovery to each road through the generated module; `tsc --strict` needs no hand-written declarations |
| P5 (written 2026-12-13, #1722; Java not compiled) | Contexts and patches (`patch.ts`, `SkaldPatches` in Java): version ranges, the most specific context wins (L8), a tie is a conflict with both positions, a patched package passes every check (L7), triggers' limits hold (L9, `sim.ts` `fire`), `skald patch apply|diff`, `skald pack` (IR under `data/<ns>/skald/`) | `bun test`: two patches on different parts give the same hash in either order; a conflict stops the build with both file positions; the corpus holds Java to the same results |
| P6 (written 2026-12-13, #1722; Java not compiled) | `tools/skald/packages/recovery.skald`: Recovery in Skald (the lost and the taken heirloom, every road and tenor), compiled to `ExileRecovery`; `story/SkaldArcs` builds a questline from it; `Arcs.finish` is the reversal and place every arc ends with. The language gained a road's `when`, the `same.land` fact and the `heirloom.rest` role source for it | `SkaldRecoveryTest`: on seeds 7, 11, 2027, 3 and 42, for every Recovery lead, shape and tenor, Skald's questline equals `Arcs.build`'s. Waits for `:exile-rules:test` |
| P7 (written 2026-12-13, #1722; not compiled or booted) | Legends `story/SkaldPlay`: packages and patches load from datapacks (`data/<ns>/skald/*.json`) beside the compiled ones; a season's turn fires `season.turn` for each town with the town's ledger answering `town.*`; rumour, journal and letter cues play; limits are saved with the world; `exile.seasons` ships the `bad_harvest` rumour. `delve.entered` fires the first time a player enters a delve, their character answering `player.tag`; `talk` (said by a town's folk or a delve's dead when next spoken to), `scene`, `pin` and `sound` cues play; patches are resolved where the trigger fires, for its ring, culture, house and realm as well as world, server and datapack. Recovery is told from its script (`SkaldArcs.scripted`) unless the server runs with `-Dexile.skald.recovery=false`, and a lead the script fails on is told by `Arcs` | Not seen in play. A quest on `delve.entered` is still played by `DelveQuests`' Java, not walked by the interpreter |

## Ian's calls (2026-12-01, by card)

- **Java output:** compiled Java for the pack's own scripts, and IR JSON for datapack overlays; both on one interpreter.
- **Surface:** "something efficient for LLMs to write and for code to interpret" (§ The language: Surface).
- **Patch authors:** pack authors, agents and Exile AI's writer, all through the same checks.
- **First laws (P0):** L1 to L6 and L10. He owns `LAWS.curve`, so P0 drafts the laws' text for his review.
