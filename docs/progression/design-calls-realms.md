# Design calls: the realm layer (houses, titles, claims, succession, schemes)

Calls for [docs/plans/ck3-layer.md](../plans/ck3-layer.md) and the realm rules (`libs/exile-rules` `realm`, its Rust port in
`libs/exile-sim/rules`), kept in their own file (design-calls-strategy-1205.md § Defaults). Rules that run while the world
is unloaded are canonical in Rust on SpacetimeDB; the golden fixtures are the contract (docs/plans/strategy.md § 4).

## The CK3 layer (2026-12-05)

Ian: "Build out CK3 layer." Calls, by Ian's cards where marked:

1. **Council and court days unparked** (Ian's card, over keeping them parked since 2 Dec). Slice C7,
   [#1927](https://github.com/cybersicilian/exilecraft/issues/1927).
2. **A player joins only their company's house** (Ian's card, over marrying into or serving an NPC house). Matches with
   NPCs bring the spouse into the player house ([#2313](https://github.com/cybersicilian/exilecraft/issues/2313)).
3. **A ripe plot strikes by the dice, then as a mission** (Ian's card, over dice only or always played). The dice decide
   by default, as for an NPC; C9 lets the player carry out the strike for better odds
   ([#2316](https://github.com/cybersicilian/exilecraft/issues/2316)).
4. **Opinion between people is built** (Ian's card, over house grudges and realm ties only). C6,
   [#2314](https://github.com/cybersicilian/exilecraft/issues/2314).
5. **Companies are reported, not ordered** (default). The game's company register is the truth; a company missing from
   a report that names any has disbanded.
6. **Every character has a house** (default). Someone in no players' house is a company of one (`c:<character>`).
7. **Titles belong to the house's leader** (default) and pass when the lead changes.
8. **Seated people never die of age, plague, flood or a starfall** (default, realms R8).
9. **The court step runs last** (default), so a world without players keeps its history.
10. **A player's war needs a reason** (default): a claim, or in reach a conquering people's or hated neighbour's land.
11. **Forging is player-only for now** (default); NPC forging ([#2312](https://github.com/cybersicilian/exilecraft/issues/2312))
    rewrites every golden, so it waits for the next turn session.
