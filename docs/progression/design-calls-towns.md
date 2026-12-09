# Design calls: merchants, traders and roads between towns

Calls for docs/townsfolk-and-merchants.md (roads, coaches, merchants) and docs/realms.md (roads between realms), kept in their own file (design-calls-strategy-1205.md § Defaults).

## Merchants, traders and roads between towns (2026-12-05)

Ian: "towns need merchants, traders, and roads" and "roads between cities and settlements especially in the same
realm"; then "roads for Via Romana shouldn't allow fast travel with the sign; it should allow the skyrim-esque cart
mechanic". Calls, by Ian's cards where marked:

1. **Between realms, by reach only** (Ian's card, over joining every realm's capital into one network). A realm's
   towns are joined by realm roads to its capital (#1948); towns of two realms, and towns in no realm, link only when a
   road can reach (768 blocks), with toll posts where they cross.
2. **Road gangs scale with size** (Ian's card). A town lays its roads with its builders or one hand per 8 townsfolk,
   whichever is more (`TownLinks.builders`); before, only builders did, and fresh villages had none, so their links
   stayed trails.
3. **No sign fast travel; coaches** (Ian, in words). Via Romana's sign warp is off (exile_compat mixins). Each town
   road's signpost is a coach stop: a board of every town the roads reach with its fare (a copper per 16 blocks, at
   least 8), paid into the town's treasury; the view goes dark and you step down at the other town. Defaults: no
   time skip (multiplayer), the ride is two seconds of dark, not a ride you watch; no carter or cart stands at the
   stop yet (#2330). This replaces calls 2 and 5 of "Via Romana is the road system" in
   DESIGN-CALLS.md (fast travel between signposts, Traveller's Fatigue as its cost).
4. **Merchants scale with the network:** one per two links, up to 64 on a server (was 12), not counted against the 48
   refugees and pilgrims.
5. **A faction capital is one town**, founded at its middle (`#exile_commons:one_town`, #1686).
6. **Town roads are charted end by end**: signposts as each end loads, heights kept from paving, so a road is charted
   without both towns loaded at once.
