# Languages and the Linguistics skill (#1724)

Ian, 2026-12-01: "a linguistics skill that can translate foreign languages into what you can understand."

Everyone out of the pods, and everyone in a town, speaks the common tongue. The other peoples speak their own. A line in
one reaches each listener as far as they know it: the words they know in plain letters, the rest in the tongue. Nothing
is locked behind it. A player's own buttons and choices are always in their own words, prices and names come through in
any tongue, and no page that points to a place is in a foreign one.

## The tongues

`data/<ns>/exile/tongues/<id>.json`. Each is a real substitution: one word of the tongue for each word of ours, coined
from its sounds and always the same one, so a tongue can be learned by listening. Sounds come from the people's naming
culture (docs/naming.md) or the tongue's own `sounds`.

| Tongue | Spoken by | Born to it | Kin |
|---|---|---|---|
| Vigil (`starwatch`) | written by the Starwatch | Astrali, Kristari, Endling | the Order's Cant |
| the Order's Cant (`cant`) | written by the order's artificers | Automari, Lithari | Vigil |
| Hollowtongue (`hollowed`) | pillagers, vindicators, evokers, the Hollowed's other casters | Illager | Cinderspeech |
| Warren (`warren`) | kobolds | Kobold | the Order's Cant |
| Deepsong (`deepsong`) | Deep Ones and Fathom towns | Deep One, Carcini | Tidetongue |
| Umvuthi (`umvuthi`) | the Umvuthana | Umvuthana | |
| Cinderspeech (`cinder`) | piglins and brutes | Piglin, Ignari, Ifriti, Infernari, Draconi | Hollowtongue |
| Between-speech (`between`) | endermen, spirits | Endling | |
| Urun (`urun`) | nobody now: the order's old speech, cut on stones, posts and bells | Ankhari | the Order's Cant, Vigil |
| Hedgespeech (`hedge`) | small country folk | Pipkin, Opossari, Bandari, Bastari | Warren, Fellspeech |
| Rootsong (`rootsong`) | the grown peoples | Sylvani, Myconi | Umvuthi |
| Tidetongue (`tide`) | the coasts | Merrow, Krakeni, Pingari | Deepsong, Reedspeech |
| Reedspeech (`fen`) | the marshes | Ranari, Grendeli, Testudi | Tidetongue |
| Gloaming (`gloam`) | those who live below the light | Umbrani, Skritchi, Lithari | Warren |
| Fellspeech (`fell`) | the horned, hoofed and furred hill peoples | Taurani, Caprini, Medvedi, Canidi, Jotnar | Hedgespeech |

### Six in the towns, nine at the edges (Ian, 2026-12-18)

Fifteen is too many to meet all at once, so a town's home tongue is one of six regional ones, those whose file has
`"towns": true`: Hedgespeech, Fellspeech, Tidetongue, Reedspeech, Rootsong and Gloaming (`TownTongue.regional`; with
none marked, every tongue). The other nine are heard only from their own peoples and read on their own pages. A town
that already has a home tongue keeps it. Newly assigned Fathom towns use Deepsong instead; coast-born Tidetongue speakers understand at least half of it, even without Cognates (#3680). `TongueTest` checks the six.

### Born to it: every species' starting tongues (Ian, 2026-12-11)

"Give different races different starting languages." Everyone speaks the common tongue. Every species but the Adami
(whose price-free verb is one more trait point) is born to at least one other, by species (`species` in the tongue's
file) or by its people's naming culture (`cultures`: the artificer peoples the Cant, the Starwatch peoples Vigil, the
Hollowed peoples Hollowtongue). A character born to a tongue knows all of it from the start. The creation sheet's
species card names them ("Speaks the common tongue, Gloaming."). `TongueTest` checks that every species but the Adami
has one and that every species named exists.

