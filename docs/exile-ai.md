# Exile AI: the world fleshed out and the story directed

Ian, 2026-12-01: "Once the world is generated, I want you to use AI to generate questlines and flesh in the world.
For this system I want you to use Dwarf Fortress to help generate history, and Skyrim to model inspiration for quest
lines, character arcs, etc." Then: "this should synergize with Jev, btw, to wrap around Exile AI, a core of
generative AI features to flesh out the world, orchestrate the story, and develop narrative events."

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

1. **Rules own facts; AI proposes.** This is the split the simulation server already has (realms R4). Exile AI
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
their voice). It returns text plus a claim list, each claim naming the fact id it rests on. The check has two passes.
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
- **The test.** `StoryDirectorTest` prints seed 2027: 19 questlines (8 kinds plus order lines), none turned down,
  read and planned in well under a second. Seeds 7, 11, 2027, 3 and 42 each give 14 to 20 questlines, and nine
  archetypes fire across them. Investigation needs a pact broken between two living houses and has not fired yet.
  The same seed gives the same questlines.
- **What the history taught it.** Reeve houses die out fast (#1562). Some seeds end with 10 to 16 living houses, most
  raised late, so few unsettled wrongs join two living houses. Before the site ledger landed, seed 7 had 125 such
  wrongs and none between living houses. So the director also reads what outlives houses: towns in need, heirlooms,
  new lords, and the grown children of the war dead. Longer-lived houses (#1562) feed the feud hooks unchanged.
  Tombs, battlefields, vaults, ruins and lairs are now hooks too (§ Places in the story).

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
  ledger, and a bounty closes when its beast dies (`Adapt`, `story.closed.beast_slain`).
- **The test.** `StorySitesTest` runs seeds 1 to 3 of the featured fixture (40 lands with caves, fords, marsh and a
  crater, 300 years). It finds 54 tomb, 42 battlefield, 23 vault and 3 lair leads. Each builds, passes `Checks` and
  goes to its place, and the director plans with places and turns none down. Those histories raze no town, because
  towns outgrow hamlets before a sack can raze them ([#1700](https://github.com/cybersicilian/exilecraft/issues/1700)).
  So the ruin's board job is tested on a ruin made by hand.

## Deeds: the loop back into the world

The world turn already reads what the game did: `WorldView` carries sieges fought on-screen, shocks and player orders.
It gains one more list, **deeds**: typed records of what players did in undertakings (killed or spared a figure,
returned or kept an artifact, carried a treaty, backed a claimant, exposed a betrayer, lifted a curse). The realm
rules read deeds as they read orders: a slain heir is a `PersonDied`, a returned heirloom an `ArtifactMoved`, a backed
claim gains strength. So players' choices become history, the Chronicle tells it with them in it, and next season's
hooks read it.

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

## At world creation

1. The world plan and the history run as now (lore-generation § At world creation), and the ledger freezes.
2. **The director plans** every hook, cast, questline skeleton and the saga. It is pure and seeded, takes a second or
   two, and calls no AI.
3. **The writer writes ahead of the players**, off-thread: first the home region's figures and sites and the saga's
   opening, then outward by distance and act. Until a piece is written, its template shows.
4. **Write-ahead** from then on: when a player hears a rumour or enters a region, its questlines are written before
   they arrive.

The same seed gives the same skeletons. Only the words differ between a world made with the writer and one without.

## Cost and budgets

| | Jev | Writer (Claude Opus 5.5) |
| --- | --- | --- |
| Key | `TYPESAFE_API_KEY` in the server environment, as now | `ANTHROPIC_API_KEY` in the server environment; never in config, the pack or the repo |
| Calls | All of a piece's claim checks in one request (parallel questions) | One call per questline, per batch of figures or per batch of sites, with structured outputs (`output_config.format`) |
| Savings | Output tokens are free; answers cached | The world bible (peoples, realms, saga, style guide) as a cached prompt prefix; non-urgent catch-up through the Batch API at half price |
| Budget | Its own story budget, beside the room judge's 50 calls a day | Per-day and per-world caps in `exile_core-server.toml` `[ai]`; past them, templates |
| Rough cost | Cents a day | About $25-40 per world over a long campaign (some 400 calls), most of it the first acts' write-ahead |

The official `anthropic-java` SDK goes into Exile Core as jar-in-jar. Phase 2 first checks it against the pack's
other users of Kotlin, OkHttp and Jackson.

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
- Content from Skyrim or Dwarf Fortress: names, races, places, plots.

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
3. **Fleshing out the world**: figures' inner lives, site stories, minor figures as story facts, artifact epithets.
   Done when talk, rumours and the Archive read them. [#1658](https://github.com/cybersicilian/exilecraft/issues/1658)
4. **Undertakings in play** (Exile Legends): the story ledger, hooks into talk, boards, books and rumours, objectives,
   the Journal spread, atlas pins, party sharing. Done when one undertaking runs start to finish in game by each of
   two endings. [#1660](https://github.com/cybersicilian/exilecraft/issues/1660)
5. **Deeds and the living story**: `WorldView` deeds read by the realm rules, and the director's seasonal pass with
   its storyteller budget. Done when a test's slain heir changes the next succession, and a seasonal pass stays in
   budget. [#1662](https://github.com/cybersicilian/exilecraft/issues/1662)
6. **The saga**: one central conflict per world, from its history, threaded across the act bands. Done when three
   seeds give three different sagas a test prints. [#1664](https://github.com/cybersicilian/exilecraft/issues/1664)
7. **The DF yardstick** (`tools/df-yardstick/`): any time, beside the others. Done when it prints its three tables for
   one DF legends export against our seeded runs, and each confirmed gap is a realm issue.
   [#1665](https://github.com/cybersicilian/exilecraft/issues/1665)

## Calls for Ian

| Call | Answer |
| --- | --- |
| What it does | Once the world is generated, AI fleshes it out, orchestrates the story and develops narrative events (Ian, 2026-12-01) |
| Jev | Exile AI wraps Jev: one core of generative features, with Jev as its judge (Ian, 2026-12-01) |
| Writer | Claude Opus 5.5 (Ian, 2026-12-01, question card) |
| Dwarf Fortress | The yardstick: a dev-time comparison with DF legends exports. DF never ships or runs per world (Ian, 2026-12-01, question card) |
| Defaults (README rule 10; Ian can overrule any) | Write ahead of the players, not all at once; the Ledger's Journal spread and atlas pins, no quest log; figure arcs without followers; one saga per world; a storyteller budget of two new questlines per realm a season |
