# Lore and places, made together

Ian, 2026-12-01: "When doing lore generation, locations should emerge from the lore and lore from the locations. It
should be proper dwarf fortress lore generation."

This is the contract every lore generator in the pack follows: the deep history (`docs/realms.md` R7), the Founding
Record, landmarks and the wayside (`docs/worldgen.md`), lore books (#45), memorial stones, artifacts (R9), rumours and
the Archive (R6). It is the method of Dwarf Fortress's world generation and Legends, not its content (realms rule 5:
our peoples, our Starfall, nothing that reads as Dwarf Fortress).

## The rule

1. **Lore comes from places.** The history runs on the real map. Where a house founds its seat, what two realms
   fight over, where a battle is fought, where a beast dens and which towns it preys on: all of it is decided by the
   geography the seed already made (regions, rivers, passes, peaks, coasts, ore, caves, craters).
2. **Places come from lore.** Every fact in the history that has a place leaves a place. A razed town is a ruin at
   that town's site, built in its people's style and decayed by its years. A battle leaves a field with a cairn and
   the losers' gear. A fallen hero has a tomb. A lost artifact lies where it was lost. Nothing the history tells of
   is missing from the world, and no ruin in the world is missing from the history.
3. **One ledger of sites.** Both directions meet in one record: the **site ledger**. Each site has a position, a
   kind, a builder, the turns it was founded and fell, what holds it now and every event that happened there. Every
   history event with a place names its site.
