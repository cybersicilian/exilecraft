# Monster Expansion hunts and Ledger (#1472)

Done means each of the five monsters has a usable Ledger bestiary entry with its part/weakness chart and remedies, each has a cooperative coin bounty at its act, and the upstream quest board is disabled after its replacement works.

1. Trace upstream guide, actual hitzone values, quest and party behavior against Ledger and Core contracts; check the existing book removal and act assignments.
2. Transfer the guide's lore, combat advice, parts, effectiveness and remedies into discoverable bestiary pages; check all five against their source and inspect in a client.
3. Implement data-driven Core hunt bounties and Ledger nodes with server-authoritative act gating, participant credit, repeatability and coin rewards; test the five acts, party rewards and persistence.
4. Disable the upstream quest entry points only once their replacement is available; test that old packets cannot start a hunt and that the new flow works in game.

## Findings

The existing bestiary has all five pages and accounts, but no per-part damage chart. Actual part values are registered in the port's `entity/custom/*Entity.java`, while the guide's illustrations and elemental ratings are in `data/monsterexpansion/monsterology/`. The upstream guide lists remedies in `screen/GuidebookScreen.java`. Hunter's Notes is already hidden in the recipe-viewer tag and both recipe IDs are in the progression recipe-removal rule.

Acts are Skrythe 2, Ignathos 3, Rakoth 4, Leivekilth 5 and Rhyza 8 (`docs/progression/ledger/hunt.csv`). Core's `crime/Bounty.java` explicitly says its board and coin await #1427; no general hunt-bounty implementation was found. The upstream quest packet starts tracking quests and the party manager supplies participants. Do not turn this off before a replacement is usable. Repeat hunts matter because the existing anchors spawn their monster only once (`docs/progression/families/hunt.md`).

The bestiary's behaviour translations now include concise source-derived fighting advice, including Flarevein and Frostvein. This is a partial transfer, not a weakness chart, full remedy page, bounty, or in-game acceptance. Remaining work stays on #1472.
