# Lane: Crime and the law

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/crime.md](../inventory/crime.md) (generated).
Design docs: `docs/crime/` (`README.md`, `law.md`, `watch.md`, `thief.md`, `contraband.md`, `realm.md`, `stores.md`,
`talk.md`). Brief written 2026-12-07; *unverified* marks inference.

## State today

| Piece | Where | State |
|---|---|---|
| Rules | `libs/exile-rules/.../rules/crime/` (`CrimeKind`, `Charter`, `Heat`, `Standing`, `LawEnds`, `Persuasion`, `WatchRules`, `RealmLaw`, `FenceRules`, `ContrabandRules`), `rules/pickpocket/PickpocketRules` | JUnit tests. **None imports `realm`**, so the package survives the Spacetime 4h delete |
| Commons law (~5.9k lines) | `law/` (`Law`, `LawData`, `Witnesses`, `Theft`, `Ownership`, `Courts`, `Arrivals`, `LawPerks`), `watch/` (`GuardWatch`, `Challenge`, `Jail`, `Dungeon`, `WantedNotices`), `talk/`, `fence/`, `contraband/Contraband`, `pickpocket/PickpocketGrudge` | Base law (bfac1403, #1427) has run in GameTests (`WatchGameTest`, `LawGameTest`, per watch.md; *unverified*). `DungeonGameTest`, `HunterGameTest` written, never run. Perks (0b0ea6c3, 8db3fb7f) and contraband (bbd54d0f) not compiled, no GameTests |
| Core | `pickpocket/`, `lockpick/`, `api/CrimeAccess`, `api/WantedStars` | — |
| Legends | `realm/law/` (bounty hunters), `realm/toll/TollGate.search` | Toll files import `rules.realm`, so they move with 4g/4h |

## Open issues in order

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #2629 | Law perks. All phases landed; the rest moved to #2645. **Likely closable**: Ian's yes | — | Ian | Ian |
| 2 | #1947 | Run the dungeon, hunter, law, watch, fence and pickpocket GameTests and check them in a client; includes the #1941 toll check | M | #1995's toll fixes; Ian's build | verify |
| 3 | #1939 | Smuggling: going round a toll post laden, if seen, gives heat (`CrimeKind.SMUGGLING` in the realm entered) | M | coordinate with #2438 (same files) | code |
| 4 | #1940 | Toll posts count goods in packs, carts and vehicles (`TollGate.load`) | M | do after or with #1939 | code |
| 5 | #2645 | The rest: Dead Drop, Smuggler's Cove, three unlocks (blocked on fence stock, a room type, the atlas) | M | see text | code |
| 6 | #1860 | Taking or breaking a town's yard cart is theft (`world/TownVehicles` → `CrimeAccess`) | S | none | code |
| 7 | #1177 | Rare-creature bounties on the reeve's board (Legends `reeve/`) | M | none | code |

## Sub-lanes

| Sub-lane | Owns | Issues |
|---|---|---|
| **C-A Toll and smuggling** | Legends `realm/toll/**`, `rules/realm/trade/TollPost` (coordinate with the sim lane's #2438, which moves them) | #1939, #1940 |
| **C-B Town law** | Commons `law/**`, `world/TownVehicles` | #1860, #2645 |
| **C-C Verification and bounties** | GameTests, Legends `realm/law/**`, `reeve/**` | #1947, #1177 |

Contracts: `Law` (the one face), `CrimeKind` (append only), `Heat`, `Courts.Provider`, `CrimeAccess`, `WantedStars`.

## Seams

- **Towns**: `TownStock` (confiscation), `TownShop`, Legends `reeve/ReeveHooks.read` (notice boards). Generated towns have the same law as any town.
- **Realms**: `RealmCourts` answers `Courts` from the rules' `realm.calc.Index`; it moves to the sim under #2438.
- **Economy**: `FenceSale`; `TollGate.load` prices at the market of the town ahead.
- **Core**: `api/CrimeAccess`, `api/WantedStars`; Wilderness `client/CompassBar`.
- **Folk**: crimes as word and refusal memories (#1905, folk lane).

## Ian's open calls

- Close #2629?
- Should a guard ever search at random? Default: no.
- Should Hollowed and bandit holdings be lawless (`law.md` known gaps)?
- What does the bounty hunter look like?

## Gotchas

- Players are never the law's victims: nothing in the law acts on another player.
- Every step is diegetic: no chat or action-bar text.
- The "!" witness mark uses `OFFER` until Core adds `ALARM`.
- `Contraband.poison` is code, not a tag.