4. **Text says only what happened.** A book, a lectern, a memorial stone, a rumour or a Chronicle entry renders
   facts from the ledger and the geography. Templates choose the words; they never invent a fact. No name, number,
   date or place appears in lore text unless the ledger or the geography holds it (today's `LandmarkLore` rolls
   "winters" from a random number: that is what this rule ends).
   Text written by Exile AI's writer is held to the same rule and checked claim by claim ([exile-ai.md](exile-ai.md)).

   **Built (#1634):** each site's **account** (`libs/exile-rules` `story/facts/SiteAccount`, made by `SiteAccounts`)
   is what its books and stones may say: its name, the house that built it and its eldest then, its last keeper (the
   last to die there, else the last born there), its dead, the seasons it was built and fell in, and the Chronicle's
   lines at it (`Prehistory.Line#site`), all named as the Chronicle names them. Exile Legends makes the accounts when
   the history is made, saves them with the world (`RealmData.Made.accounts`) and hands them to worldgen in
   `RealmSites.Placed`. A landmark whose kind stands for a site kind (`LandmarkKind.stands`: an observatory for an order
   house, a reliquary for a tomb, a survey post for a road) within 192 blocks of one its people built takes that site's
   name and tells its account (`LandmarkPages`); a landmark on no site names no one and dates nothing.
   `Wording.unbacked` is the check: every name and number in filled text must stand in the facts it was written from or
   in the authored spine's words. Still to do: the Founding Record (#3277); memorial stones, artifact histories, placed
   books and steering landmarks onto sites (#3278).
5. **Interleaved, not stapled on.** Sites are state inside the simulation, not output after it. A ruin can be
   resettled, a mine runs out and its town shrinks, a lair draws heroes who die there and leave their gear, a
   battlefield's name becomes a grudge's name. Each turn reads the sites the earlier turns made.
6. **Names go both ways.** Places name events (the Siege of Ashford, the Greywether Pass war). Events rename places:
   a ford where a house was wiped out becomes Widow's Ford, kept as "also called" beside its first name
   (`docs/naming.md`, #485). Each name carries the era it was given in, so the Archive can say who called it what.

## What the geography gives the history

Each region becomes a `Land` (it already is one: ring, kind, capacity, free sites). Lands gain **features**, each
with a position and a kind, read from the world plan at seed time, before any chunk generates:

| Feature | From | What the history does with it |
| --- | --- | --- |
| River, ford, confluence | Drainage plan (#1578), named waters (#485) | Seats and towns found at fords and confluences; floods strike towns on the floodplain; a ford between two realms is where their wars are fought |
| Pass | Regions grown on the ball (#1617), relief | The only easy link between two lands across a range: a chokepoint for wars and trade, a watchtower site |
| Peak, high ground | Named peaks (#485) | Starwatch observatories, tuning towers, signal fires; a holdout's last stand |
| Coast, harbour, cape | Shore and Boundary Seas (`docs/globe.md`) | Harbour towns, lighthouses, Deep One raids, shipwrecks |
| Ore body | The globe's ore table (`docs/worldgen.md`) | Mines and the towns that live on them; wars over a silver vein; a mine abandoned when the vein ends |
| Cave, hollow, deep shaft | Cave and carver plan | Beast lairs, kobold warrens, hermits, smugglers, vaults |
| Marsh, floodplain | Region kind | Fevers and plagues start here; drowned towns |
| Crater, volcanic ground | Starfall and caldera regions | Starfall shocks fall on real lands and leave real craters; eruptions bury towns |
| The Foundry | (0, 0) | The fixed spine of the story (below) |
| Other structures' sites | Potential structure starts, computed from the seed and the structure sets without generating chunks | The history adopts them: it decides who built each one and what became of it, so another mod's structure is a site with a past (#158) |

A Land's neighbours gain a **link kind** (open ground, ford, bridge site, pass, sea lane), so wars, trade, settlers
and beasts travel along the land as it lies.

**Built in the rules (#1632, `libs/exile-rules` `realm`):**

- `world/Feature` and `Land`'s `links` (each a `Crossing` and the feature it is at) and `features`; a free site
  names the feature it sits on. A land built the old way has open links and no features, and its history is
  unchanged to the event.
- `Culture.settlesBy`: the features a people seats and founds by, most wanted first, as data. The fixture's: Settlers
  ford, confluence, harbour, river; Hollowed cave, crater, marsh; Artificers ore, pass, harbour; Gleaning floodplain,
  marsh, river.
- `calc/Settling`: a site's appeal (a wanted feature, then a preferred land kind). `Genesis.seats` seats each
  people's houses by it inside their homeland, spaced apart; Founding (step 11) founds hamlets by it.
- `calc/Crossings`: a war comes into a land by the crossing nearest the attacker's lands. A pass lends the defender
  1.5 times its defence, a ford, bridge or sea lane 1.25; the siege, and anyone who falls in it, is placed there.
  War goals weigh the crossing too.
- `history/Shocks`: plagues start in a marsh or floodplain land and reach its neighbours; floodplains flood about
  once a decade (people drown, a tenth of the town and a quarter of its stores go); the Starfall strikes the
  crater lands.
- Every event `Head` can name the feature of its land it happened at, which the site ledger (#1633) builds on.
- `RealmPlacesTest` runs 300 years over a featured fixture map: 55 of 72 seats on a feature their people want,
  hamlets on fords, harbours and ore, about half of all sieges at a pass, ford, bridge or harbour, floods only on
  floodplains, and the same seed giving the same history.

**Built in Exile Wilderness (#1632, `geo/RegionFeatures`, pure, no chunks):** each region's features and how it
meets each neighbour, from the regions grown on the ball, named peaks and waters and the drainage plan. A new region
graph (`Regions.outline`) gives every region's borders. Peaks, planned and biome rivers (named), fords (a river 8
blocks wide or less), confluences, floodplains, coasts, harbours (sheltered shore) and marsh are read; borders are
passes (high ground, the pass at the lowest point), fords or bridges (a river along or across the border), sea or
open, agreed from both sides. `featureAt` tells which feature a site sits on, for building a Land's free sites
(#1420). A ford's, a bridge's and a confluence's `tag` is the river's name; a bridge site is a `BRIDGE` feature and
a planned lake whose middle lies in the region a `LAKE`.

**Seed-time sources (#1674, written 2026-12-13, not compiled).** `RegionFeatures` takes `SeedSource`s, each adding
its features after the region's own; the land survey gives it three (`world/places/SeedSources`), and no chunk
generates for any of them:

- **Planned features** (`geo/OreBodies`, `world/OrePlan`). The rich deposits and six landforms are tried where the
  seed's plan says (`exile_wilderness:ore_plan`), so the survey lists them and the game builds them at the same
  spots: `ORE` tagged with the ore; `CAVE` for a sinkhole, a sea cave and a painted shelter; `VOLCANIC` for a cinder
  cone, a fumarole field and mud pots. The table is read off the placed features themselves (odds, ring, rocks), and
  a spot counts where its ring and rock hold and the biome at the ground generates it. Landforms are thinned on the
  ball from the seed (`"globe": true`), as `globe_density` did by the chunk's own dice. At most three of each in a
  region, nearest its middle.
- **Vents**: the lava plan's vents, `VOLCANIC` tagged `vent`.
- **Structure starts**: candidate chunks of every random-spread set spaced 12 chunks or more that pass placement,
  radius band and biome (`SpreadFinder.inCell`), surface structures only. `exile_frontier:starfall_crater` is a
  `CRATER`; every other structure a `STRUCTURE` tagged with its id. Other mods' are the nearest four in a region.
  **The pack's own `exile_*` structures are adopted too** (Ian, 2026-12-13, overruling the default that left them
  out), from an allowance of their own: four a region, the rarest set first (a Sepulchre before a hay rick), then
  the nearest. Only `exile_command:settlement_*` is left out, being a living town the game founds. A start the
  ground refuses is still listed.
- **Wonders**: Olsyippius and the Mines of Thanok's pithead, each a `STRUCTURE` in the region its site lies in
  (`WonderSites`), once the site search has stood them.
- **Not read: the landmark sets** (`exile_wilderness:landmark`). They run the other way and stand on the history's
  own sites (`HistorySeats`), so the survey the history is made from can't read them.

Not read: confluences of the rivers the biomes draw (they are no graph; the drainage plan's joins are the
confluences), and the caves the noise router and carvers cut (no plan holds them; the landforms above are the cave
mouths). `RegionFeaturesOnASeedTest` prints the planned features per kind and tag on seed 2027 and checks each
against `OrePlan`; structure starts and vents need the game. Still to see in game: a deposit standing at its `ORE`
feature, and the whole survey's time in the log (`Land survey: ...`).
On seed 2027, the 36 regions within 2,500 blocks of the Foundry read in 2.7 s on a loaded machine, most of it
building the regions.

## What the history leaves in the world

Each site kind is built by a builder we already have or a small one in the same style. The site's builder culture
sets the style, its years since falling set the decay, and how it fell sets what is inside.

| Site kind | Made by | Built as | What a player finds |
| --- | --- | --- | --- |
| Seat, town, hamlet | Founding, `HamletFounded` | Living: a Commons town. Fallen: a ruin of its peak size | A burnt shell (sacked), graves and a plague pit (plague), silt to the sills (flood), a lair (taken by a beast) |
| Battlefield | `SiegeSettled`, a field battle | Cairn, memorial stone, scattered rusted gear in both sides' materials and colours | The names of the fallen on the stone; storied items of the dead |
| Tomb | A figure of note dies (ruler, hero, maker) | A crypt in the dead's culture | Their name, deeds and grave goods, sometimes their artifact |
| Mine | A town works an ore body | Adits, spoil heaps, a headframe; worked out or still open | The vein the history worked, and what's left of it |
| Watchtower, observatory, tuning tower | A realm holds a pass or peak; the Starwatch and Artificer orders | The landmark builders (`LandmarkKind`) | The keeper's log, written from the site's events |
| Lair | A beast or boss takes a cave, ruin or crater | The beast's den, with its victims' gear | The beast, if it still lives, and the towns it razed nearby |
| Vault, shrine | A house hides treasure; a people keeps a holy place | Sealed rooms in the builder's style | Artifacts placed by `ArtifactMoved` |
| Camp | War, exile, a wanderer's death | A cold camp (the wayside's survivor camps) | Whose it was and where they were going |
| Road, bridge | Links between towns that traded, and a realm's towns to its seat | Via Romana stretches (#1462), broken bridges | Old roads that join the live network |

**Built in the rules (#1633, `libs/exile-rules` `realm`):** the site ledger is `RealmState.sites` (`model/Site`:
id, kind, land (and the land a road runs to), free-site slot, feature, builder people, builder house, the event that
made it, how and when it fell, and the names it has borne). Sites are made by events and folded like every other
change (`SiteMade`, `SiteFell`), and every event with a
place names its site (`Head.site`): by default the settlement on its land, else an order's house, else the ruin of
the settlement. What the history makes today:

- **Seat** at genesis, at the slot its people like best; **hamlet** at each founding (`HamletFounded` names it); a
  **mine** beside either when its slot is an ore body.
- **Battlefield** at the crossing feature a siege came in by: every later siege there returns to it; the defenders'
  people raise its cairn. A siege over open ground happens at the town.
- **Watchtower** over a pass or ford held against a siege, once per crossing; later holders keep it.
- **Tomb**: a title-holder's death buries them in their house's crypt on the land they died in, in a cave there if
  it has one; each house digs its own.
- **Order house** for a landless order at genesis, at the best site no seat took (the Starwatch's on a peak); the
  order's people are born and die there.
- **Ruins**: a razed town's settlement falls (`Site.How.RAZED`) and its land's later events name the ruin. A
  sacking people burns another people's village or hamlet it sacks, too small to be worth holding; its own people's,
  a chartered town, a player's town and a town near players never burn (#1700). A generation (20 years) after the
  fall, the realm that still holds the land sends settlers back, full or not, before it reaches for new land. They
  build on no ruin within living memory (30 years, the director's) and on none a beast dens in, so a fresh ruin stays
  a place to find; a forgotten one is a site like any other, and the realm's own is the first it goes back to.
  `RealmSitesTest` holds featured 300-year histories on 40 lands to 2 to 10 ruins a world over seeds 1 to 16, since
  one seed's count is chaotic; a world whose sackers win little from strangers' small places leaves few (#1730).
- **Heirlooms** lost in a siege or a mishap lie in the site where it happened (`Artifact.lostIn`).
- **Names with eras** (#1678): seats, hamlets, order houses and shrines are named by their builders when made; a
  town taken by another people gets their name for it (`SiteRenamed`). The ledger keeps only who named it and when;
  `calc.SiteNames` spells each name from the Peoples data (#1540) by the world seed, so a world always spells its
  places the same way. Other sites are named for their place in the text (the field at the ford).
- **Roads and bridges** (#1678): two settlements on neighbouring lands whose towns trade (a tie of 45, kin realms or
  allies) are joined by a road over the crossing between them, a bridge where that crossing is one; a sea lane makes
  none. A realm's settlements are joined too, as in play (#1949): each season a barony's settled lands feed its
  seat and the baronies' seats their liege's, by the feeder tree over hops on land (`world/FeederTree`, `Geo.way`),
  with a road or bridge at every crossing on the way and none over the sea. These are the old roads Via Romana
  (#1462) joins.
- **Vaults** (#1678): a house that dies out with no heir seals its heirlooms on the land it last lived on or buried
  its dead in, in a cave there if it has one.
- **Shrines** (#1678): a founding relic is kept at its people's shrine, at the feature they want most on the land it
  was made for.
- **Camps** (#1678): a house driven from every land, which built a town, camps beside the last town it built; its
  members are born and die there, and the camp is struck (`Site.How.ABANDONED`) when it holds land again or dies out.

- **Lairs** (#1682): a beast's waking makes its lair at the den it took (a cave, a crater, a ruin; built by no
  people, `Beast.WILD`), and the lair is cleared (`Site.How.CLEARED`) when the beast is slain. A hamlet a beast left
  too few to stand is ravaged to a ruin (`Site.How.RAVAGED`). See "Bosses and beasts are figures".

The history runs at world creation (#1421) and its sites are saved with the world; nothing builds from them yet (#1677).

The landmark roster (`docs/worldgen.md` § Landmarks) becomes a list of site kinds the history makes. A landmark is no
longer placed at random by ring and handed a founder: the history founds it where its feature is, and the ring
still sets its era and act (older and stronger toward the rim).

## The fixed spine

The Starfall stays authored: the Wandering Light, the Starwatch who watched it, the Artificers who tried to tune it,
its fall into the Foundry, and the order's last years. That is the world's myth, as Dwarf Fortress's creation comes
before its history. The generator fills in who, where and when around it. The Starfall shock at year −60 strikes
real lands and leaves real craters, and the Founding Record (60 years) is the history's last chapter, its survey
posts, towers and villages sites in the same ledger.

## Bosses and beasts are figures

A boss or miniboss with a lair is a historical figure (README "Epic, fair bosses"). The history gives it a den where
the geography offers one (a cave, a crater, a caldera, a drowned ruin), and its deeds are sites: the towns it
razed are ruins near its lair, the heroes who went after it lie in tombs or in its den. Rumours of it lead a player
there. Its fight and placement rules don't change; only its past becomes real.

**Built in the rules (#1682, `libs/exile-rules` `realm`):** beasts are figures in `RealmState.beasts` (schema 5,
`model/Beast`: kind, land, lair, the season it woke, the people who named it, the houses it wronged, and who slew it).
Their kinds are a roster in the config, as the peoples are (`people/BeastKind`: the features it dens at and whether
it takes a ruin, its might, how far it raids, how often it wakes and raids, its slayer's epithet). Step `BEASTS`
runs after the wars each season:

- **Waking.** The land leads: a kind wakes only at a den it takes that no standing site but a crypt holds (a house's
  crypt does not keep a beast out of its cave; Ian, 2026-12-14, #1562) and no lair ever did,
  or a ruin on a land no town stands on; a Starfall that strikes a crater wakes a beast that dens there at once. At
  most one beast is awake per 12 lands. The people whose land it wakes on name it (`calc.BeastNames` spells a given
  name from the Peoples data); a beast in empty country is named by the first people it raids.
- **Raids.** A beast falls on the nearest town in its reach: a tenth of the town dies, a hamlet left too few to stand
  is ravaged to a ruin, a member of the house that held it may be killed (`Death.BEAST`), and that house is wronged.
  Players' towns and towns near players are never raided here (#1694).
- **The hunt.** Each season a wronged house may send its boldest untitled adult to the lair. The hero wins at
  valour / (valour + might) (valour: 60, more for pride, ambition, sieges taken and beasts slain), is named for the
  kill and may have a blade made for it; or dies in the den. A beast no hero kills lives on into the present, at its
  lair.

On seed 1 of the 40-land fixture, 300 years give 9 beasts, 129 raids, 9 slain and 18 people killed by beasts. The
pack's own roster, live beasts at their lairs and on-screen raids are #1694.

## At world creation

Choose **More → Game Rules → Miscellaneous → Skip History** when creating a world to skip the land survey
and the centuries before the Wake. The rule (`exileSkipHistory`) defaults to off. It applies only before the first
history attempt. Changing it later preserves both completed histories and pending retries.

1. **World plan** (pure, from the seed): rings, regions on the ball, drainage, ore table, cave plan, potential
   structure starts. Already computed by Exile Wilderness; nothing generates chunks.
2. **Features** per Land from that plan (adapter in Exile Wilderness, records in `libs/exile-rules`).
3. **Genesis** picks each founding house's seat by its people's needs (water, flat ground, the ore or coast it
   lives by), not a random land.
4. **History**, about 300 years at four turns a year (`History.run`), reading and writing sites each turn.
5. **The Starfall and the Founding Record** as its last 60 years.
6. **Freeze**: the site ledger is saved with the world (`RealmData` in Exile Legends; the records stay in the simulation).
   `RealmHistory` does 2 to 6 before the spawn is prepared: `RealmLands` reads the regions as lands, the simulation makes
   the seasons, and events of salience 50 and up go into the Chronicle by the calendar ([spacetime.md](spacetime.md)).
   The lands are read on a pool of low-priority `Exile-Lands-N` threads (all cores but two): the sweep's region keys
   and each region's terrain (`RegionFeatures.prepare`, water traces filled ahead by `WaterAhead`) in parallel, then
   features, links and the names of the biomes' rivers in the regions' order on one thread, so the survey is the same
   as on one thread (`RealmLandsThreadsTest`). The bar counts regions read ("Reading the lands: n of m regions").
   The peoples and the years are data: `legends/realm/peoples/*.json` and `legends/realm/ages.json`. Structure placement reads it: a site's structure generates
   when its chunk does, at the site's position, from the site's record. Text renders from it on demand.
7. **After the Wake**, the live world turn (R4) keeps writing sites: a town burned this season is a ruin when its
   chunk next loads (realms rule 4).

Budget: the history's few seconds, off-thread. Site count is bounded and counted by ball area (`docs/globe.md`), so
the outer rings hold fewer.

## Checks

- **Same seed, same sites.** A test runs the history twice and compares the ledgers.
- **Every place is in the story.** A test over a seeded history: every event with a place names a site, every site
  has at least one event, and every site's position lies on the feature its kind needs (a mine on ore, a ford town on
  a ford). `RealmSitesTest` in `libs/exile-rules`.
- **Every fact is in the ledger.** Lore renderers are tested against the ledger: every name, year, count and place
  in the text resolves to a ledger or geography entry. `SiteAccountsTest` (rules) resolves every name and season in
  every account of seeded 300-year histories; `LandmarkPagesTest` (Exile Wilderness) runs every landmark and wayside
  book, on a site and on none, through `Wording.unbacked`.
- **In game:** fly to a ledger ruin (`/exile_wilderness goto`), and its structure, its book and the Chronicle tell
  the same story.

## Work

- [#1632](https://github.com/cybersicilian/exilecraft/issues/1632) Lore from places: lands carry features and the history reads them.
- [#1633](https://github.com/cybersicilian/exilecraft/issues/1633) Places from lore: the site ledger, and structures generated from it.
- [#1634](https://github.com/cybersicilian/exilecraft/issues/1634) Text from the ledger: landmarks, the Record, books and stones say only what happened (site accounts and the landmark and wayside books done; the rest is #3277, #3278).
- [#3277](https://github.com/cybersicilian/exilecraft/issues/3277) The Founding Record as the history's last 60 years, not its own random simulation.
- [#3278](https://github.com/cybersicilian/exilecraft/issues/3278) Ledger text, the rest: memorial stones, artifact histories, placed books, landmarks steered onto sites, the in-game check.
- [#1677](https://github.com/cybersicilian/exilecraft/issues/1677) Ledger sites built as structures in game (after #1421); what each storied site holds is planned as a delve ([emergent-dungeons.md](emergent-dungeons.md)).
- [#1678](https://github.com/cybersicilian/exilecraft/issues/1678) Names with eras, roads and bridges, vaults, shrines and camps (done).
- [#1682](https://github.com/cybersicilian/exilecraft/issues/1682) Beasts as figures, and their lairs (done).
- [#1680](https://github.com/cybersicilian/exilecraft/issues/1680) The director's questlines at tombs, battlefields, vaults, ruins and lairs (done; exile-ai § Places in the story).
- [#1700](https://github.com/cybersicilian/exilecraft/issues/1700) Ruins in the history: sacked villages burn and their land is settled again (done).
- [#1694](https://github.com/cybersicilian/exilecraft/issues/1694) Beasts in game: the pack's roster as data, live beasts at their lairs, raids near players.

They feed Realms 3 ([#1421](https://github.com/cybersicilian/exilecraft/issues/1421)), which runs the history at
world creation, and the Archive's site pages ([#1428](https://github.com/cybersicilian/exilecraft/issues/1428)).
