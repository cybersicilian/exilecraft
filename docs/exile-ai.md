# Exile AI: the world fleshed out and the story directed

Ian, 2026-12-01: "Once the world is generated, I want you to use AI to generate questlines and flesh in the world.
For this system I want you to use Dwarf Fortress to help generate history, and Skyrim to model inspiration for quest
lines, character arcs, etc." Then: "this should synergize with Jev, btw, to wrap around Exile AI, a core of
generative AI features to flesh out the world, orchestrate the story, and develop narrative events." Later: emergent
stories and events like CK3 and Skyrim, adapting when characters die (§ Emergent stories). Then: "another major
inspiration for narrative and story telling here is Rimworld btw" (§ RimWorld's part).

Status: **planned**, with Ian's calls in (§ Calls for Ian). Epic [#1649](https://github.com/cybersicilian/exilecraft/issues/1649);
phase issues under § Phases.

## In short

- **Dwarf Fortress makes the history; Skyrim shapes the stories told in it.** The realm rules already run three
  centuries at world creation, DF-style ([realms.md](realms.md) R7, [lore-generation.md](lore-generation.md)). Exile
  AI starts where they stop: it reads the frozen ledger and turns its grudges, claims, lost heirlooms, wars and ruins
  into questlines, character arcs and narrative events, built the way Skyrim builds them.
- **Exile AI is one service with three faculties**: the **director** (pure, seeded code that finds hooks, casts roles
  and lays out questlines), the **judge** (Jev, already in the pack: typed choices, scores and fact checks) and the
  **writer** (Claude Opus 5.5: prose and typed proposals to a schema).
- **The rules own the facts.** AI only proposes. Every proposal is typed and checked against the ledger before it
  lands, and with no key, budget or network the whole system runs on templates.
- **Dwarf Fortress itself is the yardstick**, not the engine: a dev-time tool compares our histories with DF legends
  exports, so the history has the variety good quests need.
- **RimWorld sets the pace and the small stories**: one storyteller spaces every human trouble so each can be felt and
  answered, and people's moods, memories, ties and pasts make stories of their own.

## Where it sits

```
world plan ─▶ history (realm rules, DF-style) ─▶ site ledger, frozen
                                                     │
              Exile AI: director ─▶ judge (Jev) ─▶ writer (Claude) ─▶ fact check
                                                     │
   questlines · figures fleshed out · site stories · rumours · the saga   (story ledger, saved with the world)
                                                     │
   play: talk, boards, books, the atlas, the Ledger's Journal ─▶ deeds ─▶ the next world turn ─▶ new hooks
```

## Rules

