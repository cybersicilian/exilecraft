# Realm economy and diplomacy: deepening to CK3 grade

See [The Council](three-scales.md#the-council) for the implemented player controls, including the difference between a reserve, a road estimate and a treaty.

Ian, 2026-12-02: "Let's flesh out the NPC mechanics, the CK3 mechanics, and the tower defense mechanics", then, of
this lane: "I'm more interested in economic and diplomatic gameplay for the Ck3 slice over the internal affairs".
So this plan is about **goods, coin and standing moving between towns, realms and the players' house**, as players
feel them, mostly in multiplayer. Internal affairs (court, council, vassal petitions) are parked (§ Parked). The NPC
lane (townsfolk) and the defence lane (sieges, invading factions and tribute to them) have their own plans.
The houses, titles, claims, succession and schemes that players live in (Ian, 2026-12-05: "Build out CK3 layer")
have their own plan with its gap list: [ck3-layer.md](ck3-layer.md).

**Done when** prices along the roads answer the realms' wars and pacts, players can profit from, carry and change
that trade, and the players' house deals with NPC houses (pacts, tribute, gifts, envoys, marriages) by the same rules
NPC houses use, with every deal coming back to them as something in the world.

## How players feel it

| Moment | What players see | What they can do | Phase |
| --- | --- | --- | --- |
| A border | Goods cost more on the far side of a realm's border: its toll is a share of every price | Haul goods across themselves; settle in the realm with the open roads | 0, 1 |
| A war | The roads between the warring realms shut. Grain climbs in the realm cut off from its breadbasket; a rumour says why | Run the blockade for profit, or feed the hungry town for its standing | 0, 1 |
| An embargo | Two realms that hate each other trade nothing even at peace | The same; or mend it (gifts, envoys) | 0, 6 |
| A trade pact | Two realms drop their tolls; prices between them close up over a few days | Carry the treaty as an envoy; trade on the opened road | 4 |
| A rich realm | A realm that trades well raises more swords and builds walls; it wins wars it would have lost | Trade with a realm to lift it, or starve one of trade | 3 |
| Tribute | A weak realm pays a strong one each season, or swears to it | The players' house offers or takes tribute and fealty | 5, 8 |
| An envoy on the road | An envoy with a gift and an offer walks between seats | Escort, rob, or carry it for a realm (the Envoy title, R8) | 6 |
| A caravan | A caravan forms at a market and posts an escort contract | Escort it, rob it, or run your own cargo on the link | 7 |
| The players' house | Offers come by letter: a pact, a match, tribute owed, a war's terms | Answer them; one answer for the whole company | 8 |

## How a world-turn change lands

The Java rules are the truth until [#1756](https://github.com/cybersicilian/exilecraft/issues/1756); the Rust crate
(`libs/exile-sim/rules`) ports them and must reproduce six golden histories (`libs/exile-sim/rules/tests/fixtures`,
written by `GoldenHistoryTest`), two of which carry player houses and random `PlayerOrder`s. **Any new state field,
event, `Tuning` field, order kind or change to a step breaks both sides at once.** A phase marked *turn* is one
session that does all of it: change the Java step and its JUnit test (bump `RealmVersion.CURRENT` if saved records
change shape); rewrite the fixtures (`EXILE_GOLDEN=write`, as `GoldenHistoryTest` documents); port to
`libs/exile-sim/rules/src/realm`; `cargo test` until parity holds; land them together. Phases that share a codec
change are flattened into one session. A phase marked *sandbox* reads the records and touches no fixture.

## Audit: what exists

Reach: **Run** = in a default world today. **Sim** = only when `config/exile_core-sim.toml` names a simulation server
(default off; nothing on Maincloud), compiled and tested, never seen in a world. **Compiled** = nothing in play calls
it. **Doc** = written down only.

### Economy

| Piece | Where | Reach | What it does |
| --- | --- | --- | --- |
| Commodities | Commons `economy/Commodity`, `CommodityRegistry` (staple, regional, crafted, peoples' kinds) | Run | Bulk goods with base prices and tiers |
| Prices, coins, inflation | `economy/Market`, `PriceLevel`, `Coins`, `Treasury`, `Coffer` | Run | Price from stock against target; coins only move |
| Town-to-town trade | `economy/trade/TownTrade`, called daily from `world/TownLinks` | Run | Surplus to the short town along a link, cargo a day, road loss, a tab for food on credit. **Called with free terms** |
| Links towns build | `town/Transport` | Run | Trail, road, river, train; range and cargo |
| Regional staples | `economy/trade/RegionalStaples` | Compiled | 2-3 cheap staples per town from land; not wired ([#1459](https://github.com/cybersicilian/exilecraft/issues/1459)) |
| Bales, crates, casks; caravans with escort contracts | docs/realms.md R3 | Doc | ([#1422](https://github.com/cybersicilian/exilecraft/issues/1422)) |
| Travelling merchants | Legends `roads/Merchant*`, `RoadPlanner`, `TravelerEntity` | Run | Buy spare, walk to a dearer town, sell; players trade with them |
| Town ties | Legends `relief/TownTies` | Run | Aid raises, neglect lowers; migration reads it. Does not reach the turn (#1845) |
| Tithe up the chain | rules `realm/step/Tithe`, `Purses` | Sim | Vassal seat pays liege seat a share of income; draws are capped by the purse |
| Loot and peace tribute | `step/Siege`, `step/Peace` | Sim | A sack takes coin; a peace may take a quarter of the loser's purse, once |
| Wealth and power | `calc/Power` | Sim | Levies and defence come from people, guards, mood, walls, stores. **Coin buys nothing** |
| The realms' towns | `history/SyntheticTowns` | Sim | The turn's own town ledgers; Commons' towns aren't reported yet ([#1845](https://github.com/cybersicilian/exilecraft/issues/1845)) |
| **The realms' law on the roads** | rules `realm/trade/TradeLaw`; Commons `TownTrade.Law`; Legends `realm/RealmTrade` | Compiled (built now) | § Built now |

### Diplomacy

| Piece | Where | Reach | What it does |
| --- | --- | --- | --- |
| Standing between realms | rules `calc/Relations.tie` | Sim | R = mean border town ties + 20 allied + 15 married − 30 hostile peoples − grudge heat/5 |
| Alliances | `step/Relate`, `model/Pact` | Sim | Form at R ≥ 60 with a marriage or a shared enemy; break below 20 (BETRAYED grudge); allies join wars |
| Truces | `step/Peace` | Sim | After every peace |
| Marriages | `step/Matchmaking` | Sim | NPC heirs wed by score; an alliance and a claim each way. NPC houses never pick a player-house person |
| Wars and peace terms | `step/Wars`, `Siege`, `Peace` | Sim | Casus CLAIM, CONTEST, REVOLT, CONQUEST, HOSTILITY; terms cede, tribute, artifact; Starwatch witness |
| Fealty between houses | `step/Unrest.fealty` | Sim | A small free barony may swear to a strong friendly neighbour of its own people |
| Player orders | `world/PlayerOrder` GRANT, REFUSE, MARRY, DECLARE, HOLD_PEACE | Sim | Read by Unrest, Matchmaking, Wars. No trade, tribute or gift kinds |
| Player house in the records | companies, [#1849](https://github.com/cybersicilian/exilecraft/issues/1849) | Doc | No game code makes a `House` with `player=true` |
| Envoy title, gifts | docs/realms.md R8; story `Reward.Title` | Doc / Compiled | Nothing carries an offer between rulers |
| Letters you answer | [#1698](https://github.com/cybersicilian/exilecraft/issues/1698) (another session) | In progress | The channel offers should come by |
| Rumours of the realms | Legends `realm/RealmRumours` | Sim | Townsfolk tell nearby off-screen events (wars, pacts, peace) |
| Tribute to invading factions | `exile_legends/factions/**` | Run | Defence lane's, not this plan's |

### Where each rule lives

| Rule | Java | Rust | Truth |
| --- | --- | --- | --- |
| World turn (tithe, purses, relations, pacts, wars, peace, fealty) | `libs/exile-rules` `realm/**` | `libs/exile-sim/rules`, golden parity | Java until #1756 |
| Running the turn | `rules/sim/SimClient` | `libs/exile-sim/module` (`turn`, `do_deed`, …) | Rust module, local only |
| Trade law, prices, town trade, merchants | `realm/trade`, Commons `economy/**`, Legends `roads/**` | none | Java, sandbox |

## CK3 mapped to ours

A mechanic stays only with one verb a player or a step performs. No currency that only gates.

| CK3 | Ours | Call | Verb | Why |
| --- | --- | --- | --- | --- |
| Gold | Town treasuries; coins only move | Keep | *pay* | Exists; realms' purses are their seat towns |
| Taxes, vassal contracts | `Tithe` | Keep | *levy* | Exists |
| Trade (CK3 has little; R3 is ours) | Commons trade on links, merchants | Keep | *haul* | The reason prices differ |
| Tolls and embargoes | `TradeLaw` (built) | Keep | *toll*, *shut* | Prices answer war and standing |
| Trade agreements | new `Pact.Kind.TRADE` | Keep | *treat* | A pact that opens roads |
| Tributaries | peace tribute (once) | Deepen | *render* | Tribute each season, for protection |
| Vassalage between realms | `Unrest.fealty` | Keep, open to players | *swear* | Exists for small baronies |
| Alliances, marriage alliances | `Relate`, `Matchmaking` | Keep | *ally*, *wed* | Exist; NPCs court players (Phase 8) |
| Truces, peace terms | `Peace` | Keep | *settle* | Exist |
| Send a gift | none | Keep | *give* | Standing for coin or goods |
| Envoys, diplomatic range | Envoy title (R8) | Keep, cut range | *carry* | An envoy is a traveller on the road, not a range stat |
| Men-at-arms, mercenaries | none | Keep as wealth into power | *hire* | Coin becomes levies and walls |
| Buildings, development | Commons towns grow | Merge | none | Towns already build and grow |
| Prestige, renown as currency | none | Cut | none | Standing comes from deeds |
| Coalitions, struggles, diplomatic range | none | Cut | none | No verb players feel yet |
| Court, council, schemes, secrets, factions | built and parked | Parked | — | § Parked |

## Gaps

| # | Gap | Phase |
| --- | --- | --- |
| G1 | ~~The law on the roads is built but Commons' daily trade and the merchants don't ask it yet~~ Built: towns, merchants and players' toll posts obey it (§ Phase 1) | 1 |
| G2 | Players' own trade and towns never reach the turn: Commons' towns, ties and treasuries aren't reported | 2 (#1845) |
| G3 | Coin buys no power, so trade can't change a war | 3 |
| G4 | No trade pacts; embargo only by standing, never as an act of war or alliance | 4 |
| G5 | Tribute is once, at peace; no tributaries | 5 |
| G6 | No gifts or envoys; standing moves only by ties, marriage, alliance and grudges | 6 |
| G7 | No caravans or bulk units (R3) | 7 |
| G8 | The players' house can't deal with NPC houses (#1849), and offers have no channel (#1698) | 8 |
| G9 | Player towns aren't free or sworn, so their trade terms can't follow a choice (#1426) | 9 |
| G10 | The off-screen towns don't trade with each other in the turn | 10 |

## Built now (Phase 0): the realms' law on the roads (*sandbox*)

| Piece | File | What |
| --- | --- | --- |
| The law | `libs/exile-rules/.../realm/trade/TradeLaw.java` | From the records: free within a realm, between allies, on unclaimed land; shut at war, or by embargo at standing ≤ −60; else a toll of 2‰ of the price per point below 60, at most 25%. `neighbours` lists the law into each bordering realm |
| Trade under a law | `mods/exile-commons/.../economy/trade/TownTrade.java` | `Terms` gain `open` and a share toll (`tollPermille`), counted in thousandths so cheap staples pay; a `Law` gives terms per way; `law()`/`setLaw()` hold the current one (free by default) |
| The glue | `mods/exile-legends/.../realm/RealmTrade.java`, `RealmInit.java` | Sets the law from the records when a world opens (free again on stop); the toll is kept by the town goods enter |
| Seeing it | `mods/exile-legends/.../realm/RealmCommand.java` | `/legends realm` lists the law into each neighbouring realm, in plain words with its number |
| Tests | `libs/exile-rules/src/test/.../realm/RealmTradeTest.java`; `mods/exile-commons/src/test/.../TownTradeLawTest.java` | Run with plain `javac` and JUnit, all pass (5 + 5, and the 8 old `TownTradeTest` cases) |

In four 120-year test histories, crossings between neighbours came out mostly tolled (7-14%, a few up to 20%), with
1-4 alliances and 0-4 embargoes per history. **Limits:** Standing is read on the towns the
records were opened with (#1845). A town in no surveyed overworld land trades free. Player towns follow their land's
realm until free or sworn exists (#1426).

## Built (Phase 1): the law in play (2026-12-03, compiled, not booted)

| Piece | File | What |
| --- | --- | --- |
| Towns' daily trade | `exile_commons/world/TownLinks.java` | Hauls under `TownTrade.law()` |
| Merchants | Legends `roads/MerchantRules`, `MerchantCircuits` | Never take a shut road; rank legs by gain net of toll; pay the toll from the purse to the buyer town's market on selling |
| Toll post rules | `libs/exile-rules/.../realm/trade/TollPost.java`, `realm/calc/Arms.java` | A load's toll (thousandths, rounded up); where a route crosses a border (nearest the middle); which side of the boom; a house's arms from its banner seed |
| The post | Legends `realm/toll/` (`TollPostBlock`, `TollBarBlock`, `TollPostEntity`, `TollGate`, `client/TollPostRenderer`) | Post and five-block boom; board shows each way's arms and share; laden players pay on walking up or using the post; empty-handed pass free; shut roads chained and never lift |
| Raising posts | Legends `realm/toll/RealmTollPosts.java` | Once a minute, for each overworld link's route that crosses a border, a post at the crossing on the road; raised again a day after one is lost |
| Models | `tools/textures/toll_post.py` | Works-kit boxes on Exile Core's works textures |
| Tests | `TollPostTest` (7, pass); `MerchantsTest` (+2); `realm/toll/TollGameTest` (5, written, not run) | |

Not built: being caught smuggling (#1939, crime); goods in carts, contraptions and closed packs aren't counted
(#1940); the boot check in Done when (#1941).

## Built (Phases 4 to 6): the realms treat, pay tribute and give (2026-12-13, not compiled; Rust tested)

Ian's "Ship diplomacy only" (2026-12-11) ships these three. The Java rules and their test (`RealmDiplomacyTest`) are
written and not compiled; the Rust twin (`libs/exile-sim/rules`, `tests/diplomacy.rs`) builds and passes. No new
event: a deal is a `Pact` (`PactMade`, `PactBroken`), coin is a `TitheMoved`. The numbers are in `calc/Diplomacy`.

| Piece | Rule | Where |
| --- | --- | --- |
| Trade pact (#1916) | Bordering realms at peace open their roads at standing 40 for ten years: no toll, and +10 standing. A player house is bound only by its `TREAT` order (taken at 20). Under 10 the stronger breaks it off, without a grudge | `Pact.Kind.TRADE`, `step/Relate`, `trade/TradeLaw` (`PACT`) |
| Embargo with a war (#1916) | A declared war breaks the trade pacts of both sides, their allies and those who join with the enemy's leader, and shuts their roads to it while the war lasts | `step/Wars`, `Relations.embargoed`, `TradeLaw` (`ALLY_AT_WAR`) |
| Tribute (#1917) | A free realm three times a bordering one's power, of another people, may ask (1 in 20 a season). At standing -20 or better the weaker pays a tenth of its seat's income each season for twenty years and is defended as an ally; no war between them. Refused, or stopped (standing under -40, or the payer outgrows two thirds of its protector), the stronger holds a `TRIBUTE` claim on it | `Pact.tribute`, `Claim.Kind.TRIBUTE`, `step/Relate`, `step/Tithe`, `step/Wars` |
| Gifts (#1918) | A gift the receiving seat notices (a tenth of its seasonal income, summed over the season) leaves goodwill: +10 standing for two years, renewed by another. Realms send their own (a twentieth of the seat's purse) to a stronger neighbour on cool terms. Players give ten topaz at a time from the Council Map Folio | `world/Gift`, `WorldView.gifts`, `Pact.Kind.GOODWILL`, the module's `Act::Gift`, Legends `RealmOrders.gift` |

| Envoys (#1918) | A realm's own gift walks: an envoy sets out from the giver's court for the receiver's with the purse on its back (three on the roads at most). Walk with it and both courts' towns remember it; kill it and the gift never comes; a character with the Envoy title of either house stoops to it and carries the casket in themselves. A gift that never came (robbed, lost, or dropped by its carrier) is sent on as a gift of less than nothing, and the seat that waited takes its goodwill back the next season (`PactBroken`, no grudge) unless a gift it notices came beside it | `step/Relate` and `relate.rs` (`given`), Legends `roads/RealmEnvoys`, `Traveler.Role.ENVOY`, `chronicle/roads.json` |
| Envoy goods, a player's envoy, the hold-up (#3456) | A realm's envoy carries up to half its gift as goods the town at its court has to spare; they join the receiving town's stores. A player house's gift from the Folio (the trade goods in hand at their worth, else ten topaz) sets out with an envoy of its own and counts when it comes in. An envoy held at weapon-point gives up the whole casket and goes home alive (Highway Robbery) | Legends `roads/RealmEnvoys` (`load`, `send`, `heldUp`), `roads/HoldUp.casket`, `realm/RealmOrders.gift` | Not compiled, not booted |

Not built: gifts of goods at their worth, and an envoy for a player house's own gift (the player hands it over at
the Folio). The envoy and its rule are not compiled in Java and not seen in a boot; the Rust rule is tested
(`cargo test --test diplomacy`). The golden histories change (new pacts and coin moves) and are regenerated under Gradle: `EXILE_GOLDEN=write ./gradlew
:exile-rules:test --tests '*GoldenHistoryTest'`, then `cargo test --test golden` in `libs/exile-sim/rules`.

## Phases (riskiest first)

| # | Phase | Kind | Size | Player gets | Done when |
| --- | --- | --- | --- | --- | --- |
| 0 | The realms' law on the roads | sandbox | M | Prices that answer war and standing | Built; tests pass |
| 1 | The law in play, and players' cargo | sandbox | S | Border prices, embargo gaps, a toll post on the road | `TownLinks` and merchants use the law; a boot shows two linked towns across a border trading tolled, and shut by a forced war |
| 2 | Commons' towns, ties and treasuries in the turn | sandbox + module | L | What players trade and build changes realm standing and purses | #1845 done; a Commons town's ties move `Relations.tie` |
| 3 | Wealth into power | turn | M | Rich realms raise more swords and walls | `Power` reads a purse-bought levy; 300-year histories stay varied (no snowball); golden + `cargo test` |
| 4 | Trade pacts and embargoes as acts | turn | M | Realms treat for open roads and shut them on their enemies' allies | `Pact.Kind.TRADE`; embargo joins a war's side; golden + cargo |
| 5 | Tributaries | turn | M | A weak realm pays each season for protection | Tribute contract with rate and protector; breaking it is a casus; golden + cargo |
| 6 | Gifts and envoys | turn + sandbox | M | Standing bought with gifts; envoys on the roads to escort or rob | A GIFT deed raises standing; envoy travellers carry offers; golden + cargo |
| 7 | Caravans and bulk units | sandbox | M | Caravans to escort, rob or join | R3's bale/crate/cask and escort contracts (under #1422) |
| 8 | The players' house deals with NPC houses | turn + sandbox | L | Pacts, tribute, fealty, gifts and matches with the players' house, by letter | New `PlayerOrder` kinds; NPC houses propose to the player house; answers as deeds via #1698 letters; needs #1849 |
| 9 | Free or sworn player towns' trade | sandbox | S | Sworn towns trade free inside the realm; free towns pay its toll | Terms follow the town's choice (#1426) |
| 10 | Off-screen trade in the turn | turn | L | Realms far away still feed or starve each other | Aggregate trade between the records' towns each season, under `TradeLaw` |

Order: 1 first, because it shows whether tolls and embargoes are felt in a real world before anything is built on
them. 2 unlocks every phase that lets players' trade change politics. 3, 4 and 5 each rewrite the goldens; flatten
any two that are ready at once. 8 waits on #1849.

## Calls for Ian

**Decided by Ian, 2026-12-02 (card):** players' carts and packs pay at toll posts on the road and may go round them, losing standing if caught (#1914); a realm's purse hires levies and walls, so trade can swing wars (#1915). Tribute in coin stands at its default.

| # | Call | Options | Default |
| --- | --- | --- | --- |
| 1 | Do players' own carts and packs pay realm tolls? | (a) no, only towns and merchants pay; (b) yes, at a toll post on the road, which players may go round (smuggling: standing lost if caught) | **(b)**: smuggling is a road (many roads), and the toll is visible |
| 2 | May coin buy war strength? | (a) yes, a realm's purse hires levies and walls, so trade swings wars; (b) no, power stays from people | **(a)** |
| 3 | Tribute to the players' house in coin | (a) yes, paid each season to the house's seat; (b) only protection and standing, no coin | **(a)**, capped by the payer's purse as all draws are |

## Wiring left in other sessions' files

| Step | File (owner) | One line |
| --- | --- | --- |
| The players' house in the records | `exile_core/company/**` (companies, #1849) | Create the house as a `House` with `player=true` |
| Commons' towns into the turn | `exile_commons/**` (#1845) | Report towns, ties and treasuries in place of the opened towns |

## Issues (filed 2026-12-02)
The lead files these. #1422, #1426, #1459, #1845, #1849 and #1698 already exist.

**1. Realm trade: the law on the roads in play (TownLinks, merchants, toll posts)** [#1914](https://github.com/cybersicilian/exilecraft/issues/1914)
What: `world/TownLinks` passes `TownTrade.law()`; merchants skip shut legs and pay tolls; a toll post at a road's
border crossing charges players' carried goods at the same share, with going round it as a choice. Why: the law is
built but nothing in play asks it. Where: `exile_commons/world/TownLinks`, Legends `roads/Merchant*`, a toll post
block or keeper in Legends `realm/`. Done when: a boot shows two linked towns across a border trading tolled, then
nothing after `/legends realm turn` forces a war, and a merchant refuses the shut leg.

**2. Realm economy: coin into power** [#1915](https://github.com/cybersicilian/exilecraft/issues/1915)
What: a realm's seat purse hires levies (mercenaries) and raises walls each season at set prices; `Power` counts
them; they cost upkeep and leave when unpaid. Why: trade and tolls should be able to decide a war. Where:
`realm/calc/Power`, a new step or `Tithe`, `model/Holding`, Rust port. Done when: tests show a richer realm's levy
rises; 300-year histories keep realms of several sizes; golden + `cargo test` green.

**3. Realm diplomacy: trade pacts and embargoes as acts** [#1916](https://github.com/cybersicilian/exilecraft/issues/1916)
What: `Pact.Kind.TRADE` forms between bordering realms at good standing (or by a player order), waives tolls and adds
to standing; a realm at war asks its allies to shut their roads to the enemy. Why: diplomacy players can see as open
or shut roads. Where: `model/Pact`, `step/Relate`, `step/Wars`, `realm/trade/TradeLaw`, Rust port. Done when: tests
for forming, breaking and allied embargo; golden + cargo green.

**4. Realm diplomacy: tributaries** [#1917](https://github.com/cybersicilian/exilecraft/issues/1917)
What: a weak realm bordering a strong one may become its tributary: a rate of its seat's income each season for the
protector's defence (the protector joins its wars); refusing or breaking it is a casus. Why: CK3's tributaries, and
the money side of vassalage. Where: `model/Pact` or a new `Tribute` row, `step/Relate`, `step/Wars`, `Purses`, Rust
port. Done when: tests for offer, payment, protection and breach; golden + cargo green.

**5. Realm diplomacy: gifts and envoys** [#1918](https://github.com/cybersicilian/exilecraft/issues/1918)
What: a GIFT deed (coin or goods to a realm's seat) raises standing between the giver's realm and the receiver's;
envoys walk the roads between seats carrying gifts and offers (a traveller kind beside merchant, refugee and
pilgrim) that players may escort, rob or carry with the Envoy title. Why: a way to mend standing other than war and
marriage. Where: `world/WorldView` (gifts), `calc/Relations`, the module's deeds, Legends `roads/` and `realm/`.
Done when: a gift deed raises `Relations.tie` next season in a test; an envoy is seen on a road in a boot.

**6. Realm trade: players' house deals with NPC houses** [#1919](https://github.com/cybersicilian/exilecraft/issues/1919)
What: `PlayerOrder` kinds for trade pact, tribute (offer or pay), fealty and gift; NPC houses propose pacts, matches
and tribute to the player house; offers arrive as #1698 letters and answers go back as deeds. Why: the company as a
diplomatic actor. Where: `realm/world/PlayerOrder`, `step/{Relate,Matchmaking,Unrest}`, Legends `realm/`, Rust port.
Needs #1849. Done when: a LIVE fixture shows a pact, a tribute and a match made with a player house; golden + cargo.

**7. Realm economy: off-screen trade between the realms' towns** [#1920](https://github.com/cybersicilian/exilecraft/issues/1920)
What: each season the records' towns trade surplus with linked towns under `TradeLaw`, moving stores and coin, so a
far famine or embargo shows in prices and purses. Why: the world's economy goes on unwatched. Where: a new step,
`history/SyntheticTowns`, Rust port. Done when: tests show prices converge under open law and diverge under embargo;
golden + cargo green.

Phase 7 (caravans) is #1422's remaining scope; phase 9 is #1426's; phase 2 is #1845.

## Parked: court and internal affairs

The code is saved on [#1927](https://github.com/cybersicilian/exilecraft/issues/1927).

Built first and set aside by Ian's redirect, saved outside the tree (the files and the `RealmSeasons` hook as a
diff): the court docket, the council's autopilot and four offices (`realm/court`), the opinion breakdown and
forecast (`realm/step/Regard`, `Forecast`), Legends `RealmCourt`, and `RealmCourtTest`. With it are parked: factions
that demand by grievance, secrets as leverage, NPC proposals at court days, the court day and map table in the
seat (#1441), and the five court calls (who answers at court, whether the turn waits, plots on the player house,
leverage both ways, a fifth office). Plots (#1702) stay planned as before.

## Decisions (2026-12-02)

- The first slice sits beside the turn, so no golden fixture or Rust changes: the law reads records, the sandbox
  applies it.
- A toll is a share of the price, not a flat copper, so it holds under inflation and on cheap and dear goods alike;
  it is counted in thousandths of a copper and paid in whole ones.
- The town goods enter keeps the toll (the realm's customs post): coins stay in circulation near the border, and no
  sandbox coffer is needed until phase 2 brings Commons' treasuries into the turn.
- The trade law's numbers are constants in `TradeLaw`, not `Tuning`, because `Tuning` is in every golden fixture.
