# Languages and the Linguistics skill (#1724)

Ian, 2026-12-01: "a linguistics skill that can translate foreign languages into what you can understand."

Everyone out of the pods, and everyone in a town, speaks the common tongue. The other peoples speak their own. A line in
one reaches each listener as far as they know it: the words they know in plain letters, the rest in the tongue. Nothing
is locked behind it. A player's own buttons and choices are always in their own words, prices and names come through in
any tongue, and no book that points to a place is in a foreign one.

## The tongues

`data/<ns>/exile/tongues/<id>.json`. Each is a real substitution: one word of the tongue for each word of ours, coined
from its sounds and always the same one, so a tongue can be learned by listening. Sounds come from the people's naming
culture (docs/naming.md) or the tongue's own `sounds`.

| Tongue | Spoken by | Born to it | Kin |
|---|---|---|---|
| Vigil (`starwatch`) | written by the Starwatch | Sirvaelan, Kyrellis, Xeiveshi | the Order's Cant |
| the Order's Cant (`cant`) | written by the order's artificers | Ferrovanti, Saxumen | Vigil |
| Hollowtongue (`hollowed`) | pillagers, vindicators, evokers, the Hollowed's other casters | Vragdokkar | Cinderspeech |
| Warren (`warren`) | kobolds | Skitchiki | the Order's Cant |
| Deepsong (`deepsong`) | Deep Ones | Glumoolan | |
| Umvuthi (`umvuthi`) | the Umvuthana | Umvuthana | |
| Cinderspeech (`cinder`) | piglins and brutes | Grobrunka | Hollowtongue |
| Between-speech (`between`) | endermen, spirits | Xeiveshi | |
| Urun (`urun`) | nobody now: the order's old speech, cut on stones, posts and bells | | the Order's Cant, Vigil |

Urun is a real language with its own grammar ([urun.md](urun.md)). Its texts are written in it by `tools/urun`,
each word with the word of ours it stands for (`rukut|oak`), so a reader sees the words they know in Urun's own order
and the rest as cut. Any tongue can be written that way.

A new one is a file: `name`, `people` (a faction id), `culture` or `sounds`, `species` and `cultures` born to it,
`speakers` (entity ids), `kin`, `mutters` (lang keys).

## Hearing and learning

- **Speech.** A speaker's bubble (`Words.say`) carries each listener's own understanding. A line overheard teaches one
  point of its tongue, at most once every 20 seconds; 60 points is all of it.
- **Muttering.** A speaker near a player it hasn't noticed says one of its people's lines now and then. The lines are
  true: what the people want as gifts, what they mean to do, what they fear. Understanding them is worth something.
- **Writing.** A lore book with a `tongue` shows its pages in it; the first reading teaches 4 points. Rereading from
  the Library shows as much as you know now.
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
- Next: [#1725](https://github.com/cybersicilian/exilecraft/issues/1725), more in other tongues (landmark books, the
  talk box, letters).
