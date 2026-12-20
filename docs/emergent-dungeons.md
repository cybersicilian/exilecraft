# Emergent dungeons and questlines

Ian, 2026-12-05: "Emergent dungeons and questlines."

A dungeon is a place the history made, and a questline is a reason the history gives to go there. A fallen keep is a
dungeon because a war razed it; a questline starts because a real person with a real grievance writes to you. Nothing
here is a fixed list: every room and every thing in it cites the event that put it there (lore-generation rule 4), and
every quest objective inside it is met in a room the plan names.

Status (2026-12-05): the pure rules run end to end and are tested. The game now plans every delve at world creation,
keeps it with the world, and builds its interior in its own dimension on first entry (Exile Legends `delve`: a trapdoor
at the site, or `/legends delve enter <site>`). Questlines are not played yet. The surface shell stands even without
Exile Portals, which adds a window through the arch. The risen dead rise in play, the trial chambers' fight
folded in (2026-12-10, § The rising), written but not yet built or booted. Grave
goods and the hoard are placed (#2329, 2026-12-10). Epics: Exile AI [#1649](https://github.com/cybersicilian/exilecraft/issues/1649), places from lore
[#1677](https://github.com/cybersicilian/exilecraft/issues/1677).

## The pipeline

```
history event ─▶ site ─▶ delve (rooms, contents) ─▶ questline hooks ─▶ director pacing ─▶ letter ─▶ play ─▶ deeds
  realm rules     site     story.delve (new)          story Hooks,        story Pacing,       Happenings   Legends   world
  History.run     ledger   Delves, Anchors            SiteLeads, Arcs     Storyteller,        Letter       (#1660)   turn
                                                                          Director budget                            (#1662)
```

| # | Link | What it does | Where | State |
|---|---|---|---|---|
| 1 | **History event** | 300 years of realm history: sieges, sacks, deaths, beasts, plots, heirlooms lost | `libs/exile-rules` `realm` (`History.run`), run at world creation in Exile Legends `RealmHistory` | Built and tested; runs at world creation (#1421) |
| 2 | **Site** | Every event with a place names a site; a razed town becomes a ruin (`SiteFell RAZED`), a crypt fills, a battlefield gets its cairn, a beast takes a lair | `realm/model/Site`, `RealmState.sites`; in game `RealmData.sites` and `RealmData.spot` (a block position per site) | Built and tested (#1633, #1678, #1682, #1700); saved with the world |
| 3 | **Delve** | A site worth going into is planned as a dungeon: shell, style, decay, act band, a tree of rooms, and contents that each cite a history event | `story/delve/Delve`, `Delves` | **Built 2026-12-05**, pure, tested (`StoryDelvesTest`) |
| 4 | **Questline hooks** | Leads from grudges, claims, heirlooms, ruins and beasts; leads at storied sites get a `SITE` role and objectives there (reach, read, recover, slay) | `story/Hooks`, `Legacies`, `SiteLeads`, `Arcs`, `Checks` | Built and tested (#1655, #1680) |
| 5 | **Anchors** | Each objective a questline sets at a site is met in one room of its delve: reach is the threshold, read the story room, recover and take the hoard, slay and find the den | `story/delve/Anchors` | **Built 2026-12-05**, tested |
| 6 | **Director pacing** | At most two new questlines per realm a season; per player one event a day, quiet after loud, a sign before every strike; the town's tension holds trouble back | `story/Director`, `Pacing`, `Storyteller` | Built and tested (#1718, #1698); not wired in play |
| 7 | **The letter** | A friend whose house holds the lead writes and asks; going opens the questline; each reply names its price | `story/Happenings` (`ASK`), `Letter` | Rules built and tested (#1698); letters in play are #1698's third step |
| 8 | **Play** | Objectives tested by the server, the Journal, atlas pins, the party | Exile Legends | Not built ([#1660](https://github.com/cybersicilian/exilecraft/issues/1660)) |
| 9 | **The delve in the world** | The delve laid out at the site's spot when its chunk generates: shell by kind and culture, rooms by the plan, graves, stones, heirlooms and the beast placed | `story/delve/Layouts` (seeded layout), Exile Legends `delve` (`DelvePlans`, `DelveData`, `DelvePlots`, `DelveBuilder`, `DelveMouths`); shells: Exile Wilderness `template_site` (#2262) | **Interiors built 2026-12-05** in `exile_legends:delves`, entered by a trapdoor at the site; surface shell and optional portal window await a client check ([#1677](https://github.com/cybersicilian/exilecraft/issues/1677), [#2344](https://github.com/cybersicilian/exilecraft/issues/2344)) |
| 10 | **Deeds back** | What players did becomes history; next season's hooks read it | `story` `Deed`, world turn | Not built ([#1662](https://github.com/cybersicilian/exilecraft/issues/1662)) |

Link 3 was the gap: the history knew where its ruins were and the director sent players to them, but nothing said what
a ruin *is* once you are inside it, so neither the game builder (#1677) nor the objective runtime (#1660) had anything to
build or test against. The delve is that contract.

## The delve

`Delves.plan(StoryWorld, Site, Director.Config)` gives a `Delve`, or nothing for places that are lived in or walked on
(a standing town, a mine, an order house, a road, a bridge). It uses no dice: one ledger gives one delve.

| Site | Shell |
|---|---|
| Fallen seat | `KEEP`: a keep's shell over its undercroft |
| Fallen hamlet | `VILLAGE`: a village's ruin over its cellars |
| Battlefield | `BARROW`: the cairn above, the barrow of the dead below |
| Tomb | `CRYPT`: its burial rooms go down one below another |
| Watchtower | `TOWER` |
| Lair | `DEN`: in a cave, a crater or a ruin |
| Vault | `VAULT`: sealed rooms where a dying house hid its heirlooms |
| Shrine | `SHRINE` |
| Camp | `CAMP`: the cold camp of a house driven out |

- **Style** is the people who built it (`Site.builder`; a lair's is `wild`). **Decay** is the years since it fell, or
  since it was made while it stands: `FRESH` under 5, `WORN` within memory (30), `OLD` under 100, `ANCIENT` past that.
  **Band** is the acts of the ring its land lies in, the same soft band questlines use.
- **Rooms**, outward to inward, each one deeper than the room it hangs off:
  1. `THRESHOLD`: where it is entered. It holds the **scars**: how it fell (burnt, ravaged, abandoned, cleared) and
     any plague, flood or Starfall that killed three or more there.
  2. `STORY`: a **telling** of the six loudest events at the site (the memorial stone, the keeper's log, the cairn).
  3. `BURIAL`: the **graves** of those who died there, three to a room, at most three rooms; deaths by more than age
     first, then the latest. A crypt's go down in a line; the rest branch off the story room.
  4. `HOARD`: behind the dead, every heirloom the history **lost** there (`Artifact.lostIn`), with the event that
     lost it.
  5. `DEN`: deepest, the **lair** of the beast that holds the place, alive or slain, with the bones of the heroes it
     killed there.
- **Every content cites an event** in the history, every grave a ledger person, every heirloom one lost at this site,
  every lair this site's beast. Text, loot and fights read from these, so a delve can only tell what happened.

**Anchors.** `Anchors.of(delve, questline, world)` gives the room each objective of the questline is met in, and
`Anchors.missed` lists any objective that happens there with no room (a questline the delve cannot hold). An objective
happens in a delve when its target is the site, an heirloom lost there, or the beast that lairs there. The game tests
an objective by the room's bounds, and the atlas pins the room.

## Tested

`StoryDelvesTest` over featured 300-year histories (`libs/exile-rules`, `../../gradlew test --tests '*StoryDelvesTest*'`,
or through `tools/game-slot/build.py :exile-rules:test`):

- **Every delve rests on the history**: over seeds 1 to 3, 614 delves (237 crypts, 124 barrows, 86 towers, 64 camps,
  39 dens, 36 villages, 14 vaults, 13 shrines, 1 keep); the same ledger plans the same delves; each is a tree from its
  threshold, no room past it is empty, and every content cites an event told at that site.
- **Every questline at a site fits its delve**: every planned questline and every site lead's questline has a room for
  each objective it sets there (540 anchored: reach, read, recover, slay).
- **One event end to end** (the walkthrough below): a siege leaves a place (a razed town first, else the field it was
  fought on); its delve tells it; the patron of the place's lead, a player's friend, sends an ask whose going opens
  the questline; every objective it sets there has a room.

**The walkthrough** (seed 3 of the featured fixture, 300 years; 183 site leads over seeds 1-16, 42 at places a siege
left, 16 razed by one, 2 asked for by a friend's letter):

```
1. Year 272: siege of town 46, RAZED, 1 dead (event 15200)
2. Site 13326, a HAMLET, falls RAZED by event 15201 (SiteFell)
3. Delve: VILLAGE in the hollowed style, WORN (28 years), acts 3-4
   room 0 THRESHOLD: the burning (15201)
   room 1 STORY:     a telling of six events at the ruin, the siege among them
   room 2 HOARD:     four heirlooms lost there, the obsidian crown among them
4. Letter (ASK): Siv of House the Grey Lantern asks; "go" opens the questline, "decline" closes it
5. Questline: RECOVERY, shaped as RESTORATION, acts 3-4, hook HEIRLOOM_LOST (year 282)
   setup: talk to Siv · complication: read the ruin, then recover the obsidian crown
   endings: return it to Siv (word) · keep it (seek) · lay it at the place (seek)
6. Anchors: READ the ruin -> room 1 STORY; RECOVER the crown -> room 2 HOARD
```

## In the game (Exile Legends `delve`)

- **Planned at creation.** The history's events are not kept once the world is made, so `DelvePlans` plans every delve
  in `RealmLore.flesh` while they are in hand and keeps each as a `DelvePlanned` in `DelveData`
  (`exile_legends_delves`): the plan, the site's spot, the names of its dead, one plain line per event its story room
  tells, its risen dead (`Restless`) and its goods (`Goods`).
- **Laid out by seed.** `Layouts.lay(delve, worldSeed)` gives each room a box, each passage a walkable corridor (stairs at
  most one block a step) and each content a floor cell, the same for the same world and site (`StoryLayoutTest`).
- **Built on first entry.** Each site has a 256-block cell in `exile_legends:delves`; `DelveBuilder` lays its rooms and
  corridors in the palette of its shell and builders (`DelvePalette`), weathers them by decay, dresses each scar, and
  places headstones carved with the dead's names, a lectern with the telling as a book, the hoard's chest and the lair.
- **Goods from the history** (#2329). `DelveGoods` turns each planned good into items: a grave's goods lie in a chest
  under its turned earth (dig the grave), the lost heirloom in the hoard's chest, named with its Chronicle title and
  marked `exile_heirloom` with its artifact id. The items are data, `exile_legends:delve/goods/<kind>[/<people>]/act_<n>`
  (nearest act at or below the good's grade; relics fall back to gear), written by `tools/progression/delve_goods.py`
  and rolled with a seed of the site and the good, so a delve always holds the same things. No coins, no XP.
- **Entered at the site.** A trapdoor stands at the site's spot when its chunk loads; using it goes in, and sneak-using
  the entrance inside comes back out. **The doorway window** (#2344, 2026-12-11, `DelveWindows`): when a player comes within 32 blocks
  of the hatch and Exile Portals is installed, the plot is built and a doorway arch in the delve's masonry stands three
  blocks north of the hatch, its opening facing north, holding a window onto the threshold. Walk south through it and
  you are at the entrance, facing in; the entrance's north wall opens into a niche holding the way back, so walking
  north into it brings you out through the arch. The hatch and the sneak-use ways stay as the fallback, and without
  Exile Portals the hatch under the shell remains the way in. **The shell** (#2344, 2026-12-13, `DelveShells`): when the arch is first raised, a
  shell in the delve's masonry is built round it and south over the hatch, by the delve's shell and decay: a broken
  ring of wall (tower 5 courses, keep 4, village, cloister and shrine 3, the rest 2, less what the years took), a
  roofed house for a crypt, an earth mound for a barrow, mossy rocks for a den. It follows the ground and sets blocks
  only into air, so it never cuts into what stands there. It is built in code and stands in for authored templates
  (one per shell and culture), which are art still to make (#3484). Crossing between dimensions
  under shaders still costs Iris's pipeline rebuild (#1611). Ops have `/legends delve list|info|enter|leave`.

## A place that falls in play (#2328)

The world turn keeps writing sites after their chunks generated. The history's events are in hand only while the
story's ledger holds them (`RealmStory`), so the delves follow the turn season by season. Written 2026-12-13, not
compiled.

- **Planned again each season** (`DelveSeasons`, a `RealmStory` listener). Every site one of the season's events
  touched (where it happened, a site that fell or was made, a lair a beast took) is planned again from the ledger
  (`Delves.plan(world, config, sites)`). A plan that changed (`DelveChange`: RAISED, GREW or REMADE) is resolved as
  at creation (`DelvePlans.planned`) and kept with `DelveData.replan`. Only the Chronicle's lines for newly told
  events need the history heard again; that runs off the server's thread on a copy of the events.
- **The plot follows on the next entry.** `DelvePlots.catchUp` brings a built plot to the new plan
  (`DelvePlots.bring`): a plan that grew has only its added rooms and contents laid, when every old room keeps its
  box; anything else is cleared and laid again whole. Never with a player inside.
- **A town that fell is ruined where it stands** (`DelveRuins`). A site that gains its first delve under a Commons
  town is marked; every 40 ticks, while no player stands on the town's ground, up to eight of its loaded chunks are
  laid. Every wound takes doors, shutters, glass, beds, cloth and lights, more with the decay; a burnt or
  star-struck place loses what burns and is charred (blackstone, some coal); a ravaged one has timber breached and
  masonry cracked; a place only left stands open and grows moss. The ground is never touched, nor is anything that
  holds something or bears words. The mouth is a hatch at the town's gate and the story stone, carved with the
  loudest line of the telling, stands at its square. Every choice is a hash of site and block, so a ruin laid over
  several sittings is the same ruin. It is laid over the ground the town had when it fell, not the hamlet its
  emptied roll shrinks to.
- **Legends rewrites the town's record** (`DelveFallen`; Ian, 2026-12-13, overruling the default that left the
  record with Commons). As the ruin starts, once: by the scar a share of the people die there (sacked 5 in 10, burnt
  4, star-struck 6, plague 6, flood 3; left or cleared, none), told and grieved as any death, their coffins on the
  town's ground. The rest take the road as refugees to the nearest towns with a bedroom free, while the roads have
  room; those nobody has room for go off the ledger. A hand a player hired, or someone away on a Calling, is spared.
  A sacked town loses its stores and coin, a burnt, star-struck or drowned one its stores; players' accounts are
  never touched. Safety falls to nothing and the town takes nobody in for 30 days (`Settlement.SHUT`, a Commons hook
  Legends answers: no newcomer, no settler, and the room survey counts no bedroom free), after which it may be
  settled again over the ruin. The fall is kept on the town (`lastDay` `fell`, `fell_ground`) and told in the
  Chronicle (`town_fell`, `town_emptied`, `town_fell_empty`).
- **Tested** by `DelveFallGameTest`: a crypt that gains a grave grows by one headstone with a broken one left
  broken, and a burnt hut on a founded town's ground chars, goes dark, keeps its chest, and gets its hatch and stone. A
  third test holds the record: each scar's toll, a left town's roll emptied but for its hired hand, and the shut spell.

## The rising: trial chambers folded in

Ian, 2026-12-10 ([#3155](https://github.com/cybersicilian/exilecraft/issues/3155)): "let's get rid of trial chambers altogether and work it into our dungeon system". Vanilla trial
chambers no longer generate (`tools/worldgen/structure_spread.py` `SWITCHED_OFF`, frequency 0, as the vanilla villages
are). What they did well is how a delve's restless dead (#2346) fight now: `story/delve/Rising` (pure, tested by
`StoryRisingTest`) and Exile Legends `DelveRising` / `DelveRisings`.

| Trial chamber | In the delve |
|---|---|
| A trial spawner wakes when a player comes near | A burial room's dead rise the first time a player (not creative or spectating) stands in it: each named dead out of their own grave, named as the headstone is |
| More mobs per extra player | Each player in the delve past the first brings `Rising.nameless` nameless dead of the place (half the named again, at least one); the named dead are never doubled |
| Mobs from a spawn table | The body comes from the death and the years (`Rising.body`): flood dead rise drowned, plague dead in an old place as bogged, the rest as zombies while the place is fresh or worn and skeletons once it is old. Uneasy dead are slowed, vengeful ones get speed and strength. No armour, nothing they hold drops (rule 7) |
| Waves reset every 30 minutes (we had already capped them, #2504) | A room rises once and stays laid (rule 5) |
| A trial key per player who fought | When the room's last dead lies down, one Grave Key drops per player who stood in the delve during the rising; a key opens only its own delve's strongbox |
| A vault each player opens once | The strongbox: a vault the builder sets in the hoard (else the deepest room whose dead rise), sharing out `exile_legends:delve/goods/gear/act_<n>` at one act above the band's first (`Rising.strongboxGrade`). No strongbox where nothing rises |
| Ominous trials, breezes | Not carried over: no ominous rising. The breeze keeps its homes in Dungeons and Taverns' Lone Citadel and combat shrines; wind charges and breeze rods also come from Goety's Hurricane and the Aether's wind dungeons |

Mob levels come from Core's `MobLevels` as for any trial-spawner spawn (`MobSpawnType.TRIAL_SPAWNER`). The other road
of #2346, laying the dead to rest without the fight, is `DelveQuests.layToRest` (the questline's rest road, #2391):
sneak-use a risen dead with an empty hand, or use one as their kin, and every walking dead of the delve lies down, its
burial rooms are laid for good and a Grave Key drops. Our trial-chamber loot overrides stay in
`datapacks/exile-progression` (harmless with nothing placing them, and other structures' trial spawners may roll the
spawner and equipment tables).

## Skyrim-style halls

Ian, 2026-12-10: "make sure these dungeons are skyrimesque and randomly generated". The plan stays the history's (which
rooms, what they hold); the architecture between them is seeded by the world seed and the site, so every world lays
and dresses every delve its own way (`StoryLayoutTest` and `StoryHallsTest`: all 469 test delves differ in another
world). `story/delve/Halls` (pure) gives `DelveLayout.halls()`; Exile Legends `DelveHalls` builds it.

| Skyrim tomb | In the delve |
|---|---|
| Long catacomb passages | The passage between depths runs up to 8 blocks longer, by the seed (`Layouts.PASSAGE`, eased off when a delve is tight) |
| Draugr lying in wall niches | Burial niches line the passages, alternating sides, a skull in each (about 3 a delve). A rising's nameless dead burst out of the niches of the passages into their room before any come out of the earth |
| Pressure-plate traps | About one passage in two has a dart trap: a stone plate on the floor beside a dispenser in the wall with six arrows. Both are in plain sight |
| The overlord at the end | The delve's lord (`Rising.lord`): the fiercest named dead of the deepest risen room rises 30% bigger, with triple health, armour, a harder hit and their name shown (`DelveLord`, draft numbers) |
| The shortcut back | From a corner of the deepest room a ladder climbs through the ceiling to a tunnel over the whole delve, which drops to an iron hatch in the threshold's ceiling. Only the lever on the tunnel side opens it |
| A puzzle door before the treasure | The puzzle gate (below): bars in the hoard's doorway, three dials before it, the answer carved at the threshold |

### The puzzle gate

Ian, 2026-12-11: "Yes, a puzzle gate" ([#3158](https://github.com/cybersicilian/exilecraft/issues/3158)). A delve whose
hoard lies down a passage has one gate (`Halls.Gate`, in `DelveLayout.halls().gate()`; none when the hoard is the
threshold itself).

- **The gate.** Iron bars stand in the hoard's doorway in place of its door, floor to lintel.
- **The dials.** Three arrows in frames hang on the passage walls before the bars, nearest the gate first; where the
  passage is too short they hang beside its doorway in the room it leaves. A player turns one as any framed thing is
  turned, through eight bearings. The arrow cannot be knocked out of its frame. Every dial starts at bearing 0, and no
  answer uses bearing 0.
- **The answer.** Three arrows are carved in a row on a wall of the threshold (frames that neither turn nor come
  away), read left to right: the bearing of each dial in the order the dials are walked past. It is seeded by the
  world seed and the site, so every world and every delve has its own.
- **Opening.** While anyone is in the delve, `DelveGate` looks at the dials twice a second. When they show the answer
  the bars fall away for good. A wrong setting does nothing, and says nothing.
- **Many roads** (rule 13). The bars can be broken and the wall dug round. The first block broken at a shut gate
  (the bars or the masonry round them) tolls through the delve and wakes every restless room nobody has yet woken
  (`DelveRising.rouse`), all at once. A delve whose dead lie still pays only the time iron takes. Draft, for play.

No text is shown (no expository on-screen text): the signs are arrows and the feedback is iron. `StoryHallsTest`
holds the rules (one gate a hoard, dials on walls nobody walks through, the answer seeded by world and site) and
`DelveGateGameTest` builds a made-up tomb, sets one dial wrong (still shut) and then the answer (open). Neither has
run: not compiled (2026-12-13). A plot built before the gate existed has no bars and stays as it is.

Niches hold the nameless, never a ledger person, and traps and tunnels are masonry, so rule 4 (text states only what
happened) holds. `DelveRisingGameTest` builds a made-up crypt in the delves dimension and checks the halls, the
strongbox, the named dead and the lord rising, and a Grave Key for each who fought. It has not run yet (2026-12-10:
the GameTest server stopped at an Exile Frontier boss rig, #3155).

## The story in Skald

Ian, 2026-12-05: "we can use our quest writing dialect as well to help flesh out a story, narrative, characters, etc. in
the dungeon". A delve's story is a Skald quest ([quest-script.md](quest-script.md)) cast from the plan, so the writer
(#1656) and the checker work on it as on any questline. `tools/skald/samples/delve.skald` is the shape, and it passes
`bun src/cli.ts check`:

- **Cast from the delve**: the place, the story room's keeper, the event that felled it, the risen dead, the hoard's
  heirloom and the dead's living kin (the last two optional, guarded with `when cast`).
- **A beat per room**: the threshold shows its scar (a scene), the story room tells (a journal entry), the burial room
  wakes the dead (their talk, by wrath).
- **Two roads**: lay the dead to rest (their kin's house remembers it) or fight through and plunder (the heirloom is
  yours, the kin's house holds it against you).
- Every cue is a lang key with named roles, so text only says what the ledger holds (lore-generation rule 4).

## Rules it keeps

- **Text says only what happened** (lore-generation rule 4): no content without an event.
- **Many roads** (README rule 13): no room is locked behind a single key; the questline's endings carry the choice.
- **Soft gates** (rule 12): the band says where a delve belongs, never who may enter.
- **Named caves stay cut** (Ian, 2026-12-04): a lair in a cave is a delve of a site the history made, never a cave
  named for its own sake.
- **Reuse**: `story.delve` knows nothing of Minecraft. A builder lays out any `Delve`; the Archive (#1428) and lore
  books (#1634) read the same contents.

## Calls (Ian's card, 2026-12-05)

1. **A delve with no beast is held by its own dead**: the named dead in its graves rise. Lairs keep their beast.
2. **Every storied site gets a delve, with its interior in a dimension of its own**: "doing interiors in a special
   interior dimension that connects to rooms by immersive portals and is quasi procedurally generated". The shell
   stands at the site; its doorway is an Exile Portals window (our own constrained see-through portals, #1572;
   Immersive Portals stays out, #1228) into a plot in the interior dimension, as factory buildings claim theirs. The
   plan fixes which rooms there are and what they hold; the layout is seeded by world seed and site id.
3. **Template shell, code rooms**: shells are templates per shell and culture (`template_site`, structures from
   models); rooms are laid in code from the plan (Exile Frontier's `FoundryLabyrinth` lattice is the nearest to reuse).

So the in-game builder is: shell template at `RealmData.spot` → window at the threshold → interior plot laid from
`Delves.plan` → room bounds saved for `Anchors`.

**Builder notes** (orchestration session, docs/plans/strategy.md, 2026-12-05): our template sites (#2262) stay the
default. Neo Vitae's Demon Realm (installed, procedural rooms) is a ready interior target, and Doomlike Dungeons
(Forge 1.20.1, MIT) a port candidate for room geometry. The per-act residents (#1074) and one place per act (#2289)
may ride the same delve contract. The director reads invasions as tension and never schedules them (the defence
session owns arrivals, #2287); its battle reports are an input for deeds (#1662); the claim-to-arc mapping in
`story/Hooks` is the CK3 session's.

## Open work

- [#1677](https://github.com/cybersicilian/exilecraft/issues/1677) Build each delve in the world at its site (the
  shell, contents placed).
- [#2344](https://github.com/cybersicilian/exilecraft/issues/2344) Interiors in their own dimension through Exile
  Portals windows, laid quasi-procedurally from the plan.
- [#3155](https://github.com/cybersicilian/exilecraft/issues/3155) The rising (trial chambers folded in): build it and
  see it in game.
- [#3158](https://github.com/cybersicilian/exilecraft/issues/3158) A Skyrim-style puzzle gate before the hoard.
- [#2346](https://github.com/cybersicilian/exilecraft/issues/2346) A delve with no beast is held by its own dead: the rising
  is written (§ The rising), with laying them to rest (`DelveQuests.layToRest`) and its GameTests
  (`DelveRisingGameTest`, `DelveQuestGameTest`); closed 2026-12-13, its run and look are on the play-check list.
- [#2328](https://github.com/cybersicilian/exilecraft/issues/2328) A place that falls in play becomes its delve in
  place: written 2026-12-13 (§ A place that falls in play), not compiled; its run and look are on the play-check
  list. Left: `Layouts` is not growth-stable, so a grown plan whose rooms moved is laid again whole.
- [#1660](https://github.com/cybersicilian/exilecraft/issues/1660) Undertakings in play: objectives tested by the
  anchored room's bounds, the Journal, atlas pins.
- [#1694](https://github.com/cybersicilian/exilecraft/issues/1694) Live beasts at their lairs: the den's beast.
- [#1662](https://github.com/cybersicilian/exilecraft/issues/1662) Deeds back into the world turn.
- [#1698](https://github.com/cybersicilian/exilecraft/issues/1698) Letters answered in play.
- [#3240](https://github.com/cybersicilian/exilecraft/issues/3240) Haunts: a cleared delve rekindled as a repeatable,
  deeper run with omens (MC Endgame's loop, `docs/progression/design-calls-endgame-1211.md`).
- [#3241](https://github.com/cybersicilian/exilecraft/issues/3241) Set pieces: Dungeon Crawl Stone Soup-style vaults,
  hand-drawn glyph rooms spliced into the layout (Ian, 2026-12-11).
- [#2391](https://github.com/cybersicilian/exilecraft/issues/2391) A delve's story as a Skald quest cast from its plan.
