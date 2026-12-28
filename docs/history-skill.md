# The History skill (#1724)

Ian, 2026-12-01: "let's add a history skill that shows information about the history, both locally and globally, and
fills it in on a timeline."

History is a Scholar skill. It shows what the world has on record, and only as much of it as the character has
learned. The record is Exile Legends' Chronicle (the sixty years of the Fall from the Founding Record, then everything
since the Wake); the realms' own 300 years join it when they run in game
([#1726](https://github.com/cybersicilian/exilecraft/issues/1726), waits on #1421).

## The timeline

The Ledger's History page (Found; shown once there is something on it) is one timeline across both columns:

- **Above the line, here:** events within 256 blocks of the reader. **Below it, everywhere.** Both are cut into the
  same stretches of years, so they line up. A stretch is a column: inked for events known, blue for glimpsed, bare for
  those yet to find (a level 45 unlock; before that the server sends no blanks).
- **Under it, the events**, newest first: here on the left, everywhere else on the right. A known event reads as the
  Chronicle writes it. A glimpsed one gives its year and sort (a fight, a death, something raised, word between
  peoples, a disaster, something made, something happened).
- Clicking a stretch shows only those years; clicking it again shows all. Hovering says what it holds.

## How an event is learned

| Way | What it gives |
|---|---|
| Standing where it happened (within 24 blocks, more with the bonus) | a glimpse; the whole of a major event from level 20, of any from level 70 |
| Seeing it happen (within 64 blocks), or being in it | all of it |
| A day's reading of the Chronicle (the bound journal) | the newest lines not known, major ones first: 4, and one more each ten levels |
| Laying an empty hand on a carved memorial | the event carved on it |
| Asking a townsperson for news, with Oral History | one event round their town, a day each |
| A journal or letter never read | training only (its text is in the Library) |

Glimpses and learning train the skill (`learn_history`, `glimpse_history`, `read_account` in `act_xp/niche.json`); a
major event is worth more. The ground is looked over only when a player comes into a new chunk.

## Unlocks, perks, bonus

- **20 Footnote**, **45 Gaps in the Record** (the blanks), **70 Deep Reading**, **99 Word of the World** (every major
  event is learned as it happens).
- **Annals:** 15 Ground Sense (twice the reach) · 30 Oral History · 50 Annalist (twice the lines a day) · 70 Cold Trail
  (glimpsed events say which way they lie) · 90 Lecture (players within 16 blocks learn what you learn).
- **Bonus:** up to +100% reach.

## Where it lives

- Rules (`libs/exile-rules` `annals/`): `Event` (what a record is), `Recall` (the numbers above), `Timeline` (the
  stretches), `EventSort`. A Chronicle entry is an `Event`.
- Core: `history/History` (learning), `history/Annals` (per character, kept through death), `api/ChronicleAccess`
  (Legends installs `world/ChronicleRecord`), `ledger/HistoryPage` and `ledger/client/HistorySpread`.
- Anything that tells a player of an event calls `History.learn`, `History.read` (by id) or `History.tale` (one near a
  place). Legends calls `History.happened` for each event it records.
- Tests: `AnnalsTest` (rules); `HistoryGameTest` and `HistoryPerksGameTest` (Legends: every unlock and perk, one test each).

## The realms' own history (#1726)

- The realm history joins as a second source: `ExileServices.installRealmHistory(ChronicleAccess)`; `chronicle()` reads both. Its events carry `Event.REALM` in their id (`Event.realmId(n)`), so they never clash with the Chronicle's; dated before and through the Fall, placed at the sites they left (#1633). Until #1421 runs in game nothing installs it.
- `EventSort.of` reads realm kinds by id too (`razed`, `sacked`, `crowned`, `succession`, `treaty`, `grudge`, `artifact` ...).
- `HistoryPage` sends the newest 160 rows of the chosen years only: choosing a stretch sends `Ledger.Action.HISTORY_YEARS` (`"from,to"`, `""` for all) and the page comes back filled for those years, so deep years fill in. Tallies always cover every year.
- A ruin tells of its razing through `History.look` as any placed event does; the rumour and Archive callers use `History.learn` / `History.tale`.
- Not compiled or run (no-build rule, 2026-12-05). Left: the realm ledger's `ChronicleAccess` itself (#1421), and a GameTest standing in a razed ruin.

## Historians on the loading screen

Ian, 2026-12-08: lore drops told by historians in place of the loading-screen tips. `history/LoreDrops` sends the
Chronicle entries a character has learned (majors first, then the newest, at most 32, none over 150 characters), each
credited to a historian of that world named by the Peoples (the same one per entry and world). The client writes them to
`config/exile_core/loading_lore.txt`, which the FancyMenu overlay (`exilecraft-loading-lore`) reads at the next start, so
it quotes the last world played. Before any world, or with fewer than six learned lines, the canon lines in
`assets/exile_core/lore/loading_canon.txt` fill the file; they keep to what everyone knows at the Wake (no act spoilers).
Lines are sent at login and every five minutes once something new is learned.

### Discovering other systems while loading

The early window and the world, terrain and connection panels share short public clues in
`assets/exile_core/lore/loading_discoveries.txt`. Keep each line self-contained, plain ASCII for the startup
font, and short enough to read in 12 seconds. Early Window copies the file into its own jar at resource
processing time because it starts before Core. Rows contain four tab-separated fields in order — stable
topic key, space-separated tutorial IDs, space-separated evidence keys, and the public clue. Either list
can be empty. Each renderer draws without replacement, so every clue still gets a turn.

A topic starts with weight 4. An account tutorial lowers that to 2. Evidence for the current character
(a tool encountered, a recorded first, or a relevant state like a lease) takes precedence at weight 1.
These weights favor unfamiliar systems early in a pass. All 36 topics have character evidence.
Nine use explicit `discovery:<topic>` firsts recorded by server gameplay through `GameplayDiscovery`.
They grant no XP and persist with normal character progress. Old saves start recording these actions
on the next success. Reading a clue or receiving a tutorial never writes a gameplay first.

| Topic | What records discovery |
| --- | --- |
| props | Complete an unbroken column of upright logs or wooden fences from a sturdy floor to a cave-in roof. |
| prices | Copy a town's prices onto paper. |
| gems | Mine a crystal nest with a pick and extract a gem. |
| loadout | Exchange at least one armour, accessory or vanity slot with a stand. |
| relief | Deliver any accepted amount toward disaster relief. |
| livestock | Hand-breed livestock under cover near water, or harvest stock whose yield a roof or water protected. |
| peace | Broker a feud settlement through talk, an errand or a letter. |
| storm | Cast lightning on a wet target and damage a second creature with the chain. |
| ward | Successfully lay a salt line. |

Core checks on login, character wake and every five seconds, sending changed priorities to compatible
clients. Progress updates preserve the current pass. A new character starts a fresh pass. Until login,
startup and connection use the last profile in `config/exile_core/loading_topics.txt`. This holds only
repeated public topic keys, with no player or server identifiers. Missing history gives equal odds.

Consecutive in-game screens share one reading interval. The clue sits above the wait panel to
leave Cancel clear, or below the world preparation panel. It disappears if there is too little room.

These clues describe things anyone can try. Leave character history to FancyMenu's historian slot. Reading
a loading clue never marks the corresponding one-time hint in `exile/hints/system_trails.json` as seen.
