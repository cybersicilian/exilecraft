# Lanes: Roads and travel; Districts and real work

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/travel.md](../inventory/travel.md),
[../inventory/districts.md](../inventory/districts.md) (generated). Two small lanes, kept on one page.

## Roads, coaches, caravans and travel

Design docs: `docs/townsfolk-and-merchants.md` (roads, coaches, caravans), Via Romana roads (memory: roads for
players and towns, meandering on terrain; #1462, #1463), `docs/progression/design-calls-vanilla-systems.md` item 13.

**State today.** Commons `world/TownLinks` opens links between towns daily (by reach; towns of one realm joined
whatever the distance through `TownRealms`), `town/Transport` plans and `world/RoadWorks`/`RoadNetwork` build them
with the town's builders, and `compat/ViaRomanaRoads` charts them. Coaches (`CoachFares`, `Coaches`) and caravans
(Commons `world/Caravans`, Legends `roads/CaravanRoads`, `MerchantCircuits`) run along them. Generated settlements
(7914b780) are Commons towns, so links open to them by reach with no new code. #2699 (settlements lane) checks that
and adds steading footpaths.

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2699 | (settlements lane) generated towns get links; steadings get a footpath | M | #2697 | code |
| 2 | #1465 | Road tamper: an Eco-style stamper turning one tile into road. Ian decided "stamping does not chart": the player walks the road with Via Romana's map to chart it. Its DESIGN-CALLS entry is not written yet. The body says it depends on `claude/via-romana-roads` landing (check whether it has) | M | branch check | code |
| 3 | #1489 | Signal smoke as a Via Romana waypoint (Ian picked it by card, 2026-12-01) | S | none | code |
| 4 | #1859 | Townsfolk haul hand carts and supply carts from the town yard. Lean: no cart carries goods a player could take for free | M | none | code |
| 5 | #1390 | Many roads: problems short of built roads, and problems missing from `problems.json` (`check_problems.py`) | M | none | code |

Related, other lanes: #2326 link planning moves into the database (sim lane); #2206 terrain travel time changes
`econ_road` (economy lane); #1860 a town's yard cart taken is theft (crime lane).

**Owns:** Commons `world/RoadWorks`, `RoadNetwork`, `compat/ViaRomanaRoads`, `town/Transport`, the yard and carts.
`TownLinks` is shared with the settlements lane's S-B sub-lane: take turns on it.

## Districts, real work and town workers

Design: `docs/plans/districts.md` (D0-D11; Ian's calls: real work replaces abstract output, every job wears a tool,
open pits only, plus Pasture, Stockpile and a Workshop quarter). Rules: `libs/exile-rules/.../rules/district/`
(`Districts`, `DistrictKind`, `DistrictYield`, `Cells`, `FieldPlan`, `PasturePlan`, `PitPlan`, `RoadGrade`,
`WoodlotPlan`, each with a JUnit test). Command: `post/Zoning`, `client/LayerBar`, `role/work/*` (`TradeStations`,
`RealWork`).

**State today.** D0-D7, D10, #2453 and follow-ups #2463-#2466 are closed (landed, mostly uncompiled per the monolith
rule). Left open:

| Issue | What | Status and next step |
|---|---|---|
| #2441 | Tracking epic | Closes when D8 and D9 do |
| #2450 | D8: residential districts raise houses as the town needs bedrooms | **Code in place** (checked 2026-12-07): `Sites.find` puts a blueprint in the largest painted district of its kind; `VillageGrowth.weight` favours stages meeting `Needs.bedroomsShort`. The done-when GameTest is written, uncompiled (2026-12-08): Command `role/growth/ResidentialGameTest`. Left: run it in Ian's build. A lot next to a road is #2748 |
| #2451 | D9: the workshop quarter | **Code in place, uncompiled (2026-12-08):** same path with `Needs.shortTrades`; raised workshops are fitted for their trade (`role/growth/Fittings`: station + in/out crates by the work spot, from the stores; the smith gets a bench vise, crate chalked for iron). Done-when GameTest `role/growth/WorkshopGameTest`. Left: run it in Ian's build. Other trades' fittings #2749; generated settlements' workshops fitted too, lids chalked at founding (#2750, uncompiled; GameTest `aGeneratedSmithyHasItsViseAndBothCratesAndItsInCrateChalkedForIron`) |
| #1526 | A collier for fuel and a bookbinder for books | Waits on #1525 (check it); the trades need their rooms |

**Shared with the defence lane:** `post/Zoning`, `client/LayerBar`, `role/work/*` (the defence lane's #1921 and #1911
touch `Mender`/`Repairs`). One session at a time in those files.

### Progress

- 2026-12-07 — trails wear a dirt footpath one block wide (`RoadWorks.wear`, `Transport.Link.worn`, saved as `worn`), #2699; uncompiled.
