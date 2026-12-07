# Design calls: the cross-session strategy (Ian, 2026-12-05)

These are the calls that came out of merging the ten roadmap sessions into one strategy ([docs/plans/strategy.md](../plans/strategy.md)). The first eight are Ian's. Seven came by question card and one by message. The defaults after them are agents' calls, and Ian can overturn any of them.

## Ian's calls

| Call | Verdict | Issue |
|---|---|---|
| The factory rung of each processing ladder: Create's machine on a belt, or a formed multiblock? | **Both, by act.** Create's machine on a belt at Acts 1-2. From Act 4, a formed factory on the Exile form step that adds a new step (grading, offcuts into parts, sorting), never only throughput. | #2365 |
| Mekanism and Industrial Foregoing, which Ian asked the multiblocks session to consider | **Borrow designs**, no jars. Ian's later card in the multiblocks session settled which ones: "All 17 stand", the 17 native formed machines he picked there, including the Act 6 ore tier ([design-calls-multiblocks.md](design-calls-multiblocks.md)). | #2340-#2360 |
| Create: Deep Seas, for sealed hulls and underwater travel | **Trial it.** Pin it and check its seal at the next boot. Keep it if a hull holds air. | #2367 |
| Create's Factory Gauge and Redstone Requester, at Act 4 against Act 8's recursion signature | **Act 8, second road** beside AE2. AE2's assembler and pattern provider move to Act 8 as well. | #2368 |
| Two pocket worlds (Cyberspace at Act 7, Iron's pocket dimension at Act 8) | Ian: "Let's keep cyberspace, and actually somehow make it an extension of applied energistics". Cyberspace is the one pocket world and Iron's pocket dimension is cut. By card on how: an **extra storage option in your network**, where what you store exists as tiny blocks laid out in your Cyberspace, overlapping with spatial storage: Act 9 Spatial IO captures land in the same Cyberspace, replacing AE2's spatial dimension (confirmed by card, 2026-12-05). You **jack in at any ME terminal**. The recipe is **pack carbon + AE2** (the emerald goes). Inside you **build freely** and **see the network** as light. | #2375 |
| Wither: Reincarnated and YUNG's Better End Island, on trial beside our reworks | **Keep both as bases.** Our Wither (#2293) and Ender Dragon (#2295) reworks build on their code and structures rather than from scratch. | #2372 |
| Belt tiers and AE2 | Ian: "there should perhaps be a few tiers of create belts ... I don't necessarily want to use item transport pipes, but AE2 can help facilitate that as well, though AE2 should also be more expensive". By card: **4 body tiers** (kelp at Act 0, brass-laced at Act 2, steel mesh at Act 4, sealed at Act 7) plus the hard-light conveyance (the Lumen, docs/plans/belt-power.md). For AE2: **pricier parts, strict channels, a running cost**. Item movers stay at Act 7. | #2392, #2394 |
| Item logistics | Ian: "I'd also like create's belts to underpin satiscraftory / minetorio / item logistics in general." Create's belt is the one belt at every act. | #2369 |

## Defaults (agents' calls; Ian can overturn)

| Call | Default | Instead |
|---|---|---|
| Satiscraftory's lane belts under the one-belt call | Cut as blocks, replaced by the belt bodies (#2392) and drives (belt-power.md), all fitted in place. | Keep the lane belt as a Create-compatible long-haul block |
| MineTorio's bots | Keep flying delivery and repair. They meet the belt at Create depots. | Bots cut; Create covers it all |
| MineTorio's five logistic chests (#2388) | **Cut.** A Create depot is the bots' end: a filtered depot requests, an unfiltered one provides. No MineTorio chest network sits beside the belts (strategy § 3). Rows cut 2026-12-06. | Keep the chests: Create funnels already reach them |
| Boss material against the age's core material | Two jobs: the core material is the age's working metal, the boss material is a trophy with its own verb, and both have rows in `material-roles.md`. | The boss material is the core material |
| Java or Rust for the simulation rules | A rule that runs while the world is unloaded is Rust on SpacetimeDB. A Java twin stays only where the game needs it in-process, and the golden fixtures are the contract. Sim core rules on edge cases. | Java stays canonical |
| Who owns invasions | Progression decides which act gets which invasion. Defence owns when and how they arrive, the alarm and the battle report. The dungeons Director only reads arrivals. | One owner for all of it |
| Two hammers | One: the GregTech suite's hammer is the Engineer's Hammer, and it forms multiblocks from Act 1. | A separate forming tool |
| The Satiscraftory scanner at Act 1 | At Act 1 it says only whether a kind of ore is present; richness reads at Act 6 (prospecting). | Move the whole scanner to Act 6 |
| Pacing metric | Count new verbs per act, and count a family such as Mystical Agriculture once. | Rows per level, as now |
| Where topic calls are written | Each session writes its own `design-calls-<topic>.md`, not `DESIGN-CALLS.md`. | One shared file |
