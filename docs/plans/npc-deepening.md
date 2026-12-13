# NPC deepening: townsfolk who feel like people

Ian, 2026-12-02: "Let's flesh out the NPC mechanics ... and come up with plans to deepen each of these lanes." This is
the NPC lane: townsfolk and other people of the world as RimWorld, Dwarf Fortress and Skyrim's radiant folk make
them (docs/exile-ai.md). Out of scope here: crime and law (docs/crime/), shop prices, realm politics (the CK3 lane),
raids and defence (the tower-defence lane).

Status (2026-12-02): audit done by reading the code; phase 0 (**Word gets around**) built but not yet through a Gradle
build (the lead's one build covers it); its pure rules were compiled and tested with plain `javac` (11 of 11 pass). Phases 1 to 8 are issue drafts in § Issue drafts, for the lead to file.

## Rules this plan keeps

- README § "Rules every family follows": one verb per piece, lean per piece, soft gates, never leave a hole.
- Plain words and icons before words (docs/feedback.md): talk lines say what happened; lists go on a page.
- Diegetic: people say things in bubbles (`Cue.say`); no chat or actionbar text, no new menu.
- Per character: anything a townsperson keeps about a player is keyed by `Characters.id`.
- Played multiplayer: every rule is shared by everyone near; nothing ticks per player per tick.
- Townsfolk stay in the game (docs/spacetime.md § The division): only a town's aggregate goes to the simulation.

## 1. Audit

**play**: wired into a running path (a registered init, the daily step, an interaction); most never booted.
**compiled**: code and tests, no game caller. **doc**: words only (a design, a lang line, a skill file).

| Piece | What it does | Where | State |
| --- | --- | --- | --- |
| A day | Wake, work, market, evening, sleep, each person a little off the bell; the leash moves, beds by POI | Commons `town/DayPlan`, `world/FolkDay` | play |
| Five needs and mood | Food, home, work, safety, community, weighted by trait; mood 0-100 | `town/Needs`, `Settlement.updateNeeds` | play |
| What mood does | Prices 0.8-1.2, output, strike under 20, leave under 30, growth from 40 | `town/Mood` | play (worker shops ignore it, #1801) |
| Mood from other mods | Summed offsets, clamped to 25, saved | `town/MoodModifiers`, `SettlementData` | play |
| Likes of a kind | Liked and disliked neighbour trades and land | `town/Affinities` | play |
| Regard for a character | -100 to 100, deeds move it, fades a point a day, prejudice sets the start, Trade grows the good | `town/Relationship`, `Townsperson.feel`, `Settlement.drift` | play |
| Traits and likes | 2-3 traits (need weights, warmth, clashes, black mood), a material, a dish, a room | Legends `folk/FolkRules.create`, `legends/traits.json` | play |
| Memories | 12 at once, fading, up to 15 mood: dish, room, gift, quarrel, grief, wedding, birth, courted, heartbreak, ask met, heard out, new town, shade | `folk/Memory`, `FolkRules` | play; `raid` and `refused_market` have lines and no writer: doc |
| Ties between townsfolk | Friend, rival, couple, mentor, apprentice; 4 each; up to 8 mood; formed in the daily step by shared work, traits and warmth | `folk/Tie`, `FolkRules.maybeTie` | play (shared homes don't count, #176) |
| Black moods and breaks | Refuse, sulk, quarrel; walk out, come to blows, drink the stores, each said a day early and headed off 9 ways | `folk/Breaks`, `BreakHooks` | play (#1720) |
| Letters left behind | Who went, where and why, on the Census Board 8 days | `Breaks.Letter`, `FolkHooks.census` | play |
| Talk | Chat, town, work, news, family, court, start a family, part ways, Gossip's name drop and spin; sneak-use and the talk box | `talk/`, `talk.json` | play (the box is #1810's) |
| Family | Couples expect, children grow in 8 days with a parent's traits, come of age; a player marries with a ring | `family/` | play |
| Death and grief | Grief by tie, burial on time eases it, headstones, shades of the unburied, the risen | `FolkRules.grieve`, `dead/` | play |
| The Calling | A maker seized by a work; grief when it fails | `calling/` | play |
| Town favours | The reeve's asks at the notice board | `reeve/` | play |
| People of the road | Merchants with a purse, a memory of three towns and goodwill; refugees and pilgrims from real towns | `roads/` | play |
| Towns' standing | Aid raises, neglect lowers; migrants prefer friendly towns | `relief/TownTies`, `town/Migration` | play |
| Looks | The character engine for every townsperson | `look/`, `FolkRenderer` | play |
| One pace | Tension per town; raids and invasions ask it | `story/Pacing`, `pace/TownPace` | play (events don't ask yet) |
| Player ties and epithets | Friend, rival, sworn, nemesis to realm figures; one earned epithet | `story/Bond`, `Bonds`, `Renown`, `Epithet` | compiled (#1716) |
| Event budget | One event a day per player, a quiet day after a loud one | `story/Storyteller.day`, kept in the `Diary` (`EventBudget` removed, #1698) | rules tested (#1698) |
| Questlines | Director, adapt, variety | `story/Director`, `Adapt`, `Variety` | compiled (#1660, #1732) |
| The Gossip skill | Trains on chat; 4 unlocks and 5 perks (Eavesdrop, Name Drop, Tall Tales, Snitch, Spin Doctor) | Core `skills/gossip.json`; Legends `folk/Gossip`, `Chats` | play, unbooted (#1903, #1904): Eavesdrop, Name Drop, Spin Doctor, Busybody's ties, Introductions; Busybody reads wants too (#1899, unbuilt) |
| A past | Two ledger facts each | #1721 | doc |
| **Word gets around** | Deeds kept per character, passed to kin and friends, said in talk | `rules/folk/Grapevine`, `Word`; Legends `folk/WordHooks` | **play, built 2026-12-02** |
| Age | Only children's `grownOn`; adults never age; no death of age | `Townsperson.grownOn`, `FamilyTree.Member.born` (children only) | none |
| Wants | One hope each from a closed list of ten, said in talk when nothing presses; met: a month's glad memory, a Chronicle line, the next a season on (#1899) | rules `folk/Wants`; Legends `folk/WantHooks`; Commons `world/TownHopes` (a hoped-for dish as an errand) | written 2026-12-13, not compiled |
| Gatherings | Townsfolk couples never wed; no funerals or weddings to attend | | none |

## 2. The reference games, mapped

**keep** names the one verb it adds; **merge** says into what; **cut** says why.

| Game does | Ours | Call |
| --- | --- | --- |
| RimWorld needs and mood | Needs, mood, modifiers | have |
| RimWorld thoughts (named, weighted, fading) | Memories | have |
| RimWorld mental breaks | Black moods and breaks | have |
| RimWorld opinion of every pawn (a number) | Ties are kinds, not numbers | cut: kinds read in one word; numbers stay for players only |
| RimWorld social interactions (chat, deep talk, insult) | Ties form by roll in the daily step, unseen | keep, *talk* (seen): phase 6, two tied folk talking at market |
| RimWorld lovers, marriage, divorce | Couple ties; players marry and part | merge: townsfolk couples wed at a gathering, phase 5 |
| RimWorld backstories | #1721 | keep, *carry a past*: #1721, after phase 1 |
| RimWorld inspirations | The Calling | have |
| RimWorld ageing and old age | None | keep, *age*: phase 1 (Ian's call on the time scale) |
| RimWorld ideoligion and roles | Realm faiths are the CK3 lane's | cut: too much for townsfolk |
| RimWorld schedules a player edits, prisoners, recruits | | cut: docs/exile-ai.md § What we don't take; Ian's Recruits call |
| DF personality facets and values | Traits (warmth, clashes, weights) | merge into traits |
| DF dreams (raise a family, master a skill, make a masterwork) | None | keep, *hope*: phase 2 wants |
| DF knowledge of events and rumours | Realm rumours; Word gets around | keep, *tell*: built |
| DF legends of every figure | Chronicle, family tree, Archive (#1428) | have |
| DF strange moods | The Calling | have |
| DF children take after parents | Inherited traits | have |
| DF long-term memories that change a person | Memories fade | cut: lean |
| Skyrim radiant favours | Reeve asks, the Angler, commissions | have; per-person favours merge into wants |
| Skyrim regard from favours, ranks | Commons regard and levels | have |
| Skyrim folk who mention your deeds | Word gets around | keep, *tell*: built |
| Skyrim marriage and adoption | Marriage built; an orphan's plea is #1698's | merge into #1698 |
| Skyrim gifts from friends | A friend's gift is #1698's | merge into #1698 |
| Skyrim sandbox (sit, eat, read) | DayPlan and FolkDay | have; more idles cut while #1880 (render costs) is open |
| CK3 opinion that decays | Regard events and the daily fade | have |
| CK3 ambitions | None | merge with DF dreams: phase 2 |
| CK3 stress | Black moods | have |
| CK3 secrets and hooks | Plots and intrigues (the CK3 lane) | out of lane |

## 3. Gaps

1. **Nobody ages.** Adults live for ever; towns fill to their bedrooms and never turn over; there are no elders; a
   past (#1721) can't be dated without an age.
2. **Nobody wants anything of their own.** Mood follows needs; there is nothing a person hopes for that a player
   could help with, or watch them reach.
3. **Memories are said to the wrong person.** `FolkRules.onMind` takes the strongest memory whoever asks, so one
   player is thanked for another's gift.
4. **Word stops at people who move.** Built now: word goes to kin and friends. Merchants and travellers still carry
   no news between towns.
5. **Life events happen offstage.** Couples never wed, the dead are buried with nobody standing by, and two friends
   are never seen talking.
6. **Two memories have lines and no writer** (`raid`, `refused_market`): their writers sit in other lanes' files.
7. **The Gossip skill's perks have no code.**
8. **Crimes don't become word.** The law lane sets regard directly, so `Relationship.witness` never hears a theft.

## 4. Phases, riskiest first

| # | Phase | For a player | Where | Done when | Size |
| --- | --- | --- | --- | --- | --- |
| 0 | **Word gets around** (built) | Help one person and their kin and friends warm to you; they say what they heard | `rules/folk/`, Legends `folk/WordHooks`, `Relationship.witness` | `GrapevineTest`, `WordHooksTest` pass; in game, a gift to one townsperson is said by their spouse the next day | M |
| 1 | **Age** | Townsfolk grow old, slow down, die of age in their beds; their trade passes to a grown child; graves fill | new `rules/folk/Ageing`; `Folk.born`; `FolkHooks.die`; `FamilyRules` | a seeded 300-day town keeps its people within its bedrooms, no specialist dies of age, each death of age leaves grief and a coffin; in game an elder says they're slowing down a season before | L |
| 2 | **Wants** | Each grown person hopes for one thing; they say it; when it comes they're glad for a month and the town hears | new `rules/folk/Wants`; `Folk.want`; talk; Census Board | a pure test meets each want by its own route; in game a mason who reaches level 50 says so and the Chronicle has it | M |
| 3 | **Said to the right character** | A townsperson thanks only the one who gave | `FolkRules.onMind` | a test: a gift from A is never said to B | S |
| 4 | **Word by road** | News reaches towns before you do; Introductions | `roads/Merchant`, `WordHooks` | a merchant leaving a town with fresh word tells the next town's square; a test of the hand-over | S |
| 5 | **Gatherings** | Townsfolk weddings and funerals: the town stops at the square or the grave for an hour; players who come are remembered | `family/`, `dead/`, `FolkDay` | a couple weds after 30 days a couple; mourners stand at a burial; attending writes a memory | M |
| 6 | **Talk you can see** | At market and evening two tied folk stop and talk; a quarrel is seen before it's a fight | `FolkDay`, `Cue.say`, `FolkRules` | two friends face each other with a line from their tie; no more than two scenes per town at once; FPS within #1880's budget | M |
| 7 | **Gossip perks** | The skill's perks do what they say | `WordHooks`, `talk/`, Core skills | each perk has a unit test or GameTest and is seen once in a client | M |
| 8 | **Lines with no writer, crimes as word** | A raid and a refusal are remembered; a theft is told | `raids/RaidManager`, Commons market glue, `law/Witnesses` (other lanes' files) | one call each; a raid writes `raid` on every townsperson of the town | S |

Phase 1 is first because it is the riskiest: it changes how many people a town holds over a campaign, it waits on
Ian's call on the time scale, and #1721 needs its ages. Phase 2 can go beside it.

### How phase 1 should count time

Days on a dedicated server pass with nobody on, so age should count a town's **seen days** (days with a player near
enough to be raided), as `Pacing` already does. An empty server then ages nobody.

## 5. Calls for Ian

**Decided by Ian, 2026-12-02 (card):** ageing is a short life counted on seen days: an elder after about 168 days near players, dead of age within the next year; specialists spared (#1898). Calls 2 and 3 stand at their defaults.

| Call | Options | Recommended |
| --- | --- | --- |
| How fast townsfolk age | (a) By the calendar: a year is 168 days, so deaths of age are rare, mostly people who arrive old. (b) A short life: grown townsfolk turn elder after about a year (168 seen days) and die of age within the next year, so a campaign sees a generation. (c) Not at all: only violence kills | **(b)**: children already grow in 8 days, and RimWorld and Dwarf Fortress stories need people to pass; an elder says so a season ahead |
| Who never dies of age | (a) Nobody is spared. (b) Specialists are spared (they keep their shop, as Terraria's do). (c) Specialists and players' spouses are spared | **(b)**: a spouse grows old with you, and says so a season ahead |
| What townsfolk want | (a) Only kindly wants: master the trade, a liked room in town, a family, a friend, the town to grow. (b) Also rivalrous ones: best a rival at the trade, see a rival leave, court someone already taken | **(b)**, at most one want in five rivalrous: rivalries are where RimWorld's and CK3's stories start |

Defaults taken without asking (README rule 10; Ian can overrule): Word gets around's numbers (kin half, friends a
third, two hops, a week fresh, four weeks known, a cap of 25); a town-wide deed is told only beyond the town; rivals
tell nothing; a sale is not news; talk says one word a time, the weightiest first.

## 6. Issues (filed 2026-12-02)
For the lead to file. Each is one issue.

### Word gets around: townsfolk tell kin and friends what your character did (phase 0, built) · [#1928](https://github.com/cybersicilian/exilecraft/issues/1928)

**What.** A deed a townsperson feels (`Townsperson.feel`: a gift, a courting walk, a work order done, a town defended
or fed, a theft, a parting, a killing on the road) becomes a word of that character. Kin and friends hear it the
next day wherever they live, and theirs the day after; regard moves by a share, capped at 25 from the first
impression; talking to someone brings the word they haven't said to you yet.
**Why.** Skyrim's folk mention your deeds, Dwarf Fortress passes on news; ours forgot a deed outside the one person.
**Where.** `libs/exile-rules` `folk/Grapevine`, `Word`; Commons `town/Relationship.witness`, `Townsperson.feel`;
Legends `folk/WordHooks`, `Folk.words`, `FolkData`, `FolkHooks`, `FolkInit`, `talk/TalkActions`; lang
`exile_legends.word.*`. Design: docs/townsfolk-and-merchants.md § Word gets around.
**Done when.** `:exile-rules:test` (`GrapevineTest`) and `:exile-legends:test` (`WordHooksTest`) pass; in a client a
gift to a townsperson is said back by their spouse the next day, and the word survives a restart. Built 2026-12-02; close
when seen in a client.

### Townsfolk age: elders, deaths of age, heirs (phase 1) · [#1898](https://github.com/cybersicilian/exilecraft/issues/1898)

**What.** Every townsperson has a birth day (`Folk.born`; a newcomer arrives aged by a draw, a child is born on
its day). Stages: child (as now), grown, elder. An elder works at half output, mentors more readily (`MENTOR_GAP`
halved), and says they are slowing down. Past the elder age a daily chance of dying of age rises; the death goes
through `FolkHooks.die(..., "of old age", bed)` so grief, coffin, burial, headstone and shade all follow. A
founder's trade passes to a grown child in town, or the trade opens. Age counts the town's seen days.
**Why.** Nobody ages, so towns fill and never turn over and #1721 can't date a past. RimWorld and Dwarf Fortress
stories need people to pass.
**Where.** New `libs/exile-rules` `folk/Ageing` (stage, odds, heir); Legends `folk/Folk`, `FolkData`, `FolkHooks`,
`family/FamilyRules`, `FamilyTree.Member.born`; Commons `Settlement` (founder's trade to an heir). Needs Ian's call on
the time scale and who is spared (docs/plans/npc-deepening.md § Calls).
**Done when.** A pure test runs a seeded town for 300 seen days: it stays within its bedrooms, no specialist dies of
age, every death of age leaves grief memories and a coffin; in a client an elder says so before they die.
**Built (2026-12-11, not compiled):** `libs/exile-rules` `folk/Ageing` (stages, odds, arrival age, heir; `AgeingTest`)
and Legends `folk/AgeHooks`. Age is `Folk.age`, seen days grown, counted on a town day when `TownPace` saw a player
near; newcomers arrive aged by a draw (folk saved before this too). Turning elder leaves a "slowing down" memory said
in talk; an elder works at half (Commons' `Settlement.WORK` hook) and mentors at half the gap; death of age runs
through `FolkHooks.die(..., "of old age", bed)` and a loaded body is discarded. A founder's trade passes to the
eldest grown child in town. Specialists never age. Not done: the 300-day seeded town test (needs Commons'
`Settlement.step` in a test, #3329), and towns the economy database runs (`Settlement.SIMULATED`) skip the half output.

### Townsfolk wants: one hope each, said in talk (phase 2) · [#1899](https://github.com/cybersicilian/exilecraft/issues/1899)

**What.** Each grown person holds one want from a closed list, each met by a system that exists: reach level 50 in
their trade, the town builds their liked room, a family (a couple, a child), two friends, a home worth 70, the town
reaches the next tier, their liked dish in stock five days running (and, per Ian's call, a rivalrous one: out-earn a
rival, see a rival leave). Chat says it plainly ("I want to make master mason."). Met: a memory of 8 for 30 days, a
Chronicle line, a new want after a season. A player whose own act met it (the gift, the room in a house they own)
gains regard (`LIKED_GIFT`). The Gossip skill's Busybody perk reads wants on the Census Board.
**Why.** Dwarf Fortress dreams and CK3 ambitions: a person you can help and watch get there.
**Where.** New `libs/exile-rules` `folk/Wants`; Legends `folk/Folk` (`want`, saved), `FolkRules.day`, `talk/`,
`FolkHooks.census`; lang `exile_legends.want.*`.
**Done when.** A pure test meets each want by its own route and never gives two people in a town the same rivalrous
want against each other; in a client a mason reaching level 50 says so and the Chronicle has it.

### Memories said to the right character (phase 3) · [#1900](https://github.com/cybersicilian/exilecraft/issues/1900)

**What.** `FolkRules.onMind` picks the strongest memory whoever asks, so one character is thanked for another's
gift, courting or wedding. It should skip memories about another character and prefer one about the asker.
**Where.** Legends `folk/FolkRules.onMind` (an overload taking the asker and a test for "is a player"),
`FolkHooks.onInteract`, `talk/TalkActions` (chat), the Census Board keeps the plain one.
**Done when.** A unit test: a gift from A is said to A and never to B; the Census Board line is unchanged.

### Word travels by road: merchants and travellers carry a town's news (phase 4) · [#1901](https://github.com/cybersicilian/exilecraft/issues/1901)

**What.** A merchant or traveller leaving a town takes its fresh words (Word gets around) and gives them to the
next town's square on arrival, as a friend's word (a third), for the people who don't know them. The Gossip skill's
Introductions (70) is this, sent ahead for a character a townsperson likes.
**Where.** Legends `roads/Merchant`, `MerchantCircuits`, `folk/WordHooks`; a pure hand-over in `rules/folk/Grapevine`.
**Done when.** A pure test of the hand-over; in a client a gift in one town is said in the next town after a
merchant's visit.

### Townsfolk weddings and funerals as gatherings (phase 5) · [#1902](https://github.com/cybersicilian/exilecraft/issues/1902)

**What.** A townsfolk couple of 30 days weds (`FamilyTree.marry`): at the next market hour the town goes to the
square for an hour and the couple stand together. A burial in the town graveyard draws the dead's ties to stand at
the grave. A character who attends gets a memory on each who saw them (`attended`, +3) and regard (`COURTED`'s
size). Feeds #1698's gatherings and the calendar's feasts (#1641).
**Where.** Legends `family/FamilyHooks`, `dead/DeadHooks`; Commons `world/FolkDay` (a gathering leash), `DayPlan`.
**Done when.** A GameTest: a couple weds and the town's people stand within 8 blocks of the square during the hour;
mourners stand at a burial; attending writes the memory.

### Talk you can see: townsfolk talking to each other (phase 6) · [#1903](https://github.com/cybersicilian/exilecraft/issues/1903)

**What.** At market and evening, two tied townsfolk near each other stop, face each other and say a line from what
they are to each other (friends, a courting pair, rivals bickering, a mentor's advice). A quarrel looming
(`Breaks.Looming`) is seen as an argument first. The Gossip skill's Eavesdrop (15) hears their news (a word they hold).
**Where.** Commons `world/FolkDay` (a pause goal), Legends `folk/` lines, `Cue.say`.
**Done when.** In a client two friends are seen talking at market; at most two scenes per town at once; the frame
budget of #1880 holds.

### Gossip skill perks in play (phase 7) · [#1904](https://github.com/cybersicilian/exilecraft/issues/1904)

**What.** Eavesdrop (phase 6), Name Drop (talk: name a townsperson who likes you and the listener hears it as a
friend's word), Introductions (phase 4), Busybody (the Census Board shows ties and wants), Spin Doctor (once a
week, talk a town out of one bad word about you: the word is dropped from everyone in town).
**Where.** Legends `folk/WordHooks`, `talk/`, `FolkHooks.census`; Core `skills/gossip.json` already names them.
**Done when.** Each perk has a unit test or GameTest and is seen once in a client.

### Raid and refusal memories, and crimes as word (phase 8; other lanes' files) · [#1905](https://github.com/cybersicilian/exilecraft/issues/1905)

**What.** Three one-line calls in files other sessions own: (1) `raids/RaidManager`, when a raid ends at a town:
`for (Folk f : FolkData.get(server).ofTown(town)) f.remember(new Memory("raid", -6, day, 10, null, ""), day);`
(2) Commons' market, once it refuses a townsperson anything (#176: no refusal glue exists yet): a `refused_market`
memory on them.
(3) `law/Witnesses` and `pickpocket/PickpocketGrudge`, after their own regard change:
`Relationship.witness.felt(person, Characters.id(player), Relationship.Event.THEFT);` so a theft is told without
moving regard twice.
**Done when.** Each line is in, and a raid's `raid` memory is said in talk.

## 7. Wiring left in other sessions' files

Nothing phase 0 needs. Phase 8's three calls above are the only steps that sit in files other sessions own
(`raids/RaidManager`, Commons' market glue, `law/Witnesses`, `pickpocket/PickpocketGrudge`). #1721 should note it now waits
on phase 1's ages as well as #1421.
