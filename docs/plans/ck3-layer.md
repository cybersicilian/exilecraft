# The CK3 layer: houses, titles, claims, succession and intrigue

See [The Council](three-scales.md#the-council) for the Survey Desk, local and live access, offices, signatures and seasonal results.

Ian, 2026-12-05: "Build out CK3 layer." The economy-and-diplomacy plan ([realm-politics-deepening.md](realm-politics-deepening.md))
covers goods, coin, pacts and tribute; this plan covers the Crusader Kings side that players live in: a house, a title,
a claim to press, a succession, and plots that other characters take part in as well. Politics live in the realm rules
(Java `libs/exile-rules` `realm`, the truth until [#1756](https://github.com/cybersicilian/exilecraft/issues/1756)) and
their Rust port (`libs/exile-sim/rules`), which runs in SpacetimeDB ([spacetime.md](../spacetime.md)).

**Done when** a player can join a house, hold a title, press a claim, and live with succession and intrigue that other
characters also take part in, by the same rules NPC houses follow, from inside the game.

## Gap list: the plan against the code (2026-12-05)

Reach: **Run** = in a default world. **Sim** = only with a simulation server named. **Rules** = compiled and tested, nothing
in play calls it. **None** = not built.

| CK3 piece | What exists | Reach | Gap |
| --- | --- | --- | --- |
| Houses and dynasties | `House` (culture, banner, founded, ended), founders, reeve families raised on masterless seats, extinction | Run (history), Sim | A players' house was never made: only test fixtures flagged one ([#1849](https://github.com/cybersicilian/exilecraft/issues/1849)). **Built in the rules** (§ Built): a company becomes a house |
| Characters | `Person` with traits, family, deeds, epithets | Run, Sim | Players were not people in the records, so nothing could marry, plot on or inherit through them. **Built in the rules**: `Seat` |
| Joining a house | Companies in Exile Core (party and house, docs/companies.md) | Run (game only) | The realm never heard of them. **Built in the rules**: the report of companies; nothing in play sends it yet (C1) |
| Titles | Barony, duchy, kingdom; de jure map, elevation, usurpation, charters (`chartered` flag) | Run, Sim | A player house got land only in fixtures. **Built in the rules**: a company's seat town on wild land is chartered as a free barony. **Built** (C3): a landless company that SWEARs to the realm its seat town stands in is granted the barony under the town when the ruler holds it directly and it is not the realm's seat (`Why.GRANTED`). A grant to a seated person of standing (Champion, R8) is not built: the turn does not hear standing ([#1426](https://github.com/cybersicilian/exilecraft/issues/1426)) |
| Claims | Blood, marriage, lost, de jure; NPC wars press them | Sim | A player's DECLARE was a claim war on anything, with no claim. **Fixed**: it needs a claim (or, in reach, a conquering people's or hated neighbour's land), as an NPC's does. **Built**: FABRICATE, a forged claim in reach; NPC rulers who are crafty or ambitious forge by the same rule (C4, `step/Claims`) |
| Succession | Laws per people (primogeniture, partition, …), heirs, splits, contests; player houses never end by extinction | Sim | **Built**: a player house's titles follow its leader; seated people never die of age, plague, flood or a starfall (realms R8: "the group's house passes between its members"). **Built** (C10): a player house's own law (LEADER, HEIR, ELDEST) and a named heir, reported with its company; a deleted character's seat retires |
| Wars | Casus, allies, sieges, peace terms, truces | Sim; sieges near players Run | Nothing in play sends a DECLARE (C2) |
| Marriage | Matchmaking by score; MARRY order picks a spouse for the player house's heir | Sim | **Built** (C5): a player house's seated characters seek matches too; ACCEPT (target the house's own person) takes the best match NPC houses offer, MARRY names one; the NPC spouse holds no title, is no heir, and joins the player house; claims both ways (the player house's on the spouse's parent's title). The letter that shows the offer is C2's ([#1919](https://github.com/cybersicilian/exilecraft/issues/1919)) |
| Schemes | NPC murder and theft plots from a grudge, a claim or an heirloom; found, strike, secret; a plot on a player house signs a season ahead | Sim | Players could not plot. **Built**: SCHEME (murder) and STEAL (theft) with the motives an NPC needs. **Built** (C8, part): ABDUCT (an heir raised as a ward in the house) and EXPOSE (a signed plot on you brought to light); sway and befriend wait on opinion between people (C6); staging a strike in play is not built (C9) |
| Opinion | A holding's opinion of its liege; standing between realms (`Relations.tie`) | Sim | No opinion between people (C6) |
| Factions | Vassals who share a grudge press a demand; GRANT and REFUSE orders | Sim | Nothing in play sends them (C2) |
| Fealty | A small free barony may swear to a strong friendly neighbour | Sim | **Built** (C3): a player house's free realm SWEARs to a greater realm in reach (any liege not at war with it takes the oath); NPC small baronies swear to a player realm of duchy rank or above as to any ([#1919](https://github.com/cybersicilian/exilecraft/issues/1919)) |
| Council, court days, map table | Built once and parked by Ian on 2026-12-02 ([#1927](https://github.com/cybersicilian/exilecraft/issues/1927), [#1441](https://github.com/cybersicilian/exilecraft/issues/1441)) | None | Unparked by Ian on 2026-12-05 (C7) |
| Secrets and hooks | A plot that struck unseen stays a secret while its plotter lives | Sim | Hooks as leverage are parked with the court |
| Prestige, piety, renown, lifestyles | — | — | Cut (realm-politics-deepening § CK3 mapped to ours): standing comes from deeds, skills are the game's own |
| Seeing it | `/legends realm` (who holds the land), rumours, the Chronicle | Run | **Built** (C11, #2318, not yet seen in a client): the Ledger's Realm page (Self chapter) shows the house's people, titles, claims with their source, pacts, grudges both ways, signs of plots on you and your own schemes, as icon rows with plain words on hover |

## Built (2026-12-05): players in the records

Rules first, as the realm plan does: it runs in the turn with golden parity, and the game's half is C1 and C2.

| Piece | Java (`libs/exile-rules/.../realm`) | Rust (`libs/exile-sim/rules/src/realm`) | What |
| --- | --- | --- | --- |
| Records | `model/Seat`, `model/CompanyHouse`; `RealmState.seats`, `.companies` | `model/court.rs`; `state.rs` | Which person stands for a character (`Characters.id`), which house for a company. Left off the wire while empty (`Tree.Sparse`, serde `skip_serializing_if`), so records and goldens without players are unchanged |
| The report | `world/CompanyView`; `WorldView.companies` | `world.rs` | Each season the game reports every company it keeps: key, seat land, members, leader. Someone in no house is a company of one (`c:<character>`) |
| The step | `step/Court` (17th step, after Telling) | `step/court.rs` | Raises a house per new company (culture of the seat's realm), seats each new character as an adult person, moves those who changed company, hands titles to the house's leader, ends houses whose company disbanded, charters wild land under a seat town as a free barony. Runs last, so no other step's salt or ids move |
| Orders | `PlayerOrder.Kind` FABRICATE, SCHEME, STEAL | `OrderKind` | A forged claim (`Claim.Kind.FORGED`) on a holding within reach; one each 4 seasons; found out a quarter of the time (a BETRAYED grudge). Murder and theft plots through the NPC plot machinery, only with a claim on the victim's title, a hot grudge, or a forebear's heirloom |
| Wars | `step/Wars.pressed` | `step/wars.rs` | A player's DECLARE needs what any house's does |
| Deaths | `step/Vitals` | `step/vitals.rs` | Seated people never die of age, plague, flood or a starfall |
| Events | `CompanyRaised`, `PlayerSeated`, `HouseJoined`, `Chartered` | `event.rs`, `ledger.rs` | Folded by the ledger like every other |
| Tests | `RealmPlayersTest` (3); golden `court_40` | `tests/golden.rs` holds `court_40` | Join, charter, leader change, disbanding, ageless seats, codec round trip, forged claims and reasons for war; the court golden holds the Rust to the Java event by event |

Limits: nothing in play sends orders (C2). A player's plot strikes off-screen by the dice, as an NPC's does (C9). The game
does not yet let a house pick its law or heir: Legends reports every company with the default law (C10 follow-up).

## Next slices (riskiest first)

| # | Slice | Kind | Size | Done when |
| --- | --- | --- | --- | --- |
| C1 [#2309](https://github.com/cybersicilian/exilecraft/issues/2309) | **Companies reach the turn**: Legends `RealmSeasons` reports Core's companies (key, members, leader, the charter town's land); the module's `Report` carries them | sandbox + module | M | A boot with a house of two characters shows its house and seats in `/legends realm`, and a town they chartered on wild land as a barony |
| C2 [#2310](https://github.com/cybersicilian/exilecraft/issues/2310) | **Orders from play**: the seat's map table (diegetic, #1441) or letters you answer (#1698) send DECLARE, FABRICATE, SCHEME, STEAL, MARRY, GRANT/REFUSE | sandbox | L | A player presses a forged claim into a war from the table; an NPC's plot on them arrives as a signed letter |
| C3 [#2311](https://github.com/cybersicilian/exilecraft/issues/2311) | **Titles by grant and fealty**: a liege grants a barony to a sworn player city; a player house swears or takes fealty (SWEAR order) | turn | M | Tests and goldens for grant and oath, with #1426's free or sworn |
| C4 [#2312](https://github.com/cybersicilian/exilecraft/issues/2312) | **NPC houses forge claims** (a crafty or ambitious chancellor), so forging is a rule for all | turn | S | Goldens rewritten; histories stay varied |
| C5 [#2313](https://github.com/cybersicilian/exilecraft/issues/2313) | **Matches with players**: NPC houses propose matches to a player's character or heir; marriage claims both ways | turn + sandbox | M | A LIVE golden with a match made with a seated person |
| C6 [#2314](https://github.com/cybersicilian/exilecraft/issues/2314) | **Opinion between people** (Ian: build it): a person's regard for another from kin, deeds, grudges and traits; it drives plots, matches and factions | turn | L | Plots and matches read it; histories stay varied |
| C7 [#1927](https://github.com/cybersicilian/exilecraft/issues/1927) | **Council and court days** (unparked by Ian, 2026-12-05): a house's council seats, petitions heard on court days | turn + sandbox | L | Tests and a LIVE golden with a council that advises and petitions answered |
| C8 [#2315](https://github.com/cybersicilian/exilecraft/issues/2315) | **More schemes**: sway, befriend, abduct, expose a plot on you | turn | M | Each with a motive the ledger holds and a way it is found |
| C9 [#2316](https://github.com/cybersicilian/exilecraft/issues/2316) | **Strikes in play**: a player's plot ripens into an undertaking to carry out; an NPC plot on a seated person is staged near them | sandbox | M | A boot shows a signed plot become a fight at the player's home |
| C10 [#2317](https://github.com/cybersicilian/exilecraft/issues/2317) | **A house's law and heir; leaving the game**: a player house picks its succession law and heir; a deleted character's seat retires and passes its titles | turn | S | Tests |
| C11 [#2318](https://github.com/cybersicilian/exilecraft/issues/2318) | **The Realm pages of the Ledger**: your house, members, titles, claims, the plots you know of, with icons first | sandbox | M | A page per item, words on hover |

C1 unlocks everything in play; C3 and C5 are what make a player house a peer of NPC houses. Phases that rewrite the goldens
(C3, C4, C5, C6, C10) are flattened into one session when two are ready.

## Decisions (2026-12-05, defaults)

- **Companies are reported, not ordered.** The game's company register is the truth for membership; the turn reads it
  each season as it reads towns, and a company missing from a report that names any has disbanded. Nothing can drift
  out of step, and a resent report changes nothing.
- **Every character has a house.** Someone in no players' house is a company of one, so a lone adventurer can still wed,
  hold land, forge and plot; joining a house moves the person.
- **Titles belong to people.** A house's leader holds its titles; when the lead changes, they pass. A character who leaves
  takes nothing unless the house they left has no one to lead it.
- **Players do not age out of the records** (realms R8). A character's death in play is the game's; the seat stands.
- **The court step runs last**, after Telling, so a world without players gives the same history as before. What it
  records takes effect from the next season.
- **A player's war needs a reason** (the same goals an NPC's has), so pressing a claim means having one. The two live
  goldens were rewritten for it.
- **Oaths and grants** (C3, 2026-12-09): SWEAR (target a realm's top holding) swears a player house's free realm to a
  greater realm within reach, or, for a landless house, to the realm its seat town stands in, whose ruler (no player)
  grants it the barony under the town if the ruler holds it directly and it is not the seat. A liege takes any oath
  from a house it is not at war with; a player liege's own grants are not built. Court golden orders now include SWEAR.
- **Matches with players** (C5, 2026-12-09, by Ian's card): NPC houses court a player house's seated characters and
  heirs on the same score and coin as an NPC match; the house answers with ACCEPT (no order declines). The spouse
  comes into the player house (HouseJoined after Married), so only an NPC house's untitled non-heirs are offered:
  marriage alone never hands a player house a realm. The NPC house gains a marriage claim on the player's title; the
  player house gains one on the spouse's parent's title (father's first). Court golden orders now include ACCEPT.
- **A house's law and heir; leaving the game** (C10, #2317, 2026-12-09): the game reports a law and a named heir with
  each company (`CompanyView.law`, `.heir`; absent reads as LEADER and none). LEADER keeps the old rule (titles follow
  the leader). HEIR and ELDEST keep titles with their holder until that character is gone (retired, dead, or in
  another house), then pass them to the named heir, or the member longest in the records, else the leader. A seated
  character in no reported company (when the report names any) has left the game: `SeatRetired` drops the seat and
  marks the person gone as the dead are, without a death to tell, so no cause of death is made up. Retirement is read
  from the report, as disbanding is, so the game needs no deletion hook; titles left with no one in the house pass by
  the people's law the next season, as any dead holder's do.
- **Abduct and expose** (C8, #2315, 2026-12-09): ABDUCT (target a person) takes an heir, a living child of a titled
  person of an NPC house who holds nothing, for a claim on a parent's title (father's first) or a hot grudge on the
  heir's house; it hatches as a plot (blades or a knife), is found as any plot is, and struck, the heir joins the
  plotter's house as a ward (`HouseJoined`; kin still inherit by blood, so a ward can carry a title home to the
  abductor's house). Found after striking, the grudge burns at 80 and names the heir. EXPOSE (target a plot on the house
  that has signed) is the sign followed up: the sign is the motive, and the plot is found at once (letter taken,
  rumour, caught, confession by the sign), with the usual grudge. Sway and befriend wait on regard (C6, #2314). NPC
  rulers do not hatch abductions yet.
- **Every house forges** (C4, 2026-12-09): a crafty or ambitious NPC ruler forges a claim on a barony of another realm
  in reach of its seat on 4% of seasons, with the gap, the quarter chance of being found and the grudge a player's
  FABRICATE has (`Claims.forgeable`/`forge`, shared). It rewrites every golden: write them again with
  `EXILE_GOLDEN=write` and run `cargo test` (landed uncompiled under the no-build rule).

## C6 implementation notes (2026-12-22, #2314)

The repository is readable and Ian's decision above authorizes implementation. `Person.deeds` stores only public deed names (`beast`, `siege`, `contested`, `plot`), without a beneficiary or victim; it cannot establish that one person helped or harmed another. A grudge names its holder and opposing houses, an optional wronged person, and an event cause, but no individual perpetrator. A derived calculation must not attribute a deed or grudge to an invented person, nor expose an undiscovered plot. Design and test explicit attribution and directional regard before using it in plots, matchmaking and factions; keep Java and Rust behavior identical.

The required rolling Gradle runner failed before launching because the sandbox denied creation of `~/.cache/exile-build-slots/rolling/e0952b1711db`. The Java history fixtures must be regenerated through the permitted build queue and the Rust golden tests checked against them; the existing `RealmHistoryTest` checks variety. No opinion implementation or rewritten golden was landed. Resume #2314 with build-slot access, add focused decision tests, then run the Java history/golden tests and Rust parity suite.

## Ian's calls (2026-12-05, by card)

Also in [design-calls-realms.md](../progression/design-calls-realms.md).

- **Council and court days: unparked.** C7 (#1927) is open work again, inside this layer.
- **A player joins only their company's house.** Players marry NPCs, but the spouse comes into the player house; a
  player's character never joins an NPC house (C5 builds matches this way).
- **A player's plot strikes by the dice, then as a mission.** The dice decide by default, as for an NPC; C9 lets the
  player carry out the strike in the world for better odds.
- **Opinion between people: build it** (C6), shown on the Realm pages, read by plots, matches and factions.