1. **Rules own facts; AI proposes.** This is the split the simulation has ([spacetime.md](spacetime.md)). Exile AI
   returns typed proposals (a questline, a figure's want, a narrative event), and pure rules accept them into the
   **story ledger** or drop them. Nothing the writer says becomes true because it was written.
2. **Text says only what happened** (lore-generation rule 4), for AI text too. Every claim in written text cites a
   ledger fact. A check resolves every name, date, number and place, then Jev judges each claim against the fact it
   cites. A failing piece is rewritten once; if it fails again, its template is used.
3. **The AI never names.** People are named by Exile Core's Peoples ([naming.md](naming.md), #1540), places by the
   place index, artifacts by R9's naming. The writer gets names; it never makes them. A minor figure the director adds
   is named by Peoples before the writer sees it.
4. **Off is a mode, not a failure.** No key, no budget, a timeout or a bad answer means templates, the way an empty
   answer from Jev already means "use the rules". A world made offline is complete, only plainer.
5. **Written once, kept.** Every answer is saved with the world under a hash of its request. The world reads the same
   to every player every day, and reloading never asks again.
6. **Out of the loop.** No AI call runs inside the history, the world turn's rules or a game tick. Exile AI runs
   after world creation and after each world turn, off the main thread, on the server only. Clients get text.
7. **Structures, not content.** Skyrim and Dwarf Fortress lend shapes (aliases, story triggers, faction ladders,
   legends). Names, peoples, places and words are ours (HANDOFF-REBUILD rule 8, realms rule 5).
8. **Verbs, not numbers; no XP** (README rules 2 and 8). An undertaking pays in standing, titles (R8), artifacts (R9),
   coin beads out of the asker's real treasury (never minted), treatises (#45), places opened, and a world that
   changes because of it.
9. **Many roads** (rule 13). Every questline has at least two endings reached by different verbs (fight, talk or pay,
   sneak or steal). None hangs on a single key item.

## The three faculties

| Faculty | What it does | What runs it | Used for |
| --- | --- | --- | --- |
| **Director** | Finds hooks in the ledger, picks an archetype and an arc shape, casts roles, lays out stages and endings, paces narrative events, keeps the budgets | Pure code in `libs/exile-rules` `story`: seeded, JUnit-tested | Everything structural. It runs whole without the other two |
| **Judge** | Typed calls the director can't settle by rule: which arc shape fits a figure (Choice), how much a hook matters to the players near it (Score), whether a claim is backed by its fact (Choice: supports, contradicts, says nothing), which of a figure's ties drives them (Choice) | Jev, the pack's `JudgeService` (#79), as today | Close calls and every fact check |
| **Writer** | Prose and typed proposals: undertaking text, talk lines, journal pages, letters, site stories, rumours in a teller's voice, a figure's inner life | Claude Opus 5.5 (Ian, 2026-12-01), structured outputs to a JSON schema | Words, and proposals the director checks |

**How they work together.** Select before generating: where an answer can come from a closed list (arc shape, want,
wound, voice), Jev picks it and the writer only phrases it. The writer works from a **fact sheet** (the cast, the
sites, the events with their ids, dates in the Reckoning of the Fall ([calendar.md](calendar.md)), the teller and
their voice, and, for a piece meant for one player, that character's dialogue tags with their names, from
`CharacterTags.given`, so a letter or a questline can address their kind and calling and offer a reply only to some,
gated and labelled as talk is: docs/characters.md § Dialogue tags, #2121). It returns text plus a claim list, each claim naming the fact id it rests on. The check has two passes.
Code resolves every id, name, number and date; a miss is rejected with no model call. Then Jev gets one question per
claim, all of a piece's claims in one request, and the piece is kept when every claim is "supports" at 0.8 or higher
(TypeSafe's citation-check pattern).

## Dwarf Fortress's part: the history, and a yardstick

The history is ours and runs for every world: `History.run` in the realm rules, with places and lore made together
(#1632-#1634) and dated in the Reckoning of the Fall. Quests are only as good as the history under them, so the
history needs Dwarf Fortress's variety.

**The yardstick** (Ian, 2026-12-01). A dev tool, `tools/df-yardstick/`, reads a Dwarf Fortress legends export
(`legends.xml`, plus `legends_plus.xml` where DFHack wrote one) and maps DF's historical event types onto our
`RealmEvent` kinds. Beside a batch of our own seeded runs, it prints three tables: the event kinds DF has and we
don't, rates per century and per figure, and the share of figures and sites with a story (at least one told event).
DF never ships, never runs per world, and none of its content enters the pack. Exports are made on a dev machine (DF
classic or the Steam release, on Windows or Linux; there is no current macOS build).

First gaps, from DF's event catalogue against `RealmEvent` (the tool confirms or drops each; a confirmed gap becomes a
realm issue):

| DF has | We have | What quests get from it |
| --- | --- | --- |
| Beasts and monsters as figures, with lairs and victims | Bosses as figures (lore-generation § Bosses), not yet in the history | Beast hunts, avengers, lair loot that names its dead owners |
| Thefts, heists, assassinations, abductions | Crime as a live system only (R10) | Investigations, revenge, rescues |
| Curses and transformations | Nothing | Curse arcs (Skyrim's cursed-leader shape) |
| Heroes who go after a beast and die | Deaths by age, plague, Starfall and war | Tombs with grave goods and a story; a missing hero to find |
| Works: poems, songs, dances, masterpieces | Heirlooms (`ArtifactMade`) | Bards' rumours; a lost song as a hook |
| Exile, wandering, reunion | Nothing as events | Exiled heirs, a prodigal's return |
| Oaths, secrets learned, betrayals with a witness | `PactBroken`, `BETRAYED` grudges | Betrayal arcs need the act and who saw it |

## Skyrim's part: how questlines and arcs are built

| Skyrim does | Exile AI does | Built from |
| --- | --- | --- |
| **Radiant aliases**: a quest's roles are filled at run time by conditions ("a cave within reach, held by bandits") | **Casting**: each archetype names roles with conditions over the ledger ("a house with a lost heirloom", "a ruin within two regions, held by a beast"). The director fills them; Jev's score breaks ties | Site ledger, houses, people, artifacts |
| **Story Manager**: world events start quests (a murder, a found item, entering a place) | **Hooks**: typed triggers on `RealmEvent`s and player events (a crime reported, an artifact picked up, a site entered, a rumour heard, a siege raised, a court day). A hook starts at most one questline | World turn events, Legends' hooks |
| **Faction questlines**: join, rise through the ranks, face the faction's crisis, lead it | **Order lines**: each house, order (Starwatch, Artificers) and faction with standing has a line of four to seven undertakings. Its ranks are the titles players already earn (R8: Friend, Warden, Champion, Envoy, Reeve). Its last undertakings are that body's real crisis, from its own ledger: a disputed heir, a hot grudge, a lost heirloom, a faction at court | Houses, grudges, claims, R8 |
| **The leader's arc**: a mentor's curse, a guild master's betrayal | **Arc shapes**: a small typed catalogue (restoration, betrayal, succession, vengeance, redemption, curse, exile and return, inheritance, investigation). Each is five beats (setup, complication, reversal, choice, consequence) bound to ledger facts. Jev picks the shape a figure's facts fit | People, traits, grudges, deeds |
| **Daedric quests**: a power offers a relic for a deed, at a price | **Bargains**: a faction that already deals with players (a Deep One envoy, the Hollowed, the Gleaning) offers one of its relics for a deed that costs standing somewhere else. No new powers | Factions and standing, R9 relics |
| **The Civil War**: two sides, holds change hands | **War lines**: a real war (R5) becomes a two-sided line. Taking a side is R5's verb, sieges near players are invasions, and holdings change hands in the ledger | Wars and sieges |
| **Bounties and favours**: the steward's notices, small asks | **The board, given a reason**: reeve asks, mandates (R2), Monster Expansion bounties (#1472) and caravan contracts get a who and a why from the ledger. No new board mechanics | Reeve, R2, R3 |
| **Innkeepers' rumours** that add a map marker | **Rumours** (R6), written in the teller's voice; they already pin the atlas | Chronicle, R6 |
| **Books that start quests** | **Pages with hooks**: a lore book (#45, #1634) can carry one (where an heirloom was lost, who last held a vault's key) | Site ledger |
| **Followers' personal quests, marriage, adoption** | **Figure arcs**: a townsperson or house figure with a want and a wound from the ledger. The arc moves through their ties with the players (Legends ties, talk) and ends in a change written back: a title, a marriage, a death, an exile, a reconciliation. No follower in the field (Ian's Recruits call) | Legends folk, family, ties |
| **The main quest** | **The saga**: the Starfall spine and the acts stay authored (the advancement tabs). Each world adds one saga, its central conflict picked from its own history (a house's century-old claim, a beast that razed a kingdom, a usurper's line) and threaded across the acts as each act band opens. It gates nothing | The whole ledger, the act table |
| **The journal and the compass** | **The Ledger's Journal spread** (entries in the player's own hand) and **atlas pins**. No quest log menu, no HUD tracker ([feedback.md](feedback.md)) | Ledger, atlas |

**The saga, built ([#1664](https://github.com/cybersicilian/exilecraft/issues/1664); rules, not compiled or booted).**
`story.Saga.of(world, config)` picks the world's one central conflict from the director's hooks: a claim (or a
disputed heir), a usurper's line, or a beast that still raids, the weightiest first with a year added for every year
it has stood, up to a century. Its beats are the conflict's own salient ledger events (those its cast figures in, and
its hook), oldest to newest, one to each ring's act band as it opens (three to five), each citing the event it tells
(`Fact.Told`) and the part it is about. Text keys `story.saga.<kind>` and `story.saga.<kind>.<n>`. It gates nothing.
`StorySagaTest` prints the sagas of three seeds. The Rust rules have the same saga (`story/saga.rs`), and in play its
tenor is kept from the order lines (quest-script.md § Variety, V5). Not yet: Legends tells each beat as its band opens.

## RimWorld's part: the pace, and the small stories

Ian, 2026-12-01: "another major inspiration for narrative and story telling here is Rimworld btw". RimWorld's lesson:
a story is pressure on people you know, spaced so each blow can be felt and answered. Much of its ground is built
already in Legends (moods, memories, ties, raid pressure, art that shows what happened). What is new is one pace,
riches, three breaks and townsfolk with a past. CK3's events (§ Emergent stories) say who acts; this says when.

| RimWorld does | Exile AI does | Built from |
| --- | --- | --- |
| **A storyteller** paces everything: Cassandra rises and rests, Phoebe is quiet, Randy does as he likes | **One pace for every world** (Ian's card): rise, peak, rest, over all people's doings (§ The pace). No storyteller to pick | Raids' and invasions' rest days (built), § Narrative events' season budget, the event budget (#1698); new `Pacing`, [#1718](https://github.com/cybersicilian/exilecraft/issues/1718) |
| **Threat points** from wealth and colonists, eased after losses | **Raid pressure** reads size, smoke and, new, the town's **riches**; a hurt town's pressure falls and climbs back (Ian's card). The act still picks who comes, and party scaling sizes bosses | Legends `ThreatPressure` (built: `SIZE`, `POLLUTION`, `EVOLUTION`, `WEALTH`) and `Pacing.ease`, [#1719](https://github.com/cybersicilian/exilecraft/issues/1719) |
| **A mix of incidents**, good ones among the bad | Each event has a **tone** (kindness, news, trouble, threat). In a rest only kindness and news come, and after a loss a kindness comes first: a friend's gift, a linked town's aid, a visitor | #1698's catalogue, relief's `TownTies` aid (built), travelling merchants (built) |
| **Letters that say what is coming**, and quests that name their danger | **A sign before every strike**: the herald names an invasion's side and roles, a plot shows a sign, a black mood is said a day early. A letter that asks something **names its price** beside each reply (who will take it as a wrong, what it risks), from the ledger | Invasion herald (built), plots' sign (#1697, built), `Words.letter` replies (#1698) |
| **Needs and moods, then mental breaks** | **Black moods**: refuse, sulk, quarrel (built), and Ian's three: **walk out, come to blows, drink the stores**. Each shows a sign and can be headed off; none kills | Legends `FolkRules` and `Breaks` over Commons' needs and mood, [#1720](https://github.com/cybersicilian/exilecraft/issues/1720) (§ The pace, Built) |
| **Thoughts**: named, weighted, fading | **Memories**, which talk says aloud. An event leaves one on every townsperson it touched, so the next talk knows of it | Legends `Memory` (built); written by #1698 and [#1718](https://github.com/cybersicilian/exilecraft/issues/1718)'s hurts |
| **Opinions, romances, rivalries, social fights** | **Ties** forming, marrying and souring are event sources: a courtship, a feud, a mentor's pride. Players have ends of their own | Legends `Tie` and family (built), player ties (#1696) |
| **Inspirations** | **The Calling**: a maker seized by a work, with grief when it fails | Legends `calling/` (built) |
| **Backstories**: a childhood and an adulthood | **A past**: two ledger facts, where they come from and what befell them, with a memory and a tie to it. A player's own past is their background, which the story never adds to | New [#1721](https://github.com/cybersicilian/exilecraft/issues/1721); figures through #1658; [characters.md](characters.md) |
| **Arrivals with strings**: a chased refugee, a wanderer, a raider who is your colonist's brother | Refugees and pilgrims come from real towns (built), and a fugitive on the road is a scene (#1699). A raid leader who is someone's kin waits on exile facts in the history (#1665) | `RoadPlanner` (built), #1699, #1665 |
| **Tales, and art that depicts them** | **The Chronicle is the tale recorder.** A memorial is carved with a nearby entry, a relic depicts one, gear keeps its deeds, and an artifact's engraving is its first notable deed. Songs wait on the history's works (#1665) | Memorials, the Calling's relics, storied gear (all built), R9 `ArtRecipe` (rules built, #1425) |
| **Losing is a story** | Nobody is essential: a lost invasion sacks the town and calls its friends, and questlines adapt to the dead | Relief, the sack, `Adapt` (#1695, built) |

### The pace

**One tension per town**, shared by everyone in it (the pack is played together); a party on the road carries its own
(#262). It remembers what was loud, how many **seen days** ago (days with a player near enough to be raided), and how
badly the town was hurt. Anything loud asks it first. Rules, with defaults to tune on
[#1718](https://github.com/cybersicilian/exilecraft/issues/1718):

1. **It times people, not the world.** Raid bands, invasions, plots' strikes on players and trouble events ask it.
   Storms, floods, plague, Starfalls and beasts are read as loud and never held, made or chosen: the storyteller is
   never why a tornado came.
2. **Rise, peak, rest.** After a loud moment, a rest of 5 seen days; after two within 14, 10. Past the rest each quiet
   day lifts the odds of what already wants to come by a tenth, to half again at most, so a long peace ends by
   itself.
3. **It only holds, and only before the sign.** Raid pressure, invasion chances and plots decide what wants to come;
   the pace says "not yet". What was heralded or signed comes.
4. **Hurt is eased.** A sack, the dead of a raid or lapsed relief cuts raid pressure by up to half. It heals over 14
   seen days, twice as fast once the relief asks are met, so helping is the way back.
5. **Riches draw eyes; needs don't.** Wealth is the town's treasury and its stock above its own four-day target, on a
   log curve capped at full smoke's weight. A player's pack, chests and bank never count. The raid's Chronicle line
   names what drew it, so it can be answered: spend it, guard it, clean the air.
6. **The season's budget sits under it.** The director still opens at most two questlines a realm a season; the pace
   decides the day.

**Built ([#1718](https://github.com/cybersicilian/exilecraft/issues/1718); rules tested, not booted).** `story` `Pacing` keeps a `Tension` per place: `may` (a `Blow`
or an event's `Tone`), `blow`, `odds`, `hurt`, `relieved`, `ease`. A place just met starts with a rest. The same
trouble going on (a herald, its night, its end) counts once, and its rest starts when it ends. After a peak's long
rest the count starts over, so what always wants to come falls on seen days 5, 10, 20, 25, 35, 40. Legends
`pace/TownPace` saves each town's. Raid bands and invasions ask it: a raid's five-day rest is now the town's shared
one, and an invasion asks before its herald. A toll (the Long Toll) is the players' own choice, so it is counted and
not asked. Hurts: a lost invasion 1, a disaster a half, lapsed relief a quarter, each townsperson killed under attack a
fifth. `PacingTest` runs 20 seeded years. Events and plots' signs ask it
([#1698](https://github.com/cybersicilian/exilecraft/issues/1698), rules; not in play). Still to ask it: the seasonal pass ([#1662](https://github.com/cybersicilian/exilecraft/issues/1662)), beasts' raids as blows ([#1694](https://github.com/cybersicilian/exilecraft/issues/1694)).

**Built ([#1719](https://github.com/cybersicilian/exilecraft/issues/1719); rules tested, not booted).** Riches are Commons' `Settlement.riches`: the treasury plus each
good's stock over its own target, at base value. `ThreatPressure.WEALTH` reads them on a log curve: ten topaz draw
about 6, a sapphire about 21, ten sapphires or more 40. `RaidDirector` reads every town's pressure through
`Pacing.ease`, so a hurt town is likelier to be passed over and draws a smaller band. A raid's Chronicle line says
what drew it most (`RaidCause`: its size, the smoke over it, the smoke of years, its riches). Invasions keep their
own chances and read only the rest.

**Built ([#1720](https://github.com/cybersicilian/exilecraft/issues/1720); rules tested, not booted).** Legends `folk/Breaks`. A trait picks the break
(`traits.json` `black_mood`: solitary and restless folk `walk_out`, hot-tempered `come_to_blows`, night owls `drink`).
The black mood only **says** it: talk and the Census Board give the line ("I have half a mind to go.") for a day, and a
later dawn brings it, one a town a day, unless it was headed off:

| Break | What happens | Headed off by |
| --- | --- | --- |
| Walk out | To the linked town with a bed they like best, else a rival town's in road range. A letter on the Census Board for eight days gives the strongest bad memory or the worst need. They walk as a named traveler and settle as the same person (skills, regard, memories, ties) | Talk, a liked gift; before dawn their liked room built, the need met, or mood at 30 |
| Come to blows | Two rivals fight in the street, eight seconds of fists if it is seen, by the rules if not. Nobody goes under 20 of 40 health. The loser smarts, and kin may take their side | Talk; a hit on either (it lands on neither); a guard of the watch |
| Drink the stores | They keep to the tavern and drink two units an hour, never past half the stock they sat down to | Talk, food, company (a player for half a minute, or a friend in a fair mood), a guard |

What can't be done turns into the old moods: no rival quarrels; no road, tavern or drink sulks. **Commons' clock** for
its unhappiest (`Migration.clock`) asks Legends first, which has them say they may go instead. A grown child leaving
for a room of their own still goes, and leaves a letter. Refugees travel the same way now, so they arrive as
themselves, with a body. Letters you answer are [#1698](https://github.com/cybersicilian/exilecraft/issues/1698): it takes these as events and their letters as its first.

## What a questline is

A `Questline` is a pure record in `libs/exile-rules` `story`:

- **Archetype and shape**, the hook that started it, and its **act band**, from the ring and era of its sites. The
  band is soft, as every gate is (README rule 12).
- **Cast**: role to ledger reference (a person, house, holding, town, site, artifact or land).
- **Undertakings**: one to seven, each with stages. A stage's **objectives** are verbs the pack already has, each a
  typed condition the server can test:

  | Objective | Met when |
  | --- | --- |
  | Reach | a party member is inside a site's bounds |
  | Talk | a party member talks with a cast member (Legends talk) |
  | Recover | an artifact or item is in a party member's hands, or handed back to a holder |
  | Deliver | an item, commodity, petition (R2) or envoy's offer (R5) is handed over |
  | Defend, escort | an invasion is beaten off at a town; a caravan arrives (R3) |
  | Slay | a cast figure or beast is dead |
  | Find | a person is found (a rumour chain ends at them) |
  | Read | a book is read at a site |
  | Take | an item is lifted by stealth (R10), with the crime's consequences |

- **Endings**: two or more, each reached by a different verb, each a list of **deeds** the next world turn reads.
- **Text**: the written pieces in the story ledger, or the template keys while they are unwritten.

A party shares its questlines (the quest party, #262). Nothing locks: a player who walks past a hook can take it up
later, and the world can close a questline without them (the heir dies old; the rumour goes cold).

**Built (#1655, `libs/exile-rules` `story`).** `Director.plan(StoryWorld, Config, Choices)` returns the questlines
and any it turned down, with the reasons. `StoryWorld` reads the realm's end state, the world, and every event the
history told.

- **Hooks read the history whole**, as Dwarf Fortress's legends do. `Hooks` finds every wrong sworn and never settled
  whose two houses still have rulers, plus standing claims, usurped titles, vassals' factions and live wars.
  `Legacies` finds:
  - heirlooms lost or taken;
  - hungry towns, and towns sacked within living memory (`memoryYears`, 30);
  - a fallen house's blood in a living one;
  - figures with epithets, the grown children of the war dead, and sackers who still live;
  - founders of houses raised on masterless seats;
  - bargainer peoples' offers, aimed at a war enemy, a wronged house, or the strongest house of a people they are
    always at odds with.
- **Archetypes** are recovery, vengeance, board, investigation, succession, unrest, war line, inheritance, figure
  arc, bargain and order line. An order line wraps the crisis of one of the most powerful houses in service that
  earns Friend and Warden. The shape adds the reversal; Curse waits on curse facts in the history (#1665).
- **Endings and rewards.** Each ending uses a different verb, and between them at least two approaches. Rewards are
  only standing, R8 titles, heirlooms, coin from a real treasury and places; the `Reward` type cannot express XP.
  Deeds are typed records for #1662.
- **Checks and choices.** `Checks` turns down any questline that names something outside the ledger, has an
  objective the server cannot test, or has two endings that share a verb. `Choices.seeded` is the pure default that
  Jev replaces (#1656).
- **Spread.** Each house is patron of two questlines before any house gets more, and each archetype is capped at
  four. A world with few houses fills its quota of 24 in further rounds of two per house.
- **Variety** (#1729). A questline has a tenor (the question it puts, which picks the roads that open) and a mood (how
  it is told), both from its facts. `Variety` picks the telling least like what the plan and the memory hold, and a
  storyline (an order line or a figure's arc) leads with a tenor no other does and moves from one mood to another.
  Guards and tables: docs/quest-script.md § Variety. In play: [#1732](https://github.com/cybersicilian/exilecraft/issues/1732).
- **The test.** `StoryDirectorTest` prints seed 2027: 17 questlines, none turned down, read and planned in well
  under a second. Seeds 7, 11, 2027, 3 and 42 give 16 to 24 questlines each, and ten archetypes fire across them
  (Investigation among them). The same seed gives the same questlines.
- **What the history taught it.** Reeve houses die out fast (#1562). Some seeds end with 10 to 16 living houses, most
  raised late, so few unsettled wrongs join two living houses. Before the site ledger landed, seed 7 had 125 such
  wrongs and none between living houses. So the director also reads what outlives houses: towns in need, heirlooms,
  new lords, and the grown children of the war dead. Longer-lived houses (#1562) feed the feud hooks unchanged.
  Tombs, battlefields, vaults, ruins and lairs are now hooks too (§ Places in the story).

**In play ([#1660](https://github.com/cybersicilian/exilecraft/issues/1660), Legends `story/`; not compiled or booted).**
`RealmStory` keeps the ledger live (the records, this world's lands and towns, and every event of the history, read
back from the simulation a page at a time when a world opens). After each season `Undertakings` plans for the
characters awake (`Director.planFor`, each with their ties and what they have been told), runs `SeasonPass.run` with
the parties counted by the realm each stands in, and saves the result in `StoryData` (the open questlines, each
`StoryRun`, the pass's memory, and a sheet per character: ties, renown, what they were told, titles, standing). A
questline is offered three ways: a town's talk tells its hook once and pins the patron's court; the notice board
shows a card for each the town has word of; and the patron, standing at their court, asks. Taking it shares it with
the party awake, and a member who wakes later joins. Once a second the open objectives are tested: a place reached
or read, a figure spoken to, found or killed, an heirloom in hand, a paper or a blood price handed over, a charge
walked to a town, a night's watch kept. When a step's choice or the endings open, a letter from the patron lists the
roads, one line each; picking one sets its objectives. An ending's deeds go to the simulation
(`WorldDeeds`, [#3135](https://github.com/cybersicilian/exilecraft/issues/3135)) and into each member's ties and
renown ([#1716](https://github.com/cybersicilian/exilecraft/issues/1716)), and its rewards are paid. The Journal is
the Ledger's Diary: a dated line for each thing that happened and a line for each objective still open; the atlas
pins each open objective's place, and the quest tracker lists them. The ledger's figures stand at their courts as
walkers in a noble's or a courtier's clothes (`StoryFigures`), this session's only.

### Places in the story

**Built (#1680, `story` `SiteLeads`).** The director reads the site ledger (lore-generation § sites, #1633) and the
beasts (#1682), so a questline stands somewhere the history made.

- **Leads pinned to places.** A lead whose fact happened at a storied site gets a `SITE` role: the field a parent fell
  on, the ruin or field an heirloom was lost in. A recovery with no such site goes to the tomb of the heirloom's
  maker. Storied sites are ruins (fallen seats and hamlets), battlefields, tombs, watchtowers, vaults, shrines, camps
  and lairs. Standing towns, mines, order houses, roads and bridges are not, since every land's news happens in a
  town. A pinned lead weighs 5 more.
- **The reversal goes there.** Vengeance and Exile and Return reach the site. Betrayal, Inheritance, Curse and
  Investigation read there, and a recovery reads the site on the way to its prize. Any other questline whose
  objectives miss the site reaches it in its complication.
- **Ruins are board jobs.** A town razed or ravaged within memory (30 years) is a Board lead for the nearest town
  with a living lord (fewest hops, then lowest id), which took its survivors. The job is to reach the ruin, then
  either see relief to the town or petition the lord's liege to remit its tithe. The sacker's ruler, when of another
  house, is the target.
- **Bounties** (a new archetype). A living beast that raided a house whose ruler lives is that house's bounty. It is
  for the town the beast fell on, or the house's seat when that town is gone, and the kin it killed are the fallen.
  The endings are to slay it in its lair (deed `BEAST_SLAIN`, a Champion's title and coin), to see relief to the town
  (Reeve), or to petition for the tithe to be remitted. Its shapes are Vengeance and Restoration.
- **Refs and checks.** The refs are `Ref.SiteRef` and `Ref.BeastRef`, in the roles `SITE` and `BEAST`. Reach and Read
  take a site as a place; Slay and Find take a living beast. Every site and beast a questline names must be in the
  ledger. A bounty closes when its beast dies by another hand (`Adapt`, `story.closed.beast_slain`).
- **The test.** `StorySitesTest` runs seeds 1 to 3 of the featured fixture (40 lands with caves, fords, marsh and a
  crater, 300 years). Each lead at a tomb, battlefield, vault, lair or ruin builds, passes `Checks` and goes to its
  place, and the director plans with places and turns none down. Villages sacked by another people burn and their land
  is settled again ([#1700](https://github.com/cybersicilian/exilecraft/issues/1700)), so a real history's ruin within memory
  gives the ruin's board job.

## Deeds: the loop back into the world

The world turn already reads what the game did: `WorldView` carries sieges fought on-screen, shocks and player orders.
It gains one more list, **deeds**: typed records of what players did in undertakings (killed or spared a figure,
returned or kept an artifact, carried a treaty, backed a claimant, exposed a betrayer, lifted a curse). The realm
rules read deeds as they read orders: a slain heir is a `PersonDied`, a returned heirloom an `ArtifactMoved`, a backed
claim gains strength. So players' choices become history, the Chronicle tells it with them in it, and next season's
hooks read it.

**Built ([#1662](https://github.com/cybersicilian/exilecraft/issues/1662); rules, not compiled or booted).**
`realm.world.PlayerDeed` (`SLAIN`, `RETURNED`, `KEPT`, `LAID`, `BACKED`) is `WorldView.deeds`, sparse, so old
records read as before. `realm.step.PlayerDeeds` reads them first thing in `VITALS`: a slain figure dies by the sword
(`Death.WAR`) and their titles pass in `SUCCESSION`, so a slain heir is passed over; an heirloom moves; a backed claim
gains a degree, up to 3. `story.WorldDeeds` turns an ending's or a reply's `Deed`s into them. Tests: `RealmDeedsTest`,
`StorySeasonTest`. Still to do: the Rust sim core reads them too (the live turn runs there, #1442), and Legends sends
the deeds players land with the season's report.

## Fleshing out the world

After the history, before the first player arrives, and then ahead of the players:

- **Figures** get an inner life in closed fields (want, wound, fear, secret, voice, two habits), each picked by Jev
  from a list against the figure's facts, plus one written sentence. Talk, rumours and the Archive read them.
- **Sites** get their story: who built them, how they fell, who died there. Some get a last journal page, written
  from the ledger.
- **Minor figures** the stories need (a survivor of a sack, the witness to a betrayal) are added by the director as
  story facts, named by Peoples and tied to real events. They live in the story ledger; the realm rules see them only
  through deeds.
- **Artifacts** get the epithet polish R9 already plans, by the same path.

All of it is **story facts**: typed, citing the realm events they rest on, marked as from the director or the
writer, and saved with the world.

**Built ([#1658](https://github.com/cybersicilian/exilecraft/issues/1658), `story.facts`; in play, not yet seen in a
world).** `Fleshing.run` makes four kinds of `StoryFact`, each citing the events it rests on and carrying one `Said`
sentence. `InnerLife` is for every living title-holder or epithet-bearer: want, wound, fear, secret, voice and two
habits from `Inner`'s closed lists. `FigureFacts` offers only what the figure's events make true (a parent slain, a grudge
the house holds, a claim on their seat, a plot they hatched and nobody found, an heirloom their house lost), deeds
before leanings of character. `Picks` picks one question per figure: seeded, or Jev (`Picks.judged`, capped, with the
seeded pick standing for anything Jev leaves out or answers off the list). `SiteStory` gives who raised a place, how
it fell and up to three of its dead, with a last page from the latest to die there by more than age. `MinorFigure` is a
survivor of a place's last sack or raid, or the witness to a figure's murdered kin or a betrayal, named by Peoples.
`ArtifactEpithet` is the deed of an heirloom's life R9's epithet is drawn from (`Heirlooms.generate` with that one
deed). A `Said` keeps every name, date and epithet as a slot the ledger fills (`LedgerNames`). `Wording.problems`
turns down any sentence with a slot it wasn't given, a capitalised word mid-sentence (a name of its own) or a digit,
and templates pass the same check. `Fleshing.Writer` is the writer's slot (#1656): a sentence that fails the check is
rejected and the template stands. `FactText` gives how the Chronicle, rumours and talk read each fact. `StoryFactsTest`
runs three 300-year histories: 49 inner lives, 724 site stories (115 last pages), 172 minor figures and 362 heirloom
epithets. Every fact cites events in the history, every slot resolves, the same seed gives the same facts, which survive
a save, an invented name or number is turned down, and Jev's picks stay in the list.

In play (Exile Legends `RealmLore`), right after the history is made, the facts are made off the server thread. They
go into the Chronicle as `story.*` entries at their places, dated by the latest event they cite: the Chronicle book
shows them, and the Archive (#1428) will browse them. They are also kept in `LoreData`. When asked for news with none
fresh, a townsperson tells a story rumour of a place near, or what folk say of the lord of their land (by turns). A
world made before this has no story facts: the history's events are not kept after it is told.

## Narrative events each season

After each world turn (R4), the director reads the season's events and the open questlines, and moves the story on:

1. **Close** what the world settled (the claimant died, the war ended).
2. **Open** hooks from the season's events, ranked by Jev's score of how much each matters to the players near it
   (distance, ties, standing, the act they are in).
3. **Develop**, within a **storyteller budget** (defaults: at most two new questlines per realm a season and one per
   party nearby, and a quiet season after a loud one). Developments are typed: a courier's letter, a visitor at the
   gate (an exiled heir asking shelter), a rival's move against something a player holds, a beat of a figure's arc.
   Each one acts only through systems that already exist (talk, the board, raids and invasions, R4's events).
4. **Write** the season's rumours, letters and journal lines.

**Built ([#1662](https://github.com/cybersicilian/exilecraft/issues/1662); rules, not compiled or booted).** `story`
`SeasonPass.run` closes through `Director.adapt`, then opens from the director's ranked plan: at most two a realm a
season and one for each party near it (a realm no party is near opens none), and a realm whose last season opened a
loud one (vengeance, war, unrest, succession, a beast's bounty; an order line by its crisis) opens only quiet ones.
Pure: the same snapshot gives the same pass. Writing (step 4) is Legends' when it runs the pass in play.

## Emergent stories: relationships, events, questlines

Ian, 2026-12-01: "I want stories, quests like Skyrim. I want emergent stories and events like CK3 and Skyrim too."
CK3 is an influence, not a template: he thinks "in terms of events, questlines, relationships". And: "Stories should
also adapt to characters dying etc., questlines made impossible."

Three layers, each feeding the next. **Relationships** say who cares about whom and why. They make **events**: small
happenings with one choice. Events left open grow into **questlines** (§ What a questline is). What players do in
them changes the relationships. All of it stands on the ledger and acts only through systems that exist.

### Relationships

| Between | Kept by | Kinds |
| --- | --- | --- |
| Townsfolk | Legends `Tie` (built) | friend, rival, couple, mentor, apprentice |
| Houses | realm grudges, pacts and marriages (built) | grudge, pact, kin |
| A player and a person | **new**: Legends ties with a player's end, keyed by `Characters.id` | friend, rival, couple (Legends family's marriage), mentor, apprentice, sworn (in a figure's service), nemesis (a rival wronged twice) |
| A player and a house or faction | standing and titles (built, R8) | |

A player's ties form from deeds, as townsfolk ties form from days together: carrying a figure's petition makes a
friend; slaying their kin, exposing them or taking their title makes a rival. Each tie remembers the deed that made
it, and its other end acts on it every season.

**A trade taught** ([#3456](https://github.com/cybersicilian/exilecraft/issues/3456), `story.Tutelage`, Legends `StoryFigures.lesson`; not compiled or booted). A figure
knows one craft, their first leaning's (greedy: trade, pious: warding, crafty: alchemy...), two levels for every
year past fourteen up to 80. Stooping to a figure at their court who asks nothing asks for a lesson: whoever is five
levels the better teaches, the figure for a town lesson's price (paid to the treasury of the town at their court),
the character for nothing, once a day. The first lesson between two with no tie makes the figure the character's
mentor, or their apprentice; the Ledger notes it and the figure greets them so. A rival teaches nothing.

Townsfolk pass word of a character's deeds to their kin and friends, who warm or cool by a share and say what they
heard (built 2026-12-02, [townsfolk-and-merchants.md](townsfolk-and-merchants.md) § Word gets around). The rest of the
townsfolk work (age, wants, gatherings) is [plans/npc-deepening.md](plans/npc-deepening.md).

**Epithets** (Ian's card): deeds earn a player one epithet the world uses ("the Kinslayer", "the Merciful",
"Oathbreaker"), tagged with the realm's traits (`TraitTag`: cruel, just, generous...). Figures read it as they read
each other's traits: a just reeve cools to a cruel player, a crafty one warms. Talk and rumours say it. A weightier
deed replaces it.

**Built ([#1696](https://github.com/cybersicilian/exilecraft/issues/1696), `story`; pure rules, play not wired).**
`Bonds.after` reads a player's ties off the ending they chose, which already says whose standing it moves. Standing
gained with a house warms its ruler; standing lost cools them. A house's title above friend, other than a town's reeve,
swears the player to its ruler. A figure slain cools their successor, and leaves no new tie to the slain. Each figure
takes the ending's strongest effect once. Warmth makes a friend, reconciles a rival and cools a nemesis to a rival; coldness
makes a rival, turns a friend into one, and a rival wronged again into a nemesis. Wronging a figure the player is sworn
to is a deed of its own (`OATH_BROKEN`). A `Bond` is one per pair and remembers the questline, ending and turn that made
it; a deed that only confirms it leaves it as it was. Couple, mentor and apprentice come from Legends and deeds leave
them be until they wrong one. A `Renown` tallies a player's deeds and holds the heaviest `Epithet` the tally has met
(`Epithet.defaults()`, eleven names); a lighter or equal one never replaces it. An epithet carries `TraitTag`s, and
`regard` reads it by `TraitTag.affinity`, the same sum the realm's `Opinion` uses between figures. `Director.planFor`
plans for one player: a lead with their ties in the cast weighs `tieWeight` (30) more for a friend asking or fallen, or
a rival to act against, and a third of it for any other tie; an open witness becomes a third house's ruler they
know, a friend first. With no ties it plans as `plan` does. Over one 300-year history, six ties made of friends and rivals
among the leads the plain plan passed over raise questlines with one of them asking or opposed from 9 to 11; over
another, each of 20 rulers, as a friend, is the witness in every open investigation outside their house. Play keeps
the ties and names the epithet in
[#1716](https://github.com/cybersicilian/exilecraft/issues/1716).

**In play ([#1716](https://github.com/cybersicilian/exilecraft/issues/1716), with #1660's story ledger; not compiled or booted).**
Each character's ties and renown are on their sheet in the story ledger, keyed by `Characters.id`. When an ending
lands, `Bonds.after` and `Renown.after` run for every member, and the deeds the ties made of it (an oath broken) go
on to the simulation with the ending's own. An event's reply, a road scene's choice and a figure killed outside any
questline are tallied the same way. The epithet table is data (`data/exile_legends/legends/epithets/*.json`, an
`Epithet.Rule` each; the rules' own table when there is no file). A name earned is written in the Diary and the
Chronicle; a figure greets a named character by how their own traits take to the name (`Epithet.regard`), a tied
one by the tie, and townsfolk say the name once a day. A character seated in a house of the ledger holds the couple
tie with whom they wed there. The season's pass plans for each character awake with `Director.planFor`. Not built:
mentor and apprentice ties from a trade taught (nothing in play teaches a ledger figure a trade).

### Events

An event is typed, cites the facts it rests on, and offers one choice by a verb the pack has.

| From | Events | The choice |
| --- | --- | --- |
| A rival | slander (standing falls where it is heard), a bid against your title, blades on the road, poison at a feast, a knife in the night | heed the warning: guard, confront, expose, flee, pay |
| A friend | a warning, a gift, an ask, an invitation | go, send, decline |
| A death | a will read (an heirloom, coin or a place left to you), a funeral, an orphan's plea, a widow's claim | attend, take, refuse, take in |
| A secret found | leverage over a figure | spend it once (back a claim, remit a tithe, free a prisoner, hand over an heirloom), or expose it |
| Townsfolk ties | a quarrel that grows, a courtship, an apprentice's ambition, a sickness, a haunting (Legends' shades) | mediate, take a side, cure, lay to rest |
| The road (Skyrim's world encounters) | a courier for you, a funeral procession of the season's dead, a raided caravan (R3), a prisoner under guard or a fugitive (R10), a duel between rival houses' men, exiles at a camp, pilgrims to a shrine, a beast's track to its lair | each its own verb |
| A gathering | the calendar's feasts ([#1641](https://github.com/cybersicilian/exilecraft/issues/1641)), court days (R8), weddings and funerals seat figures in one place: plots ripen there, rivals meet, matches are made | attend |
| The player's deeds (Skyrim's Story Manager) | a killing brings the kin's weregild demand or their blades; a famous deed a song, a challenger or a liege's summons; a crime seen the fence (R10) | answer |

**Plots** (R1b's verb, *scheme*). Figures plot over seasons: murder, usurp, sway, slander, steal an heirloom. Traits
and grudges start them (the crafty plot; the ambitious with a claim usurp; the cruel with a hot grudge murder). A plot
moves on each world turn, can be found (a rumour, a letter taken, a confession in talk), and ends through events the
realm already has (`PersonDied` by murder, `Usurped`, `ArtifactMoved`). Found, it is a hook: foil, warn, join or
expose. Investigation gets its source here.

**Plots on players** (Ian's card: anything, fairly warned). A figure with a grudge against a player may slander them,
challenge them, send blades, poison them at a feast or come with a knife in the night. **A sign always comes first**
that the player can read and act on: a friend's warning letter, a rumour, a stranger watching the house, a taster
taken ill. No sign, no strike. Every strike can be met (a guard posted, a bed left empty, an antidote brewed), so it
is fair as the player sees it.

**Built ([#1697](https://github.com/cybersicilian/exilecraft/issues/1697)).** The realm's `PLOTS` step (realms.md
R1b) runs right after the season's deaths, so a murdered lord's titles pass the same season and the lord lies in the
house tomb. A ruler with a motive the ledger holds and traits that lean to it hatches a murder (for a hot grudge, or
for a claim on another's title when the claimant is cruel or crafty as well as ambitious; a claim alone makes a
usurper, [#1702](https://github.com/cybersicilian/exilecraft/issues/1702)) or a theft (of an heirloom their house's
forebear made). Each season the plot may be found
(talk, a taken letter, a confession); ripe, it strikes as `PersonDied` (murder) or `ArtifactMoved` (stolen), or the
plotter is caught. A wronged house swears a grudge on the plotter's. A plot that struck unseen stays a secret while
its plotter lives. On a player's house a plot signs a season ahead and the realm never strikes; play stages it.
Five seeded 300-year histories hatch 109 plots: 71 found, 54 struck (34 murders, 20 thefts), 34 abandoned when the
plotter died first; wars stay within a few percent of a plot-free run's. Ten years of hot grudges on a player's house
give 14 plots, and each of the 13 strikes had a sign at least a season earlier. In `story`, `Intrigues` opens Investigations from murder plots afoot
(`PLOT_AFOOT`), struck unseen (`MURDER_UNSOLVED`) or found within memory short of catching the plotter
(`PLOT_FOUND`). A third house's ruler is the witness, an ally of the plotter's first. `Director.adapt` closes the
first two once the plot comes to light. `StoryIntriguesTest` checks each road on plots laid by hand. Defaults: 5‰ a season per point of lean to hatch, 4% a season to be found,
70% to succeed, and at most one plot in the making per eight lands.

**How events reach the player** (Ian's card): **letters they answer**. `Words.letter` brings a sealed letter whose
page ends in two or three replies, and picking one is the choice. Or a visitor at the gate, a scene on the road, a
talk option. The Journal spread records each. No event window.

**The storyteller.** Beside the season's questline budget, each player gets an event budget (defaults: one event a day
near them at most, a quiet day after a loud one, and one plot a season per rival). Events carry a tone and ask the
town's tension before they come (§ The pace).

**Built, the rules ([#1698](https://github.com/cybersicilian/exilecraft/issues/1698), `story`; tested, play not wired).**
`Happenings.find` reads a player's `Circle` (ledger, ties, titles, home, name, deeds, townsfolk's `Word`s, the
calendar's `Gathering`s) and offers the season's events; `Checks` passes each first. Twenty-five kinds, each citing
`Fact`s that are there, with two or three replies that each `Does` something different:

| From | Kinds |
| --- | --- |
| A rival (`Rivalries`) | slander, a bid against a title, a challenge, a sign, a strike |
| A friend (`Happenings`) | a gift, an ask (the strongest lead the ledger holds with them as patron; going opens it) |
| A death (`Passings`) | a will, a funeral, an orphan's plea, a widow's claim |
| A secret (`Echoes`) | leverage: a proof buried is spent once (remit, back a claim, take an heirloom) or shown after all |
| Townsfolk (Legends sends them) | a quarrel, a courtship, an ambition, a sickness, a haunting, a parting (#1720's letter) |
| A gathering | a feast, a court day, a wedding |
| The player's deeds (`Echoes`) | weregild, a song, a challenger, a lord's summons, the fence |

- **The budget.** `Storyteller.day` brings the heaviest that may come: one a day, a quiet day after trouble or a
  threat, one move a season per rival, the town's tension by tone, a kindness first while a place is hurt. A rival
  never makes the same move twice in a year.
- **Signs and strikes.** The just and the pious only challenge. The cruel, and any nemesis who is neither, scheme: the
  sign is told, and the strike comes the next season or later, never held by a rest, never without its sign. Proof
  shown to a judge, coin, or facing the plotter ends the scheme; a guard or an empty bed makes ready. The realm's own
  plots on a player's house (#1697) come the same way. A strike is a scene with two ways to meet it (poison: an
  antidote, or leave the cup).
- **Letters.** `Letter.of` is the page: who writes, title and body keys, and a line per reply with its price (wrongs a
  house, slights a townsperson, costs weregild or relief or a levy, risks someone's blades), worked out from the
  reply's own terms so it cannot hide one. A reply without a road lands when picked; one with a road when it is walked
  (`land`). It lands as an ending does: deeds, standing, `Bonds.after`. Eight days unanswered, silence is the last
  reply, which takes no road. After a world turn `Storyteller.season` drops replies whose people have died.
- **Memories.** `Happening.folk` are the townsfolk it touched, and `Does.kind` says whether they remember it kindly.

`StoryEventsTest` lives 24 seasons over five seeded histories: 5.2 events a season in a busy town; 41 strikes, each
with its sign a season before. Not yet: freeing a prisoner with leverage (R10's prisoners are not in the ledger).
The budget is `Storyteller.day`'s, kept in the `Diary` (one a day, quiet after loud, one plot a season per rival);
the separate `EventBudget` was removed (#1698). Exile Core's `Words.letter` takes `Words.Reply`s: the body, then a
last page of two or three underlined replies, each running its command as the reader, so picking one is the answer.
Not yet: Legends firing events in play (a saved `Diary` per player, the day's event, an answer command landing the
reply's deeds), which needs #1660's saved story ledger.

**In play ([#1698](https://github.com/cybersicilian/exilecraft/issues/1698), Legends `story/StoryEvents`; not compiled or booted).**
Each character's `Diary` is saved on their sheet in the story ledger. Every ten seconds, for each character awake,
`Storyteller.lapsed` closes what was not answered by its day, and if nothing has come today `Happenings.find` and
`Storyteller.day` pick the day's event, asking the tension of the town they stand in (`TownPace`). Someone brings
it (a courier, or a visitor for a thing brought in person), and it is a sealed letter: the body, then a line for
each reply with its price beside it. Clicking a line runs `/legends answer`. A reply with nothing to go and do lands
at once (deeds to the simulation and the tally, ties, terms, and a memory on each townsperson it touched); a reply
with a road becomes a small undertaking of the reader's own, tracked as any other, and lands when the road is done
or closes after two seasons. The town's own doings (couples, quarrels, rivals, mentors) reach the storyteller from
the Chronicle entries Legends' folk already write. After each season `Storyteller.season` drops the replies the
dead can no longer take. Gatherings: the season's weddings, and a court day each season of the house whose realm
the town lies in, and the calendar's next feast when it is two days off or nearer, kept by that same house. A
strike answered with steel brings three of the land's raiders at the reader where they stand.

**More hooks ([#3456](https://github.com/cybersicilian/exilecraft/issues/3456), Legends `story/`; not compiled or booted).** Word of an open questline also reaches a
character (`Undertakings.tell`: told once, the patron's court pinned, a line in the Journal): from a lore book that
tells a storied place's account, wherever it is read (Core `LoreBooks.onSiteRead`); at a feast attended, the host
house's matter; after a strike met with steel or a guard, the matter held against the plotter; and a townsperson
thanked for an errand adds the town's word of one (Commons `TownErrands.word`). An ending that pays no coin,
heirloom or place gives each member awake a treatise of the questline's acts that they have not read.

**Road scenes in play ([#1699](https://github.com/cybersicilian/exilecraft/issues/1699), Legends `story/RoadScenes`; not compiled or
booted).** Once a day a character walking a road between two towns (within ten blocks of a link's route) meets the
next scene of `Scenes.find` that lies in the land they walk and that they have not met. Its people stand on the
road thirty-six blocks ahead, in the direction the walker faces, and hail them at fourteen. Speaking to one is the
scene's choice; a duel is also sided with by striking one of its men down; walking on declines. The choice lands
its deed where it has one, pins the place pilgrims or a beast's track lead to, or leaves a house's regard, and is
written in the Diary and the Chronicle. The people walk off and are gone once the walker is well past. The courier
with a letter is the bearer the day's event sends. Scenes are met on roads only, not yet near sites off the road.

### Questlines from events

An event left open, or answered in a way that opens a road, becomes a questline through the director's archetypes. A
plot found is an Investigation; a will with a disputed heirloom, an Inheritance; a rival's blades, a Vengeance (theirs
on you, or yours on them); a quarrel that turns deadly, a figure arc. The director prefers a player's own friends and
rivals for roles, so stories happen to people they know.

### When the cast dies: stories adapt

Nobody is essential. Anyone can die (of age, in a raid, by a plot, at a player's hand) and any war can end. A
questline never breaks and never sits impossible in the Journal. `Director.adapt` reads the world as it is now and
does one of three things: it lets the questline **stand**, **recasts** it, or **closes** it with an epilogue line.

| What changed | What the questline does |
| --- | --- |
| A person in a role dies (patron, liege, holder, claimant, foe) | The role passes to whoever carries it now: the house's ruler, else their eldest living child, else their spouse, else the house's eldest. The letter says so ("my mother asked you; I ask it in her name"). A grudge passes to the heir, as the realm's grudges do |
| The successor already plays another part | The world settled it (the claimant inherited, the heirloom came home): it closes |
| The figure an arc is about dies | The arc ends with them: it closes |
| A witness dies | What needed them drops; the rest stands if it still passes the checks |
| An heirloom changes hands | Its rival is now the new holder's ruler; if it came home to the patron's house, it closes |
| The war ends, or the patron's house dies out | It closes |
| Too few roads remain | After adapting, a questline must still pass `Checks` (two endings by different verbs, every ref in the ledger). If it can't, it closes |

A closed questline leaves its reason (a typed epilogue key) for the Journal. Deaths arrive two ways: each world turn's
`PersonDied`, and deaths in play at once. A death the adaptation cannot absorb is still a new hook, and the next
seasonal pass may open a questline from it. When a player kills a patron, the questline closes on that deed and the
kin take it as a wrong done to them (a hook against the player, § Relationships).

**Built (#1695, `story` `Adapt`).** `Director.adapt(open, now)` returns an `Adapted` per questline: `STANDS`,
`RECAST` (each `Recast` names the role, the dead and the successor; `dropped` names the roads that needed the dead) or
`CLOSED` with a `Closure` whose key (`story.closed.*`) is the Journal's epilogue. `StoryAdaptTest` plans at year 300
and runs the realm 15 more years over seeds 7, 11, 2027, 3 and 42: 23 questlines stand, 39 are recast (patrons,
holders and rivals passed to heirs; an heirloom's rival following it to its new house), and 30 close (14 because the
patron's line ended, 6 settled, 5 with their war, 2 with their figure, 2 with too few roads left, 1 with its heirloom
home). Killing each planned patron outright passes the ask to kin 65 times and never leaves a questline standing.
Houses dying young ([#1562](https://github.com/cybersicilian/exilecraft/issues/1562)) drive most closures.

## At world creation

1. The world plan and the history run as now (lore-generation § At world creation), and the ledger freezes.
2. **The director plans** every hook, cast, questline skeleton and the saga. It is pure and seeded, takes a second or
   two, and calls no AI.
3. **The writer writes ahead of the players**, off-thread: first the home region's figures and sites and the saga's
   opening, then outward by distance and act. Until a piece is written, its template shows.
4. **Write-ahead** from then on: when a player hears a rumour or enters a region, its questlines are written before
   they arrive.

The same seed gives the same skeletons. Only the words differ between a world made with the writer and one without.

## Server API keys

**Esc → API Keys** is available to the local world owner even with cheats off, and to explicitly listed
OPs on encrypted connections. LAN command permission alone grants no access. Only give credentials
to a trusted server. A remote OP can replace or remove a key but cannot retrieve its value.
Use **Test** with a masked draft or a blank field to check the effective key. All three checks use
authenticated HTTPS model metadata reads with no redirects. No generation, world data or gameplay
budget is involved. Model access alone does not establish generation quota or write permission.

Confirm **Save** for Jev or **Save+use** for a writer. **Use** selects an existing writer key.
Changes affect new requests immediately and share the same counters. In-flight work can finish
or fall back to templates when a provider is switched. Previously saved text is unchanged.
**Clear** removes only a saved override. Environment defaults are `TYPESAFE_API_KEY`,
`OPENAI_API_KEY` and `ANTHROPIC_API_KEY`. Custom Jev endpoints require the environment key.
The optional Exile Writer jar retains automatic Claude startup. Explicit writer selection opts
a host in even without that jar. Both paths honor `[ai] enabled` and require Jev for fact checks.

The server stores plaintext overrides in its game directory under `.exile-keys/` with owner-only
permissions on POSIX. Protect the host directory and backups, including with private ACLs on Windows.
The world contains only a random `exile-key-id` marker. Moving a save to a different path, copying
it or starting a fresh world requires setting its overrides again. No secret is in a synced config.
Ship matching Core and Writer versions when upgrading hosts that have the optional jar.

OpenAI uses `[ai] openai_model` (default `gpt-5-mini`), the Responses API with `store: false`,
and the same strict piece schema and claim checks as Claude. Background drafts are serialized
per submission at standard Responses pricing. Claude uses `writer_model` and `writer_effort`.
Both adapters send the writing brief, facts and world bible to the selected service on generation.

## Cost and budgets

| | Jev | Writer (Claude Opus 5.5) |
| --- | --- | --- |
| Key | Saved Jev key or `TYPESAFE_API_KEY` | Saved Claude key or `ANTHROPIC_API_KEY` |
| Calls | All of a piece's claim checks in one request (parallel questions) | One call per questline, per batch of figures or per batch of sites, with structured outputs (`output_config.format`) |
| Savings | Output tokens are free; answers cached | The world bible (peoples, realms, saga, style guide) as a cached prompt prefix; non-urgent catch-up through the Batch API at half price |
| Budget | Its own story budget, beside the room judge's 50 calls a day | Per-day and per-world caps in `exile_core-server.toml` `[ai]`; past them, templates |
| Rough cost | Cents a day | About $25-40 per world over a long campaign (some 400 calls), most of it the first acts' write-ahead |

**Transport: the JDK's own HTTP client, no SDK** (Ian, 2026-12-14, #1656: "plain java.net.http with no new
dependency", overruling the SDK jar-in-jar). `ai/ClaudeWire` (rules) writes one Messages API request as JSON with the
rules library's own `Json` and reads the reply back to a `Piece`; `ai/ClaudeHttpWriter` (rules) sends it with
`java.net.http`: `x-api-key` from the host key supplier at each call, `anthropic-version: 2026-10-21`, redirects
never followed, so the key goes to `api.anthropic.com` and nowhere else. The request is the one the SDK adapter sent:
the rules and bible as system blocks with one cache breakpoint, the sheet and brief as the user turn, adaptive
thinking, `writer_effort`, 16,000 max tokens, the answer held to a JSON schema (`output_config.format`). It runs on
the HTTP client's threads. `timeout_ms` bounds the whole call; a rate limit, an overloaded or failing server or a
dropped connection is tried again twice at most inside that time. No key, a timeout, an HTTP error, a refusal, a
cut-off answer or one that is not the schema's JSON is an empty answer, and the template stands. The log gets one line
a call (token counts, or a status code and the API's error type); never text, a body or the key. Tested without a
network: `ClaudeWireTest` (request and reply as text) and `ClaudeHttpWriterTest` (a stub of the API on localhost).

**First region’s writing** ([#3463](https://github.com/cybersicilian/exilecraft/issues/3463)). After the judge and
host writer start, `RealmLore` plans the facts once. `WrittenFacts` submits only the sentences readers see. `Scribe`
reuses cached answers and budgets each distinct first draft separately. With both services available, `ClaudeBatches`
submits the remaining drafts in one [Message Batch](https://platform.claude.com/docs/en/build-with-claude/batch-processing).
It checks progress once a minute off the game thread for up to 24 hours and joins replies by request hash. It never
replays a failed submission. Accepted text still has to pass the claim and wording checks. A rewrite uses the ordinary
Messages path and its own budget. A failed progress or results read gets up to two retries for transport errors,
408, 429 or 5xx responses. The host leaves figure dialogue available from the planned story during the wait.

**Catching up on a save.** On the next writing pass, unchanged open questlines loaded without an active run can
share one batch. New hooks and active runs use the immediate writer. An outstanding draft keeps its original
template visible. The server checks the current questline and its template before accepting a late answer.
A submitted draft reserves its template in the answer store. Once saved, that reservation prevents a second
submission after restart, even if the provider never returns text. A passing result replaces the reservation.
Drafts denied by the budget stay eligible. The save keeps the UTC day and its usage alongside the world count.
Older saves retain their world count and start with no recorded daily usage.

The save holds the original planned story while the batch is pending. If the server restarts before the result lands,
it records the templates once and abandons the local wait. Stopping the host does not cancel work already accepted
by the provider. Missing or malformed replies leave the affected sentences in their template wording.

**Host only** (#3465). Only the machine running the world calls the API. **Exile Writer**
(`mods/exile-writer`, `exile_writer`) enables automatic startup from the Claude environment
key through `AiSetup.installWriter`. Without it, a host must select a writer in API Keys.
The .mrpack carries it in `server-overrides` (dedicated servers), and a player who hosts over e4mc installs
it with `EXILE_HOST=1 pack/tools/install-instance.sh`; every other player's install leaves it out. It adds no
registries or network channels, so clients without it join a host that has it.

**The SDK is gone** (2026-12-15, the same call): `exile_writer.jar` no longer carries `anthropic-java` (about 60 MB,
jar-in-jar) or the earlier `ClaudeWriter` on it, and its build asks Maven Central for nothing. The jar is a few
kilobytes and stays the switch for automatic startup.

**The world bible (built, [#3464](https://github.com/cybersicilian/exilecraft/issues/3464); not compiled in the mods
or booted).** `ai/WorldBible` (rules) renders a world's standing facts from its ledger: a header saying it is
background (a piece still names only what its sheet lists, so `FactCheck` holds the same line), the house voice, the
peoples (succession, titles, marriages, enmities), the independent realms (holder, lands), the lands by ring, the
living houses and the saga's beats in the Chronicle's words. Every section is sorted and capped (48 lines; 20,000
characters at most, cut at a line), so the same ledger gives the same bytes. Legends (`RealmBible`) builds it off the
server thread when a world's history is made, before the first written sentence, or at the first whole season in a
world made earlier, and Exile Core keeps it once in `exile_core_ai.dat` (`AiSetup.bibleKeeper`); a kept bible is never
replaced, so the cache stays warm for the world's life. `ClaudeHttpWriter` sends the rules and then the bible as system
blocks, the breakpoint on the bible: the rules alone (about 300 tokens) are under Claude Opus 5.5's 512-token cache
minimum, the two together are about 1,100 on a 50-year test world. The bible is not in `Requests.hash`: an answer
written against an earlier bible stays (rule 5).

## Checks

- **Same seed, same skeletons**: the director runs twice on one ledger, and the results match.
- **Every role is cast from the ledger**; every questline has two or more endings by different verbs; no reward is XP
  or emeralds.
- **The fact check bites**: a fake writer that invents a name, a date or an event is turned down, and the template
  shows.
- **An offline world**: no keys, a full set of questlines in template text, nothing in the log.
- **In game**: hear a rumour and follow it. The site, the figure's talk, the Journal and the Chronicle tell one
  story, and the deed is in the next season's Chronicle.

## Reuse

- `libs/exile-rules` `story`: the director, archetypes, arc shapes, casting and the questline model, over any typed
  event ledger. It knows nothing of Minecraft or of any model.
- `libs/exile-rules` `ai`: the `Writer` contract (fact sheet in; text and claims out), the fact check, request hashing
  and budgets. Provider-neutral, beside `JudgeService`.
- Exile Core `ai/`: `ExileServices.ai()`, the installed Exile AI (judge, writer, budgets, answer store), set up the
  way `JevSetup` is. Claude is one adapter behind the contract.
- Exile Legends: the story ledger in saved data, hooks from its events, objectives, talk, rumours, the Journal and
  atlas pins.

## What we don't take

- AI inside the simulation or the tick, or a call per line of talk. Talk reads written pools.
- Followers in the field (Ian's Recruits call: no warband in the field).
- Voiced lines, or images from a model in game (art stays build-time, as R9 has it).
- A quest log menu, quest markers on the HUD, or icons over quest-givers' heads.
- Content from Skyrim, Dwarf Fortress or RimWorld: names, races, places, plots, storytellers.
- A storyteller to pick, or one that makes storms, plagues or beasts (Ian's cards): it times people's doings only.
- RimWorld's incidents from nowhere (drop pods, psychic drones, a wanderer who simply joins), its colonist
  micromanagement, or moods and breaks for players' own characters.

## Phases

Riskiest first: whether the history gives enough hooks for good questlines is proven in pure code before any model is
wired in.

1. **The director** (`libs/exile-rules` `story`): hooks, casting, archetypes, arc shapes, objectives, endings as
   deeds, template text keys. Done when a seeded 300-year history yields a dozen varied questlines that a test prints,
   every role resolves in the ledger, every questline has two endings by different verbs, and the same seed gives
   the same questlines. [#1655](https://github.com/cybersicilian/exilecraft/issues/1655), landed 2026-12-01
   (§ What a questline is, Built).
2. **The Exile AI service**: the `Writer` contract and fact check (`libs/exile-rules` `ai`), the Claude adapter and
   `ExileServices.ai()` in Exile Core, Jev claim checks, the answer store, budgets and `[ai]` config. Done when a fake
   writer's invented name is turned down for the template, a live run with keys writes and keeps one questline, and
   a run without keys is clean. [#1656](https://github.com/cybersicilian/exilecraft/issues/1656)
   The pure half landed 2026-12-13, not compiled: `ai/` holds `Sheet`, `Piece`, `Writer`, `ClaimJudge`, `FactCheck`
   (code pass, then every claim "supports" at 0.8), `Requests.hash`, `Budget`, `Answers` and `Scribe` (store, write,
   rewrite once, template), with `ScribeTest`. Exile Core's half (`ExileServices.ai()`, `ai/AiSetup`, the `[ai]`
   config, `ai/AiStore` in the world save) followed the same day. Then, also 2026-12-13 and not compiled: Jev is the
   claim judge (`ai/JevClaims` over `JudgeService.askScored`, which gives each choice's confidence; one request a
   piece, one question a claim; `JevClaimsTest`), `AiSetup.forPlayer` puts one character's dialogue tags on a sheet,
   and the writer fills `Fleshing.Writer` (`ai/WrittenFacts`, from `RealmLore.flesh`): a site story's, a minor
   figure's and an heirloom epithet's sentence goes out as a sheet of its template and what each slot stands for, and
   stops being asked for once the service is off, out of budget or twenty minutes in (`WrittenFactsTest`). Questline
   hooks go through the service too (#3466, 2026-12-13; the pure half run under `javac` and JUnit, Legends' wiring not
   compiled): `ai/WrittenQuestlines` makes a sheet of the hook's rendered template, its cast by the ledger's names,
   the patron's court and the wrong that started it with its calendar date, in the telling's mood; a text that passes
   the check is kept in the story ledger (`StoryData`, beside the template it was written from) and `StoryText.hook`
   tells it in the template's place. `StoryWriting` asks, one hook at a time, after each season's pass and once a
   minute for any still unwritten, the home region's first (the patron's distance from spawn). A recast or renamed
   hook tells its template until it is written anew (`WrittenQuestlinesTest`). Stage lines stay templates: an
   objective's line is what the player must do, so it is not rewritten. Left: the live run with both keys.
3. **Fleshing out the world**: figures' inner lives, site stories, minor figures as story facts, artifact epithets.
   Done when talk, rumours and the Archive read them. [#1658](https://github.com/cybersicilian/exilecraft/issues/1658),
   rules and play wiring landed 2026-12-03 (§ Fleshing out the world, Built); a fresh world's check is left
4. **Undertakings in play** (Exile Legends): the story ledger, hooks into talk, boards, books and rumours, objectives,
   the Journal spread, atlas pins, party sharing. Done when one undertaking runs start to finish in game by each of
   two endings. [#1660](https://github.com/cybersicilian/exilecraft/issues/1660)
5. **Deeds and the living story**: `WorldView` deeds read by the realm rules, and the director's seasonal pass with
   its storyteller budget. Done when a test's slain heir changes the next succession, and a seasonal pass stays in
   budget. [#1662](https://github.com/cybersicilian/exilecraft/issues/1662)
6. **The saga**: one central conflict per world, from its history, threaded across the act bands. Done when three
   seeds give three different sagas a test prints. [#1664](https://github.com/cybersicilian/exilecraft/issues/1664)
7. **Stories adapt** (`story`): `Director.adapt` lets an open questline stand, recasts it, or closes it when its cast
   dies or the world settles it. Done when a history run on past planning leaves every questline standing, recast
   with checks passing, or closed with a reason. [#1695](https://github.com/cybersicilian/exilecraft/issues/1695),
   landed 2026-12-01 (§ When the cast dies, Built).
8. **Relationships with players**: Legends ties with a player's end, formed from deeds; earned epithets. Done when
   ties form from deeds and the director casts a player's friends and rivals.
   [#1696](https://github.com/cybersicilian/exilecraft/issues/1696), pure rules landed 2026-12-01 (§ Relationships,
   Built); play is [#1716](https://github.com/cybersicilian/exilecraft/issues/1716)
9. **Plots and secrets** (realm R1b): among figures and on players, a sign before every strike. Done when a seeded
   history shows plots found and resolved and the director opens Investigations from them.
   [#1697](https://github.com/cybersicilian/exilecraft/issues/1697), landed 2026-12-01 (§ Events, Built).
10. **Events and letters you answer**: the event catalogue and budget, `Words.letter` with replies, gatherings,
    reactions to deeds. Done when a season of events stays in budget and one letter is answered in game.
    [#1698](https://github.com/cybersicilian/exilecraft/issues/1698), pure rules landed 2026-12-02 (§ Events, Built);
    play is left
11. **Road encounters**: scenes on Via Romana roads from the season's ledger. Done when a road shows two kinds in
    game. [#1699](https://github.com/cybersicilian/exilecraft/issues/1699)
12. **The DF yardstick** (`tools/df-yardstick/`): any time, beside the others. Done when it prints its three tables for
   one DF legends export against our seeded runs, and each confirmed gap is a realm issue.
   [#1665](https://github.com/cybersicilian/exilecraft/issues/1665)
13. **One pace** (`story` `Pacing`): a tension per town that raids, invasions, plot strikes and trouble events ask
    first. Done when a seeded year keeps its rests and rises, and nothing heralded or signed is cancelled.
    [#1718](https://github.com/cybersicilian/exilecraft/issues/1718), landed 2026-12-01 (§ The pace, Built)
14. **Riches and easing** (Legends raid pressure): `WEALTH`, hurt, and a raid that says what drew it. Done when
    unit tests show a hoard drawing more and a sacked town given time.
    [#1719](https://github.com/cybersicilian/exilecraft/issues/1719), landed 2026-12-01 (§ The pace, Built)
15. **Breaks** (Legends folk): walk out, come to blows, drink the stores, each after a sign. Done when unit tests show
    each break and each way of heading it off. [#1720](https://github.com/cybersicilian/exilecraft/issues/1720),
    landed 2026-12-02 (§ The pace, Built)
16. **Townsfolk with a past**: two ledger facts each, after the history runs in the world (#1421). Done when a hundred
    newcomers' pasts all cite events they could have lived.
    [#1721](https://github.com/cybersicilian/exilecraft/issues/1721)

## Calls for Ian

| Call | Answer |
| --- | --- |
| What it does | Once the world is generated, AI fleshes it out, orchestrates the story and develops narrative events (Ian, 2026-12-01) |
| Jev | Exile AI wraps Jev: one core of generative features, with Jev as its judge (Ian, 2026-12-01) |
| Writer | Claude Opus 5.5 (Ian, 2026-12-01, question card) |
| Dwarf Fortress | The yardstick: a dev-time comparison with DF legends exports. DF never ships or runs per world (Ian, 2026-12-01, question card) |
| Emergent stories | Skyrim-style quests, and emergent events like CK3 and Skyrim, as events, questlines and relationships; stories adapt when characters die (Ian, 2026-12-01) |
| How events reach players | Letters you answer, visitors, scenes and talk; no event window (Ian, 2026-12-01, question card) |
| Reputation | One earned epithet, tagged with realm traits, that figures, talk and rumours read (Ian, 2026-12-01, question card) |
| Plots on players | Anything, fairly warned: up to poison at a feast or a knife in the night, always after a sign the player can act on (Ian, 2026-12-01, question card) |
| RimWorld | A major inspiration for narrative and storytelling (Ian, 2026-12-01) |
| Storyteller | One pace for every world: rise, peak, rest; no storytellers to pick (Ian, 2026-12-01, question card) |
| What grows threats | Town size, smoke and the act as now, plus the town's wealth, eased after losses (Ian, 2026-12-01, question card) |
| The storyteller's reach | All people's doings: events, plot strikes, raid bands and invasions share one tension per town; it may hold one back, never cancels one heralded or signed, and never makes storms or beasts (Ian, 2026-12-01, question card) |
| Townsfolk breaks | Walk out, come to blows and drink the stores, beside the three built; each after a sign, none deadly (Ian, 2026-12-01, question card) |
| Defaults (README rule 10; Ian can overrule any) | Write ahead of the players, not all at once; the Ledger's Journal spread and atlas pins, no quest log; figure arcs without followers; one saga per world; a storyteller budget of two new questlines per realm a season; wealth is what the town holds above its needs, never what a player carries or stores; tension counts seen days only; townsfolk's pasts are real ledger facts; the numbers in § The pace |
