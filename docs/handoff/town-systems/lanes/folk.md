# Lane: Townsfolk life, talk and companions

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/folk.md](../inventory/folk.md) (generated).
Design docs: `docs/plans/town-npc-life.md` (the high-priority push, epic #2282), `docs/plans/npc-deepening.md`,
`docs/townsfolk-and-merchants.md`, `docs/languages.md`, `docs/characters.md`, `docs/station-work.md`.

## The push Ian ranked high

Ian, 2026-12-04: "Let's make sure town NPCs have dynamic, diverse, and occasionally foreign and difficult (depending
on locale) to understand linguistics (different languages), quests, trades, shops, etc. - let's really flesh these
systems out." The plan builds on what exists and adds nothing beside it. Its order (docs/plans/town-npc-life.md § Order):

1. **#2277 tongues by locale** first: a home tongue per town from its place on the globe, dialects of common by distance, foreign-born townsfolk, interpreters. Everything else reads a townsperson's tongues and how far the player understands them, and it is the riskiest piece (globe regions → cultures → generated tongues).
2. **#2278 voices**: temperament, register, idioms, code-switching; lines composed from slots.
3. **#2280 trades** and **#2281 shops**, side by side (they share the keeper's temperament). Both are in the economy lane's E-C sub-lane: coordinate there.
4. **#2279 requests** last: everyday errands from ordinary townsfolk. They land on #1660's play-side runtime (sim lane) and use #1899 (wants), #2124 (shortages, economy) and #2241 (seasonal asks).

No commit names #2277-#2281 yet (checked 2026-12-07): the push has not started.

## State today (what exists to build on)