It matters because: speakers bark their tells in their tongue (docs/dialogue), townsfolk of a species mutter true
things about their people in it (a townsperson's birth tongue, `Tongues.birth`), pages in it read whole, and kin
tongues teach each other through Cognates. Six tongues are new for this (`hedge`, `rootsong`, `tide`, `fen`, `gloam`,
`fell`); they have no mob speakers, only the townsfolk and travellers born to them.

### Line files: whole lines in a tongue's grammar

Ian, 2026-12-11: "make localization files in those languages and use them as wholesale dialogue replacements." Each
spoken tongue has a grammar (`tools/conlang/tongues/<tongue>.txt`: word order, adpositions, particles for the past, the
future, "not" and questions), and `python3 tools/conlang/tongue_lines.py` runs the conlang translator over every line
its speakers say (its mutters, the barks of its speaker entities) and writes
`assets/exile_core/tongues/<tongue>.json`, a lang key to the line in the tongue (`--check` fails when stale). A line
said by a key in the file reaches a listener whole, in the tongue's order (`client/TongueLines`), not word for word in
ours. Its words are written `~|bread`: the game coins each word itself (`Tongue.word`), so a word is the same in a line
file as when heard said, and the words a listener knows come through in plain letters where the tongue puts them. A
fluent listener (or one born to it) hears the line as written in their own language. Urun keeps its own translator.

Urun is a real language with its own grammar ([urun.md](urun.md)). Its texts are written in it by `tools/urun`,
each word with the word of ours it stands for (`rukut|oak`), so a reader sees the words they know in Urun's own order
and the rest as cut. Any tongue can be written that way.

A new one is a file: `name`, `people` (a faction id), `culture` or `sounds`, `species` and `cultures` born to it,
`speakers` (entity ids), `kin`, `mutters` (lang keys), `towns` (true for a tongue a town may have as its home tongue), `script` (a generated script in `data/exile_core/scripts/`, for its books, boards and shop signs), `numerals` (a script for its figures alone).

### Letters and figures of their own

Ian, 2026-12-17, of the notice boards: "numbers on these should maybe be foreign sometimes, and consider for some
languages having eclectic fonts (though not every language needs to, of course)".

| Tongue | Letters | Figures | Counts in |
|---|---|---|---|
| the Order's Cant, Vigil | their own (from word lists) | tallies | tens |
| Deepsong | syllables stacked in blocks | a ring with an arm for each one | eights |
| Cinderspeech | straight chiselled cuts | a staff with arms | tens |
| Between-speech | consonants only, the vowels left out | hanging tallies | twelves |
| Gloaming | tall letters, vowels as points above | claw scratches | tens |
| Urun | (its runes, on stones) | tallies | twelves |
| Umvuthi | ours | pecks, a bar for five | tens |
| Warren | ours | claw scratches | eights |
| Reedspeech | ours | leaves on a reed | sixes |
| Hollowtongue, Hedgespeech, Rootsong, Tidetongue, Fellspeech | ours | ours | tens |

A townsperson's note on a board has its words, its count and its days written this way. Figures are the first thing a
reader learns: at a tenth of the tongue (`Tongue.FIGURES`; Linguistics 20 gives a fifth of every tongue) they come
through in ours. Coins are always in ours, the goods or the quarry are pictured on the sheet, and an interpreter reads
all of it. The town's own sheets (the reeve's needs, bounties, builders' slips, news) are in the common tongue. Books
keep our figures. The scripts are made by `tools/conlang/font/tongue_scripts.py` from each tongue's sounds (`--check`
finds a stale one; run it after changing a tongue's `sounds`), the ways of drawing figures are in `numerals.py` there.

## Hearing and learning

- **Speech.** A speaker's bubble (`Words.say`) carries each listener's own understanding. A line overheard teaches one
  point of its tongue, at most once every 20 seconds; 60 points is all of it.
- **Muttering.** A speaker near a player it hasn't noticed says one of its people's lines now and then. The lines are
  true: what the people want as gifts, what they mean to do, what they fear. Understanding them is worth something.
- **Writing.** A lore book with a `tongue` shows its pages in it; the first reading teaches 4 points. Rereading from
  the Library shows as much as you know now. A tongue whose file names a `script` (the Cant's and Vigil's, generated by
  `tools/conlang/font`) writes the words you don't know in its own letters, not ours.
- **Landmark books** (#1725). A written book whose custom data names a tongue (`exile_tongue`, set by
  `TongueBooks.write`) opens the same way, in the hand or on its lectern (sneak with an empty hand to take it). The
  Starwatch observatory's night log is in Vigil; the order's gate reports, sealed-gate record, reliquary rite, survey
  notes, tuner's logs and workshop day books in the Cant; the Hollowed creed in Hollowtongue. Pages listed in
  `exile_plain_pages` (every page that gives a bearing) stay in the common tongue. Photographic Memory does not keep
  them in ours.
- **Talking to townsfolk** (2026-12-19, "clean up dialogue work"). A townsperson who also speaks common talks common
  with one word of their tongue in italics (`Tongue.lace`, the rarest word you don't know), never half a sentence in
  each; none when the line already carries an oath or aside in their tongue. One who has no common speaks their tongue,
  heard word by word as much as you know of it. A hired interpreter (or fluency) makes both plain. Their voice frames a
  line with one piece at most (`TownVoice.frame`): an address, an opener, an oath or endearment before it, or an idiom,
  sign-off or aside after it. Talk-box buttons are what the player says, short enough for the column ("Are you happy
  here?", "Join me for a day?"); a row too long is cut with "…" and shown whole on hover.
- **How much is known** (`Fluency`): the skill's ear, up to half of any tongue at 99, and study of this one. Either
  road leads all the way. Common words are learned first.

## Unlocks, perks, bonus

- **20 First Words** (the commonest words of any tongue), **45 Educated Guess** (words nearly known, with a question
  mark), **70 Fluent Reader** (three quarters of a tongue reads whole), **99 Polyglot** (half is enough for all of it).
- **Philology:** 15 Good Ear (the bubble names the tongue) · 30 Interpreter (players within 8 blocks understand what you
  understand) · 50 Marginalia (pages teach three times as much) · 70 Cognates (half of what you study goes to its kin) ·
  90 Fair Speech (a people whose tongue you speak well hold half their first dislike of you).
- **Bonus:** up to +50% of any tongue by ear, +100% from each line.

The Ledger's Tongues page lists each tongue studied or born to and how much of it is understood.

## Where it lives

- Rules (`libs/exile-rules` `names/`): `Tongue` (words, ranks, `hear`), `Fluency`; `Culture.sounds`, `Phonetic.word`.
- Core `tongue/`: `Tongues` (data, sent to clients through `ViewerTables`), `Hearing` (what each listener makes of it,
  and what they learn), `TongueStudy` (per character), `Heard` (in the packet), `client/TongueText` (writes the line, on
  the client, so it is in the reader's own game language before it is garbled).
- Tests: `TongueTest` (rules); `LinguisticsGameTest` and `LinguisticsPerksGameTest` (Core: every unlock, perk and bonus).
- Core `tongue/TongueBooks` (written books in a tongue); `cue/Words.Read.plain` (lines kept in the common tongue).
- Landmark books and letters: [#1725](https://github.com/cybersicilian/exilecraft/issues/1725). `Words.letter` takes a
  tongue (its replies stay in the reader's words); no sender uses one yet. The talk box's tongue stage (`TalkStages`
  `Order.TONGUE`) for townsfolk of another heritage is [#2277](https://github.com/cybersicilian/exilecraft/issues/2277).