| Piece | Where |
|---|---|
| Townspeople | Commons `world/TownspersonEntity`, `town/Townsperson`, `world/TownTalk` (talk), `world/HiredHands` (day-hire, #2516 closed), `world/TownErrands`, Core `ask/Asks` (the one `Ask` board, #2279's runtime) |
| Tongues | Core `tongue/Tongues`; `docs/languages.md`: tongues as word substitutions, the Linguistics skill, hearing and study. Today all townsfolk speak common |
| Names | Exile Core's Peoples (cultures × syllabic/phonetic/Markov); never a fixed list (#1540). Heritage by ring is #1542 |
| Looks | The look kit (`Wearer`, `FolkRenderer`): townsfolk are drawn with the player's kit, never a finished skin |
| Legends life | Legends `folk/FolkHooks`, `family/` (`FamilyRules`, `FamilyTree`), `reeve/`, `relief/`, `dead/`; Millénaire family and day-hire (ef68af6e), work goals (509bd509) |
| Generated settlements (7914b780) | New towns get settlers through `VillagerConversion.settle` with the trades of their buildings: they are ordinary townsfolk and get everything this lane builds |

## Open issues in order

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2277 | Tongues by locale, dialects, foreign-born, interpreters | L | none | code |
| 2 | #1542 | Townsfolk heritage weighted by the town's ring (pairs with #2277: same "place → people" map) | S | none | code |
| 3 | #2278 | A voice per townsperson | L | #2277 | code |
| 4 | #2229 | Lines for the new dialogue tags (rogue, oddball, backgrounds); `python3 tools/skills/check_traits.py` | S | none | code |
| 5 | #1900 | Memories said to the right character (unit test: a gift from A said to A, never B) | S | none | code |
| 6 | #1899 | Wants: one hope each, said in talk. Kind "ian": the issue names a call on rivalrous wants | M | Ian (rivalry) | ian/code |
| 7 | #1901 | Word travels by road: merchants carry a town's news | M | none | code |
| 8 | #1905 | Raid and refusal memories, crimes as word | S | none | code |
| 9 | #1903 | Talk you can see: townsfolk talking to each other (at most two scenes per town; #1880's frame budget) | M | #1880 | code |
| 10 | #1902 | Weddings and funerals as gatherings | M | none | code |
| 11 | #1904 | Gossip skill perks in play | M | #1901 | code |
| 12 | #2146 | Notice and census boards as WorldBoards (third and fourth board) | M | none | code |
| 13 | #2241 | Seasons: reeve asks, rumours and talk follow the season | M | sim season clock #2322 helps | code |
| 14 | #2239 | Lean months and famine in towns (hunger, leaving, famine shock, deaths) | M | none | code |
| 15 | #2279 | Everyday requests (errands from wants, shortages, seasons, letters) | L | #1660, #1899, #2124, #2241 | code |
| 16 | #2282 | The push's epic: closes with #2277-#2281 and a client tour of two distant towns | — | all | — |
| 17 | #1898 | Age: elders, deaths of age, heirs. Kind "ian": a call is named in the body | M | Ian | ian |
| 18 | #1880 | Render costs of townsfolk, bench and HUD (`WornMesh.draw`, `LookBaker.bake`, `StumpRenderer`) | M | a JFR | code |
| 19 | #1850 | Client check of hair and clothing overlays | S | Ian's client | verify |
| 20 | #1815 | Zombie townsfolk: look, hunt, rising, fall, cure (seen in a client) | M | client | verify/code |
| 21 | #176, #682 | Legends townsfolk, graves and reeve follow-ups; family life follow-ups (player marriage, children who follow, ledger rows) | M each | — | code |
| 22 | #724, #1074, #1008 | Specialists' stand-ins; Act 6 and Reach residents; niche skills waiting on Commons systems | M-L | — | code |
| 23 | #1181 | Town life: terrarium room, festivals, town pets, underground trader, blade in the stone, music cylinders (item 6 waits on Ian) | L | — | code |

## Sub-lanes

| Sub-lane | Owns | Issues |
|---|---|---|
| **F-A Tongues and voices** | Core `tongue/`, Commons talk line composition (`TownTalk` lines), `docs/languages.md`, lang data | #2277, #1542, #2278, #2229 |
| **F-B Memory and word** | Legends `folk/` memories, gossip, Commons memory store | #1900, #1901, #1905, #1904, #1903 |
| **F-C Life events and seasons** | Legends `family/`, `reeve/`, `dead/`, `relief/`; seasons in towns | #1902, #2239, #2241, #1898, #682, #176 |
| **F-D Boards and requests** (after F-A) | Core `ask/Asks`, board blocks (`WorldBoard`), `TownErrands` | #2146, #2279 |

Contracts: `TownspersonEntity` save data (add only); `Townsperson` record fields; `Asks`/`Ask` (one board for every
errand); the dialogue tag set (`check_traits.py`). F-A and the economy lane's E-C both read the keeper's temperament:
agree its home before both start.

## Seams

- **Economy**: shops and barter (#2280, #2281), wants and shortages (#2124).
- **Sim**: requests need #1660's play-side runtime; the town day may move to the database (#2324, #2325, folk hooks as `Stepper`s). Build folk hooks so they can become steppers: pure functions over town state.
- **Settlements**: tongues by locale read the town's place (globe ring and region), and generated towns spread that across the map. Cavern towns want the deep peoples (#2661).
- **Crime**: crimes as word (#1905) read `law/` events.
- **Defence**: raid memories (#1905) read the raid's end.

## Ian's open calls

- From town-npc-life.md: should some remote towns speak no common at all? May locals refuse service to a player who speaks only common, or only charge more?
- #1899: rivalrous wants (the body records a call; check whether it was answered).
- #1898: the call named in its body (elders and heirs).
- #1181 item 6.

## Gotchas

- Diegetic only: what townsfolk say is talk or a board, never chat or action-bar text. Plain player text (docs/feedback.md § Plain words).
- Icons before words for modifiers and attributes.
- Every named person draws from Peoples, never a fixed list.
- Anything that shows a body is drawn as its species, never a stand-in human.
